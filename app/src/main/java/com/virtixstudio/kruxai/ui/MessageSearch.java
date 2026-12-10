package com.virtixstudio.kruxai.ui;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.virtixstudio.kruxai.R;
import com.virtixstudio.kruxai.database.KruxDatabaseHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Recherche dans les messages (refaite le 10/12) : un résultat par conversation, liste sobre sans cartes,
 * filtres Tout / Chat / Code / Studio avec compteurs, recherches récentes, Krux Code inclus.
 */
public final class MessageSearch {
    public interface Opener { void open(String sessionId); }

    private static final String[] KEYS = {"all", "chat", "code", "studio"};
    private static final String[] NAMES = {"Tout", "Chat", "Code", "Studio"};
    private static final int MAX_GROUPS = 40;

    /** Un message trouvé. */
    private static final class Line { boolean user; String text; }

    /** Une conversation qui contient au moins un message trouvé. */
    private static final class Group {
        String src, id, title; long time; final List<Line> lines = new ArrayList<>(); int total;
    }

    private MessageSearch() { }

    // ---------------------------------------------------------------- recherche

    private static List<Group> queryAll(Context ctx, KruxDatabaseHelper db, String q) {
        List<Group> out = new ArrayList<>();
        out.addAll(queryChat(db, q));
        out.addAll(queryCode(ctx, q));
        out.addAll(queryStudio(ctx, q));
        return out;
    }

    private static void add(Map<String, Group> map, String src, String id, String title, long time, boolean user, String text) {
        Group g = map.get(src + ":" + id);
        if (g == null) {
            if (map.size() >= MAX_GROUPS) return;
            g = new Group();
            g.src = src; g.id = id; g.title = title; g.time = time;
            map.put(src + ":" + id, g);
        }
        g.total++;
        if (g.lines.size() < 2) { Line l = new Line(); l.user = user; l.text = text; g.lines.add(l); }
    }

    private static List<Group> queryChat(KruxDatabaseHelper db, String q) {
        Map<String, Group> map = new LinkedHashMap<>();
        String like = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery("SELECT session_id, sender, message, timestamp FROM messages "
                    + "WHERE message LIKE ? ESCAPE '\\' ORDER BY id DESC LIMIT 300", new String[]{like});
            Map<String, String> titles = new LinkedHashMap<>();
            while (c.moveToNext()) {
                String id = c.getString(0), msg = c.getString(2);
                if (id == null || msg == null) continue;
                String t = titles.get(id);
                if (t == null) {
                    try { t = db.getSessionTitle(id); } catch (Exception ignored) { }
                    t = (t == null || t.trim().isEmpty()) ? "Conversation" : t.trim();
                    titles.put(id, t);
                }
                add(map, "chat", id, t, toMillis(c.getString(3)), "user".equalsIgnoreCase(c.getString(1)), msg);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return new ArrayList<>(map.values());
    }

    /** Sessions de Krux Code : préférences « krux_code », clé « sessions » ; une ligne de l'utilisateur commence par « › ». */
    private static List<Group> queryCode(Context ctx, String q) {
        Map<String, Group> map = new LinkedHashMap<>();
        String lq = q.toLowerCase(Locale.ROOT);
        try {
            JSONArray ss = new JSONArray(ctx.getSharedPreferences("krux_code", Context.MODE_PRIVATE).getString("sessions", "[]"));
            for (int i = ss.length() - 1; i >= 0; i--) {
                JSONObject s = ss.optJSONObject(i);
                if (s == null) continue;
                JSONArray ls = s.optJSONArray("lines");
                if (ls == null) continue;
                String id = s.optString("id");
                long time = 0;
                try { time = Long.parseLong(id); } catch (Exception ignored) { }
                String title = s.optString("title", "Session");
                for (int k = ls.length() - 1; k >= 0; k--) {
                    JSONArray one = ls.optJSONArray(k);
                    String t = one == null ? null : one.optString(0, null);
                    if (t == null || t.startsWith("· ") || !t.toLowerCase(Locale.ROOT).contains(lq)) continue;
                    boolean user = t.startsWith("› ");
                    add(map, "code", id, title, time, user, user ? t.substring(2) : t);
                }
            }
        } catch (Exception ignored) { }
        return new ArrayList<>(map.values());
    }

    private static List<Group> queryStudio(Context ctx, String q) {
        Map<String, Group> map = new LinkedHashMap<>();
        String lq = q.toLowerCase(Locale.ROOT);
        try {
            for (com.virtixstudio.kruxai.core.StudioStore.Studio s : com.virtixstudio.kruxai.core.StudioStore.load(ctx)) {
                String title = s.name == null || s.name.trim().isEmpty() ? "Studio" : s.name.trim();
                for (com.virtixstudio.kruxai.core.StudioStore.Msg m : s.msgs) {
                    if (m.text == null || !m.text.toLowerCase(Locale.ROOT).contains(lq)) continue;
                    add(map, "studio", s.id, title, 0, "user".equalsIgnoreCase(m.who), m.text);
                }
            }
        } catch (Exception ignored) { }
        return new ArrayList<>(map.values());
    }

    // ---------------------------------------------------------------- recherches récentes

    private static List<String> recent(Context ctx) {
        List<String> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(ctx).getString("recent", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.optString(i));
        } catch (Exception ignored) { }
        return out;
    }

    private static void remember(Context ctx, String q) {
        if (q == null || q.trim().length() < 2) return;
        List<String> r = recent(ctx);
        r.remove(q.trim());
        r.add(0, q.trim());
        JSONArray a = new JSONArray();
        for (int i = 0; i < r.size() && i < 6; i++) a.put(r.get(i));
        prefs(ctx).edit().putString("recent", a.toString()).apply();
    }

    private static SharedPreferences prefs(Context ctx) { return ctx.getSharedPreferences("krux_search", Context.MODE_PRIVATE); }

    // ---------------------------------------------------------------- écran

    public static void show(final Context ctx, final KruxDatabaseHelper db, final Opener opener) {
        final float d = ctx.getResources().getDisplayMetrics().density;
        final int text = KruxTheme.get(ctx, "text"), text2 = KruxTheme.get(ctx, "text2");
        final int input = KruxTheme.get(ctx, "input"), accent = KruxTheme.get(ctx, "accent"), bg = KruxTheme.get(ctx, "bg");
        final Handler ui = new Handler(Looper.getMainLooper());
        final ExecutorService io = Executors.newSingleThreadExecutor();
        final int[] gen = new int[1];
        final Runnable[] pending = new Runnable[1];
        final String[] filter = {"all"};
        final List<Group>[] last = new List[]{new ArrayList<Group>()};
        final BottomSheetDialog dialog = new BottomSheetDialog(ctx);

        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(px(d, 16), px(d, 12), px(d, 16), px(d, 8));

        // Barre de recherche : loupe, champ, effacer.
        LinearLayout bar = new LinearLayout(ctx);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(px(d, 12), 0, px(d, 6), 0);
        bar.setBackground(round(input, 14 * d));
        ImageView glass = icon(ctx, R.drawable.ic_line_search, text2, d, 20);
        bar.addView(glass);
        final EditText et = new EditText(ctx);
        et.setHint("Rechercher dans tes messages");
        et.setHintTextColor(text2);
        et.setTextColor(text);
        et.setTextSize(16);
        et.setSingleLine(true);
        et.setBackground(null);
        et.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        et.setPadding(px(d, 10), px(d, 12), px(d, 4), px(d, 12));
        bar.addView(et, new LinearLayout.LayoutParams(0, -2, 1f));
        final ImageView clear = icon(ctx, R.drawable.ic_line_close, text2, d, 18);
        clear.setPadding(px(d, 8), px(d, 8), px(d, 8), px(d, 8));
        clear.setLayoutParams(new LinearLayout.LayoutParams(px(d, 36), px(d, 36)));
        clear.setContentDescription("Effacer");
        clear.setVisibility(View.GONE);
        clear.setOnClickListener(v -> et.setText(""));
        bar.addView(clear);
        col.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        // Filtres : une seule commande segmentée.
        LinearLayout seg = new LinearLayout(ctx);
        seg.setPadding(px(d, 3), px(d, 3), px(d, 3), px(d, 3));
        seg.setBackground(round(input, 12 * d));
        final TextView[] tabs = new TextView[KEYS.length];
        final LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);

        final Runnable redraw = () -> {
            String q = et.getText().toString().trim();
            int[] counts = new int[KEYS.length];
            for (Group g : last[0]) { counts[0]++; for (int i = 1; i < KEYS.length; i++) if (KEYS[i].equals(g.src)) counts[i]++; }
            for (int i = 0; i < KEYS.length; i++) {
                boolean on = KEYS[i].equals(filter[0]);
                SpannableStringBuilder sb = new SpannableStringBuilder(NAMES[i]);
                if (q.length() >= 2) {
                    int s = sb.length();
                    sb.append(" ").append(String.valueOf(counts[i]));
                    sb.setSpan(new ForegroundColorSpan(text2), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                tabs[i].setText(sb);
                tabs[i].setTextColor(on ? text : text2);
                tabs[i].setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
                tabs[i].setBackground(on ? round(bg, 10 * d) : null);
            }
            if (q.length() < 2) { showRecent(ctx, list, et, d, text, text2, accent); return; }
            List<Group> shown = new ArrayList<>();
            for (Group g : last[0]) if (filter[0].equals("all") || filter[0].equals(g.src)) shown.add(g);
            render(ctx, list, shown, q, filter[0].equals("all"), d, text, text2, accent, opener, dialog);
        };

        for (int i = 0; i < KEYS.length; i++) {
            final int k = i;
            TextView t = new TextView(ctx);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(13);
            t.setSingleLine(true);
            t.setPadding(0, px(d, 7), 0, px(d, 7));
            t.setOnClickListener(v -> { filter[0] = KEYS[k]; redraw.run(); });
            tabs[i] = t;
            seg.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        LinearLayout.LayoutParams segp = new LinearLayout.LayoutParams(-1, -2);
        segp.topMargin = px(d, 10);
        col.addView(seg, segp);

        ScrollView sv = new ScrollView(ctx);
        sv.addView(list);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, ctx.getResources().getDisplayMetrics().heightPixels * 62 / 100);
        sp.topMargin = px(d, 6);
        col.addView(sv, sp);

        et.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable e) {
                final String q = e.toString().trim();
                clear.setVisibility(e.length() > 0 ? View.VISIBLE : View.GONE);
                if (pending[0] != null) ui.removeCallbacks(pending[0]);
                if (q.length() < 2) { gen[0]++; last[0] = new ArrayList<>(); redraw.run(); return; }
                pending[0] = () -> {
                    final int my = ++gen[0];
                    io.execute(() -> {
                        final List<Group> found = queryAll(ctx, db, q);
                        ui.post(() -> {
                            if (my != gen[0]) return;
                            last[0] = found;
                            redraw.run();
                        });
                    });
                };
                ui.postDelayed(pending[0], 250);
            }
        });
        et.setOnEditorActionListener((v, id, ev) -> { remember(ctx, et.getText().toString()); return false; });

        redraw.run();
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

    private static void showRecent(final Context ctx, final LinearLayout list, final EditText et, float d, int text, int text2, int accent) {
        list.removeAllViews();
        List<String> r = recent(ctx);
        if (r.isEmpty()) {
            note(ctx, list, "Cherche un mot dans tes conversations, tes sessions Krux Code et tes Studios.", text2, d);
            return;
        }
        LinearLayout head = new LinearLayout(ctx);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(px(d, 4), px(d, 10), px(d, 4), px(d, 4));
        TextView h = new TextView(ctx);
        h.setText("Recherches récentes");
        h.setTextColor(text2);
        h.setTextSize(13);
        head.addView(h, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView wipe = new TextView(ctx);
        wipe.setText("Effacer");
        wipe.setTextColor(accent);
        wipe.setTextSize(13);
        wipe.setPadding(px(d, 8), px(d, 4), 0, px(d, 4));
        wipe.setOnClickListener(v -> { prefs(ctx).edit().remove("recent").apply(); showRecent(ctx, list, et, d, text, text2, accent); });
        head.addView(wipe);
        list.addView(head);
        for (final String q : r) {
            LinearLayout row = new LinearLayout(ctx);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(px(d, 4), px(d, 11), px(d, 4), px(d, 11));
            row.setBackgroundResource(ripple(ctx));
            row.addView(icon(ctx, R.drawable.ic_line_search, text2, d, 16));
            TextView t = new TextView(ctx);
            t.setText(q);
            t.setTextColor(text);
            t.setTextSize(15);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setPadding(px(d, 12), 0, 0, 0);
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
            row.setOnClickListener(v -> { et.setText(q); et.setSelection(et.length()); });
            list.addView(row);
        }
    }

    private static void render(final Context ctx, LinearLayout list, List<Group> groups, final String q, boolean showSrc,
                               float d, int text, int text2, int accent, final Opener opener, final BottomSheetDialog dialog) {
        list.removeAllViews();
        if (groups.isEmpty()) {
            note(ctx, list, "Aucun message ne contient « " + q + " ». Essaie un autre mot ou un autre filtre.", text2, d);
            return;
        }
        int lineColor = (text2 & 0x00FFFFFF) | 0x26000000;
        boolean first = true;
        for (final Group g : groups) {
            if (!first) {
                View sep = new View(ctx);
                sep.setBackgroundColor(lineColor);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, Math.round(d * 0.7f)));
                lp.leftMargin = px(d, 34);
                list.addView(sep, lp);
            }
            first = false;

            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(px(d, 4), px(d, 12), px(d, 4), px(d, 12));
            row.setBackgroundResource(ripple(ctx));

            ImageView ic = icon(ctx, g.src.equals("code") ? R.drawable.ic_line_code
                    : g.src.equals("studio") ? R.drawable.ic_line_studio : R.drawable.ic_line_chat, text2, d, 18);
            LinearLayout.LayoutParams icp = new LinearLayout.LayoutParams(px(d, 18), px(d, 18));
            icp.topMargin = px(d, 2);
            icp.rightMargin = px(d, 12);
            row.addView(ic, icp);

            LinearLayout body = new LinearLayout(ctx);
            body.setOrientation(LinearLayout.VERTICAL);
            LinearLayout top = new LinearLayout(ctx);
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView ti = new TextView(ctx);
            ti.setText(g.title);
            ti.setTextColor(text);
            ti.setTextSize(15);
            ti.setTypeface(null, Typeface.BOLD);
            ti.setSingleLine(true);
            ti.setEllipsize(TextUtils.TruncateAt.END);
            top.addView(ti, new LinearLayout.LayoutParams(0, -2, 1f));
            String when = g.time > 0 ? dateLabel(g.time) : "";
            if (showSrc) when = when.isEmpty() ? srcName(g.src) : srcName(g.src) + ", " + when;
            if (!when.isEmpty()) {
                TextView dt = new TextView(ctx);
                dt.setText(when);
                dt.setTextColor(text2);
                dt.setTextSize(12);
                dt.setPadding(px(d, 8), 0, 0, 0);
                top.addView(dt);
            }
            body.addView(top);

            for (Line l : g.lines) {
                TextView sn = new TextView(ctx);
                sn.setText(snippet(l, q, text, text2, accent));
                sn.setTextSize(13.5f);
                sn.setMaxLines(2);
                sn.setEllipsize(TextUtils.TruncateAt.END);
                sn.setLineSpacing(0, 1.15f);
                sn.setPadding(0, px(d, 4), 0, 0);
                body.addView(sn);
            }
            if (g.total > g.lines.size()) {
                int more = g.total - g.lines.size();
                TextView m = new TextView(ctx);
                m.setText(more == 1 ? "1 autre message" : more + " autres messages");
                m.setTextColor(accent);
                m.setTextSize(12);
                m.setPadding(0, px(d, 5), 0, 0);
                body.addView(m);
            }
            row.addView(body, new LinearLayout.LayoutParams(0, -2, 1f));
            row.setOnClickListener(v -> { remember(ctx, q); dialog.dismiss(); open(ctx, g, opener); });
            list.addView(row);
        }
        if (groups.size() >= MAX_GROUPS) note2(ctx, list, "Seules les " + MAX_GROUPS + " premières conversations sont affichées. Précise ta recherche.", text2, d);
    }

    private static void open(Context ctx, Group g, Opener opener) {
        if (g.src.equals("code")) {
            ctx.getSharedPreferences("krux_code", Context.MODE_PRIVATE).edit().putString("cur", g.id).apply();
            ctx.startActivity(new Intent(ctx, KruxCodeActivity.class));
        } else if (g.src.equals("studio")) {
            ctx.startActivity(new Intent(ctx, StudioActivity.class));
        } else {
            opener.open(g.id);
        }
    }

    // ---------------------------------------------------------------- utilitaires

    private static CharSequence snippet(Line l, String q, int text, int text2, int accent) {
        String clean = l.text.replace('\n', ' ').replaceAll("\\s+", " ").trim();
        int i = clean.toLowerCase(Locale.ROOT).indexOf(q.toLowerCase(Locale.ROOT));
        int start = i > 30 ? i - 30 : 0;
        if (start > 0) { int sp = clean.indexOf(' ', start); if (sp > 0 && sp < i) start = sp + 1; }
        String part = (start > 0 ? "…" : "") + clean.substring(start);
        SpannableStringBuilder sb = new SpannableStringBuilder();
        String who = l.user ? "Toi  " : "Krux  ";
        sb.append(who);
        sb.setSpan(new ForegroundColorSpan(text), 0, who.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int base = sb.length();
        sb.append(part);
        sb.setSpan(new ForegroundColorSpan(text2), base, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        String lp = part.toLowerCase(Locale.ROOT), lq = q.toLowerCase(Locale.ROOT);
        int from = 0;
        while (!lq.isEmpty()) {
            int k = lp.indexOf(lq, from);
            if (k < 0) break;
            sb.setSpan(new ForegroundColorSpan(accent), base + k, base + k + lq.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new StyleSpan(Typeface.BOLD), base + k, base + k + lq.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            from = k + lq.length();
        }
        return sb;
    }

    private static String srcName(String src) {
        return src.equals("code") ? "Code" : src.equals("studio") ? "Studio" : "Chat";
    }

    private static String dateLabel(long t) {
        SimpleDateFormat day = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        long now = System.currentTimeMillis();
        String k = day.format(new Date(t));
        if (k.equals(day.format(new Date(now)))) return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(t));
        if (k.equals(day.format(new Date(now - 86400000L)))) return "Hier";
        if (k.substring(0, 4).equals(day.format(new Date(now)).substring(0, 4)))
            return new SimpleDateFormat("d MMM", Locale.FRENCH).format(new Date(t));
        return new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(new Date(t));
    }

    private static long toMillis(String ts) {
        try {
            if (ts == null) return 0;
            if (ts.matches("\\d{10,}")) { long v = Long.parseLong(ts); return v < 100000000000L ? v * 1000 : v; }
            return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).parse(ts.length() >= 19 ? ts.substring(0, 19) : ts).getTime();
        } catch (Exception e) {
            try { return new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(ts.substring(0, 10)).getTime(); } catch (Exception e2) { return 0; }
        }
    }

    private static void note(Context ctx, LinearLayout list, String msg, int color, float d) {
        list.removeAllViews();
        note2(ctx, list, msg, color, d);
    }

    private static void note2(Context ctx, LinearLayout list, String msg, int color, float d) {
        TextView t = new TextView(ctx);
        t.setText(msg);
        t.setTextColor(color);
        t.setTextSize(13.5f);
        t.setLineSpacing(0, 1.2f);
        t.setPadding(px(d, 4), px(d, 16), px(d, 4), px(d, 8));
        list.addView(t);
    }

    private static ImageView icon(Context ctx, int res, int color, float d, int dp) {
        ImageView v = new ImageView(ctx);
        v.setImageResource(res);
        v.setColorFilter(color, PorterDuff.Mode.SRC_IN);
        v.setLayoutParams(new LinearLayout.LayoutParams(px(d, dp), px(d, dp)));
        return v;
    }

    private static GradientDrawable round(int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(r);
        return g;
    }

    private static int ripple(Context ctx) {
        TypedValue tv = new TypedValue();
        ctx.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        return tv.resourceId;
    }

    private static int px(float d, float dp) { return Math.round(dp * d); }
}
