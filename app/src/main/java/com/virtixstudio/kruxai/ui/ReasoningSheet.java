package com.virtixstudio.kruxai.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.virtixstudio.kruxai.tools.StepDetails;

import java.util.ArrayList;
import java.util.List;

/** Feuille « Résumé » : ligne de temps des étapes de Krux, avec Requête/Réponse pour les étapes d'outil. */
public final class ReasoningSheet {
    private static final class Item { boolean tool; String text; }

    private final Context ctx;
    private final String messageId;
    private final int sheet, page, text, text2;
    private final List<Item> items = new ArrayList<>();
    private final int maxH;
    private Dialog d;
    private TextView title;
    private ImageView nav;
    private FrameLayout body;
    private boolean inDetail;

    private ReasoningSheet(Context c, String reasoning, String messageId) {
        this.ctx = c;
        this.messageId = messageId;
        sheet = KruxTheme.get(c, "input");
        page = KruxTheme.get(c, "bg");
        text = KruxTheme.get(c, "text");
        text2 = KruxTheme.get(c, "text2");
        maxH = Math.round(c.getResources().getDisplayMetrics().heightPixels * 0.62f);
        parse(reasoning);
    }

    public static void show(Context ctx, String reasoning, boolean live, String messageId) {
        if (reasoning == null || reasoning.trim().isEmpty()) return;
        new ReasoningSheet(ctx, reasoning, messageId).open();
    }

    private static int alpha(int c, int a) { return (c & 0x00FFFFFF) | (a << 24); }

    private int dp(int v) { return Math.round(v * ctx.getResources().getDisplayMetrics().density); }

    private void parse(String reasoning) {
        int cut = reasoning.indexOf('\u200B');
        String actions = cut < 0 ? reasoning : reasoning.substring(0, cut);
        String thought = cut < 0 ? "" : reasoning.substring(cut + 1).replace('\u200B', '\n');
        for (String line : actions.split("\n")) {
            String s = line.trim();
            if (s.isEmpty()) continue;
            Item it = new Item();
            if (s.startsWith("• ") || s.startsWith("✓ ")) { it.tool = true; it.text = s.substring(2).trim(); }
            else { it.tool = false; it.text = s; }
            items.add(it);
        }
        for (String line : thought.split("\n")) {
            String s = line.trim();
            if (s.isEmpty()) continue;
            Item it = new Item();
            it.text = s;
            items.add(it);
        }
    }

    private final class CappedScroll extends ScrollView {
        CappedScroll(Context c) { super(c); }
        @Override protected void onMeasure(int w, int h) {
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST));
        }
    }

    private void open() {
        d = new Dialog(ctx);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(sheet);
        float r = dp(24);
        shape.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        root.setBackground(shape);
        root.setPadding(dp(20), dp(10), dp(20), dp(24));

        View handle = new View(ctx);
        GradientDrawable hs = new GradientDrawable();
        hs.setColor(alpha(text2, 120));
        hs.setCornerRadius(dp(3));
        handle.setBackground(hs);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(40), dp(5));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(handle, hlp);

        FrameLayout head = new FrameLayout(ctx);
        nav = new ImageView(ctx);
        nav.setColorFilter(text);
        nav.setPadding(dp(8), dp(8), dp(8), dp(8));
        nav.setOnClickListener(v -> { if (inDetail) showMain(); else d.dismiss(); });
        head.addView(nav, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.START | Gravity.CENTER_VERTICAL));
        title = new TextView(ctx);
        title.setTextColor(text);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        tlp.leftMargin = dp(52);
        tlp.rightMargin = dp(52);
        head.addView(title, tlp);
        LinearLayout.LayoutParams headLp = new LinearLayout.LayoutParams(-1, dp(56));
        headLp.topMargin = dp(10);
        root.addView(head, headLp);

        body = new FrameLayout(ctx);
        root.addView(body, new LinearLayout.LayoutParams(-1, -2));

        d.setContentView(root);
        d.setCanceledOnTouchOutside(true);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.6f);
        }
        showMain();
        d.show();
    }

    private void showMain() {
        inDetail = false;
        title.setText("Résumé");
        nav.setImageResource(com.virtixstudio.kruxai.R.drawable.ic_line_close);
        nav.setContentDescription("Fermer");
        body.removeAllViews();
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(4), dp(12), dp(4), 0);
        for (int i = 0; i < items.size(); i++) col.addView(row(items.get(i), i == 0, i == items.size() - 1));
        ScrollView sv = new CappedScroll(ctx);
        sv.addView(col);
        body.addView(sv);
    }

    private View row(final Item it, boolean first, boolean last) {
        final String[] det = it.tool ? StepDetails.get(messageId, it.text) : null;
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);

        FrameLayout left = new FrameLayout(ctx);
        if (items.size() > 1) {
            View line = new View(ctx);
            line.setBackgroundColor(alpha(text2, 90));
            FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(dp(2), -1, Gravity.CENTER_HORIZONTAL | Gravity.TOP);
            if (first) llp.topMargin = dp(14);
            if (last) llp.height = dp(14);
            left.addView(line, llp);
        }
        if (it.tool) {
            ImageView ic = new ImageView(ctx);
            ic.setImageResource(com.virtixstudio.kruxai.R.drawable.ic_line_tools);
            ic.setColorFilter(text);
            ic.setPadding(dp(4), dp(4), dp(4), dp(4));
            GradientDrawable gb = new GradientDrawable();
            gb.setColor(sheet);
            gb.setStroke(dp(2), text);
            gb.setCornerRadius(dp(6));
            ic.setBackground(gb);
            FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER_HORIZONTAL | Gravity.TOP);
            ilp.topMargin = dp(1);
            left.addView(ic, ilp);
        } else {
            View dot = new View(ctx);
            GradientDrawable ds = new GradientDrawable();
            ds.setShape(GradientDrawable.OVAL);
            ds.setColor(text2);
            dot.setBackground(ds);
            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(dp(10), dp(10), Gravity.CENTER_HORIZONTAL | Gravity.TOP);
            dlp.topMargin = dp(9);
            left.addView(dot, dlp);
        }
        row.addView(left, new LinearLayout.LayoutParams(dp(30), -1));

        TextView t = new TextView(ctx);
        t.setText(it.text);
        t.setTextColor(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, it.tool ? 16 : 15);
        if (it.tool) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setLineSpacing(0f, 1.15f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
        tlp.leftMargin = dp(14);
        tlp.bottomMargin = dp(20);
        row.addView(t, tlp);

        if (det != null) {
            ImageView chev = new ImageView(ctx);
            chev.setImageResource(com.virtixstudio.kruxai.R.drawable.ic_chevron_right);
            chev.setColorFilter(text2);
            row.addView(chev, new LinearLayout.LayoutParams(dp(24), dp(24)));
            row.setClickable(true);
            row.setOnClickListener(v -> showDetail(it.text, det));
        }
        return row;
    }

    private void showDetail(String label, String[] det) {
        inDetail = true;
        title.setText(label);
        nav.setImageResource(com.virtixstudio.kruxai.R.drawable.ic_back_arrow);
        nav.setContentDescription("Retour");
        body.removeAllViews();
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, dp(8), 0, 0);
        col.addView(label("Requête"));
        col.addView(code(det[0]));
        col.addView(label("Réponse"));
        col.addView(code(det[1]));
        ScrollView sv = new CappedScroll(ctx);
        sv.addView(col);
        body.addView(sv);
    }

    private TextView label(String s) {
        TextView t = new TextView(ctx);
        t.setText(s);
        t.setTextColor(text2);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setPadding(dp(2), dp(12), 0, dp(8));
        return t;
    }

    private TextView code(String s) {
        TextView t = new TextView(ctx);
        t.setText(s == null || s.isEmpty() ? "(vide)" : s);
        t.setTextColor(text);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        t.setTextIsSelectable(true);
        t.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable b = new GradientDrawable();
        b.setColor(page);
        b.setCornerRadius(dp(12));
        t.setBackground(b);
        return t;
    }
}
