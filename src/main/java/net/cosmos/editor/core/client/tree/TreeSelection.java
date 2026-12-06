package net.cosmos.editor.core.client.tree;

import imgui.ImGui;
import net.cosmos.editor.core.live.ExternalChange;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.object.BlackHole;
import net.distant.cosmos.api.universe.data.object.Planet;
import net.distant.cosmos.api.universe.data.object.Star;
import java.util.*;
import net.cosmos.editor.core.client.tree.FolderTreeModel.FolderLeaf;
import net.cosmos.editor.core.client.tree.FolderTreeModel.FolderNode;
import static net.cosmos.editor.core.client.tree.TreeWidgets.*;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Predicate;

abstract class TreeSelection extends FolderTreeState {
    protected TreeSelection(UniverseWorkspace workspace) {
        super(workspace);
    }

    public void setObjectPick(BiPredicate<Body, StarScape> eligible, Consumer<Body> handler) {
        objectPickEligible = eligible;
        objectPickHandler = handler;
    }

    public void setSystemPick(Predicate<StarScape> eligible, Consumer<StarScape> handler) {
        systemPickEligible = eligible;
        systemPickHandler = handler;
    }

    public void setOnEditStarScape(Consumer<StarScape> callback){
        this.onEditStarScape=callback;
    }

    public void setOnEditStar(BiConsumer<Star, StarScape> callback) {
        this.onEditStar = callback;
    }

    public void setOnEditBlackhole(BiConsumer<BlackHole, StarScape> callback) {
        this.onEditBlackhole = callback;
    }

    public void setOnEditPlanet(BiConsumer<Planet, StarScape> callback) {
        this.onEditPlanet = callback;
    }

    protected List<StarScape> mergeStarScapes() {
        return new ArrayList<>(workspace.scapes());
    }


    protected StarScape scapeFor(String rowKey) {
        for (StarScape starScape : mergeStarScapes()) {
            if(UniverseWorkspace.key(starScape).equals(rowKey)) return starScape;
        }
        return null;
    }

    protected StarScape ownerOfBody(String rowKey) {
        for (StarScape starScape : mergeStarScapes()) {
            if(bodyByKey(starScape, rowKey) != null) return starScape;
        }
        return null;
    }

    protected FolderNode folderAt(TreeKey treeKey) {
        StarScape starScape = scapeFor(treeKey.scape);
        return starScape == null ? null : TreeKey.walk(buildFolderTree(starScape), treeKey.path);
    }

    protected String objKey(StarScape starScape, Body body) {
        return "obj:" + UniverseWorkspace.key(starScape) + "::" + body.path;
    }

    protected Body bodyByKey(StarScape starScape, String rowKey){
        String rest = rowKey.startsWith("obj:") ? rowKey.substring(4) : rowKey;
        int separatorIndex = rest.indexOf("::");
        if (separatorIndex == -1 || !rest.substring(0, separatorIndex).equals(UniverseWorkspace.key(starScape))) return null;
        return starScape.get(rest.substring(separatorIndex + 2));
    }


    protected boolean bodyExists(List<StarScape> systems, String rowKey) {
        for (StarScape starScape : systems) {
            if(bodyByKey(starScape, rowKey) != null) return true;
        }
        return false;
    }

    protected void outsideTooltip(ExternalChange change){
        ImGui.beginTooltip();
        if (change.kind() == ExternalChange.Kind.DELETED) {
            ImGui.text("The game removed this system, your copy is kept");
        } else {
            ImGui.text("The game changed this system, your copy is kept");
            outsideList("added", change.added());
            outsideList("removed", change.removed());
            outsideList("changed", change.changed());
        }
        ImGui.text("Right click: Reload from game or Keep mine");
        ImGui.endTooltip();
    }

    protected void outsideList(String label, List<String> paths) {
        for (int i = 0; i < paths.size() && i < 8; i++) ImGui.text(label + ": " + paths.get(i));
        if (paths.size() > 8) ImGui.text(label + ": +" + (paths.size() - 8) + " more");
    }

    protected String iconFor(Body body) {
        if (body instanceof Star) return "sun";
        if (body instanceof Planet) return "planet";
        return "blackhole";
    }


    protected void clearSelection(){
        selectedKeys.clear();
        selectionAnchorKey = null;
    }

    protected boolean isSelected(String rowKey){
        return rowKey != null && selectedKeys.contains(rowKey);
    }

    protected void handleRowClicked(String rowKey){
        if (rowKey == null) return;
        //System.out.println("click " + rowKey);
        boolean ctrl = ImGui.getIO().getKeyCtrl();
        boolean shift = ImGui.getIO().getKeyShift();


        // shift = everything between the anchor and this row, in the order the rows are drawn
        if(shift && selectionAnchorKey != null){
            int fromIdx = visibleRowOrder.indexOf(selectionAnchorKey);
            int toIdx = visibleRowOrder.indexOf(rowKey);
            if (fromIdx != -1 && toIdx != -1) {
                selectedKeys.clear();
                int firstIdx = Math.min(fromIdx, toIdx), lastIdx = Math.max(fromIdx, toIdx);
                for (int i = firstIdx; i <= lastIdx; i++) selectedKeys.add(visibleRowOrder.get(i));

                return;
            }
        }

        // ctrl toggles one row and moves the anchor there
        if (ctrl) {
            if(!selectedKeys.add(rowKey)) selectedKeys.remove(rowKey);
            selectionAnchorKey = rowKey;
            return;
        }


        selectedKeys.clear();
        selectedKeys.add(rowKey);
        selectionAnchorKey = rowKey;
    }

    protected boolean isPartOfMultiSelection(String rowKey) {
        return rowKey != null && selectedKeys.size() > 1 && selectedKeys.contains(rowKey);
    }

    protected FolderNode buildFolderTree(StarScape starScape) {
        String ssKey = UniverseWorkspace.key(starScape);
        Set<String> virtualFolderPaths = virtualFolders.get(ssKey);
        //System.out.println("virtualFolderPaths " + virtualFolderPaths.size());
        int folders = virtualFolderPaths == null ? 0 : virtualFolderPaths.hashCode();
        BuiltTree cachedTree = built.get(ssKey);
        if(cachedTree != null && cachedTree.revision() == workspace.revision() && cachedTree.scape() == starScape && cachedTree.folders() == folders) return cachedTree.root();

        FolderNode root = FolderTreeBuilder.buildFolderTree(starScape, ssKey, virtualFolders);

        root.starScapeDisplayName = (starScape.name != null && !starScape.name.isEmpty()) ? starScape.name : "(unnamed)";
        built.put(ssKey, new BuiltTree(workspace.revision(), starScape, folders, root));
        return root;
    }


    protected boolean folderExistsAt(StarScape targetSs, String targetPath, String folderName) {
        return FolderTreeBuilder.folderExistsAt(buildFolderTree(targetSs), targetPath, folderName);
    }

    protected boolean leafMatchesSearch(FolderLeaf leaf) {
        return FolderTreeBuilder.leafMatchesSearch(leaf, search.query());
    }

    protected boolean subtreeMatchesSearch(FolderNode node){
        return FolderTreeBuilder.subtreeMatchesSearch(node, search.query());
    }

    protected boolean isSearching(){
        return !search.query().isEmpty();
    }
}
