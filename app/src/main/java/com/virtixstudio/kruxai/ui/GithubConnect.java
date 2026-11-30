package com.virtixstudio.kruxai.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.widget.EditText;
import android.widget.Toast;

import com.virtixstudio.kruxai.core.GithubAccess;
import com.virtixstudio.kruxai.core.GithubDeviceFlow;

import java.util.concurrent.atomic.AtomicBoolean;

/** Fenêtre de connexion GitHub réutilisable partout (code à saisir sur github.com/login/device). À appeler sur le fil principal. */
public final class GithubConnect {

    private GithubConnect() { }

    public static void show(final Activity a, final Runnable then, final Runnable cancel) {
        final String cid = GithubDeviceFlow.clientId(a);
        if (cid.isEmpty()) { manual(a, then, cancel); return; }
        final AtomicBoolean stop = new AtomicBoolean(false);
        new Thread(() -> {
            try {
                final GithubDeviceFlow.Code code = GithubDeviceFlow.start(cid);
                a.runOnUiThread(() -> {
                    if (a.isFinishing() || a.isDestroyed()) { cancel.run(); return; }
                    final AlertDialog dlg = new AlertDialog.Builder(a)
                            .setTitle("Connexion GitHub")
                            .setMessage("1. Appuie sur « Ouvrir GitHub ».\n2. Entre ce code : " + code.userCode + "\n3. Valide, puis reviens ici : la connexion se termine toute seule.")
                            .setCancelable(false)
                            .setPositiveButton("Ouvrir GitHub", null)
                            .setNeutralButton("Copier le code", null)
                            .setNegativeButton("Annuler", (dd, w) -> { stop.set(true); cancel.run(); })
                            .create();
                    dlg.show();
                    dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v ->
                            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(code.verifyUrl))));
                    dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                        ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("code GitHub", code.userCode));
                    });
                    new Thread(() -> {
                        try {
                            final String tok = GithubDeviceFlow.poll(cid, code.deviceCode, code.interval, code.expiresIn * 1000L, stop);
                            GithubAccess.save(a, tok);
                            a.runOnUiThread(() -> { dlg.dismiss(); then.run(); });
                        } catch (Exception e) {
                            final String msg = String.valueOf(e.getMessage());
                            a.runOnUiThread(() -> {
                                dlg.dismiss();
                                if (!stop.get()) Toast.makeText(a, "Connexion GitHub : " + msg, Toast.LENGTH_LONG).show();
                                cancel.run();
                            });
                        }
                    }).start();
                });
            } catch (Exception e) {
                final String msg = String.valueOf(e.getMessage());
                a.runOnUiThread(() -> {
                    Toast.makeText(a, "Connexion GitHub : " + msg, Toast.LENGTH_LONG).show();
                    cancel.run();
                });
            }
        }).start();
    }

    private static void manual(final Activity a, final Runnable then, final Runnable cancel) {
        final EditText et = new EditText(a);
        et.setHint("github_pat_…");
        et.setSingleLine(true);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(a)
                .setTitle("Jeton GitHub")
                .setMessage("Colle ton jeton personnel (droit « Contents » en lecture et écriture). Il reste sur ce téléphone, hors sauvegarde, et n'est jamais envoyé à l'IA.")
                .setView(et)
                .setCancelable(false)
                .setPositiveButton("Enregistrer", (dd, w) -> {
                    String t = et.getText().toString().trim();
                    if (t.isEmpty()) { cancel.run(); return; }
                    try {
                        GithubAccess.save(a, t);
                    } catch (Exception e) {
                        Toast.makeText(a, "Jeton non enregistré : " + e.getMessage(), Toast.LENGTH_LONG).show();
                        cancel.run();
                        return;
                    }
                    then.run();
                })
                .setNegativeButton("Annuler", (dd, w) -> cancel.run())
                .show();
    }
}
