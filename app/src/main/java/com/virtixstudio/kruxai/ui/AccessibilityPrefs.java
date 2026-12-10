package com.virtixstudio.kruxai.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

/** Préférences d'accessibilité : taille du texte, contraste élevé, animations réduites. */
public final class AccessibilityPrefs {
    private AccessibilityPrefs() {}

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences("krux_a11y", Context.MODE_PRIVATE);
    }

    public static int textPercent(Context c) { return p(c).getInt("text", 100); }
    public static void setTextPercent(Context c, int v) { p(c).edit().putInt("text", v).apply(); }
    public static int nextTextPercent(Context c) {
        int v = textPercent(c);
        return v < 115 ? 115 : (v < 130 ? 130 : 100);
    }

    public static boolean highContrast(Context c) { return p(c).getBoolean("contrast", false); }
    public static void setHighContrast(Context c, boolean on) { p(c).edit().putBoolean("contrast", on).apply(); }

    public static boolean reduceMotion(Context c) { return p(c).getBoolean("motion", false); }
    public static void setReduceMotion(Context c, boolean on) { p(c).edit().putBoolean("motion", on).apply(); }

    /** À appeler dans attachBaseContext de chaque écran pour appliquer la taille du texte. */
    public static Context wrap(Context base) {
        int v = textPercent(base);
        if (v == 100) return base;
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        cfg.fontScale = cfg.fontScale * v / 100f;
        return base.createConfigurationContext(cfg);
    }
}
