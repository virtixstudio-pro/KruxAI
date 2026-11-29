package com.virtixstudio.kruxai.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Affiche un visuel HTML (graphique, schéma, animation) dans une feuille : JavaScript permis, réseau et fichiers bloqués. */
public final class VisualViewer {
    private VisualViewer() {}

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static void show(Context ctx, String html) {
        int bg = KruxTheme.get(ctx, "bg");
        int tx = KruxTheme.get(ctx, "text");
        int accent = KruxTheme.get(ctx, "accent");

        final Dialog dlg = new Dialog(ctx);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 14));
        GradientDrawable sheet = new GradientDrawable();
        sheet.setColor(bg);
        float t = dp(ctx, 24);
        sheet.setCornerRadii(new float[]{t, t, t, t, 0, 0, 0, 0});
        root.setBackground(sheet);

        LinearLayout top = new LinearLayout(ctx);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(ctx);
        title.setText("Visuel");
        title.setTextColor(tx);
        title.setTextSize(17);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = new TextView(ctx);
        close.setText("Fermer");
        close.setTextColor(accent);
        close.setTextSize(14);
        close.setTypeface(null, android.graphics.Typeface.BOLD);
        close.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6));
        close.setOnClickListener(v -> dlg.dismiss());
        top.addView(close);
        root.addView(top);

        final WebView web = new WebView(ctx);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setJavaScriptCanOpenWindowsAutomatically(false);
        ws.setSupportMultipleWindows(false);
        ws.setBlockNetworkLoads(true);
        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(false);
        ws.setDomStorageEnabled(false);
        ws.setDatabaseEnabled(false);
        ws.setGeolocationEnabled(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return true;
            }
        });
        web.setBackgroundColor(Color.WHITE);
        web.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);

        FrameLayout frame = new FrameLayout(ctx);
        GradientDrawable fg = new GradientDrawable();
        fg.setColor(Color.WHITE);
        fg.setCornerRadius(dp(ctx, 16));
        frame.setBackground(fg);
        frame.setClipToOutline(true);
        frame.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        int h = ctx.getResources().getDisplayMetrics().heightPixels * 70 / 100;
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h);
        fp.topMargin = dp(ctx, 10);
        root.addView(frame, fp);

        dlg.setContentView(root);
        dlg.setOnDismissListener(d -> {
            web.stopLoading();
            web.destroy();
        });
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
        }
        dlg.show();
    }
}
