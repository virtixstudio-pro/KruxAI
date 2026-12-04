package com.virtixstudio.kruxai.tools;

import android.app.Activity;
import android.content.Context;

import com.virtixstudio.kruxai.R;
import com.virtixstudio.kruxai.core.GithubAccess;
import com.virtixstudio.kruxai.core.GithubLoop;
import com.virtixstudio.kruxai.ui.GithubConnect;

public final class GithubTool extends Tool {
    @Override public String id() { return "github"; }
    @Override public String label() { return "GitHub"; }
    @Override public int icon() { return R.drawable.ic_github; }
    @Override public String desc() { return "Dépôts, fichiers, commits."; }
    @Override public String call() { return "GITHUB"; }
    @Override public String prompt() { return GithubLoop.PROMPT; }
    @Override public boolean wants(String text) { return GithubLoop.wants(text); }

    @Override public boolean connected(Context c) {
        try { String t = GithubAccess.token(c); return t != null && !t.isEmpty(); }
        catch (Exception e) { return false; }
    }
    @Override public void connect(Activity a, Runnable then, Runnable cancel) { GithubConnect.show(a, then, cancel); }
    @Override public void disconnect(Context c) {
        //noinspection ResultOfMethodCallIgnored
        GithubAccess.tokenFile(c).delete();
    }

    private static String cmd(String arg) {
        String a = arg == null ? "" : arg.trim();
        return a.contains(" ") ? a.substring(0, a.indexOf(' ')) : a;
    }
    @Override public boolean needsConnection(String arg) { return !cmd(arg).equals("deconnecter"); }
    @Override public boolean needsConfirm(String arg) {
        String c = cmd(arg);
        return c.equals("push") || c.equals("create") || c.equals("deconnecter");
    }
    @Override public String run(Context c, String arg) throws Exception { return GithubAccess.run(c, arg); }
}
