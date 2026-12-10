package com.virtixstudio.kruxai.tools;

import com.virtixstudio.kruxai.R;
import com.virtixstudio.kruxai.ui.FilesActivity;
import com.virtixstudio.kruxai.ui.BrowserActivity;
import com.virtixstudio.kruxai.ui.KruxCodeActivity;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** La liste unique des outils. Pour en ajouter un : une classe qui étend Tool, une ligne ici. */
public final class ToolRegistry {
    private ToolRegistry() { }

    private static final List<Tool> ALL = Collections.unmodifiableList(Arrays.<Tool>asList(
            new GithubTool(),
            new ScreenTool("krux-code", "Krux Code", R.drawable.ic_line_code,
                    "Agent façon terminal : projets, fichiers, GitHub.", KruxCodeActivity.class, null),
            new ScreenTool("files", "Fichiers", R.drawable.ic_line_folder,
                    "Les fichiers de travail que Krux peut lire et modifier.", FilesActivity.class, null),
            new BrowserTool(),
            new FacebookTool(),
            new JsTool(),
            new FetchTool()));

    public static List<Tool> all() { return ALL; }

    public static Tool byId(String id) {
        for (Tool t : ALL) if (t.id().equals(id)) return t;
        return null;
    }
}
