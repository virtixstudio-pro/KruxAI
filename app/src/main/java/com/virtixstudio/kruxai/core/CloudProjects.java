package com.virtixstudio.kruxai.core;

import com.google.firebase.auth.FirebaseUser;

import org.json.JSONArray;
import org.json.JSONObject;

/** Branche ProjectBackup sur le Worker de stockage du compte (WorkerStore). À appeler hors du thread principal. */
public final class CloudProjects {

    private CloudProjects() { }

    /** Faux si le Worker n'est pas configuré ou si personne n'est connecté. */
    public static boolean available(FirebaseUser u) {
        return u != null && KruxConfig.workerEnabled();
    }

    public static ProjectBackup.Remote remote(final FirebaseUser u) {
        return new ProjectBackup.Remote() {
            @Override public void put(String path, byte[] data) throws Exception { WorkerStore.put(u, path, data); }
            @Override public byte[] get(String path) throws Exception { return WorkerStore.get(u, path); }
            @Override public void delete(String path) throws Exception { WorkerStore.delete(u, path); }
            @Override public ProjectBackup.Info info() throws Exception {
                JSONObject j = WorkerStore.list(u);
                ProjectBackup.Info i = new ProjectBackup.Info();
                i.used = j.optLong("used", 0);
                i.quota = j.optLong("quota", 0);
                JSONArray fs = j.optJSONArray("files");
                if (fs != null) for (int k = 0; k < fs.length(); k++) {
                    JSONObject f = fs.optJSONObject(k);
                    if (f != null) i.sizes.put(f.optString("path"), f.optLong("size", 0));
                }
                return i;
            }
        };
    }
}
