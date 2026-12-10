package com.virtixstudio.kruxai.tools;

import android.content.Context;

import com.virtixstudio.kruxai.api.ApiClient;
import com.virtixstudio.kruxai.models.KruxModel;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Aiguille les appels d'outils de Krux : choisit les outils actifs, exécute, renvoie le résultat, limite les étapes. */
public final class ToolRouter {
    private ToolRouter() { }

    public static final int MAX_STEPS = 5;
    private static final Pattern CALL = Pattern.compile("(?m)^\\s*([A-Z][A-Z_]{1,20})\\s*:\\s*(.+?)\\s*$");

    /** Ce que l'écran doit fournir : un contexte, la connexion d'un outil et la confirmation. Chaque méthode se charge du fil principal. */
    public interface Host {
        Context context();
        void connect(Tool t, Runnable then, Runnable cancel);
        void confirm(String label, Runnable ok, Runnable no);
        /** Appelé quand un outil a fini : permet d'afficher l'étape et son détail dans le Résumé. */
        default void onToolStep(Tool t, String arg, String result) { }
    }

    /** Outils à proposer à Krux pour ce message : actifs par défaut, déjà actifs dans la conversation, ou cités maintenant (alors retenus). */
    public static List<Tool> active(Context c, String session, String text) {
        List<Tool> out = new ArrayList<>();
        for (Tool t : ToolRegistry.all()) {
            if (t.call() == null) continue;
            boolean on = ToolPrefs.defaultOn(c, t.id()) || ToolPrefs.sessionOn(c, session, t.id());
            if (!on && t.wants(text)) {
                ToolPrefs.setSession(c, session, t.id(), true);
                on = true;
            }
            if (on) out.add(t);
        }
        return out;
    }

    public static String prompt(List<Tool> tools) {
        StringBuilder sb = new StringBuilder();
        for (Tool t : tools) sb.append("\n\n").append(t.prompt());
        return sb.toString();
    }

    static final class Found {
        final Tool tool;
        final String arg;
        Found(Tool t, String a) { tool = t; arg = a; }
    }

    static String blockArg(String r, Matcher m) { String a = m.group(2).trim(); if (!a.startsWith("```")) return a; int e = r.indexOf("```", m.end()); return (e < 0 ? r.substring(m.end()) : r.substring(m.end(), e)).trim(); }

    static Found find(String response, List<Tool> tools) {
        if (response == null) return null;
        String r = response.replaceAll("(?s)<REFLEXION>.*?</REFLEXION>", "");
        Matcher m = CALL.matcher(r);
        while (m.find()) {
            for (Tool t : tools) if (m.group(1).equals(t.call())) return new Found(t, blockArg(r, m));
        }
        return null;
    }

    public static ApiClient.ApiCallback wrap(final ApiClient.ApiCallback delegate, final Host host, final KruxModel model,
                                             final String system, final String user, final List<Tool> tools) {
        return new Step(delegate, host, model, system, user, tools, 0);
    }

    private static final class Step implements ApiClient.ApiCallback {
        final ApiClient.ApiCallback delegate;
        final Host host;
        final KruxModel model;
        final String system, user;
        final List<Tool> tools;
        final int step;

        Step(ApiClient.ApiCallback d, Host h, KruxModel m, String s, String u, List<Tool> t, int n) {
            delegate = d; host = h; model = m; system = s; user = u; tools = t; step = n;
        }

        @Override
        public void onSuccess(final String response, final String modelBrand) {
            final Found f = find(response, tools);
            if (f == null || step >= MAX_STEPS) { delegate.onSuccess(response, modelBrand); return; }
            final Tool t = f.tool;
            final String arg = f.arg;
            final Runnable refuse = () -> next(f, "REFUSÉ par la personne : propose autre chose ou arrête-toi.");
            final Runnable go = () -> new Thread(() -> {
                String out;
                try {
                    out = t.run(host.context(), arg);
                } catch (Exception e) {
                    out = "ERREUR : " + e.getMessage();
                }
                host.onToolStep(t, arg, out);
                next(f, out);
            }, "krux-tool").start();
            final Runnable proceed = t.needsConfirm(arg)
                    ? () -> host.confirm("Krux veut exécuter : " + t.call() + ": " + arg, go, refuse) : go;
            if (t.needsConnection(arg) && !t.connected(host.context())) host.connect(t, proceed, refuse);
            else proceed.run();
        }

        private void next(Found f, String result) {
            String r = result == null ? "" : result;
            if (r.length() > 6000) r = r.substring(0, 6000) + "\n[…coupé]";
            String u = user + "\n\n> " + f.tool.call() + ": " + f.arg + "\n" + r
                    + "\n\nSuite : réponds à l'utilisateur avec ce résultat, ou fais UNE autre commande d'outil.";
            ApiClient.sendRequest(model, system, u, new Step(delegate, host, model, system, u, tools, step + 1));
        }

        @Override public void onError(String friendlyMessage) { delegate.onError(friendlyMessage); }
        @Override public void onCancelled() { delegate.onCancelled(); }
        @Override public void onPartialResponse(String response, String modelBrand) {
            if (find(response, tools) == null) delegate.onPartialResponse(response, modelBrand);
        }
        @Override public void onFallback() { delegate.onFallback(); }
        @Override public void onWaiting(int seconds) { delegate.onWaiting(seconds); }
        @Override public void onWebSearchStarted(String query) { delegate.onWebSearchStarted(query); }
        @Override public void onWebSearchFinished(List<com.virtixstudio.kruxai.models.SearchResult> results) { delegate.onWebSearchFinished(results); }
    }
}
