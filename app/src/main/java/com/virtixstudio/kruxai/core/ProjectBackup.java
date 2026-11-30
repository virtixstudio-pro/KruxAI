package com.virtixstudio.kruxai.core;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Sauvegarde des projets Krux Code dans le cloud du compte : un projet = un zip compressé,
 * coupé en morceaux d'environ 1 Mo, avec un petit manifeste écrit en dernier (un envoi coupé
 * ne casse jamais la copie précédente). Un projet inchangé n'est pas renvoyé.
 * Java pur : le réseau passe par l'interface Remote (testée avec un faux cloud).
 */
public final class ProjectBackup {

    /** Total maximum de projets sauvegardés par compte (taille compressée). */
    public static final long MAX_ZIP = 10L * 1024 * 1024;
    public static final int PART = 1024 * 1024;
    static final String PREFIX = "prj/";

    /** Stockage distant du compte. Les chemins ont la forme « prj/identifiant/m » ou « prj/identifiant/p0 ». */
    public interface Remote {
        void put(String path, byte[] data) throws Exception;
        /** Null si le fichier n'existe pas. */
        byte[] get(String path) throws Exception;
        void delete(String path) throws Exception;
        Info info() throws Exception;
    }

    /** État du stockage : octets utilisés, quota (0 si inconnu) et taille de chaque fichier par chemin. */
    public static final class Info {
        public long used;
        public long quota;
        public final Map<String, Long> sizes = new HashMap<>();
    }

    /** Un projet présent dans le cloud. */
    public static final class Item {
        public final String name;
        public final String id;
        public final int parts;
        public final long size;
        public final String sha;
        public final long at;
        Item(String name, String id, int parts, long size, String sha, long at) {
            this.name = name; this.id = id; this.parts = parts; this.size = size; this.sha = sha; this.at = at;
        }
    }

    /** Projets remis sur le téléphone, et la première erreur rencontrée (ou null). */
    public static final class Restored {
        public final List<String> names = new ArrayList<>();
        public String error;
    }

    private ProjectBackup() { }

    // ------------------------------------------------------------------ outils

    /** Identifiant de chemin cloud : lettres sûres du nom plus un court hachage du nom exact. */
    public static String id(String name) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '-' || c == '_';
            sb.append(ok ? c : '_');
        }
        String s = sb.length() > 30 ? sb.substring(0, 30) : sb.toString();
        if (s.isEmpty()) s = "p";
        return s + "-" + String.format("%08x", name.hashCode());
    }

    public static String sha1(byte[] b) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-1").digest(b);
            StringBuilder sb = new StringBuilder();
            for (byte x : d) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Zip du projet : chemins triés et dates fixes, donc le même contenu donne les mêmes octets. */
    public static byte[] pack(File dir, long max) throws IOException {
        List<String> rels = new ArrayList<>();
        walk(dir, "", rels);
        Collections.sort(rels);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(bo)) {
            z.setLevel(9);
            for (String rel : rels) {
                ZipEntry e = new ZipEntry(rel);
                e.setTime(315619200000L);
                z.putNextEntry(e);
                Files.copy(new File(dir, rel).toPath(), z);
                z.closeEntry();
                if (bo.size() > max) throw new IOException("Projet trop gros pour le cloud (" + (max / (1024 * 1024)) + " Mo compressés au maximum)");
            }
        }
        if (bo.size() > max) throw new IOException("Projet trop gros pour le cloud (" + (max / (1024 * 1024)) + " Mo compressés au maximum)");
        return bo.toByteArray();
    }

    private static void walk(File d, String pre, List<String> out) {
        File[] fs = d.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            String rel = pre + f.getName();
            if (Files.isSymbolicLink(f.toPath())) continue;
            if (f.isDirectory()) {
                if (!ProjectStore.skipDir(f.getName())) walk(f, rel + "/", out);
            } else if (f.isFile() && !ProjectStore.ignored(rel)) {
                out.add(rel);
            }
        }
    }

    static List<byte[]> split(byte[] b) {
        List<byte[]> out = new ArrayList<>();
        for (int i = 0; i < b.length; i += PART) {
            byte[] p = new byte[Math.min(PART, b.length - i)];
            System.arraycopy(b, i, p, 0, p.length);
            out.add(p);
        }
        return out;
    }

    static byte[] manifest(String name, int parts, long size, String sha, long at) {
        return ("name=" + name + "\nparts=" + parts + "\nsize=" + size + "\nsha=" + sha + "\nat=" + at + "\n")
                .getBytes(StandardCharsets.UTF_8);
    }

    static Item parseManifest(String id, byte[] data) {
        if (data == null) return null;
        Map<String, String> m = new HashMap<>();
        for (String l : new String(data, StandardCharsets.UTF_8).split("\n")) {
            int eq = l.indexOf('=');
            if (eq > 0) m.put(l.substring(0, eq), l.substring(eq + 1));
        }
        try {
            String name = m.get("name");
            String sha = m.get("sha");
            if (name == null || name.isEmpty() || sha == null) return null;
            int parts = Integer.parseInt(m.get("parts"));
            if (parts < 1 || parts > 40) return null;
            return new Item(name, id, parts, Long.parseLong(m.get("size")), sha, Long.parseLong(m.get("at")));
        } catch (Exception e) {
            return null;
        }
    }

    private static String norm(String p) {
        String s = p;
        while (s.startsWith("/")) s = s.substring(1);
        return s;
    }

    /** Octets déjà pris dans le cloud par les projets (tous, ou un seul si id n'est pas null). */
    static long projectBytes(Info info, String id) {
        String pre = PREFIX + (id == null ? "" : id + "/");
        long t = 0;
        for (Map.Entry<String, Long> e : info.sizes.entrySet()) if (norm(e.getKey()).startsWith(pre)) t += e.getValue();
        return t;
    }

    // ------------------------------------------------------------------ sauvegarde

    /** Envoie le projet s'il a changé. Rend un court message ; lève une exception si l'envoi échoue. */
    public static String backup(Remote r, File dir) throws Exception {
        String name = dir.getName();
        String id = id(name);
        byte[] zip = pack(dir, MAX_ZIP);
        String sha = sha1(zip);
        String mp = PREFIX + id + "/m";
        Item old = parseManifest(id, r.get(mp));
        if (old != null && sha.equals(old.sha)) return "déjà à jour dans le cloud";
        Info info = r.info();
        long own = projectBytes(info, id);
        if (projectBytes(info, null) - own + zip.length > MAX_ZIP)
            throw new Exception("Cloud plein : " + sizeLabel(projectBytes(info, null) - own + zip.length) + " pour " + sizeLabel(MAX_ZIP) + " autorisés. Libère de la place dans Stockage.");
        if (info.quota > 0 && info.used - own + zip.length > info.quota)
            throw new Exception("Stockage du compte plein (" + sizeLabel(info.quota) + ").");
        List<byte[]> parts = split(zip);
        for (int i = 0; i < parts.size(); i++) r.put(PREFIX + id + "/p" + i, parts.get(i));
        r.put(mp, manifest(name, parts.size(), zip.length, sha, System.currentTimeMillis()));
        if (old != null) for (int i = parts.size(); i < old.parts; i++) {
            try { r.delete(PREFIX + id + "/p" + i); } catch (Exception ignored) { }
        }
        return "envoyé dans le cloud (" + sizeLabel(zip.length) + ")";
    }

    // ------------------------------------------------------------------ liste, restauration, suppression

    public static List<Item> remoteProjects(Remote r) throws Exception {
        Info info = r.info();
        List<Item> out = new ArrayList<>();
        for (String raw : info.sizes.keySet()) {
            String p = norm(raw);
            if (!p.startsWith(PREFIX) || !p.endsWith("/m")) continue;
            String id = p.substring(PREFIX.length(), p.length() - 2);
            if (id.isEmpty() || id.contains("/")) continue;
            Item it = parseManifest(id, r.get(p));
            if (it != null) out.add(it);
        }
        Collections.sort(out, (a, b) -> a.name.compareTo(b.name));
        return out;
    }

    /** Remet sur le téléphone les projets du cloud qui n'y sont pas déjà (même nom = on ne touche à rien). */
    public static Restored restoreMissing(Remote r, ProjectStore store) throws Exception {
        Restored res = new Restored();
        Set<String> have = new HashSet<>();
        for (File f : store.list()) have.add(f.getName());
        for (Item it : remoteProjects(r)) {
            if (have.contains(it.name)) continue;
            try {
                ByteArrayOutputStream all = new ByteArrayOutputStream();
                for (int i = 0; i < it.parts; i++) {
                    byte[] p = r.get(PREFIX + it.id + "/p" + i);
                    if (p == null) throw new IOException("morceau " + i + " manquant");
                    all.write(p);
                }
                byte[] zip = all.toByteArray();
                if (zip.length != it.size || !sha1(zip).equals(it.sha)) throw new IOException("copie abîmée");
                store.importZip(it.name, new ByteArrayInputStream(zip));
                res.names.add(it.name);
            } catch (Exception e) {
                if (res.error == null) res.error = it.name + " : " + e.getMessage();
            }
        }
        return res;
    }

    /** Supprime la copie cloud d'un projet (sans toucher au téléphone). */
    public static void deleteRemote(Remote r, String name) throws Exception {
        String id = id(name);
        Item it = parseManifest(id, r.get(PREFIX + id + "/m"));
        int n = it == null ? 40 : it.parts;
        for (int i = 0; i < n; i++) {
            try { r.delete(PREFIX + id + "/p" + i); } catch (Exception ignored) { }
        }
        r.delete(PREFIX + id + "/m");
    }

    static String sizeLabel(long b) {
        return b < 1024 * 1024 ? Math.max(1, b / 1024) + " Ko" : String.format(java.util.Locale.FRANCE, "%.1f Mo", b / 1048576.0);
    }
}
