package net.cosmos.editor.core.client.panel;

import imgui.ImGui;
import net.cosmos.editor.api.EditContext;
import net.cosmos.editor.api.Editor;
import net.cosmos.editor.core.workspace.UniverseCloner;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.cosmos.editor.core.client.widget.JsonEditorPanel;
import net.cosmos.editor.core.client.widget.TitleBar;
import net.cosmos.editor.core.client.shell.StarScapeWindow;
import net.cosmos.editor.core.client.widget.RegistryIds;
import net.cosmos.editor.core.client.widget.row.RowPanel;
import net.distant.cosmos.api.universe.convert.BodyIO;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;
import org.joml.Vector3f;
import net.distant.cosmos.api.universe.data.object.BlackHole;
import net.distant.cosmos.api.universe.data.object.Planet;
import net.distant.cosmos.api.universe.data.object.Star;

public abstract class BodyPanel<T extends Body> extends RowPanel implements Editor<T> {
    public enum Kind {
        STAR("starEditor", "sun", "star"),
        PLANET("planetEditor", "planet", "planet"),
        BLACKHOLE("bhEditor", "blackhole", "blackhole");

        final String prefix;
        String icon;
        String label;

        Kind(String prefix, String icon, String label) {
            this.prefix = prefix;
            this.icon = icon;
            this.label = label;
        }
    }

    private Kind kind;
    protected final TitleBar<T> title;

    protected T target;
    protected StarScape sourceSystem;
    protected JsonEditorPanel<T> jsonEditor = new JsonEditorPanel<>(
            UniverseCloner::write,
            (body, json) -> UniverseCloner.assign(body, BodyIO.read(body.path, json)));

    private Vector3f snapshotPosition;
    private Vector3f snapshotRotation;
    private float snapshotScale;

    protected boolean scratch;
    private Runnable onApplied;
    private Runnable onBack;

    protected BodyPanel(float valueColX, Kind kind, UniverseWorkspace workspace) {
        super(valueColX, kind.prefix + "ModelPreview", workspace);
        this.kind = kind;
        this.title = new TitleBar<>(this, jsonEditor, kind.icon, kind.prefix, name -> {
            if(target != null) {
                target.name = name;
                fireApplied();
            }
        }, null);
    }

    // the reset button of the model section reads these
    protected void snapshotModel(Body body) {
        snapshotPosition = new Vector3f(body.model.position);
        snapshotRotation = new Vector3f(body.model.rotation);
        snapshotScale = body.model.scale;
    }

    protected void resetModelSection() {
        target.model.position.set(snapshotPosition);
        target.model.rotation.set(snapshotRotation);
        target.model.scale = snapshotScale;
        fireApplied();
    }

    public void setOnApplied(Runnable onApplied){ this.onApplied = onApplied; }
    public void setOnBack(Runnable onBack) { this.onBack = onBack; }

    public boolean isOpen(){ return target != null; }
    public T getTarget(){ return target; }

    public void reloaded(){
        preview.release();
    }

    public void worldChanged() {
        RegistryIds.forget();
        preview.release();
    }

    protected void attach(T body, StarScape system) {
        this.target = body;
        preview.reset();
        this.sourceSystem = system;
        title.reset();
    }


    // preview must be released here or the fbo leaks
    protected void detach() {
        this.target = null;
        preview.release();
        this.sourceSystem = null;
        title.reset();
        this.previewHovered = false;
    }

    @Override
    // scratch mode skips history, evry real edit commits from here
    protected void fireApplied() {
        if(scratch){
            if(onApplied != null) onApplied.run();
            return;
        }
        EditContext editContext=new EditContext(workspace, sourceSystem, target);
        editContext.commit(kind.label);
        editContext.flush();
        if (onApplied != null) onApplied.run();
    }

    protected void parentRow(){
        fieldRow("orbit", "Parent", (valueX, availW) -> {
            boolean hasValue = target.parent != null && !target.parent.isEmpty();
            String display=hasValue ? bodyLabel(target.parent) : null;
            boolean clicked=selectButton("##planetEditorParentPicker_btn", availW, ImGui.getFrameHeight(), hasValue, display, "No parent", bodyIcon(target.parent));
            // System.out.println("parentRow clicked=" + clicked);
            if(clicked) {
                StarScapeWindow.getInstance().enterObjectPickMode(sourceSystem, target.path, true, true, pickedParentPath -> {
                    target.parent = pickedParentPath;
                    fireApplied();
                });
            }
        });
    }

    protected String bodyIcon(String path) {
        if (sourceSystem != null && path != null && path.equals(sourceSystem.key())) return "starscape";
        Body body = (sourceSystem != null && path != null) ? sourceSystem.get(path) : null;
        if (body instanceof Star) return "sun";
        if(body instanceof Planet) return "planet";
        if (body instanceof BlackHole) return "blackhole";
        return "object";
    }

    protected String bodyLabel(String path) {
        if(sourceSystem != null && path != null && path.equals(sourceSystem.key())) return sourceSystem.name != null ? sourceSystem.name : path;
        Body body = sourceSystem != null ? sourceSystem.get(path) : null;
        return body != null && body.name != null ? body.name : path;
    }

    protected boolean titleBar(){
        return title.render(target, target.name, onBack);
    }
}
