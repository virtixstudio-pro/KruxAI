package com.virtixstudio.kruxai.ui;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableString;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.text.style.StyleSpan;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.virtixstudio.kruxai.database.KruxDatabaseHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Recherche dans les messages : feuille aux couleurs du thème, mots trouvés surlignés, groupes par date. */
public final class MessageSearch {
    public interface Opener { void open(String sessionId); }

    private static final class Hit { String id, title, msg, day, src = "chat"; }

    private MessageSearch() { }

    private static void styleChip(TextView t, boolean on, int text, int card) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(on ? text : card);
        g.setCornerRadius(300f);
        t.setBackground(g);
        t.setTextColor(on ? card : text);
    }

    private static List<Hit> query(Context ctx, KruxDatabaseHelper db, String q, String f) {
        List<Hit> out = new ArrayList<>();
        if (!f.equals("studio")) out.addAll(queryChat(db, q));
        if (!f.equals("chat")) out.addAll(queryStudio(ctx, q));
        return out;
    }

    private static List<Hit> queryStudio(Context ctx, String q) {
        List<Hit> out = new ArrayList<>();
        String lq = q.toLowerCase();
        try {
            for (com.virtixstudio.kruxai.core.StudioStore.Studio s : com.virtixstudio.kruxai.core.StudioStore.load(ctx)) {
                for (com.virtixstudio.kruxai.core.StudioStore.Msg m : s.msgs) {
                    if (m.text == null || !m.text.toLowerCase().contains(lq)) continue;
                    Hit h = new Hit();
                    h.id = "studio:" + s.id;
                    h.title = s.name == null || s.name.trim().isEmpty() ? "Studio" : s.name.trim();
                    h.msg = m.text;
                    h.day = "studio";
                    h.src = "studio";
                    out.add(h);
                    if (out.size() >= 40) return out;
                }
            }
        } catch (Exception ignored) { }
        return out;
    }

    public static void show(final Context ctx, final KruxDatabaseHelper db, final Opener opener) {
        final float d = ctx.getResources().getDisplayMetrics().density;
        final int text = KruxTheme.get(ctx, "text"), text2 = KruxTheme.get(ctx, "text2");
        final int card = KruxTheme.get(ctx, "input"), accent = KruxTheme.get(ctx, "accent");
        final Handler ui = new Handler(Looper.getMainLooper());
        final ExecutorService io = Executors.newSingleThreadExecutor();
        final int[] gen = new int[1];
        final Runnable[] pending = new Runnable[1];
        final BottomSheetDialog dialog = new BottomSheetDialog(ctx);

        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Math.round(16 * d), Math.round(14 * d), Math.round(16 * d), Math.round(16 * d));

        final EditText et = new EditText(ctx);
        et.setHint("Rechercher dans tes messages");
        et.setHintTextColor(text2);
        et.setTextColor(text);
        et.setTextSize(15);
        et.setSingleLine(true);
        et.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        et.setPadding(Math.round(14 * d), Math.round(11 * d), Math.round(14 * d), Math.round(11 * d));
        GradientDrawable eb = new GradientDrawable();
        eb.setColor(card);
        eb.setCornerRadius(16 * d);
        et.setBackground(eb);
        col.addView(et, new LinearLayout.LayoutParams(-1, -2));
        final String[] filter = {"all"};
        final String[] keys = {"all", "chat", "studio"};
        final String[] names = {"Tout", "Chat", "Studio"};
        final TextView[] chips = new TextView[3];
        LinearLayout chipRow = new LinearLayout(ctx);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 3; i++) {
            final int k = i;
            TextView t = new TextView(ctx);
            t.setText(names[i]);
            t.setTextSize(13);
            t.setPadding(Math.round(14 * d), Math.round(7 * d), Math.round(14 * d), Math.round(7 * d));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
            cp.rightMargin = Math.round(8 * d);
            chips[i] = t;
            t.setOnClickListener(v -> {
                filter[0] = keys[k];
                for (int j = 0; j < 3; j++) styleChip(chips[j], j == k, text, card);
                et.setText(et.getText().toString());
                et.setSelection(et.length());
            });
            chipRow.addView(t, cp);
        }
        for (int j = 0; j < 3; j++) styleChip(chips[j], j == 0, text, card);
        LinearLayout.LayoutParams crp = new LinearLayout.LayoutParams(-2, -2);
        crp.topMargin = Math.round(10 * d);
        col.addView(chipRow, crp);

        final LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(ctx);
        sv.addView(list);
        int h = ctx.getResources().getDisplayMetrics().heightPixels * 55 / 100;
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, h);
        sp.topMargin = Math.round(12 * d);
        col.addView(sv, sp);

        note(ctx, list, "Tape au moins 2 lettres pour chercher dans toutes tes conversations.", text2);

        et.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable e) {
                final String q = e.toString().trim();
                if (pending[0] != null) ui.removeCallbacks(pending[0]);
                if (q.length() < 2) {
                    gen[0]++;
                    note(ctx, list, "Tape au moins 2 lettres pour chercher dans toutes tes conversations.", text2);
                    return;
                }
                pending[0] = () -> {
                    final int my = ++gen[0];
                    io.execute(() -> {
                        final List<Hit> hits = query(ctx, db, q, filter[0]);
                        ui.post(() -> {
                            if (my != gen[0]) return;
                            render(ctx, list, hits, q, text, text2, card, accent, opener, dialog);
                        });
                    });
                };
                ui.postDelayed(pending[0], 250);
            }
        });

        dialog.setContentView(col);
        dialog.setOnShowListener(x -> {
            try { dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED); } catch (Exception ignored) { }
            et.requestFocus();
        });
        dialog.setOnDismissListener(x -> io.shutdown());
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.show();
        KruxTheme.skin(dialog, ctx);
    }

    private static void note(Context ctx, LinearLayout list, String msg, int color) {
        list.removeAllViews();
        TextView t = new TextView(ctx);
        t.setText(msg);
        t.setTextColor(color);
        t.setTextSize(13);
        t.setPadding(4, 16, 4, 0);
        list.addView(t);
    }

    private static void render(Context ctx, LinearLayout list, List<Hit> hits, String q, int text, int text2,
                               int card, int accent, final Opener opener, final BottomSheetDialog dialog) {
        final float d = ctx.getResources().getDisplayMetrics().density;
        if (hits.isEmpty()) { note(ctx, list, "Aucun résultat pour « " + q + " »", text2); return; }
        list.removeAllViews();
        TextView c = new TextView(ctx);
        c.setText(hits.size() == 1 ? "1 résultat" : hits.size() + " résultats");
        c.setTextColor(text2);
        c.setTextSize(12);
        c.setPadding(4, 0, 0, Math.round(6 * d));
        list.addView(c);
        String last = null;
        for (final Hit h : hits) {
            if (!h.day.equals(last)) {
                last = h.day;
                TextView lab = new TextView(ctx);
                lab.setText(dayLabel(h.day));
                lab.setTextColor(text2);
                lab.setTextSize(11);
                lab.setTypeface(null, Typeface.BOLD);
                lab.setPadding(4, Math.round(8 * d), 0, Math.round(6 * d));
                list.addView(lab);
            }
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(Math.round(14 * d), Math.round(11 * d), Math.round(14 * d), Math.round(11 * d));
            GradientDrawable g = new GradientDrawable();
            g.setColor(card);
            g.setCornerRadius(16 * d);
            row.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = Math.round(8 * d);
            row.setLayoutParams(lp);
            TextView ti = new TextView(ctx);
            ti.setText(h.title);
            ti.setTextColor(text);
            ti.setTextSize(14);
            ti.setSingleLine(true);
            ti.setEllipsize(android.text.TextUtils.TruncateAt.END);
            ti.setTypeface(null, Typeface.BOLD);
            row.addView(ti);
            TextView sn = new TextView(ctx);
            sn.setText(snippet(h.msg, q, accent));
            sn.setTextColor(text2);
            sn.setTextSize(13);
            sn.setMaxLines(3);
            sn.setEllipsize(android.text.TextUtils.TruncateAt.END);
            sn.setPadding(0, Math.round(3 * d), 0, 0);
            row.addView(sn);
            row.setOnClickListener(v -> { dialog.dismiss(); if (h.src.equals("studio")) ctx.startActivity(new android.content.Intent(ctx, StudioActivity.class)); else opener.open(h.id); });
            list.addView(row);
        }
    }

    private static CharSequence snippet(String msg, String q, int accent) {
        String clean = msg.replace('\n', ' ').replaceAll("\\s+", " ").trim();
        int i = clean.toLowerCase().indexOf(q.toLowerCase());
        int start = Math.max(0, i - 40);
        int end = Math.min(clean.length(), Math.max(0, i) + q.length() + 90);
        String part = (start > 0 ? "…" : "") + clean.substring(start, end) + (end < clean.length() ? "…" : "");
        SpannableString sp = new SpannableString(part);
        String lp = part.toLowerCase(), lq = q.toLowerCase();
        int from = 0;
        while (true) {
            int k = lp.indexOf(lq, from);
            if (k < 0) break;
            sp.setSpan(new BackgroundColorSpan((accent & 0x00FFFFFF) | 0x40000000), k, k + lq.length(), 0);
            sp.setSpan(new StyleSpan(Typeface.BOLD), k, k + lq.length(), 0);
            from = k + lq.length();
        }
        return sp;
    }

    private static List<Hit> queryChat(KruxDatabaseHelper db, String q) {
        List<Hit> out = new ArrayList<>();
        String like = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery("SELECT session_id, message, timestamp FROM messages "
                    + "WHERE message LIKE ? ESCAPE '\\' ORDER BY id DESC LIMIT 60", new String[]{like});
            while (c.moveToNext()) {
                Hit h = new Hit();
                h.id = c.getString(0);
                h.msg = c.getString(1);
                h.day = dayKey(c.getString(2));
                if (h.id == null || h.msg == null) continue;
                String t = null;
                try { t = db.getSessionTitle(h.id); } catch (Exception ignored) { }
                h.title = (t == null || t.trim().isEmpty()) ? "Conversation" : t.trim();
                out.add(h);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    private static String dayKey(String ts) {
        try {
            if (ts == null) return "";
            if (ts.matches("\\d{10,}")) return new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date(Long.parseLong(ts)));
            return ts.length() >= 10 ? ts.substring(0, 10) : "";
        } catch (Exception e) { return ""; }
    }

    private static String dayLabel(String key) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        if (key.equals("studio")) return "Studio";
        long now = System.currentTimeMillis();
        if (key.equals(f.format(new Date(now)))) return "Aujourd'hui";
        if (key.equals(f.format(new Date(now - 86400000L)))) return "Hier";
        return key.length() == 10 ? key.substring(8, 10) + "/" + key.substring(5, 7) + "/" + key.substring(0, 4) : "Plus ancien";
    }
}
