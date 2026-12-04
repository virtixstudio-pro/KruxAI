package com.virtixstudio.kruxai;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Écran minimal (processus séparé) : montre la dernière erreur de Krux et permet de la copier. */
public class CrashActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String txt;
        try {
            txt = new String(Files.readAllBytes(CrashReporter.file(this).toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            txt = "Aucune erreur enregistrée.";
        }
        final String shown = txt;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 48, 32, 32);
        TextView title = new TextView(this);
        title.setText("Krux s'est arrêté. Copie cette erreur et envoie-la.");
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);
        ScrollView sv = new ScrollView(this);
        TextView body = new TextView(this);
        body.setText(shown);
        body.setTextSize(11);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextIsSelectable(true);
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        Button copy = new Button(this);
        copy.setText("Copier l'erreur");
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("erreur Krux", shown));
            Toast.makeText(this, "Copié", Toast.LENGTH_SHORT).show();
        });
        root.addView(copy);
        Button close = new Button(this);
        close.setText("Fermer");
        close.setOnClickListener(v -> finish());
        root.addView(close);
        setContentView(root);
    }
}
