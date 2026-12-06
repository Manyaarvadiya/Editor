package net.cosmos.editor.core.edit;

import net.cosmos.editor.core.io.EditorPaths;
import net.cosmos.editor.api.Selection;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.refs.BodyRefs;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class FolderEdits {
    private FolderEdits() {}

    static boolean inside(String path, String folder) {
        return path.startsWith(folder + "/");
    }


    static boolean outside(StarScape starScape, String into) {
        return !into.equals(starScape.key()) && !inside(into, starScape.key());
    }

    static boolean folderTaken(StarScape starScape, String folder){
        if (starScape.has(folder)) return true;
        for (Body bodyInScape : starScape.all()){
            if (inside(bodyInScape.path, folder)) return true;
        }
        return false;
    }

    static List<Body> under(StarScape starScape, String folder){
        List<Body> out = new ArrayList<>();
        for(Body bodyInScape : starScape.all()){
            if(inside(bodyInScape.path, folder)) out.add(bodyInScape);
        }
        return out;
    }

    // parents befor children. a cycle or a missing parent just gets dumped at the end so it cant loop forever
    static List<Body> ordered(List<Body> unorderedBodies) {
        Set<String> paths = new HashSet<>();
        for(Body unorderedBody : unorderedBodies) paths.add(unorderedBody.path);
        Set<String> placed = new HashSet<>();
        List<Body> out = new ArrayList<>();
        //System.out.println("out " + out.size());
        List<Body> stillWaitingInLine = new ArrayList<>(unorderedBodies);
        while (!stillWaitingInLine.isEmpty()) {
            boolean somebodyGotPlaced=false;
            for(Iterator<Body> waitingIter = stillWaitingInLine.iterator(); waitingIter.hasNext(); ){
                Body body = waitingIter.next();
                if(body.parent == null || !paths.contains(body.parent) || placed.contains(body.parent)){
                    out.add(body);
                    placed.add(body.path);
                    waitingIter.remove();
                    somebodyGotPlaced = true;
                }
            }
            if(!somebodyGotPlaced){
                out.addAll(stillWaitingInLine);
                break;
            }
        }
        return out;
    }

    private static String relocate(UniverseWorkspace workspace, StarScape starScape, String from, String to, String label) {
        List<Body> bodiesUnderFolder = under(starScape, from);
        if(bodiesUnderFolder.isEmpty()) return null;

        Selection sel = workspace.selection();
        String selected = sel.scape() != null && sel.scape().equals(starScape.key()) ? sel.path() : null;
        String selectedNow = null;
        for (Body folderBody : bodiesUnderFolder){
            String path = EditorPaths.reroot(folderBody.path, from, to);
            if (folderBody.path.equals(selected)) selectedNow = path;
            BodyRefs.rename(starScape, folderBody, path);
        }
        if (selectedNow != null) workspace.select(new Selection(starScape.key(), selectedNow));
        workspace.finishEdit(starScape.key(), label);
        return null;
    }

    public static String moveToFolder(UniverseWorkspace workspace, StarScape starScape, List<Body> items, String into){
        if(outside(starScape, into)) return "that folder is outside the system";
        int moved=0;
        Body last = null;
        for(Body itemBody : new ArrayList<>(items)){
            if (!starScape.has(itemBody.path) || EditorPaths.dir(itemBody.path).equals(into)) continue;
            String oldText = itemBody.path;
            boolean selected = workspace.selection().is(starScape.key(), oldText);
            if(!BodyRefs.rename(starScape, itemBody, EditorPaths.uniquePath(starScape, into + "/" + EditorPaths.leaf(oldText)))) continue;
            if (selected) workspace.select(new Selection(starScape.key(), itemBody.path));
            moved++;
            last = itemBody;
        }
        if (moved == 0) return null;
        workspace.finishEdit(starScape.key(), moved == 1 ? "move " + last.name : "move " + moved + " items");
        return null;
    }


    public static String renameFolder(UniverseWorkspace workspace, StarScape starScape, String folder, String name){
        if(name.isBlank()) return "the name is empty";

        String leaf = EditorPaths.sanitise(name);
        String target = EditorPaths.dir(folder) + "/" + leaf;
        if (target.equals(folder)) return null;
        if(folderTaken(starScape, target)) return "that folder already exists";
        return relocate(workspace, starScape, folder, target, "rename folder " + leaf);
    }


    public static String moveFolder(UniverseWorkspace workspace, StarScape starScape, String folder, String into) {
        if (outside(starScape, into)) return "that folder is outside the system";
        if(into.equals(folder) || inside(into, folder)) return "a folder cannot go into itself";
        String target = into + "/" + EditorPaths.leaf(folder);
        if (target.equals(folder)) return null;
        if(folderTaken(starScape, target)) return "that folder already exists";
        return relocate(workspace, starScape, folder, target, "move folder " + EditorPaths.leaf(folder));
    }

    public static int deleteFolder(UniverseWorkspace workspace, StarScape starScape, String folder) {
        Set<String> gone = new LinkedHashSet<>();
        for (Body goneBody : under(starScape, folder)) gone.add(goneBody.path);
        if(gone.isEmpty()) return 0;

        String key = starScape.key();
        for (String gonePath : gone) starScape.remove(gonePath);
        for (Body otherBody : starScape.all()){
            if (otherBody.parent != null && gone.contains(otherBody.parent)) otherBody.parent = key;
            if (otherBody.sky != null) otherBody.sky.bodies.removeIf(skyEntry -> gone.contains(skyEntry.objectPath));
        }

        Selection sel = workspace.selection();
        if (sel.scape() != null && sel.scape().equals(key) && sel.path() != null && gone.contains(sel.path())) workspace.select(new Selection(key, null));
        workspace.finishEdit(key, "delete folder " + EditorPaths.leaf(folder));
        return gone.size();
    }
}
