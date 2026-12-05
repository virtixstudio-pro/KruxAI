package com.virtixstudio.kruxai.tools;

import android.webkit.WebView;

import org.json.JSONArray;

import java.lang.ref.WeakReference;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Le navigateur actuellement ouvert : permet à Krux de lire la page en direct. */
public final class BrowserState {
    private BrowserState() { }
    private static volatile WeakReference<WebView> ref = new WeakReference<>(null);

    public static final String JS_PAGE = "(function(){var b=document.body;if(!b)return '';var t=(b.innerText||'').replace(/[ \\t]+/g,' ').replace(/\\n{3,}/g,'\\n\\n').trim().slice(0,2000);var L=[];var a=document.querySelectorAll('a[href]');for(var i=0;i<a.length&&L.length<12;i++){var x=(a[i].innerText||a[i].getAttribute('aria-label')||'').trim().replace(/\\s+/g,' ');if(x.length>1&&x.length<50&&a[i].href.indexOf('http')==0)L.push(x+' -> '+a[i].href);}return document.title+'\\n'+t+(L.length?'\\n\\nLIENS :\\n'+L.join('\\n'):'');})()";

    public static void attach(WebView w) { ref = new WeakReference<>(w); }

    /** Texte de la page affichée maintenant, ou null si aucun navigateur n'est ouvert. À appeler hors du thread principal. */
    public static String live() {
        final WebView w = ref.get();
        if (w == null) return null;
        final CountDownLatch done = new CountDownLatch(1);
        final String[] out = new String[]{"", ""};
        w.post(() -> w.evaluateJavascript(JS_PAGE, val -> {
            try { out[0] = new JSONArray("[" + val + "]").optString(0); } catch (Exception ignored) { }
            out[1] = String.valueOf(w.getUrl());
            done.countDown();
        }));
        try { done.await(4, TimeUnit.SECONDS); } catch (InterruptedException ignored) { }
        return "PAGE " + out[1] + " :\n" + out[0];
    }
}
