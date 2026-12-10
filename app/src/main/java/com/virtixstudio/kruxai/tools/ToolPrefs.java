package com.virtixstudio.kruxai.tools;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** Quels outils sont actifs : par défaut (réglage de l'écran Outils) ou pour une conversation précise. */
public final class ToolPrefs {
    private ToolPrefs() { }

    private static SharedPreferences p(Context c) { return c.getSharedPreferences("krux_tools", Context.MODE_PRIVATE); }

    public static boolean defaultOn(Context c, String id) { return p(c).getBoolean("default:" + id, id.equals("fetch")); }

    public static void setDefault(Context c, String id, boolean on) { p(c).edit().putBoolean("default:" + id, on).apply(); }

    public static boolean sessionOn(Context c, String session, String id) {
        if (session == null) return false;
        return p(c).getStringSet("sess:" + id, new HashSet<String>()).contains(session);
    }

    public static void setSession(Context c, String session, String id, boolean on) {
        if (session == null) return;
        Set<String> s = new HashSet<>(p(c).getStringSet("sess:" + id, new HashSet<String>()));
        if (on) {
            if (s.size() > 200) s.clear();
            s.add(session);
        } else {
            s.remove(session);
        }
        p(c).edit().putStringSet("sess:" + id, s).apply();
    }
}
