package net.cosmos.editor.core.client.asset;

import net.cosmos.editor.core.assets.AssetOps;
import net.cosmos.editor.core.assets.AssetTreeModel.AssetFolderNode;
import net.cosmos.editor.core.assets.AssetTreeModel.AssetLeaf;
import net.cosmos.editor.core.assets.AssetTypes;
import net.cosmos.editor.core.io.EditorAssetPack;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

abstract class AssetActions extends AssetSelection {
    private Consumer<String> onNotice = null;

    public void rescan(){
        restartScan();
    }

    protected void tell(String message){
        if (onNotice != null) onNotice.accept(message);
    }

    public void setOnNotice(Consumer<String> callback) {
        this.onNotice = callback;
    }

    // gson messages are way to long for a toast
    private static String why(Exception failure) {
        return failure.getMessage() != null ? failure.getMessage() : failure.getClass().getSimpleName();
    }

    protected void makeFolder(String namespace, String parent) {
        EditorAssetPack pack = EditorAssetPack.get();
        if (!EditorAssetPack.validNamespace(namespace)){
            tell(namespace + " is not a valid namespace");
            return;
        }
        Target where = folderTarget(namespace, parent);
        if (where == null) return;
        String name = "new_folder";
        // System.out.println(name);
        int n = 2;
        while (where.node().subfolders.containsKey(name) || pack.ownsFolder(namespace, join(parent, name))) name = "new_folder_" + n++;
        String path = join(parent, name);
        try {
            pack.makeFolder(namespace, path);
        } catch(IOException err) {
            tell(path + ": " + why(err));
            return;
        }
        expandTo(namespace, parent);
        selectedKeys.clear();
        startRename(folderKey(namespace, path), name);
        restartScan();
    }

    protected void applyRename(String key, String typed){
        renameKey = null;
        Target assetTgt = resolve(key);
        if(assetTgt == null || !owned(assetTgt)) return;
        boolean leaf = assetTgt.kind() == Kind.LEAF;
        String found = leaf ? AssetTypes.extension(assetTgt.path()) : null;
        String ext = found == null ? "" : found;
        String clean=AssetTypes.clean(typed);
        if (clean != null && !ext.isEmpty() && clean.endsWith(ext)) clean = clean.substring(0, clean.length() - ext.length());
        if (clean == null || clean.isEmpty() || clean.contains("/")) {
            flash.refused(key);
            return;
        }

        String parent = parentOf(assetTgt.path());
        String target = join(parent, clean + ext);
        if(target.equals(assetTgt.path())) return;

        EditorAssetPack pack = EditorAssetPack.get();
        Target parentTarget = folderTarget(assetTgt.namespace(), parent);
        boolean clash = leaf
                ? AssetOps.taken(assetTgt.namespace(), target)
                : pack.ownsFolder(assetTgt.namespace(), target) || (parentTarget != null && parentTarget.node().subfolders.containsKey(clean));
        if (clash) {
            flash.refused(key);
            return;
        }
        try {
            if (leaf) pack.move(assetTgt.namespace(), assetTgt.path(), assetTgt.namespace(), target);
            else pack.moveFolder(assetTgt.namespace(), assetTgt.path(), assetTgt.namespace(), target);
        } catch (IOException err) {
            tell(assetTgt.path() + ": " + why(err));
            flash.refused(key);
            return;
        }
        String newKey = leaf ? leafKey(assetTgt.namespace(), target) : folderKey(assetTgt.namespace(), target);
        if(!leaf) moveExpanded(assetTgt.namespace(), assetTgt.path(), assetTgt.namespace(), target);
        selectedKeys.clear();
        selectedKeys.add(newKey);
        anchorKey=newKey;
        flash.pasted(newKey);
        restartScan();
    }

    protected void deleteKeys(List<String> keys){
        boolean any = false;
        EditorAssetPack pack = EditorAssetPack.get();
        for (String key : keys){
            Target assetTgt = resolve(key);
            if (assetTgt == null) continue;
            if (!owned(assetTgt)){
                flash.refused(key);
                continue;
            }
            try {
                if (assetTgt.kind() == Kind.LEAF) pack.delete(assetTgt.namespace(), assetTgt.path());
                else pack.deleteFolder(assetTgt.namespace(), assetTgt.path());
            } catch (IOException e) {
                tell(assetTgt.path() + ": " + why(e));
                flash.refused(key);
                continue;
            }
            any = true;
        }
        if (any) restartScan();
    }

    protected void copyKeys(List<String> keys){
        putOnClipboard(keys, ClipMode.COPY);
    }

    protected void cutKeys(List<String> keys) {
        putOnClipboard(keys, ClipMode.CUT);
    }

    private void putOnClipboard(List<String> keys, ClipMode mode) {
        List<String> take = new ArrayList<>();
        boolean blocked = false;
        for(String key : keys) {
            Target assetTgt = resolve(key);
            if(assetTgt == null || assetTgt.kind() == Kind.NAMESPACE) continue;
            if(mode == ClipMode.CUT && !owned(assetTgt)){
                flash.refused(key);
                blocked=true;
                continue;
            }
            take.add(key);
        }
        if(take.isEmpty() || blocked) return;
        clipMode = mode;
        clipKeys.clear();
        clipKeys.addAll(take);
        for (String key : take) {
            if(mode == ClipMode.COPY) flash.copied(key);
            else flash.cut(key);
        }
    }

    protected void paste(String namespace, String folderPath){
        if(!canPaste()) return;
        EditorAssetPack pack=EditorAssetPack.get();
        if (!EditorAssetPack.validNamespace(namespace)) {
            tell(namespace + " is not a valid namespace");
            return;
        }
        Target dest = folderTarget(namespace, folderPath);
        if (dest == null) return;
        boolean cut = clipMode == ClipMode.CUT;
        // System.out.println("paste cut=" + cut);
        List<String> made = new ArrayList<>();
        for (String key : new ArrayList<>(clipKeys)){
            Target src = resolve(key);
            if (src == null || src.kind() == Kind.NAMESPACE) continue;
            if (cut && !owned(src)) {
                flash.refused(key);
                continue;
            }
            // one bad item shuold not stop the rest of the paste, it just flashes red and we move on
            String pastedPath;
            try {
                pastedPath = src.kind() == Kind.LEAF
                        ? pasteLeaf(src, namespace, folderPath, cut)
                        : pasteFolder(src, namespace, folderPath, dest.node(), cut);
            } catch (IOException | RuntimeException err) {
                tell(src.path() + ": " + why(err));
                flash.refused(key);
                continue;
            }
            if (pastedPath == null) flash.refused(key);
            else made.add(pastedPath);
        }

        if(made.isEmpty()) return;
        if (cut) {
            clipMode = ClipMode.NONE;
            clipKeys.clear();
        }
        for(String key : made){
            flash.pasted(key);
            int sep = key.indexOf("::");
            expandTo(key.substring(key.indexOf(':') + 1, sep), parentOf(key.substring(sep + 2)));
        }
        restartScan();
    }

    private String pasteLeaf(Target src, String namespace, String folderPath, boolean cut) throws IOException {
        EditorAssetPack pack = EditorAssetPack.get();
        String ext = AssetTypes.extension(src.path());
        if (ext == null) return null;
        String file = lastOf(src.path());
        String base = file.substring(0, file.length() - ext.length());
        String dir = folderPath.isEmpty() ? AssetTypes.home(ext) : folderPath + "/";
        String target = dir + base + ext;

        if(cut) {
            if (namespace.equals(src.namespace()) && target.equals(src.path())) return leafKey(namespace, target);
            if (AssetOps.taken(namespace, target)) return null;
            pack.move(src.namespace(), src.path(), namespace, target);
        }else {
            if (AssetOps.taken(namespace, target)) target = AssetOps.unique(namespace, dir, base, ext);
            AssetOps.copyFile(src.namespace(), src.path(), namespace, target);
        }
        return leafKey(namespace, target);
    }

    private String pasteFolder(Target src, String namespace, String folderPath, AssetFolderNode into, boolean cut) throws IOException {
        EditorAssetPack pack = EditorAssetPack.get();
        boolean sameSpace = namespace.equals(src.namespace());
        if (sameSpace && (folderPath.equals(src.path()) || folderPath.startsWith(src.path() + "/"))) return null;
        String name = lastOf(src.path());
        String target = join(folderPath, name);
        if (cut && sameSpace && target.equals(src.path())) return folderKey(namespace, target);
        boolean taken = into.subfolders.containsKey(name) || pack.ownsFolder(namespace, target);

        if (cut) {
            if (taken) return null;
            pack.moveFolder(src.namespace(), src.path(), namespace, target);
            moveExpanded(src.namespace(), src.path(), namespace, target);
        } else {
            if (taken){
                String base = name + "_copy";
                name = base;
                int n = 2;
                while(into.subfolders.containsKey(name) || pack.ownsFolder(namespace, join(folderPath, name))) name = base + "_" + n++;
                target = join(folderPath, name);
            }
            copyNode(src.node(), src.namespace(), namespace, target);
        }
        return folderKey(namespace, target);
    }

    private void copyNode(AssetFolderNode node, String fromNamespace, String toNamespace, String toPath) throws IOException {
        EditorAssetPack.get().makeFolder(toNamespace, toPath);
        for (AssetLeaf leaf : node.leaves) {
            AssetOps.copyFile(fromNamespace, leaf.file, toNamespace, toPath + "/" + lastOf(leaf.file));
        }
        for(Map.Entry<String, AssetFolderNode> subEntry : node.subfolders.entrySet()) {
            copyNode(subEntry.getValue(), fromNamespace, toNamespace, toPath + "/" + subEntry.getKey());
        }
    }
}
