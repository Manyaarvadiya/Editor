package net.cosmos.editor.core.client.shell;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiMouseCursor;
import imgui.flag.ImGuiStyleVar;
import imgui.type.ImBoolean;
import net.cosmos.editor.core.assets.AssetTreeModel;
import net.soul.shade.impl.client.editor.ToggleCursorKey;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.widget.BlendMath;
import net.cosmos.editor.core.client.widget.SlidingTabUnderline;
import net.cosmos.editor.core.client.tree.FolderTree;
import net.cosmos.editor.core.client.shell.export.ExportSaveWindow;
import net.cosmos.editor.core.client.shell.export.WorldWindow;
import net.cosmos.editor.core.client.theme.EditorScale;
import java.util.function.Consumer;

abstract class WindowChrome {
    protected final ImBoolean isOpen = new ImBoolean(false);
    protected float panelWidth = 420f;
    private final float minWidth = 340f;
    private float maxWidth = 720f;
    private boolean isResizing = false;
    private final float resizeGripW = 8f;
    private float lastScrW = 0f;
    private float lastScrH = 0f;
    private float lastScale = 1f;
    private static final float GALAXY_SIZE = 260f;
    private static final float CLOSE_ICON_SZ = 14f;
    private static final float CLOSE_BTN_SZ=27f;
    private static final float HOVER_GROW_PX=0f;
    protected static final float TAB_BAR_H=28f;
    private static final float TAB_ICON_SZ = 14f;
    private static final float TAB_ICON_GAP = 6f;
    private static final float TAB_LEFT = 4f;
    private static final float TAB_UNDERLINE_W = 2f;
    private static final float TAB_ROUNDING = 5f;
    private SlidingTabUnderline tabUnderline = new SlidingTabUnderline();
    private float lastTabsKey = -1f;
    private static final float HOVER_ANIM_SPEED = 9f;
    private float closeHoverProgress = 0f;
    private float minimiseHoverProgress = 0f;
    protected boolean minimised = false;
    protected boolean toggleMinimise = false;


    public enum ViewMode { CUSTOM, FOLDER }

    protected ViewMode viewMode = ViewMode.FOLDER;
    protected FolderTree folderTree;
    protected ExportSaveWindow exportWindow;
    protected WorldWindow worldWindow;

    public enum AssetsSubView { TREE, VIEWER }

    protected AssetsSubView assetsSubView = AssetsSubView.TREE;
    protected boolean secondaryTabsShown = false;

    protected enum ActiveViewer { IMAGE, SHARD }

    protected ActiveViewer activeViewer = ActiveViewer.IMAGE;
    protected Consumer<String> pickTarget = null;
    protected AssetTreeModel.AssetKind pickKind = null;
    protected float pickBlinkPhase = 0f;
    protected Consumer<String> objectPickTarget = null;

    public void cancelObjectPickMode(){
        objectPickTarget = null;
        folderTree.setObjectPick(null, null);
        folderTree.setSystemPick(null, null);
    }

    public void cancelAssetPickMode() {
        pickTarget = null;
        pickKind = null;
    }

    public void close() { isOpen.set(false); cancelAssetPickMode(); cancelObjectPickMode(); folderTree.cancelExport(); exportWindow.close(); worldWindow.close(); }


    public boolean isOpen() { return isOpen.get(); }

    protected void renderGalaxyWatermark(){
        String iconName = (viewMode == ViewMode.CUSTOM) ? "texture" : "galaxy";
        int watermarkTex = CosmosTextureLoader.getIcon(iconName);
        float[] watermarkTexUv = CosmosTextureLoader.uv(iconName);
        if (watermarkTex == -1) return;

        float winW = ImGui.getWindowWidth();
        float winH = ImGui.getWindowHeight();
        float windowCenterX = ImGui.getWindowPosX() + winW * 0.5f;
        float windowCenterY = ImGui.getWindowPosY() + winH*0.5f;

        int tint = CosmosColors.u32(CosmosColors.PANEL_R, CosmosColors.PANEL_G, CosmosColors.PANEL_B, 0.35f);
        ImGui.getWindowDrawList().addImage(watermarkTex,
                windowCenterX - GALAXY_SIZE * 0.5f, windowCenterY - GALAXY_SIZE * 0.5f,
                windowCenterX + GALAXY_SIZE * 0.5f, windowCenterY + GALAXY_SIZE * 0.5f,
                watermarkTexUv[0], watermarkTexUv[1], watermarkTexUv[2], watermarkTexUv[3], tint);
    }

    protected void renderHeader(float deltaS){
        float startX = ImGui.getCursorPosX();
        float startY = ImGui.getCursorPosY();
        float fullW=ImGui.getContentRegionAvailX();

        float btnY = startY + (EditorScale.px(TAB_BAR_H) - 1f - EditorScale.px(CLOSE_BTN_SZ)) * 0.5f;
        float closeX = startX + fullW - EditorScale.px(CLOSE_BTN_SZ) - 6f;
        float minX = closeX-EditorScale.px(CLOSE_BTN_SZ) - 2f;
        renderViewToggleBar(deltaS, minX - startX - 2f);
        renderMinimiseButton(minX, btnY, deltaS);
        renderCloseButton(closeX, btnY, deltaS);

        ImGui.setCursorPos(startX, startY + EditorScale.px(TAB_BAR_H));
    }

    private void renderViewToggleBar(float deltaS, float tabsW){
        float startX = ImGui.getCursorPosX();
        float startY = ImGui.getCursorPosY();
        float fullW = ImGui.getContentRegionAvailX();
        float tabsAreaW = tabsW - TAB_LEFT;
        boolean viewerShown = secondaryTabsShown;
        int active = viewMode == ViewMode.FOLDER ? 0 : (viewerShown && assetsSubView == AssetsSubView.VIEWER ? 2 : 1);
        String viewerIcon = (activeViewer == ActiveViewer.SHARD) ? "model" : "view";
        String[] icons = { "galaxy", "texture", viewerIcon };
        String[] labels = { "Universe", "Assets", "Viewer" };
        int count = viewerShown ? 3 : 2;

        float[] tabX = new float[count];
        float[] tabW = new float[count];
        for (int tabIndex = 0; tabIndex < count; tabIndex++){
            tabW[tabIndex] = tabsAreaW / count;
            tabX[tabIndex] = TAB_LEFT + tabW[tabIndex]*tabIndex;
        }

        float absX1 = ImGui.getWindowPosX()+startX;
        float absY1 = ImGui.getWindowPosY() + startY - ImGui.getScrollY();
        float absY2 = absY1+EditorScale.px(TAB_BAR_H);
        var drawList = ImGui.getWindowDrawList();
        float blink = (pickTarget != null || objectPickTarget != null || folderTree.isExporting()) ? pickBlinkStrength() : 0f;
        int blinker = pickTarget != null ? 1 : 0;
        float targetX=absX1+tabX[active];
        float targetW = tabW[active];

        float tabsKey = tabsAreaW + count * 10000f;
        if (tabUnderline.neverPlaced() || tabsKey != lastTabsKey || isResizing){
            tabUnderline.jumpTo(targetX, targetW);
        }else{
            tabUnderline.slideTo(targetX, targetW, 20f, deltaS);
        }


        lastTabsKey = tabsKey;
        drawList.addLine(absX1, absY2 - 0.5f, absX1 + fullW, absY2-0.5f, CosmosColors.accent(0.55f), 1f);

        boolean[] clicked = new boolean[count];
        for(int tabIndex = 0; tabIndex < count; tabIndex++) {
            ImGui.setCursorPos(startX + tabX[tabIndex], startY);
            clicked[tabIndex] = invisButtonClicked("##viewTab" + tabIndex, tabW[tabIndex], EditorScale.px(TAB_BAR_H) - 1f);
            boolean hovered = ImGui.isItemHovered();

            float tabLeft = absX1 + tabX[tabIndex];
            float tabRight = tabLeft + tabW[tabIndex];
            if (tabIndex == blinker && blink > 0f) {
                drawList.addRectFilled(tabLeft + 1f, absY1 + 3f, tabRight - 1f, absY2 - 3f, CosmosColors.dullBlueSteel(0.30f * blink), TAB_ROUNDING);
            } else if(hovered && tabIndex != active){
                drawList.addRectFilled(tabLeft + 1f, absY1 + 3f, tabRight - 1f, absY2-3f, CosmosColors.text(0.06f), TAB_ROUNDING);
            }
            int tint = (tabIndex == active) ? CosmosColors.text(1f) : (hovered ? CosmosColors.text(0.85f) : CosmosColors.secondary(1f));
            int iconTex = CosmosTextureLoader.getIcon(icons[tabIndex]);
            float[] iconUv = CosmosTextureLoader.uv(icons[tabIndex]);
            float iconTop = absY1 + (EditorScale.px(TAB_BAR_H) - 1f - EditorScale.px(TAB_ICON_SZ)) * 0.5f;
            // System.out.println("iy: " + iy);
            float blockW = EditorScale.px(TAB_ICON_SZ) + TAB_ICON_GAP + ImGui.calcTextSize(labels[tabIndex]).x;
            float labelBlockX = tabLeft + Math.max(2f, (tabW[tabIndex] - blockW) * 0.5f);
            if(iconTex != -1) {
                drawList.addImage(iconTex, labelBlockX, iconTop, labelBlockX + EditorScale.px(TAB_ICON_SZ), iconTop + EditorScale.px(TAB_ICON_SZ), iconUv[0], iconUv[1], iconUv[2], iconUv[3], tint);
            }
            float textY = absY1 + (EditorScale.px(TAB_BAR_H) - 1f - ImGui.getFontSize()) * 0.5f;
            drawList.addText(labelBlockX+EditorScale.px(TAB_ICON_SZ) + TAB_ICON_GAP, textY, tint, labels[tabIndex]);
        }

        drawList.addRectFilled(tabUnderline.left() + 4f, absY2 - TAB_UNDERLINE_W, tabUnderline.left() + tabUnderline.width() - 4f, absY2,
                CosmosColors.dullBlueSteel(1f), TAB_UNDERLINE_W*0.5f);

        for(int tabIndex = 0; tabIndex < count; tabIndex++){
            if (clicked[tabIndex] && minimised) toggleMinimise = true;
        }
        if (clicked[0]){
            viewMode = ViewMode.FOLDER;
            if (pickTarget != null) cancelAssetPickMode();
        }
        if(clicked[1]) {
            cancelObjectPickMode();
            viewMode = ViewMode.CUSTOM;
            assetsSubView = AssetsSubView.TREE;
        }
        if (viewerShown && clicked[2]) {
            cancelObjectPickMode();
            viewMode=ViewMode.CUSTOM;
            assetsSubView = AssetsSubView.VIEWER;
            if(pickTarget != null) cancelAssetPickMode();
        }

        ImGui.setCursorPos(startX, startY + EditorScale.px(TAB_BAR_H));
    }

    // sine blink between 0.15 and 1.0, the banner never fully vanishs
    private float pickBlinkStrength(){
        return 0.15f + 0.85f*(0.5f + 0.5f*(float) Math.sin(pickBlinkPhase));
    }


    private void renderMinimiseButton(float restBaseX, float restBaseY, float deltaS) {
        float restAbsX1 = ImGui.getWindowPosX()+restBaseX;
        float restAbsY1 = ImGui.getWindowPosY()+restBaseY - ImGui.getScrollY();
        boolean hov = ImGui.isMouseHoveringRect(restAbsX1, restAbsY1,
                restAbsX1+EditorScale.px(CLOSE_BTN_SZ), restAbsY1 + EditorScale.px(CLOSE_BTN_SZ));

        minimiseHoverProgress = advanceHoverProgress(minimiseHoverProgress, hov, deltaS);
        float eased = BlendMath.smoothstep(minimiseHoverProgress);
        float size = EditorScale.px(CLOSE_BTN_SZ) + HOVER_GROW_PX * eased;
        float buttonX = restBaseX - (size - EditorScale.px(CLOSE_BTN_SZ)) * 0.5f;
        float buttonY = restBaseY - (size - EditorScale.px(CLOSE_BTN_SZ))*0.5f;

        ImGui.setCursorPos(buttonX, buttonY);
        ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.32f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.50f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 5f);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 0f, 0f);

        float screenX = ImGui.getCursorScreenPosX();
        float screenY = ImGui.getCursorScreenPosY();
        boolean clicked = ImGui.button("##minimiseStarScapesWindow", size, size);
        int iconTex = CosmosTextureLoader.getIcon(minimised ? "restore" : "minimise");
        float[] texUv = CosmosTextureLoader.uv(minimised ? "restore" : "minimise");
        if (iconTex != -1){
            int tint = lerpColor(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B,
                    CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B,
                    eased, 1.0f);
            float iconInset = (size - EditorScale.px(CLOSE_ICON_SZ)) * 0.5f;
            ImGui.getWindowDrawList().addImage(iconTex,
                    screenX + iconInset, screenY+iconInset,
                    screenX + iconInset + EditorScale.px(CLOSE_ICON_SZ), screenY + iconInset + EditorScale.px(CLOSE_ICON_SZ),
                    texUv[0], texUv[1], texUv[2], texUv[3], tint);
        }
        if(clicked) toggleMinimise = true;

        ImGui.popStyleVar(2);
        ImGui.popStyleColor(3);
    }


    private void renderCloseButton(float restBaseX, float restBaseY, float deltaS){
        float restAbsX1 = ImGui.getWindowPosX() + restBaseX;
        float restAbsY1 = ImGui.getWindowPosY()+restBaseY - ImGui.getScrollY();
        boolean hov = ImGui.isMouseHoveringRect(restAbsX1, restAbsY1,
                restAbsX1 + EditorScale.px(CLOSE_BTN_SZ), restAbsY1 + EditorScale.px(CLOSE_BTN_SZ));
        closeHoverProgress = advanceHoverProgress(closeHoverProgress, hov, deltaS);
        float eased = BlendMath.smoothstep(closeHoverProgress);
        float size = EditorScale.px(CLOSE_BTN_SZ) + HOVER_GROW_PX * eased;
        float buttonX = restBaseX - (size - EditorScale.px(CLOSE_BTN_SZ)) * 0.5f;
        float buttonY = restBaseY - (size - EditorScale.px(CLOSE_BTN_SZ))*0.5f;
        ImGui.setCursorPos(buttonX, buttonY);

        ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0.90f, 0.32f, 0.34f, 0.30f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0.90f, 0.32f, 0.34f, 0.50f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 5f);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 0f, 0f);

        float closeScreenX = ImGui.getCursorScreenPosX();
        float closeScreenY = ImGui.getCursorScreenPosY();
        boolean closeClicked=ImGui.button("##closeStarScapesWindow", size, size);

        int closeTex = CosmosTextureLoader.getIcon("remove");
        float[] closeTexUv = CosmosTextureLoader.uv("remove");
        if (closeTex != -1) {
            int closeTint = lerpColor(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B,
                    0.95f, 0.42f, 0.44f,
                    eased, 1.0f);
            float iconInset = (size - EditorScale.px(CLOSE_ICON_SZ))*0.5f;
            ImGui.getWindowDrawList().addImage(closeTex,
                    closeScreenX + iconInset, closeScreenY + iconInset,
                    closeScreenX + iconInset + EditorScale.px(CLOSE_ICON_SZ), closeScreenY + iconInset + EditorScale.px(CLOSE_ICON_SZ),
                    closeTexUv[0], closeTexUv[1], closeTexUv[2], closeTexUv[3], closeTint);
        }

        if(closeClicked) close();
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(3);
    }

    protected void handleScreenResize(float screenWidth, float screenHt) {
        float scale = EditorScale.factor();
        //System.out.printf("handleScreenResize scale %s%n", scale);
        // the saved width is in scaled pixels, so a scale change has to carry it over or the panel snaps back to tiny
        if(scale != lastScale){
            panelWidth = panelWidth / lastScale * scale;
            lastScale = scale;
            lastScrW = -1f;
        }
        if (screenWidth != lastScrW || screenHt != lastScrH){
            lastScrW = screenWidth;
            lastScrH = screenHt;
            panelWidth = clampPanelWidth(panelWidth, screenWidth);
        }
    }


    private boolean gripHovered(float mouseX, float windowX) {
        float mouseY = ImGui.getMousePosY();
        float windowY = ImGui.getWindowPosY();
        return mouseX >= windowX && mouseX <= windowX + resizeGripW
                && mouseY >= windowY && mouseY <= windowY+ImGui.getWindowHeight();
    }

    protected void drawResizeSeam(){
        float windowX=ImGui.getWindowPosX();
        float windowY = ImGui.getWindowPosY();
        //System.out.println("y " + y);
        float height = ImGui.getWindowHeight();
        boolean active = isResizing || (ToggleCursorKey.isCursorToggled() && gripHovered(ImGui.getMousePosX(), windowX));
        var drawList = ImGui.getForegroundDrawList();
        drawList.addRectFilled(windowX, windowY, windowX + 2f, windowY + height, active ? CosmosColors.text(0.85f) : CosmosColors.secondary(0.40f));
        float gripH = Math.min(26f, Math.max(8f, height-8f));
        float headerCenterY = windowY+height * 0.5f;
        drawList.addRectFilled(windowX + 3f, headerCenterY - gripH * 0.5f, windowX + 5f, headerCenterY + gripH * 0.5f,
                active ? CosmosColors.text(0.85f) : CosmosColors.secondary(0.55f), 1f);
    }

    private float clampPanelWidth(float wanted, float screenWidth){
        float lowest = Math.min(EditorScale.px(minWidth), screenWidth);
        return Math.max(lowest, Math.min(wanted, Math.min(EditorScale.px(maxWidth), screenWidth)));
    }

    protected void handleResize(float screenWidth){
        float mouseX = ImGui.getMousePosX();
        float windowX = ImGui.getWindowPosX();

        if (!isResizing){
            if (gripHovered(mouseX, windowX)){
                ImGui.setMouseCursor(ImGuiMouseCursor.ResizeEW);
                if(ImGui.isMouseDown(0)) isResizing = true;
            }
        } else {
            ImGui.setMouseCursor(ImGuiMouseCursor.ResizeEW);
            if (ImGui.isMouseDown(0)) {
                float newW = screenWidth - mouseX;
                panelWidth = clampPanelWidth(newW, screenWidth);
            }else {
                isResizing = false;
            }
        }
    }

    protected boolean invisButtonClicked(String widgetId, float width, float height) {
        ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0f, 0f, 0f, 0f);
        boolean clicked = ImGui.button(widgetId, width, height);
        ImGui.popStyleColor(3);
        return clicked;
    }

    private static float advanceHoverProgress(float current, boolean hov, float deltaS) {
        float target = hov ? 1f : 0f;
        float step=HOVER_ANIM_SPEED*deltaS;
        if (current < target) return Math.min(target, current + step);
        if(current > target) return Math.max(target, current - step);
        return current;
    }

    // not gamma correct, looks fine on the dark theme so whatever
    private static int lerpColor(float fromRed, float fromGreen, float fromBlue, float toRed, float toGreen, float toBlue, float mixAmt, float alpha){
        mixAmt = Math.max(0f, Math.min(1f, mixAmt));
        float mr = fromRed+(toRed - fromRed) * mixAmt;
        float mg = fromGreen+(toGreen-fromGreen) * mixAmt;
        float mb = fromBlue + (toBlue - fromBlue) * mixAmt;
        return CosmosColors.u32(mr, mg, mb, alpha);
    }
}
