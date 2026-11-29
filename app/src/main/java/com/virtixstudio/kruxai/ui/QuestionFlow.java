package com.virtixstudio.kruxai.ui;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.virtixstudio.kruxai.api.ApiClient;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONObject;

/** Questions de précision avant la création d'une app : posées par Krux, à cocher ou à écrire, une par écran. */
final class QuestionFlow {
    private static final String SYS = "Tu aides à préciser une application Android avant sa création. D'après la demande, pose 3 ou 4 questions qui changent vraiment le résultat (public visé, fonctions essentielles, style visuel, données ou compte), jamais une question dont la réponse est déjà dans la demande. Réponds UNIQUEMENT par du JSON : {\"questions\":[{\"q\":\"texte court\",\"multi\":false,\"options\":[\"option\",\"option\"]}]}. 2 à 5 options courtes par question, sans emoji, multi=true seulement si plusieurs réponses ont du sens.";

    private static final class Q { String text = ""; boolean multi; final List<String> options = new ArrayList<>(); }

    private final Activity act;
    private final String desc;
    private final Consumer<String> done, advanced;
    private final Runnable fail;
    private final List<Q> qs = new ArrayList<>();
    private final List<String> answers = new ArrayList<>();
    private final int accent, text, dim, bg;
    private BottomSheetDialog dlg;
    private LinearLayout col;
    private int idx = 0;

    static void start(Activity a, String desc, Consumer<String> done, Consumer<String> advanced, Runnable fail) {
        new QuestionFlow(a, desc, done, advanced, fail).begin();
    }

    private QuestionFlow(Activity a, String desc, Consumer<String> done, Consumer<String> advanced, Runnable fail) {
        this.act = a; this.desc = desc; this.done = done; this.advanced = advanced; this.fail = fail;
        accent = KruxTheme.get(a, "accent"); text = KruxTheme.get(a, "text");
        dim = KruxTheme.get(a, "text2"); bg = KruxTheme.get(a, "bg");
    }

    private void begin() {
        dlg = new BottomSheetDialog(act);
        col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(bg);
        col.setPadding(dp(20), dp(18), dp(20), dp(20));
        ScrollView sv = new ScrollView(act);
        sv.addView(col);
        dlg.setContentView(sv);
        col.addView(label("Krux prépare ses questions…", 15, dim));
        dlg.setOnShowListener(x -> dlg.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED));
        dlg.show();
        ApiClient.sendQuiet(SYS, desc, t -> act.runOnUiThread(() -> {
            if (!dlg.isShowing()) return;
            parse(t);
            if (qs.isEmpty()) { dlg.dismiss(); fail.run(); } else show();
        }));
    }

    private void parse(String t) {
        try {
            if (t == null) return;
            int a = t.indexOf('{'), b = t.lastIndexOf('}');
            if (a < 0 || b <= a) return;
            JSONArray arr = new JSONObject(t.substring(a, b + 1)).getJSONArray("questions");
            for (int i = 0; i < arr.length() && qs.size() < 4; i++) {
                JSONObject o = arr.getJSONObject(i);
                Q q = new Q();
                q.text = o.optString("q", "").trim();
                q.multi = o.optBoolean("multi", false);
                JSONArray op = o.optJSONArray("options");
                for (int k = 0; op != null && k < op.length() && q.options.size() < 5; k++) {
                    String s = op.optString(k, "").trim();
                    if (!s.isEmpty()) q.options.add(s);
                }
                if (!q.text.isEmpty() && q.options.size() >= 2) qs.add(q);
            }
        } catch (Exception e) {
            qs.clear();
        }
    }

    private void show() {
        col.removeAllViews();
        final Q q = qs.get(idx);
        col.addView(label("Question " + (idx + 1) + " sur " + qs.size(), 13, dim));
        TextView t = label(q.text, 19, text);
        t.setTypeface(null, Typeface.BOLD);
        t.setPadding(0, dp(6), 0, dp(10));
        col.addView(t);
        final List<CheckBox> boxes = new ArrayList<>();
        for (String o : q.options) {
            CheckBox c = new CheckBox(act);
            c.setText(o);
            c.setTextSize(16);
            c.setTextColor(text);
            c.setButtonTintList(ColorStateList.valueOf(accent));
            c.setPadding(dp(8), dp(10), 0, dp(10));
            if (!q.multi) c.setOnCheckedChangeListener((b, on) -> { if (on) for (CheckBox x : boxes) if (x != b) x.setChecked(false); });
            boxes.add(c);
            col.addView(c);
        }
        final EditText et = new EditText(act);
        et.setHint("Autre : écris ta réponse");
        et.setHintTextColor(dim);
        et.setTextColor(text);
        et.setTextSize(15);
        et.setSingleLine(true);
        col.addView(et);
        col.addView(button(idx == qs.size() - 1 ? "Continuer" : "Suivant", v -> {
            StringBuilder sb = new StringBuilder();
            for (CheckBox c : boxes) if (c.isChecked()) sb.append(sb.length() > 0 ? ", " : "").append(c.getText());
            String free = et.getText().toString().trim();
            if (!free.isEmpty()) sb.append(sb.length() > 0 ? ", " : "").append(free);
            answers.add(sb.length() == 0 ? "" : q.text + " → " + sb);
            step();
        }));
        col.addView(link("Passer cette question", v -> { answers.add(""); step(); }));
        if (idx > 0) col.addView(link("Retour", v -> { idx--; answers.remove(idx); show(); }));
    }

    private void step() {
        idx++;
        if (idx < qs.size()) show(); else finish();
    }

    private String brief() {
        StringBuilder b = new StringBuilder(desc);
        boolean first = true;
        for (String a : answers) {
            if (a.isEmpty()) continue;
            b.append(first ? "\n\nPrécisions de l'utilisateur :\n- " : "\n- ").append(a);
            first = false;
        }
        return b.toString();
    }

    private void finish() {
        col.removeAllViews();
        TextView t = label("Prêt à créer", 19, text);
        t.setTypeface(null, Typeface.BOLD);
        col.addView(t);
        col.addView(label("Tu peux aussi choisir une icône ou une base de données.", 14, dim));
        col.addView(button("Créer l'application", v -> { dlg.dismiss(); done.accept(brief()); }));
        col.addView(link("Icône et base de données…", v -> { dlg.dismiss(); advanced.accept(brief()); }));
        col.addView(link("Retour", v -> { idx--; answers.remove(idx); show(); }));
    }

    private TextView label(String s, int sp, int color) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private TextView button(String s, View.OnClickListener l) {
        TextView t = label(s, 16, 0xFFFFFFFF);
        t.setTypeface(null, Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(accent);
        g.setCornerRadius(dp(10));
        t.setBackground(g);
        t.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(48));
        p.topMargin = dp(18);
        t.setLayoutParams(p);
        return t;
    }

    private TextView link(String s, View.OnClickListener l) {
        TextView t = label(s, 14, dim);
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(l);
        t.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(44)));
        return t;
    }

    private int dp(int v) { return Math.round(v * act.getResources().getDisplayMetrics().density); }
}
