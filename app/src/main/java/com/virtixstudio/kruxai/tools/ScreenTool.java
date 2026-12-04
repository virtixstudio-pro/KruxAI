package com.virtixstudio.kruxai.tools;

import android.app.Activity;
import android.content.Intent;
import android.widget.Toast;

/** Outil qui ouvre simplement un écran de l'app (Krux Code, Fichiers…). Krux ne l'appelle pas lui-même. */
public final class ScreenTool extends Tool {
    private final String id, label, desc, soon;
    private final int icon;
    private final Class<?> target;

    public ScreenTool(String id, String label, int icon, String desc, Class<?> target, String soon) {
        this.id = id; this.label = label; this.icon = icon; this.desc = desc; this.target = target; this.soon = soon;
    }

    @Override public String id() { return id; }
    @Override public String label() { return label; }
    @Override public int icon() { return icon; }
    @Override public String desc() { return desc; }
    @Override public String actionLabel() { return target == null ? "Bientôt" : "Ouvrir"; }
    @Override public void open(Activity a) {
        if (target != null) a.startActivity(new Intent(a, target));
        else Toast.makeText(a, soon == null ? "Bientôt" : soon, Toast.LENGTH_SHORT).show();
    }
}
