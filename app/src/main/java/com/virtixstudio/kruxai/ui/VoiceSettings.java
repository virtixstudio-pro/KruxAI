package com.virtixstudio.kruxai.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import com.virtixstudio.kruxai.utils.VoiceStyler;
import java.util.Locale;

/** Réglage de la voix de Krux (vitesse, hauteur) avec test direct. */
public final class VoiceSettings {
    private VoiceSettings() {}

    public static void show(Context ctx) {
        final float oldRate = VoiceStyler.userRate, oldPitch = VoiceStyler.userPitch;
        final TextToSpeech[] tts = new TextToSpeech[1];
        tts[0] = new TextToSpeech(ctx.getApplicationContext(), st -> {
            if (st == TextToSpeech.SUCCESS && tts[0] != null) VoiceStyler.prepare(tts[0], Locale.getDefault());
        });

        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * ctx.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, 0);

        TextView t1 = new TextView(ctx); t1.setText("Vitesse");
        SeekBar rate = new SeekBar(ctx); rate.setMax(100);
        rate.setProgress(Math.round((oldRate - 0.6f) * 100f));
        TextView t2 = new TextView(ctx); t2.setText("Hauteur");
        SeekBar pitch = new SeekBar(ctx); pitch.setMax(100);
        pitch.setProgress(Math.round((oldPitch - 0.7f) / 0.7f * 100f));
        box.addView(t1); box.addView(rate); box.addView(t2); box.addView(pitch);

        AlertDialog d = new AlertDialog.Builder(ctx)
            .setTitle("Voix de Krux")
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
        d.show();
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            VoiceStyler.userRate = 0.6f + rate.getProgress() / 100f;
            VoiceStyler.userPitch = 0.7f + pitch.getProgress() * 0.007f;
            VoiceStyler.speak(tts[0], "Voilà ma voix. Impressionnant, je sais. Maintenant, on fait quoi ?", "krux_test");
        });
    }
}
