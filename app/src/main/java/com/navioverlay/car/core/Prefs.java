package com.navioverlay.car.core;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class Prefs {
    private static final String FILE = "navioverlay_prefs_v4";
    private static final String KEY_SCHEMA_VERSION = "pref_schema_version";
    private static final String KEY_INITED = "inited";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_SHOW_ONLY_WITH_TRIGGER = "show_only_with_trigger";
    private static final String KEY_TRIGGERS = "triggers";
    private static final String KEY_PLAYERS = "players";
    private static final String KEY_CONFLICT_APPS = "conflict_apps";
    private static final String KEY_PERSIST_OVERLAY_APPS = "persist_overlay_apps";
    private static final String KEY_SYSTEM_WINDOW_LOG_TARGET_PACKAGE = "system_window_log_target_package";
    private static final String KEY_TEXT_COLOR = "text_color";
    private static final String KEY_ARTIST_COLOR = "artist_color";
    private static final String KEY_TITLE_COLOR = "title_color";
    private static final String KEY_BG_COLOR = "bg_color";
    private static final String KEY_ACCENT_COLOR = "accent_color";
    private static final String KEY_BORDER_COLOR = "border_color";
    private static final String KEY_BORDER_WIDTH = "border_width";
    private static final String KEY_CONTROLS_BORDER_COLOR = "controls_border_color";
    private static final String KEY_SEEK_BAR_COLOR = "seek_bar_color";
    private static final String KEY_SEEK_THUMB_COLOR = "seek_thumb_color";
    private static final String KEY_WINDOW_ALPHA = "window_alpha";
    private static final String KEY_TEXT_SIZE = "text_size";
    private static final String KEY_TEXT_BOLD = "text_bold";
    private static final String KEY_TEXT_SHADOW = "text_shadow";
    private static final String KEY_TEXT_OUTLINE_ENABLED = "text_outline_enabled";
    private static final String KEY_TEXT_OUTLINE_WIDTH = "text_outline_width";
    private static final String KEY_TEXT_OUTLINE_COLOR = "text_outline_color";
    private static final String KEY_TEXT_ALIGN = "text_align";
    private static final String KEY_TEXT_FONT = "text_font";
    private static final String KEY_TEXT_OUTPUT_FORMAT = "text_output_format";
    private static final String KEY_MARQUEE_START_DELAY_ENABLED = "marquee_start_delay_enabled";
    private static final String KEY_MARQUEE_START_DELAY_MS = "marquee_start_delay_ms";
    private static final String KEY_MARQUEE_SPEED = "marquee_speed";
    private static final String KEY_DISPLAY_MS = "display_ms";
    private static final String KEY_DISPLAY_WHILE_PLAYING = "display_while_playing";
    private static final String KEY_POSITION = "position";
    private static final String KEY_SELECTED_POSITION = "selected_position";
    private static final String KEY_SNAP_POSITION = "snap_position";
    private static final String KEY_CUSTOM_POSITION = "custom_position";
    private static final String KEY_OVERLAY_X = "overlay_x";
    private static final String KEY_OVERLAY_Y = "overlay_y";
    private static final String KEY_CORNER = "corner";
    private static final String KEY_PADDING_X = "padding_x";
    private static final String KEY_PADDING_Y = "padding_y";
    private static final String KEY_NAV_GRACE_MS = "nav_grace_ms";
    private static final String KEY_FEATURE_CONTROLS = "feature_controls";
    private static final String KEY_FEATURE_SWIPE_TRACKS = "feature_swipe_tracks";
    private static final String KEY_FEATURE_SNAP = "feature_snap";
    private static final String KEY_FEATURE_VOLUME_DIM = "feature_volume_dim";
    private static final String KEY_FEATURE_RADAR_DIM = "feature_radar_dim";
    private static final String KEY_FEATURE_FLOATING = "feature_floating";
    private static final String KEY_FEATURE_ALBUM_ART = "feature_album_art";
    private static final String KEY_FEATURE_FIXED_WINDOW = "feature_fixed_window";
    private static final String KEY_FEATURE_HIDE_WITH_NAVIGATION = "feature_hide_with_navigation";
    private static final String KEY_FEATURE_SOFT_RECOVERY = "feature_soft_recovery_system_windows";
    private static final String KEY_FEATURE_SEEK_BAR = "feature_seek_bar";
    private static final String KEY_FEATURE_YANDEX_REACTIONS = "feature_yandex_reactions";
    private static final String KEY_YANDEX_REACTIONS_POSITION = "yandex_reactions_position";
    private static final String KEY_YANDEX_REACTIONS_ICON_SIZE = "yandex_reactions_icon_size";
    private static final String KEY_YANDEX_REACTIONS_OFFSET = "yandex_reactions_offset";
    private static final String KEY_YANDEX_REACTIONS_SPACING = "yandex_reactions_spacing";
    private static final String KEY_YANDEX_REACTIONS_COLOR = "yandex_reactions_color";
    private static final String KEY_YANDEX_REACTIONS_LIKE_STYLE = "yandex_reactions_like_style";
    private static final String KEY_FIXED_WINDOW_WIDTH = "fixed_window_width";
    private static final String KEY_CONTROLS_SIZE = "controls_size";
    private static final String KEY_CONTROLS_SHAPE = "controls_shape";
    private static final String KEY_CONTROLS_SPACING = "controls_spacing";
    private static final String KEY_PAUSE_BEHAVIOR = "pause_behavior";
    private static final String KEY_REVERSE_BEHAVIOR = "reverse_behavior";
    private static final String KEY_DESIGN_PRESET = "design_preset";
    private static final String KEY_LAST_TRIGGER_PACKAGE = "last_trigger_package";
    private static final String KEY_LAST_TRIGGER_AT = "last_trigger_at";
    private static final String KEY_LAST_SEEN_TRACK_PACKAGE = "last_seen_track_package";
    private static final String KEY_LAST_SEEN_TRACK_ARTIST = "last_seen_track_artist";
    private static final String KEY_LAST_SEEN_TRACK_TITLE = "last_seen_track_title";
    private static final String KEY_LAST_SEEN_TRACK_AT = "last_seen_track_at";
    private static final String KEY_LAST_SYSTEM_WINDOW_TYPE = "last_system_window_type";
    private static final String KEY_LAST_SYSTEM_WINDOW_AT = "last_system_window_at";
    private static final String KEY_REVERSE_ACTIVE_PERSISTED = "reverse_active_persisted";
    private static final String KEY_REVERSE_ACTIVE_SOURCE = "reverse_active_source";
    private static final String KEY_REVERSE_ACTIVE_AT = "reverse_active_at";
    private static final String KEY_ENGLISH_UI = "english_ui";
    private static final String KEY_COMPATIBILITY_MODE = "compatibility_mode";
    private static final int SCHEMA_VERSION = 9;
    private static final String KEY_RECENT_TRACKS = "recent_tracks_json";
    private static final int MAX_RECENT_TRACKS = 30;
    private static volatile int runtimeCompatibilityMode = 0;
    public static final int TEXT_ALIGN_LEFT = 0;
    public static final int TEXT_ALIGN_CENTER = 1;
    public static final int TEXT_FORMAT_ARTIST_TITLE = 0;
    public static final int TEXT_FORMAT_TITLE_ARTIST = 1;
    public static final int TEXT_FORMAT_TITLE_ONLY = 2;
    public static final int TEXT_FORMAT_ARTIST_ONLY = 3;
    public static final int MARQUEE_SPEED_SLOW = 0;
    public static final int MARQUEE_SPEED_NORMAL = 1;
    public static final int MARQUEE_SPEED_FAST = 2;
    public static final int MARQUEE_SPEED_VERY_FAST = 3;
    public static final int CONTROLS_SIZE_SMALL = 0;
    public static final int CONTROLS_SIZE_MEDIUM = 1;
    public static final int CONTROLS_SIZE_LARGE = 2;
    public static final int CONTROLS_SHAPE_ROUND = 0;
    public static final int CONTROLS_SHAPE_RECT = 1;
    public static final int CONTROLS_SHAPE_SQUARE = 2;
    public static final int CONTROLS_SHAPE_BORDERLESS = 3;
    public static final int CONTROLS_SPACING_COMPACT = 0;
    public static final int CONTROLS_SPACING_NORMAL = 1;
    public static final int CONTROLS_SPACING_WIDE = 2;
    public static final int PAUSE_BEHAVIOR_KEEP = 0;
    public static final int PAUSE_BEHAVIOR_HIDE = 1;
    public static final int PAUSE_BEHAVIOR_SHORT = 2;
    public static final int REVERSE_BEHAVIOR_DEFAULT = 0;
    public static final int REVERSE_BEHAVIOR_UNTIL_NAVIGATOR = 1;
    public static final int REVERSE_BEHAVIOR_30S = 2;
    public static final int REVERSE_BEHAVIOR_UNTIL_NAVIGATOR_OR_TRACK = 3;
    public static final int REVERSE_BEHAVIOR_UNTIL_STABLE_SCREEN = 4;
    public static final int REVERSE_BEHAVIOR_INVISIBLE_UNTIL_EXIT = 5;
    public static final int COMPATIBILITY_AUTO = 0;
    public static final int COMPATIBILITY_STANDARD = 1;
    public static final int COMPATIBILITY_TOPWAY_TS10S = 2;
    public static final int COMPATIBILITY_XIAOMI_MIUI = 3;
    public static final int YANDEX_REACTIONS_POSITION_BOTTOM = 0;
    public static final int YANDEX_REACTIONS_POSITION_TOP = 1;
    public static final int YANDEX_REACTIONS_POSITION_SIDES = 2;
    public static final int YANDEX_REACTIONS_LIKE_STYLE_OUTLINE = 0;
    public static final int YANDEX_REACTIONS_LIKE_STYLE_FILLED = 1;
    private final SharedPreferences sp;
    private final Context appContext;

    public Prefs(Context c) {
        appContext = c.getApplicationContext();
        sp = appContext.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        ensureDefaults();
        migrateIfNeeded();
        runtimeCompatibilityMode = effectiveCompatibilityMode();
    }

    private void ensureDefaults() {
        if (!sp.contains(KEY_INITED)) {
            sp.edit()
                    .putBoolean(KEY_INITED, true)
                    .putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
                    .putBoolean(KEY_ENABLED, false)
                    .putBoolean(KEY_SHOW_ONLY_WITH_TRIGGER, true)
                    .putStringSet(KEY_TRIGGERS, new HashSet<>(Arrays.asList(Constants.DEFAULT_TRIGGER_PACKAGES)))
                    .putStringSet(KEY_PLAYERS, new HashSet<>(Arrays.asList(Constants.DEFAULT_PLAYER_PACKAGES)))
                    .putStringSet(KEY_CONFLICT_APPS, new HashSet<String>())
                    .putStringSet(KEY_PERSIST_OVERLAY_APPS, new HashSet<String>())
                    .putString(KEY_SYSTEM_WINDOW_LOG_TARGET_PACKAGE, "")
                    .putInt(KEY_TEXT_COLOR, 0xFFFFFFFF)
                    .putInt(KEY_ARTIST_COLOR, 0xFFFFFFFF)
                    .putInt(KEY_TITLE_COLOR, 0xFFFFFFFF)
                    .putInt(KEY_BG_COLOR, 0xFF111827)
                    .putInt(KEY_ACCENT_COLOR, 0xFF00D5FF)
                    .putInt(KEY_BORDER_COLOR, 0x66FFFFFF)
                    .putInt(KEY_BORDER_WIDTH, 1)
                    .putInt(KEY_CONTROLS_BORDER_COLOR, 0xFF00D5FF)
                    .putInt(KEY_SEEK_BAR_COLOR, 0xFF00D5FF)
                    .putInt(KEY_SEEK_THUMB_COLOR, 0xFFFFFFFF)
                    .putInt(KEY_WINDOW_ALPHA, 88)
                    .putInt(KEY_TEXT_SIZE, 22)
                    .putBoolean(KEY_TEXT_BOLD, true)
                    .putBoolean(KEY_TEXT_OUTLINE_ENABLED, false)
                    .putInt(KEY_TEXT_OUTLINE_WIDTH, 2)
                    .putInt(KEY_TEXT_OUTLINE_COLOR, 0xFF000000)
                    .putInt(KEY_TEXT_ALIGN, TEXT_ALIGN_CENTER)
                    .putInt(KEY_TEXT_FONT, 0)
                    .putInt(KEY_TEXT_OUTPUT_FORMAT, TEXT_FORMAT_ARTIST_TITLE)
                    .putBoolean(KEY_MARQUEE_START_DELAY_ENABLED, true)
                    .putInt(KEY_MARQUEE_START_DELAY_MS, 2000)
                    .putInt(KEY_MARQUEE_SPEED, MARQUEE_SPEED_NORMAL)
                    .putInt(KEY_DISPLAY_MS, 5000)
                    .putBoolean(KEY_DISPLAY_WHILE_PLAYING, false)
                    .putInt(KEY_POSITION, 1)
                    .putInt(KEY_SELECTED_POSITION, 1)
                    .putInt(KEY_SNAP_POSITION, -1)
                    .putBoolean(KEY_CUSTOM_POSITION, false)
                    .putInt(KEY_OVERLAY_X, 0)
                    .putInt(KEY_OVERLAY_Y, 0)
                    .putInt(KEY_CORNER, 18)
                    .putInt(KEY_PADDING_X, 20)
                    .putInt(KEY_PADDING_Y, 14)
                    .putInt(KEY_NAV_GRACE_MS, 30000)
                    .putBoolean(KEY_FEATURE_CONTROLS, false)
                    .putBoolean(KEY_FEATURE_SWIPE_TRACKS, false)
                    .putBoolean(KEY_FEATURE_SNAP, false)
                    .putBoolean(KEY_FEATURE_VOLUME_DIM, false)
                    .putBoolean(KEY_FEATURE_RADAR_DIM, false)
                    .putBoolean(KEY_FEATURE_FLOATING, false)
                    .putBoolean(KEY_FEATURE_ALBUM_ART, false)
                    .putBoolean(KEY_FEATURE_FIXED_WINDOW, false)
                    .putBoolean(KEY_FEATURE_HIDE_WITH_NAVIGATION, false)
                    .putBoolean(KEY_FEATURE_SOFT_RECOVERY, false)
                    .putBoolean(KEY_FEATURE_SEEK_BAR, false)
                    .putInt(KEY_FIXED_WINDOW_WIDTH, 0)
                    .putInt(KEY_CONTROLS_SIZE, CONTROLS_SIZE_MEDIUM)
                    .putInt(KEY_CONTROLS_SHAPE, CONTROLS_SHAPE_ROUND)
                    .putInt(KEY_CONTROLS_SPACING, CONTROLS_SPACING_NORMAL)
                    .putInt(KEY_PAUSE_BEHAVIOR, PAUSE_BEHAVIOR_KEEP)
                    .putInt(KEY_REVERSE_BEHAVIOR, REVERSE_BEHAVIOR_DEFAULT)
                    .putString(KEY_RECENT_TRACKS, "[]")
                    .putInt(KEY_DESIGN_PRESET, 0)
                    .putString(KEY_LAST_TRIGGER_PACKAGE, "")
                    .putLong(KEY_LAST_TRIGGER_AT, 0L)
                    .putString(KEY_LAST_SEEN_TRACK_PACKAGE, "")
                    .putString(KEY_LAST_SEEN_TRACK_ARTIST, "")
                    .putString(KEY_LAST_SEEN_TRACK_TITLE, "")
                    .putLong(KEY_LAST_SEEN_TRACK_AT, 0L)
                    .putString(KEY_LAST_SYSTEM_WINDOW_TYPE, "")
                    .putLong(KEY_LAST_SYSTEM_WINDOW_AT, 0L)
                    .putBoolean(KEY_REVERSE_ACTIVE_PERSISTED, false)
                    .putString(KEY_REVERSE_ACTIVE_SOURCE, "")
                    .putLong(KEY_REVERSE_ACTIVE_AT, 0L)
                    .putBoolean(KEY_ENGLISH_UI, false)
                    .putInt(KEY_COMPATIBILITY_MODE, COMPATIBILITY_AUTO)
                    .apply();
        }
    }

    private void migrateIfNeeded() {
        int version = sp.getInt(KEY_SCHEMA_VERSION, 0);
        SharedPreferences.Editor e = sp.edit();
        if (version < 2) {
            e.putInt("text_font", OverlayFonts.remapStoredIndex(sp.getInt("text_font", 0)));
        }
        if (version < 4) {
            e.putInt(KEY_TEXT_FONT, OverlayFonts.remapStoredIndexAfterRemovingHandvetica(sp.getInt(KEY_TEXT_FONT, 0)));
        }
        if (version < SCHEMA_VERSION) {
            e.putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION);
        }
        normalizeStoredRanges(e);
        e.apply();
    }

    private void normalizeStoredRanges(SharedPreferences.Editor e) {
        e.putInt(KEY_WINDOW_ALPHA, clamp(sp.getInt(KEY_WINDOW_ALPHA, 88), 5, 100));
        e.putInt(KEY_TEXT_SIZE, clamp(sp.getInt(KEY_TEXT_SIZE, 22), 1, 100));
        e.putInt(KEY_TEXT_OUTLINE_WIDTH, clamp(sp.getInt(KEY_TEXT_OUTLINE_WIDTH, 2), 1, 8));
        e.putInt(KEY_DISPLAY_MS, clamp(sp.getInt(KEY_DISPLAY_MS, 5000), 1000, 60000));
        e.putInt(KEY_POSITION, clamp(sp.getInt(KEY_POSITION, 1), 0, 14));
        e.putInt(KEY_SELECTED_POSITION, clamp(sp.getInt(KEY_SELECTED_POSITION, sp.getInt(KEY_POSITION, 1)), 0, 14));
        e.putInt(KEY_CORNER, clamp(sp.getInt(KEY_CORNER, 18), 0, 60));
        e.putInt(KEY_PADDING_X, clamp(sp.getInt(KEY_PADDING_X, 20), 0, 80));
        e.putInt(KEY_PADDING_Y, clamp(sp.getInt(KEY_PADDING_Y, 14), 0, 80));
        e.putInt(KEY_NAV_GRACE_MS, clamp(sp.getInt(KEY_NAV_GRACE_MS, 30000), 0, 300000));
        e.putInt(KEY_FIXED_WINDOW_WIDTH, clamp(sp.getInt(KEY_FIXED_WINDOW_WIDTH, 0), 0, 10000));
        e.putInt(KEY_DESIGN_PRESET, remapDesignPreset(sp.getInt(KEY_DESIGN_PRESET, 0)));
        e.putInt(KEY_BORDER_WIDTH, clamp(sp.getInt(KEY_BORDER_WIDTH, 1), 0, 12));
        e.putInt(KEY_TEXT_ALIGN, clamp(sp.getInt(KEY_TEXT_ALIGN, TEXT_ALIGN_CENTER), TEXT_ALIGN_LEFT, TEXT_ALIGN_CENTER));
        e.putInt(KEY_TEXT_FONT, clamp(sp.getInt(KEY_TEXT_FONT, 0), 0, Math.max(0, OverlayFonts.count() - 1)));
        int storedFormat = sp.getInt(KEY_TEXT_OUTPUT_FORMAT, TEXT_FORMAT_ARTIST_TITLE);
        if (storedFormat < TEXT_FORMAT_ARTIST_TITLE || storedFormat > TEXT_FORMAT_ARTIST_ONLY) {
            storedFormat = TEXT_FORMAT_ARTIST_TITLE;
        }
        e.putInt(KEY_TEXT_OUTPUT_FORMAT, storedFormat);
        e.putInt(KEY_MARQUEE_START_DELAY_MS, clamp(sp.getInt(KEY_MARQUEE_START_DELAY_MS, 2000), 500, 6000));
        e.putInt(KEY_MARQUEE_SPEED, clamp(sp.getInt(KEY_MARQUEE_SPEED, MARQUEE_SPEED_NORMAL), MARQUEE_SPEED_SLOW, MARQUEE_SPEED_VERY_FAST));
        e.putInt(KEY_REVERSE_BEHAVIOR, clamp(sp.getInt(KEY_REVERSE_BEHAVIOR, REVERSE_BEHAVIOR_DEFAULT), REVERSE_BEHAVIOR_DEFAULT, REVERSE_BEHAVIOR_INVISIBLE_UNTIL_EXIT));
        e.putInt(KEY_COMPATIBILITY_MODE, clamp(sp.getInt(KEY_COMPATIBILITY_MODE, COMPATIBILITY_AUTO), COMPATIBILITY_AUTO, COMPATIBILITY_XIAOMI_MIUI));
    }

    private void putBoolean(String key, boolean value) {
        sp.edit().putBoolean(key, value).apply();
    }

    private void putInt(String key, int value) {
        sp.edit().putInt(key, value).apply();
    }

    private void putString(String key, String value) {
        sp.edit().putString(key, value == null ? "" : value).apply();
    }

    public boolean enabled() { return sp.getBoolean(KEY_ENABLED, false); }
    public void setEnabled(boolean v) { putBoolean(KEY_ENABLED, v); }

    public boolean showOnlyWithTrigger() { return true; }
    public void setShowOnlyWithTrigger(boolean v) { putBoolean(KEY_SHOW_ONLY_WITH_TRIGGER, true); }

    public int compatibilityMode() {
        return clamp(sp.getInt(KEY_COMPATIBILITY_MODE, COMPATIBILITY_AUTO), COMPATIBILITY_AUTO, COMPATIBILITY_XIAOMI_MIUI);
    }

    public void setCompatibilityMode(int mode) {
        putInt(KEY_COMPATIBILITY_MODE, clamp(mode, COMPATIBILITY_AUTO, COMPATIBILITY_XIAOMI_MIUI));
        runtimeCompatibilityMode = effectiveCompatibilityMode();
    }

    public int effectiveCompatibilityMode() {
        int stored = compatibilityMode();
        return stored == COMPATIBILITY_AUTO ? detectCompatibilityMode() : stored;
    }

    public boolean isStandardCompatibilityMode() {
        return effectiveCompatibilityMode() == COMPATIBILITY_STANDARD;
    }

    public boolean isTopwayCompatibilityMode() {
        return effectiveCompatibilityMode() == COMPATIBILITY_TOPWAY_TS10S;
    }

    public boolean isMiuiCompatibilityMode() {
        return effectiveCompatibilityMode() == COMPATIBILITY_XIAOMI_MIUI;
    }

    public static int currentCompatibilityMode() {
        return runtimeCompatibilityMode;
    }

    public static boolean isTopwayCompatibilityActive() {
        return runtimeCompatibilityMode == COMPATIBILITY_TOPWAY_TS10S;
    }

    public static boolean isMiuiCompatibilityActive() {
        return runtimeCompatibilityMode == COMPATIBILITY_XIAOMI_MIUI;
    }

    public Set<String> triggers() { return new HashSet<>(sp.getStringSet(KEY_TRIGGERS, new HashSet<String>())); }
    public void setTriggers(Set<String> s) { sp.edit().putStringSet(KEY_TRIGGERS, new HashSet<>(s)).apply(); }

    public Set<String> players() { return new HashSet<>(sp.getStringSet(KEY_PLAYERS, new HashSet<String>())); }
    public void setPlayers(Set<String> s) { sp.edit().putStringSet(KEY_PLAYERS, new HashSet<>(s)).apply(); }
    public Set<String> conflictApps() { return new HashSet<>(sp.getStringSet(KEY_CONFLICT_APPS, new HashSet<String>())); }
    public void setConflictApps(Set<String> s) { sp.edit().putStringSet(KEY_CONFLICT_APPS, new HashSet<>(s)).apply(); }
    public Set<String> persistOverlayApps() { return new HashSet<>(sp.getStringSet(KEY_PERSIST_OVERLAY_APPS, new HashSet<String>())); }
    public void setPersistOverlayApps(Set<String> s) { sp.edit().putStringSet(KEY_PERSIST_OVERLAY_APPS, new HashSet<>(s)).apply(); }
    public String systemWindowLogTargetPackage() { return sp.getString(KEY_SYSTEM_WINDOW_LOG_TARGET_PACKAGE, ""); }
    public void setSystemWindowLogTargetPackage(String value) { putString(KEY_SYSTEM_WINDOW_LOG_TARGET_PACKAGE, value); }

    public boolean isTrigger(String p) { return p != null && triggers().contains(p); }
    public boolean isPlayer(String p) { return p != null && players().contains(p); }
    public boolean isConflictApp(String p) { return p != null && conflictApps().contains(p); }
    public boolean isPersistOverlayApp(String p) { return p != null && persistOverlayApps().contains(p); }

    public int textColor() { return sp.getInt("text_color", 0xFFFFFFFF); }
    public void setTextColor(int v) { sp.edit().putInt("text_color", v).apply(); }

    public int artistColor() { return sp.getInt("artist_color", textColor()); }
    public void setArtistColor(int v) { sp.edit().putInt("artist_color", v).apply(); }

    public int titleColor() { return sp.getInt("title_color", textColor()); }
    public void setTitleColor(int v) { sp.edit().putInt("title_color", v).apply(); }

    public int bgColor() { return sp.getInt("bg_color", 0xFF111827); }
    public void setBgColor(int v) { sp.edit().putInt("bg_color", v).apply(); }

    public int accentColor() { return sp.getInt("accent_color", 0xFF00D5FF); }
    public void setAccentColor(int v) { sp.edit().putInt("accent_color", v).apply(); }

    public int borderColor() { return sp.getInt("border_color", 0x66FFFFFF); }
    public void setBorderColor(int v) { sp.edit().putInt("border_color", v).apply(); }

    public int borderWidth() { return clamp(sp.getInt("border_width", 1), 0, 12); }
    public void setBorderWidth(int v) { sp.edit().putInt("border_width", clamp(v, 0, 12)).apply(); }

    public int controlsBorderColor() { return sp.getInt("controls_border_color", 0xFF00D5FF); }
    public void setControlsBorderColor(int v) { sp.edit().putInt("controls_border_color", v).apply(); }
    public int seekBarColor() { return sp.getInt("seek_bar_color", 0xFF00D5FF); }
    public void setSeekBarColor(int v) { sp.edit().putInt("seek_bar_color", v).apply(); }
    public int seekThumbColor() { return sp.getInt("seek_thumb_color", 0xFFFFFFFF); }
    public void setSeekThumbColor(int v) { sp.edit().putInt("seek_thumb_color", v).apply(); }

    public int windowAlpha() { return clamp(sp.getInt("window_alpha", 88), 5, 100); }
    public void setWindowAlpha(int v) { sp.edit().putInt("window_alpha", clamp(v, 5, 100)).apply(); }

    public int textSize() { return clamp(sp.getInt("text_size", 22), 1, 100); }
    public void setTextSize(int v) { sp.edit().putInt("text_size", clamp(v, 1, 100)).apply(); }

    public boolean textBold() { return sp.getBoolean("text_bold", true); }
    public void setTextBold(boolean v) { sp.edit().putBoolean("text_bold", v).apply(); }

    public boolean textOutlineEnabled() { return sp.getBoolean("text_outline_enabled", false); }
    public void setTextOutlineEnabled(boolean v) { sp.edit().putBoolean("text_outline_enabled", v).apply(); }
    public int textOutlineWidth() { return clamp(sp.getInt("text_outline_width", 2), 1, 8); }
    public void setTextOutlineWidth(int v) { sp.edit().putInt("text_outline_width", clamp(v, 1, 8)).apply(); }
    public int textOutlineColor() { return sp.getInt("text_outline_color", 0xFF000000); }
    public void setTextOutlineColor(int v) { sp.edit().putInt("text_outline_color", v).apply(); }

    public boolean textShadow() { return sp.getBoolean("text_shadow", true); }
    public void setTextShadow(boolean v) { sp.edit().putBoolean("text_shadow", v).apply(); }
    public int textAlign() { return clamp(sp.getInt("text_align", TEXT_ALIGN_CENTER), TEXT_ALIGN_LEFT, TEXT_ALIGN_CENTER); }
    public void setTextAlign(int v) { sp.edit().putInt("text_align", v == TEXT_ALIGN_LEFT ? TEXT_ALIGN_LEFT : TEXT_ALIGN_CENTER).apply(); }

    public int textFont() { return clamp(sp.getInt("text_font", 0), 0, Math.max(0, OverlayFonts.count() - 1)); }
    public void setTextFont(int v) { sp.edit().putInt("text_font", clamp(v, 0, Math.max(0, OverlayFonts.count() - 1))).apply(); }
    public int textOutputFormat() {
        int value = sp.getInt(KEY_TEXT_OUTPUT_FORMAT, TEXT_FORMAT_ARTIST_TITLE);
        return value >= TEXT_FORMAT_ARTIST_TITLE && value <= TEXT_FORMAT_ARTIST_ONLY ? value : TEXT_FORMAT_ARTIST_TITLE;
    }
    public void setTextOutputFormat(int v) {
        int safe = v >= TEXT_FORMAT_ARTIST_TITLE && v <= TEXT_FORMAT_ARTIST_ONLY ? v : TEXT_FORMAT_ARTIST_TITLE;
        putInt(KEY_TEXT_OUTPUT_FORMAT, safe);
    }
    public boolean marqueeStartDelayEnabled() { return sp.getBoolean(KEY_MARQUEE_START_DELAY_ENABLED, true); }
    public void setMarqueeStartDelayEnabled(boolean v) { putBoolean(KEY_MARQUEE_START_DELAY_ENABLED, v); }
    public int marqueeStartDelayMs() { return clamp(sp.getInt(KEY_MARQUEE_START_DELAY_MS, 2000), 500, 6000); }
    public void setMarqueeStartDelayMs(int v) { putInt(KEY_MARQUEE_START_DELAY_MS, clamp(v, 500, 6000)); }
    public int marqueeSpeed() { return clamp(sp.getInt(KEY_MARQUEE_SPEED, MARQUEE_SPEED_NORMAL), MARQUEE_SPEED_SLOW, MARQUEE_SPEED_VERY_FAST); }
    public void setMarqueeSpeed(int v) { putInt(KEY_MARQUEE_SPEED, clamp(v, MARQUEE_SPEED_SLOW, MARQUEE_SPEED_VERY_FAST)); }

    public int displayMs() { return clamp(sp.getInt("display_ms", 5000), 1000, 60000); }
    public void setDisplayMs(int v) { sp.edit().putInt("display_ms", clamp(v, 1000, 60000)).apply(); }

    public boolean displayWhilePlaying() { return sp.getBoolean("display_while_playing", false); }
    public void setDisplayWhilePlaying(boolean v) { sp.edit().putBoolean("display_while_playing", v).apply(); }

    public int position() { return clamp(sp.getInt("position", 1), 0, 14); }
    public int selectedPosition() { return clamp(sp.getInt("selected_position", sp.getInt("position", 1)), 0, 14); }
    public void setPosition(int v) {
        int clamped = clamp(v, 0, 14);
        sp.edit()
                .putInt("position", clamped)
                .putInt("selected_position", clamped)
                .putInt("snap_position", -1)
                .putBoolean("custom_position", false)
                .apply();
    }
    public int snapPosition() { return clamp(sp.getInt("snap_position", -1), -1, 14); }
    public void setSnapPosition(int v) {
        int clamped = clamp(v, -1, 14);
        SharedPreferences.Editor e = sp.edit().putInt("snap_position", clamped).putBoolean("custom_position", false);
        if (clamped >= 0) e.putInt("position", clamped);
        else e.putInt("position", selectedPosition());
        e.apply();
    }

    public boolean customPosition() { return sp.getBoolean("custom_position", false); }
    public int overlayX() { return sp.getInt("overlay_x", 0); }
    public int overlayY() { return sp.getInt("overlay_y", 0); }
    public void setOverlayPosition(int x, int y) { sp.edit().putInt("overlay_x", x).putInt("overlay_y", y).putBoolean("custom_position", true).apply(); }
    public void resetOverlayPositionToPreset() {
        sp.edit()
                .putBoolean("custom_position", false)
                .putInt("snap_position", -1)
                .putInt("position", selectedPosition())
                .apply();
    }

    public int corner() { return clamp(sp.getInt("corner", 18), 0, 60); }
    public void setCorner(int v) { sp.edit().putInt("corner", clamp(v, 0, 60)).apply(); }

    public int paddingX() { return clamp(sp.getInt("padding_x", 20), 0, 80); }
    public void setPaddingX(int v) { sp.edit().putInt("padding_x", clamp(v, 0, 80)).apply(); }

    public int paddingY() { return clamp(sp.getInt("padding_y", 14), 0, 80); }
    public void setPaddingY(int v) { sp.edit().putInt("padding_y", clamp(v, 0, 80)).apply(); }

    public int navGraceMs() { return clamp(sp.getInt("nav_grace_ms", 30000), 0, 300000); }
    public void setNavGraceMs(int v) { sp.edit().putInt("nav_grace_ms", clamp(v, 0, 300000)).apply(); }

    public boolean featureControls() { return sp.getBoolean("feature_controls", false); }
    public void setFeatureControls(boolean v) { sp.edit().putBoolean("feature_controls", v).apply(); }

    public boolean featureSwipeTracks() { return sp.getBoolean("feature_swipe_tracks", false); }
    public void setFeatureSwipeTracks(boolean v) { sp.edit().putBoolean("feature_swipe_tracks", v).apply(); }

    public boolean featureSnap() { return sp.getBoolean("feature_snap", false); }
    public void setFeatureSnap(boolean v) { sp.edit().putBoolean("feature_snap", v).apply(); }

    public boolean featureVolumeDim() { return sp.getBoolean("feature_volume_dim", false); }
    public void setFeatureVolumeDim(boolean v) { sp.edit().putBoolean("feature_volume_dim", v).apply(); }

    public boolean featureRadarDim() { return sp.getBoolean(KEY_FEATURE_RADAR_DIM, false); }
    public void setFeatureRadarDim(boolean v) { sp.edit().putBoolean(KEY_FEATURE_RADAR_DIM, v).apply(); }

    public boolean featureFloating() { return sp.getBoolean("feature_floating", false); }
    public void setFeatureFloating(boolean v) { sp.edit().putBoolean("feature_floating", v).apply(); }

    public boolean featureAlbumArt() { return sp.getBoolean("feature_album_art", false); }
    public void setFeatureAlbumArt(boolean v) { sp.edit().putBoolean("feature_album_art", v).apply(); }

    public boolean featureFixedWindow() { return sp.getBoolean("feature_fixed_window", false); }
    public void setFeatureFixedWindow(boolean v) { sp.edit().putBoolean("feature_fixed_window", v).apply(); }

    public boolean featureHideWithNavigation() { return sp.getBoolean("feature_hide_with_navigation", false); }
    public void setFeatureHideWithNavigation(boolean v) { sp.edit().putBoolean("feature_hide_with_navigation", v).apply(); }

    public boolean featureSoftRecoverySystemWindows() { return sp.getBoolean("feature_soft_recovery_system_windows", false); }
    public void setFeatureSoftRecoverySystemWindows(boolean v) { sp.edit().putBoolean("feature_soft_recovery_system_windows", v).apply(); }
    public boolean featureSeekBar() { return sp.getBoolean("feature_seek_bar", false); }
    public void setFeatureSeekBar(boolean v) { sp.edit().putBoolean("feature_seek_bar", v).apply(); }
    public boolean featureYandexReactions() { return sp.getBoolean(KEY_FEATURE_YANDEX_REACTIONS, false); }
    public void setFeatureYandexReactions(boolean v) { sp.edit().putBoolean(KEY_FEATURE_YANDEX_REACTIONS, v).apply(); }
    public int yandexReactionsPosition() { return clamp(sp.getInt(KEY_YANDEX_REACTIONS_POSITION, YANDEX_REACTIONS_POSITION_BOTTOM), YANDEX_REACTIONS_POSITION_BOTTOM, YANDEX_REACTIONS_POSITION_SIDES); }
    public void setYandexReactionsPosition(int v) { sp.edit().putInt(KEY_YANDEX_REACTIONS_POSITION, clamp(v, YANDEX_REACTIONS_POSITION_BOTTOM, YANDEX_REACTIONS_POSITION_SIDES)).apply(); }
    public int yandexReactionsIconSize() { return clamp(sp.getInt(KEY_YANDEX_REACTIONS_ICON_SIZE, 28), 18, 100); }
    public void setYandexReactionsIconSize(int v) { sp.edit().putInt(KEY_YANDEX_REACTIONS_ICON_SIZE, clamp(v, 18, 100)).apply(); }
    public int yandexReactionsOffset() { return clamp(sp.getInt(KEY_YANDEX_REACTIONS_OFFSET, 6), 0, 32); }
    public void setYandexReactionsOffset(int v) { sp.edit().putInt(KEY_YANDEX_REACTIONS_OFFSET, clamp(v, 0, 32)).apply(); }
    public int yandexReactionsSpacing() { return clamp(sp.getInt(KEY_YANDEX_REACTIONS_SPACING, 0), 0, 100); }
    public void setYandexReactionsSpacing(int v) { sp.edit().putInt(KEY_YANDEX_REACTIONS_SPACING, clamp(v, 0, 100)).apply(); }
    public int yandexReactionsColor() { return sp.getInt(KEY_YANDEX_REACTIONS_COLOR, 0xE6FFFFFF); }
    public void setYandexReactionsColor(int v) { sp.edit().putInt(KEY_YANDEX_REACTIONS_COLOR, v).apply(); }
    public int yandexReactionsLikeStyle() { return clamp(sp.getInt(KEY_YANDEX_REACTIONS_LIKE_STYLE, YANDEX_REACTIONS_LIKE_STYLE_OUTLINE), YANDEX_REACTIONS_LIKE_STYLE_OUTLINE, YANDEX_REACTIONS_LIKE_STYLE_FILLED); }
    public void setYandexReactionsLikeStyle(int v) { sp.edit().putInt(KEY_YANDEX_REACTIONS_LIKE_STYLE, clamp(v, YANDEX_REACTIONS_LIKE_STYLE_OUTLINE, YANDEX_REACTIONS_LIKE_STYLE_FILLED)).apply(); }

    public int fixedWindowWidth() { return clamp(sp.getInt("fixed_window_width", 0), 0, 10000); }
    public void setFixedWindowWidth(int v) { sp.edit().putInt("fixed_window_width", clamp(v, 0, 10000)).apply(); }
    public int controlsSize() { return clamp(sp.getInt("controls_size", CONTROLS_SIZE_MEDIUM), CONTROLS_SIZE_SMALL, CONTROLS_SIZE_LARGE); }
    public void setControlsSize(int v) { sp.edit().putInt("controls_size", clamp(v, CONTROLS_SIZE_SMALL, CONTROLS_SIZE_LARGE)).apply(); }
    public int controlsShape() { return clamp(sp.getInt("controls_shape", CONTROLS_SHAPE_ROUND), CONTROLS_SHAPE_ROUND, CONTROLS_SHAPE_BORDERLESS); }
    public void setControlsShape(int v) { sp.edit().putInt("controls_shape", clamp(v, CONTROLS_SHAPE_ROUND, CONTROLS_SHAPE_BORDERLESS)).apply(); }
    public int controlsSpacing() { return clamp(sp.getInt("controls_spacing", CONTROLS_SPACING_NORMAL), CONTROLS_SPACING_COMPACT, CONTROLS_SPACING_WIDE); }
    public void setControlsSpacing(int v) { sp.edit().putInt("controls_spacing", clamp(v, CONTROLS_SPACING_COMPACT, CONTROLS_SPACING_WIDE)).apply(); }
    public int pauseBehavior() { return clamp(sp.getInt("pause_behavior", PAUSE_BEHAVIOR_KEEP), PAUSE_BEHAVIOR_KEEP, PAUSE_BEHAVIOR_SHORT); }
    public void setPauseBehavior(int v) { sp.edit().putInt("pause_behavior", clamp(v, PAUSE_BEHAVIOR_KEEP, PAUSE_BEHAVIOR_SHORT)).apply(); }
    public int reverseBehavior() { return clamp(sp.getInt("reverse_behavior", REVERSE_BEHAVIOR_DEFAULT), REVERSE_BEHAVIOR_DEFAULT, REVERSE_BEHAVIOR_INVISIBLE_UNTIL_EXIT); }
    public void setReverseBehavior(int v) { sp.edit().putInt("reverse_behavior", clamp(v, REVERSE_BEHAVIOR_DEFAULT, REVERSE_BEHAVIOR_INVISIBLE_UNTIL_EXIT)).apply(); }

    public int designPreset() { return remapDesignPreset(sp.getInt(KEY_DESIGN_PRESET, 0)); }
    public void setDesignPreset(int v) { sp.edit().putInt(KEY_DESIGN_PRESET, remapDesignPreset(v)).apply(); }

    private static int remapDesignPreset(int value) {
        int clamped = clamp(value, 0, 9);
        if (clamped == 8) return 7;
        return clamped;
    }

    public String lastTriggerPackage() { return sp.getString("last_trigger_package", ""); }
    public long lastTriggerAt() { return sp.getLong("last_trigger_at", 0L); }
    public void setLastTrigger(String pkg) {
        sp.edit()
                .putString("last_trigger_package", pkg == null ? "" : pkg)
                .putLong("last_trigger_at", System.currentTimeMillis())
                .apply();
    }

    public String lastSeenTrackPackage() { return sp.getString("last_seen_track_package", ""); }
    public String lastSeenTrackArtist() { return sp.getString("last_seen_track_artist", ""); }
    public String lastSeenTrackTitle() { return sp.getString("last_seen_track_title", ""); }
    public long lastSeenTrackAt() { return sp.getLong("last_seen_track_at", 0L); }
    public void setLastSeenTrack(String pkg, String artist, String title) {
        sp.edit()
                .putString("last_seen_track_package", pkg == null ? "" : pkg)
                .putString("last_seen_track_artist", artist == null ? "" : artist)
                .putString("last_seen_track_title", title == null ? "" : title)
                .putLong("last_seen_track_at", System.currentTimeMillis())
                .apply();
    }

    public String lastSystemWindowType() { return sp.getString("last_system_window_type", ""); }
    public long lastSystemWindowAt() { return sp.getLong("last_system_window_at", 0L); }
    public void setLastSystemWindow(String type) {
        sp.edit()
                .putString("last_system_window_type", type == null ? "" : type)
                .putLong("last_system_window_at", System.currentTimeMillis())
                .apply();
    }

    public boolean reverseActivePersisted() { return sp.getBoolean("reverse_active_persisted", false); }
    public String reverseActiveSource() { return sp.getString("reverse_active_source", ""); }
    public long reverseActiveAt() { return sp.getLong("reverse_active_at", 0L); }
    public void setReverseActivePersisted(boolean active, String source) {
        SharedPreferences.Editor e = sp.edit()
                .putBoolean("reverse_active_persisted", active)
                .putString("reverse_active_source", source == null ? "" : source)
                .putLong("reverse_active_at", active ? System.currentTimeMillis() : 0L);
        e.commit();
    }

    public boolean englishUi() {
        Locale locale;
        Configuration cfg = appContext.getResources().getConfiguration();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            locale = cfg.getLocales().isEmpty() ? Locale.getDefault() : cfg.getLocales().get(0);
        } else {
            locale = cfg.locale != null ? cfg.locale : Locale.getDefault();
        }
        String language = locale == null ? "" : locale.getLanguage();
        return !"ru".equalsIgnoreCase(language);
    }
    public void setEnglishUi(boolean v) { sp.edit().putBoolean(KEY_ENGLISH_UI, v).apply(); }

    private int detectCompatibilityMode() {
        if (looksLikeTopwayDevice()) return COMPATIBILITY_TOPWAY_TS10S;
        if (looksLikeMiuiDevice()) return COMPATIBILITY_XIAOMI_MIUI;
        return COMPATIBILITY_STANDARD;
    }

    private boolean looksLikeMiuiDevice() {
        String probe = buildProbe();
        return probe.contains("xiaomi")
                || probe.contains("redmi")
                || probe.contains("poco")
                || probe.contains("miui");
    }

    private boolean looksLikeTopwayDevice() {
        if (isInstalledPackage("com.dofun.variety")
                || isInstalledPackage("com.tw.service")
                || isInstalledPackage("com.tw.reverse")
                || isInstalledPackage("com.syu.carui")) {
            return true;
        }
        String probe = buildProbe();
        return probe.contains("topway")
                || probe.contains("ts10")
                || probe.contains("ts10s")
                || probe.contains("8227l")
                || probe.contains("dofun");
    }

    private boolean isInstalledPackage(String pkg) {
        try {
            appContext.getPackageManager().getApplicationInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String buildProbe() {
        return safeLower(Build.MANUFACTURER) + " "
                + safeLower(Build.BRAND) + " "
                + safeLower(Build.MODEL) + " "
                + safeLower(Build.DEVICE) + " "
                + safeLower(Build.PRODUCT) + " "
                + safeLower(Build.HARDWARE);
    }

    private static String safeLower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }

    public List<RecentTrack> recentTracks() {
        ArrayList<RecentTrack> out = new ArrayList<>();
        String raw = sp.getString(KEY_RECENT_TRACKS, "[]");
        try {
            JSONArray arr = new JSONArray(raw == null ? "[]" : raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                String artist = item.optString("artist", "");
                String title = item.optString("title", "");
                if (title.isEmpty() && artist.isEmpty()) continue;
                out.add(new RecentTrack(artist, title, item.optLong("at", 0L)));
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public void pushRecentTrack(String artist, String title) {
        String safeArtist = artist == null ? "" : artist.trim();
        String safeTitle = title == null ? "" : title.trim();
        if (safeArtist.isEmpty() && safeTitle.isEmpty()) return;
        try {
            List<RecentTrack> items = recentTracks();
            if (!items.isEmpty()) {
                RecentTrack last = items.get(items.size() - 1);
                if (last.title.equals(safeTitle) && last.artist.equals(safeArtist)) return;
            }
            items.add(new RecentTrack(safeArtist, safeTitle, System.currentTimeMillis()));
            while (items.size() > MAX_RECENT_TRACKS) items.remove(0);
            JSONArray arr = new JSONArray();
            for (RecentTrack item : items) {
                JSONObject obj = new JSONObject();
                obj.put("artist", item.artist);
                obj.put("title", item.title);
                obj.put("at", item.at);
                arr.put(obj);
            }
            sp.edit().putString(KEY_RECENT_TRACKS, arr.toString()).apply();
        } catch (Throwable ignored) {}
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    public static final class RecentTrack {
        public final String artist;
        public final String title;
        public final long at;

        public RecentTrack(String artist, String title, long at) {
            this.artist = artist == null ? "" : artist;
            this.title = title == null ? "" : title;
            this.at = at;
        }

        public String display() {
            if (!artist.isEmpty() && !title.isEmpty()) return artist + " - " + title;
            if (!title.isEmpty()) return title;
            return artist;
        }
    }
}
