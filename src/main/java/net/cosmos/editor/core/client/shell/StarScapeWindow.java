package net.cosmos.editor.core.client.shell;

import com.mojang.blaze3d.platform.Window;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import net.cosmos.editor.EditorMod;
import net.cosmos.editor.api.Editor;
import net.cosmos.editor.core.assets.AssetTreeModel;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.StarScape;
import net.minecraft.client.Minecraft;
import net.soul.shade.impl.client.editor.ToggleCursorKey;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.asset.AssetTree;
import net.cosmos.editor.core.client.tree.FolderTree;
import net.cosmos.editor.core.client.asset.ImageViewer;
import net.cosmos.editor.core.client.asset.ShardViewer;
import net.cosmos.editor.core.client.shell.export.ExportSaveWindow;
import net.cosmos.editor.core.client.shell.export.WorldWindow;
import net.cosmos.editor.core.client.theme.EditorScale;
import imgui.flag.ImGuiHoveredFlags;
import imgui.flag.ImGuiKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public class StarScapeWindow extends WindowChrome {
    private static StarScapeWindow INSTANCE;
    private static final float CONTENT_PAD = 14f;
    private int settleFrames = 0;
    private long lastFrameNanos = 0L;
    private final UniverseWorkspace workspace;
    private String notice;
    private long noticeUntil;
    private final AssetTree assetTree = new AssetTree();
    private final ImageViewer imageViewer = new ImageViewer();
    private final ShardViewer shardViewer = new ShardViewer();
    private final EditorPages pages;
    private ViewMode pickReturnViewMode = ViewMode.FOLDER;
    private AssetsSubView pickReturnSubView = AssetsSubView.TREE;
    private static final float PICK_BLINK_SPEED = 6f;
    private boolean objectPickClearable=false;
    private boolean objectPickSystem = false;

    public void enterObjectPickMode(StarScape scope, String excludePath, boolean clearable, Consumer<String> target) {
        enterObjectPickMode(scope, excludePath, clearable, false, target);
    }

    public void enterObjectPickMode(StarScape scope, String excludePath, boolean clearable, boolean systemPickable, Consumer<String> target) {
        cancelAssetPickMode();
        objectPickTarget = target;
        objectPickClearable = clearable;
        objectPickSystem = systemPickable && scope != null;
        pickBlinkPhase=0f;
        viewMode = ViewMode.FOLDER;
        folderTree.setObjectPick(
                (body, candidate) -> (scope == null || Objects.equals(candidate.folderKey, scope.folderKey))
                        && !(excludePath != null && excludePath.equals(body.path)),
                body -> {
                    Consumer<String> pickTarget = objectPickTarget;
                    cancelObjectPickMode();
                    if (pickTarget != null) pickTarget.accept(body.path);
                });
        if (objectPickSystem){
            folderTree.setSystemPick(
                    candidate -> Objects.equals(candidate.folderKey, scope.folderKey),
                    candidate -> {
                        Consumer<String> pickTarget = objectPickTarget;
                        cancelObjectPickMode();
                        if (pickTarget != null) pickTarget.accept(candidate.key());
                    });
        }
    }

    private void renderObjectPickBanner(){
        float width = ImGui.getContentRegionAvailX();
        float height = 26f;
        float bannerX = ImGui.getCursorScreenPosX();
        float bannerY = ImGui.getCursorScreenPosY();
        //System.out.printf("renderObjectPickBanner bannerY %s%n", bannerY);
        ImGui.dummy(width, height);
        var drawList = ImGui.getWindowDrawList();
        drawList.addRectFilled(bannerX, bannerY, bannerX + width, bannerY + height, CosmosColors.text(0.05f));
        drawList.addLine(bannerX, bannerY + height - 0.5f, bannerX + width, bannerY + height - 0.5f, CosmosColors.accent(0.55f), 1f);
        drawList.addText(bannerX+10f, bannerY + (height - ImGui.getFontSize()) * 0.5f, CosmosColors.text(1f), objectPickSystem ? "Double click an object or the system" : "Double click an object");

        float bannerRight = bannerX + width - 10f;
        String[] labels = objectPickClearable ? new String[] { "Cancel", "Clear" } : new String[] { "Cancel" };
        boolean cancel = false;
        boolean clear = false;
        for (int labelIndex = 0; labelIndex < labels.length; labelIndex++) {
            float labelWidth = ImGui.calcTextSize(labels[labelIndex]).x;
            bannerRight -= labelWidth;
            ImGui.setCursorScreenPos(bannerRight - 4f, bannerY);
            boolean clicked = invisButtonClicked("##objectPick" + labels[labelIndex], labelWidth + 8f, height);
            boolean hovered = ImGui.isItemHovered();
            drawList.addText(bannerRight, bannerY + (height - ImGui.getFontSize())*0.5f, hovered ? CosmosColors.text(1f) : CosmosColors.secondary(1f), labels[labelIndex]);
            if (clicked) { if (labelIndex == 0) cancel = true; else clear = true; }
            bannerRight -= 14f;
        }
        ImGui.setCursorScreenPos(bannerX, bannerY + height);
        if (clear){
            Consumer<String> pickTarget = objectPickTarget;
            cancelObjectPickMode();
            if (pickTarget != null) pickTarget.accept(null);
        } else if(cancel || ImGui.isKeyPressed(ImGuiKey.Escape)) {
            cancelObjectPickMode();
        }
    }

    public void enterAssetPickMode(AssetTreeModel.AssetKind kind, Consumer<String> target){
        if (pickTarget == null) {
            pickReturnViewMode = viewMode;
            pickReturnSubView = assetsSubView;
        }
        pickTarget = target;
        pickKind = kind;
        pickBlinkPhase = 0f;
        viewMode = ViewMode.CUSTOM;
        assetsSubView = AssetsSubView.TREE;
    }

    public void viewAssetInPlace(String namespaceAndPath) {
        viewAssetInPlace(namespaceAndPath, AssetTreeModel.AssetKind.IMAGE);
    }

    public void viewAssetInPlace(String namespaceAndPath, AssetTreeModel.AssetKind kind){
        if (namespaceAndPath == null || namespaceAndPath.isBlank()) return;


        if (kind == AssetTreeModel.AssetKind.SHARD) {
            shardViewer.setPath(namespaceAndPath);
            activeViewer = ActiveViewer.SHARD;
            viewMode = ViewMode.CUSTOM;
            assetsSubView = AssetsSubView.VIEWER;
            secondaryTabsShown = true;
            return;
        }
        if(kind != AssetTreeModel.AssetKind.IMAGE) return;
        int colon = namespaceAndPath.indexOf(':');
        String namespace = colon >= 0 ? namespaceAndPath.substring(0, colon) : "cosmos";
        String path = colon >= 0 ? namespaceAndPath.substring(colon + 1) : namespaceAndPath;
        int imageTexture = CosmosTextureLoader.loadPreviewTexture(namespace, path, "StarScapeWindow.imageViewer");
        if(imageTexture == -1) return;
        imageViewer.setImage(imageTexture, namespaceAndPath);
        activeViewer = ActiveViewer.IMAGE;
        viewMode = ViewMode.CUSTOM;
        assetsSubView = AssetsSubView.VIEWER;
        secondaryTabsShown = true;
    }

    public StarScapeWindow(UniverseWorkspace workspace) {
        INSTANCE = this;
        this.workspace = workspace;
        this.folderTree = new FolderTree(workspace);
        this.exportWindow = new ExportSaveWindow(workspace, folderTree);
        this.worldWindow = new WorldWindow(workspace);
        this.pages = new EditorPages(workspace);

        assetTree.setOnNotice(workspace::notice);

        assetTree.setOnLeafOpened((leaf, tex) -> {
            if (pickTarget != null) {
                if (pickKind != null && leaf.kind != pickKind) return;
                Consumer<String> target = pickTarget;
                pickTarget = null;
                pickKind = null;
                target.accept(leaf.locationString());
                viewMode = pickReturnViewMode;
                assetsSubView = pickReturnSubView;
                return;
            }
            if(leaf.kind == AssetTreeModel.AssetKind.IMAGE) {
                if(tex == null || tex == -1) return;
                imageViewer.setImage(tex, leaf.locationString());
                activeViewer=ActiveViewer.IMAGE;
            }else if (leaf.kind == AssetTreeModel.AssetKind.SHARD) {
                shardViewer.setPath(leaf.locationString());
                activeViewer = ActiveViewer.SHARD;
            } else {
                return;
            }
            assetsSubView = AssetsSubView.VIEWER;
            secondaryTabsShown = true;
        });
        folderTree.setOnEditStarScape(pages.starScape::open);
        folderTree.setOnExportSave(exportWindow::open);
        folderTree.setOnWorld(worldWindow::open);
        folderTree.setOnEditStar(pages.star::open);
        folderTree.setOnEditBlackhole(pages.blackhole::open);
        folderTree.setOnEditPlanet(pages.planet::open);
        pages.starScape.setOnApplied(() -> workspace.live().apply());
        pages.starScape.setOnRename(folderTree::renameStarScape);
    }

    public static StarScapeWindow getInstance() {
        return INSTANCE;
    }

    public void open() { isOpen.set(true); minimised = false; }

    public void render() {
        if (!isOpen.get()) return;

        if (toggleMinimise){
            toggleMinimise = false;
            minimised = !minimised;
            settleFrames = 2;
        }

        Window gameWindow = Minecraft.getInstance().getWindow();
        float screenWidth = gameWindow.getScreenWidth();
        //System.out.println("render screenWidth " + screenWidth);
        float screenHeight = gameWindow.getScreenHeight();

        long nowNanos = System.nanoTime();
        float deltaS = (lastFrameNanos == 0L) ? 0f : (nowNanos - lastFrameNanos) / 1_000_000_000f;
        lastFrameNanos = nowNanos;
        // long pauses (alt tab, world load) shuold not jump the blink phase
        deltaS = Math.min(deltaS, 0.1f);

        handleScreenResize(screenWidth, screenHeight);

        if(pickTarget != null || objectPickTarget != null || folderTree.isExporting()) pickBlinkPhase += deltaS*PICK_BLINK_SPEED;

        ImGui.setNextWindowPos(screenWidth - panelWidth, 0);
        ImGui.setNextWindowSize(panelWidth, minimised ? EditorScale.px(TAB_BAR_H) : screenHeight);
        ImGui.setNextWindowCollapsed(false, ImGuiCond.Always);

        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0f, 0f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 0f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 1f);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 0f, 8f);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.94f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.ACCENT_R, CosmosColors.ACCENT_G, CosmosColors.ACCENT_B, 0.60f);


        int flags = ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoResize
                | ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoBringToFrontOnFocus;
        if(pages.previewHovered()) flags |= ImGuiWindowFlags.NoScrollWithMouse;
        if (minimised || settleFrames > 0) flags |= ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse;
        if (settleFrames > 0) settleFrames--;

        ImGui.begin("##StarScapeWindow", isOpen, flags);
        if (ToggleCursorKey.isCursorToggled()) handleResize(screenWidth);
        drawResizeSeam();

        guard("watermark and undo keys", () -> {
            if (!minimised) renderGalaxyWatermark();
            handleUndoKeys();
        });

        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, EditorScale.px(CONTENT_PAD), EditorScale.px(CONTENT_PAD));
        float dt=deltaS;
        guard("header", () -> renderHeader(dt));


        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 0f, 0f);
        if(!minimised && viewMode == ViewMode.FOLDER) {
            pages.closeLost();
            Editor<?> page = pages.current();
            try {
                if(objectPickTarget != null) {
                    renderObjectPickBanner();
                    renderFolderViewWithToolbar();
                } else if (page != null){
                    page.render();
                } else {
                    renderFolderViewWithToolbar();
                }
            } catch (Exception | LinkageError ex){
                EditorMod.LOGGER.error("editor panel failed, closing it", ex);
                pages.closeAll();
            }
        } else if (!minimised) {
            guard("assets view", () -> renderAssetsView(dt));
        }
        ImGui.popStyleVar();
        ImGui.popStyleVar();

        ImGui.end();
        ImGui.popStyleColor(2);
        ImGui.popStyleVar(4);
        exportWindow.render();
        worldWindow.render();
        guard("notice", this::renderNotice);
    }

    public void reloaded() {
        imageViewer.setImage(-1, null);
        shardViewer.setPath(null);
        pages.reloaded();
    }

    // viewers get cleared too, they still hold ids from the old world
    public void worldChanged() {
        imageViewer.setImage(-1, null);
        shardViewer.setPath(null);
        pages.worldChanged();
    }


    private void renderNotice(){
        long now = System.currentTimeMillis();
        for(String noticeText : workspace.takeNotices()){
            notice = noticeText;
            noticeUntil = now + 6000L;
        }
        if (notice == null || now > noticeUntil || minimised) return;


        Window mc = Minecraft.getInstance().getWindow();
        List<String> lines = wrapNotice(notice, panelWidth - EditorScale.px(CONTENT_PAD)*2f - 20f);
        float lineH = ImGui.getFontSize() + 2f;
        float widestLine = 0f;
        for (String line : lines) widestLine = Math.max(widestLine, ImGui.calcTextSize(line).x);
        float width = widestLine + 20f;
        float height=lines.size()*lineH + 10f;
        boolean bar = viewMode == ViewMode.FOLDER && objectPickTarget == null && pages.current() == null;
        float rowX = mc.getScreenWidth() - panelWidth + (panelWidth - width) * 0.5f;
        float rowY = mc.getScreenHeight() - EditorScale.px(CONTENT_PAD) - (bar ? 44f : 0f) - 10f-height;
        var foregroundList = ImGui.getForegroundDrawList();
        foregroundList.addRectFilled(rowX, rowY, rowX + width, rowY + height, CosmosColors.u32(CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.95f), 6f);
        foregroundList.addRect(rowX, rowY, rowX + width, rowY + height, CosmosColors.u32(0.95f, 0.65f, 0.25f, 0.9f), 6f, 0, 1.5f);
        for (int lineNo = 0; lineNo < lines.size(); lineNo++) {
            foregroundList.addText(rowX + 10f, rowY + 5f + lineNo * lineH, CosmosColors.u32(0.9f, 0.9f, 0.9f, 1f), lines.get(lineNo));
        }
    }

    private List<String> wrapNotice(String text, float maxW){
        List<String> dude = new ArrayList<>();
        //System.out.println("dude " + dude.size());
        StringBuilder line = new StringBuilder();
        for(String word : text.split(" ")) {
            String candidateLine = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && ImGui.calcTextSize(candidateLine).x > maxW) {
                dude.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidateLine);
            }
        }
        if (line.length() > 0) dude.add(line.toString());
        return dude;
    }

    // one bad frame should not take the whole gui down with it
    // one broken panel should not kill the whole window. LinkageError is in there on purpose, natives love throwing it
    private void guard(String what, Runnable action){
        try {
            action.run();
        } catch (Exception | LinkageError t){
            EditorMod.LOGGER.error(what + " failed", t);
        }
    }

    private void handleUndoKeys(){
        if (!ImGui.isWindowHovered(ImGuiHoveredFlags.RootAndChildWindows)) return;
        if (ImGui.getIO().getWantTextInput() || !ImGui.getIO().getKeyCtrl()) return;
        boolean undo = ImGui.isKeyPressed(ImGuiKey.Z) && !ImGui.getIO().getKeyShift();
        // System.out.println("handleUndoKeys undo=" + undo);
        // ctrl y or ctrl shift z, both work
        boolean redo = ImGui.isKeyPressed(ImGuiKey.Y)
                || ImGui.isKeyPressed(ImGuiKey.Z) && ImGui.getIO().getKeyShift();
        if (undo && workspace.history().undo() != null || redo && workspace.history().redo() != null) {
            workspace.live().edited();
        }
    }

    private void renderAssetsView(float deltaS) {
        if (assetsSubView == AssetsSubView.VIEWER){
            renderAssetsViewerContent();
        } else{
            renderAssetsTreeContent();
        }
    }

    private void renderAssetsTreeContent(){
        beginTreeHost("##AssetsViewChild");
        assetTree.render();
        endTreeHost();
    }

    private void beginTreeHost(String hostId) {
        float availH=ImGui.getContentRegionAvailY();
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0f, 0f, 0f, 0f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 6f, 5f);
        ImGui.beginChild(hostId, 0f, availH, false, ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse);
    }

    private void endTreeHost() {
        ImGui.endChild();
        ImGui.popStyleVar();
        ImGui.popStyleColor();
    }

    private void renderAssetsViewerContent() {
        float availH = ImGui.getContentRegionAvailY();
        //System.out.println("renderAssetsViewerContent availH " + availH);
        ImGui.beginChild("##AssetsViewerChild", 0f, availH, false, ImGuiWindowFlags.None);
        if (activeViewer == ActiveViewer.SHARD){
            shardViewer.render();
        } else {
            imageViewer.render();
        }
        ImGui.endChild();
    }

    private void renderFolderViewWithToolbar() {
        beginTreeHost("##FolderViewChild");
        folderTree.render();
        endTreeHost();
    }

    public void shutdown(){}
}
