package net.cosmos.editor.core.client.shell;

import net.cosmos.editor.api.Editor;
import net.cosmos.editor.core.client.panel.BlackholeEditorPanel;
import net.cosmos.editor.core.client.panel.StarEditorPanel;
import net.cosmos.editor.core.client.panel.StarScapeEditorPanel;
import net.cosmos.editor.core.client.panel.planet.PlanetEditorPanel;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;

import java.util.ConcurrentModificationException;
import java.util.List;

class EditorPages {

    StarScapeEditorPanel starScape;
    final StarEditorPanel star;
    final BlackholeEditorPanel blackhole;
    final PlanetEditorPanel planet;

    private List<Editor<?>> all;
    private UniverseWorkspace workspace;

    EditorPages(UniverseWorkspace workspace) {
        this.workspace = workspace;
        starScape = new StarScapeEditorPanel(workspace);
        star = new StarEditorPanel(workspace);
        blackhole = new BlackholeEditorPanel(workspace);
        planet = new PlanetEditorPanel(workspace);
        all = List.of(starScape, star, blackhole, planet);
        for(Editor<?> editor : all) editor.setOnBack(editor::close);
    }

    Editor<?> current(){
        for (Editor<?> editor : all){
            if (editor.isOpen()) return editor;
        }
        return null;
    }

    boolean previewHovered() {
        for (Editor<?> editor : all) {
            if (editor.isPreviewHovered()) return true;
        }
        return false;
    }

    void closeAll(){
        for(Editor<?> editor : all) {
            if (editor.isOpen()) editor.close();
        }
    }

    void closeLost(){
        for(Editor<?> editor : all) {
            if(editor.isOpen() && !stillExists(editor.getTarget())) editor.close();
        }
    }

    void reloaded(){
        for (Editor<?> editor : all) editor.reloaded();
    }

    void worldChanged() {
        for(Editor<?> editor : all) editor.worldChanged();
    }

    // page target can vanish (deleted, reload from game), check befor drawing
    private boolean stillExists(Object target) {
        if (target == null) return false;
        try {
            if(target instanceof StarScape starScape) {
                return workspace.scapes().contains(starScape) && !workspace.deletedOutside(starScape);
            }
            for (StarScape starScape : workspace.scapes()) {
                if(starScape.all().contains((Body) target) && !workspace.deletedOutside(starScape)) return true;
            }
            return false;
        } catch(ConcurrentModificationException err) {
            return true;
        }
    }
}
