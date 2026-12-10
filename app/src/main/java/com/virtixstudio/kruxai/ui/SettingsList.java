package com.virtixstudio.kruxai.ui;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.virtixstudio.kruxai.R;

/** Style unique des écrans de réglages (Outils, Capacités) : listes groupées, pas une carte par élément. */
public final class SettingsList {
    public interface Pick { void on(int value); }

    public final int bg, tx, tx2, ac, fill, line;
    private final Context c;
    private final float d;
    private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    public SettingsList(Context c) {
        this.c = c;
        d = c.getResources().getDisplayMetrics().density;
        bg = KruxTheme.get(c, "bg");
        tx = KruxTheme.get(c, "text");
        tx2 = KruxTheme.get(c, "text2");
        ac = KruxTheme.get(c, "accent");
        fill = KruxTheme.get(c, "input");
        line = alpha(tx2, 0x33);
    }

    public int px(int dp) { return Math.round(dp * d); }
    public static int alpha(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    /** Écran complet aux couleurs du thème. Renvoie la colonne où ajouter le contenu. */
    public LinearLayout screen(final Activity a, String title) {
        a.getWindow().setStatusBarColor(bg);
        a.getWindow().setNavigationBarColor(bg);
        ScrollView sv = new ScrollView(c);
        sv.setBackgroundColor(bg);
        sv.setFillViewport(true);
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(px(16), px(8), px(16), px(32));
        root.addView(header(a, title));
        sv.addView(root);
        a.setContentView(sv);
        ViewCompat.setOnApplyWindowInsetsListener(sv, (v, w) -> {
            Insets i = w.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, i.top, 0, i.bottom);
            return w;
        });
        return root;
    }

    public View header(final Activity a, String title) {
        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, px(4), 0, px(4));
        ImageView back = new ImageView(c);
        back.setImageResource(R.drawable.ic_back_arrow);
        back.setColorFilter(tx);
        back.setPadding(px(8), px(8), px(8), px(8));
        back.setContentDescription("Retour");
        back.setOnClickListener(v -> a.finish());
        head.addView(back, new LinearLayout.LayoutParams(px(40), px(40)));
        TextView t = text(title, 20, tx);
        t.setTypeface(medium);
        t.setPadding(px(8), 0, 0, 0);
        head.addView(t);
        return head;
    }

    public TextView intro(String s) {
        TextView t = text(s, 14, tx2);
        t.setPadding(px(4), px(4), px(4), 0);
        return t;
    }

    public TextView section(String s) {
        TextView t = text(s, 13, tx2);
        t.setTypeface(medium);
        t.setPadding(px(4), px(22), px(4), px(8));
        return t;
    }

    public TextView note(String s) {
        TextView t = text(s, 13, tx2);
        t.setPadding(px(4), px(10), px(4), 0);
        return t;
    }

    public LinearLayout group() {
        LinearLayout g = new LinearLayout(c);
        g.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable b = new GradientDrawable();
        b.setColor(fill);
        b.setCornerRadius(KruxTheme.radiusDp(c) * d);
        g.setBackground(b);
        return g;
    }

    /** Ajoute une ligne au groupe, avec un trait fin aligné sur le texte. */
    public void add(LinearLayout group, View row) {
        if (group.getChildCount() > 0) {
            View div = new View(c);
            div.setBackgroundColor(line);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, px(1) / 2));
            lp.leftMargin = px(54);
            group.addView(div, lp);
        }
        group.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Une ligne : icône (0 = aucune), titre, sous-titre (facultatif), élément à droite (facultatif). */
    public LinearLayout row(int icon, String title, String sub, View end) {
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(56));
        row.setPadding(px(16), px(12), px(12), px(12));
        if (icon != 0) {
            ImageView iv = new ImageView(c);
            iv.setImageResource(icon);
            iv.setColorFilter(tx);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(22), px(22));
            lp.rightMargin = px(16);
            row.addView(iv, lp);
        }
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(title, 16, tx));
        if (sub != null && !sub.isEmpty()) {
            TextView t2 = text(sub, 13, tx2);
            t2.setMaxLines(3);
            t2.setEllipsize(TextUtils.TruncateAt.END);
            t2.setPadding(0, px(2), 0, 0);
            col.addView(t2);
        }
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
        cl.rightMargin = px(10);
        row.addView(col, cl);
        if (end != null) row.addView(end);
        return row;
    }

    /** Petit bouton contour (Connecter, Déconnecter…). */
    public TextView pill(String s, final Runnable onClick) {
        TextView b = text(s, 14, tx);
        b.setTypeface(medium);
        b.setPadding(px(14), px(7), px(14), px(7));
        GradientDrawable g = new GradientDrawable();
        g.setStroke(Math.max(1, px(1)), alpha(tx2, 0x66));
        g.setCornerRadius(px(100));
        b.setBackground(g);
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    public ImageView chevron() {
        ImageView iv = new ImageView(c);
        iv.setImageResource(R.drawable.ic_chevron_right);
        iv.setColorFilter(tx2);
        iv.setLayoutParams(new LinearLayout.LayoutParams(px(20), px(20)));
        return iv;
    }

    /** Choix segmenté (ex. 3 / 5 / 8 / 12). */
    public LinearLayout segmented(int[] values, int current, final Pick onPick) {
        final LinearLayout seg = new LinearLayout(c);
        seg.setPadding(px(3), px(3), px(3), px(3));
        GradientDrawable g = new GradientDrawable();
        g.setColor(alpha(tx2, 0x1F));
        g.setCornerRadius(px(100));
        seg.setBackground(g);
        for (final int v : values) {
            TextView o = text(String.valueOf(v), 14, tx);
            o.setGravity(Gravity.CENTER);
            o.setTypeface(medium);
            o.setPadding(0, px(7), 0, px(7));
            o.setTag(v);
            o.setOnClickListener(x -> { paint(seg, v); onPick.on(v); });
            seg.addView(o, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        paint(seg, current);
        return seg;
    }

    private void paint(LinearLayout seg, int sel) {
        for (int i = 0; i < seg.getChildCount(); i++) {
            TextView o = (TextView) seg.getChildAt(i);
            if ((Integer) o.getTag() == sel) {
                GradientDrawable g = new GradientDrawable();
                g.setColor(bg);
                g.setCornerRadius(px(100));
                o.setBackground(g);
                o.setTextColor(tx);
            } else {
                o.setBackground(null);
                o.setTextColor(tx2);
            }
        }
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }
}
