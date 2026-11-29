package com.virtixstudio.kruxai.core;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONException;
import org.json.JSONObject;

/** Connexion GitHub sans jeton à créer : Device Flow (code à saisir sur github.com/login/device). */
public final class GithubDeviceFlow {
    private GithubDeviceFlow() {}

    public static final class Code {
        public String userCode = "", verifyUrl = "", deviceCode = "";
        public int interval = 5, expiresIn = 900;
    }

    /** Identifiant de l'OAuth App (clé github_client_id de krux_config.json), ou "" si absent. */
    public static String clientId(Context c) {
        try (InputStream in = c.getAssets().open("krux_config.json")) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            String id = new JSONObject(new String(b.toByteArray(), StandardCharsets.UTF_8)).optString("github_client_id", "").trim();
            return id.matches("[A-Za-z0-9._-]{8,40}") ? id : "";
        } catch (Exception e) {
            return "";
        }
    }

    public static Code start(String clientId) throws IOException {
        JSONObject j = post("https://github.com/login/device/code", "client_id=" + clientId + "&scope=repo");
        Code c = new Code();
        c.userCode = j.optString("user_code", "");
        c.verifyUrl = j.optString("verification_uri", "https://github.com/login/device");
        c.deviceCode = j.optString("device_code", "");
        c.interval = Math.max(5, j.optInt("interval", 5));
        c.expiresIn = j.optInt("expires_in", 900);
        if (c.userCode.isEmpty() || c.deviceCode.isEmpty())
            throw new IOException("GitHub : " + j.optString("error_description", j.optString("error", "réponse vide")));
        return c;
    }

    /** Attend la validation de l'utilisateur et rend le jeton. Lève IOException si refus, expiration ou annulation. */
    public static String poll(String clientId, String deviceCode, int interval, long expiresMs, AtomicBoolean cancel) throws IOException {
        long end = System.currentTimeMillis() + expiresMs;
        int wait = Math.max(5, interval);
        while (System.currentTimeMillis() < end) {
            try {
                Thread.sleep(wait * 1000L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("interrompu");
            }
            if (cancel.get()) throw new IOException("annulé");
            JSONObject j = post("https://github.com/login/oauth/access_token",
                    "client_id=" + clientId + "&device_code=" + deviceCode
                    + "&grant_type=urn:ietf:params:oauth:grant-type:device_code");
            String t = j.optString("access_token", "");
            if (!t.isEmpty()) return t;
            String err = j.optString("error", "");
            if (err.equals("slow_down")) wait += 5;
            else if (!err.equals("authorization_pending")) throw new IOException("GitHub : " + err);
        }
        throw new IOException("code expiré");
    }

    private static JSONObject post(String url, String form) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setRequestMethod("POST");
            c.setConnectTimeout(20000);
            c.setReadTimeout(20000);
            c.setDoOutput(true);
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            try (OutputStream o = c.getOutputStream()) {
                o.write(form.getBytes(StandardCharsets.UTF_8));
            }
            InputStream in = c.getResponseCode() < 400 ? c.getInputStream() : c.getErrorStream();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            if (in != null) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            }
            return new JSONObject(new String(b.toByteArray(), StandardCharsets.UTF_8));
        } catch (JSONException e) {
            throw new IOException("réponse GitHub illisible");
        } finally {
            c.disconnect();
        }
    }
}
