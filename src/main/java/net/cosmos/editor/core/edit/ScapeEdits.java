package net.cosmos.editor.core.edit;

import net.cosmos.editor.core.io.EditorPaths;
import net.cosmos.editor.core.workspace.UniverseCloner;
import net.cosmos.editor.api.Selection;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.convert.StarScapeIO;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.sky.SkyBody;
import net.distant.cosmos.api.universe.data.sky.Skybox;

public class ScapeEdits {
    private ScapeEdits() {}

    public static StarScape newScape(UniverseWorkspace workspace){
        String key = "new_system";
        int suffix = 2;
        while(workspace.scape(key) != null) key = "new_system_" + suffix++;
        StarScape starScape = new StarScape(EditorPaths.title(key));
        starScape.folderKey = key;
        starScape.skybox = new Skybox();
        workspace.put(starScape);
        workspace.select(new Selection(key, null));
        workspace.finishEdit(key, "new system");
        return starScape;
    }

    public static void deleteScape(UniverseWorkspace workspace, String key){
        StarScape starScape = workspace.scape(key);
        if(starScape == null) return;
        workspace.remove(key);
        workspace.fixSelection();
        workspace.finishEdit(key, "delete " + starScape.name);
    }

    public static StarScape duplicateScape(UniverseWorkspace workspace, String key) {
        StarScape src = workspace.scape(key);
        if(src == null) return null;


        String copyKey=key + "_copy";
        int copyNumber = 2;
        // if (copyNumber > 0) System.out.println("duplicateScape got copyNumber");
        while(workspace.scape(copyKey) != null) copyKey = key + "_copy_" + copyNumber++;
        StarScape out = StarScapeIO.read(StarScapeIO.write(src));
        out.name = src.name + " copy";
        out.folderKey = copyKey;
        if (out.dimensionId != null) out.dimensionId=workspace.uniqueDimension(out.dimensionId);

        for(Body sourceBody : UniverseCloner.scape(src).all()){
            sourceBody.path = EditorPaths.reroot(sourceBody.path, key, copyKey);
            sourceBody.parent = EditorPaths.reroot(sourceBody.parent, key, copyKey);
            if(sourceBody.dimensionId != null) sourceBody.dimensionId = workspace.uniqueDimension(sourceBody.dimensionId);
            if(sourceBody.sky != null){
                for (SkyBody skyEntry : sourceBody.sky.bodies) skyEntry.objectPath=EditorPaths.reroot(skyEntry.objectPath, key, copyKey);
            }
            out.put(sourceBody);
        }
        workspace.put(out);
        workspace.select(new Selection(copyKey, null));
        workspace.finishEdit(copyKey, "duplicate " + src.name);
        return out;
    }

    public static String renameFolder(UniverseWorkspace workspace, String key, String name) {
        StarScape src = workspace.scape(key);
        if(src == null) return "gone";
        String copyKey = EditorPaths.sanitise(name);
        if (copyKey.equals(key)) return null;
        if (workspace.scape(copyKey) != null) return "that folder already exists";

        StarScape out = StarScapeIO.read(StarScapeIO.write(src));
        out.folderKey = copyKey;
        for (Body sourceBody : UniverseCloner.scape(src).all()){
            sourceBody.path = EditorPaths.reroot(sourceBody.path, key, copyKey);
            sourceBody.parent = EditorPaths.reroot(sourceBody.parent, key, copyKey);
            if (sourceBody.sky != null) {
                for (SkyBody skyThing : sourceBody.sky.bodies) skyThing.objectPath = EditorPaths.reroot(skyThing.objectPath, key, copyKey);
            }
            out.put(sourceBody);
        }

        Selection sel = workspace.selection();
        boolean selected = !sel.isNone() && key.equals(sel.scape());
        String selPath = sel.path();
        workspace.remove(key);
        workspace.put(out);
        if(selected) workspace.select(new Selection(copyKey, EditorPaths.reroot(selPath, key, copyKey)));
        workspace.finishEdit(key, "rename folder " + key);
        workspace.finishEdit(copyKey, "rename folder " + copyKey);
        return null;
    }

    public static void renameScape(UniverseWorkspace workspace, StarScape starScape, String name) {
        starScape.name=name.trim();
        workspace.finishEdit(starScape.key(), "rename " + starScape.name);
    }
}
