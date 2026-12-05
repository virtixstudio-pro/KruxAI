package com.virtixstudio.kruxai.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.virtixstudio.kruxai.models.SearchResult;

import java.util.ArrayList;
import java.util.List;

/** Feuille « Sources » : cartes numérotées aux couleurs du thème ; appui = ouvrir la page, pastille = lire en éco data. */
public final class SourcesSheet {

    private SourcesSheet() { }

    public static void show(final Context ctx, List<SearchResult> sources) {
        if (sources == null || sources.isEmpty()) return;
        final float d = ctx.getResources().getDisplayMetrics().density;
        final int text = KruxTheme.get(ctx, "text"), text2 = KruxTheme.get(ctx, "text2");
        final int card = KruxTheme.get(ctx, "input"), accent = KruxTheme.get(ctx, "accent");
        final int tint = (accent & 0x00FFFFFF) | 0x26000000;

        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Math.round(16 * d), Math.round(14 * d), Math.round(16 * d), Math.round(24 * d));

        LinearLayout head = new LinearLayout(ctx);
        head.setGravity(android.view.Gravity.CENTER_VERTICAL);
        head.setPadding(0, 0, 0, Math.round(12 * d));
        TextView title = new TextView(ctx);
        title.setText("Sources");
        title.setTextColor(text);
        title.setTextSize(18);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        head.addView(title);
        TextView count = new TextView(ctx);
        count.setText(String.valueOf(sources.size()));
        count.setTextColor(accent);
        count.setTextSize(12);
        count.setTypeface(null, android.graphics.Typeface.BOLD);
        count.setPadding(Math.round(9 * d), Math.round(2 * d), Math.round(9 * d), Math.round(2 * d));
        GradientDrawable cb = new GradientDrawable();
        cb.setColor(tint);
        cb.setCornerRadius(12 * d);
        count.setBackground(cb);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
        cp.leftMargin = Math.round(8 * d);
        head.addView(count, cp);
        col.addView(head);

        int n = 0;
        for (final SearchResult s : sources) {
            n++;
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(Math.round(12 * d), Math.round(12 * d), Math.round(12 * d), Math.round(12 * d));
            GradientDrawable g = new GradientDrawable();
            g.setColor(card);
            g.setCornerRadius(16 * d);
            row.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = Math.round(10 * d);
            row.setLayoutParams(lp);

            SourceStackView icon = new SourceStackView(ctx);
            List<String> one = new ArrayList<>();
            one.add(s.getDomain());
            icon.setDomains(one, 1);
            icon.setRingColor(card);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-2, -2);
            ip.rightMargin = Math.round(12 * d);
            ip.topMargin = Math.round(2 * d);
            row.addView(icon, ip);

            LinearLayout info = new LinearLayout(ctx);
            info.setOrientation(LinearLayout.VERTICAL);
            row.addView(info, new LinearLayout.LayoutParams(0, -2, 1f));

            TextView dom = new TextView(ctx);
            dom.setText(n + " · " + (s.getDomain() == null ? "web" : s.getDomain()));
            dom.setTextColor(text2);
            dom.setTextSize(11);
            info.addView(dom);

            TextView ti = new TextView(ctx);
            ti.setText(s.getTitle() == null || s.getTitle().isEmpty() ? "Source web" : s.getTitle());
            ti.setTextColor(text);
            ti.setTextSize(15);
            ti.setMaxLines(2);
            ti.setEllipsize(android.text.TextUtils.TruncateAt.END);
            ti.setTypeface(null, android.graphics.Typeface.BOLD);
            ti.setPadding(0, Math.round(2 * d), 0, 0);
            info.addView(ti);

            if (s.getSnippet() != null && !s.getSnippet().trim().isEmpty()) {
                TextView sn = new TextView(ctx);
                sn.setText(s.getSnippet().trim());
                sn.setTextColor(text2);
                sn.setTextSize(12);
                sn.setMaxLines(3);
                sn.setEllipsize(android.text.TextUtils.TruncateAt.END);
                sn.setLineSpacing(0, 1.15f);
                sn.setPadding(0, Math.round(4 * d), 0, 0);
                info.addView(sn);
            }

            final String u = s.getUrl();
            final boolean ok = u != null && (u.startsWith("https://") || u.startsWith("http://"));
            if (ok) {
                TextView eco = new TextView(ctx);
                eco.setText("Lire en éco data");
                eco.setTextColor(accent);
                eco.setTextSize(12);
                eco.setTypeface(null, android.graphics.Typeface.BOLD);
                eco.setPadding(Math.round(10 * d), Math.round(5 * d), Math.round(10 * d), Math.round(5 * d));
                GradientDrawable eb = new GradientDrawable();
                eb.setColor(tint);
                eb.setCornerRadius(14 * d);
                eco.setBackground(eb);
                LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(-2, -2);
                ep.topMargin = Math.round(8 * d);
                eco.setOnClickListener(v -> {
                    try {
                        Intent i = new Intent(ctx, BrowserActivity.class).putExtra("url", u);
                        if (!(ctx instanceof android.app.Activity)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        ctx.startActivity(i);
                    } catch (Exception ignored) { }
                });
                info.addView(eco, ep);
            }

            row.setOnClickListener(v -> {
                try { if (ok) LinkOpener.open(ctx, u); } catch (Exception ignored) { }
            });
            col.addView(row);
        }

        ScrollView sv = new ScrollView(ctx);
        sv.setBackgroundColor(Color.TRANSPARENT);
        sv.addView(col);
        BottomSheetDialog dialog = new BottomSheetDialog(ctx);
        dialog.setContentView(sv);
        dialog.show();
        KruxTheme.skin(dialog, ctx);
    }
}
