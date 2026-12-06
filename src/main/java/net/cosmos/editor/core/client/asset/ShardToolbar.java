package net.cosmos.editor.core.client.asset;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import net.cosmos.editor.core.client.asset.ShardViewer.ViewMode;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.soul.shade.impl.client.editor.guizmo.ImguiGizmoScreen;
import org.joml.Matrix4f;

// toolbar of the shard viewer: view mode tabs, cull toggle, reset button and scale slider.
// owns the three things the user can poke from it, the viewer only reads them
class ShardToolbar {
    private static final ViewMode DEFAULT_MODE = ViewMode.LIGHTING;

    private static final float SCALE_MIN = 0.1f;
    private static final float SCALE_MAX = 20f;
    private static final float SCALE_DEFAULT = 1f;

    static final float TOOLBAR_H = 30f;
    private static final float TAB_ICON_SZ=16f;
    private static final float TAB_GAP = 4f;
    private static final float TAB_ROUNDING = 5f;

    ViewMode viewMode = DEFAULT_MODE;
    boolean enableCull = true;
    float scale = SCALE_DEFAULT;

    private final ImguiGizmoScreen gizmoScreen;

    ShardToolbar(ImguiGizmoScreen gizmoScreen) {
        this.gizmoScreen = gizmoScreen;
    }

    void restoreDefaults() {
        viewMode = DEFAULT_MODE;
        enableCull = true;
        resetTransform();
    }

    void render(float availW){
        ImGui.pushStyleColor(ImGuiCol.ChildBg, CosmosColors.PANEL_R, CosmosColors.PANEL_G, CosmosColors.PANEL_B, 0.55f);
        ImGui.beginChild("##ShardViewerToolbar", availW, TOOLBAR_H, false,
                ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse);
        float toolbarY = (TOOLBAR_H - (TAB_ICON_SZ + 10f)) * 0.5f;
        ImGui.setCursorPos(6f, toolbarY);

        ViewMode[] modes = ViewMode.values();
        for (int modeIndex = 0; modeIndex < modes.length; modeIndex++){
            if (modeIndex > 0) ImGui.sameLine(0f, TAB_GAP);
            renderViewModeTab(modes[modeIndex]);
        }
        ImGui.sameLine(0f, TAB_GAP * 3f);
        renderToolbarSeparator();

        if (viewMode != ViewMode.WIREFRAME) {
            ImGui.sameLine(0f, TAB_GAP * 3f);
            renderCullToggle();
        }

        float resetBtnSz = TAB_ICON_SZ + 10f;
        float sliderIconW = 26f + 6f;
        float sliderWidthMin = 40f;

        ImGui.sameLine(0f, TAB_GAP * 3f);
        float sliderStartX = ImGui.getCursorPosX();
        float resetBtnX = availW - resetBtnSz - 8f;
        float sliderAvailW = resetBtnX - TAB_GAP * 3f - sliderStartX - sliderIconW;
        float sliderWidth = Math.max(sliderWidthMin, sliderAvailW);

        renderScaleSlider(sliderWidth);
        ImGui.sameLine(0f, 0f);
        ImGui.setCursorPosX(resetBtnX);
        renderResetButton(resetBtnSz);
        ImGui.endChild();
        ImGui.popStyleColor();
    }

    private void renderToolbarSeparator(){
        float height = TAB_ICON_SZ + 6f;
        float separatorX = ImGui.getCursorScreenPosX();
        float barTop = ImGui.getCursorScreenPosY() - (height - (TAB_ICON_SZ + 10f)) * 0.5f;
        var drawList = ImGui.getWindowDrawList();
        drawList.addLine(separatorX, barTop, separatorX, barTop + height, CosmosColors.muted(0.55f), 1f);
        ImGui.dummy(1f, TAB_ICON_SZ + 10f);
    }

    private void renderResetButton(float buttonSize) {
        float startX = ImGui.getCursorScreenPosX();
        float startY = ImGui.getCursorScreenPosY();

        ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.35f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, TAB_ROUNDING);
        boolean clicked=ImGui.button("##shardViewerReset", buttonSize, buttonSize);
        boolean hovered = ImGui.isItemHovered();

        int iconTex = CosmosTextureLoader.getIcon("reset");
        float[] iconTexUv = CosmosTextureLoader.uv("reset");
        if (iconTex != -1) {
            int tint = hovered
                    ? CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f)
                    : CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
            float inset = 5f;
            ImGui.getWindowDrawList().addImage(iconTex,
                    startX + inset, startY + inset,
                    startX + buttonSize - inset, startY + buttonSize-inset,
                    iconTexUv[0], iconTexUv[1], iconTexUv[2], iconTexUv[3], tint);
        }

        if(hovered) ImGui.setTooltip("Reset Rotation & Scale");
        ImGui.popStyleVar();
        ImGui.popStyleColor(3);
        if (clicked) resetTransform();
    }

    private void resetTransform(){
        scale = SCALE_DEFAULT;
        gizmoScreen.setModelMatrix(new Matrix4f().identity());
        gizmoScreen.getCamera().reset();
    }

    private void renderViewModeTab(ViewMode mode) {
        boolean active = (viewMode == mode);
        float width = TAB_ICON_SZ+10f;
        //System.out.printf("renderViewModeTab width %s%n", width);
        float height = TAB_ICON_SZ + 10f;

        float startX=ImGui.getCursorScreenPosX();
        float startY = ImGui.getCursorScreenPosY();

        if (active) {
            ImGui.pushStyleColor(ImGuiCol.Button, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.65f);
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.80f);
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.90f);
        } else {
            ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.35f);
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
        }
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, TAB_ROUNDING);

        boolean clicked=ImGui.button("##shardViewMode_" + mode.name(), width, height);
        boolean hovered = ImGui.isItemHovered();

        int iconTex = CosmosTextureLoader.getIcon(mode.iconName);
        float[] iconTexUv=CosmosTextureLoader.uv(mode.iconName);
        if (iconTex != -1){
            int tint = active
                    ? CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f)
                    : (hovered
                    ? CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f)
                    : CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f));
            float inset = 5f;
            ImGui.getWindowDrawList().addImage(iconTex,
                    startX + inset, startY + inset,
                    startX+width - inset, startY + height - inset,
                    iconTexUv[0], iconTexUv[1], iconTexUv[2], iconTexUv[3], tint);
        }

        if (hovered) ImGui.setTooltip(mode.label);

        ImGui.popStyleVar();
        ImGui.popStyleColor(3);

        if (clicked) viewMode = mode;
    }


    private void renderCullToggle() {
        float buttonSize = TAB_ICON_SZ+10f;
        float startX = ImGui.getCursorScreenPosX();
        float startY = ImGui.getCursorScreenPosY();
        //System.out.println("renderCullToggle startY " + startY);

        if (enableCull) {
            ImGui.pushStyleColor(ImGuiCol.Button, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.75f);
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.85f);
        } else {
            ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.35f);
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
        }
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, TAB_ROUNDING);
        boolean clicked=ImGui.button("##shardCullToggle", buttonSize, buttonSize);
        boolean hovered = ImGui.isItemHovered();

        int iconTex = CosmosTextureLoader.getIcon("cull");
        float[] iconTexUv = CosmosTextureLoader.uv("cull");
        if (iconTex != -1){
            int tint=enableCull
                    ? CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f)
                    : (hovered
                    ? CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f)
                    : CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f));
            float inset = 5f;
            ImGui.getWindowDrawList().addImage(iconTex,
                    startX + inset, startY + inset,
                    startX + buttonSize - inset, startY+buttonSize-inset,
                    iconTexUv[0], iconTexUv[1], iconTexUv[2], iconTexUv[3], tint);
        }

        if(hovered) ImGui.setTooltip("Backface Culling");

        ImGui.popStyleVar();
        ImGui.popStyleColor(3);

        if (clicked) enableCull = !enableCull;
    }

    private void renderScaleSlider(float sliderWidth) {
        float iconSz = 26f;

        float rowY = (TOOLBAR_H - (TAB_ICON_SZ + 10f)) * 0.5f;
        float iconY = rowY + ((TAB_ICON_SZ + 10f) - iconSz)*0.5f;
        ImGui.setCursorPosY(iconY);

        float startX = ImGui.getCursorScreenPosX();
        float startY = ImGui.getCursorScreenPosY();
        int iconTex = CosmosTextureLoader.getIcon("scale");
        float[] iconTexUv = CosmosTextureLoader.uv("scale");
        if(iconTex != -1){
            int tint = CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
            float inset = (iconSz - TAB_ICON_SZ) * 0.5f;
            ImGui.getWindowDrawList().addImage(iconTex,
                    startX + inset, startY + inset,
                    startX + iconSz - inset, startY + iconSz - inset,
                    iconTexUv[0], iconTexUv[1], iconTexUv[2], iconTexUv[3], tint);
        }
        ImGui.dummy(iconSz, iconSz);
        ImGui.sameLine(0f, 6f);

        float frameH = ImGui.getFrameHeight();
        ImGui.setCursorPosY(rowY + ((TAB_ICON_SZ + 10f) - frameH) * 0.5f);
        ImGui.pushStyleColor(ImGuiCol.FrameBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.85f);
        ImGui.pushStyleColor(ImGuiCol.FrameBgHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.35f);
        ImGui.pushStyleColor(ImGuiCol.FrameBgActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
        ImGui.pushStyleColor(ImGuiCol.SliderGrab, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.95f);
        ImGui.pushStyleColor(ImGuiCol.SliderGrabActive, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 4f);
        ImGui.setNextItemWidth(sliderWidth);
        float[] scaleBuf = { scale };
        if (ImGui.sliderFloat("##shardScale", scaleBuf, SCALE_MIN, SCALE_MAX, "%.1fx")){
            scale = Math.max(SCALE_MIN, Math.min(SCALE_MAX, scaleBuf[0]));
        }

        ImGui.popStyleVar();
        ImGui.popStyleColor(6);
    }
}
