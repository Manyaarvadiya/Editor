package net.cosmos.editor.core.client.tree;

import net.cosmos.editor.core.io.EditorPaths;
import net.cosmos.editor.core.edit.BodyEdits;
import net.cosmos.editor.core.edit.ClipEdits;
import net.cosmos.editor.core.edit.FolderEdits;
import net.cosmos.editor.core.edit.ScapeEdits;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;
import java.util.*;
import net.cosmos.editor.core.client.tree.FolderTreeModel.FolderLeaf;
import net.cosmos.editor.core.client.tree.FolderTreeModel.FolderNode;
import static net.cosmos.editor.core.client.tree.TreeWidgets.*;

abstract class TreeActions extends TreeSelection {
    protected TreeActions(UniverseWorkspace workspace) {
        super(workspace);
    }

    public void createNewStarScape(){
        StarScape starScape = ScapeEdits.newScape(workspace);
        String key = UniverseWorkspace.key(starScape);
        expandedStarScape.put(key, true);
        startRename("sf:" + key, key);
        chainNameFor = key;
    }

    // TODO: pretty sure this and EditorPaths.sanitise should be one function
    protected String slugify(String name) {
        if (name == null) return "";
        return name.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    protected void createPlanet(StarScape starScape, String parentPath){
        createBody(starScape, Body.Kind.PLANET, parentPath);
    }

    protected void createBlackHole(StarScape starScape, String parentPath) {
        createBody(starScape, Body.Kind.BLACKHOLE, parentPath);
    }


    protected void createStar(StarScape starScape, String parentPath){
        createBody(starScape, Body.Kind.STAR, parentPath);
    }

    protected void createBody(StarScape starScape, Body.Kind kind, String parentPath) {
        String ssKey = UniverseWorkspace.key(starScape);
        boolean inFolder = parentPath != null && !parentPath.isEmpty();
        Body body = BodyEdits.createIn(workspace, starScape, kind, inFolder ? ssKey + "/" + parentPath : ssKey);
        if (inFolder) expandedFolder.put(ssKey + "::" + parentPath, true);
        startRenameForObject(starScape, body);
    }

    protected void createNewFolder(StarScape starScape, String parentPath) {
        String ssKey = UniverseWorkspace.key(starScape);
        String baseName = "new_folder";
        String name = baseName;
        int counter = 2;
        // if (counter > 0) System.out.println("createNewFolder got counter");
        String prefix = (parentPath == null || parentPath.isEmpty()) ? "" : parentPath + "/";
        while (folderExistsAt(starScape, parentPath == null ? "" : parentPath, name)) name = baseName + "_" + (counter++);
        String fullPath = prefix + name;
        virtualFolders.computeIfAbsent(ssKey, scapeKey -> new HashSet<>()).add(fullPath);
        if(parentPath != null && !parentPath.isEmpty())
            expandedFolder.put(ssKey + "::" + parentPath, true);
        startRename("folder:" + ssKey + "::" + fullPath, name);
    }

    protected void pasteStarScape(StarScape sourceScape) {
        StarScape copy = ScapeEdits.duplicateScape(workspace, UniverseWorkspace.key(sourceScape));
        if (copy == null) return;
        String newKey = UniverseWorkspace.key(copy);
        // System.out.println(newKey);
        expandedStarScape.put(newKey, true);
        rowFlash.pasted("ss:" + newKey);
        startRename("sf:" + newKey, newKey);
        chainNameFor = newKey;
    }

    protected void pasteInto(StarScape targetSs, String tgtPath) {
        if (clipboardMode == ClipboardMode.NONE || clipboardItems.isEmpty()) return;
        if (tgtPath == null) tgtPath = "";

        List<Object> items = new ArrayList<>(clipboardItems);
        List<String> srcKeys = new ArrayList<>(clipboardSourceKeys);
        List<StarScape> owners = new ArrayList<>(clipboardSourceStarScapes);
        ClipboardMode mode = clipboardMode;
        for (int itemIdx = 0; itemIdx < items.size(); itemIdx++) {
            pasteOneInto(targetSs, tgtPath, mode, items.get(itemIdx), srcKeys.get(itemIdx), owners.get(itemIdx));
        }

        if(mode == ClipboardMode.CUT){
            clipboardMode = ClipboardMode.NONE;
            clipboardItems.clear();
            clipboardSourceKeys.clear();
            clipboardSourceStarScapes.clear();
        }
    }

    protected void pasteOneInto(StarScape targetSs, String tgtPath, ClipboardMode mode,
                              Object clipItem, String sourceKey, StarScape owner) {
        if(clipItem instanceof StarScape) return;

        StarScape from = owner != null ? owner : targetSs;
        String targetKey = UniverseWorkspace.key(targetSs);
        String into=tgtPath.isEmpty() ? targetKey : targetKey + "/" + tgtPath;
        boolean isCut = mode == ClipboardMode.CUT;

        if(clipItem instanceof FolderLeaf leaf) {
            if(leaf.source == null || from.get(leaf.source.path) != leaf.source) return;
            ClipEdits.copy(workspace, from, leaf.source, isCut);
            Body pasted = ClipEdits.pasteInto(workspace, targetSs, into);
            if(pasted != null) rowFlash.pasted(objKey(targetSs, pasted));
        } else if(clipItem instanceof FolderNode) {
            String folderName = getFolderNameFromKey(sourceKey);
            if(folderName == null) return;

            String newTarget = tgtPath.isEmpty() ? folderName : tgtPath + "/" + folderName;
            boolean pastingIntoSelf = isCut
                    && sourceKey != null
                    && sourceKey.equals("folder:" + targetKey + "::" + newTarget);
            if(!pastingIntoSelf && folderExistsAt(targetSs, tgtPath, folderName)) {
                rowFlash.refused("folder:" + targetKey + "::" + newTarget);
                return;
            }
            String rest = sourceKey.substring(7);
            int separatorIndex = rest.indexOf("::");
            String srcSsKey = rest.substring(0, separatorIndex);
            String srcPath = rest.substring(separatorIndex+2);
            ClipEdits.copyFolder(workspace, from, srcSsKey + "/" + srcPath, isCut);
            Body pasted = ClipEdits.pasteInto(workspace, targetSs, into);
            if(pasted == null && !pastingIntoSelf && folderHasBodies(from, srcSsKey + "/" + srcPath)) return;
            Set<String> virtualPaths = virtualFolders.get(srcSsKey);
            if(virtualPaths != null) {
                for(String virtualPath : new ArrayList<>(virtualPaths)){
                    if (!virtualPath.equals(srcPath) && !virtualPath.startsWith(srcPath + "/")) continue;
                    virtualFolders.computeIfAbsent(targetKey, scapeKey -> new HashSet<>()).add(newTarget+virtualPath.substring(srcPath.length()));
                    if(isCut) virtualPaths.remove(virtualPath);
                }
            }
            if(isCut) {
                expandedFolder.remove(srcSsKey + "::" + srcPath);
                rowFlash.uncut(sourceKey);
            }
            rowFlash.pasted("folder:" + targetKey + "::" + newTarget);
        }
    }

    protected boolean folderHasBodies(StarScape starScape, String folder) {
        for(Body body : starScape.all()) {
            if (body.path.startsWith(folder + "/")) return true;
        }
        return false;
    }

    protected void deleteFolder(StarScape starScape, String fullPath, String rowKey) {
        FolderEdits.deleteFolder(workspace, starScape, UniverseWorkspace.key(starScape) + "/" + fullPath);
        String ssKey2 = UniverseWorkspace.key(starScape);
        Set<String> virtualPaths = virtualFolders.get(ssKey2);
        if(virtualPaths != null) virtualPaths.removeIf(virtualPath -> virtualPath.equals(fullPath) || virtualPath.startsWith(fullPath + "/"));
        expandedFolder.remove(rowKey);
        String folderKey = "folder:" + rowKey;
        selectedKeys.removeIf(selectedKey -> selectedKey.equals(folderKey) || selectedKey.startsWith(folderKey + "/"));
    }

    protected void removeObject(StarScape starScape, Body objectBody) {
        if (objectBody == null) return;
        selectedKeys.remove(objKey(starScape, objectBody));
        BodyEdits.delete(workspace, starScape, objectBody);
    }

    protected void removeStarScape(StarScape starScape, String ssKey) {
        ScapeEdits.deleteScape(workspace, ssKey);
        expandedStarScape.remove(ssKey);
        virtualFolders.remove(ssKey);
        selectedKeys.removeIf(selectedKey -> selectedKey.equals("ss:" + ssKey) || selectedKey.startsWith("folder:" + ssKey + "::"));
    }

    protected void applyRename(String curName, String type, String extraKey) {
        String newName = renameBuffer.get().trim();
        String renamedTo = null;
        if(!newName.isEmpty() && !newName.equals(curName)) {
            switch (type) {
                case "sf" -> {
                    String renameError = ScapeEdits.renameFolder(workspace, extraKey, newName);
                    if (renameError != null) {
                        rowFlash.refused("ss:" + extraKey);
                    } else {
                        renamedTo = EditorPaths.sanitise(newName);
                        moveScapeState(extraKey, renamedTo);
                    }
                }
                case "ss" -> {
                    StarScape target = workspace.scape(extraKey);
                    if (target != null) ScapeEdits.renameScape(workspace, target, newName);
                }
                case "folder" -> {
                    int separatorIndex = extraKey.indexOf("::");
                    // no :: in the key means its not a folder key at all, drop the rename
                    if (separatorIndex == -1) { renameTargetKey = null; renameBuffer.set(""); return; }
                    String ssKey = extraKey.substring(0, separatorIndex);
                    String oldPath = extraKey.substring(separatorIndex + 2);
                    StarScape target = workspace.scape(ssKey);
                    String renameError = target == null ? "gone" : FolderEdits.renameFolder(workspace, target, ssKey + "/" + oldPath, newName);
                    if (renameError != null){
                        rowFlash.refused("folder:" + extraKey);
                    }else {
                        String[] pathParts = oldPath.split("/");
                        pathParts[pathParts.length - 1] = EditorPaths.sanitise(newName);
                        String newPath = String.join("/", pathParts);
                        Set<String> virtualPaths = virtualFolders.get(ssKey);
                        if(virtualPaths != null){
                            List<String> toAdd = new ArrayList<>(), toRemove = new ArrayList<>();
                            for (String virtualPath : virtualPaths) {
                                if(virtualPath.equals(oldPath) || virtualPath.startsWith(oldPath + "/")){
                                    toRemove.add(virtualPath);
                                    toAdd.add(newPath + virtualPath.substring(oldPath.length()));
                                }
                            }
                            virtualPaths.removeAll(toRemove);
                            virtualPaths.addAll(toAdd);
                        }
                        String oldKeyB=ssKey + "::" + oldPath;
                        String newKeyB = ssKey + "::" + newPath;
                        boolean wasExpanded = expandedFolder.getOrDefault(oldKeyB, false);
                        expandedFolder.remove(oldKeyB);
                        expandedFolder.put(newKeyB, wasExpanded);
                    }
                }
                case "obj" -> {
                    for(StarScape otherScape : mergeStarScapes()) {
                        Body body = bodyByKey(otherScape, extraKey);
                        if (body != null) {
                            if (BodyEdits.rename(workspace, otherScape, body, newName, newName) != null) rowFlash.refused(extraKey);
                            break;
                        }
                    }
                }
            }
        }
        String chain = chainNameFor;
        chainNameFor = null;
        renameTargetKey = null;
        renameBuffer.set("");
        if ("sf".equals(type) && chain != null && chain.equals(extraKey)) {
            String keyAfterRename = renamedTo != null ? renamedTo : extraKey;
            StarScape named = workspace.scape(keyAfterRename);
            if(named != null) startRename("ss:" + keyAfterRename, named.name);
        }
    }

    protected void moveScapeState(String fromKey, String toKey){
        Boolean open = expandedStarScape.remove(fromKey);
        expandedStarScape.put(toKey, open != null ? open : true);
        Set<String> virtualPaths=virtualFolders.remove(fromKey);
        if (virtualPaths != null) virtualFolders.put(toKey, virtualPaths);
        for(String folderKey : new ArrayList<>(expandedFolder.keySet())) {
            if (!folderKey.startsWith(fromKey + "::")) continue;
            expandedFolder.put(toKey + folderKey.substring(fromKey.length()), expandedFolder.remove(folderKey));
        }
        selectedKeys.clear();
    }

    public void renameStarScape(StarScape starScape, String newName) {
        if (starScape == null || newName == null) return;
        String trimmed = newName.trim();
        if(trimmed.isEmpty()) return;
        String ssKey = UniverseWorkspace.key(starScape);

        String curName = (starScape.name != null && !starScape.name.isEmpty()) ? starScape.name : "(unnamed)";
        // System.out.println(curName);
        renameBuffer.set(trimmed);
        applyRename(curName, "ss", ssKey);
    }

    protected void startRename(String targetKey, String curName) {
        renameTargetKey = targetKey;
        renameBuffer.set(curName);
    }

    protected void startRenameForObject(StarScape starScape, Body objectBody){
        String curName = objectBody.name != null ? objectBody.name : "(unnamed)";
        startRename(objKey(starScape, objectBody), curName);
    }


    protected String getFolderNameFromKey(String rowKey) {
        if(rowKey == null || !rowKey.startsWith("folder:")) return null;
        String pathPart = rowKey.substring(7);
        int separatorIndex = pathPart.indexOf("::");
        if (separatorIndex == -1) return pathPart;
        String fullPath = pathPart.substring(separatorIndex + 2);
        String[] parts = fullPath.split("/");
        return parts.length > 0 ? parts[parts.length - 1] : fullPath;
    }
}
