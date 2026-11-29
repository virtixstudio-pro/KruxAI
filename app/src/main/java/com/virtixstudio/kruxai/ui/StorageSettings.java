package com.virtixstudio.kruxai.ui;

import android.app.AlertDialog;
import android.content.Context;
import com.virtixstudio.kruxai.core.ProjectStore;
import com.virtixstudio.kruxai.core.WorkspaceStore;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Fenêtre « Stockage X / 20 Mo » : projets et fichiers par taille, suppression sur confirmation. */
public final class StorageSettings {
    private StorageSettings() {}

    public static void show(final Context ctx) {
        final List<File> items = new ArrayList<>();
        addAll(items, new File(ctx.getFilesDir(), "projects").listFiles());
        addAll(items, new File(ctx.getFilesDir(), "workspace").listFiles());
        Collections.sort(items, (x, y) -> Long.compare(ProjectStore.treeSize(y), ProjectStore.treeSize(x)));
        long total = 0;
        String[] labels = new String[items.size()];
        for (int i = 0; i < labels.length; i++) {
            File f = items.get(i);
            long s = ProjectStore.treeSize(f);
            total += s;
            labels[i] = (f.isDirectory() ? "Projet · " : "Fichier · ") + f.getName() + "  —  " + WorkspaceStore.sizeLabel(s);
        }
        AlertDialog.Builder d = new AlertDialog.Builder(ctx)
                .setTitle("Stockage " + WorkspaceStore.sizeLabel(total) + " / 20 Mo")
                .setPositiveButton("Fermer", null);
        if (labels.length == 0) d.setMessage("Rien à libérer.");
        else d.setItems(labels, (x, which) -> confirm(ctx, items.get(which)));
        d.show();
    }

    private static void addAll(List<File> out, File[] in) {
        if (in == null) return;
        for (File f : Arrays.asList(in)) if (!f.getName().startsWith(".")) out.add(f);
    }

    private static void confirm(final Context ctx, final File f) {
        new AlertDialog.Builder(ctx)
                .setTitle("Supprimer « " + f.getName() + " » ?")
                .setMessage(WorkspaceStore.sizeLabel(ProjectStore.treeSize(f)) + " seront libérés. Action définitive.")
                .setPositiveButton("Supprimer", (x, w) -> { ProjectStore.deleteTree(f); show(ctx); })
                .setNegativeButton("Annuler", (x, w) -> show(ctx))
                .show();
    }
}
