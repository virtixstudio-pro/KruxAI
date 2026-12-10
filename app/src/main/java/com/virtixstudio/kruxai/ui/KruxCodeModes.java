package com.virtixstudio.kruxai.ui;

import android.content.Context;
import android.content.SharedPreferences;

import com.virtixstudio.kruxai.core.CodeTools;

/** Modes de permission de Krux Code, façon Claude Code : Demander, Auto (accepte les modifs), Plan (lecture seule). */
public final class KruxCodeModes {
    public static final int ASK = 0, AUTO = 1, PLAN = 2;

    private KruxCodeModes() { }

    private static SharedPreferences p(Context c) { return c.getSharedPreferences("krux_code_mode", Context.MODE_PRIVATE); }

    public static int get(Context c) { return p(c).getInt("mode", ASK); }

    public static void set(Context c, int m) { p(c).edit().putInt("mode", m).apply(); }

    public static String name(int m) { return m == AUTO ? "Auto" : m == PLAN ? "Plan" : "Demander"; }

    public static String hint(int m) {
        if (m == AUTO) return "les modifications sont appliquées sans te demander (suppressions et push toujours confirmés).";
        if (m == PLAN) return "lecture seule : Krux explore et propose un plan, sans rien modifier.";
        return "chaque modification t'est montrée avant d'être écrite.";
    }

    /** Vrai si le mode Plan interdit cette action. */
    public static boolean blocks(Context c, CodeTools.Call call) {
        if (get(c) != PLAN) return false;
        if (call.writes()) return true;
        String a = call.arg.trim();
        if (call.tool.equals("GITHUB")) return !(a.startsWith("repos") || a.startsWith("status") || a.startsWith("ci"));
        return false;
    }

    public static String blockedResult(CodeTools.Call call) {
        return "> " + call.label() + "\nBLOQUÉ : mode Plan (lecture seule). Ne modifie rien ; termine par ton plan détaillé et demande l'accord.\n\n";
    }
}
