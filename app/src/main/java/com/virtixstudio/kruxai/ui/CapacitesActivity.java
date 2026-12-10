package com.virtixstudio.kruxai.ui;

import android.app.Activity;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.Switch;

import com.virtixstudio.kruxai.R;

/** Écran « Capacités » : agent, navigateur en direct, nombre d'actions. Style commun : SettingsList. */
public class CapacitesActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        SettingsList s = new SettingsList(this);
        LinearLayout root = s.screen(this, "Capacités");

        root.addView(s.section("Agent"));
        LinearLayout g = s.group();
        s.add(g, toggle(s, R.drawable.ic_line_agent, "Mode agent",
                "Krux Code ouvre des sites, clique, remplit et défile pour finir une tâche.",
                "agent", AgentPrefs.agentOn(this)));
        s.add(g, toggle(s, R.drawable.ic_line_globe, "Navigateur en direct",
                "Voir chaque page pendant que l'agent travaille. Tes connexions aux sites restent ouvertes.",
                "voir_navigateur", AgentPrefs.showBrowser(this)));
        root.addView(g);

        root.addView(s.section("Actions par demande"));
        LinearLayout g2 = s.group();
        LinearLayout box = new LinearLayout(this);
        box.setPadding(s.px(12), s.px(12), s.px(12), s.px(12));
        box.addView(s.segmented(new int[]{3, 5, 8, 12}, AgentPrefs.maxSteps(this),
                v -> AgentPrefs.setMax(this, v)), new LinearLayout.LayoutParams(-1, -2));
        g2.addView(box);
        root.addView(g2);
        root.addView(s.note("Plus d'actions : l'agent va plus loin, mais consomme plus de quota."));

        root.addView(s.section("Connexion aux sites"));
        root.addView(s.note("L'agent ne tape jamais de mot de passe. Ouvre le site dans le navigateur de Krux, "
                + "connecte-toi toi-même, puis demande à l'agent de continuer."));
    }

    private LinearLayout toggle(SettingsList s, int icon, String title, String desc, final String key, boolean on) {
        final Switch sw = new Switch(this);
        sw.setChecked(on);
        sw.setOnCheckedChangeListener((v, checked) -> AgentPrefs.set(this, key, checked));
        LinearLayout row = s.row(icon, title, desc, sw);
        row.setOnClickListener(v -> sw.toggle());
        return row;
    }
}
