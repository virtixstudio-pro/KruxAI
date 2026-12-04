package com.virtixstudio.kruxai;

import android.app.Application;
import android.content.Context;
import android.content.Intent;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Garde la trace d'un plantage et l'affiche dans un écran à part (CrashActivity), même si l'app plante au démarrage. */
public final class CrashReporter {
    private CrashReporter() { }

    public static File file(Context c) { return new File(c.getFilesDir(), "last_crash.txt"); }

    public static void install(final Application app) {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                File f = file(app);
                long before = f.isFile() ? f.lastModified() : 0;
                StringWriter sw = new StringWriter();
                e.printStackTrace(new PrintWriter(sw));
                String txt = new java.util.Date() + " / fil " + t.getName() + "\n" + sw;
                if (txt.length() > 6000) txt = txt.substring(0, 6000);
                Files.write(f.toPath(), txt.getBytes(StandardCharsets.UTF_8));
                if (System.currentTimeMillis() - before > 5000) {
                    app.startActivity(new Intent(app, CrashActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    Thread.sleep(400);
                }
            } catch (Throwable ignored) { }
            if (prev != null) prev.uncaughtException(t, e);
        });
    }
}
