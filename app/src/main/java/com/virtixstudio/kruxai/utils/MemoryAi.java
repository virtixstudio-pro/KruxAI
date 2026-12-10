package com.virtixstudio.kruxai.utils;

import com.virtixstudio.kruxai.api.ApiClient;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Deuxième passe de mémoire : quand les motifs fixes de MemoryExtractor ne trouvent rien, un petit
 * modèle (ApiClient.sendQuiet, moteurs économes) extrait au plus 3 faits durables du message.
 * Porte d'entrée stricte pour économiser le quota ; santé, argent, mineur et âge sont écartés.
 */
public final class MemoryAi {
    private MemoryAi() { }

    public interface Result { void facts(List<String> facts); }

    private static final long GAP_MS = 20000L;
    private static long last;

    private static final Pattern CUE = Pattern.compile(
            "(?i)(\\bje\\b|\\bj['’]|\\bmon\\b|\\bma\\b|\\bmes\\b|\\bmoi\\b|\\bi\\b|\\bi['’]m\\b|\\bmy\\b)");
    private static final Pattern AGE_OR_MINOR = Pattern.compile(
            "(?i)(\\b\\d{1,2}\\s*(ans|years?)\\b|\\bmineur|\\bcoll[eè]ge|\\blyc[eé]e|\\bterminale\\b|\\bminor\\b)");

    private static final String SYSTEM =
            "Tu extrais les faits DURABLES et utiles sur l'utilisateur à partir d'un seul message de chat. "
            + "Réponds UNIQUEMENT par un tableau JSON de phrases courtes en français, à la troisième personne "
            + "(exemples : \"veut devenir astronaute\", \"apprend le C++\"). Maximum 3. "
            + "N'inclus jamais : santé, argent, mots de passe, adresses, téléphone, âge, école ou classe, "
            + "ni rien qui indique que la personne est mineure. Ignore les questions, les ordres ponctuels et l'humeur du moment. "
            + "S'il n'y a rien de durable, réponds [] .";

    /** Porte d'entrée : message assez long, à la première personne, et pas plus d'un appel toutes les 20 s. */
    public static boolean worthAsking(String msg) {
        if (msg == null) return false;
        int n = msg.trim().length();
        if (n < 25 || n > 600) return false;
        if (!CUE.matcher(msg).find()) return false;
        return System.currentTimeMillis() - last > GAP_MS;
    }

    public static void ask(String msg, final Result cb) {
        last = System.currentTimeMillis();
        ApiClient.sendQuiet(SYSTEM, msg, r -> cb.facts(parse(r)));
    }

    static List<String> parse(String r) {
        List<String> out = new ArrayList<>();
        if (r == null) return out;
        int a = r.indexOf('['), b = r.lastIndexOf(']');
        if (a < 0 || b <= a) return out;
        try {
            JSONArray arr = new JSONArray(r.substring(a, b + 1));
            for (int i = 0; i < arr.length() && out.size() < 3; i++) {
                String f = arr.optString(i, "").trim();
                if (f.length() < 4 || f.length() > 160) continue;
                if (MemoryExtractor.isSensitive(f) || AGE_OR_MINOR.matcher(f).find()) continue;
                if (!out.contains(f)) out.add(f);
            }
        } catch (Exception ignored) { }
        return out;
    }
}
