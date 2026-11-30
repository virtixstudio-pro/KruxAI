package com.virtixstudio.kruxai.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import com.virtixstudio.kruxai.R;
import com.virtixstudio.kruxai.core.ProjectStore;
import com.virtixstudio.kruxai.core.WorkspaceStore;
import java.io.File;
import java.util.*;

/** Fenêtre « Stockage » : jauge, projets et fichiers par taille, suppression sur confirmation. */
public final class StorageSettings {
    private static final long QUOTA = 10L * 1024 * 1024;
    private StorageSettings() {}

    private static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    private static GradientDrawable pill(Context c, int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, r));
        return g;
    }

    private static TextView tv(Context c, String s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        return t;
    }

    public static void show(final Context ctx) {
        int bg = KruxTheme.get(ctx, "bg"), tx = KruxTheme.get(ctx, "text"), tx2 = KruxTheme.get(ctx, "text2");
        int accent = KruxTheme.get(ctx, "accent"), track = KruxTheme.get(ctx, "input");
        final List<File> items = new ArrayList<>();
        for (String dir : new String[]{"projects", "workspace"}) {
            File[] fs = new File(ctx.getFilesDir(), dir).listFiles();
            if (fs != null) for (File f : fs) if (!f.getName().startsWith(".")) items.add(f);
        }
        Collections.sort(items, (x, y) -> Long.compare(ProjectStore.treeSize(y), ProjectStore.treeSize(x)));
        long total = 0;
        long[] sz = new long[items.size()];
        for (int i = 0; i < sz.length; i++) { sz[i] = ProjectStore.treeSize(items.get(i)); total += sz[i]; }

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(ctx, 22), dp(ctx, 22), dp(ctx, 22), dp(ctx, 8));
        root.addView(tv(ctx, "Stockage", 20, tx));
        TextView sub = tv(ctx, WorkspaceStore.sizeLabel(total) + " utilisés sur " + WorkspaceStore.sizeLabel(QUOTA), 14, tx2);
        sub.setPadding(0, dp(ctx, 4), 0, dp(ctx, 14));
        root.addView(sub);

        float ratio = Math.min(1f, total / (float) QUOTA);
        FrameLayout bar = new FrameLayout(ctx);
        bar.setBackground(pill(ctx, track, 4));
        View fill = new View(ctx);
        fill.setBackground(pill(ctx, ratio > 0.9f ? Color.rgb(224, 102, 94) : accent, 4));
        int barW = ctx.getResources().getDisplayMetrics().widthPixels - dp(ctx, 92);
        bar.addView(fill, new FrameLayout.LayoutParams(Math.max(ratio > 0 ? dp(ctx, 8) : 0, Math.round(barW * ratio)), -1));
        root.addView(bar, new LinearLayout.LayoutParams(-1, dp(ctx, 8)));

        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);
        final AlertDialog[] dlg = new AlertDialog[1];
        if (items.isEmpty()) {
            TextView e = tv(ctx, "Rien à libérer.", 15, tx2);
            e.setPadding(0, dp(ctx, 24), 0, dp(ctx, 16));
            list.addView(e);
        }
        for (int i = 0; i < items.size(); i++) {
            final File f = items.get(i);
            LinearLayout row = new LinearLayout(ctx);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(ctx, 12), 0, dp(ctx, 12));
            LinearLayout col = new LinearLayout(ctx);
            col.setOrientation(LinearLayout.VERTICAL);
            TextView name = tv(ctx, f.getName(), 15, tx);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            col.addView(name);
            col.addView(tv(ctx, (f.isDirectory() ? "Projet" : "Fichier") + " · " + WorkspaceStore.sizeLabel(sz[i]), 13, tx2));
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView del = new TextView(ctx);
            UiIcons.left(del, R.drawable.ic_line_trash, tx2, 20, 0);
            del.setPadding(dp(ctx, 12), dp(ctx, 8), 0, dp(ctx, 8));
            del.setContentDescription("Supprimer");
            del.setOnClickListener(v -> { dlg[0].dismiss(); confirm(ctx, f); });
            row.addView(del);
            list.addView(row);
        }
        ScrollView sv = new ScrollView(ctx);
        sv.addView(list);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(ctx, 10);
        root.addView(sv, lp);

        AlertDialog d = new AlertDialog.Builder(ctx).setView(root).setPositiveButton("Fermer", null).create();
        dlg[0] = d;
        d.getWindow().setBackgroundDrawable(pill(ctx, bg, 20));
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(accent);
    }

    private static void confirm(final Context ctx, final File f) {
        AlertDialog d = new AlertDialog.Builder(ctx)
                .setTitle("Supprimer « " + f.getName() + " » ?")
                .setMessage(WorkspaceStore.sizeLabel(ProjectStore.treeSize(f)) + " seront libérés. Action définitive.")
                .setPositiveButton("Supprimer", (x, w) -> { ProjectStore.deleteTree(f); show(ctx); })
                .setNegativeButton("Annuler", (x, w) -> show(ctx))
                .create();
        d.getWindow().setBackgroundDrawable(pill(ctx, KruxTheme.get(ctx, "bg"), 20));
        d.show();
    }
}
