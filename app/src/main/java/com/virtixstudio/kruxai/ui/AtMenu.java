package com.virtixstudio.kruxai.ui;

import android.app.Activity;
import android.content.Intent;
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

import com.virtixstudio.kruxai.R;
import com.virtixstudio.kruxai.core.GithubAccess;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Menu « @ » du champ de message : liste les outils avec leur icône, comme l'écran Outils. */
public final class AtMenu {
    private static final Pattern TOKEN = Pattern.compile("(?:^|\\s)@([\\p{L}]*)$");
    private static final String[] NAMES = {"GitHub", "Krux Code", "Fichiers", "Navigateur"};
    private static final int[] ICONS = {R.drawable.ic_github, R.drawable.ic_line_code, R.drawable.ic_line_folder, R.drawable.ic_globe};

    private final Activity a;
    private final EditText et;
    private final float d;
    private PopupWindow pop;

    private AtMenu(Activity a, EditText et) {
        this.a = a;
        this.et = et;
        this.d = a.getResources().getDisplayMetrics().density;
    }

    public static void attach(Activity a, EditText et) {
        final AtMenu m = new AtMenu(a, et);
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
        for (int i = 0; i < NAMES.length; i++) {
            if (!NAMES[i].toLowerCase().startsWith(q)) continue;
            col.addView(row(i, start, cur));
            n++;
        }
        if (n == 0) { hide(); return; }
        hide();
        pop = new PopupWindow(col, px(240), -2, false);
        pop.setBackgroundDrawable(new ColorDrawable(0));
        pop.setOutsideTouchable(true);
        col.measure(View.MeasureSpec.makeMeasureSpec(px(240), View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
        pop.showAsDropDown(et, 0, -(et.getHeight() + col.getMeasuredHeight() + px(6)), Gravity.START);
    }

    private View row(final int i, final int start, final int cur) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(10), px(10), px(10), px(10));
        ImageView iv = new ImageView(a);
        iv.setImageResource(ICONS[i]);
        iv.setColorFilter(KruxTheme.get(a, "text"));
        r.addView(iv, new LinearLayout.LayoutParams(px(24), px(24)));
        TextView t = new TextView(a);
        t.setText("@" + NAMES[i]);
        t.setTextColor(KruxTheme.get(a, "text"));
        t.setTextSize(15);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(px(12), 0, 0, 0);
        r.addView(t);
        r.setOnClickListener(v -> pick(i, start, cur));
        return r;
    }

    private void pick(int i, int start, int cur) {
        Editable e = et.getText();
        if (start < 0 || cur > e.length()) { hide(); return; }
        if (i == 0) e.replace(start, cur, "@GitHub ");
        else e.delete(start, cur);
        hide();
        if (i == 0 && !githubConnected()) GithubConnect.show(a, () -> { }, () -> { });
        else if (i == 1) a.startActivity(new Intent(a, KruxCodeActivity.class));
        else if (i == 2) a.startActivity(new Intent(a, FilesActivity.class));
    }

    private boolean githubConnected() {
        try { String t = GithubAccess.token(a); return t != null && !t.isEmpty(); }
        catch (Exception ex) { return false; }
    }

    private void hide() {
        if (pop != null) { try { pop.dismiss(); } catch (Exception ignored) { } pop = null; }
    }

    private int px(int dp) { return Math.round(dp * d); }
}
