package net.cosmos.editor.core.client.tree;

import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;
import java.util.*;
import net.cosmos.editor.core.client.tree.FolderTreeModel.FolderLeaf;
import static net.cosmos.editor.core.client.tree.TreeWidgets.*;


abstract class TreeClipboard extends TreeActions {
    protected TreeClipboard(UniverseWorkspace workspace) {
        super(workspace);
    }

    protected void resolveKeyForClipboard(String rowKey, List<Object> outItems,
                                        List<String> outKeys, List<StarScape> outOwners){
        if(rowKey == null) return;
        TreeKey parsedKey = TreeKey.parse(rowKey);
        Object clipItem = null;
        StarScape owner = null;
        switch (parsedKey.kind) {
            case SCAPE -> {
                owner = scapeFor(parsedKey.scape);
                clipItem = owner;
            }
            case FOLDER -> {
                clipItem = folderAt(parsedKey);
                owner = scapeFor(parsedKey.scape);
            }
            case BODY -> {
                owner = ownerOfBody(rowKey);
                if(owner != null) {
                    Body body=bodyByKey(owner, rowKey);
                    clipItem = new FolderLeaf(body.name != null ? body.name : "(unnamed)", iconFor(body), false, body);
                }
            }
            default -> {}
        }
        if (clipItem == null || owner == null) return;
        outItems.add(clipItem);
        outKeys.add(rowKey);
        outOwners.add(owner);
    }

    protected boolean allSelectedAreCuttable() {
        for(String rowKey : selectedKeys){
            TreeKey parsedKey = TreeKey.parse(rowKey);
            if(parsedKey.kind == TreeKey.Kind.FOLDER){
                if (folderAt(parsedKey) == null) return false;
            } else if (parsedKey.kind == TreeKey.Kind.BODY) {
                if (ownerOfBody(rowKey) == null) return false;
            }else {
                return false;
            }
        }
        return !selectedKeys.isEmpty();
    }

    protected void copySelection() {
        List<Object> items = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        List<StarScape> owners=new ArrayList<>();
        for(String rowKey : selectedKeys) resolveKeyForClipboard(rowKey, items, keys, owners);
        if (items.isEmpty()) return;

        clipboardMode = ClipboardMode.COPY;
        clipboardItems.clear();
        clipboardSourceKeys.clear();
        clipboardSourceStarScapes.clear();
        clipboardItems.addAll(items);
        clipboardSourceKeys.addAll(keys);
        clipboardSourceStarScapes.addAll(owners);
        for(String rowKey : keys) {
            rowFlash.copied(rowKey);
        }
    }

    protected void cutSelection() {
        List<Object> items = new ArrayList<>();
        List<String> keys=new ArrayList<>();
        //System.out.println("keys " + keys.size());
        List<StarScape> owners = new ArrayList<>();
        for(String rowKey : selectedKeys) resolveKeyForClipboard(rowKey, items, keys, owners);
        if(items.isEmpty()) return;

        clipboardMode = ClipboardMode.CUT;
        clipboardItems.clear();
        clipboardSourceKeys.clear();
        clipboardSourceStarScapes.clear();
        clipboardItems.addAll(items);
        clipboardSourceKeys.addAll(keys);
        clipboardSourceStarScapes.addAll(owners);

        for (String rowKey : keys) {
            rowFlash.cut(rowKey);
        }
    }

    protected void setClipboardSingle(ClipboardMode mode, Object clipItem, String sourceKey, StarScape owner){
        clipboardMode = mode;
        clipboardItems.clear();
        clipboardSourceKeys.clear();
        clipboardSourceStarScapes.clear();
        clipboardItems.add(clipItem);
        clipboardSourceKeys.add(sourceKey);
        clipboardSourceStarScapes.add(owner);

        if (sourceKey != null) {
            if (mode == ClipboardMode.COPY) {
                rowFlash.copied(sourceKey);
            } else if(mode == ClipboardMode.CUT) rowFlash.cut(sourceKey);
        }
    }
}
