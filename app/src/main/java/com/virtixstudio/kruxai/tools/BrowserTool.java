package com.virtixstudio.kruxai.tools;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import com.virtixstudio.kruxai.R;
import com.virtixstudio.kruxai.ui.BrowserActivity;

/** Outil Navigateur : Krux lit la page ouverte ou ouvre un site. Jamais de mot de passe dans ce flux. */
public final class BrowserTool extends Tool {
    @Override public String id() { return "browser"; }
    @Override public String label() { return "Navigateur"; }
    @Override public int icon() { return R.drawable.ic_globe; }
    @Override public String desc() { return "Ouvrir un site et lire la page actuellement ouverte."; }
    @Override public String call() { return "NAVIGATEUR"; }
    @Override public String prompt() {
        return "NAVIGATEUR: voir lit la page actuellement ouverte dans le navigateur de l'utilisateur (titre, texte, liens). "
             + "NAVIGATEUR: ouvrir https://adresse ouvre un site puis le lit. Écris seulement cette ligne. "
             + "Ne demande jamais de mot de passe : la connexion au compte de Krux se fait toute seule.";
    }
    @Override public boolean wants(String text) {
        String s = text == null ? "" : text.toLowerCase();
        return s.contains("navigateur");
    }
    @Override public void open(Activity a) { a.startActivity(new Intent(a, BrowserActivity.class)); }

    @Override public String run(Context c, String arg) throws Exception {
        String a = arg == null ? "" : arg.trim();
        if (a.toLowerCase().startsWith("ouvrir")) {
            String u = a.substring(6).trim();
            if (!u.matches("(?i)^https?://.*")) return "ERREUR : adresse refusée (seulement http/https).";
            c.startActivity(new Intent(c, BrowserActivity.class).putExtra("url", u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Thread.sleep(4500);
        }
        String p = BrowserState.live();
        return p == null ? "ERREUR : aucun navigateur ouvert. Utilise NAVIGATEUR: ouvrir https://adresse" : p + "\n\n";
    }
}
