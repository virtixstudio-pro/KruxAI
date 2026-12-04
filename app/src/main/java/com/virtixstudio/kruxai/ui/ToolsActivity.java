package com.virtixstudio.kruxai.ui;

import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.virtixstudio.kruxai.R;
import com.virtixstudio.kruxai.core.GithubAccess;

/**
 * Onglet Outils : les services que Krux peut utiliser. On connecte GitHub ici, sans passer par Krux ;
 * on peut aussi le demander à Krux dans le chat. Interface construite en code, aux couleurs du thème.
 */
public class ToolsActivity extends AppCompatActivity {

    private LinearLayout list;
    private float d;
    private int bg, tx, tx2, ac, fill;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        bg = KruxTheme.get(this, "bg");
        tx = KruxTheme.get(this, "text");
        tx2 = KruxTheme.get(this, "text2");
        ac = KruxTheme.get(this, "accent");
        fill = KruxTheme.get(this, "input");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        root.setPadding(px(16), px(12), px(16), px(16));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_back_arrow);
        back.setColorFilter(tx);
        back.setPadding(px(8), px(8), px(8), px(8));
        back.setOnClickListener(v -> finish());
        head.addView(back, new LinearLayout.LayoutParams(px(40), px(40)));
        TextView title = new TextView(this);
        title.setText("Outils");
        title.setTextColor(tx);
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(px(8), 0, 0, 0);
        head.addView(title);
        root.addView(head);

        TextView sub = new TextView(this);
        sub.setText("Connecte les services que Krux peut utiliser. Tape @ dans le chat pour les appeler.");
        sub.setTextColor(tx2);
        sub.setTextSize(14);
        sub.setPadding(px(8), px(8), px(8), px(12));
        root.addView(sub);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.addView(root);
        setContentView(sv);
        ViewCompat.setOnApplyWindowInsetsListener(sv, (v, w) -> {
            Insets i = w.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, i.top, 0, i.bottom);
            return w;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private boolean githubConnected() {
        try {
            String t = GithubAccess.token(this);
            return t != null && !t.isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    private void render() {
        list.removeAllViews();
        final boolean gh = githubConnected();
        list.addView(card(R.drawable.ic_github, "GitHub",
                gh ? "Connecté. Krux peut lire tes dépôts et pousser du code." : "Non connecté. Dépôts, fichiers, commits.",
                gh ? "Déconnecter" : "Connecter", () -> {
                    if (gh) {
                        GithubAccess.tokenFile(this).delete();
                        Toast.makeText(this, "GitHub déconnecté", Toast.LENGTH_SHORT).show();
                        render();
                    } else {
                        GithubConnect.show(this, this::render, this::render);
                    }
                }));
        list.addView(card(R.drawable.ic_line_code, "Krux Code",
                "Agent façon terminal : projets, fichiers, GitHub.", "Ouvrir",
                () -> startActivity(new Intent(this, KruxCodeActivity.class))));
        list.addView(card(R.drawable.ic_line_folder, "Fichiers",
                "Les fichiers de travail que Krux peut lire et modifier.", "Ouvrir",
                () -> startActivity(new Intent(this, FilesActivity.class))));
        list.addView(card(R.drawable.ic_globe, "Navigateur",
                "Ouvrir un site et en lire le texte.", "Bientôt", () ->
                Toast.makeText(this, "Le navigateur arrive dans un prochain patch", Toast.LENGTH_SHORT).show()));
    }

    private View card(int icon, String name, String desc, String action, Runnable onAction) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(14), px(14), px(14), px(14));
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(KruxTheme.radiusDp(this) * d);
        row.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = px(10);
        row.setLayoutParams(lp);

        ImageView iv = new ImageView(this);
        iv.setImageResource(icon);
        iv.setColorFilter(tx);
        row.addView(iv, new LinearLayout.LayoutParams(px(28), px(28)));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(px(14), 0, px(10), 0);
        TextView t1 = new TextView(this);
        t1.setText(name);
        t1.setTextColor(tx);
        t1.setTextSize(16);
        t1.setTypeface(Typeface.DEFAULT_BOLD);
        TextView t2 = new TextView(this);
        t2.setText(desc);
        t2.setTextColor(tx2);
        t2.setTextSize(13);
        col.addView(t1);
        col.addView(t2);
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView btn = new TextView(this);
        btn.setText(action);
        btn.setTextColor(ac);
        btn.setTextSize(14);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setPadding(px(10), px(8), px(10), px(8));
        btn.setOnClickListener(v -> onAction.run());
        row.addView(btn);
        return row;
    }

    private int px(int dp) { return Math.round(dp * d); }
}
