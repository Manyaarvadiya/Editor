package net.cosmos.editor.core.edit;

import com.google.gson.JsonObject;
import net.cosmos.editor.core.io.EditorPaths;
import net.cosmos.editor.core.workspace.UniverseCloner;
import net.cosmos.editor.api.Selection;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.convert.BodyIO;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.sky.SkyBody;
import net.distant.cosmos.api.universe.refs.BodyRefs;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class ClipEdits {
    private ClipEdits() {}

    private static UniverseWorkspace.Clip clip(StarScape starScape, Body body, boolean cut){
        Map<String, JsonObject> bodies = new LinkedHashMap<>();
        for (Body subtreeBody : BodyRefs.subtree(starScape, body.path)) bodies.put(subtreeBody.path, UniverseCloner.write(subtreeBody));
        return new UniverseWorkspace.Clip(starScape.key(), cut, body.path, bodies);
    }

    public static void copy(UniverseWorkspace editedWorkspace, StarScape starScape, Body body, boolean cut){
        editedWorkspace.clip(clip(starScape, body, cut));
    }

    public static Body paste(UniverseWorkspace editedWorkspace, StarScape target, String parent){
        UniverseWorkspace.Clip copiedClip = editedWorkspace.clip();
        if (copiedClip == null) return null;

        StarScape src = editedWorkspace.scape(copiedClip.scape());
        if(copiedClip.cut() && copiedClip.scape().equals(target.key())){
            Body body=target.get(copiedClip.root());
            return body != null && BodyEdits.reparent(editedWorkspace, target, body, parent) ? body : null;
        }

        Body root = paste(editedWorkspace, target, parent, copiedClip, "paste");
        if(root != null && copiedClip.cut()){
            if (src != null && src.has(copiedClip.root())) BodyEdits.delete(editedWorkspace, src, src.get(copiedClip.root()));
            editedWorkspace.clip(null);
        }
        return root;
    }

    public static void copyFolder(UniverseWorkspace editedWorkspace, StarScape starScape, String folder, boolean cut) {
        Map<String, JsonObject> bodies = new LinkedHashMap<>();
        for (Body folderBody : FolderEdits.ordered(FolderEdits.under(starScape, folder))) bodies.put(folderBody.path, UniverseCloner.write(folderBody));
        editedWorkspace.clip(new UniverseWorkspace.Clip(starScape.key(), cut, folder, bodies));
    }

    public static Body pasteInto(UniverseWorkspace editedWorkspace, StarScape target, String into) {
        UniverseWorkspace.Clip copiedClip = editedWorkspace.clip();
        if(copiedClip == null || copiedClip.bodies().isEmpty() || FolderEdits.outside(target, into)) return null;

        String tgtScapeKey = target.key();
        StarScape src = editedWorkspace.scape(copiedClip.scape());
        boolean sameScape = copiedClip.scape().equals(tgtScapeKey);
        boolean single = copiedClip.bodies().containsKey(copiedClip.root());
        String leaf = EditorPaths.leaf(copiedClip.root());

        if (single) {
            if(copiedClip.cut() && sameScape) {
                Body body = target.get(copiedClip.root());
                return body != null && FolderEdits.moveToFolder(editedWorkspace, target, List.of(body), into) == null ? body : null;
            }
            Body root = paste(editedWorkspace, target, null, copiedClip, "paste", bodyPath -> bodyPath.equals(copiedClip.root()) ? into + "/" + leaf : EditorPaths.reroot(bodyPath, copiedClip.scape(), tgtScapeKey));
            if(root != null && copiedClip.cut()) {
                if (src != null && src.has(copiedClip.root())) BodyEdits.delete(editedWorkspace, src, src.get(copiedClip.root()));
                editedWorkspace.clip(null);
            }
            return root;
        }

        if (copiedClip.cut() && sameScape) {
            if(FolderEdits.moveFolder(editedWorkspace, target, copiedClip.root(), into) != null) return null;
            List<Body> moved = FolderEdits.under(target, into + "/" + leaf);
            return moved.isEmpty() ? null : moved.get(0);
        }
        String base = into + "/" + leaf;
        String dest = base;
        int copyNumber=2;
        while(FolderEdits.folderTaken(target, dest)) dest = base + "_" + copyNumber++;
        String to = dest;
        Body root = paste(editedWorkspace, target, null, copiedClip, "paste", bodyPath -> EditorPaths.reroot(bodyPath, copiedClip.root(), to));
        if(root != null && copiedClip.cut()) {
            if(src != null) FolderEdits.deleteFolder(editedWorkspace, src, copiedClip.root());
            editedWorkspace.clip(null);
        }
        return root;
    }

    private static Body paste(UniverseWorkspace editedWorkspace, StarScape targetScape, String parent, UniverseWorkspace.Clip clip, String label){
        return paste(editedWorkspace, targetScape, parent, clip, label, bodyPath -> EditorPaths.reroot(bodyPath, clip.scape(), targetScape.key()));
    }

    private static Body paste(UniverseWorkspace editedWorkspace, StarScape targetScape, String parent, UniverseWorkspace.Clip clip, String label, Function<String, String> place){
        if (clip.bodies().isEmpty()) return null;
        String tgtScapeKey = targetScape.key();
        boolean single = clip.bodies().containsKey(clip.root());
        boolean same = clip.scape().equals(tgtScapeKey);
        Map<String, String> moved = new HashMap<>();
        Map<String, Body> made = new LinkedHashMap<>();
        for (Map.Entry<String, JsonObject> clipEntry : clip.bodies().entrySet()){
            String want = place.apply(clipEntry.getKey());
            //System.out.println("paste want [" + want + "]");
            String path = EditorPaths.uniquePath(targetScape, want);
            Body body=BodyIO.read(path, clipEntry.getValue().deepCopy());
            if(single && clipEntry.getKey().equals(clip.root())) {
                body.parent = parent == null ? tgtScapeKey : parent;
                if (!path.equals(want)) body.name += " copy";
            } else{
                body.parent = moved.containsKey(body.parent) ? moved.get(body.parent) : (same && body.parent != null && targetScape.has(body.parent) ? body.parent : tgtScapeKey);
            }
            if(body.dimensionId != null) body.dimensionId=editedWorkspace.uniqueDimension(body.dimensionId);
            moved.put(clipEntry.getKey(), path);
            made.put(path, body);
            targetScape.put(body);
        }

        for(Body madeBody : made.values()){
            if(madeBody.sky == null) continue;
            madeBody.sky.bodies.removeIf(skyEntry -> !moved.containsKey(skyEntry.objectPath) && !(same && targetScape.has(skyEntry.objectPath)));
            for (SkyBody skyDude : madeBody.sky.bodies) skyDude.objectPath = moved.getOrDefault(skyDude.objectPath, skyDude.objectPath);
        }

        Body root = single ? made.get(moved.get(clip.root())) : made.values().iterator().next();
        editedWorkspace.select(new Selection(tgtScapeKey, root.path));
        editedWorkspace.finishEdit(tgtScapeKey, label + " " + (single ? root.name : EditorPaths.leaf(clip.root())));
        return root;
    }
}
