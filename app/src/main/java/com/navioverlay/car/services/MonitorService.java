package com.navioverlay.car.services;

import android.app.*;
import android.content.*;
import android.os.*;
import android.content.pm.ServiceInfo;
import android.media.AudioManager;
import android.text.TextUtils;
import com.navioverlay.car.overlay.TrackOverlayManager;
import com.navioverlay.car.core.Constants;
import com.navioverlay.car.core.Logx;
import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.engine.AppStateDetector;
import com.navioverlay.car.engine.MusicStateDetector;
import com.navioverlay.car.engine.StateEngine;
import com.navioverlay.car.engine.TrackSnapshot;
import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * v9: системный движок состояния.
 * Не ждёт разовых событий. Сам читает: что на экране + что играет + какой трек.
 */
public class MonitorService extends Service {
    public static final String ACTION_START = "com.navioverlay.car.action.START_MONITOR";
    public static final String ACTION_POKE = "com.navioverlay.car.action.POKE_MONITOR";
    private static final long RESTART_THROTTLE_MS = 15000L;
    private static final long RESTART_DELAY_MS = 5000L;
    private static final long HEARTBEAT_DELAY_MS = 90_000L;
    private static final int HEARTBEAT_REQUEST_CODE = 4110;
    private static final long TOPWAY_PROP_POLL_MS = 900L;
    private static final int TOPWAY_REVERSE_OFF_CONFIRM_READS = 3;
    private static final long TOPWAY_STABLE_EXIT_CONFIRM_MS = 4000L;
    private static final String ACTION_BACKCAR_ON = "com.tw.action.BACKCAR_ON";
    private static final String ACTION_BACKCAR_OFF = "com.tw.action.BACKCAR_OFF";
    private static final String ACTION_REVERSE_ON = "android.intent.action.REVERSE_GEAR_ON";
    private static final String ACTION_REVERSE_OFF = "android.intent.action.REVERSE_GEAR_OFF";
    private static final String[] TOPWAY_BACKCAR_PROPS = new String[] {
            "sys.tw.backcar",
            "persist.sys.tw.backcar",
            "vendor.sys.tw.backcar"
    };

    private HandlerThread workerThread;
    private Handler workerHandler;
    private AppStateDetector appDetector;
    private MusicStateDetector musicDetector;
    private StateEngine engine;
    private long tickCount = 0L;
    private static long lastRestartRequestAt = 0L;
    private String lastNotificationText = "";
    private int lastMusicVolume = -1;
    private boolean lastMusicMuted = false;
    private boolean lastMusicMuteKnown = false;
    private long lastHeartbeatScheduledAt = 0L;
    private long lastTopwayPropPollAt = 0L;
    private long topwayStableExitSinceAt = 0L;
    private boolean lastTopwayBackcarState = false;
    private boolean suppressStuckTopwayProp = false;
    private int topwayBackcarOffReads = 0;
    private boolean reverseReceiverRegistered = false;

    private final BroadcastReceiver reverseReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            String action = intent.getAction();
            if (ACTION_BACKCAR_ON.equals(action) || ACTION_REVERSE_ON.equals(action)) {
                suppressStuckTopwayProp = false;
                topwayStableExitSinceAt = 0L;
                setPersistentReverseState(true, action);
                TrackOverlayManager.hideForReverse(MonitorService.this);
                Logx.d("reverse broadcast on=" + action);
            } else if (ACTION_BACKCAR_OFF.equals(action) || ACTION_REVERSE_OFF.equals(action)) {
                setPersistentReverseState(false, action);
                Logx.d("reverse broadcast off=" + action);
            }
        }
    };

    private final Runnable loop = new Runnable() {
        @Override public void run() {
            int next = 2500;
            try { next = tick(); } catch (Throwable t) { Logx.e("ENGINE tick failed", t); next = 1500; }
            if (workerHandler != null) {
                workerHandler.postDelayed(this, Math.max(350, Math.min(5000, next)));
            }
        }
    };

    public static void start(Context c){
        try{
            Intent i = new Intent(c, MonitorService.class);
            i.setAction(ACTION_START);
            if(Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        }catch(Throwable t){ Logx.e("start monitor failed",t); }
    }

    public static void poke(Context c){
        try{
            Intent i = new Intent(c, MonitorService.class);
            i.setAction(ACTION_POKE);
            if(Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        }catch(Throwable t){ Logx.e("poke monitor failed",t); }
    }

    public static void stop(Context c){
        try{
            cancelHeartbeat(c.getApplicationContext());
            c.stopService(new Intent(c, MonitorService.class));
        }catch(Throwable t){ Logx.e("stop monitor failed",t); }
    }

    @Override public void onCreate(){
        super.onCreate();
        Logx.d("MonitorService onCreate");
        createChannel();
        startAsForeground("Движок активен · ожидание");
        workerThread = new HandlerThread("NaviOverlayMonitor");
        workerThread.start();
        workerHandler = new Handler(workerThread.getLooper());
        appDetector = new AppStateDetector(this);
        musicDetector = new MusicStateDetector(this);
        engine = new StateEngine(this);
        Prefs prefs = new Prefs(this);
        if (prefs.reverseActivePersisted()) {
            ForegroundState.setExternalReverseState(true, prefs.reverseActiveSource());
            lastTopwayBackcarState = true;
        }
        registerReverseReceiverIfNeeded();
        workerHandler.removeCallbacksAndMessages(null);
        workerHandler.post(loop);
        scheduleHeartbeat(this, HEARTBEAT_DELAY_MS);
        Logx.d("EngineService/MonitorService created");
    }

    @Override public int onStartCommand(Intent intent,int flags,int startId){
        Logx.d("MonitorService onStartCommand action=" + (intent == null ? "" : intent.getAction()));
        if(!new Prefs(this).enabled()) {
            stopLoop();
            cancelHeartbeat(this);
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (appDetector == null) appDetector = new AppStateDetector(this);
        if (musicDetector == null) musicDetector = new MusicStateDetector(this);
        if (engine == null) engine = new StateEngine(this);
        ensureWorkerHandler();
        String action = intent == null ? "" : intent.getAction();
        workerHandler.removeCallbacks(loop);
        if (ACTION_POKE.equals(action)) {
            workerHandler.post(loop);
        } else {
            workerHandler.post(loop);
        }
        scheduleHeartbeat(this, HEARTBEAT_DELAY_MS);
        return START_STICKY;
    }

    @Override public void onTaskRemoved(Intent rootIntent) {
        if (new Prefs(this).enabled()) scheduleRestart();
        super.onTaskRemoved(rootIntent);
    }

    @Override public void onDestroy(){
        Logx.d("MonitorService onDestroy");
        stopLoop();
        cancelHeartbeat(this);
        unregisterReverseReceiverIfNeeded();
        if(new Prefs(this).enabled()) scheduleRestart();
        if (workerThread != null) {
            workerThread.quitSafely();
            workerThread = null;
        }
        workerHandler = null;
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent){ return null; }

    private int tick(){
        tickCount++;
        Prefs p = new Prefs(this);
        if(!p.enabled()) {
            stopSelf();
            return 2500;
        }
        checkVolumeReaction(p);
        checkTopwayReverseSignal();
        TrackSnapshot track = musicDetector.read();
        AppStateDetector.Result appState = appDetector.read(track);
        updateForegroundNotification(appState, track);
        int next = engine.tick(appState, track);
        SystemWindowLogRecorder.logEngineSnapshot(
                StateEngine.lastDecisionReason(),
                appState == null ? "" : appState.foregroundPackage,
                appState != null && appState.navigatorVisible,
                appState != null && appState.transientOverlay,
                appState != null && appState.reverseCameraActive,
                appState != null && appState.volumeUiActive,
                appState != null && appState.radarUiActive,
                appState == null ? "" : appState.reason,
                track == null ? "" : track.sourcePackage,
                track == null ? "" : track.title,
                track == null ? "" : track.artist
        );
        scheduleHeartbeat(this, HEARTBEAT_DELAY_MS);
        if (tickCount % 20 == 0) Logx.d("ENGINE heartbeat next="+next+" nav="+appState.navigatorVisible+" fg="+appState.foregroundPackage);
        return next;
    }

    private void checkVolumeReaction(Prefs p) {
        try {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (am == null) return;
            int v = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            boolean muted = am.isStreamMute(AudioManager.STREAM_MUSIC);
            boolean muteChanged = lastMusicMuteKnown && muted != lastMusicMuted;
            if (lastMusicVolume >= 0 && v != lastMusicVolume) {
                boolean explicitVolumeUi = ForegroundState.hasExplicitVolumeUiSignal()
                        || ForegroundState.isVolumeUiActive()
                        || ForegroundState.isTopwayVolumeContext();
                if (explicitVolumeUi) {
                    ForegroundState.markVolumeUiSignal();
                    if (p.featureSoftRecoverySystemWindows()) {
                        ForegroundState.markTransientUi(3800L);
                        com.navioverlay.car.overlay.TrackOverlayManager.noteTransientInterruption(this, 2400L);
                    } else {
                        ForegroundState.markTransientUi(2800L);
                    }
                    if (p.featureVolumeDim()) com.navioverlay.car.overlay.TrackOverlayManager.dimTemporarily(this);
                }
            }
            if (muteChanged) {
                boolean explicitVolumeUi = ForegroundState.hasExplicitVolumeUiSignal()
                        || ForegroundState.isVolumeUiActive()
                        || ForegroundState.isTopwayVolumeContext();
                if (explicitVolumeUi) {
                    ForegroundState.markVolumeUiSignal();
                    if (p.isTopwayCompatibilityMode()) {
                        ForegroundState.beginTopwayMuteBurst();
                    }
                    // Mute on TS10S often behaves like a long-running system overlay transition.
                    // Do not restart transient recovery or dim-cycle from this path.
                }
            }
            lastMusicVolume = v;
            lastMusicMuted = muted;
            lastMusicMuteKnown = true;
        } catch (Throwable ignored) {}
    }

    private void checkTopwayReverseSignal() {
        long now = SystemClock.elapsedRealtime();
        Prefs prefs = new Prefs(this);
        if (!prefs.isTopwayCompatibilityMode()) {
            suppressStuckTopwayProp = false;
            topwayStableExitSinceAt = 0L;
            lastTopwayBackcarState = false;
            topwayBackcarOffReads = 0;
            return;
        }
        boolean recentReverseSignal = ForegroundState.hasRecentReverseCameraSignal();

        if (recentReverseSignal) {
            suppressStuckTopwayProp = false;
            topwayStableExitSinceAt = 0L;
        }

        if ((lastTopwayBackcarState || prefs.reverseActivePersisted()) && !recentReverseSignal) {
            if (hasConfirmedStableTopwayExitScreen(prefs)) {
                if (topwayStableExitSinceAt <= 0L) {
                    topwayStableExitSinceAt = now;
                } else if (now - topwayStableExitSinceAt >= TOPWAY_STABLE_EXIT_CONFIRM_MS) {
                    suppressStuckTopwayProp = true;
                    topwayStableExitSinceAt = 0L;
                    lastTopwayBackcarState = false;
                    topwayBackcarOffReads = 0;
                    setPersistentReverseState(false, "stable_exit");
                    Logx.d("reverse stable exit fallback");
                }
            } else {
                topwayStableExitSinceAt = 0L;
            }
        } else if (!lastTopwayBackcarState && !prefs.reverseActivePersisted()) {
            topwayStableExitSinceAt = 0L;
        }

        if (now - lastTopwayPropPollAt < TOPWAY_PROP_POLL_MS) return;
        lastTopwayPropPollAt = now;
        boolean active = readTopwayBackcarProperty();
        if (active) {
            topwayBackcarOffReads = 0;
            if (suppressStuckTopwayProp && !recentReverseSignal) {
                return;
            }
            if (!lastTopwayBackcarState) {
                lastTopwayBackcarState = true;
                suppressStuckTopwayProp = false;
                topwayStableExitSinceAt = 0L;
                setPersistentReverseState(true, "getprop");
                TrackOverlayManager.hideForReverse(this);
                Logx.d("reverse getprop on");
            }
            return;
        }
        if (lastTopwayBackcarState) {
            topwayBackcarOffReads++;
            if (topwayBackcarOffReads < TOPWAY_REVERSE_OFF_CONFIRM_READS) return;
            topwayBackcarOffReads = 0;
            lastTopwayBackcarState = false;
            topwayStableExitSinceAt = 0L;
            setPersistentReverseState(false, "getprop");
            Logx.d("reverse getprop off");
        } else {
            topwayBackcarOffReads = 0;
        }
    }

    private boolean readTopwayBackcarProperty() {
        for (String prop : TOPWAY_BACKCAR_PROPS) {
            String value = readSystemProperty(prop);
            if ("1".equals(value) || "true".equalsIgnoreCase(value) || "on".equalsIgnoreCase(value)) {
                return true;
            }
        }
        return false;
    }

    private String readSystemProperty(String prop) {
        java.lang.Process process = null;
        BufferedReader reader = null;
        try {
            process = Runtime.getRuntime().exec(new String[]{"getprop", prop});
            reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line = reader.readLine();
            return line == null ? "" : line.trim();
        } catch (Throwable ignored) {
            return "";
        } finally {
            try { if (reader != null) reader.close(); } catch (Throwable ignored) {}
            try { if (process != null) process.destroy(); } catch (Throwable ignored) {}
        }
    }

    private void registerReverseReceiverIfNeeded() {
        if (reverseReceiverRegistered) return;
        try {
            IntentFilter filter = new IntentFilter();
            filter.addAction(ACTION_BACKCAR_ON);
            filter.addAction(ACTION_BACKCAR_OFF);
            filter.addAction(ACTION_REVERSE_ON);
            filter.addAction(ACTION_REVERSE_OFF);
            registerReceiver(reverseReceiver, filter);
            reverseReceiverRegistered = true;
        } catch (Throwable t) {
            Logx.e("register reverse receiver failed", t);
        }
    }

    private void unregisterReverseReceiverIfNeeded() {
        if (!reverseReceiverRegistered) return;
        try {
            unregisterReceiver(reverseReceiver);
        } catch (Throwable ignored) {
        }
        reverseReceiverRegistered = false;
    }

    private void setPersistentReverseState(boolean active, String source) {
        Prefs prefs = new Prefs(this);
        prefs.setReverseActivePersisted(active, source);
        ForegroundState.setExternalReverseState(active, source);
        lastTopwayBackcarState = active;
        if (!active) {
            topwayStableExitSinceAt = 0L;
        }
        topwayBackcarOffReads = 0;
    }

    private boolean hasConfirmedStableTopwayExitScreen(Prefs prefs) {
        String accessibilityPkg = TrackSnapshot.clean(ForegroundState.get());
        String usagePkg = TrackSnapshot.clean(ForegroundDetector.currentByUsage(this));
        boolean accessibilityStable = isStableTopwayExitPackage(prefs, accessibilityPkg);
        boolean usageStable = isStableTopwayExitPackage(prefs, usagePkg);
        if (!accessibilityStable) return false;
        if (prefs.isTrigger(accessibilityPkg)) {
            return TextUtils.isEmpty(usagePkg) || usageStable;
        }
        return usageStable && TextUtils.equals(accessibilityPkg, usagePkg);
    }

    private boolean isStableTopwayExitPackage(Prefs prefs, String pkg) {
        if (TextUtils.isEmpty(pkg)) return false;
        if (ForegroundState.isReverseCameraPackage(pkg)) return false;
        if (ForegroundState.isTransientPackage(pkg)) return false;
        if (ForegroundState.isVolumeUiPackage(pkg)) return false;
        if (prefs.isConflictApp(pkg)) return false;
        if (prefs.isPersistOverlayApp(pkg) && !prefs.isTrigger(pkg)) return false;
        return prefs.isTrigger(pkg)
                || "com.dofun.variety".equals(pkg)
                || "com.android.launcher3".equals(pkg);
    }

    private void updateForegroundNotification(AppStateDetector.Result appState, TrackSnapshot track) {
        boolean nav = appState != null && appState.navigatorVisible;
        boolean music = track != null && track.playing && track.hasText();
        String text;
        if (nav && music) text = "Движок активен · навигатор и музыка запущены";
        else if (nav) text = "Движок активен · навигатор запущен";
        else if (music) text = "Движок активен · музыка запущена";
        else text = "Движок активен · ожидание";
        if (text.equals(lastNotificationText)) return;
        lastNotificationText = text;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(Constants.FOREGROUND_ID, notif(text));
        } catch (Throwable ignored) {}
    }

    private void scheduleRestart(){
        try{
            if (!new Prefs(this).enabled()) return;
            long now = System.currentTimeMillis();
            if (now - lastRestartRequestAt < RESTART_THROTTLE_MS) return;
            lastRestartRequestAt = now;
            Intent restart = new Intent(this, com.navioverlay.car.receivers.RestartReceiver.class);
            PendingIntent pi = PendingIntent.getBroadcast(this, 4108, restart, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            AlarmManager am = (AlarmManager)getSystemService(ALARM_SERVICE);
            if (am != null) am.set(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + RESTART_DELAY_MS, pi);
        }catch(Throwable ignored){}
    }

    private void createChannel(){
        if(Build.VERSION.SDK_INT>=26){
            NotificationChannel ch=new NotificationChannel(Constants.CHANNEL_ID,"Navi Overlay",NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Постоянный движок мониторинга навигатора и музыки"); ch.setShowBadge(false);
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }
    }

    private void startAsForeground(String text){
        Notification n = notif(text);
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(Constants.FOREGROUND_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(Constants.FOREGROUND_ID, n);
        }
    }

    private Notification notif(String text){
        Intent i=new Intent(this, com.navioverlay.car.ui.MainActivity.class);
        PendingIntent pi=PendingIntent.getActivity(this,0,i,PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,Constants.CHANNEL_ID):new Notification.Builder(this);
        return b.setSmallIcon(com.navioverlay.car.R.drawable.ic_stat_overlay).setContentTitle("Navi Overlay").setContentText(text).setContentIntent(pi).setOngoing(true).setOnlyAlertOnce(true).build();
    }

    private void ensureWorkerHandler() {
        if (workerThread == null) {
            workerThread = new HandlerThread("NaviOverlayMonitor");
            workerThread.start();
        }
        if (workerHandler == null) {
            workerHandler = new Handler(workerThread.getLooper());
        }
    }

    private void stopLoop() {
        if (workerHandler != null) {
            workerHandler.removeCallbacksAndMessages(null);
        }
    }

    private static PendingIntent heartbeatPendingIntent(Context c) {
        Intent i = new Intent(c, MonitorService.class);
        i.setAction(ACTION_POKE);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        if (Build.VERSION.SDK_INT >= 26) {
            return PendingIntent.getForegroundService(c, HEARTBEAT_REQUEST_CODE, i, flags);
        }
        return PendingIntent.getService(c, HEARTBEAT_REQUEST_CODE, i, flags);
    }

    private void scheduleHeartbeat(Context c, long delayMs) {
        if (!new Prefs(c).enabled()) return;
        long targetAt = System.currentTimeMillis() + Math.max(20_000L, delayMs);
        if (Math.abs(targetAt - lastHeartbeatScheduledAt) < 10_000L) return;
        lastHeartbeatScheduledAt = targetAt;
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(ALARM_SERVICE);
            if (am == null) return;
            PendingIntent pi = heartbeatPendingIntent(c.getApplicationContext());
            if (Build.VERSION.SDK_INT >= 23) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, targetAt, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, targetAt, pi);
            }
        } catch (Throwable t) {
            Logx.e("schedule heartbeat failed", t);
        }
    }

    private static void cancelHeartbeat(Context c) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(ALARM_SERVICE);
            if (am == null) return;
            am.cancel(heartbeatPendingIntent(c));
        } catch (Throwable ignored) {}
    }
}
