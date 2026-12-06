package net.cosmos.editor.core.client.generator.canvas;

import imgui.ImDrawList;
import imgui.ImGui;
import imgui.flag.ImDrawFlags;
import java.util.Locale;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.generator.graph.Node;
import net.cosmos.editor.core.generator.graph.ParamSpec;
import net.cosmos.editor.core.generator.graph.Pin;
import net.cosmos.editor.core.generator.graph.PinType;

public final class NodeView {
    private static final float ICON = 14f;

    private NodeView(){}

    public static void crisp(ImDrawList drawList, float size, float textX, float textY, int color, String text) {
        drawList.addText(ImGui.getFont(), (int) size, Math.round(textX), Math.round(textY), color, text);
    }

    public static String fit(String text, float maxW, float zoom) {
        if (maxW <= 0f) return "";
        if (ImGui.calcTextSize(text).x * zoom <= maxW) return text;
        String trimmed = text;
        while(trimmed.length() > 1 && ImGui.calcTextSize(trimmed + "..").x * zoom > maxW) trimmed = trimmed.substring(0, trimmed.length() - 1);
        return trimmed + "..";
    }

    public static int pinColor(PinType type) {
        return switch(type) {
            case FLOAT -> CosmosColors.u32(0.45f, 0.78f, 0.95f, 1f);
            case VEC2 -> CosmosColors.u32(0.45f, 0.90f, 0.55f, 1f);
            case VEC3 -> CosmosColors.u32(0.78f, 0.52f, 0.95f, 1f);
            case COLOR -> CosmosColors.u32(0.98f, 0.66f, 0.25f, 1f);
        };
    }

    private static void dot(ImDrawList drawList, Node node, float originX, float originY, float zoom, boolean selected, boolean hovered, PinRef hot, boolean hotValid) {
        float centerX = originX+NodeLayout.pinWorldX(node, true) * zoom;
        float centerY = originY + NodeLayout.pinWorldY(node, 0, true) * zoom;
        int color = pinColor(node.type.outputs.get(0).type);
        float pinRadius = Math.max(3f, 5f * zoom);
        //System.out.println("dot pinRadius " + pinRadius);
        if(selected) drawList.addCircle(centerX, centerY, pinRadius + 3f, CosmosColors.dullBlueSteel(0.95f), 20, 2f);
        else if (hovered) drawList.addCircle(centerX, centerY, pinRadius + 3f, CosmosColors.secondary(0.55f), 20, 1.5f);
        drawList.addCircleFilled(centerX, centerY, pinRadius, color, 20);
        drawList.addCircle(centerX, centerY, pinRadius, CosmosColors.bg(1f), 20, 1.5f);
        if (hot != null && hot.node == node) ring(drawList, centerX, centerY, pinRadius, hotValid);
    }

    public static void draw(ImDrawList drawList, Node node, float originX, float originY, float zoom, boolean selected, boolean hovered, PinRef hot, boolean hotValid){
        if (NodeLayout.isDot(node)) {
            dot(drawList, node, originX, originY, zoom, selected, hovered, hot, hotValid);
            return;
        }
        float left = originX+node.nodeX * zoom;
        float top = originY + node.nodeY * zoom;
        float right = left+NodeLayout.WIDTH*zoom;
        float bottom = top + NodeLayout.height(node) * zoom;
        float cornerRad = 6f * zoom;
        float header = NodeLayout.HEADER*zoom;
        drawList.addRectFilled(left + 3f, top + 4f, right + 3f, bottom + 4f, CosmosColors.u32(0f, 0f, 0f, 0.28f), cornerRad);
        drawList.addRectFilled(left, top, right, bottom, CosmosColors.panel(0.94f), cornerRad);
        drawList.addRectFilled(left, top, right, top + header, CosmosColors.text(0.06f), cornerRad, ImDrawFlags.RoundCornersTop);
        int accent = NodePickerPopup.nodeColor(node.type, 1f);
        drawList.addRectFilled(left, top, right, top + header, (accent & 0x00FFFFFF) | 0x26000000, cornerRad, ImDrawFlags.RoundCornersTop);
        drawList.addRectFilled(left, top + 2f*zoom, left + Math.max(2f, 3f * zoom), bottom - 2f * zoom, (accent & 0x00FFFFFF) | 0xB0000000, 2f * zoom);
        drawList.addLine(left, top + header, right, top + header, CosmosColors.accent(0.70f), 1f);

        int border = selected ? CosmosColors.dullBlueSteel(0.95f) : (hovered ? CosmosColors.secondary(0.55f) : CosmosColors.accent(0.85f));
        drawList.addRect(left, top, right, bottom, border, cornerRad, 0, selected ? 2f : 1f);
        // rounded so the text dosent shimer while you zoom
        float fontSize = Math.round(ImGui.getFontSize() * zoom);
        boolean text = zoom >= 0.45f;

        float iconSize = 0f;
        float iconX = left+NodeLayout.PAD * zoom;
        float badgeW = 0f;
        String badge = null;
        for (int paramIndex = 0; paramIndex < node.type.params.size(); paramIndex++) {
            ParamSpec candidateParam = node.type.params.get(paramIndex);
            // repeat badge is found by the param NAME, yeah thats ugly. todo: a real flag on the node type
            if(candidateParam.name.equals("Count") && candidateParam.kind == ParamSpec.Kind.INT) badge = "X " + Math.round(node.values[paramIndex][0]);
        }
        if(badge != null) badgeW = ImGui.calcTextSize(badge).x*zoom + 10f * zoom;
        float titleX = iconX + 2f * zoom;
        float titleMax = originX + NodeLayout.infoX(node) * zoom - NodeLayout.INFO_RADIUS * zoom-6f*zoom - badgeW - 6f * zoom - titleX;
        if(text){
            String shown = node.label != null && !node.label.isBlank() ? node.label : node.type.title;
            crisp(drawList, fontSize, titleX, top + (header - fontSize) * 0.5f, CosmosColors.text(1f), fit(shown, titleMax, zoom));
        }

        float infoRadius = NodeLayout.INFO_RADIUS * zoom;
        float infoCenterX = originX + NodeLayout.infoX(node) * zoom;
        float infoCenterY = originY + NodeLayout.infoY(node) * zoom;
        boolean noted = node.note != null && !node.note.isBlank();
        float mox = ImGui.getMousePosX() - infoCenterX;
        float moy = ImGui.getMousePosY() - infoCenterY;
        boolean overIcon = mox * mox + moy * moy <= (infoRadius+2f) * (infoRadius + 2f);
        int iconRing = noted || overIcon ? CosmosColors.text(0.95f) : CosmosColors.secondary(0.75f);
        int glyph = noted ? CosmosColors.bg(1f) : (overIcon ? CosmosColors.text(1f) : CosmosColors.secondary(0.95f));
        if(noted) drawList.addCircleFilled(infoCenterX, infoCenterY, infoRadius, CosmosColors.text(0.92f), 32);
        else if (overIcon) drawList.addCircleFilled(infoCenterX, infoCenterY, infoRadius, CosmosColors.text(0.16f), 32);
        drawList.addCircle(infoCenterX, infoCenterY, infoRadius, iconRing, 32, Math.max(1f, 1.3f * zoom));
        drawList.addCircleFilled(infoCenterX, infoCenterY-infoRadius*0.40f, Math.max(0.8f, infoRadius * 0.14f), glyph, 12);
        drawList.addLine(infoCenterX, infoCenterY - infoRadius * 0.08f, infoCenterX, infoCenterY + infoRadius * 0.44f, glyph, Math.max(1f, infoRadius * 0.24f));
        if(text && badge != null) {
            float badgeTw = ImGui.calcTextSize(badge).x * zoom;
            float badgeRight = infoCenterX-infoRadius - 6f * zoom;
            float badgeLeft = badgeRight-badgeTw - 10f * zoom;
            float badgeTop = top + header*0.5f - fontSize*0.5f - 2f*zoom;
            drawList.addRectFilled(badgeLeft, badgeTop, badgeRight, badgeTop + fontSize + 4f * zoom, CosmosColors.dullBlueSteel(0.28f), 4f*zoom);
            drawList.addRect(badgeLeft, badgeTop, badgeRight, badgeTop + fontSize + 4f*zoom, CosmosColors.dullBlueSteel(0.7f), 4f * zoom, 0, 1f);
            crisp(drawList, fontSize, badgeLeft + 5f * zoom, top + (header - fontSize) * 0.5f, CosmosColors.text(1f), badge);
        }

        float pinR = NodeLayout.PIN_RADIUS * zoom;
        for (int inputIndex = 0; inputIndex < node.type.inputs.size(); inputIndex++) {
            Pin pin = node.type.inputs.get(inputIndex);
            float pinY = top+NodeLayout.inputY(node, inputIndex) * zoom;
            drawList.addCircleFilled(left, pinY, pinR, pinColor(pin.type));
            drawList.addCircle(left, pinY, pinR, CosmosColors.bg(1f), 12, 1.5f);
            if(hot != null && hot.matches(node, inputIndex, false)) ring(drawList, left, pinY, pinR, hotValid);
            if(text && !NodeLayout.inline(pin)) crisp(drawList, fontSize, left + 10f * zoom, pinY - fontSize * 0.5f, CosmosColors.secondary(1f), fit(pin.name, NodeLayout.WIDTH * 0.5f * zoom - 12f * zoom, zoom));
        }
        for(int outputIndex = 0; outputIndex < node.type.outputs.size(); outputIndex++) {
            Pin pin = node.type.outputs.get(outputIndex);
            float pinY = top+NodeLayout.pinY(outputIndex)*zoom;
            drawList.addCircleFilled(right, pinY, pinR, pinColor(pin.type));
            drawList.addCircle(right, pinY, pinR, CosmosColors.bg(1f), 12, 1.5f);
            if(hot != null && hot.matches(node, outputIndex, true)) ring(drawList, right, pinY, pinR, hotValid);
            if (text) {
                float pinLw = ImGui.calcTextSize(pin.name).x * zoom;
                crisp(drawList, fontSize, right - 10f * zoom - pinLw, pinY - fontSize * 0.5f, CosmosColors.secondary(1f), pin.name);
            }
        }
        for(int paramIndex = 0; paramIndex < node.type.params.size(); paramIndex++) {
            param(drawList, node, paramIndex, left, top, right, zoom, text, fontSize);
        }
    }

    public static void palette(ImDrawList drawList, float left, float top, float right, float bottom, float[] paletteValues) {
        int count = Math.max(1, Math.min(ParamSpec.PALETTE_MAX, Math.round(paletteValues[0])));
        float total = 0f;
        for(int stopIndex = 0; stopIndex < count; stopIndex++) total += Math.max(0f, paletteValues[4 + stopIndex * 4]);
        float cursorX = left;
        for(int stopIndex = 0; stopIndex < count; stopIndex++) {
            float share = total > 0f ? Math.max(0f, paletteValues[4+stopIndex * 4]) / total : 1f / count;
            // System.out.println("share: " + share);
            float stripeEnd = stopIndex == count - 1 ? right : cursorX+(right - left) * share;
            drawList.addRectFilled(cursorX, top, stripeEnd + 0.5f, bottom, CosmosColors.u32(paletteValues[1 + stopIndex * 4], paletteValues[2+stopIndex * 4], paletteValues[3 + stopIndex * 4], 1f), 0f);
            cursorX = stripeEnd;
        }
        drawList.addRect(left, top, right, bottom, CosmosColors.dullBlueSteel(0.85f), 3f, 0, 1f);
    }

    public static void gradient(ImDrawList drawList, float left, float top, float right, float bottom, float[] paletteValues) {
        int steps = 16;
        float stepWidth = (right - left) / steps;
        for(int stripeIndex = 0; stripeIndex < steps; stripeIndex++){
            float stepFrac = stripeIndex / (steps - 1f);
            int col = CosmosColors.u32(paletteValues[0]+(paletteValues[4] - paletteValues[0]) * stepFrac, paletteValues[1] + (paletteValues[5] - paletteValues[1]) * stepFrac, paletteValues[2]+(paletteValues[6] - paletteValues[2]) * stepFrac, 1f);
            drawList.addRectFilled(left + stripeIndex * stepWidth, top, left + (stripeIndex + 1) * stepWidth + 0.5f, bottom, col, 0f);
        }
        drawList.addRect(left, top, right, bottom, CosmosColors.dullBlueSteel(0.85f), 3f, 0, 1f);
    }

    private static boolean stepStrip(Node node, ParamSpec spec) {
        return node.type.typeId.equals("color.normalise") && spec.name.equals("Count");
    }

    public static void steps(ImDrawList drawList, float left, float top, float right, float bottom, float[] fromColor, float[] toColor, int count) {
        int stepCount = Math.max(2, Math.min(ParamSpec.PALETTE_MAX, count));
        float stepWidth = (right - left) / stepCount;
        for(int stripeIndex = 0; stripeIndex < stepCount; stripeIndex++) {
            float stepFrac = stripeIndex / (stepCount - 1f);
            int col = CosmosColors.u32(fromColor[0] + (toColor[0] - fromColor[0]) * stepFrac, fromColor[1] + (toColor[1] - fromColor[1]) * stepFrac, fromColor[2]+(toColor[2] - fromColor[2]) * stepFrac, 1f);
            drawList.addRectFilled(left + stripeIndex * stepWidth, top, left + (stripeIndex + 1) * stepWidth + 0.5f, bottom, col, 0f);
        }
        drawList.addRect(left, top, right, bottom, CosmosColors.dullBlueSteel(0.85f), 3f, 0, 1f);
    }

    private static void param(ImDrawList drawList, Node node, int paramIndex, float left, float top, float right, float zoom, boolean text, float fontSize) {
        ParamSpec spec = node.type.params.get(paramIndex);
        float[] paramValues = node.values[paramIndex];
        float fx1 = left + NodeLayout.PAD * zoom;
        float fx2 = right - NodeLayout.PAD * zoom;
        float fy1 = top+(NodeLayout.paramY(node, paramIndex)+2f) * zoom;
        float fy2 = top + (NodeLayout.paramY(node, paramIndex) + NodeLayout.ROW - 2f) * zoom;
        float cornerRad = 4f*zoom;

        drawList.addRectFilled(fx1, fy1, fx2, fy2, CosmosColors.bg(0.60f), cornerRad);
        boolean ranged = (spec.kind == ParamSpec.Kind.FLOAT || spec.kind == ParamSpec.Kind.INT) && spec.max > spec.min;
        if (ranged) {
            float valueFraction = Math.max(0f, Math.min(1f, (paramValues[0] - spec.min) / (spec.max - spec.min)));
            if (valueFraction > 0.02f) drawList.addRectFilled(fx1, fy1, fx1 + (fx2 - fx1) * valueFraction, fy2, CosmosColors.dullBlueSteel(0.30f), cornerRad);
        }
        drawList.addRect(fx1, fy1, fx2, fy2, CosmosColors.dullBlueSteel(0.40f), cornerRad, 0, 1f);
        float textY=fy1 + (fy2 - fy1 - fontSize)*0.5f;
        float inset = 3f * zoom;
        if (spec.kind == ParamSpec.Kind.COLOR) {
            drawList.addRectFilled(fx2 - inset-30f * zoom, fy1 + inset, fx2 - inset, fy2 - inset, CosmosColors.u32(paramValues[0], paramValues[1], paramValues[2], 1f), cornerRad * 0.6f);
        } else if (spec.kind == ParamSpec.Kind.GRADIENT) {
            gradient(drawList, fx1 + (fx2 - fx1) * 0.42f, fy1+inset, fx2 - inset, fy2 - inset, paramValues);
        } else if(spec.kind == ParamSpec.Kind.PALETTE) {
            palette(drawList, fx1 + (fx2 - fx1) * 0.42f, fy1 + inset, fx2 - inset, fy2 - inset, paramValues);
        } else if (stepStrip(node, spec)) {
            steps(drawList, fx1 + (fx2 - fx1) * 0.42f, fy1 + inset, fx2 - inset, fy2 - inset, node.values[1], node.values[2], Math.round(paramValues[0]));
        } else if (text) {
            String shownText = fit(valueText(spec, paramValues), (fx2 - fx1)*0.5f, zoom);
            float valueW=ImGui.calcTextSize(shownText).x * zoom;
            crisp(drawList, fontSize, fx2 - 6f * zoom - valueW, textY, CosmosColors.text(1f), shownText);
        }
        if (text) {
            boolean plain = spec.kind == ParamSpec.Kind.COLOR || spec.kind == ParamSpec.Kind.GRADIENT || spec.kind == ParamSpec.Kind.PALETTE || stepStrip(node, spec);
            float used = plain ? (fx2-fx1) * 0.42f : ImGui.calcTextSize(valueText(spec, paramValues)).x * zoom + 6f * zoom;
            crisp(drawList, fontSize, fx1 + 6f * zoom, textY, CosmosColors.secondary(1f), fit(spec.name, (fx2 - fx1) - used - 14f * zoom, zoom));
        }
    }

    private static String valueText(ParamSpec spec, float[] paramValues) {
        return switch (spec.kind){
            case FLOAT -> String.format(Locale.ROOT, "%.2f", paramValues[0]);
            case ENUM -> spec.options.get(Math.max(0, Math.min(spec.options.size() - 1, Math.round(paramValues[0]))));
            default -> String.valueOf(Math.round(paramValues[0]));
        };
    }

    static void mark(ImDrawList drawList, float markX, float markY, float zoom) {
        float markRad = Math.max(3f, NodeLayout.PIN_RADIUS * zoom);
        drawList.addCircleFilled(markX, markY, markRad*2.1f, CosmosColors.text(0.16f), 20);
        drawList.addCircle(markX, markY, markRad * 1.7f, CosmosColors.text(1f), 20, 2f);
    }

    private static void ring(ImDrawList drawList, float ringX, float ringY, float pinR, boolean valid) {
        int color = valid ? CosmosColors.text(1f) : CosmosColors.u32(0.90f, 0.32f, 0.34f, 1f);
        drawList.addCircle(ringX, ringY, pinR * 1.7f, color, 16, 2f);
    }
}
