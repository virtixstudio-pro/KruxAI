package com.virtixstudio.kruxai.tools;

import java.util.LinkedHashMap;
import java.util.Map;

/** Détail (requête et réponse) des étapes d'outil de Krux, gardé en mémoire pour la feuille « Résumé ». */
public final class StepDetails {
    private StepDetails() { }

    private static final Map<String, Map<String, String[]>> BY_MESSAGE =
            new LinkedHashMap<String, Map<String, String[]>>() {
                @Override protected boolean removeEldestEntry(Map.Entry<String, Map<String, String[]>> e) {
                    return size() > 40;
                }
            };

    public static synchronized void put(String messageId, String label, String request, String response) {
        if (messageId == null || label == null) return;
        Map<String, String[]> m = BY_MESSAGE.get(messageId);
        if (m == null) { m = new LinkedHashMap<>(); BY_MESSAGE.put(messageId, m); }
        String r = response == null ? "" : response;
        if (r.length() > 6000) r = r.substring(0, 6000) + "\n[…coupé]";
        m.put(label, new String[]{request == null ? "" : request, r});
    }

    /** {requête, réponse} ou null s'il n'y a pas de détail pour cette étape. */
    public static synchronized String[] get(String messageId, String label) {
        Map<String, String[]> m = messageId == null ? null : BY_MESSAGE.get(messageId);
        return m == null ? null : m.get(label);
    }
}
