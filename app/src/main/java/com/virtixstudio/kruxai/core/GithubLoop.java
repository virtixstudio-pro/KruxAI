package com.virtixstudio.kruxai.core;

import android.content.Context;

import com.virtixstudio.kruxai.api.ApiClient;
import com.virtixstudio.kruxai.models.KruxModel;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Donne l'accès GitHub à n'importe quel écran qui envoie une demande à l'IA (chat, Studio) :
 * si la réponse est une ligne « GITHUB: commande », on l'exécute puis on renvoie le résultat à l'IA, jusqu'à 5 fois.
 */
public final class GithubLoop {

    private GithubLoop() { }

    public static final int MAX_STEPS = 5;

    private static final Pattern CALL = Pattern.compile("(?m)^\\s*GITHUB\\s*:\\s*(.+?)\\s*$");
    private static final Pattern WANTS = Pattern.compile("(?i)github|d[ée]p[ôo]ts?\\b|\\brepos?(sitor(y|ies))?\\b|\\bclon(e|er)\\b|\\bpush\\b|\\bcommit\\b|kruxai");

    public static final String PROMPT =
            "\n\nACCÈS GITHUB : tu peux agir sur les dépôts GitHub de l'utilisateur. Pour cela, réponds par UNE seule ligne qui commence par GITHUB: "
          + "suivie de la commande, sans aucun autre texte dans cette réponse. Commandes : repos (liste ses dépôts) | search mots-cles en anglais (dépôts open source avec licence) | clone proprietaire/depot | "
          + "create nom (dépôt privé) | status projet | push projet message | deconnecter. Le résultat te revient ensuite et tu peux enchaîner ou répondre. "
          + "Les projets clonés se retrouvent dans Krux Code. Ne demande jamais de jeton ni de mot de passe : la connexion s'ouvre toute seule. "
          + "Le dépôt de Krux est virtixstudio-pro/KruxAI.";

    /** Vrai si la demande parle de GitHub ou d'un dépôt (on n'ajoute alors les consignes qu'à ce moment-là). */
    public static boolean wants(String userText) {
        return userText != null && WANTS.matcher(userText).find();
    }

    /** Ce que l'écran doit fournir : un contexte, la fenêtre de connexion et la confirmation. Chaque méthode se charge du fil principal. */
    public interface Host {
        Context context();
        void connect(Runnable then, Runnable cancel);
        void confirm(String label, Runnable ok, Runnable no);
    }

    static String firstCall(String response) {
        if (response == null) return null;
        String r = response.replaceAll("(?s)<REFLEXION>.*?</REFLEXION>", "");
        Matcher m = CALL.matcher(r);
        return m.find() ? m.group(1).trim() : null;
    }

    public static ApiClient.ApiCallback wrap(final ApiClient.ApiCallback delegate, final Host host,
                                             final KruxModel model, final String system, final String user) {
        return new Step(delegate, host, model, system, user, 0);
    }

    private static final class Step implements ApiClient.ApiCallback {
        final ApiClient.ApiCallback delegate;
        final Host host;
        final KruxModel model;
        final String system, user;
        final int step;

        Step(ApiClient.ApiCallback d, Host h, KruxModel m, String s, String u, int n) {
            delegate = d; host = h; model = m; system = s; user = u; step = n;
        }

        @Override
        public void onSuccess(final String response, final String modelBrand) {
            final String arg = firstCall(response);
            if (arg == null || step >= MAX_STEPS) { delegate.onSuccess(response, modelBrand); return; }
            final String cmd = arg.contains(" ") ? arg.substring(0, arg.indexOf(' ')) : arg;
            final Runnable refuse = () -> next(arg, "REFUSÉ par la personne : propose autre chose ou arrête-toi.");
            final Runnable go = () -> new Thread(() -> {
                String out;
                try {
                    out = GithubAccess.run(host.context(), arg);
                } catch (Exception e) {
                    out = "ERREUR : " + e.getMessage();
                }
                next(arg, out);
            }, "krux-github").start();
            final boolean sure = cmd.equals("push") || cmd.equals("create") || cmd.equals("deconnecter");
            final Runnable proceed = sure ? () -> host.confirm("Krux veut exécuter : GITHUB: " + arg, go, refuse) : go;
            if (!cmd.equals("deconnecter") && GithubAccess.token(host.context()).isEmpty()) host.connect(proceed, refuse);
            else proceed.run();
        }

        private void next(String arg, String result) {
            String r = result == null ? "" : result;
            if (r.length() > 6000) r = r.substring(0, 6000) + "\n[…coupé]";
            String u = user + "\n\n> GITHUB: " + arg + "\n" + r
                    + "\n\nSuite : réponds à l'utilisateur avec ce résultat, ou fais UNE autre commande GITHUB.";
            ApiClient.sendRequest(model, system, u, new Step(delegate, host, model, system, u, step + 1));
        }

        @Override public void onError(String friendlyMessage) { delegate.onError(friendlyMessage); }
        @Override public void onCancelled() { delegate.onCancelled(); }
        @Override public void onPartialResponse(String response, String modelBrand) {
            if (firstCall(response) == null) delegate.onPartialResponse(response, modelBrand);
        }
        @Override public void onFallback() { delegate.onFallback(); }
        @Override public void onWaiting(int seconds) { delegate.onWaiting(seconds); }
        @Override public void onWebSearchStarted(String query) { delegate.onWebSearchStarted(query); }
        @Override public void onWebSearchFinished(List<com.virtixstudio.kruxai.models.SearchResult> results) { delegate.onWebSearchFinished(results); }
    }
}
