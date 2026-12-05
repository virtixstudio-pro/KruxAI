package com.virtixstudio.kruxai.ui;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** Export d'une animation canvas en vidéo .webm avec filigrane Krux et écran de progression. */
final class VideoExport {
    private static final String[][] STEPS = {
        {"Je prépare ton animation…", "Ça démarre, laisse cet écran ouvert."},
        {"J'enregistre les images…", "Tu peux patienter, ça avance."},
        {"J'ajoute le filigrane Krux…", "Presque fini."},
        {"Je range la vidéo dans ta galerie…", "Dernière étape."}};

    private static final String JS = "(function(){var KV=window.KruxVideo;try{"
        + "var src=document.querySelector('canvas');"
        + "if(!src){KV.fail('nocanvas');return;}"
        + "if(typeof MediaRecorder==='undefined'||!src.captureStream){KV.fail('norec');return;}"
        + "var dur=Math.min(15,Math.max(2,window.KRUX_DURATION||6));"
        + "var k=Math.max(1,Math.ceil(720/src.width));var W=src.width*k,H=src.height*k;"
        + "var out=document.createElement('canvas');out.width=W;out.height=H;var g=out.getContext('2d');"
        + "var mime=['video/webm;codecs=vp9','video/webm;codecs=vp8','video/webm'].filter(function(m){return MediaRecorder.isTypeSupported(m);})[0];"
        + "if(!mime){KV.fail('nowebm');return;}"
        + "var rec=new MediaRecorder(out.captureStream(30),{mimeType:mime,videoBitsPerSecond:2500000});"
        + "var parts=[];rec.ondataavailable=function(e){if(e.data&&e.data.size)parts.push(e.data);};"
        + "var t0=performance.now();var stopped=false;"
        + "function draw(){var t=(performance.now()-t0)/1000;g.drawImage(src,0,0,W,H);"
        + "var s=Math.max(14,Math.round(W*0.04)),w=s*4.6,h=s*1.9,r=h/2;"
        + "var x=W*0.05+(W*0.9-w)*(0.5+0.5*Math.sin(t*0.9));var y=H*0.06+(H*0.88-h)*(0.5+0.5*Math.sin(t*0.6+1));"
        + "g.save();g.globalAlpha=0.6;g.fillStyle='rgba(0,0,0,0.45)';g.beginPath();g.moveTo(x+r,y);g.arcTo(x+w,y,x+w,y+h,r);g.arcTo(x+w,y+h,x,y+h,r);g.arcTo(x,y+h,x,y,r);g.arcTo(x,y,x+w,y,r);g.closePath();g.fill();"
        + "g.globalAlpha=0.95;g.fillStyle='#ffffff';g.beginPath();g.arc(x+r,y+h/2,s*0.42,0,6.2832);g.fill();"
        + "g.font='bold '+s+'px sans-serif';g.textBaseline='middle';g.fillText('Krux',x+r+s*0.85,y+h/2+1);g.restore();"
        + "if(t<dur){KV.progress(Math.min(95,Math.round(t/dur*95)),Math.max(0,Math.ceil(dur-t)));requestAnimationFrame(draw);}"
        + "else if(!stopped){stopped=true;rec.stop();}}"
        + "rec.onstop=function(){KV.progress(96,0);var fr=new FileReader();"
        + "fr.onload=function(){var d=String(fr.result);var b=d.substring(d.indexOf(',')+1);var n=262144,i=0;"
        + "(function next(){if(i<b.length){KV.chunk(b.substring(i,i+n));i+=n;KV.progress(96+Math.round(3*Math.min(i,b.length)/b.length),0);setTimeout(next,0);}else{KV.done();}})();};"
        + "fr.onerror=function(){KV.fail('read');};fr.readAsDataURL(new Blob(parts,{type:'video/webm'}));};"
        + "rec.start(500);requestAnimationFrame(draw);"
        + "}catch(e){KV.fail('err');}})()";

    private final Context ctx;
    private final WebView web;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ByteArrayOutputStream buf = new ByteArrayOutputStream();
    private volatile boolean active = false;
    private LinearLayout veil, row;
    private TextView msg, sub, share, close;
    private ProgressBar bar;
    private Uri saved;

    VideoExport(Context ctx, WebView web) {
        this.ctx = ctx;
        this.web = web;
        web.addJavascriptInterface(this, "KruxVideo");
    }

    private int dp(int v) { return Math.round(v * ctx.getResources().getDisplayMetrics().density); }

    private TextView pill(String t) {
        TextView v = new TextView(ctx);
        v.setText(t);
        v.setTextColor(0xFFFFFFFF);
        v.setTextSize(14);
        v.setTypeface(null, android.graphics.Typeface.BOLD);
        v.setPadding(dp(16), dp(8), dp(16), dp(8));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x33FFFFFF);
        g.setCornerRadius(dp(20));
        v.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(dp(6), 0, dp(6), 0);
        v.setLayoutParams(lp);
        return v;
    }

    void mount(FrameLayout frame) {
        veil = new LinearLayout(ctx);
        veil.setOrientation(LinearLayout.VERTICAL);
        veil.setGravity(Gravity.CENTER);
        veil.setBackgroundColor(0xF2101114);
        veil.setPadding(dp(24), dp(24), dp(24), dp(24));
        veil.setClickable(true);
        veil.setVisibility(View.GONE);
        msg = new TextView(ctx);
        msg.setTextColor(0xFFFFFFFF);
        msg.setTextSize(17);
        msg.setGravity(Gravity.CENTER);
        msg.setTypeface(null, android.graphics.Typeface.BOLD);
        sub = new TextView(ctx);
        sub.setTextColor(0xFFB8BCC6);
        sub.setTextSize(13);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(8), 0, dp(16));
        bar = new ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        row = new LinearLayout(ctx);
        row.setGravity(Gravity.CENTER);
        row.setPadding(0, dp(16), 0, 0);
        row.setVisibility(View.GONE);
        share = pill("Partager");
        close = pill("Fermer");
        share.setOnClickListener(v -> {
            if (saved == null) return;
            Intent i = new Intent(Intent.ACTION_SEND).setType("video/webm")
                    .putExtra(Intent.EXTRA_STREAM, saved).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent c = Intent.createChooser(i, "Partager la vidéo");
            c.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(c);
        });
        close.setOnClickListener(v -> { veil.setVisibility(View.GONE); veil.setKeepScreenOn(false); });
        row.addView(share);
        row.addView(close);
        veil.addView(msg);
        veil.addView(sub);
        veil.addView(bar, new LinearLayout.LayoutParams(dp(220), -2));
        veil.addView(row);
        frame.addView(veil, new FrameLayout.LayoutParams(-1, -1));
    }

    void start() {
        if (active || veil == null) return;
        buf.reset();
        saved = null;
        active = true;
        veil.setVisibility(View.VISIBLE);
        veil.setKeepScreenOn(true);
        row.setVisibility(View.GONE);
        bar.setVisibility(View.VISIBLE);
        bar.setProgress(0);
        msg.setText(STEPS[0][0]);
        sub.setText("0 % · " + STEPS[0][1]);
        web.evaluateJavascript(JS, null);
    }

    @JavascriptInterface public void progress(final int pct, final int secs) {
        ui.post(() -> {
            if (!active) return;
            bar.setProgress(pct);
            int s = pct < 8 ? 0 : (pct < 95 ? 1 : 2);
            msg.setText(STEPS[s][0]);
            String eta = pct < 95 ? (secs > 0 ? "encore environ " + secs + " s" : "presque fini") : STEPS[s][1];
            sub.setText(pct + " % · " + eta);
        });
    }

    @JavascriptInterface public void chunk(String b64) {
        if (!active) return;
        try {
            byte[] b = Base64.decode(b64, Base64.DEFAULT);
            buf.write(b, 0, b.length);
        } catch (Exception ignored) { }
    }

    @JavascriptInterface public void fail(final String code) {
        ui.post(() -> {
            active = false;
            buf.reset();
            msg.setText("La vidéo n'a pas pu être créée");
            String m = "nocanvas".equals(code) ? "Cette animation n'est pas dessinée sur un canvas. Demande à Krux de la refaire dans un canvas."
                    : ("norec".equals(code) || "nowebm".equals(code)) ? "L'export vidéo n'est pas disponible sur ce téléphone."
                    : "Erreur d'export (" + code + ").";
            sub.setText(m);
            bar.setVisibility(View.GONE);
            share.setVisibility(View.GONE);
            row.setVisibility(View.VISIBLE);
        });
    }

    @JavascriptInterface public void done() {
        if (!active) return;
        ui.post(() -> {
            msg.setText(STEPS[3][0]);
            sub.setText("99 % · " + STEPS[3][1]);
            bar.setProgress(99);
        });
        new Thread(this::save).start();
    }

    private void save() {
        try {
            byte[] data = buf.toByteArray();
            buf.reset();
            String name = "krux-" + System.currentTimeMillis() + ".webm";
            Uri uri = null;
            String where;
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Video.Media.DISPLAY_NAME, name);
                cv.put(MediaStore.Video.Media.MIME_TYPE, "video/webm");
                cv.put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Krux");
                uri = ctx.getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) throw new IOException("insert");
                OutputStream o = ctx.getContentResolver().openOutputStream(uri);
                try { o.write(data); } finally { o.close(); }
                where = "Films/Krux";
            } else {
                File f = new File(ctx.getExternalFilesDir(Environment.DIRECTORY_MOVIES), name);
                FileOutputStream o = new FileOutputStream(f);
                try { o.write(data); } finally { o.close(); }
                where = f.getAbsolutePath();
            }
            final Uri u = uri;
            final String w = where;
            ui.post(() -> {
                active = false;
                saved = u;
                bar.setProgress(100);
                bar.setVisibility(View.GONE);
                msg.setText("Vidéo prête ✓");
                sub.setText("Enregistrée dans " + w);
                share.setVisibility(u == null ? View.GONE : View.VISIBLE);
                row.setVisibility(View.VISIBLE);
            });
        } catch (Exception e) {
            ui.post(() -> {
                active = false;
                msg.setText("La vidéo n'a pas pu être créée");
                sub.setText("Enregistrement impossible sur ce téléphone.");
                bar.setVisibility(View.GONE);
                share.setVisibility(View.GONE);
                row.setVisibility(View.VISIBLE);
            });
        }
    }
}
