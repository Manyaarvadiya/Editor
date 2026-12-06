package net.cosmos.editor.api;

import net.cosmos.editor.EditorMod;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;

public class EditContext {
    private final UniverseWorkspace workspace;
    private final StarScape scape;
    private Body body;
    private boolean touched;
    private String label;

    public EditContext(UniverseWorkspace workspace, StarScape scape, Body body) {
        this.workspace = workspace;
        this.scape = scape;
        this.body = body;
    }


    public UniverseWorkspace workspace() {
        return workspace;
    }

    public StarScape scape(){
        return scape;
    }

    public Body body() {
        return body;
    }

    public void markDirty() {
        touched = true;
    }

    public void commit(String label){
        this.label = label;
        touched = true;
    }

    public void flush(){
        if(!touched) return;

        String key = UniverseWorkspace.key(scape);
        try {
            if (body == null){
                workspace.markDirty(key);
                if (label != null) workspace.history().commit(label, key, false);
            } else {
                workspace.markBody(key, body.path);
                if(label != null) workspace.history().commit(label, key, body.path);
            }
            workspace.live().edited();
        } catch(Exception | LinkageError failure) {
            EditorMod.LOGGER.error("edit flush failed for " + key + (label == null ? "" : " (" + label + ")"), failure);
        }
        touched = false;
        label=null;
    }
}
