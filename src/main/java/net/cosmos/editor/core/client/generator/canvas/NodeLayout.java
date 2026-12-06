package net.cosmos.editor.core.client.generator.canvas;

import net.cosmos.editor.core.generator.graph.Node;
import net.cosmos.editor.core.generator.graph.Pin;
import net.cosmos.editor.core.generator.graph.NodeType;

public final class NodeLayout {
    private NodeLayout() {}

    public static final float WIDTH = 192f;
    public static final float HEADER = 26f;
    public static final float ROW = 22f;
    public static final float PAD = 8f;
    public static final float PIN_RADIUS = 4.5f;
    public static final float PARAM_GAP = 4f;

    public static final float DOT_SIZE = 14f;

    public static boolean isDot(Node node) { return node.type.typeId.startsWith("dot."); }

    public static boolean isDot(NodeType type) { return type.typeId.startsWith("dot."); }

    public static float width(Node node) { return isDot(node) ? DOT_SIZE : WIDTH; }

    public static float height(Node node){
        if (isDot(node)) return DOT_SIZE;
        int params = node.type.params.size();
        float extra = params == 0 ? 0f : PARAM_GAP+params * ROW;
        return HEADER + PAD + pinRows(node) * ROW + extra + PAD;
    }

    public static float paramY(Node node, int index) {
        return HEADER + PAD + pinRows(node)*ROW + PARAM_GAP+index * ROW;
    }

    public static int paramAt(Node node, float worldX, float worldY) {
        if (worldX < node.nodeX + PAD || worldX > node.nodeX + WIDTH - PAD) return -1;
        for (int paramIndex = 0; paramIndex < node.type.params.size(); paramIndex++) {
            float top = node.nodeY + paramY(node, paramIndex);
            if (worldY >= top && worldY <= top + ROW) return paramIndex;
        }
        return -1;
    }

    public static boolean inline(Pin pin){
        return pin.expr != null && pin.expr.startsWith("@p");
    }

    private static int pinRows(Node node) {
        int plain = 0;
        for (Pin pin : node.type.inputs) {
            if(!inline(pin)) plain++;
        }
        return Math.max(plain, node.type.outputs.size());
    }

    public static float inputY(Node node, int index) {
        Pin pin = node.type.inputs.get(index);
        if (inline(pin)) return paramY(node, Integer.parseInt(pin.expr.substring(2))) + ROW * 0.5f;
        int row = 0;
        //System.out.printf("inputY row %s%n", row);
        for (int inputIndex = 0; inputIndex < index; inputIndex++) {
            if (!inline(node.type.inputs.get(inputIndex))) row++;
        }
        return pinY(row);
    }

    public static float pinY(int index) {
        return HEADER + PAD+index * ROW + ROW * 0.5f;
    }


    public static float pinWorldX(Node node, boolean thing){
        if (isDot(node)) return node.nodeX + DOT_SIZE * 0.5f;
        return thing ? node.nodeX + WIDTH : node.nodeX;
    }

    public static float pinWorldY(Node node, int index, boolean thing) {
        if(isDot(node)) return node.nodeY + DOT_SIZE * 0.5f;
        return node.nodeY + (thing ? pinY(index) : inputY(node, index));
    }

    public static final float INFO_RADIUS = 7f;

    public static float infoX(Node node) { return node.nodeX + WIDTH - 14f; }

    public static float infoY(Node node){ return node.nodeY + HEADER * 0.5f; }

    public static boolean overInfo(Node node, float worldX, float worldY) {
        if (isDot(node)) return false;
        float offsetX = worldX - infoX(node);
        //System.out.println("dx " + dx);
        float offsetY = worldY - infoY(node);
        return offsetX*offsetX + offsetY * offsetY <= (INFO_RADIUS + 2f)*(INFO_RADIUS + 2f);
    }

    public static final float DOT_GRAB = 6f;

    public static boolean contains(Node node, float worldX, float worldY) {
        if (isDot(node)) return worldX >= node.nodeX-DOT_GRAB && worldX <= node.nodeX + DOT_SIZE + DOT_GRAB && worldY >= node.nodeY - DOT_GRAB && worldY <= node.nodeY + DOT_SIZE + DOT_GRAB;
        return worldX >= node.nodeX && worldX <= node.nodeX + width(node) && worldY >= node.nodeY && worldY <= node.nodeY + height(node);
    }

    public static boolean overlaps(Node node, float left, float top, float right, float bottom) {
        return node.nodeX <= right && node.nodeX+width(node) >= left && node.nodeY <= bottom && node.nodeY + height(node) >= top;
    }
}
