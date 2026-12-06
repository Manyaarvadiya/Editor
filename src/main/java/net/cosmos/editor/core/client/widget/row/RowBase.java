package net.cosmos.editor.core.client.widget.row;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import org.joml.Vector3f;
import java.util.HashMap;
import java.util.Map;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.EditorScale;
import net.cosmos.editor.core.client.widget.ModelPreview;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;

public abstract class RowBase {

    protected final float valueColX;
    protected final UniverseWorkspace workspace;
    protected final ModelPreview preview;
    protected boolean previewHovered = false;
    protected static float rowPad() { return EditorScale.px(6f); }
    protected final Map<String, Boolean> sectionExpanded = new HashMap<>();
    protected interface RowValue { void render(float valueX, float availW); }
    protected interface IntConsumer { void accept(int newValue); }

    protected RowBase(float valueColX, String previewId, UniverseWorkspace workspace) {
        this.valueColX = valueColX;
        this.workspace = workspace;
        this.preview = previewId == null ? null : new ModelPreview(previewId, workspace);
    }

    public boolean isPreviewHovered(){ return previewHovered; }

    protected void modelPreview(Body body, StarScape system) {
        float width = Math.max(120f, ImGui.getContentRegionAvailX() - rowPad() * 2f);
        ImGui.setCursorPosX(ImGui.getCursorPosX()+rowPad());
        preview.render(body, system, width, 220f);
        previewHovered = preview.hovered();
        ImGui.dummy(0f, 4f);
    }

    protected abstract void fireApplied();

    protected boolean isExpanded(String sectionKey) { return sectionExpanded.getOrDefault(sectionKey, true); }

    protected void renumberSkyExpandState(int remainingCount) {
        Map<String, Boolean> rebuilt = new HashMap<>();
        // System.out.println("renumberSkyExpandState rebuilt: " + rebuilt.size());
        for (Map.Entry<String, Boolean> sectionEntry : sectionExpanded.entrySet()) {
            if (!sectionEntry.getKey().startsWith("sec_sky_entry_") && !sectionEntry.getKey().startsWith("sec_sky_orbit_")){
                rebuilt.put(sectionEntry.getKey(), sectionEntry.getValue());
            }
        }
        sectionExpanded.clear();
        sectionExpanded.putAll(rebuilt);
    }

    protected static boolean changed(float[] editedValues, Vector3f curVec) {
        return editedValues[0] != curVec.x || editedValues[1] != curVec.y || editedValues[2] != curVec.z;
    }

    public void themedFrameColors() {
        ImGui.pushStyleColor(ImGuiCol.FrameBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.92f);
        ImGui.pushStyleColor(ImGuiCol.FrameBgHovered, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.98f);
        ImGui.pushStyleColor(ImGuiCol.FrameBgActive, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 1.00f);
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.45f);
        ImGui.pushStyleColor(ImGuiCol.CheckMark, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 6f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 1.1f);
    }

    public void popThemedFrameColors() {
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(6);
    }
}
