package com.virtixstudio.kruxai.core;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * GitHub pour l'agent de Krux Code : liste des dépôts, clone, statut, push (un seul commit via l'API Git Data)
 * et création de dépôt. Le jeton est celui de la personne, gardé sur le téléphone, jamais envoyé à l'IA.
 * Le réseau passe par {@link Net} pour pouvoir être testé sans connexion.
 */
public final class GithubTools {

    public static final String REMOTE_FILE = ".krux-remote.json";
    static final long MAX_ZIP = 60L * 1024 * 1024;
    static final int MAX_FILES = 4000;
    static final long MAX_PUSH_FILE = 1_000_000L;
    static final int MAX_PUSH_FILES = 60;

    public static final class Reply {
        public int code;
        public byte[] bytes = new byte[0];
        public String text() { return new String(bytes, StandardCharsets.UTF_8); }
    }

    public interface Net { Reply send(String method, String url, String token, String jsonBody) throws IOException; }

    private final String token;
    private final Net net;

    public GithubTools(String token) { this(token, new RealNet()); }
    public GithubTools(String token, Net net) { this.token = token; this.net = net; }

    // ------------------------------------------------------------------ réseau

    static final class RealNet implements Net {
        @Override public Reply send(String method, String url, String token, String body) throws IOException {
            String cur = url.startsWith("http") ? url : "https://api.github.com" + url;
            String host0 = new URL(cur).getHost();
            for (int hop = 0; hop < 4; hop++) {
                HttpURLConnection c = (HttpURLConnection) new URL(cur).openConnection();
                c.setConnectTimeout(20000);
                c.setReadTimeout(60000);
                c.setInstanceFollowRedirects(false);
                c.setRequestMethod(method);
                // le jeton ne part que vers api.github.com (jamais vers le serveur de téléchargement)
                if (new URL(cur).getHost().equals(host0)) c.setRequestProperty("Authorization", "Bearer " + token);
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
                if (body != null) {
                    c.setDoOutput(true);
                    c.setRequestProperty("Content-Type", "application/json");
                    c.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
                }
                int code = c.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = c.getHeaderField("Location");
                    c.disconnect();
                    if (loc == null) throw new IOException("redirection sans adresse");
                    cur = loc;
                    method = "GET";
                    body = null;
                    continue;
                }
                Reply r = new Reply();
                r.code = code;
                InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
                if (in != null) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        bo.write(buf, 0, n);
                        if (bo.size() > MAX_ZIP + 1024) throw new IOException("réponse trop grosse");
                    }
                    r.bytes = bo.toByteArray();
                }
                c.disconnect();
                return r;
            }
            throw new IOException("trop de redirections");
        }
    }

    private JSONObject api(String method, String path, JSONObject body) throws IOException {
        Reply r = net.send(method, path, token, body == null ? null : body.toString());
        String t = r.text();
        if (r.code == 401) throw new IOException("jeton GitHub refusé (401) : il est faux ou expiré");
        if (r.code == 403 || r.code == 404) {
            String m = "";
            try { m = new JSONObject(t).optString("message", ""); } catch (Exception ignored) { }
            throw new IOException("GitHub " + r.code + " : " + (m.isEmpty() ? "accès refusé ou introuvable (le jeton a-t-il le droit « Contents » en écriture ?)" : m));
        }
        if (r.code >= 400) {
            String m = t.length() > 200 ? t.substring(0, 200) : t;
            try { m = new JSONObject(t).optString("message", m); } catch (Exception ignored) { }
            throw new IOException("GitHub " + r.code + " : " + m);
        }
        try { return t.trim().isEmpty() ? new JSONObject() : new JSONObject(t); }
        catch (Exception e) { throw new IOException("réponse GitHub illisible"); }
    }

    // ------------------------------------------------------------------ outils

    /** Les 30 dépôts les plus récents de la personne. */
    public String repos() throws IOException {
        Reply r = net.send("GET", "/user/repos?per_page=30&sort=updated", token, null);
        if (r.code == 401) throw new IOException("jeton GitHub refusé (401) : il est faux ou expiré");
        if (r.code >= 400) throw new IOException("GitHub " + r.code);
        try {
            JSONArray a = new JSONArray(r.text());
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                sb.append(o.optString("full_name")).append(o.optBoolean("private") ? "  (privé)" : "").append("\n");
            }
            return a.length() == 0 ? "aucun dépôt\n" : sb.toString();
        } catch (Exception e) { throw new IOException("réponse GitHub illisible"); }
    }

    /** Dépôts open source (licence reconnue) pour des mots-clés : les plus populaires d'abord. */
    public String search(String query) throws IOException {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) throw new IOException("mots-clés attendus");
        String enc;
        try { enc = java.net.URLEncoder.encode(q + " stars:>30 archived:false", "UTF-8"); }
        catch (Exception e) { throw new IOException("mots-clés illisibles"); }
        Reply r = net.send("GET", "/search/repositories?q=" + enc + "&sort=stars&per_page=15", token, null);
        if (r.code == 401) throw new IOException("jeton GitHub refusé (401) : il est faux ou expiré");
        if (r.code >= 400) throw new IOException("GitHub " + r.code);
        try {
            JSONArray a = new JSONObject(r.text()).optJSONArray("items");
            StringBuilder sb = new StringBuilder();
            int n = 0;
            for (int i = 0; a != null && i < a.length() && n < 6; i++) {
                JSONObject o = a.getJSONObject(i);
                JSONObject lic = o.optJSONObject("license");
                String spdx = lic == null ? "" : lic.optString("spdx_id", "");
                if (spdx.isEmpty() || spdx.equals("NOASSERTION")) continue;
                String d = o.optString("description", "");
                if (d.equals("null")) d = "";
                if (d.length() > 90) d = d.substring(0, 90) + "…";
                String pushed = o.optString("pushed_at", "");
                sb.append(o.optString("full_name")).append("  ★").append(o.optInt("stargazers_count"))
                  .append("  ").append(spdx)
                  .append(pushed.length() >= 7 ? "  maj " + pushed.substring(0, 7) : "")
                  .append("\n  ").append(d).append("\n");
                n++;
            }
            return n == 0 ? "aucun dépôt open source trouvé : change les mots-clés (en anglais)\n" : sb.toString();
        } catch (Exception e) { throw new IOException("réponse GitHub illisible"); }
    }

    /** Télécharge owner/repo dans root/<nom> et mémorise l'état distant. Rend le dossier du projet. */
    public File clone(String fullName, File root) throws IOException {
        fullName = fullName.trim().replaceAll("^(https?://)?(www\\.)?github\\.com/", "").replaceAll("/+$", "").replaceAll("\\.git$", "");
        if (!fullName.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) throw new IOException("nom attendu : proprietaire/depot");
        JSONObject info = api("GET", "/repos/" + fullName, null);
        String branch = info.optString("default_branch", "main");
        Reply z = net.send("GET", "/repos/" + fullName + "/zipball/" + branch, token, null);
        if (z.code >= 400) throw new IOException("téléchargement impossible (GitHub " + z.code + ")");
        String stem = fullName.substring(fullName.indexOf('/') + 1).replaceAll("[^A-Za-z0-9._-]", "_");
        File dir = new File(root, stem);
        int k = 2;
        while (dir.exists()) dir = new File(root, stem + "-" + (k++));
        if (!dir.mkdirs()) throw new IOException("dossier de projet non créé");
        try {
            unzip(z.bytes, dir);
            writeRemote(dir, fullName, branch, scan(dir));
        } catch (IOException e) {
            CodeToolsFs.deleteTree(dir);
            throw e;
        }
        return dir;
    }

    /** Crée un dépôt privé vide (README initial) puis le clone. */
    public File create(String name, File root) throws IOException { try {
        if (!name.matches("[A-Za-z0-9_.-]{1,60}")) throw new IOException("nom de dépôt : lettres, chiffres, - _ . seulement");
        JSONObject me = api("GET", "/user", null);
        api("POST", "/user/repos", new JSONObject().put("name", name).put("private", true).put("auto_init", true));
        try { Thread.sleep(2500); } catch (InterruptedException ignored) { }
        return clone(me.optString("login") + "/" + name, root);
    } catch (org.json.JSONException e) { throw new IOException("json: " + e.getMessage()); }
    }

    /** Fichiers modifiés depuis le clone ou le dernier push (sans réseau). */
    public String status(File project) throws IOException {
        JSONObject rem = readRemote(project);
        Diff d = diff(project, rem);
        StringBuilder sb = new StringBuilder("dépôt " + rem.optString("repo") + " (branche " + rem.optString("branch") + ")\n");
        if (d.empty()) return sb.append("rien à envoyer : aucun fichier modifié\n").toString();
        for (String p : d.added) sb.append("  nouveau   ").append(p).append("\n");
        for (String p : d.changed) sb.append("  modifié   ").append(p).append("\n");
        for (String p : d.deleted) sb.append("  supprimé  ").append(p).append("\n");
        return sb.toString();
    }

    /** Un seul commit avec tous les changements, poussé sur la branche. */
    public String push(File project, String message) throws IOException { try {
        JSONObject rem = readRemote(project);
        String repo = rem.getString("repo"), branch = rem.optString("branch", "main");
        Diff d = diff(project, rem);
        if (d.empty()) return "rien à envoyer : aucun fichier modifié";
        if (d.total() > MAX_PUSH_FILES) throw new IOException(d.total() + " fichiers modifiés : " + MAX_PUSH_FILES + " au plus par envoi");
        if (message == null || message.trim().isEmpty()) message = "Mise à jour depuis Krux Code";
        String head = api("GET", "/repos/" + repo + "/git/ref/heads/" + branch, null).getJSONObject("object").getString("sha");
        String baseTree = api("GET", "/repos/" + repo + "/git/commits/" + head, null).getJSONObject("tree").getString("sha");
        JSONArray tree = new JSONArray();
        List<String> upl = new ArrayList<>(d.added);
        upl.addAll(d.changed);
        for (String p : upl) {
            byte[] data = Files.readAllBytes(new File(project, p).toPath());
            JSONObject b = api("POST", "/repos/" + repo + "/git/blobs",
                    new JSONObject().put("content", Base64.getEncoder().encodeToString(data)).put("encoding", "base64"));
            tree.put(new JSONObject().put("path", p).put("mode", "100644").put("type", "blob").put("sha", b.getString("sha")));
        }
        for (String p : d.deleted)
            tree.put(new JSONObject().put("path", p).put("mode", "100644").put("type", "blob").put("sha", JSONObject.NULL));
        String newTree = api("POST", "/repos/" + repo + "/git/trees", new JSONObject().put("base_tree", baseTree).put("tree", tree)).getString("sha");
        String commit = api("POST", "/repos/" + repo + "/git/commits",
                new JSONObject().put("message", message).put("tree", newTree).put("parents", new JSONArray().put(head))).getString("sha");
        api("PATCH", "/repos/" + repo + "/git/refs/heads/" + branch, new JSONObject().put("sha", commit).put("force", false));
        writeRemote(project, repo, branch, scan(project));
        return "envoyé sur " + repo + " (" + branch + ") : commit " + commit.substring(0, 7) + ", "
                + d.added.size() + " nouveau(x), " + d.changed.size() + " modifié(s), " + d.deleted.size() + " supprimé(s)";
    } catch (org.json.JSONException e) { throw new IOException("json: " + e.getMessage()); }
    }

    // ------------------------------------------------------------------ état local

    static final class Diff {
        final List<String> added = new ArrayList<>(), changed = new ArrayList<>(), deleted = new ArrayList<>();
        boolean empty() { return added.isEmpty() && changed.isEmpty() && deleted.isEmpty(); }
        int total() { return added.size() + changed.size() + deleted.size(); }
    }

    static String blobSha(byte[] data) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            md.update(("blob " + data.length + "\0").getBytes(StandardCharsets.UTF_8));
            byte[] h = md.digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte x : h) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) { throw new IOException("SHA-1 indisponible"); }
    }

    private static boolean skipDir(String n) {
        return n.equals(".git") || n.equals("build") || n.equals(".gradle") || n.equals("node_modules") || n.equals(".idea") || n.equals("__MACOSX");
    }

    private static boolean skipFile(String n) {
        return n.equals(REMOTE_FILE) || n.equals("local.properties") || n.equals(".DS_Store") || n.startsWith(".import-");
    }

    /** chemin relatif -> SHA git de chaque fichier suivi du projet. */
    static TreeMap<String, String> scan(File dir) throws IOException {
        TreeMap<String, String> out = new TreeMap<>();
        scan(dir, "", out);
        return out;
    }

    private static void scan(File d, String pre, TreeMap<String, String> out) throws IOException {
        File[] all = d.listFiles();
        if (all == null) return;
        for (File f : all) {
            if (f.isDirectory()) { if (!skipDir(f.getName())) scan(f, pre + f.getName() + "/", out); }
            else if (!skipFile(f.getName()) && f.length() <= MAX_PUSH_FILE) out.put(pre + f.getName(), blobSha(Files.readAllBytes(f.toPath())));
        }
    }

    private static Diff diff(File project, JSONObject rem) throws IOException {
        JSONObject base = rem.optJSONObject("files");
        if (base == null) base = new JSONObject();
        TreeMap<String, String> now = scan(project);
        Diff d = new Diff();
        for (java.util.Map.Entry<String, String> e : now.entrySet()) {
            if (!base.has(e.getKey())) d.added.add(e.getKey());
            else if (!base.optString(e.getKey()).equals(e.getValue())) d.changed.add(e.getKey());
        }
        for (Iterator<String> it = base.keys(); it.hasNext(); ) {
            String p = it.next();
            if (!now.containsKey(p)) d.deleted.add(p);
        }
        Collections.sort(d.deleted);
        return d;
    }

    static JSONObject readRemote(File project) throws IOException {
        File f = new File(project, REMOTE_FILE);
        if (!f.isFile()) throw new IOException("ce projet n'est pas lié à un dépôt GitHub (utilise GITHUB: clone proprietaire/depot ou GITHUB: create nom)");
        try { return new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)); }
        catch (Exception e) { throw new IOException("fichier " + REMOTE_FILE + " illisible"); }
    }

    private static void writeRemote(File project, String repo, String branch, TreeMap<String, String> files) throws IOException { try {
        JSONObject o = new JSONObject().put("repo", repo).put("branch", branch).put("files", new JSONObject(files));
        Files.write(new File(project, REMOTE_FILE).toPath(), o.toString().getBytes(StandardCharsets.UTF_8));
    } catch (org.json.JSONException e) { throw new IOException("json: " + e.getMessage()); }
    }

    /** Décompresse le zip d'un dépôt GitHub en retirant son dossier racine. Protégé contre « ../ » et les zip bombes. */
    static void unzip(byte[] zip, File dir) throws IOException {
        String base = dir.getCanonicalPath();
        long total = 0;
        int files = 0;
        try (ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                String name = e.getName().replace('\\', '/');
                int slash = name.indexOf('/');
                if (slash < 0) continue;
                String rel = name.substring(slash + 1);
                if (rel.isEmpty() || e.isDirectory()) continue;
                File out = new File(dir, rel);
                String c = out.getCanonicalPath();
                if (!c.startsWith(base + File.separator)) throw new IOException("zip refusé (chemin dangereux)");
                if (++files > MAX_FILES) throw new IOException("dépôt trop gros (" + MAX_FILES + " fichiers maximum)");
                if (out.getParentFile() != null) out.getParentFile().mkdirs();
                try (FileOutputStream fo = new FileOutputStream(out)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = zin.read(buf)) > 0) {
                        total += n;
                        if (total > MAX_ZIP) throw new IOException("dépôt trop gros (60 Mo maximum)");
                        fo.write(buf, 0, n);
                    }
                }
            }
        }
    }

    /** Petit utilitaire interne (évite de dépendre d'Android). */
    static final class CodeToolsFs {
        static void deleteTree(File f) {
            File[] k = f.listFiles();
            if (k != null) for (File c : k) deleteTree(c);
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }

    /** Résultat du dernier build GitHub Actions et, s'il a échoué, les étapes et erreurs signalées. */
    public String ci(File project) throws IOException {
        JSONObject rem = readRemote(project);
        String repo = rem.optString("repo");
        if (repo.isEmpty()) throw new IOException("projet non relié à un dépôt GitHub");
        JSONArray runs = api("GET", "/repos/" + repo + "/actions/runs?per_page=1", null).optJSONArray("workflow_runs");
        if (runs == null || runs.length() == 0) return "aucun build GitHub Actions pour " + repo;
        JSONObject run = runs.optJSONObject(0);
        String concl = run.optString("conclusion", "");
        if ("null".equals(concl)) concl = "";
        String sha = run.optString("head_sha", "");
        StringBuilder sb = new StringBuilder("dernier build de " + repo + " : " + run.optString("name") + " : "
                + (concl.isEmpty() ? run.optString("status") : concl)
                + " (commit " + (sha.length() > 7 ? sha.substring(0, 7) : sha) + ", " + run.optString("display_title") + ")\n");
        if (!"failure".equals(concl)) return sb.toString();
        JSONArray jobs = api("GET", "/repos/" + repo + "/actions/runs/" + run.optLong("id") + "/jobs", null).optJSONArray("jobs");
        int notes = 0;
        for (int i = 0; jobs != null && i < jobs.length(); i++) {
            JSONObject job = jobs.optJSONObject(i);
            if (job == null || !"failure".equals(job.optString("conclusion"))) continue;
            sb.append("job en échec : ").append(job.optString("name")).append('\n');
            JSONArray steps = job.optJSONArray("steps");
            for (int k = 0; steps != null && k < steps.length(); k++) {
                JSONObject st = steps.optJSONObject(k);
                if (st != null && "failure".equals(st.optString("conclusion"))) sb.append("  étape en échec : ").append(st.optString("name")).append('\n');
            }
            Reply r = net.send("GET", "/repos/" + repo + "/check-runs/" + job.optLong("id") + "/annotations", token, null);
            if (r.code != 200) continue;
            try {
                JSONArray an = new JSONArray(r.text());
                for (int k = 0; k < an.length() && notes < 8; k++) {
                    JSONObject a = an.optJSONObject(k);
                    if (a == null) continue;
                    sb.append("  ").append(a.optString("path")).append(':').append(a.optInt("start_line")).append(' ')
                            .append(a.optString("message").replace('\n', ' ')).append('\n');
                    notes++;
                }
            } catch (Exception ignored) { }
        }
        if (notes == 0) sb.append("(pas de message d'erreur détaillé : ouvre l'onglet Actions du dépôt)\n");
        return sb.toString();
    }
}
