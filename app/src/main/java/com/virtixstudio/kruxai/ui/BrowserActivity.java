package com.virtixstudio.kruxai.ui;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.io.ByteArrayInputStream;
import java.net.URLEncoder;
import java.util.HashMap;

/** Navigateur de Krux : barre d'adresse, bouton GitHub, mode éco data, session conservée. */
public class BrowserActivity extends Activity {
    private WebView web;
    private EditText bar;
    private boolean eco = true;

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private boolean loginTried = false;

    private void autoLogin(String url) {
        if (loginTried || url == null || !url.matches("^https://github\\.com/login/?(\\?.*)?$")) return;
        String[] acc = KruxAccount.get(this);
        if (acc == null) return;
        loginTried = true;
        String js = "(function(){var u=document.getElementById('login_field'),p=document.getElementById('password');"
                + "if(!u||!p)return 'nofield';u.value=" + org.json.JSONObject.quote(acc[0]) + ";p.value=" + org.json.JSONObject.quote(acc[1]) + ";"
                + "u.dispatchEvent(new Event('input',{bubbles:true}));p.dispatchEvent(new Event('input',{bubbles:true}));"
                + "var f=u.form;if(f){if(f.requestSubmit){f.requestSubmit();}else{f.submit();}}return 'ok';})()";
        web.evaluateJavascript(js, null);
    }

    private void accountDialog() {
        final EditText u = new EditText(this);
        u.setHint("Identifiant GitHub du compte de Krux");
        final EditText p = new EditText(this);
        p.setHint("Mot de passe");
        p.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(20), dp(8), dp(20), 0);
        l.addView(u);
        l.addView(p);
        new android.app.AlertDialog.Builder(this).setTitle("Compte de Krux").setView(l)
            .setPositiveButton("Enregistrer", (d, w) -> {
                try {
                    KruxAccount.save(this, u.getText().toString().trim(), p.getText().toString());
                    android.widget.Toast.makeText(this, "Compte enregistré (chiffré)", android.widget.Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    android.widget.Toast.makeText(this, "Échec du stockage chiffré", android.widget.Toast.LENGTH_SHORT).show();
                }
            }).setNegativeButton("Annuler", null).show();
    }

    private Button small(String t) {
        Button b = new Button(this);
        b.setText(t);
        b.setTextSize(11);
        b.setAllCaps(false);
        b.setPadding(dp(6), 0, dp(6), 0);
        return b;
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#101114"));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(8), dp(8), dp(8), dp(8));
        bar = new EditText(this);
        bar.setSingleLine(true);
        bar.setHint("Adresse ou recherche");
        bar.setTextColor(Color.WHITE);
        bar.setHintTextColor(Color.GRAY);
        bar.setTextSize(14);
        bar.setImeOptions(EditorInfo.IME_ACTION_GO);
        bar.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        bar.setOnEditorActionListener((v, id, e) -> { go(bar.getText().toString()); return true; });
        top.addView(bar, new LinearLayout.LayoutParams(0, -2, 1f));
        Button gh = small("GitHub");
        gh.setOnClickListener(v -> go("https://github.com"));
        top.addView(gh, new LinearLayout.LayoutParams(-2, dp(40)));
        final Button ecoBtn = small("Éco : oui");
        ecoBtn.setOnClickListener(v -> {
            eco = !eco;
            ecoBtn.setText(eco ? "Éco : oui" : "Éco : non");
            web.getSettings().setLoadsImagesAutomatically(!eco);
            web.reload();
        });
        top.addView(ecoBtn, new LinearLayout.LayoutParams(-2, dp(40)));
        Button acc = small("Compte");
        acc.setOnClickListener(v -> accountDialog());
        top.addView(acc, new LinearLayout.LayoutParams(-2, dp(40)));
        root.addView(top, new LinearLayout.LayoutParams(-1, -2));

        web = new WebView(this);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(false);
        ws.setLoadsImagesAutomatically(!eco);
        ws.setMediaPlaybackRequiresUserGesture(true);
        CookieManager.getInstance().setAcceptCookie(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String s = r.getUrl().getScheme();
                return !("http".equals(s) || "https".equals(s));
            }
            @Override public void onPageFinished(WebView v, String url) {
                if (!bar.hasFocus()) bar.setText(url);
                autoLogin(url);
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                if (!eco) return null;
                String u = r.getUrl().toString().toLowerCase();
                String h = r.getUrl().getHost() == null ? "" : r.getUrl().getHost();
                boolean lourd = u.matches(".*\\.(png|jpe?g|gif|webp|avif|svg|ico|mp4|webm|m3u8|mp3|woff2?|ttf|otf)(\\?.*)?$");
                boolean pub = h.contains("doubleclick") || h.contains("googlesyndication") || h.contains("google-analytics")
                        || h.contains("googletagmanager") || h.contains("facebook.net") || h.contains("hotjar") || h.contains("adservice");
                if (lourd || pub) {
                    return new WebResourceResponse("text/plain", "UTF-8", 204, "No Content",
                            new HashMap<String, String>(), new ByteArrayInputStream(new byte[0]));
                }
                return null;
            }
        });
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
        com.virtixstudio.kruxai.tools.BrowserState.attach(web);

        String start = getIntent().getStringExtra("url");
        go(start == null ? "https://github.com" : start);
    }

    private void go(String s) {
        String u = s == null ? "" : s.trim();
        if (u.isEmpty()) return;
        if (!u.matches("(?i)^https?://.*")) {
            if (u.contains(".") && !u.contains(" ")) {
                u = "https://" + u;
            } else {
                try { u = "https://duckduckgo.com/html/?q=" + URLEncoder.encode(u, "UTF-8"); }
                catch (Exception e) { return; }
            }
        }
        web.loadUrl(u);
    }

    @Override public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
