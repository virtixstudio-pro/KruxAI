package com.virtixstudio.kruxai.core;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;

/**
 * Photo d'un projet avant les modifications de l'agent, pour « Annuler la demande ».
 * Java pur. Ne touche ni .git, build, node_modules… ni le fichier de liaison GitHub.
 */
public final class ProjectSnapshot {

    public static final long MAX_TOTAL = 12L * 1024 * 1024;
    public static final int MAX_FILES = 3000;

    private final File dir;
    private final Map<String, byte[]> files = new TreeMap<>();
    /** Faux si le projet était trop gros : l'annulation n'est alors pas garantie. */
    public final boolean complete;

    private ProjectSnapshot(File dir, boolean complete) { this.dir = dir; this.complete = complete; }

    static boolean skipDir(String n) {
        return n.equals(".git") || n.equals("build") || n.equals(".gradle") || n.equals("node_modules") || n.equals(".idea") || n.equals("__MACOSX");
    }

    static boolean skipFile(String n) { return n.equals(GithubTools.REMOTE_FILE) || n.startsWith(".import-"); }

    public static ProjectSnapshot take(File dir) throws IOException {
        ProjectSnapshot s = new ProjectSnapshot(dir, false);
        boolean ok = s.collect(dir, "", new long[]{0});
        ProjectSnapshot out = new ProjectSnapshot(dir, ok);
        out.files.putAll(s.files);
        return out;
    }

    private boolean collect(File d, String pre, long[] total) throws IOException {
        File[] all = d.listFiles();
        if (all == null) return true;
        Arrays.sort(all);
        for (File f : all) {
            if (f.isDirectory()) {
                if (!skipDir(f.getName()) && !collect(f, pre + f.getName() + "/", total)) return false;
            } else if (!skipFile(f.getName())) {
                total[0] += f.length();
                if (total[0] > MAX_TOTAL || files.size() >= MAX_FILES) return false;
                files.put(pre + f.getName(), Files.readAllBytes(f.toPath()));
            }
        }
        return true;
    }

    /** Remet le projet dans l'état de la photo. Rend le nombre de fichiers remis, retirés ou recréés. */
    public int restore() throws IOException {
        int n = 0;
        Map<String, File> now = new TreeMap<>();
        list(dir, "", now);
        for (Map.Entry<String, File> e : now.entrySet())
            if (!files.containsKey(e.getKey()) && e.getValue().delete()) n++;
        for (Map.Entry<String, byte[]> e : files.entrySet()) {
            File f = new File(dir, e.getKey());
            boolean same = f.isFile() && f.length() == e.getValue().length && Arrays.equals(Files.readAllBytes(f.toPath()), e.getValue());
            if (same) continue;
            if (f.getParentFile() != null) f.getParentFile().mkdirs();
            Files.write(f.toPath(), e.getValue());
            n++;
        }
        return n;
    }

    private void list(File d, String pre, Map<String, File> out) {
        File[] all = d.listFiles();
        if (all == null) return;
        for (File f : all) {
            if (f.isDirectory()) { if (!skipDir(f.getName())) list(f, pre + f.getName() + "/", out); }
            else if (!skipFile(f.getName())) out.put(pre + f.getName(), f);
        }
    }
}
