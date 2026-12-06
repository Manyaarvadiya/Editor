package net.cosmos.editor.core.client.tree;

import imgui.ImGui;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.StarScape;
import java.util.*;
import net.cosmos.editor.core.client.tree.FolderTreeModel.FolderLeaf;
import net.cosmos.editor.core.client.tree.FolderTreeModel.FolderNode;
import net.cosmos.editor.core.client.shell.CosmosToolbar;
import static net.cosmos.editor.core.client.tree.TreeWidgets.*;
import imgui.flag.ImGuiKey;

abstract class TreeMenus extends TreeClipboard {
    protected TreeMenus(UniverseWorkspace workspace) {
        super(workspace);
    }

    protected void handleKeyboardShortcuts() {
        // typing in a text box must not fire tree shortcuts
        if (renameTargetKey != null || toolbar.isVisible() || ImGui.getIO().getWantTextInput()) return;
        if (ImGui.isKeyPressed(ImGuiKey.Escape) && !selectedKeys.isEmpty()) clearSelection();

        if(ImGui.isKeyPressed(ImGuiKey.Delete)) {
            if (selectedKeys.size() > 1) {
                for(String rowKey : new ArrayList<>(selectedKeys)) deleteByKey(rowKey);
            } else if(hoveredRow != null){
                if(hoveredRow.canDelete()) hoveredRow.delete();
                else rowFlash.refused(hoveredRow.flashKey());
            }
        }

        boolean ctrl = ImGui.getIO().getKeyCtrl();
        if(!ctrl) return;
        if(ImGui.isKeyPressed(ImGuiKey.C)) {
            if(selectedKeys.size() > 1) copySelection();
            else if (hoveredRow != null) hoveredRow.copy();
        } else if (ImGui.isKeyPressed(ImGuiKey.X)){
            if (selectedKeys.size() > 1){
                if(allSelectedAreCuttable()) cutSelection();
            } else if (hoveredRow != null) {
                if (hoveredRow.canCut()) hoveredRow.cut();
                else rowFlash.refused(hoveredRow.flashKey());
            }
        } else if (ImGui.isKeyPressed(ImGuiKey.A)) {
            selectedKeys.clear();
            selectedKeys.addAll(visibleRowOrder);
        } else if (ImGui.isKeyPressed(ImGuiKey.V)) {
            if(hoveredRowStarScape != null && clipboardMode != ClipboardMode.NONE && !clipboardItems.isEmpty()) {
                pasteInto(hoveredRowStarScape, hoveredRowPasteTargetPath == null ? "" : hoveredRowPasteTargetPath);
            } else if(hoveredEmptySpace && clipboardMode == ClipboardMode.COPY
                    && clipboardItems.size() == 1 && clipboardItems.get(0) instanceof StarScape copiedScape){
                pasteStarScape(copiedScape);
            }
        }
    }

    protected void deleteByKey(String rowKey) {
        if (rowKey == null) return;
        TreeKey parsedKey = TreeKey.parse(rowKey);
        switch (parsedKey.kind){
            case SCAPE -> {
                StarScape starScape = scapeFor(parsedKey.scape);
                if (starScape != null) removeStarScape(starScape, parsedKey.scape);
            }
            case FOLDER -> {
                if(folderAt(parsedKey) != null) deleteFolder(scapeFor(parsedKey.scape), parsedKey.path, parsedKey.rest);
            }
            case BODY -> {
                StarScape starScape = ownerOfBody(rowKey);
                if(starScape != null) removeObject(starScape, bodyByKey(starScape, rowKey));
            }
            default -> {}
        }
    }

    protected void openRootContextMenu() {
        List<CosmosToolbar.Action> actions=new ArrayList<>();
        actions.add(new CosmosToolbar.Action("starscape", "New StarScape", this::createNewStarScape));
        if (clipboardMode == ClipboardMode.COPY && clipboardItems.size() == 1 && clipboardItems.get(0) instanceof StarScape copiedScape) {
            actions.add(new CosmosToolbar.Action("paste", "Paste StarScape", () -> pasteStarScape(copiedScape)));
        }
        toolbar.openAt(actions);
    }

    protected void openStarScapeContextMenu(StarScape starScape, String ssKey) {
        String ssFlashKey = "ss:" + ssKey;
        boolean multi = isPartOfMultiSelection(ssFlashKey);
        int selCount = selectedKeys.size();
        List<CosmosToolbar.Action> actions = new ArrayList<>();
        if(multi){
            actions.add(new CosmosToolbar.Action("copy", "Copy " + selCount + " items", this::copySelection));
            if(allSelectedAreCuttable()) {
                actions.add(new CosmosToolbar.Action("cut", "Cut " + selCount + " items", this::cutSelection));
            }
        } else {
            actions.add(new CosmosToolbar.Action("copy", "Copy",
                    () -> setClipboardSingle(ClipboardMode.COPY, starScape, ssFlashKey, starScape)));
        }

        if(clipboardMode == ClipboardMode.COPY && clipboardItems.size() == 1 && clipboardItems.get(0) instanceof StarScape copiedScape) {
            actions.add(new CosmosToolbar.Action("paste", "Paste StarScape", () -> pasteStarScape(copiedScape)));
        }
        if(!multi) {
            if(workspace.outside(ssKey) != null) {
                actions.add(new CosmosToolbar.Action("restore", "Reload from game", () -> workspace.reloadFromGame(ssKey)));
                actions.add(new CosmosToolbar.Action("apply", "Keep mine", () -> workspace.keepMine(ssKey)));
            }
            actions.add(new CosmosToolbar.Action("rename", "Rename", () -> startRename("ss:" + ssKey, starScape.name)));
            actions.add(new CosmosToolbar.Action("rename", "Rename Folder", () -> { chainNameFor = null; startRename("sf:" + ssKey, ssKey); }));
        }
        if (multi) {
            actions.add(new CosmosToolbar.Action("delete", "Delete " + selCount + " items", true,
                    () -> { for (String rowKey : new ArrayList<>(selectedKeys)) deleteByKey(rowKey); }));
        }else {
            actions.add(new CosmosToolbar.Action("delete", "Delete", () -> removeStarScape(starScape, ssKey)));
        }
        if (!multi) {
            actions.add(new CosmosToolbar.Action("folder", "New Folder", () -> createNewFolder(starScape, null)));
            actions.add(new CosmosToolbar.Action("planet", "New Planet", () -> createPlanet(starScape, null)));
            actions.add(new CosmosToolbar.Action("sun", "New Star", () -> createStar(starScape, null)));
            actions.add(new CosmosToolbar.Action("blackhole", "New Black Hole", () -> createBlackHole(starScape, null)));
        }
        toolbar.openAt(actions);
    }

    protected void openFolderContextMenu(FolderNode node, StarScape starScape, String ssKey, String fullPath,
                                       String folderName) {
        String rowKey = ssKey + "::" + fullPath;
        String folderFlashKey = "folder:" + rowKey;
        boolean multi = isPartOfMultiSelection(folderFlashKey);
        int selCount = selectedKeys.size();
        List<CosmosToolbar.Action> actions = new ArrayList<>();
        //System.out.println("openFolderContextMenu " + actions);
        if(multi) {
            actions.add(new CosmosToolbar.Action("copy", "Copy " + selCount + " items", this::copySelection));
            if(allSelectedAreCuttable()) {
                actions.add(new CosmosToolbar.Action("cut", "Cut " + selCount + " items", this::cutSelection));
            }
        } else {
            actions.add(new CosmosToolbar.Action("copy", "Copy",
                    () -> setClipboardSingle(ClipboardMode.COPY, node, folderFlashKey, starScape)));
            actions.add(new CosmosToolbar.Action("cut", "Cut",
                    () -> setClipboardSingle(ClipboardMode.CUT, node, folderFlashKey, starScape)));
        }


        if(clipboardMode != ClipboardMode.NONE && !clipboardItems.isEmpty()
                && !(clipboardItems.size() == 1 && clipboardItems.get(0) instanceof StarScape)) {
            actions.add(new CosmosToolbar.Action("paste", "Paste", () -> pasteInto(starScape, fullPath)));
        }
        if (!multi) {
            actions.add(new CosmosToolbar.Action("rename", "Rename", () -> startRename("folder:" + rowKey, folderName)));
        }
        if(multi) {
            actions.add(new CosmosToolbar.Action("delete", "Delete " + selCount + " items", true,
                    () -> { for(String selectedKey : new ArrayList<>(selectedKeys)) deleteByKey(selectedKey); }));
        } else {
            actions.add(new CosmosToolbar.Action("delete", "Delete", () -> deleteFolder(starScape, fullPath, rowKey)));
        }
        if (!multi){
            actions.add(new CosmosToolbar.Action("folder", "New Folder", () -> createNewFolder(starScape, fullPath)));
            actions.add(new CosmosToolbar.Action("planet", "New Planet", () -> createPlanet(starScape, fullPath)));
            actions.add(new CosmosToolbar.Action("sun", "New Star", () -> createStar(starScape, fullPath)));
            actions.add(new CosmosToolbar.Action("blackhole", "New Black Hole", () -> createBlackHole(starScape, fullPath)));
        }
        toolbar.openAt(actions);
    }

    protected void openLeafContextMenu(FolderLeaf leaf, StarScape starScape) {
        String leafKey = leaf.source != null ? objKey(starScape, leaf.source) : null;
        boolean multi = isPartOfMultiSelection(leafKey);
        int selCount = selectedKeys.size();
        List<CosmosToolbar.Action> actions = new ArrayList<>();
        if(multi) {
            actions.add(new CosmosToolbar.Action("copy", "Copy " + selCount + " items", this::copySelection));
            if (allSelectedAreCuttable()) {
                actions.add(new CosmosToolbar.Action("cut", "Cut " + selCount + " items", this::cutSelection));
            }
            actions.add(new CosmosToolbar.Action("delete", "Delete " + selCount + " items", true,
                    () -> { for (String selectedKey : new ArrayList<>(selectedKeys)) deleteByKey(selectedKey); }));
        }else{
            String fallbackKey = leafKey != null ? leafKey : "leaf:" + UUID.randomUUID();
            //System.out.println("openLeafContextMenu fallbackKey [" + fallbackKey + "]");
            actions.add(new CosmosToolbar.Action("copy", "Copy",
                    () -> setClipboardSingle(ClipboardMode.COPY, leaf, fallbackKey, starScape)));
            actions.add(new CosmosToolbar.Action("cut", "Cut",
                    () -> setClipboardSingle(ClipboardMode.CUT, leaf, fallbackKey, starScape)));
            actions.add(new CosmosToolbar.Action("rename", "Rename",
                    () -> { if(leaf.source != null) startRenameForObject(starScape, leaf.source); }));
            actions.add(new CosmosToolbar.Action("delete", "Delete", () -> removeObject(starScape, leaf.source)));
        }
        toolbar.openAt(actions);
    }
}
