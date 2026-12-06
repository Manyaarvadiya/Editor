package net.cosmos.editor.core.client.asset;

import imgui.ImGui;
import imgui.type.ImString;
import net.cosmos.editor.core.assets.AssetTreeModel.AssetFolderNode;
import net.cosmos.editor.core.assets.AssetTreeModel.AssetLeaf;
import net.cosmos.editor.core.assets.AssetTypes;
import net.cosmos.editor.core.client.tree.RowFlash;
import net.cosmos.editor.core.io.EditorAssetPack;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

abstract class AssetSelection extends AssetPreviews {
    protected enum Kind { NAMESPACE, FOLDER, LEAF }

    protected enum ClipMode { NONE, COPY, CUT }

    protected record Target(Kind kind, String namespace, String path, AssetFolderNode node, AssetLeaf leaf) {}

    protected final Map<String, Boolean> expandedFolder=new HashMap<>();
    protected final Set<String> selectedKeys = new LinkedHashSet<>();
    protected final List<String> rowOrder = new ArrayList<>();
    protected final List<String> clipKeys = new ArrayList<>();
    protected final RowFlash flash = new RowFlash();
    protected ClipMode clipMode = ClipMode.NONE;
    protected String anchorKey = null;
    protected String hoveredKey = null;

    protected String renameKey = null;
    protected boolean focusRename = false;
    protected ImString renameBuffer = new ImString(64);

    private Set<String> ownFiles=Set.of();
    private Set<String> ownFolders = Set.of();

    protected static String folderKey(String namespace, String path) {
        return "folder:" + namespace + "::" + path;
    }

    protected static String nsKey(String namespace){
        return "ns:" + namespace;
    }

    protected static String leafKey(String namespace, String file) {
        return "leaf:" + namespace + "::" + file;
    }

    // keys are plain slash strings, no Path objects anywhere in the tree
    //return parent + "/" + name;
    protected static String join(String parent, String name){
        return parent.isEmpty() ? name : parent + "/" + name;
    }


    protected static String parentOf(String path) {
        int cut = path.lastIndexOf('/');
        return cut < 0 ? "" : path.substring(0, cut);
    }

    protected static String lastOf(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    protected void refreshOwned(){
        EditorAssetPack pack = EditorAssetPack.get();
        Set<String> files = new HashSet<>();
        for (ResourceLocation fileLocation : pack.files()) files.add(fileLocation.toString());
        Set<String> folders = new HashSet<>();
        //System.out.println("folders " + folders.size());
        for (ResourceLocation fileLocation : pack.folders()) folders.add(fileLocation.toString());
        ownFiles = files;
        ownFolders = folders;
    }

    protected boolean ownsLeaf(AssetLeaf leaf){
        return ownFiles.contains(leaf.namespace + ":" + leaf.file);
    }

    protected boolean ownsFolder(String namespace, String path, AssetFolderNode node) {
        if(AssetTypes.structural(path) || !ownFolders.contains(namespace + ":" + path)) return false;
        return allMine(node);
    }

    private boolean allMine(AssetFolderNode node) {
        for (AssetLeaf leaf : node.leaves) {
            if (!ownsLeaf(leaf)) return false;
        }
        for (AssetFolderNode sub : node.subfolders.values()) {
            if (!allMine(sub)) return false;
        }
        return true;
    }

    protected boolean owned(Target assetTarget) {
        return switch(assetTarget.kind()) {
            case NAMESPACE -> false;
            case LEAF -> ownsLeaf(assetTarget.leaf());
            case FOLDER -> ownsFolder(assetTarget.namespace(), assetTarget.path(), assetTarget.node());
        };
    }

    protected boolean allSelectedOwned() {
        if (selectedKeys.isEmpty()) return false;
        for (String key : selectedKeys){
            Target assetTarget = resolve(key);
            if(assetTarget == null || !owned(assetTarget)) return false;
        }
        return true;
    }

    protected Target resolve(String key) {
        if (key == null || namespaceRoots == null) return null;
        if(key.startsWith("ns:")) {
            String namespace = key.substring(3);
            AssetFolderNode root = namespaceRoots.get(namespace);
            return root == null ? null : new Target(Kind.NAMESPACE, namespace, "", root, null);
        }
        boolean leaf = key.startsWith("leaf:");
        if (!leaf && !key.startsWith("folder:")) return null;
        String rest = key.substring(leaf ? 5 : 7);
        int sep = rest.indexOf("::");
        if(sep == -1) return null;
        String namespace = rest.substring(0, sep);
        String path = rest.substring(sep + 2);
        AssetFolderNode curFolder = namespaceRoots.get(namespace);
        if (curFolder == null) return null;
        String[] parts = path.split("/");
        int dirs = leaf ? parts.length - 1 : parts.length;
        for (int partIndex = 0; partIndex < dirs; partIndex++) {
            curFolder = curFolder.subfolders.get(parts[partIndex]);
            if (curFolder == null) return null;
        }
        if (!leaf) return new Target(Kind.FOLDER, namespace, path, curFolder, null);
        for(AssetLeaf candidate : curFolder.leaves) {
            if (candidate.file.equals(path)) return new Target(Kind.LEAF, namespace, path, null, candidate);
        }
        return null;
    }

    protected Target folderTarget(String namespace, String path) {
        return resolve(path.isEmpty() ? nsKey(namespace) : folderKey(namespace, path));
    }

    protected void afterScan() {
        refreshOwned();
        selectedKeys.removeIf(rowKey -> resolve(rowKey) == null);
        clipKeys.removeIf(rowKey -> resolve(rowKey) == null);
        if (clipKeys.isEmpty()) clipMode = ClipMode.NONE;
    }

    protected boolean canPaste(){
        return clipMode != ClipMode.NONE && !clipKeys.isEmpty();
    }

    protected boolean isSelected(String key){
        return key != null && selectedKeys.contains(key);
    }

    protected boolean isPartOfMultiSelection(String key) {
        return key != null && selectedKeys.size() > 1 && selectedKeys.contains(key);
    }

    protected void clearSelection() {
        selectedKeys.clear();
        anchorKey = null;
    }

    protected boolean plainClick() {
        return !ImGui.getIO().getKeyCtrl() && !ImGui.getIO().getKeyShift();
    }

    protected void handleRowClicked(String key) {
        boolean ctrl = ImGui.getIO().getKeyCtrl();
        boolean shift = ImGui.getIO().getKeyShift();

        if (shift && anchorKey != null){
            int from = rowOrder.indexOf(anchorKey);
            int to = rowOrder.indexOf(key);
            if(from != -1 && to != -1){
                selectedKeys.clear();
                for(int rowIdx = Math.min(from, to); rowIdx <= Math.max(from, to); rowIdx++) selectedKeys.add(rowOrder.get(rowIdx));
                return;
            }
        }

        if (ctrl) {
            if(!selectedKeys.add(key)) selectedKeys.remove(key);
            anchorKey = key;
            return;
        }

        selectedKeys.clear();
        selectedKeys.add(key);
        anchorKey = key;
    }

    protected void startRename(String key, String current) {
        renameKey = key;
        renameBuffer.set(current);
        focusRename = true;
    }

    protected void expandTo(String namespace, String path) {
        expandedFolder.put(namespace, true);
        String walked = "";
        //System.out.println("expandTo walked [" + walked + "]");
        for (String part : path.split("/")) {
            if (part.isEmpty()) continue;
            walked = join(walked, part);
            expandedFolder.put(namespace + "::" + walked, true);
        }
    }

    protected void moveExpanded(String fromNamespace, String from, String toNamespace, String to) {
        String base = fromNamespace + "::" + from;
        Map<String, Boolean> moved = new HashMap<>();
        var folderIter = expandedFolder.entrySet().iterator();
        while (folderIter.hasNext()) {
            var expandedEntry = folderIter.next();
            String expandedKey = expandedEntry.getKey();
            if (!expandedKey.equals(base) && !expandedKey.startsWith(base + "/")) continue;
            moved.put(toNamespace + "::" + to + expandedKey.substring(base.length()), expandedEntry.getValue());
            folderIter.remove();
        }
        expandedFolder.putAll(moved);
    }
}
