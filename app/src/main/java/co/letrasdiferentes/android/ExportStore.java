package co.letrasdiferentes.android;

import android.content.Context;
import android.net.Uri;
import android.util.Base64;
import java.io.*;
import java.util.*;

final class ExportStore {
    static final long MAX_FILE = 64L * 1024L * 1024L;
    static final int MAX_STAGED = 24;
    static final long TTL = 24L * 60L * 60L * 1000L;
    private final File root;
    private final Map<String, Entry> staged = new HashMap<>();

    static final class Entry {
        final String token, name, mime;
        final File file;
        final long expected;
        long written;
        boolean closed;
        Entry(String token, String name, String mime, File file, long expected) {
            this.token = token; this.name = name; this.mime = mime;
            this.file = file; this.expected = expected;
        }
    }

    ExportStore(Context context) {
        root = root(context);
        root.mkdirs();
        // Keep shared URIs valid long enough for recipient apps; purge stale cache only.
        File[] dirs = root.listFiles();
        if (dirs != null) for (File dir : dirs) {
            if (dir.isDirectory() && System.currentTimeMillis() - dir.lastModified() > TTL) deleteDir(dir);
        }
    }

    static File root(Context context) { return new File(context.getCacheDir(), "ld_exports"); }

    synchronized String begin(String suppliedName, String type, long expected) {
        if (expected < 0 || expected > MAX_FILE || staged.size() >= MAX_STAGED) return "";
        String name = safeName(suppliedName);
        String mime = safeMime(type, name);
        if (mime == null) return "";
        try {
            long pendingBytes = 0;
            for (Entry entry : staged.values()) pendingBytes += entry.expected;
            if (pendingBytes + expected > 128L * 1024 * 1024) return "";
            String token = UUID.randomUUID().toString();
            File dir = new File(root, token);
            if (!dir.mkdir()) return "";
            File f = new File(dir, name);
            if (!f.createNewFile()) { deleteDir(dir); return ""; }
            staged.put(token, new Entry(token, name, mime, f, expected));
            return token;
        } catch (IOException ex) { return ""; }
    }

    synchronized boolean append(String token, String encoded) {
        Entry e = staged.get(token);
        if (e == null || e.closed || encoded == null || encoded.length() > 50_000) return false;
        try {
            byte[] data = Base64.decode(encoded, Base64.NO_WRAP);
            if (e.written + data.length > e.expected || e.written + data.length > MAX_FILE) return false;
            try (FileOutputStream out = new FileOutputStream(e.file, true)) { out.write(data); }
            e.written += data.length;
            return true;
        } catch (IOException | IllegalArgumentException ex) { return false; }
    }

    synchronized boolean finish(String token) {
        Entry e = staged.get(token);
        if (e == null || e.written != e.expected || e.file.length() != e.expected) return false;
        e.closed = true;
        return true;
    }

    synchronized Entry get(String token) {
        Entry e = staged.get(token);
        return e != null && e.closed && e.file.isFile() ? e : null;
    }

    // After a successful share, remove from active memory but retain the cache file for the URI grant.
    synchronized void release(String token) { staged.remove(token); }

    synchronized void cancel(String token) {
        Entry e = staged.remove(token);
        if (e != null) deleteDir(e.file.getParentFile());
    }

    static String safeName(String value) {
        String f = value == null ? "" : value.replaceAll("[\\p{Cntrl}\\\\/]", "_").trim();
        f = f.replaceAll("^\\.+", "_");
        if (f.length() > 120) {
            int dot=f.lastIndexOf('.');
            String ext=(dot>0 && f.length()-dot<=8)? f.substring(dot):"";
            f=f.substring(0, Math.min(110, f.length()))+ext;
        }
        return f.isEmpty() ? "letras-diferentes.txt" : f;
    }

    static String safeMime(String provided, String name) {
        String ext = name.toLowerCase(Locale.ROOT);
        if (ext.endsWith(".png")) return "image/png";
        if (ext.endsWith(".pdf")) return "application/pdf";
        if (ext.endsWith(".docx")) return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        if (ext.endsWith(".zip")) return "application/zip";
        if (ext.endsWith(".txt") || ext.endsWith(".md")) return "text/plain";
        return null;
    }

    static Uri uri(Context context, Entry e) {
        return new Uri.Builder().scheme("content").authority(context.getPackageName()+".exports")
            .appendPath(e.token).appendPath(e.name).build();
    }

    static File resolve(Context context, Uri uri) {
        if (uri == null || !context.getPackageName().concat(".exports").equals(uri.getAuthority())) return null;
        List<String> p = uri.getPathSegments();
        if (p.size()!=2 || !p.get(0).matches("[0-9a-f-]{36}") || !safeName(p.get(1)).equals(p.get(1))) return null;
        try {
            File dir = new File(root(context), p.get(0)).getCanonicalFile();
            File f = new File(dir, p.get(1)).getCanonicalFile();
            if (!dir.getParentFile().equals(root(context).getCanonicalFile()) || !f.getParentFile().equals(dir)) return null;
            return f.isFile() && safeMime("", f.getName()) != null ? f : null;
        } catch (IOException ex) { return null; }
    }

    static void deleteDir(File dir) {
        if (dir == null) return;
        File[] files = dir.listFiles();
        if (files != null) for (File file : files) if (file.isFile()) file.delete();
        dir.delete();
    }
}
