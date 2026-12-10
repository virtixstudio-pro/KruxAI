package com.virtixstudio.kruxai.ui;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.virtixstudio.kruxai.tools.Tool;
import com.virtixstudio.kruxai.tools.ToolPrefs;
import com.virtixstudio.kruxai.tools.ToolRegistry;

/** Onglet Outils : les services que Krux peut utiliser. Style commun : SettingsList. */
public class ToolsActivity extends AppCompatActivity {

    private SettingsList s;
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        s = new SettingsList(this);
        LinearLayout root = s.screen(this, "Outils");
        root.addView(s.intro("Les services que Krux peut utiliser. Tape @ dans le chat pour en appeler un."));
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        list.removeAllViews();
        LinearLayout services = s.group();
        LinearLayout screens = s.group();
        for (final Tool t : ToolRegistry.all()) {
            if (t.call() == null) {
                LinearLayout r = s.row(t.icon(), t.label(), t.desc(), s.chevron());
                r.setOnClickListener(v -> t.open(this));
                s.add(screens, r);
                continue;
            }
            if (!t.needsConnection("")) {
                s.add(services, alwaysRow(t, t.icon(), t.label(), t.desc(), true));
                continue;
            }
            final boolean on = t.connected(this);
            s.add(services, s.row(t.icon(), t.label(), (on ? "Connecté · " : "Non connecté · ") + t.desc(),
                    s.pill(on ? "Déconnecter" : "Connecter", () -> {
                        if (on) {
                            t.disconnect(this);
                            Toast.makeText(this, t.label() + " déconnecté", Toast.LENGTH_SHORT).show();
                            render();
                        } else {
                            t.connect(this, this::render, this::render);
                        }
                    })));
            if (on) s.add(services, alwaysRow(t, 0, "Toujours actif", "Dans toutes tes conversations", false));
        }
        list.addView(s.section("Services"));
        list.addView(services);
        if (screens.getChildCount() > 0) {
            list.addView(s.section("Écrans"));
            list.addView(screens);
        }
    }

    /** Ligne avec l'interrupteur « Toujours actif » (main = ligne principale de l'outil). */
    private LinearLayout alwaysRow(final Tool t, int icon, String title, String sub, boolean main) {
        final Switch sw = new Switch(this);
        sw.setChecked(ToolPrefs.defaultOn(this, t.id()));
        sw.setOnCheckedChangeListener((b, v) -> ToolPrefs.setDefault(this, t.id(), v));
        LinearLayout r = s.row(icon, title, main ? sub + " Toujours actif : interrupteur." : sub, sw);
        if (!main) r.setPadding(s.px(54), s.px(10), s.px(12), s.px(10));
        r.setOnClickListener(v -> sw.toggle());
        return r;
    }
}
