package com.virtixstudio.kruxai.core;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Outils de l'agent Krux Code : lire, lister, chercher, écrire, patcher et un mini-terminal.
 * Java pur, enfermé dans UN dossier de projet (chemin canonique : pas d'évasion par « .. »).
 * Une action par tour : « OUTIL: argument », puis éventuellement le contenu sur les lignes suivantes.
 */
public final class CodeTools {

    public static final int MAX_READ_LINES = 200;
    public static final int MAX_OUT_CHARS = 3500;
    public static final long MAX_FILE = 1_000_000L;

    /** Une action demandée par l'IA. */
    public static final class Call {
        public final String tool;
        public final String arg;
        public final String body;
        Call(String tool, String arg, String body) { this.tool = tool; this.arg = arg; this.body = body; }
        /** Vrai si l'action modifie des fichiers. */
        public boolean writes() {
            if (tool.equals("TERMINAL")) {
                String c = arg.trim().split("\\s+")[0];
                return c.equals("mkdir") || c.equals("mv") || c.equals("cp") || c.equals("rm") || c.equals("touch") || arg.contains(">");
            }
            return tool.equals("ECRIRE") || tool.equals("PATCH") || tool.equals("SUPPRIMER");
        }
        public String label() { return tool + (arg.isEmpty() ? "" : " " + arg); }
    }

    private static final Pattern HEAD = Pattern.compile(
            "(?m)^\\s*(LIRE|LISTER|CHERCHER|ECRIRE|PATCH|SUPPRIMER|TERMINAL|GITHUB|JS)\\s*:\\s*(.*?)\\s*$");

    private final File project;
    private final String base;

    public CodeTools(File project) throws IOException {
        this.project = project;
        this.base = project.getCanonicalPath();
    }

    /** Première action trouvée dans la réponse (hors réflexion), ou null. */
    public static Call parse(String response) {
        if (response == null) return null;
        String r = response.replaceAll("(?s)<REFLEXION>.*?</REFLEXION>", "");
        Matcher m = HEAD.matcher(r);
        if (!m.find()) return null;
        String tool = m.group(1), arg = m.group(2);
        String rest = r.substring(m.end());
        if (rest.startsWith("\n")) rest = rest.substring(1);
        // le contenu s'arrête à une ligne FIN ; les clôtures ``` autour du contenu sont retirées
        int fin = rest.indexOf("\nFIN");
        String body = fin >= 0 ? rest.substring(0, fin) : rest;
        body = body.replaceAll("^\\s*```[^\\n]*\\n", "").replaceAll("\\n?```\\s*$", "");
        if (!(tool.equals("ECRIRE") || tool.equals("PATCH") || tool.equals("JS"))) body = "";
        return new Call(tool, arg, body);
    }

    // ------------------------------------------------------------------ aperçu et plan

    /** Lectures groupées : si la première action est une lecture, toutes les lectures de la réponse (5 au plus). */
    public static java.util.List<Call> batch(String response, Call first) {
        java.util.List<Call> out = new java.util.ArrayList<>();
        out.add(first);
        if (response == null || !isRead(first.tool)) return out;
        String r = response.replaceAll("(?s)<REFLEXION>.*?</REFLEXION>", "");
        Matcher m = HEAD.matcher(r);
        boolean skip = true;
        while (m.find() && out.size() < 5) {
            if (skip) { skip = false; continue; }
            if (!isRead(m.group(1))) break;
            out.add(new Call(m.group(1), m.group(2), ""));
        }
        return out;
    }

    public static boolean isRead(String tool) {
        return tool.equals("LIRE") || tool.equals("LISTER") || tool.equals("CHERCHER");
    }

    /** Aperçu sans rien écrire : {ancien, nouveau} pour ECRIRE ou PATCH, null si autre outil ou si l'action échouera (run donne l'erreur). */
    public String[] preview(Call c) {
        try {
            if (c.tool.equals("ECRIRE")) {
                File f = resolve(c.arg.trim());
                if (f.isDirectory() || c.body.length() > MAX_FILE) return null;
                return new String[]{f.isFile() ? read(f) : "", c.body};
            }
            if (c.tool.equals("PATCH")) {
                File f = resolve(c.arg.trim());
                if (!f.isFile()) return null;
                String old = read(f);
                String[] err = new String[1];
                String res = applyEdits(old, c.body, err);
                return res == null ? null : new String[]{old, res};
            }
        } catch (Exception ignored) { }
        return null;
    }

    /** Plan affiché à l'écran : text = titre puis étapes (☑ faite, ▶ en cours, ☐ à faire) ; rest = la réponse sans le plan. */
    public static final class Plan {
        public final String text;
        public final String rest;
        Plan(String text, String rest) { this.text = text; this.rest = rest; }
    }

    /** Bloc « PLAN: titre » suivi de lignes « - [ ] étape » (FIN facultatif). Ce n'est pas une action. Null s'il n'y en a pas. */
    public static Plan extractPlan(String response) {
        if (response == null) return null;
        String r = response.replaceAll("(?s)<REFLEXION>.*?</REFLEXION>", "");
        String[] ls = r.split("\n", -1);
        Pattern head = Pattern.compile("^\\s*PLAN\\s*:\\s*(.*?)\\s*$");
        Pattern step = Pattern.compile("^\\s*[-*]\\s*\\[([ xX]?)\\]\\s*(.*?)\\s*$");
        int at = -1;
        for (int i = 0; i < ls.length && at < 0; i++) if (head.matcher(ls[i]).matches()) at = i;
        if (at < 0) return null;
        Matcher hm = head.matcher(ls[at]);
        hm.matches();
        StringBuilder sb = new StringBuilder();
        if (!hm.group(1).isEmpty()) sb.append(hm.group(1)).append('\n');
        int i = at + 1;
        int n = 0;
        boolean current = false;
        for (; i < ls.length; i++) {
            Matcher sm = step.matcher(ls[i]);
            if (!sm.matches()) break;
            boolean done = !sm.group(1).trim().isEmpty();
            sb.append(done ? "☑ " : (!current ? "▶ " : "☐ ")).append(sm.group(2)).append('\n');
            if (!done) current = true;
            n++;
        }
        if (n == 0) return null;
        if (i < ls.length && ls[i].trim().equals("FIN")) i++;
        StringBuilder rest = new StringBuilder();
        for (int k = 0; k < at; k++) rest.append(ls[k]).append('\n');
        for (int k = i; k < ls.length; k++) rest.append(ls[k]).append(k < ls.length - 1 ? "\n" : "");
        return new Plan(sb.toString().trim(), rest.toString().trim());
    }

    // ------------------------------------------------------------------ chemins

    public File resolve(String rel) throws IOException {
        String p = rel == null ? "" : rel.trim();
        if (p.startsWith("\"") && p.endsWith("\"") && p.length() > 1) p = p.substring(1, p.length() - 1);
        while (p.startsWith("/")) p = p.substring(1);
        if (p.equals(".")) p = "";
        File f = p.isEmpty() ? project : new File(project, p);
        String c = f.getCanonicalPath();
        if (!(c.equals(base) || c.startsWith(base + File.separator))) throw new IOException("chemin hors du projet : " + rel);
        return f;
    }

    private String rel(File f) {
        try {
            String c = f.getCanonicalPath();
            return c.equals(base) ? "." : c.substring(base.length() + 1).replace(File.separatorChar, '/');
        } catch (IOException e) { return f.getName(); }
    }

    static boolean skip(String name) {
        return name.equals(".git") || name.equals("build") || name.equals(".gradle") || name.equals("node_modules") || name.equals(".krux-remote.json")
                || name.equals(".idea") || name.equals("__MACOSX");
    }

    private static boolean binary(File f) {
        try (java.io.InputStream in = new java.io.FileInputStream(f)) {
            byte[] b = new byte[2048];
            int n = in.read(b);
            for (int i = 0; i < n; i++) if (b[i] == 0) return true;
        } catch (IOException e) { return true; }
        return false;
    }

    private static String read(File f) throws IOException {
        if (f.length() > MAX_FILE) throw new IOException("fichier trop gros (1 Mo maximum)");
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
    }

    private static String cut(String s) {
        return s.length() <= MAX_OUT_CHARS ? s : s.substring(0, MAX_OUT_CHARS) + "\n[…sortie coupée : précise avec LIRE chemin:début-fin ou CHERCHER]";
    }

    // ------------------------------------------------------------------ exécution

    /** Exécute l'action et rend toujours un texte (le résultat ou « ERREUR : … »). Jamais d'exception. */
    public String run(Call c) {
        try {
            switch (c.tool) {
                case "LIRE": return cut(lire(c.arg));
                case "LISTER": return cut(lister(c.arg));
                case "CHERCHER": return cut(chercher(c.arg));
                case "ECRIRE": return ecrire(c.arg, c.body);
                case "PATCH": return patch(c.arg, c.body);
                case "SUPPRIMER": return rm(c.arg, false);
                case "TERMINAL": return cut(terminal(c.arg));
                default: return "ERREUR : outil inconnu " + c.tool;
            }
        } catch (Exception e) {
            return "ERREUR : " + e.getMessage();
        }
    }

    /** LIRE chemin  ou  LIRE chemin:début-fin (numéros de ligne affichés). */
    private String lire(String arg) throws IOException {
        String path = arg.trim();
        int from = 1, to = MAX_READ_LINES;
        Matcher m = Pattern.compile("^(.*?):(\\d+)(?:-(\\d+))?$").matcher(path);
        if (m.find()) {
            path = m.group(1);
            from = Math.max(1, Integer.parseInt(m.group(2)));
            to = m.group(3) == null ? from + MAX_READ_LINES - 1 : Integer.parseInt(m.group(3));
        }
        File f = resolve(path);
        if (!f.isFile()) throw new IOException("fichier introuvable : " + path);
        if (binary(f)) throw new IOException("fichier binaire : " + path);
        String[] lines = read(f).replace("\r\n", "\n").split("\n", -1);
        to = Math.min(Math.min(to, lines.length), from + MAX_READ_LINES - 1);
        if (from > lines.length) throw new IOException("le fichier n'a que " + lines.length + " lignes");
        StringBuilder sb = new StringBuilder(rel(f) + " (" + lines.length + " lignes), lignes " + from + "-" + to + " :\n");
        for (int i = from; i <= to; i++) sb.append(i).append("\t").append(lines[i - 1]).append("\n");
        if (to < lines.length) sb.append("[suite : LIRE ").append(rel(f)).append(":").append(to + 1).append("]\n");
        return sb.toString();
    }

    private String lister(String arg) throws IOException {
        File d = resolve(arg.isEmpty() ? "." : arg);
        if (!d.isDirectory()) throw new IOException("dossier introuvable : " + arg);
        File[] all = d.listFiles();
        if (all == null) throw new IOException("dossier illisible");
        Arrays.sort(all, (a, b) -> a.isDirectory() != b.isDirectory() ? (a.isDirectory() ? -1 : 1) : a.getName().compareToIgnoreCase(b.getName()));
        StringBuilder sb = new StringBuilder(rel(d) + "/ :\n");
        int n = 0;
        for (File f : all) {
            if (skip(f.getName()) || f.getName().startsWith(".import-")) continue;
            sb.append(f.isDirectory() ? "  " + f.getName() + "/\n" : "  " + f.getName() + "  (" + f.length() + " o)\n");
            if (++n >= 120) { sb.append("  […]\n"); break; }
        }
        return sb.toString();
    }

    private void walk(File d, List<File> out, int max) {
        File[] all = d.listFiles();
        if (all == null) return;
        Arrays.sort(all, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (File f : all) {
            if (out.size() >= max) return;
            if (f.isDirectory()) { if (!skip(f.getName())) walk(f, out, max); }
            else out.add(f);
        }
    }

    /** CHERCHER motif  ou  CHERCHER motif | dossier  (expression régulière, sinon texte brut). */
    private String chercher(String arg) throws IOException {
        String pat = arg, where = ".";
        int bar = arg.lastIndexOf('|');
        if (bar > 0) { pat = arg.substring(0, bar).trim(); where = arg.substring(bar + 1).trim(); }
        Pattern p;
        try { p = Pattern.compile(pat, Pattern.CASE_INSENSITIVE); }
        catch (Exception e) { p = Pattern.compile(Pattern.quote(pat), Pattern.CASE_INSENSITIVE); }
        File d = resolve(where);
        List<File> files = new ArrayList<>();
        if (d.isFile()) files.add(d); else walk(d, files, 3000);
        StringBuilder sb = new StringBuilder();
        int hits = 0;
        for (File f : files) {
            if (f.length() > 300_000 || binary(f)) continue;
            String[] lines;
            try { lines = read(f).split("\n", -1); } catch (IOException e) { continue; }
            for (int i = 0; i < lines.length; i++) {
                if (p.matcher(lines[i]).find()) {
                    String l = lines[i].trim();
                    sb.append(rel(f)).append(":").append(i + 1).append(": ").append(l.length() > 140 ? l.substring(0, 140) + "…" : l).append("\n");
                    if (++hits >= 60) return sb + "[60 résultats maximum : précise le motif]\n";
                }
            }
        }
        return hits == 0 ? "aucun résultat pour « " + pat + " »\n" : sb.toString();
    }

    private String ecrire(String path, String body) throws IOException {
        if (path.isEmpty()) throw new IOException("ECRIRE : il manque le chemin");
        File f = resolve(path);
        if (f.isDirectory()) throw new IOException(path + " est un dossier");
        if (body.length() > MAX_FILE) throw new IOException("contenu trop gros (1 Mo maximum)");
        boolean existed = f.exists();
        File parent = f.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) throw new IOException("dossier non créé");
        Files.write(f.toPath(), body.getBytes(StandardCharsets.UTF_8));
        return (existed ? "fichier réécrit : " : "fichier créé : ") + rel(f) + " (" + body.split("\n", -1).length + " lignes)";
    }

    /** PATCH chemin + un ou plusieurs blocs <<<<<<< CHERCHER / ======= / >>>>>>> REMPLACER. Tout ou rien. */
    private String patch(String path, String body) throws IOException {
        File f = resolve(path);
        if (!f.isFile()) throw new IOException("fichier introuvable : " + path);
        String err[] = new String[1];
        String res = applyEdits(read(f), body, err);
        if (res == null) throw new IOException(err[0] + " Rien n'a été modifié.");
        Files.write(f.toPath(), res.getBytes(StandardCharsets.UTF_8));
        return "patch appliqué : " + rel(f);
    }

    /** Même format que l'éditeur de Krux Code ; rend null (et le motif dans err) si un bloc échoue. */
    public static String applyEdits(String text, String answer, String[] err) {
        String t = text.replace("\r\n", "\n");
        Matcher m = Pattern.compile("(?s)<<<<<<< CHERCHER[ \\t]*\\n(.*?)\\n=======[ \\t]*\\n(.*?)\\n?>>>>>>> REMPLACER").matcher(answer);
        int n = 0;
        while (m.find()) {
            n++;
            String search = m.group(1), repl = m.group(2);
            int at = t.indexOf(search);
            if (at >= 0 && t.indexOf(search, at + 1) >= 0) { err[0] = "Le bloc " + n + " correspond à plusieurs endroits."; return null; }
            int len = search.length();
            if (at < 0) {
                String[] tl = t.split("\n", -1), sl = search.split("\n", -1);
                int found = -1;
                for (int i = 0; i + sl.length <= tl.length && found < 0; i++) {
                    boolean ok = true;
                    for (int j = 0; j < sl.length && ok; j++) ok = tl[i + j].replaceAll("\\s+$", "").equals(sl[j].replaceAll("\\s+$", ""));
                    if (ok) found = i;
                }
                if (found < 0) { err[0] = "Le bloc " + n + " est introuvable dans le fichier."; return null; }
                int start = 0;
                for (int i = 0; i < found; i++) start += tl[i].length() + 1;
                int end = start;
                for (int j = 0; j < sl.length; j++) end += tl[found + j].length() + (j < sl.length - 1 ? 1 : 0);
                at = start; len = end - start;
            }
            t = t.substring(0, at) + repl + t.substring(at + len);
        }
        if (n == 0) { err[0] = "Aucun bloc de modification lisible."; return null; }
        return t;
    }

    private String rm(String path, boolean recursive) throws IOException {
        File f = resolve(path);
        if (f.equals(project) || !f.exists()) throw new IOException("rien à supprimer : " + path);
        if (f.isDirectory()) {
            if (!recursive) throw new IOException(path + " est un dossier (rm -r pour le supprimer)");
            deleteTree(f);
        } else if (!f.delete()) throw new IOException("suppression impossible");
        return "supprimé : " + path;
    }

    private static void deleteTree(File f) {
        File[] k = f.listFiles();
        if (k != null) for (File c : k) deleteTree(c);
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    // ------------------------------------------------------------------ mini-terminal (Java, sans shell)

    /** pwd ls cat head tail grep find wc tree mkdir touch mv cp rm echo (> et >>). Tout reste dans le projet. */
    private String terminal(String line) throws IOException {
        String cmdline = line.trim();
        String redirect = null; boolean app = false;
        Matcher rd = Pattern.compile("^(.*?)\\s*(>>?)\\s*(\\S+)$").matcher(cmdline);
        if (rd.find() && cmdline.startsWith("echo")) { cmdline = rd.group(1); app = rd.group(2).equals(">>"); redirect = rd.group(3); }
        List<String> a = tokens(cmdline);
        if (a.isEmpty()) throw new IOException("commande vide");
        String c = a.get(0);
        List<String> p = new ArrayList<>(), fl = new ArrayList<>();
        for (int i = 1; i < a.size(); i++) (a.get(i).startsWith("-") && a.get(i).length() > 1 ? fl : p).add(a.get(i));
        switch (c) {
            case "pwd": return "/" + (rel(project).equals(".") ? "" : "") + project.getName() + "\n";
            case "ls": return lister(p.isEmpty() ? "." : p.get(0));
            case "cat": {
                if (p.isEmpty()) throw new IOException("cat : il manque le fichier");
                StringBuilder sb = new StringBuilder();
                for (String x : p) sb.append(lire(x)).append("\n");
                return sb.toString();
            }
            case "head": case "tail": {
                if (p.isEmpty()) throw new IOException(c + " : il manque le fichier");
                int n = 10;
                for (int i = 1; i < a.size() - 1; i++) if (a.get(i).equals("-n")) { n = Math.max(1, Math.min(200, Integer.parseInt(a.get(i + 1)))); p.remove(a.get(i + 1)); }
                File f = resolve(p.get(0));
                if (!f.isFile() || binary(f)) throw new IOException("fichier illisible : " + p.get(0));
                String[] L = read(f).split("\n", -1);
                int s = c.equals("head") ? 0 : Math.max(0, L.length - n), e = c.equals("head") ? Math.min(n, L.length) : L.length;
                StringBuilder sb = new StringBuilder();
                for (int i = s; i < e; i++) sb.append(i + 1).append("\t").append(L[i]).append("\n");
                return sb.toString();
            }
            case "grep": {
                if (p.isEmpty()) throw new IOException("grep : il manque le motif");
                return chercher(p.get(0) + (p.size() > 1 ? " | " + p.get(1) : ""));
            }
            case "find": {
                String name = null;
                for (int i = 1; i < a.size() - 1; i++) if (a.get(i).equals("-name")) name = a.get(i + 1);
                File d = resolve(p.isEmpty() || p.get(0).equals(name) ? "." : p.get(0));
                List<File> fs = new ArrayList<>();
                walk(d, fs, 3000);
                Pattern glob = name == null ? null : Pattern.compile(name.replace(".", "\\.").replace("*", ".*").replace("?", "."), Pattern.CASE_INSENSITIVE);
                StringBuilder sb = new StringBuilder();
                int n = 0;
                for (File f : fs) if (glob == null || glob.matcher(f.getName()).matches()) { sb.append(rel(f)).append("\n"); if (++n >= 100) { sb.append("[…]\n"); break; } }
                return n == 0 ? "aucun fichier\n" : sb.toString();
            }
            case "wc": {
                if (p.isEmpty()) throw new IOException("wc : il manque le fichier");
                File f = resolve(p.get(0));
                if (!f.isFile() || binary(f)) throw new IOException("fichier illisible");
                String s = read(f);
                return s.split("\n", -1).length + " lignes, " + s.length() + " caractères  " + p.get(0) + "\n";
            }
            case "tree": {
                File d = resolve(p.isEmpty() ? "." : p.get(0));
                StringBuilder sb = new StringBuilder();
                tree(d, "", 0, sb, new int[]{0});
                return sb.toString();
            }
            case "mkdir": {
                if (p.isEmpty()) throw new IOException("mkdir : il manque le nom");
                File d = resolve(p.get(0));
                if (!d.exists() && !d.mkdirs()) throw new IOException("dossier non créé");
                return "dossier prêt : " + rel(d);
            }
            case "touch": {
                if (p.isEmpty()) throw new IOException("touch : il manque le nom");
                File f = resolve(p.get(0));
                if (f.getParentFile() != null) f.getParentFile().mkdirs();
                if (!f.exists() && !f.createNewFile()) throw new IOException("fichier non créé");
                return "ok : " + rel(f);
            }
            case "mv": case "cp": {
                if (p.size() < 2) throw new IOException(c + " : il faut une source et une destination");
                File s = resolve(p.get(0)), d = resolve(p.get(1));
                if (!s.isFile()) throw new IOException(c + " : seulement des fichiers (" + p.get(0) + ")");
                if (d.isDirectory()) d = new File(d, s.getName());
                if (d.getParentFile() != null) d.getParentFile().mkdirs();
                if (c.equals("mv")) Files.move(s.toPath(), d.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                else Files.copy(s.toPath(), d.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                return c + " : " + rel(s) + " -> " + rel(d);
            }
            case "rm": return rm(p.isEmpty() ? "" : p.get(0), fl.contains("-r") || fl.contains("-rf") || fl.contains("-fr"));
            case "echo": {
                String text = String.join(" ", p);
                if (redirect == null) return text + "\n";
                File f = resolve(redirect);
                if (f.getParentFile() != null) f.getParentFile().mkdirs();
                String old = app && f.isFile() ? read(f) : "";
                Files.write(f.toPath(), (old + text + "\n").getBytes(StandardCharsets.UTF_8));
                return "écrit dans " + rel(f);
            }
            default:
                throw new IOException("commande inconnue : " + c + " (disponibles : pwd ls cat head tail grep find wc tree mkdir touch mv cp rm echo)");
        }
    }

    private void tree(File d, String pre, int depth, StringBuilder sb, int[] count) {
        if (depth > 4 || count[0] > 150) return;
        File[] all = d.listFiles();
        if (all == null) return;
        Arrays.sort(all, (a, b) -> a.isDirectory() != b.isDirectory() ? (a.isDirectory() ? -1 : 1) : a.getName().compareToIgnoreCase(b.getName()));
        for (File f : all) {
            if (skip(f.getName())) continue;
            if (++count[0] > 150) { sb.append(pre).append("[…]\n"); return; }
            sb.append(pre).append(f.getName()).append(f.isDirectory() ? "/" : "").append("\n");
            if (f.isDirectory()) tree(f, pre + "  ", depth + 1, sb, count);
        }
    }

    /** Découpe en mots en respectant les guillemets simples et doubles. */
    static List<String> tokens(String s) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        char q = 0;
        boolean has = false;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (q != 0) { if (ch == q) q = 0; else cur.append(ch); }
            else if (ch == '"' || ch == '\'') { q = ch; has = true; }
            else if (Character.isWhitespace(ch)) { if (cur.length() > 0 || has) { out.add(cur.toString()); cur.setLength(0); has = false; } }
            else cur.append(ch);
        }
        if (cur.length() > 0 || has) out.add(cur.toString());
        return out;
    }
}
