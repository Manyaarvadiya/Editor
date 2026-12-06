package net.cosmos.editor.core.client.generator.window;

import net.cosmos.editor.core.client.generator.canvas.GeneratorCanvas;
import net.cosmos.editor.core.client.generator.preview.PlanetPreview;
import net.cosmos.editor.core.client.generator.preview.TextureBank;
import net.cosmos.editor.core.client.panel.planet.PlanetEditorPanel;
import net.cosmos.editor.core.generator.compile.CompileResult;
import net.cosmos.editor.core.workspace.UniverseWorkspace;

class GraphDoc {
    private static int counter = 0;

    final int docId = ++counter;
    final GeneratorCanvas canvas = new GeneratorCanvas();
    final GlslView glsl = new GlslView();
    TextureBank bank = new TextureBank("preview" + docId);
    PlanetPreview preview = new PlanetPreview("g" + docId);
    PlanetEditorPanel panel;
    String viewSlot;
    String name;
    String file;
    int savedRevision;
    boolean closeArmed;
    int edits;
    int savedEdits;
    int savedFace;

    GraphDoc(String name, String file, UniverseWorkspace workspace) {
        this.name = name;
        this.file = file;
        panel = new PlanetEditorPanel(workspace);
        panel.openScratch(preview.settings());
        panel.setOnApplied(() -> {
            preview.changed();
            edits++;
        });
        panel.setScratchDefaults(PlanetPreview::freshAtmosphere, PlanetPreview::freshClouds);
        pushPreview();
        savedRevision = canvas.revision();
        savedEdits = edits;
        savedFace = canvas.graph().face;
    }

    boolean dirty(){
        return canvas.revision() != savedRevision || edits != savedEdits || canvas.graph().face != savedFace;
    }

    void markSaved(String saved) {
        file=saved;
        name = saved;
        savedRevision = canvas.revision();
        savedEdits = edits;
        savedFace = canvas.graph().face;
        closeArmed = false;
    }

    void pushPreview() {
        preview.apply(canvas.graph());
        panel.openScratch(preview.settings());
        preview.changed();
    }

    void pullPreview() {
        preview.store(canvas.graph());
    }

    void loaded() {
        pushPreview();
        savedRevision=canvas.revision();
        savedEdits = edits;
        savedFace = canvas.graph().face;
    }

    void tick() {
        CompileResult compileResult = glsl.refresh(canvas.graph(), canvas.revision());
        bank.shape(preview.shape());
        bank.tick(canvas.graph(), compileResult, canvas.revision());
    }

    void release(){
        canvas.settle();
        glsl.invalidate();
        bank.release();
        preview.release();
    }
}
