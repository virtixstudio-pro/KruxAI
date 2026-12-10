package com.virtixstudio.kruxai.core;

import android.content.Context;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Accès GitHub partagé par tout Krux (chat, Studio, Krux Code) : même jeton, même dossier de projets.
 * Le jeton reste dans noBackupFilesDir, hors sauvegarde, et n'est jamais envoyé à l'IA.
 */
public final class GithubAccess {

    private GithubAccess() { }

    public static File tokenFile(Context c) { return new File(c.getNoBackupFilesDir(), "gh_token"); }

    public static File projectsRoot(Context c) { return new File(c.getFilesDir(), "projects"); }

    public static String token(Context c) {
        try {
            File f = tokenFile(c);
            return f.isFile() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).trim() : "";
        } catch (IOException e) {
            return "";
        }
    }

    public static void save(Context c, String t) throws IOException {
        Files.write(tokenFile(c).toPath(), t.getBytes(StandardCharsets.UTF_8));
    }

    /** Dossier d'un projet déjà présent dans Krux Code, ou exception avec la liste des projets. */
    static File project(Context c, String name) throws IOException {
        File root = projectsRoot(c);
        String n = name == null ? "" : name.trim();
        File d = new File(root, n);
        boolean ok = !n.isEmpty() && d.isDirectory() && d.getCanonicalPath().startsWith(root.getCanonicalPath() + File.separator);
        if (ok) return d;
        StringBuilder sb = new StringBuilder("projet introuvable");
        File[] all = root.listFiles();
        if (all != null && all.length > 0) {
            sb.append(" ; projets : ");
            int k = 0;
            for (File f : all) if (f.isDirectory()) sb.append(k++ > 0 ? ", " : "").append(f.getName());
        } else sb.append(" ; aucun projet : fais d'abord clone proprietaire/depot");
        throw new IOException(sb.toString());
    }

    /**
     * Exécute une commande : repos | clone proprietaire/depot | create nom | status projet | push projet message | deconnecter.
     * Bloque : à appeler hors du thread principal.
     */
    public static String run(Context c, String arg) throws Exception {
        String a = arg == null ? "" : arg.trim();
        String cmd = a.contains(" ") ? a.substring(0, a.indexOf(' ')) : a;
        String rest = a.contains(" ") ? a.substring(a.indexOf(' ') + 1).trim() : "";
        if (cmd.equals("deconnecter")) {
            //noinspection ResultOfMethodCallIgnored
            tokenFile(c).delete();
            return "jeton GitHub effacé de ce téléphone";
        }
        String tok = token(c);
        if (tok.isEmpty()) return "ERREUR : pas de jeton GitHub";
        GithubTools g = new GithubTools(tok);
        File root = projectsRoot(c);
        //noinspection ResultOfMethodCallIgnored
        root.mkdirs();
        switch (cmd) {
            case "search":
                return g.search(rest);
            case "repos":
                return g.repos();
            case "clone":
            case "create": {
                File d = cmd.equals("clone") ? g.clone(rest, root) : g.create(rest, root);
                return "projet ouvert : " + d.getName() + " (" + ProjectStore.treeFiles(d) + " fichiers), disponible dans Krux Code.";
            }
            case "status": {
                return g.status(project(c, rest));
            }
            case "push": {
                String name = rest.contains(" ") ? rest.substring(0, rest.indexOf(' ')) : rest;
                String msg = rest.contains(" ") ? rest.substring(rest.indexOf(' ') + 1).trim() : "";
                if (msg.isEmpty()) return "ERREUR : push projet message";
                return g.push(project(c, name), msg);
            }
            default:
                return "ERREUR : commande GitHub inconnue (repos, clone proprietaire/depot, create nom, status projet, push projet message, deconnecter)";
        }
    }
}
