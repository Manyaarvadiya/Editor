package net.cosmos.editor.core.client.widget.row;

import imgui.ImGui;
import net.cosmos.editor.core.client.widget.RowIds;
import org.joml.Vector3f;

// the x / y / z drag boxes shared by the vector rows
public final class XyzDragStrip {

    private XyzDragStrip() {}

    public static boolean draw(Vector3f dragVector, float componentWidth, float gap, String idPrefix, String idKey, float speed, float min, float max, String format) {
        return drawIds(dragVector, componentWidth, gap, RowIds.uid(idPrefix + "X_", idKey), RowIds.uid(idPrefix + "Y_", idKey), RowIds.uid(idPrefix + "Z_", idKey), speed, min, max, format);
    }

    // same thing but the id comes from an index, rings use this one
    public static boolean draw(Vector3f dragVector, float componentWidth, float gap, String idPrefix, int idIndex, float speed, float min, float max, String format) {
        return drawIds(dragVector, componentWidth, gap, RowIds.uid(idPrefix + "X_", idIndex), RowIds.uid(idPrefix + "Y_", idIndex), RowIds.uid(idPrefix + "Z_", idIndex), speed, min, max, format);
    }

    private static boolean drawIds(Vector3f dragVector, float componentWidth, float gap, String idX, String idY, String idZ, float speed, float min, float max, String format) {
        float[] xRef = { dragVector.x };
        float[] yRef = { dragVector.y };
        float[] zRef = { dragVector.z };
        boolean moved = false;
        ImGui.setNextItemWidth(componentWidth);
        if (ImGui.dragFloat(idX, xRef, speed, min, max, format)) { dragVector.x = xRef[0]; moved = true; }
        ImGui.sameLine(0f, gap);
        ImGui.setNextItemWidth(componentWidth);
        if (ImGui.dragFloat(idY, yRef, speed, min, max, format)) { dragVector.y = yRef[0]; moved = true; }
        ImGui.sameLine(0f, gap);
        ImGui.setNextItemWidth(componentWidth);
        if (ImGui.dragFloat(idZ, zRef, speed, min, max, format)) { dragVector.z = zRef[0]; moved = true; }
        return moved;
    }
}
