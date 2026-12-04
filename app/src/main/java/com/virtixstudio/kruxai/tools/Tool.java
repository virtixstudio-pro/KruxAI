package com.virtixstudio.kruxai.tools;

import android.app.Activity;
import android.content.Context;

/** Un outil de Krux : GitHub, Fichiers, Krux Code… L'écran Outils, le menu @ et le routeur lisent tous cette même description. */
public abstract class Tool {
    public abstract String id();
    public abstract String label();
    public abstract int icon();
    public abstract String desc();

    /** Nom d'appel que Krux écrit en début de ligne (ex. GITHUB). Null si Krux ne peut pas l'appeler. */
    public String call() { return null; }
    /** Consignes courtes ajoutées au prompt quand l'outil est actif. */
    public String prompt() { return ""; }
    /** Vrai si le message parle de cet outil (l'active alors pour toute la conversation). */
    public boolean wants(String text) { return false; }

    public boolean connected(Context c) { return true; }
    public void connect(Activity a, Runnable then, Runnable cancel) { then.run(); }
    public void disconnect(Context c) { }
    public boolean needsConnection(String arg) { return true; }
    public boolean needsConfirm(String arg) { return false; }
    public String run(Context c, String arg) throws Exception { return "ERREUR : cet outil n'a pas d'action"; }

    public String actionLabel() { return "Ouvrir"; }
    public void open(Activity a) { }
}
