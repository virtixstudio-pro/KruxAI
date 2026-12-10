package com.virtixstudio.kruxai.tools;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import com.virtixstudio.kruxai.R;

import org.json.JSONObject;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Interpréteur JavaScript : exécute du code dans un WebView invisible, sans réseau (0 Mo ajouté à l'APK). */
public final class JsTool extends Tool {
    private static final int MAX_OUT = 4000;
    private static final long TIMEOUT_S = 8;

    private static final String WRAP =
        "(function(){var logs=[];"
      + "function fmt(a){try{var s=typeof a==='string'?a:JSON.stringify(a);return s===undefined?String(a):s;}catch(e){return String(a);}}"
      + "var L=function(){logs.push(Array.prototype.map.call(arguments,fmt).join(' '));};"
      + "console.log=L;console.info=L;console.warn=L;console.error=L;"
      + "var code=__CODE__;"
      + "function send(o){o.out=logs.join('\\n');KruxJs.done(JSON.stringify(o));}"
      + "(async function(){var r;try{r=(0,eval)(code);}catch(e){"
      + "if(e instanceof SyntaxError&&/await/.test(code)){var AF=Object.getPrototypeOf(async function(){}).constructor;r=new AF(code)();}else{throw e;}}"
      + "return await r;})().then(function(r){send({result:r===undefined?'undefined':fmt(r)});},"
      + "function(e){send({error:String(e&&e.stack?e.stack:e)});});})();";

    @Override public String id() { return "js"; }
    @Override public String label() { return "JavaScript"; }
    @Override public int icon() { return R.drawable.ic_line_play; }
    @Override public String desc() { return "Exécute du JavaScript pour calculer, tester ou transformer des données."; }
    @Override public String call() { return "JS"; }
    @Override public String prompt() {
        return "JS: code sur une ligne, ou JS: ``` puis le code sur plusieurs lignes puis ```. "
             + "Renvoie console.log et la dernière valeur (avec await, termine par return). Pas de réseau, 8 s max. "
             + "Sers-t'en pour les calculs, les tests de code et les conversions au lieu de deviner. Écris seulement l'appel.";
    }
    @Override public boolean wants(String t) {
        return t != null && t.toLowerCase().matches("(?s).*(javascript|\\bjs\\b).*");
    }
    @Override public boolean needsConnection(String arg) { return false; }
    @Override public String actionLabel() { return "Info"; }
    @Override public void open(Activity a) {
        Toast.makeText(a, "Écris @JavaScript dans le chat pour que Krux exécute du code.", Toast.LENGTH_LONG).show();
    }

    private static final class Bridge {
        final CountDownLatch latch;
        volatile String json;
        Bridge(CountDownLatch l) { latch = l; }
        @JavascriptInterface public void done(String j) { json = j; latch.countDown(); }
    }

    @Override public String run(Context c, String code) throws Exception {
        if (code == null || code.trim().isEmpty()) return "ERREUR : aucun code";
        final Context app = c.getApplicationContext();
        final Bridge b = new Bridge(new CountDownLatch(1));
        final WebView[] wv = { null };
        final boolean[] sent = { false };
        final Handler ui = new Handler(Looper.getMainLooper());
        final String script = WRAP.replace("__CODE__", JSONObject.quote(code));
        ui.post(() -> {
            try {
                WebView w = new WebView(app);
                wv[0] = w;
                w.getSettings().setJavaScriptEnabled(true);
                w.getSettings().setBlockNetworkLoads(true);
                w.getSettings().setAllowFileAccess(false);
                w.getSettings().setAllowContentAccess(false);
                w.addJavascriptInterface(b, "KruxJs");
                w.setWebViewClient(new WebViewClient() {
                    @Override public void onPageFinished(WebView v, String url) {
                        if (sent[0]) return;
                        sent[0] = true;
                        v.evaluateJavascript(script, null);
                    }
                });
                w.loadDataWithBaseURL("about:blank", "<html><body></body></html>", "text/html", "utf-8", null);
            } catch (Throwable e) {
                b.json = "{\"error\":" + JSONObject.quote(String.valueOf(e)) + "}";
                b.latch.countDown();
            }
        });
        boolean ok = b.latch.await(TIMEOUT_S, TimeUnit.SECONDS);
        ui.post(() -> {
            if (wv[0] != null) { wv[0].removeJavascriptInterface("KruxJs"); wv[0].destroy(); }
        });
        if (!ok) return "ERREUR : délai de " + TIMEOUT_S + " s dépassé (boucle infinie ?)";
        return format(b.json);
    }

    private static String format(String json) {
        try {
            JSONObject o = new JSONObject(json == null ? "{}" : json);
            StringBuilder sb = new StringBuilder();
            String out = o.optString("out", "");
            if (!out.isEmpty()) sb.append("Sortie :\n").append(out).append('\n');
            if (o.has("error")) sb.append("Erreur : ").append(o.optString("error"));
            else sb.append("Résultat : ").append(o.optString("result", "undefined"));
            String s = sb.toString();
            return s.length() > MAX_OUT ? s.substring(0, MAX_OUT) + "\n[… coupé]" : s;
        } catch (Exception e) {
            return "ERREUR : réponse illisible";
        }
    }
}
