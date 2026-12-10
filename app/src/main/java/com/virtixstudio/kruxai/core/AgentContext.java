package com.virtixstudio.kruxai.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Contexte de l'agent : au lieu de couper les observations au milieu, on garde les derniers résultats en entier
 * et un résumé d'une ou deux lignes de chaque étape plus ancienne (comme la compaction de Claude Code).
 */
public final class AgentContext {
    private AgentContext() { }

    public static String fit(String obs, int max) {
        if (obs == null || obs.length() <= max) return obs;
        List<String> blocks = new ArrayList<>();
        int start = 0;
        while (true) {
            int i = obs.indexOf("\n\n> ", start);
            if (i < 0) { blocks.add(obs.substring(start)); break; }
            blocks.add(obs.substring(start, i + 2));
            start = i + 2;
        }
        int fullBudget = max * 3 / 4;
        int used = 0, firstFull = blocks.size();
        for (int k = blocks.size() - 1; k >= 0; k--) {
            int len = blocks.get(k).length();
            if (used + len > fullBudget && firstFull < blocks.size()) break;
            used += len;
            firstFull = k;
        }
        StringBuilder full = new StringBuilder();
        for (int k = firstFull; k < blocks.size(); k++) full.append(blocks.get(k));
        if (full.length() > fullBudget) {
            full.setLength(fullBudget);
            full.append("\n[… coupé : relis la suite avec LIRE chemin:ligne]\n\n");
        }
        List<String> sum = new ArrayList<>();
        for (int k = 0; k < firstFull; k++) sum.add(summary(blocks.get(k)));
        int room = max - full.length() - 120;
        int dropped = 0;
        int total = 0;
        for (String s : sum) total += s.length();
        while (!sum.isEmpty() && total > room) { total -= sum.remove(0).length(); dropped++; }
        StringBuilder out = new StringBuilder();
        if (!sum.isEmpty() || dropped > 0) {
            out.append("ÉTAPES PRÉCÉDENTES (résumé)");
            if (dropped > 0) out.append(", ").append(dropped).append(" plus anciennes omises");
            out.append(" :\n");
            for (String s : sum) out.append(s);
            out.append("\nDERNIERS RÉSULTATS :\n");
        }
        return out.append(full).toString();
    }

    private static String summary(String block) {
        String[] ls = block.trim().split("\n");
        StringBuilder sb = new StringBuilder("- ");
        sb.append(cut(ls[0]));
        if (ls.length > 1) sb.append(" → ").append(cut(ls[1]));
        return sb.append('\n').toString();
    }

    private static String cut(String s) {
        s = s.trim();
        return s.length() > 150 ? s.substring(0, 150) + "…" : s;
    }
}
