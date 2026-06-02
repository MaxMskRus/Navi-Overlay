package com.navioverlay.car.core;

import android.content.Context;
import android.os.Build;
import android.graphics.Typeface;
import com.navioverlay.car.R;

public final class OverlayFonts {
    private OverlayFonts() {}

    private static final String[] NAMES = {
            "System Default",
            "Fractal",
            "Magnolia Script",
            "Rostov",
            "Comfortaa",
            "Rounded Sans Serif 7",
            "Rubik",
            "Ubuntu",
            "Black Ops One",
            "Bleeker Cyrillic",
            "Buduj Sans",
            "Daneehand Cyr",
            "Janda Manatee Solid Cyrillic",
            "Pixeloid Sans",
            "Rhythm and Jazz Decor",
            "Rubik Doodle Shadow",
            "Artist Nouveau",
            "Arturito Slab",
            "Arnold BocklinC",
            "Halo Grotesk",
            "Old Soviet",
            "Blackberry"
    };

    private static final int[] RES_IDS = {
            0,
            R.font.fractal_regular,
            R.font.magnolia_regular,
            R.font.rostov_regular,
            R.font.comfortaa_regular,
            R.font.rounded_sans_serif_7_regular,
            R.font.rubik_regular,
            R.font.ubuntu_regular,
            R.font.black_ops_one_rus_regular,
            R.font.bleeker_cyrillic,
            R.font.buduj_sans_trial_medium,
            R.font.daneehand_regular_cyr,
            R.font.janda_manatee_solid_cyrillic,
            R.font.pixeloid_sans,
            R.font.rhythm_and_jazz_decor,
            R.font.rubik_doodle_shadow_regular,
            R.font.artist_nouveau,
            R.font.arturito_slab_bold,
            R.font.arnold_bocklinc,
            R.font.halo_grotesk_regular,
            R.font.old_soviet,
            R.font.blackberry_normal
    };

    public static int count() {
        return NAMES.length;
    }

    public static String nameAt(int index) {
        return NAMES[safeIndex(index)];
    }

    public static Typeface resolve(Context context, int index, boolean bold) {
        int safe = safeIndex(index);
        Typeface base;
        if (RES_IDS[safe] == 0) {
            base = Typeface.DEFAULT;
        } else {
            try {
                base = Build.VERSION.SDK_INT >= 26
                        ? context.getResources().getFont(RES_IDS[safe])
                        : Typeface.DEFAULT;
            } catch (Throwable ignored) {
                base = Typeface.DEFAULT;
            }
        }
        if (base == null) base = Typeface.DEFAULT;
        if (RES_IDS[safe] == 0) {
            return Typeface.create(base, bold ? Typeface.BOLD : Typeface.NORMAL);
        }
        return base;
    }

    private static int safeIndex(int index) {
        if (index < 0 || index >= NAMES.length) return 0;
        return index;
    }

    public static int remapStoredIndex(int oldIndex) {
        switch (oldIndex) {
            case 0: return 0;
            case 1:
            case 2:
                return 0;
            case 3: return 1;
            case 4: return 2;
            case 5:
            case 6:
                return 0;
            case 7: return 3;
            case 8:
            case 9:
                return 0;
            case 10: return 4;
            case 11: return 5;
            case 12:
            case 13:
                return 0;
            case 14: return 6;
            case 15: return 7;
            case 16: return 0;
            case 17: return 8;
            case 18: return 9;
            case 19: return 10;
            case 20: return 0;
            case 21: return 11;
            case 22: return 12;
            case 23: return 13;
            case 24: return 14;
            case 25: return 0;
            case 26: return 15;
            case 27: return 16;
            case 28: return 17;
            case 29: return 18;
            case 30: return 19;
            case 31:
            case 32:
                return 0;
            case 33: return 20;
            case 34: return 21;
            case 35:
            case 36:
            case 37:
                return 0;
            case 38: return 22;
            default: return 0;
        }
    }

    public static int remapStoredIndexAfterRemovingHandvetica(int oldIndex) {
        if (oldIndex <= 11) return Math.max(0, oldIndex);
        if (oldIndex == 12) return 0;
        return Math.max(0, oldIndex - 1);
    }
}
