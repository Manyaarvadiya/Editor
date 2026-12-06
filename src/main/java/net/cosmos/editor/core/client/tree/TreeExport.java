package net.cosmos.editor.core.client.tree;

import imgui.ImDrawList;
import imgui.ImGui;
import imgui.flag.ImGuiKey;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.tree.FolderTreeModel.FolderLeaf;
import net.cosmos.editor.core.client.tree.FolderTreeModel.FolderNode;
import net.cosmos.editor.core.io.EditorWorldStore;
import net.cosmos.editor.core.io.ExportSelection;
import net.cosmos.editor.core.workspace.Changes;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;

import static net.cosmos.editor.core.client.tree.TreeWidgets.*;


abstract class TreeExport extends TreeMenus {
    private static final float BAR_H = 32f;
    private static final float BAR_GAP = 8f;
    private static final float BAR_PAD = 4f;
    private static final float BAR_BTN_GAP = 6f;
    private static final float TICK_SZ = 16f;

    private ExportSelection ticks = new ExportSelection();
    private boolean exporting;
    private boolean locked;
    private Runnable onSave;
    private Runnable onWorld;

    protected TreeExport(UniverseWorkspace workspace){
        super(workspace);
    }

    public void setOnExportSave(Runnable callback){
        this.onSave = callback;
    }


    public void setOnWorld(Runnable callback){
        this.onWorld = callback;
    }

    public void lockExport(boolean shouldLock) {
        locked = shouldLock;
    }

    public boolean isExporting() {
        return exporting;
    }

    public ExportSelection exportSelection(){
        return ticks;
    }


    public void startExport() {
        ticks.fill(workspace);
        exporting = true;
        clearSelection();
    }

    public void cancelExport(){
        exporting = false;
        locked = false;
        ticks.clear();
    }


    private Changes.Diff diff(StarScape starScape){
        return workspace.changes().of(UniverseWorkspace.key(starScape));
    }

    protected boolean exportShowsScape(StarScape starScape) {
        return !exporting || diff(starScape).any();
    }


    protected boolean exportShowsHeader(StarScape starScape) {
        return !exporting || diff(starScape).header() != null;
    }

    protected boolean exportShowsLeaf(StarScape starScape, FolderLeaf leaf){
        return !exporting || leaf.source != null && diff(starScape).bodies().containsKey(leaf.source.path);
    }

    protected boolean exportShowsFolder(StarScape starScape, FolderNode node) {
        if (!exporting) return true;
        for (FolderLeaf leaf : node.leaves) {
            if (exportShowsLeaf(starScape, leaf)) return true;
        }
        for (FolderNode subfolder : node.subfolders.values()) {
            if(exportShowsFolder(starScape, subfolder)) return true;
        }
        return false;
    }

    // counts[0] = leaves the export shows, counts[1] = the ticked ones
    private void tally(StarScape starScape, FolderNode node, int[] counts) {
        String scapeKey = UniverseWorkspace.key(starScape);
        for (FolderLeaf leaf : node.leaves) {
            if (!exportShowsLeaf(starScape, leaf)) continue;
            counts[0]++;
            if (ticks.body(scapeKey, leaf.source.path)) counts[1]++;
        }
        for (FolderNode subfolder : node.subfolders.values()) tally(starScape, subfolder, counts);
    }

    // 0 nothing ticked, 1 some, 2 all. drawTick wants the same three
    private static int level(int[] counts) {
        if (counts[0] == 0 || counts[1] == 0) return 0;
        return counts[1] == counts[0] ? 2 : 1;
    }

    protected int folderTick(StarScape starScape, FolderNode node) {
        int[] counts = new int[2];
        tally(starScape, node, counts);
        return level(counts);
    }

    protected int scapeTick(StarScape starScape, FolderNode root) {
        int[] counts = new int[2];
        tally(starScape, root, counts);
        if(diff(starScape).header() != null) {
            counts[0]++;
            if(ticks.header(UniverseWorkspace.key(starScape))) counts[1]++;
        }
        return level(counts);
    }

    protected int headerTick(StarScape starScape) {
        return ticks.header(UniverseWorkspace.key(starScape)) ? 2 : 0;
    }


    protected int bodyTick(StarScape starScape, Body treeBody){
        return ticks.body(UniverseWorkspace.key(starScape), treeBody.path) ? 2 : 0;
    }


    private void setAll(StarScape starScape, FolderNode node, boolean ticked) {
        String scapeKey = UniverseWorkspace.key(starScape);
        for (FolderLeaf leaf : node.leaves) {
            if (exportShowsLeaf(starScape, leaf)) ticks.body(scapeKey, leaf.source.path, ticked);
        }
        for(FolderNode subfolder : node.subfolders.values()) setAll(starScape, subfolder, ticked);
    }

    protected void toggleFolder(StarScape starScape, FolderNode node) {
        setAll(starScape, node, folderTick(starScape, node) != 2);
    }

    protected void toggleScape(StarScape starScape, FolderNode root) {
        boolean allOn=scapeTick(starScape, root) != 2;
        setAll(starScape, root, allOn);
        if(diff(starScape).header() != null) ticks.header(UniverseWorkspace.key(starScape), allOn);
    }


    protected void toggleHeader(StarScape starScape){
        String scapeKey = UniverseWorkspace.key(starScape);
        ticks.header(scapeKey, !ticks.header(scapeKey));
    }

    protected void toggleBody(StarScape starScape, Body treeBody) {
        String scapeKey = UniverseWorkspace.key(starScape);
        ticks.body(scapeKey, treeBody.path, !ticks.body(scapeKey, treeBody.path));
    }

    protected void drawTick(ImDrawList drawList, float rowX2, float rowY1, float rowY2, int tickState) {
        float tickX = rowX2 - TREE_ROW_PAD - TICK_SZ;
        float tickY = (rowY1 + rowY2 - TICK_SZ) * 0.5f;
        //System.out.printf("drawTick tickY %s%n", tickY);
        drawList.addRectFilled(tickX, tickY, tickX + TICK_SZ, tickY + TICK_SZ, tickState == 0 ? CosmosColors.bg(0.70f) : CosmosColors.dullBlueSteel(0.28f), 4f);
        drawList.addRect(tickX, tickY, tickX + TICK_SZ, tickY + TICK_SZ, CosmosColors.dullBlueSteel(tickState == 0 ? 0.45f : 0.95f), 4f, 0, 1.2f);
        if (tickState == 2){
            drawList.addLine(tickX + 3.5f, tickY + 8.5f, tickX + 6.5f, tickY + 11.5f, CosmosColors.text(1f), 1.8f);
            drawList.addLine(tickX + 6.5f, tickY + 11.5f, tickX + 12.5f, tickY + 4.5f, CosmosColors.text(1f), 1.8f);
        } else if(tickState == 1) {
            drawList.addLine(tickX + 4f, tickY+8f, tickX + 12f, tickY+8f, CosmosColors.text(1f), 1.8f);
        }
    }

    protected float exportBarHeight(){
        return objectPickHandler != null ? 0f : BAR_GAP + BAR_H + BAR_PAD;
    }


    protected void renderExportBar() {
        if (objectPickHandler != null) return;
        float width = ImGui.getContentRegionAvailX() - BAR_PAD * 2f;
        float barX = ImGui.getCursorScreenPosX() + BAR_PAD;
        float barY = ImGui.getCursorScreenPosY()+BAR_GAP;

        float half = Math.round((width - BAR_BTN_GAP) * 0.5f);
        if(!exporting) {
            if (pillButton("##exportStart", barX, barY, half, BAR_H, "export", "Export", true, false)) startExport();
            if(pillButton("##worldStart", barX + half + BAR_BTN_GAP, barY, width - half - BAR_BTN_GAP, BAR_H, "dimension", "World", true, false) && onWorld != null) onWorld.run();
            return;
        }

        int count = ticks.size();
        boolean canSave = !ticks.empty() || EditorWorldStore.any();
        boolean save = pillButton("##exportSave", barX, barY, half, BAR_H, "apply", count > 0 ? "Save (" + count + ")" : "Save", canSave, true);
        boolean cancel = pillButton("##exportCancel", barX + half + BAR_BTN_GAP, barY, width - half - BAR_BTN_GAP, BAR_H, "remove", "Cancel", true, false);
        //System.out.println("cancel " + cancel);

        if(save && onSave != null) onSave.run();
        if (cancel || !locked && ImGui.isKeyPressed(ImGuiKey.Escape) && !ImGui.getIO().getWantTextInput()) cancelExport();
    }
}
