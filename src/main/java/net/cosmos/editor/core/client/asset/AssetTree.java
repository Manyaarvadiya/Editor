package net.cosmos.editor.core.client.asset;

import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiInputTextFlags;
import imgui.flag.ImGuiKey;
import imgui.flag.ImGuiStyleVar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import imgui.type.ImString;
import java.util.function.Consumer;
import net.cosmos.editor.core.assets.AssetScanner;
import net.cosmos.editor.core.assets.AssetTreeModel;
import net.cosmos.editor.core.assets.AssetTreeModel.AssetFolderNode;
import net.cosmos.editor.core.assets.AssetTreeModel.AssetLeaf;
import net.cosmos.editor.core.assets.TextureImporter;
import net.cosmos.editor.core.client.shell.CosmosToolbar;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.theme.EditorScale;
import net.cosmos.editor.core.client.tree.FadingMarks;
import net.cosmos.editor.core.client.tree.SearchBar;
import net.cosmos.editor.core.client.tree.TreeWidgets;
import net.cosmos.editor.core.client.widget.PanelStyle;
import net.cosmos.editor.core.io.EditorAssetPack;
import static net.cosmos.editor.core.client.tree.TreeWidgets.*;
import imgui.flag.ImGuiWindowFlags;
import java.io.IOException;
import java.util.function.BiConsumer;

public final class AssetTree extends AssetActions {
    public AssetTree(){
        AssetScanner.registerSelf();
        AssetScanner.addReloadListener(this::dropCurrentView);
    }

    private final CosmosToolbar toolbar = new CosmosToolbar();
    private TextureImporter importer = new TextureImporter(this::rescan, this::tell);
    private boolean rightClickConsumedThisFrame = false;
    private NamespacePrompt namespacePrompt = new NamespacePrompt();
    // purple flash for copy path, shorter than the clipboard glow on purpose, it should not linger beside it
    private final FadingMarks copyPathMarks = new FadingMarks(900L);
    private BiConsumer<AssetLeaf, Integer> onLeafOpened = null;
    private AssetLeaf pendingSelectLeaf = null;
    private boolean pendingIsOpenReq = false;
    private SearchBar search = new SearchBar("##assetSearch", true);

    private static final class RowGeo {
        final float rowY, startX, avail, x1, y1, x2, y2;
        boolean hovered;

        RowGeo(ImVec2 winPos, float scrollY) {
            rowY = ImGui.getCursorPosY();
            startX = ImGui.getCursorPosX();
            avail = ImGui.getContentRegionAvailX();
            x1 = winPos.x + startX;
            y1 = winPos.y+rowY - scrollY;
            x2 = x1 + avail;
            y2 = y1 + EditorScale.px(TREE_ROW_H);
            hovered = ImGui.isMouseHoveringRect(x1, y1, x2, y2);
        }
    }

    public void setOnLeafOpened(BiConsumer<AssetLeaf, Integer> callback) {
        this.onLeafOpened=callback;
    }

    public void render(){
        rightClickConsumedThisFrame=false;
        hoveredKey = null;
        rowOrder.clear();

        if(pendingSelectLeaf != null) {
            AssetLeaf leaf = pendingSelectLeaf;
            boolean opened = pendingIsOpenReq;
            pendingSelectLeaf = null;
            pendingIsOpenReq = false;

            int tex = leaf.kind == AssetTreeModel.AssetKind.IMAGE ? resolveLeafPreview(leaf) : -1;
            selectedLeaf = leaf;
            if (opened && onLeafOpened != null) onLeafOpened.accept(leaf, tex);
        }
        if (pollScan()) afterScan();

        float availH = ImGui.getContentRegionAvailY();
        //System.out.println("render availH " + availH);
        PanelStyle.pushChild(8f, 8f);

        ImGui.beginChild("##AssetTreeChild", 0f, availH, true, ImGuiWindowFlags.None);

        search.render();
        ImGui.dummy(0f, 4f);

        ImVec2 winPos = ImGui.getWindowPos();
        float scrollY = ImGui.getScrollY();
        Map<String, AssetFolderNode> roots=namespaceRoots;

        if(roots == null) {
            ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.MUTED_R, CosmosColors.MUTED_G, CosmosColors.MUTED_B, 1.0f);
            ImGui.textWrapped("Scanning assets...");
            ImGui.popStyleColor();
        } else if (roots.isEmpty()) {
            ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.MUTED_R, CosmosColors.MUTED_G, CosmosColors.MUTED_B, 1.0f);
            ImGui.textWrapped("No namespaces have any textures/universe PNGs, models, or shards.");
            ImGui.popStyleColor();
        } else {
            List<String> namespaces = new ArrayList<>(roots.keySet());
            for (String namespace : namespaces){
                AssetFolderNode root = roots.get(namespace);
                if(isSearching() && !subtreeMatchesSearch(root)) continue;
                renderNamespaceRoot(namespace, root, winPos, scrollY);
            }
        }
        if(namespacePrompt.isOpen()) namespacePrompt.draw(this::addNamespace);

        boolean hoverVoid = ImGui.isWindowHovered() && !ImGui.isAnyItemHovered();
        if(!rightClickConsumedThisFrame && hoverVoid && ImGui.isMouseClicked(1)){
            List<CosmosToolbar.Action> actions = new ArrayList<>();
            actions.add(new CosmosToolbar.Action("folder", "New Namespace", namespacePrompt::start));
            actions.add(new CosmosToolbar.Action("search", "Rescan Assets", this::rescan));
            toolbar.openAt(actions);
            rightClickConsumedThisFrame = true;
        }
        if (hoverVoid && !toolbar.isVisible() && ImGui.isMouseClicked(0) && plainClick()) {
            clearSelection();
        }

        ImGui.endChild();
        PanelStyle.popChild();

        toolbar.render();
        importer.tick();
        handleKeyboardShortcuts();
        flash.sweep();
    }

    private void addNamespace(String typed) {
        namespacePrompt.close();
        String name = typed.trim().toLowerCase(Locale.ROOT);
        //System.out.println("addNamespace name [" + name + "]");
        if (!EditorAssetPack.validNamespace(name)) {
            tell(name + " is not a valid namespace");
            return;
        }
        try {
            EditorAssetPack.get().makeNamespace(name);
        } catch (IOException e) {
            tell(name + ": " + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()));
            return;
        }
        expandedFolder.put(name, true);
        restartScan();
    }

    private boolean isSearching() {
        return !search.query().isEmpty();
    }

    private float paintRow(ImDrawList drawList, String key, RowGeo geo) {
        float[] shake = flash.shake(key);
        float shakeX = shake == null ? 0f : shake[0];
        float copyFade = copyPathMarks.strength(key);
        // System.out.println("copyFade: " + copyFade);
        int fill = copyFade >= 0f ? CosmosColors.dullPurple(copyFade * 0.55f) : flash.fill(key, isSelected(key), geo.hovered);
        float top = geo.y1 + TREE_ROW_SEL_MARGIN, bottom = geo.y2 - TREE_ROW_SEL_MARGIN;
        TreeWidgets.rowChrome(drawList, geo.x1 + shakeX, top, geo.x2 + shakeX, bottom, fill, isSelected(key));
        if (shake != null && shake[1] > 0f)
            drawList.addRectFilled(geo.x1 + shakeX, top, geo.x2 + shakeX, bottom, CosmosColors.u32(0.75f, 0.15f, 0.15f, shake[1]), 4f);
        return shakeX;
    }

    private void renameInput(float labelX, RowGeo geo, String key) {
        float inputH = ImGui.getFontSize() + 6f;
        ImGui.setCursorPos(labelX, geo.rowY + (EditorScale.px(TREE_ROW_H) - inputH) * 0.5f);
        ImGui.pushItemWidth(geo.avail - (labelX - geo.startX) - TREE_REMOVE_BTN_SZ - TREE_ROW_PAD - 10f);
        ImGui.pushStyleColor(ImGuiCol.FrameBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.9f);
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 3f);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 2f, 2f);

        if (focusRename) {
            ImGui.setKeyboardFocusHere();
            focusRename = false;
        }
        boolean committed = ImGui.inputText("##rename_" + key, renameBuffer,
                ImGuiInputTextFlags.EnterReturnsTrue | ImGuiInputTextFlags.AutoSelectAll);
        boolean cancelled = ImGui.isKeyPressed(ImGuiKey.Escape);
        boolean clickedOutside = !ImGui.isItemHovered() && ImGui.isMouseClicked(0);

        if (committed) {
            applyRename(key, renameBuffer.get());
        } else if (cancelled || clickedOutside) renameKey = null;
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(2);
        ImGui.popItemWidth();
        ImGui.setCursorPos(geo.startX, geo.rowY + EditorScale.px(TREE_ROW_H) + 2f);
    }

    private boolean removeButton(String buttonId, RowGeo geo, ImVec2 winPos) {
        return renderTreeRemoveButton(buttonId, geo.x2-TREE_REMOVE_BTN_SZ - TREE_ROW_PAD - winPos.x,
                geo.rowY + (EditorScale.px(TREE_ROW_H) - TREE_REMOVE_BTN_SZ) * 0.5f);
    }

    private void renderNamespaceRoot(String namespace, AssetFolderNode root, ImVec2 winPos, float scrollY){
        String key = nsKey(namespace);
        boolean expanded = expandedFolder.getOrDefault(namespace, false);

        ImGui.pushID("nsroot_" + namespace);

        RowGeo geo = new RowGeo(winPos, scrollY);
        var drawList = ImGui.getWindowDrawList();
        rowOrder.add(key);
        if (geo.hovered) hoveredKey = key;
        float shakeX = paintRow(drawList, key, geo);

        if (!rightClickConsumedThisFrame && ImGui.isMouseClicked(1) && geo.hovered) {
            openNamespaceContextMenu(namespace);
            rightClickConsumedThisFrame = true;
        }

        float contentX = geo.startX + TREE_ROW_PAD + shakeX;
        boolean hasChildren = !root.subfolders.isEmpty() || !root.leaves.isEmpty();
        if(hasChildren) {
            TreeWidgets.renderTreeArrowButton("##nsarrow", expanded,
                    contentX, geo.rowY + (EditorScale.px(TREE_ROW_H) - TREE_ARROW_SZ) * 0.5f,
                    () -> expandedFolder.put(namespace, !expanded));
        } else if(expanded) expandedFolder.put(namespace, false);
        boolean reallyOpen = (expanded || isSearching()) && hasChildren;
        float iconX = contentX + TREE_ARROW_SZ + TREE_GAP;
        TreeWidgets.folderIcon(drawList, winPos.x + iconX, winPos.y, geo.rowY, scrollY, reallyOpen);

        float labelX=iconX + TREE_ICON_SZ + TREE_GAP;
        float labelY = geo.rowY+(EditorScale.px(TREE_ROW_H) - ImGui.getFontSize()) * 0.5f;
        TreeWidgets.folderLabel(labelX, labelY, namespace, reallyOpen);

        ImGui.setCursorPos(geo.startX, geo.rowY);
        TreeWidgets.invisTreeButton("##nsclick", geo.avail, EditorScale.px(TREE_ROW_H));
        boolean nsHovered = ImGui.isItemHovered();
        if(nsHovered && ImGui.isMouseDoubleClicked(0) && hasChildren) {
            expandedFolder.put(namespace, !expanded);
        }else if (nsHovered && ImGui.isMouseClicked(0) && !ImGui.isMouseDoubleClicked(0)) {
            clickFolder(key);
        }
        ImGui.setCursorPos(geo.startX, geo.rowY + EditorScale.px(TREE_ROW_H) + 2f);
        if(reallyOpen){
            float stemX = winPos.x + geo.startX + TREE_ARROW_SZ*0.5f;
            float childStemY1 = winPos.y + geo.rowY + EditorScale.px(TREE_ROW_H)-scrollY;
            ImGui.indent(TREE_INDENT);
            renderAssetFolderContents(root, namespace, "", stemX, childStemY1, winPos, scrollY);
            ImGui.unindent(TREE_INDENT);
        }

        ImGui.popID();
    }

    private void renderAssetFolderRow(String folderName, String namespace, String fullPath, AssetFolderNode node,
                                      float stemX, ImVec2 winPos, float scrollY){
        String expandKey = namespace + "::" + fullPath;
        String key = folderKey(namespace, fullPath);
        boolean expanded = expandedFolder.getOrDefault(expandKey, false);

        ImGui.pushID("afolder_" + expandKey);

        RowGeo geo = new RowGeo(winPos, scrollY);
        var drawList = ImGui.getWindowDrawList();
        rowOrder.add(key);
        if (geo.hovered) hoveredKey = key;
        float shakeX = paintRow(drawList, key, geo);

        if (!rightClickConsumedThisFrame && ImGui.isMouseClicked(1) && geo.hovered){
            openFolderContextMenu(namespace, fullPath, node);
            rightClickConsumedThisFrame = true;
        }

        float midY = winPos.y + geo.rowY + EditorScale.px(TREE_ROW_H)*0.5f - scrollY;
        TreeWidgets.stem(drawList, stemX, midY, winPos.x + geo.startX + TREE_ROW_PAD);

        float contentX = geo.startX + TREE_ROW_PAD + shakeX;


        boolean hasChildren = !node.subfolders.isEmpty() || !node.leaves.isEmpty();
        if(hasChildren){
            TreeWidgets.renderTreeArrowButton("##afarrow", expanded,
                    contentX, geo.rowY + (EditorScale.px(TREE_ROW_H) - TREE_ARROW_SZ) * 0.5f,
                    () -> expandedFolder.put(expandKey, !expanded));
        } else if(expanded) expandedFolder.put(expandKey, false);
        boolean reallyOpen = (expanded || isSearching()) && hasChildren;
        float folderX = contentX + TREE_ARROW_SZ + TREE_GAP;
        TreeWidgets.folderIcon(drawList, winPos.x + folderX, winPos.y, geo.rowY, scrollY, reallyOpen);

        float labelX = folderX + TREE_ICON_SZ + TREE_GAP;
        // if (labelX > 0) System.out.println("renderAssetFolderRow got labelX");
        float labelY=geo.rowY + (EditorScale.px(TREE_ROW_H) - ImGui.getFontSize())*0.5f;
        if (key.equals(renameKey)) {
            renameInput(labelX, geo, key);
        }else {
            TreeWidgets.folderLabel(labelX, labelY, folderName, reallyOpen);
            ImGui.setCursorPos(geo.startX, geo.rowY + EditorScale.px(TREE_ROW_H) + 2f);
        }
        if (ownsFolder(namespace, fullPath, node) && removeButton("##afremove", geo, winPos)) {
            deleteKeys(List.of(key));
            ImGui.popID();
            return;
        }

        ImGui.setCursorPos(geo.startX, geo.rowY);
        TreeWidgets.invisTreeButton("##afclick", geo.avail, EditorScale.px(TREE_ROW_H));
        boolean afHovered = ImGui.isItemHovered();
        if (afHovered && ImGui.isMouseDoubleClicked(0) && hasChildren){
            expandedFolder.put(expandKey, !expanded);
        } else if(afHovered && ImGui.isMouseClicked(0) && !ImGui.isMouseDoubleClicked(0)) {
            clickFolder(key);
        }

        ImGui.setCursorPos(geo.startX, geo.rowY + EditorScale.px(TREE_ROW_H)+2f);

        if (reallyOpen){
            float childStemX = winPos.x + geo.startX + TREE_ARROW_SZ * 0.5f;
            float childStemY1 = winPos.y + geo.rowY + EditorScale.px(TREE_ROW_H) - scrollY;
            ImGui.indent(TREE_INDENT);
            renderAssetFolderContents(node, namespace, fullPath, childStemX, childStemY1, winPos, scrollY);
            ImGui.unindent(TREE_INDENT);
        }

        ImGui.popID();
    }

    private void renderAssetLeafRow(AssetLeaf leaf, float stemX, ImVec2 winPos, float scrollY){
        String key = leafKey(leaf.namespace, leaf.file);
        ImGui.pushID("aleaf_" + key);

        RowGeo geo = new RowGeo(winPos, scrollY);
        var drawList = ImGui.getWindowDrawList();
        rowOrder.add(key);
        if (geo.hovered) hoveredKey = key;
        float shakeX = paintRow(drawList, key, geo);

        if(!rightClickConsumedThisFrame && ImGui.isMouseClicked(1) && geo.hovered){
            openLeafContextMenu(leaf);
            rightClickConsumedThisFrame = true;
        }

        float midY=winPos.y + geo.rowY + EditorScale.px(TREE_ROW_H) * 0.5f - scrollY;
        TreeWidgets.stem(drawList, stemX, midY, winPos.x + geo.startX + TREE_ROW_PAD);


        float contentX = geo.startX + TREE_ROW_PAD + shakeX;

        int leafTex = CosmosTextureLoader.getIcon(iconNameFor(leaf.kind));
        float[] leafTexUv = CosmosTextureLoader.uv(iconNameFor(leaf.kind));
        if(leafTex != -1) {
            float iconLeft = winPos.x + contentX;
            float iconTop = winPos.y + geo.rowY + (EditorScale.px(TREE_ROW_H) - TREE_ICON_SZ)*0.5f - scrollY;
            //System.out.println("renderAssetLeafRow iconTop " + iconTop);
            int iconTint = CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
            drawList.addImage(leafTex, iconLeft, iconTop, iconLeft + TREE_ICON_SZ, iconTop + TREE_ICON_SZ, leafTexUv[0], leafTexUv[1], leafTexUv[2], leafTexUv[3], iconTint);
        }

        float labelX = contentX + TREE_ICON_SZ + TREE_GAP;
        if (key.equals(renameKey)) {
            renameInput(labelX, geo, key);
        } else {
            ImGui.setCursorPos(labelX, geo.rowY + (EditorScale.px(TREE_ROW_H) - ImGui.getFontSize()) * 0.5f);
            ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
            ImGui.text(leaf.displayName);
            ImGui.popStyleColor();
        }

        if (ownsLeaf(leaf) && removeButton("##alremove", geo, winPos)) {
            deleteKeys(List.of(key));
            ImGui.popID();
            return;
        }

        ImGui.setCursorPos(geo.startX, geo.rowY);
        TreeWidgets.invisTreeButton("##alclick", geo.avail, EditorScale.px(TREE_ROW_H));
        boolean alHovered = ImGui.isItemHovered();
        boolean canOpen = leaf.kind != AssetTreeModel.AssetKind.MODEL;
        if(alHovered && ImGui.isMouseDoubleClicked(0)) {
            selectLeaf(leaf, canOpen);
        } else if(alHovered && ImGui.isMouseClicked(0)) {
            handleRowClicked(key);
            if (plainClick()) selectLeaf(leaf, false);
        }

        ImGui.setCursorPos(geo.startX, geo.rowY+EditorScale.px(TREE_ROW_H) + 2f);

        ImGui.popID();
    }

    private static String iconNameFor(AssetTreeModel.AssetKind kind){
        switch(kind) {
            case MODEL: return "model";
            case SHARD: return "shard";
            case IMAGE:
            default: return "image";
        }
    }

    private void renderAssetFolderContents(AssetFolderNode node, String namespace, String curPath,
                                           float stemX, float stemY1, ImVec2 winPos, float scrollY) {
        List<String> folderNames = new ArrayList<>(node.subfolders.keySet());
        List<AssetLeaf> leaves = new ArrayList<>(node.leaves);
        folderNames.sort(AssetScanner.nameComparator());
        leaves.sort((left, right) -> AssetScanner.nameComparator().compare(left.displayName, right.displayName));

        if(isSearching()) {
            folderNames.removeIf(folderName -> {
                AssetFolderNode child = node.subfolders.get(folderName);
                boolean nameMatches = folderName.toLowerCase(Locale.ROOT).contains(search.query());
                return !nameMatches && !subtreeMatchesSearch(child);
            });
            leaves.removeIf(leaf -> !leafMatchesSearch(leaf));
        }
        int total = folderNames.size() + leaves.size();
        int rowsDrawn = 0;

        for (String folderEntry : folderNames) {
            rowsDrawn++;
            String fullPath = join(curPath, folderEntry);
            float midY = winPos.y + ImGui.getCursorPosY() + EditorScale.px(TREE_ROW_H) * 0.5f - scrollY;
            renderAssetFolderRow(folderEntry, namespace, fullPath, node.subfolders.get(folderEntry), stemX, winPos, scrollY);
            if (rowsDrawn == total) TreeWidgets.drawTreeStem(stemX, stemY1, midY);
        }

        for (AssetLeaf leaf : leaves) {
            rowsDrawn++;
            float midY = winPos.y + ImGui.getCursorPosY()+EditorScale.px(TREE_ROW_H) * 0.5f - scrollY;
            renderAssetLeafRow(leaf, stemX, winPos, scrollY);
            if(rowsDrawn == total) TreeWidgets.drawTreeStem(stemX, stemY1, midY);
        }

        if(total == 0) TreeWidgets.drawTreeStem(stemX, stemY1, stemY1 + 4f);
    }

    private boolean leafMatchesSearch(AssetLeaf leaf) {
        if(search.query().isEmpty()) return true;
        return leaf.displayName.toLowerCase(Locale.ROOT).contains(search.query());
    }

    private boolean subtreeMatchesSearch(AssetFolderNode node) {
        if(search.query().isEmpty()) return true;
        for (AssetLeaf leaf : node.leaves){
            if(leafMatchesSearch(leaf)) return true;
        }
        for (Map.Entry<String, AssetFolderNode> subfolderEntry : node.subfolders.entrySet()) {
            if (subfolderEntry.getKey().toLowerCase(Locale.ROOT).contains(search.query())) return true;
            if(subtreeMatchesSearch(subfolderEntry.getValue())) return true;
        }
        return false;
    }

    private void clickFolder(String key) {
        handleRowClicked(key);
        if(plainClick()) selectedLeaf = null;
    }


    private void selectLeaf(AssetLeaf leaf, boolean isOpen) {
        pendingSelectLeaf = leaf;
        pendingIsOpenReq = pendingIsOpenReq || isOpen;
    }


    // multi selection wins, otherwise whatever row the mouse is sitting on
    private List<String> actionKeys() {
        if(selectedKeys.size() > 1) return new ArrayList<>(selectedKeys);
        return hoveredKey == null ? List.of() : List.of(hoveredKey);
    }

    private void handleKeyboardShortcuts() {
        // same guard as the universe tree, no shortcuts while a field has focus
        if (renameKey != null || toolbar.isVisible() || ImGui.getIO().getWantTextInput()) return;
        if (ImGui.isKeyPressed(ImGuiKey.Escape) && !selectedKeys.isEmpty()) clearSelection();
        if (ImGui.isKeyPressed(ImGuiKey.Delete)) deleteKeys(actionKeys());
        if (!ImGui.getIO().getKeyCtrl()) return;

        if (ImGui.isKeyPressed(ImGuiKey.C)){
            copyKeys(actionKeys());
        } else if(ImGui.isKeyPressed(ImGuiKey.X)) {
            cutKeys(actionKeys());
        }else if(ImGui.isKeyPressed(ImGuiKey.A)) {
            selectedKeys.clear();
            // ctrl a goes by rowOrder so it only grabs what was actualy drawn
            selectedKeys.addAll(rowOrder);
        } else if (ImGui.isKeyPressed(ImGuiKey.V) && hoveredKey != null) {
            // paste lands in the folder under the mouse, or next to the file if it is a leaf
            Target hoveredTgt = resolve(hoveredKey);
            if (hoveredTgt == null) return;
            paste(hoveredTgt.namespace(), hoveredTgt.kind() == Kind.LEAF ? parentOf(hoveredTgt.path()) : hoveredTgt.path());
        }
    }

    private void openNamespaceContextMenu(String namespace) {
        List<CosmosToolbar.Action> actions = new ArrayList<>();
        if(canPaste()) actions.add(new CosmosToolbar.Action("paste", "Paste", () -> paste(namespace, "")));
        actions.add(new CosmosToolbar.Action("import", "Import Asset", () -> importer.start(namespace, null)));
        actions.add(new CosmosToolbar.Action("folder", "New Folder", () -> makeFolder(namespace, "")));
        actions.add(new CosmosToolbar.Action("copy_path", "Copy Namespace", () -> copyToClipboard(namespace)));
        actions.add(new CosmosToolbar.Action("search", "Rescan Assets", this::rescan));
        toolbar.openAt(actions);
    }

    private void openFolderContextMenu(String namespace, String fullPath, AssetFolderNode node) {
        List<CosmosToolbar.Action> actions = new ArrayList<>();
        String key = folderKey(namespace, fullPath);
        boolean multi = isPartOfMultiSelection(key);
        boolean mine = ownsFolder(namespace, fullPath, node);
        int count = selectedKeys.size();

        if (multi) {
            actions.add(new CosmosToolbar.Action("copy", "Copy " + count + " items", () -> copyKeys(new ArrayList<>(selectedKeys))));
            if(allSelectedOwned()) actions.add(new CosmosToolbar.Action("cut", "Cut " + count + " items", () -> cutKeys(new ArrayList<>(selectedKeys))));
        } else{
            actions.add(new CosmosToolbar.Action("copy", "Copy", () -> copyKeys(List.of(key))));
            if(mine) actions.add(new CosmosToolbar.Action("cut", "Cut", () -> cutKeys(List.of(key))));
        }
        if (canPaste()) actions.add(new CosmosToolbar.Action("paste", "Paste", () -> paste(namespace, fullPath)));
        if (!multi && mine) actions.add(new CosmosToolbar.Action("rename", "Rename", () -> startRename(key, lastOf(fullPath))));
        if (multi) {
            if (allSelectedOwned()) actions.add(new CosmosToolbar.Action("delete", "Delete " + count + " items", () -> deleteKeys(new ArrayList<>(selectedKeys))));
        } else if (mine) {
            actions.add(new CosmosToolbar.Action("delete", "Delete", () -> deleteKeys(List.of(key))));
        }
        if (!multi) {
            actions.add(new CosmosToolbar.Action("import", "Import Asset", () -> importer.start(namespace, fullPath + "/")));
            actions.add(new CosmosToolbar.Action("folder", "New Folder", () -> makeFolder(namespace, fullPath)));
            actions.add(new CosmosToolbar.Action("copy_path", "Copy Path", () -> copyPathFlash(key, namespace + ":" + fullPath)));
        }
        toolbar.openAt(actions);
    }

    private void openLeafContextMenu(AssetLeaf leaf) {
        List<CosmosToolbar.Action> actions = new ArrayList<>();
        String key = leafKey(leaf.namespace, leaf.file);
        boolean multi = isPartOfMultiSelection(key);
        boolean mine=ownsLeaf(leaf);
        int count = selectedKeys.size();

        if (multi) {
            actions.add(new CosmosToolbar.Action("copy", "Copy " + count + " items", () -> copyKeys(new ArrayList<>(selectedKeys))));
            if (allSelectedOwned()) {
                actions.add(new CosmosToolbar.Action("cut", "Cut " + count + " items", () -> cutKeys(new ArrayList<>(selectedKeys))));
                actions.add(new CosmosToolbar.Action("delete", "Delete " + count + " items", () -> deleteKeys(new ArrayList<>(selectedKeys))));
            }
        } else{
            actions.add(new CosmosToolbar.Action("copy", "Copy", () -> copyKeys(List.of(key))));
            if (mine) actions.add(new CosmosToolbar.Action("cut", "Cut", () -> cutKeys(List.of(key))));
            if (mine) actions.add(new CosmosToolbar.Action("rename", "Rename", () -> startRename(key, leaf.displayName)));
            if (mine) actions.add(new CosmosToolbar.Action("delete", "Delete", () -> deleteKeys(List.of(key))));
            actions.add(new CosmosToolbar.Action("copy_path", "Copy Path", () -> copyPathFlash(key, leaf.locationString())));
            if (leaf.kind != AssetTreeModel.AssetKind.MODEL) {
                actions.add(new CosmosToolbar.Action("view", "Preview", () -> selectLeaf(leaf, true)));
            }
        }
        toolbar.openAt(actions);
    }

    private void copyToClipboard(String text){
        ImGui.setClipboardText(text);
    }

    private void copyPathFlash(String flashKey, String text) {
        ImGui.setClipboardText(text);
        copyPathMarks.mark(flashKey);
    }

    private static class NamespacePrompt {
        private boolean open = false;
        private boolean grabFocusNextFrame = false;
        private ImString typedName = new ImString(64);

        boolean isOpen() { return open; }

        void start() {
            open = true;
            grabFocusNextFrame = true;
            typedName.set("new_namespace");
        }

        void close() { open = false; }

        void draw(Consumer<String> onCommit) {
            ImGui.dummy(0f, 2f);
            ImGui.pushItemWidth(-1f);
            if (grabFocusNextFrame) {
                ImGui.setKeyboardFocusHere();
                grabFocusNextFrame = false;
            }
            boolean committed = ImGui.inputText("##newnamespace", typedName,
                    ImGuiInputTextFlags.EnterReturnsTrue | ImGuiInputTextFlags.AutoSelectAll);
            boolean cancelled = ImGui.isKeyPressed(ImGuiKey.Escape);
            boolean clickedOutside = !ImGui.isItemHovered() && ImGui.isMouseClicked(0);
            ImGui.popItemWidth();
            if (committed) onCommit.accept(typedName.get());
            else if (cancelled || clickedOutside) open = false;
        }
    }
}
