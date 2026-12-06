package net.cosmos.editor.core.client.generator.canvas;

import imgui.ImDrawList;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.generator.graph.Graph;
import net.cosmos.editor.core.generator.graph.Node;
import net.cosmos.editor.core.generator.graph.Section;

public final class SectionView {
    private static final float[][] TINTS = {
            { 0.35f, 0.55f, 0.95f }, { 0.95f, 0.65f, 0.25f }, { 0.90f, 0.35f, 0.40f }, { 0.35f, 0.80f, 0.50f },
            { 0.75f, 0.45f, 0.90f }, { 0.30f, 0.80f, 0.85f }, { 0.90f, 0.85f, 0.30f }, { 0.85f, 0.55f, 0.70f } };
    private static final float PAD = Section.PAD;
    private static final float LABEL = Section.LABEL;

    private SectionView() {}

    public static float[] tintColor(Section section) {
        return section.color == null ? TINTS[Math.floorMod(section.tint, TINTS.length)] : section.color;
    }

    private static float[] bounds(Section section){
        float[] extent = { Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE };
        for (Node node : section.members) {
            if (NodeLayout.isDot(node)) continue;
            extent[0] = Math.min(extent[0], node.nodeX);
            extent[1] = Math.min(extent[1], node.nodeY);
            extent[2] = Math.max(extent[2], node.nodeX + NodeLayout.width(node));
            extent[3] = Math.max(extent[3], node.nodeY + NodeLayout.height(node));
        }
        boolean bare = extent[0] == Float.MAX_VALUE;
        for (Node node : section.members) {
            if (!NodeLayout.isDot(node)) continue;
            float size = NodeLayout.DOT_SIZE;
            extent[0] = Math.min(extent[0], bare ? node.nodeX : node.nodeX + PAD - 1f);
            extent[1] = Math.min(extent[1], bare ? node.nodeY : node.nodeY + PAD - 1f);
            extent[2] = Math.max(extent[2], bare ? node.nodeX + size : node.nodeX + size-PAD + 1f);
            extent[3] = Math.max(extent[3], bare ? node.nodeY + size : node.nodeY + size - PAD + 1f);
        }
        return extent;
    }

    public static Section labelAt(Graph graph, float worldX, float worldY) {
        for (Section section : graph.sections()){
            if (section.members.isEmpty()) continue;
            float[] extent = bounds(section);
            if (worldX >= extent[0] - PAD && worldX <= extent[2] + PAD && worldY >= extent[1] - PAD - LABEL && worldY <= extent[1] - PAD) return section;
        }
        return null;
    }

    public static void draw(ImDrawList drawList, Graph graph, float originX, float originY, float zoom, Section picked){
        for (Section section : graph.sections()){
            float[] extent = bounds(section);
            float[] tint = tintColor(section);
            float left = originX + (extent[0] - PAD)*zoom;
            // System.out.println("left: " + left);
            float top = originY + (extent[1] - PAD-LABEL) * zoom;
            float right = originX + (extent[2] + PAD) * zoom;
            float bottom = originY+(extent[3] + PAD)*zoom;
            float cornerRounding=10f * zoom;
            boolean isPicked = section == picked;
            drawList.addRectFilled(left, top, right, bottom, CosmosColors.u32(tint[0], tint[1], tint[2], isPicked ? 0.12f : 0.075f), cornerRounding);
            drawList.addRect(left, top, right, bottom, CosmosColors.u32(tint[0], tint[1], tint[2], isPicked ? 0.9f : 0.35f), cornerRounding, 0, isPicked ? 2f : 1f);
            if (zoom >= 0.3f) {
                float size = Math.round(imgui.ImGui.getFontSize() * Math.max(zoom, 0.6f));
                NodeView.crisp(drawList, size, left + 10f * zoom, top + (LABEL * zoom - size) * 0.5f + 3f * zoom, CosmosColors.u32(tint[0], tint[1], tint[2], 0.95f), NodeView.fit(section.name, right - left - 20f * zoom, zoom));
            }
        }
    }
}
