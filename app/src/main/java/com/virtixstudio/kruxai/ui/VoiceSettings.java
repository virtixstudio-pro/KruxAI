package com.virtixstudio.kruxai.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.speech.tts.TextToSpeech;
import android.widget.*;
import com.virtixstudio.kruxai.utils.VoiceStyler;
import java.util.Locale;

/** Réglage de la voix de Krux (vitesse, hauteur) avec test direct. */
public final class VoiceSettings {
    private VoiceSettings() {}

    private static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    private static TextView tv(Context c, String s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        return t;
    }

    private static SeekBar slider(Context c, LinearLayout box, String label, int progress, int tx, int tx2, int accent, final java.util.function.IntFunction<String> fmt) {
        LinearLayout head = new LinearLayout(c);
        head.setPadding(0, dp(c, 18), 0, dp(c, 2));
        head.addView(tv(c, label, 15, tx), new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView val = tv(c, fmt.apply(progress), 15, accent);
        head.addView(val);
        box.addView(head);
        SeekBar s = new SeekBar(c);
        s.setMax(100);
        s.setProgress(progress);
        s.setProgressTintList(ColorStateList.valueOf(accent));
        s.setThumbTintList(ColorStateList.valueOf(accent));
        s.setProgressBackgroundTintList(ColorStateList.valueOf(tx2));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean u) { val.setText(fmt.apply(p)); }
            public void onStartTrackingTouch(SeekBar b) {}
            public void onStopTrackingTouch(SeekBar b) {}
        });
        box.addView(s);
        return s;
    }

    public static void show(final Context ctx) {
        final int bg = KruxTheme.get(ctx, "bg"), tx = KruxTheme.get(ctx, "text"), tx2 = KruxTheme.get(ctx, "text2");
        final int accent = KruxTheme.get(ctx, "accent");
        final float oldRate = VoiceStyler.userRate, oldPitch = VoiceStyler.userPitch;
        final TextToSpeech[] tts = new TextToSpeech[1];
        tts[0] = new TextToSpeech(ctx.getApplicationContext(), st -> {
            if (st == TextToSpeech.SUCCESS && tts[0] != null) VoiceStyler.prepare(tts[0], Locale.getDefault());
        });

        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(ctx, 22), dp(ctx, 22), dp(ctx, 22), dp(ctx, 4));
        TextView title = tv(ctx, "Voix de Krux", 20, tx);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        box.addView(title);
        TextView sub = tv(ctx, "Règle la vitesse et la hauteur, puis teste.", 14, tx2);
        sub.setPadding(0, dp(ctx, 4), 0, 0);
        box.addView(sub);

        final SeekBar rate = slider(ctx, box, "Vitesse", Math.round((oldRate - 0.6f) * 100f), tx, tx2, accent,
            p -> String.format(Locale.FRENCH, "%.1f×", 0.6f + p / 100f));
        final SeekBar pitch = slider(ctx, box, "Hauteur", Math.round((oldPitch - 0.7f) / 0.7f * 100f), tx, tx2, accent,
            p -> p < 35 ? "Grave" : p < 65 ? "Normale" : "Aiguë");

        AlertDialog d = new AlertDialog.Builder(ctx)
            .setView(box)
            .setPositiveButton("Enregistrer", (x, w) ->
                VoiceStyler.save(ctx, 0.6f + rate.getProgress() / 100f, 0.7f + pitch.getProgress() * 0.007f))
            .setNegativeButton("Annuler", null)
            .setNeutralButton("Tester", null)
            .create();
        d.setOnDismissListener(x -> {
            VoiceStyler.userRate = ctx.getSharedPreferences("krux_voice", 0).getFloat("rate", oldRate);
            VoiceStyler.userPitch = ctx.getSharedPreferences("krux_voice", 0).getFloat("pitch", oldPitch);
            if (tts[0] != null) { tts[0].stop(); tts[0].shutdown(); }
        });
        GradientDrawable card = new GradientDrawable();
        card.setColor(bg);
        card.setCornerRadius(dp(ctx, 20));
        d.getWindow().setBackgroundDrawable(card);
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(accent);
        d.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(tx2);
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(accent);
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            VoiceStyler.userRate = 0.6f + rate.getProgress() / 100f;
            VoiceStyler.userPitch = 0.7f + pitch.getProgress() * 0.007f;
            VoiceStyler.speak(tts[0], "Voilà ma voix. Impressionnant, je sais. Maintenant, on fait quoi ?", "krux_test");
        });
    }
}
