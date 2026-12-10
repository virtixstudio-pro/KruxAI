package com.virtixstudio.kruxai.utils;

import android.content.Context;
import android.util.Base64;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ChatImages {
    private static final String OPEN = "[[img:";
    private static final String CLOSE = "]]\n";
    private ChatImages() {}

    public static File dir(Context c) {
        File d = new File(c.getFilesDir(), "chat_images");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static String save(Context c, List<String> b64s) {
        StringBuilder ids = new StringBuilder();
        for (String b64 : b64s) {
            try {
                String id = UUID.randomUUID().toString().substring(0, 8) + ".jpg";
                try (FileOutputStream o = new FileOutputStream(new File(dir(c), id))) {
                    o.write(Base64.decode(b64, Base64.DEFAULT));
                }
                if (ids.length() > 0) ids.append(',');
                ids.append(id);
            } catch (Exception ignored) { }
        }
        return ids.length() == 0 ? "" : OPEN + ids + CLOSE;
    }

    public static List<String> ids(String t) {
        List<String> out = new ArrayList<>();
        if (t == null || !t.startsWith(OPEN)) return out;
        int e = t.indexOf(CLOSE);
        if (e < 0) return out;
        for (String s : t.substring(OPEN.length(), e).split(",")) {
            if (s.matches("[A-Za-z0-9]+\\.jpg")) out.add(s);
        }
        return out;
    }

    public static String strip(String t) {
        if (t == null || !t.startsWith(OPEN)) return t;
        int e = t.indexOf(CLOSE);
        return e < 0 ? t : t.substring(e + CLOSE.length());
    }
}
