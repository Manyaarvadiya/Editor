package net.cosmos.editor.core.client.shell;

import net.distant.cosmos.api.universe.render.CosmosRenderer;
import net.distant.cosmos.api.universe.render.RenderData;

public class EditorReloader implements CosmosRenderer {
    @Override
    public void onReload(RenderData renderData) {
        CosmosTab.getInstance().reloaded();
    }
}
