package com.virtixstudio.kruxai.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import com.virtixstudio.kruxai.tools.Tool;
import com.virtixstudio.kruxai.tools.ToolPrefs;
import com.virtixstudio.kruxai.tools.ToolRegistry;

import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Menu « @ » du champ de message : liste les outils du registre avec leur icône. Un outil choisi reste actif dans la conversation. */
public final class AtMenu {
    private static final Pattern TOKEN = Pattern.compile("(?:^|\\s)@([\\p{L}]*)$");

    private final Activity a;
    private final EditText et;
    private final Supplier<String> session;
    private final float d;
    private PopupWindow pop;

    private AtMenu(Activity a, EditText et, Supplier<String> session) {
        this.a = a;
        this.et = et;
        this.session = session;
        this.d = a.getResources().getDisplayMetrics().density;
    }

    public static void attach(Activity a, EditText et, Supplier<String> session) {
        final AtMenu m = new AtMenu(a, et, session);
        et.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int x, int y, int z) { }
            @Override public void onTextChanged(CharSequence s, int x, int y, int z) { }
            @Override public void afterTextChanged(Editable e) { m.update(e); }
        });
    }

    private void update(Editable e) {
        int cur = et.getSelectionStart();
        if (cur < 0 || cur > e.length()) { hide(); return; }
        Matcher mt = TOKEN.matcher(e.subSequence(0, cur));
        if (!mt.find()) { hide(); return; }
        String q = mt.group(1).toLowerCase();
        int start = cur - q.length() - 1;
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(px(6), px(6), px(6), px(6));
        GradientDrawable g = new GradientDrawable();
        g.setColor(KruxTheme.get(a, "input"));
        g.setCornerRadius(KruxTheme.radiusDp(a) * d);
        col.setBackground(g);
        int n = 0;
        for (Tool t : ToolRegistry.all()) {
            if (!t.label().toLowerCase().startsWith(q)) continue;
            col.addView(row(t, start, cur));
            n++;
        }
        if (n == 0) { hide(); return; }
        hide();
        pop = new PopupWindow(col, px(240), -2, false);
        pop.setBackgroundDrawable(new ColorDrawable(0));
        pop.setOutsideTouchable(true);
        col.measure(View.MeasureSpec.makeMeasureSpec(px(240), View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
        try {
            pop.showAsDropDown(et, 0, -(et.getHeight() + col.getMeasuredHeight() + px(6)), Gravity.START);
        } catch (RuntimeException ex) {
            pop = null;
        }
    }

    private View row(final Tool t, final int start, final int cur) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(10), px(10), px(10), px(10));
        ImageView iv = new ImageView(a);
        iv.setImageResource(t.icon());
        iv.setColorFilter(KruxTheme.get(a, "text"));
        r.addView(iv, new LinearLayout.LayoutParams(px(24), px(24)));
        TextView tv = new TextView(a);
        tv.setText("@" + t.label());
        tv.setTextColor(KruxTheme.get(a, "text"));
        tv.setTextSize(15);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(px(12), 0, 0, 0);
        r.addView(tv);
        r.setOnClickListener(v -> pick(t, start, cur));
        return r;
    }

    private void pick(Tool t, int start, int cur) {
        Editable e = et.getText();
        if (start < 0 || cur > e.length()) { hide(); return; }
        if (t.call() != null) {
            e.replace(start, cur, "@" + t.label() + " ");
            ToolPrefs.setSession(a, session.get(), t.id(), true);
            hide();
            if (!t.connected(a)) t.connect(a, () -> { }, () -> { });
        } else {
            e.delete(start, cur);
            hide();
            t.open(a);
        }
    }

    private void hide() {
        if (pop != null) { try { pop.dismiss(); } catch (Exception ignored) { } pop = null; }
    }

    private int px(int dp) { return Math.round(dp * d); }
}
