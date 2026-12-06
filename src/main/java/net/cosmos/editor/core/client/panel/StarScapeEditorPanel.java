package net.cosmos.editor.core.client.panel;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImInt;
import imgui.type.ImString;
import net.cosmos.editor.api.EditContext;
import net.cosmos.editor.api.Editor;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.convert.StarScapeIO;
import net.distant.cosmos.api.universe.data.Defaults;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.sky.Skybox;
import org.joml.Vector3f;

import java.util.Arrays;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.widget.JsonEditorPanel;
import net.cosmos.editor.core.client.widget.PanelStyle;
import net.cosmos.editor.core.client.widget.RowIds;
import net.cosmos.editor.core.client.widget.TitleBar;
import net.cosmos.editor.core.client.widget.row.RowPanel;
import net.cosmos.editor.core.client.theme.EditorScale;
import java.util.function.BiConsumer;

public class StarScapeEditorPanel extends RowPanel implements Editor<StarScape> {
    private static final float VALUE_COL_X = 150f;

    private static final int SEED_MAX = 99_999_999;


    private StarScape target;
    private final TitleBar<StarScape> title;

    public StarScapeEditorPanel(UniverseWorkspace workspace) {
        super(VALUE_COL_X, null, workspace);
        this.title = new TitleBar<>(this, jsonEditor, "starscape", "ssEditor", name -> {
            if (target == null) return;
            if(onRename != null) onRename.accept(target, name);
            else target.name = name;
        }, () -> loadDraftFrom(target));
    }

    @Override
    protected void fireApplied() {}

    private final ImString draftDimensionId = new ImString(128);
    private float[] draftGravity = { 1f };
    private float[] draftLightColor = { 1f, 1f, 1f };

    private Skybox.Type draftSkyboxType = Skybox.Type.GEN;
    private Skybox.Shape draftSkyboxShape = Skybox.Shape.CLASSIC;
    private ImInt draftSeed = new ImInt();
    private final float[] draftDistance = { Defaults.SKYBOX_DISTANCE };

    private float[] draftCoreColor = { 1.0f, 0.98f, 0.9f };
    private float[] draftMiddleColor = { 0.74f, 0.65f, 0.8f };
    private float[] draftEdgeColor = { 0.25f, 0.35f, 0.6f };
    private final float[] draftQuasarColor = { 0.557f, 0.5f, 0.6f };
    private ImString draftTexturePath = new ImString(256);
    private final float[] draftTextureRotation = { 0f, 0f, 0f };

    private static final float[] DEFAULT_CORE = { 1.0f, 0.98f, 0.9f };
    private static final float[] DEFAULT_MIDDLE = { 0.74f, 0.65f, 0.8f };
    private static final float[] DEFAULT_EDGE = { 0.25f, 0.35f, 0.6f };
    private static final float[] DEFAULT_QUASAR = { Defaults.SKYBOX_QUASAR_COLOR.x, Defaults.SKYBOX_QUASAR_COLOR.y, Defaults.SKYBOX_QUASAR_COLOR.z };
    private static final float[] DEFAULT_LIGHT = { Defaults.LIGHT_COLOR.x, Defaults.LIGHT_COLOR.y, Defaults.LIGHT_COLOR.z };

    private Runnable onApplied;
    private Runnable onBack;

    private BiConsumer<StarScape, String> onRename;

    public void setOnApplied(Runnable onApplied) { this.onApplied = onApplied; }
    public void setOnBack(Runnable onBack){ this.onBack = onBack; }
    public void setOnRename(BiConsumer<StarScape, String> onRename) { this.onRename = onRename; }

    private JsonEditorPanel<StarScape> jsonEditor = new JsonEditorPanel<>(
            StarScapeIO::write,
            (scape, json) -> {
                StarScape updated = StarScapeIO.read(json);
                scape.name = updated.name;
                scape.dimensionId = updated.dimensionId;
                scape.dimensionGravity = updated.dimensionGravity;
                scape.skybox = updated.skybox;
                scape.lightColor = updated.lightColor;
            });

    public boolean isOpen(){ return target != null; }
    public StarScape getTarget(){ return target; }

    private String originalDimensionId;
    private float originalGravity;
    private final float[] originalLightColor = new float[3];
    private Skybox.Type originalSkyboxType;
    private Skybox.Shape originalSkyboxShape;
    private int originalSeed;
    private float originalDistance;
    private final float[] originalCoreColor = new float[3];
    private final float[] originalMiddleColor = new float[3];
    private final float[] originalEdgeColor = new float[3];
    private float[] originalQuasarColor = new float[3];
    private String originalTexturePath;
    private float[] originalTextureRotation = new float[3];

    // draft buffers and the json snapshot are taken here, close just forgets the target
    public void open(StarScape starScape) {
        this.target = starScape;
        title.reset();
        loadDraftFrom(starScape);
        captureOriginal();
        jsonEditor.captureSnapshot(starScape);
    }

    public void close(){ this.target = null; title.reset(); }

    private void loadDraftFrom(StarScape starScape) {
        draftDimensionId.set(starScape.dimensionId != null ? starScape.dimensionId : "");
        draftGravity[0] = starScape.dimensionGravity;
        copyArr(starScape.lightColor, draftLightColor, DEFAULT_LIGHT);

        Skybox sky = starScape.skybox;
        if (sky == null) {
            draftSkyboxType = Skybox.Type.GEN;
            draftSkyboxShape = Skybox.Shape.CLASSIC;
            draftSeed.set(0);
            draftDistance[0] = Defaults.SKYBOX_DISTANCE;
            draftTexturePath.set("");
            Arrays.fill(draftTextureRotation, 0f);
            resetColorsToDefault();
            return;
        }

        draftSkyboxType = sky.type != null ? sky.type : Skybox.Type.GEN;
        draftSkyboxShape = sky.shape != null ? sky.shape : Skybox.Shape.CLASSIC;
        draftSeed.set((int) Math.max(0L, Math.min(sky.seed, SEED_MAX)));
        draftDistance[0] = sky.distance;
        copyArr(sky.coreColor, draftCoreColor, DEFAULT_CORE);
        copyArr(sky.middleColor, draftMiddleColor, DEFAULT_MIDDLE);
        copyArr(sky.edgeColor, draftEdgeColor, DEFAULT_EDGE);
        copyArr(sky.quasarColor, draftQuasarColor, DEFAULT_QUASAR);
        draftTexturePath.set(sky.texturePath != null ? sky.texturePath : "");
        copyArr(sky.textureRotation, draftTextureRotation, new float[3]);
    }

    private void captureOriginal(){
        originalDimensionId = draftDimensionId.get();
        originalGravity = draftGravity[0];
        System.arraycopy(draftLightColor, 0, originalLightColor, 0, 3);

        originalSkyboxType = draftSkyboxType;
        originalSkyboxShape = draftSkyboxShape;
        originalSeed = draftSeed.get();
        originalDistance = draftDistance[0];
        System.arraycopy(draftCoreColor, 0, originalCoreColor, 0, 3);
        System.arraycopy(draftMiddleColor, 0, originalMiddleColor, 0, 3);
        System.arraycopy(draftEdgeColor, 0, originalEdgeColor, 0, 3);
        System.arraycopy(draftQuasarColor, 0, originalQuasarColor, 0, 3);
        originalTexturePath = draftTexturePath.get();
        System.arraycopy(draftTextureRotation, 0, originalTextureRotation, 0, 3);
    }

    private void resetDimensionSection(){
        draftDimensionId.set(originalDimensionId);
        draftGravity[0] = originalGravity;
        System.arraycopy(originalLightColor, 0, draftLightColor, 0, 3);
    }

    private void resetSkyboxSection(){
        draftSkyboxType = originalSkyboxType;
        draftSkyboxShape = originalSkyboxShape;
        draftSeed.set(originalSeed);
        draftDistance[0] = originalDistance;
        System.arraycopy(originalCoreColor, 0, draftCoreColor, 0, 3);
        System.arraycopy(originalMiddleColor, 0, draftMiddleColor, 0, 3);
        System.arraycopy(originalEdgeColor, 0, draftEdgeColor, 0, 3);
        System.arraycopy(originalQuasarColor, 0, draftQuasarColor, 0, 3);
        draftTexturePath.set(originalTexturePath);
        System.arraycopy(originalTextureRotation, 0, draftTextureRotation, 0, 3);
    }

    private void resetAll() {
        resetDimensionSection();
        resetSkyboxSection();
    }

    private void resetColorsToDefault() {
        System.arraycopy(DEFAULT_CORE, 0, draftCoreColor, 0, 3);
        System.arraycopy(DEFAULT_MIDDLE, 0, draftMiddleColor, 0, 3);
        System.arraycopy(DEFAULT_EDGE, 0, draftEdgeColor, 0, 3);
        System.arraycopy(DEFAULT_QUASAR, 0, draftQuasarColor, 0, 3);
    }

    // src is null on old scapes, then the fallback goes in
    private static void copyArr(Vector3f src, float[] dst, float[] fallback) {
        if (src == null){ System.arraycopy(fallback, 0, dst, 0, 3); return; }
        dst[0] = src.x; dst[1] = src.y; dst[2] = src.z;
    }

    private void commit(String label){
        EditContext editContext = new EditContext(workspace, target, null);
        editContext.commit(label);
        editContext.flush();
    }

    // skybox is rebuilt from zero evry time, only the fields of the current type survive
    private void applyChanges() {
        if(target == null) return;

        target.dimensionId = draftDimensionId.get().isEmpty() ? null : draftDimensionId.get();
        target.dimensionGravity = draftGravity[0];
        target.lightColor = new Vector3f(draftLightColor[0], draftLightColor[1], draftLightColor[2]);

        Skybox sky = new Skybox();
        sky.type = draftSkyboxType;
        sky.shape = draftSkyboxShape;
        sky.seed = draftSeed.get();
        if (draftSkyboxType == Skybox.Type.PRE){
            sky.coreColor = new Vector3f(draftCoreColor[0], draftCoreColor[1], draftCoreColor[2]);
            sky.middleColor = new Vector3f(draftMiddleColor[0], draftMiddleColor[1], draftMiddleColor[2]);
            sky.edgeColor = new Vector3f(draftEdgeColor[0], draftEdgeColor[1], draftEdgeColor[2]);
            if(draftSkyboxShape == Skybox.Shape.QUASAR){
                sky.quasarColor=new Vector3f(draftQuasarColor[0], draftQuasarColor[1], draftQuasarColor[2]);
            } else {
                sky.distance = draftDistance[0];
            }
        } else if(draftSkyboxType == Skybox.Type.TEXTURE){
            sky.texturePath = draftTexturePath.get().isEmpty() ? null : draftTexturePath.get();
            sky.textureRotation = new Vector3f(draftTextureRotation[0], draftTextureRotation[1], draftTextureRotation[2]);
            sky.distance = draftDistance[0];
        }else{
            sky.distance = draftDistance[0];
        }

        target.skybox = sky;
        commit("starscape");
        if(onApplied != null) onApplied.run();
    }

    public void render() {
        Arrays.fill(sectionBoxTop, BOX_NONE);
        if(target == null) return;

        float availH = ImGui.getContentRegionAvailY();

        PanelStyle.pushChild(3f, 8f);

        ImGui.beginChild("##StarScapeEditorPanel", 0f, availH, true, ImGuiWindowFlags.None);
        ImGui.indent(5f);

        boolean bailed = title.render(target, target.name, onBack);

        if (!bailed){
            ImGui.dummy(0f, 2f);

            if(title.jsonOn()) {
                jsonEditor.render(target, () -> {
                    loadDraftFrom(target);
                    commit("starscape json");
                    if(onApplied != null) onApplied.run();
                });
                ImGui.endChild();
                PanelStyle.popChild();
                return;
            }
            boolean isPre = (draftSkyboxType == Skybox.Type.PRE);
            boolean isTexture = (draftSkyboxType == Skybox.Type.TEXTURE);
            boolean isQuasar = (draftSkyboxShape == Skybox.Shape.QUASAR);
            // System.out.println("render isQuasar=" + isQuasar);

            dimensionSection();

            skyboxSection(isPre, isTexture, isQuasar);

            ImGui.dummy(0f, 6f);
            renderApplyRow();
        }

        closeSectionBox();
        ImGui.endChild();
        ImGui.popStyleVar(3);
        ImGui.popStyleColor(6);
    }

    private void dimensionSection() {
        if (sectionHeader("sec_dimension", "dimension", "Dimension", this::resetDimensionSection)){
            dimensionIdRow("id", "ID", draftDimensionId, pickedDimensionId -> draftDimensionId.set(pickedDimensionId != null ? pickedDimensionId : ""), draftDimensionId::get);
            sliderRow("distance", "Gravity", draftGravity, 0f, 4f, "%.2f");
            colorRow("light", "Light", draftLightColor);
        }
    }

    private void skyboxSection(boolean isPre, boolean isTexture, boolean isQuasar) {
        if (sectionHeader("sec_skybox", "skybox", "Skybox", this::resetSkyboxSection)){
            segmentRow("type", "Type",
                    new String[]{ "generate", "predefined", "texture" },
                    new String[]{ "GEN", "PRE", "TEXTURE" },
                    draftSkyboxType.ordinal(),
                    pickedIndex -> draftSkyboxType = Skybox.Type.values()[pickedIndex]);
            if(isTexture){
                textRow("texture", "Path", draftTexturePath);
                vecRow("rotation", "Rotation", draftTextureRotation);
            } else {
                segmentRow("class", "Class",
                        new String[]{ "classic", "twist", "quasar" },
                        new String[]{ "CLASSIC", "TWISTED", "QUASAR" },
                        draftSkyboxShape.ordinal(),
                        pickedIndex -> draftSkyboxShape = Skybox.Shape.values()[pickedIndex]);
                seedRow("Seed", draftSeed);
            }
            if(isPre && !isQuasar) sliderRow("distance", "Distance", draftDistance, 0f, 5f, "%.3f");
            if (isPre) {
                colorRow("color", "Core", draftCoreColor);
                colorRow("color", "Middle", draftMiddleColor);
                colorRow("color", "Edge", draftEdgeColor);
                if (isQuasar) colorRow("color", "Quasar", draftQuasarColor);
            }
        }
    }

    private boolean sectionHeader(String key, String iconName, String label){
        return sectionHeader(key, iconName, label, null);
    }

    private void textRow(String iconName, String label, ImString textBuf) {
        fieldRow(iconName, label, (valueX, availW) -> themedInput(RowIds.uid("##ssEditor_", label), textBuf, availW, false));
    }

    private void vecRow(String iconName, String label, float[] vecValues) {
        fieldRow(iconName, label, (valueX, availW) -> {
            float compW = (availW - VEC_COMP_GAP * 2f) / 3f;
            //System.out.printf("vecRow compW %s%n", compW);
            themedFrameColors();
            for (int component = 0; component < 3; component++) {
                if(component > 0) ImGui.sameLine(0f, VEC_COMP_GAP);
                float[] componentRef = { vecValues[component] };
                ImGui.setNextItemWidth(compW);
                if (ImGui.dragFloat("##ssEditorVec" + component + "_" + label, componentRef, 0.1f, -360f, 360f, "%.1f")) vecValues[component] = componentRef[0];
            }
            popThemedFrameColors();
        });
    }

    private void seedRow(String label, ImInt seedBox){
        fieldRow("seed", label, (valueX, availW) -> {
            ImGui.setNextItemWidth(availW);
            themedFrameColors();
            if(ImGui.inputInt("##ssEditorSeed", seedBox)) {
                if (seedBox.get() < 0) seedBox.set(0);
                if (seedBox.get() > SEED_MAX) seedBox.set(SEED_MAX);
            }
            popThemedFrameColors();
        });
    }
    private interface IntConsumer { void accept(int newValue); }

    private void themedInput(String widgetId, ImString inputBuffer, float width, boolean transparent) {
        if (transparent) {
            ImGui.pushStyleColor(ImGuiCol.FrameBg, 0f, 0f, 0f, 0f);
            ImGui.pushStyleColor(ImGuiCol.FrameBgHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.16f);
            ImGui.pushStyleColor(ImGuiCol.FrameBgActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.22f);
            ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 1.0f);
            ImGui.pushStyleColor(ImGuiCol.Border, 0f, 0f, 0f, 0f);
            ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 5f);
            ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 0f);
            ImGui.setWindowFontScale(1.15f);
            ImGui.setNextItemWidth(width);
            ImGui.inputText(widgetId, inputBuffer);
            ImGui.setWindowFontScale(1.0f);
            ImGui.popStyleVar(2);
            ImGui.popStyleColor(5);
        } else{
            themedFrameColors();
            ImGui.setNextItemWidth(width);
            ImGui.inputText(widgetId, inputBuffer);
            popThemedFrameColors();
        }
    }


    private void renderApplyRow() {
        float startX = ImGui.getCursorScreenPosX();
        float startY = ImGui.getCursorScreenPosY();
        float fullW = ImGui.getContentRegionAvailX();
        float btnH = rowHeight() + 2f;
        float resetX = startX+contentX();
        float resetW = rowHeight() + EditorScale.px(2f);
        // System.out.println("resetW: " + resetW);
        float applyX=resetX+resetW + gap();
        float applyW = fullW-contentX() - resetW - gap();

        var drawList = ImGui.getWindowDrawList();

        ImGui.setCursorScreenPos(resetX, startY);
        ImGui.pushStyleColor(ImGuiCol.Button, CosmosColors.PANEL_R, CosmosColors.PANEL_G, CosmosColors.PANEL_B, 0.65f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.45f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.65f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.75f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 6f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 1.3f);

        boolean resetClicked = ImGui.button("##ssEditorResetAll", resetW, btnH);
        if (ImGui.isItemHovered()) ImGui.setTooltip("Reset all");
        int resetTex = CosmosTextureLoader.getIcon("reset");
        float[] resetUv = CosmosTextureLoader.uv("reset");
        if (resetTex != -1){
            float iconSz = iconSize() - EditorScale.px(4f);
            float iconLeft = resetX + (resetW-iconSz) * 0.5f;
            float iconTop = startY + (btnH - iconSz) * 0.5f;
            drawList.addImage(resetTex, iconLeft, iconTop, iconLeft + iconSz, iconTop + iconSz,
                    resetUv[0], resetUv[1], resetUv[2], resetUv[3], CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f));
        }

        ImGui.popStyleVar(2);
        ImGui.popStyleColor(4);

        if (resetClicked) resetAll();

        ImGui.setCursorScreenPos(applyX, startY);
        ImGui.pushStyleColor(ImGuiCol.Button, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.75f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.95f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.90f);
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 6f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 1.3f);

        float cursorX = ImGui.getCursorScreenPosX();
        float cursorY = ImGui.getCursorScreenPosY();
        boolean clicked = ImGui.button("##ssEditorApply", applyW, btnH);

        int applyTex = CosmosTextureLoader.getIcon("apply");
        float[] applyUv = CosmosTextureLoader.uv("apply");
        String label = "Apply";
        float labelW = ImGui.calcTextSize(label).x;
        float iconSz = iconSize() - EditorScale.px(4f);
        float blockW = (applyTex != -1 ? iconSz + gap() : 0f) + labelW;
        float blockX = cursorX + (applyW - blockW) * 0.5f;
        float centerY = cursorY + btnH*0.5f;
        if (applyTex != -1){
            float applyTop = centerY - iconSz * 0.5f;
            drawList.addImage(applyTex, blockX, applyTop, blockX + iconSz, applyTop + iconSz,
                    applyUv[0], applyUv[1], applyUv[2], applyUv[3], CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f));
            blockX += iconSz + gap();
        }
        float textY = centerY - ImGui.getFontSize() * 0.5f;
        drawList.addText(blockX, textY, CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f), label);

        if (clicked) applyChanges();
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(5);
    }
}
