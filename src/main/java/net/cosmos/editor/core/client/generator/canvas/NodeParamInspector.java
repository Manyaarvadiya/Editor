package net.cosmos.editor.core.client.generator.canvas;


import imgui.ImDrawList;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiColorEditFlags;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImFloat;
import imgui.type.ImInt;
import imgui.type.ImString;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.widget.ChromeButton;
import net.cosmos.editor.core.client.widget.RowIds;
import net.cosmos.editor.core.generator.graph.Node;
import net.cosmos.editor.core.generator.graph.ParamSpec;
import net.cosmos.editor.core.generator.nodes.PalettePresets;


public final class NodeParamInspector {
    private static final String ID = "##generatorInspector";
    private static final float WIDTH = 250f;
    private static final float MARGIN = 10f;
    private static final float PAD = 10f;
    private static final float TITLE_H = 32f;
    private static final float GAP = 8f;
    private static final float ROW = 26f;
    private static final float LABEL_W = 88f;
    private static final float ICON = 14f;
    private static final float DICE = 22f;

    private int tone;
    private final ImFloat floatBuf = new ImFloat();
    private ImInt intBuf = new ImInt();
    private ImString titleBuf = new ImString(64);
    private Node titleNode;
    // bumped on reset so imgui sees brand new widget ids and drops any half typed text it was still holding
    private String titleId = "##generatorTitle0_";
    private String paramId = "##generatorParam0_";
    private int session;

    public void reset() {
        titleNode = null;
        session++;
        titleId = "##generatorTitle" + session + "_";
        paramId = "##generatorParam" + session + "_";
    }

    public boolean render(float areaX, float areaY, float areaW, float areaH, List<Node> selection) {
        // more than one node selected = no param rows, only the title bar says how many
        Node node = selection.size() == 1 ? selection.get(0) : null;
        int rows = node == null ? 0 : Math.max(1, node.type.params.size()) + 1;
        float full = TITLE_H + (node == null ? 0f : GAP*2f + rows * ROW);
        float panelHeight = Math.min(full, Math.max(TITLE_H + ROW * 3f, areaH - MARGIN * 2f));
        boolean scroll = full > panelHeight;
        float panelX = areaX+areaW - WIDTH - MARGIN;
        float panelY = areaY+MARGIN;

        ImGui.setCursorScreenPos(panelX, panelY);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.92f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.ACCENT_R, CosmosColors.ACCENT_G, CosmosColors.ACCENT_B, 0.70f);
        //ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 4f);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 7f);
        boolean changed = false;
        ImGui.beginChild(ID, WIDTH, panelHeight, true, scroll ? ImGuiWindowFlags.None : ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse);
        if (scroll) {

            ImGui.setCursorPos(0f, 0f);
            ImGui.dummy(1f, full - ImGui.getStyle().getWindowPaddingY() * 2f);
            float maxScroll = Math.max(0f, full - panelHeight);
            if(ImGui.getScrollY() > maxScroll) ImGui.setScrollY(maxScroll);
        }

        float bar = scroll ? ImGui.getStyle().getScrollbarSize() + 2f : 0f;
        float top = panelY - (scroll ? ImGui.getScrollY() : 0f);
        title(panelX, top, node, selection.size(), bar);
        if (node != null) {
            frameColors();
            if (node.type.params.isEmpty()){
                float emptyTextY = top + TITLE_H + GAP+ROW + (ROW-ImGui.getFontSize()) * 0.5f;
                ImGui.getWindowDrawList().addText(panelX + PAD, emptyTextY, CosmosColors.secondary(0.8f), "No parameters");
            }
            changed |= titleRow(node, panelX + PAD, top + TITLE_H + GAP, WIDTH - PAD * 2f - bar);
            for(int paramIndex = 0; paramIndex < node.type.params.size(); paramIndex++) {
                changed |= row(node, paramIndex, panelX+PAD, top + TITLE_H + GAP + (paramIndex + 1) * ROW, WIDTH - PAD * 2f - bar);
            }
            popFrameColors();
        }

        ImGui.endChild();
        ImGui.popStyleVar(1);
        ImGui.popStyleColor(2);
        return changed;
    }

    private boolean titleRow(Node node, float rowX, float rowY, float rowW) {
        if (titleNode != node) {
            titleNode = node;
            titleBuf.set(node.label == null ? "" : node.label);
        }
        ImGui.getWindowDrawList().addText(rowX, rowY + (ROW - ImGui.getFontSize()) * 0.5f, CosmosColors.secondary(1f), "Title");
        ImGui.setCursorScreenPos(rowX + LABEL_W, rowY + (ROW-ImGui.getFrameHeight())*0.5f);
        ImGui.setNextItemWidth(rowW - LABEL_W);
        if(!ImGui.inputText(RowIds.uid(titleId, node.nodeId), titleBuf)) return false;
        String text = titleBuf.get();
        // System.out.println(text);
        node.label = text.isBlank() ? null : text;
        return true;
    }

    private void title(float panelX, float panelY, Node node, int count, float bar){
        ImDrawList drawList = ImGui.getWindowDrawList();
        float titleX = panelX + PAD;
        if (node != null) {
            int tex = CosmosTextureLoader.getIcon(node.type.icon);
            if(tex != -1) {
                float[] uv = CosmosTextureLoader.uv(node.type.icon);
                float iconY = panelY + (TITLE_H-ICON) * 0.5f;
                // if (iconY > 0) System.out.println("title got iconY");
                drawList.addImage(tex, titleX, iconY, titleX + ICON, iconY + ICON, uv[0], uv[1], uv[2], uv[3], CosmosColors.text(1f));
            }
            titleX += ICON + 6f;
        }
        String label = node != null ? node.type.title : count + " nodes selected";
        drawList.addText(titleX, panelY+(TITLE_H - ImGui.getFontSize())*0.5f, CosmosColors.text(1f), label);
        if(node != null) drawList.addLine(panelX + 1f, panelY + TITLE_H, panelX + WIDTH - 1f - bar, panelY + TITLE_H, CosmosColors.accent(0.70f), 1f);
    }

    private boolean row(Node node, int paramIndex, float rowX, float rowY, float rowW) {
        ParamSpec spec = node.type.params.get(paramIndex);
        float[] paramValues = node.values[paramIndex];
        float valueX = rowX + LABEL_W;
        float valueW = rowW - LABEL_W;
        String widgetId = RowIds.uid(paramId, node.nodeId * 32 + paramIndex);

        ImGui.getWindowDrawList().addText(rowX, rowY + (ROW - ImGui.getFontSize())*0.5f, CosmosColors.secondary(1f), spec.name);
        ImGui.setCursorScreenPos(valueX, rowY + (ROW - ImGui.getFrameHeight()) * 0.5f);
        boolean changed = switch (spec.kind){
            case FLOAT -> dragFloat(widgetId, paramValues, valueW, spec);
            case INT -> dragInt(widgetId, paramValues, valueW, spec);
            case SEED -> seed(widgetId, paramValues, valueX, rowY, valueW, spec);
            case COLOR -> color(widgetId, paramValues, valueX, rowY, valueW);
            case ENUM -> choice(widgetId, paramValues, spec, valueX, rowY, valueW);
            case GRADIENT -> {
                NodeView.gradient(ImGui.getWindowDrawList(), valueX, rowY + 5f, valueX+valueW, rowY + ROW - 5f, paramValues);
                yield false;
            }
            case PALETTE -> palette(widgetId, paramValues, valueX, rowY, valueW);
        };
        if (changed) PalettePresets.edited(node, paramIndex);
        return changed;
    }

    // number box on the left, little drag strip on the right, both write paramValues[0]
    private boolean dragFloat(String widgetId, float[] paramValues, float width, ParamSpec spec) {
        float previewW = Math.min(30f, width * 0.25f);
        float inputW = width - previewW - 4f;
        boolean changed = false;
        floatBuf.set(paramValues[0]);
        ImGui.setNextItemWidth(inputW);
        if(ImGui.inputFloat(widgetId + "n", floatBuf, 0f, 0f, "%.3f")){
            paramValues[0] = floatBuf.get();
            changed = true;
        }
        ImGui.sameLine(0f, 4f);
        ImGui.setNextItemWidth(previewW);
        float previewX = ImGui.getCursorScreenPosX();
        float previewY = ImGui.getCursorScreenPosY();
        changed |= ImGui.dragFloat(widgetId, paramValues, (spec.max - spec.min) / 200f, spec.min, spec.max, "");
        checker(previewX, previewY, previewW, ImGui.getFrameHeight());
        return changed;
    }

    private static void checker(float fieldX, float fieldY, float fieldWidth, float fieldHt) {
        ImDrawList drawList = ImGui.getWindowDrawList();
        float cell=4f;
        float inset = 1f;
        float left = fieldX + inset;
        float top = fieldY + inset;
        float right = fieldX+fieldWidth - inset;
        float bottom = fieldY + fieldHt - inset;
        int light = CosmosColors.text(0.10f);
        int row = 0;
        for (float cellY = top; cellY < bottom; cellY += cell, row++) {
            int col = row;
            for (float cellX = left; cellX < right; cellX += cell, col++) {
                if ((col & 1) == 0) continue;
                drawList.addRectFilled(cellX, cellY, Math.min(cellX+cell, right), Math.min(cellY + cell, bottom), light);
            }
        }
    }

    private boolean seed(String widgetId, float[] paramValues, float fieldX, float fieldY, float fieldWidth, ParamSpec spec) {
        boolean changed = dragInt(widgetId, paramValues, fieldWidth - DICE - 4f, spec);
        return dice(widgetId + "d", paramValues, fieldX + fieldWidth - DICE, fieldY + (ROW - DICE) * 0.5f) || changed;
    }

    private boolean dragInt(String widgetId, float[] paramValues, float width, ParamSpec spec){
        float previewW = Math.min(30f, width*0.25f);
        float inputW = width - previewW - 4f;
        boolean changed = false;
        intBuf.set(Math.round(paramValues[0]));
        ImGui.setNextItemWidth(inputW);
        if(ImGui.inputInt(widgetId + "n", intBuf, 0, 0)) {
            paramValues[0] = intBuf.get();
            changed = true;
        }
        ImGui.sameLine(0f, 4f);
        int[] bruh = { Math.round(paramValues[0]) };
        ImGui.setNextItemWidth(previewW);
        float previewX = ImGui.getCursorScreenPosX();
        float previewY = ImGui.getCursorScreenPosY();
        // if (previewY > 0) System.out.println("dragInt got previewY");
        if(ImGui.dragInt(widgetId, bruh, 1f, (int) spec.min, (int) spec.max, "")) {
            paramValues[0]=bruh[0];
            changed = true;
        }
        checker(previewX, previewY, previewW, ImGui.getFrameHeight());
        return changed;
    }

    private boolean dice(String widgetId, float[] paramValues, float fieldX, float fieldY){
        ImGui.setCursorScreenPos(fieldX, fieldY);
        boolean clicked = ChromeButton.invisible(widgetId, DICE, DICE);
        boolean hovered = ImGui.isItemHovered();
        int tex = CosmosTextureLoader.getIcon("generate");
        // if (tex > 0) System.out.println("dice got tex");
        if(tex != -1) {
            float[] uv = CosmosTextureLoader.uv("generate");
            float iconInset = (DICE - ICON) * 0.5f;
            int tint = hovered ? CosmosColors.text(1f) : CosmosColors.secondary(1f);
            ImGui.getWindowDrawList().addImage(tex, fieldX + iconInset, fieldY + iconInset, fieldX + iconInset + ICON, fieldY + iconInset + ICON, uv[0], uv[1], uv[2], uv[3], tint);
        }
        if (clicked) paramValues[0] = ThreadLocalRandom.current().nextInt(1000000);
        return clicked;
    }


    private boolean color(String widgetId, float[] paramValues, float fieldX, float fieldY, float fieldWidth){
        float fieldHt = ROW - 8f;
        float swatchY=fieldY + (ROW - fieldHt) * 0.5f;
        ImDrawList drawList = ImGui.getWindowDrawList();
        drawList.addRectFilled(fieldX, swatchY, fieldX + fieldWidth, swatchY + fieldHt, CosmosColors.u32(paramValues[0], paramValues[1], paramValues[2], 1f), 5f);
        drawList.addRect(fieldX, swatchY, fieldX + fieldWidth, swatchY + fieldHt, CosmosColors.dullBlueSteel(0.85f), 5f, 0, 1.2f);
        ImGui.setCursorScreenPos(fieldX, swatchY);
        if(ChromeButton.invisible(widgetId + "b", fieldWidth, fieldHt)) ImGui.openPopup(widgetId + "p");

        boolean changed = false;
        pushPopupStyle();
        if(ImGui.beginPopup(widgetId + "p")) {
            int flags = ImGuiColorEditFlags.Uint8 | ImGuiColorEditFlags.DisplayRGB | ImGuiColorEditFlags.DisplayHex
                    | ImGuiColorEditFlags.NoSidePreview | ImGuiColorEditFlags.PickerHueWheel;
            changed = ImGui.colorPicker3(widgetId + "c", paramValues, flags);
            ImGui.endPopup();
        }
        popPopupStyle();
        return changed;
    }

    private boolean palette(String widgetId, float[] paramValues, float fieldX, float fieldY, float fieldWidth) {
        float fieldHt = ROW - 8f;
        // System.out.println("fieldHeight: " + fieldHeight);
        float swatchY = fieldY + (ROW - fieldHt) * 0.5f;
        NodeView.palette(ImGui.getWindowDrawList(), fieldX, swatchY, fieldX + fieldWidth, swatchY + fieldHt, paramValues);
        ImGui.setCursorScreenPos(fieldX, swatchY);
        if(ChromeButton.invisible(widgetId + "b", fieldWidth, fieldHt)) {
            tone = 0;
            ImGui.openPopup(widgetId + "p");
        }

        boolean changed=false;
        pushPopupStyle();
        if (ImGui.beginPopup(widgetId + "p")) {
            changed = paletteEditor(widgetId, paramValues);
            ImGui.endPopup();
        }
        popPopupStyle();
        return changed;
    }

    private boolean paletteEditor(String widgetId, float[] paramValues) {
        // slot 0 is the tone count, then 4 floats per tone (r g b share), so tone * 4 + 1
        int count = Math.max(1, Math.min(ParamSpec.PALETTE_MAX, Math.round(paramValues[0])));
        tone = Math.max(0, Math.min(count - 1, tone));
        boolean changed = false;
        float stripX = ImGui.getCursorScreenPosX();
        float stripY=ImGui.getCursorScreenPosY();
        ImDrawList drawList=ImGui.getWindowDrawList();
        for(int toneIndex = 0; toneIndex < count; toneIndex++) {
            float swatchX = stripX + toneIndex * 22f;
            ImGui.setCursorScreenPos(swatchX, stripY);
            if (ChromeButton.invisible(widgetId + "t" + toneIndex, 20f, 20f)) tone = toneIndex;
            drawList.addRectFilled(swatchX, stripY, swatchX + 20f, stripY + 20f, CosmosColors.u32(paramValues[1 + toneIndex * 4], paramValues[2 + toneIndex*4], paramValues[3 + toneIndex * 4], 1f), 4f);
            if (toneIndex == tone) drawList.addRect(swatchX-1f, stripY - 1f, swatchX + 21f, stripY + 21f, CosmosColors.text(1f), 4f, 0, 1.5f);
        }
        ImGui.setCursorScreenPos(stripX, stripY + 28f);

        int toneOff = 1 + tone * 4;
        float[] rgb = { paramValues[toneOff], paramValues[toneOff + 1], paramValues[toneOff + 2] };
        int flags = ImGuiColorEditFlags.Uint8 | ImGuiColorEditFlags.DisplayRGB | ImGuiColorEditFlags.DisplayHex
                | ImGuiColorEditFlags.NoSidePreview | ImGuiColorEditFlags.PickerHueWheel;
        if (ImGui.colorPicker3(widgetId + "c", rgb, flags)) {
            paramValues[toneOff] = rgb[0];
            paramValues[toneOff+1] = rgb[1];
            paramValues[toneOff + 2]=rgb[2];
            changed = true;
        }
        // 4th float of a tone is its share of the palette, the first 3 are the colour
        float[] share = { paramValues[toneOff + 3] };
        frameColors();
        ImGui.setNextItemWidth(160f);
        if(ImGui.dragFloat(widgetId + "s", share, 0.1f, 0f, 100f, "share %.1f")) {
            paramValues[toneOff + 3] = share[0];
            changed = true;
        }
        popFrameColors();

        float buttonX = ImGui.getCursorScreenPosX();
        float buttonY = ImGui.getCursorScreenPosY() + 6f;
        ImDrawList pdl=ImGui.getWindowDrawList();
        boolean add = count < ParamSpec.PALETTE_MAX && ChipButton.chip(pdl, widgetId + "add", "Add tone", buttonX, buttonY, false);
        boolean remove = count > 1 && ChipButton.chip(pdl, widgetId + "rem", "Remove tone", buttonX + ChipButton.chipWidth("Add tone") + 6f, buttonY, false);
        ImGui.setCursorScreenPos(buttonX, buttonY + 30f);
        if (add){
            int to = 1 + count * 4;
            System.arraycopy(paramValues, toneOff, paramValues, to, 4);
            paramValues[0] = count + 1;
            tone = count;
            changed = true;
        }
        if(remove) {
            System.arraycopy(paramValues, toneOff + 4, paramValues, toneOff, (count-tone - 1) * 4);
            Arrays.fill(paramValues, 1 + (count - 1) * 4, 1 + count*4, 0f);
            paramValues[0] = count - 1;
            changed = true;
        }
        return changed;
    }

    private boolean choice(String widgetId, float[] paramValues, ParamSpec spec, float fieldX, float fieldY, float fieldWidth) {
        float fieldHt = ROW-6f;
        float boxY = fieldY + (ROW - fieldHt)*0.5f;
        float textOffY = (fieldHt - ImGui.getFontSize()) * 0.5f;
        int current = Math.max(0, Math.min(spec.options.size() - 1, Math.round(paramValues[0])));
        ImDrawList drawList = ImGui.getWindowDrawList();
        drawList.addRectFilled(fieldX, boxY, fieldX+fieldWidth, boxY + fieldHt, CosmosColors.bg(0.92f), 6f);
        drawList.addRect(fieldX, boxY, fieldX+fieldWidth, boxY + fieldHt, CosmosColors.dullBlueSteel(0.45f), 6f, 0, 1.1f);
        drawList.addText(fieldX + 8f, boxY + textOffY, CosmosColors.text(1f), spec.options.get(current));
        ImGui.setCursorScreenPos(fieldX, boxY);
        if (ChromeButton.invisible(widgetId + "b", fieldWidth, fieldHt)) ImGui.openPopup(widgetId + "p");

        boolean changed = false;
        pushPopupStyle();
        if(ImGui.beginPopup(widgetId + "p")) {
            for (int optionIndex = 0; optionIndex < spec.options.size(); optionIndex++) {
                float optionX = ImGui.getCursorScreenPosX();
                float optionY = ImGui.getCursorScreenPosY();
                boolean clicked = ChromeButton.invisible(widgetId + "_" + optionIndex, Math.max(fieldWidth, 110f), 24f);
                boolean hovered = ImGui.isItemHovered();
                ImDrawList pdl = ImGui.getWindowDrawList();
                if (optionIndex == current || hovered) {
                    pdl.addRectFilled(optionX, optionY, optionX + Math.max(fieldWidth, 110f), optionY + 24f, CosmosColors.dullBlueSteel(optionIndex == current ? 0.35f : 0.18f), 4f);
                }
                pdl.addText(optionX+8f, optionY + (24f - ImGui.getFontSize()) * 0.5f, optionIndex == current ? CosmosColors.text(1f) : CosmosColors.secondary(1f), spec.options.get(optionIndex));
                if (clicked){
                    paramValues[0] = optionIndex;
                    changed = true;
                    ImGui.closeCurrentPopup();
                }
            }
            ImGui.endPopup();
        }
        popPopupStyle();
        return changed;
    }

    private void pushPopupStyle() {
        ImGui.pushStyleColor(ImGuiCol.PopupBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.98f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.80f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 8f);
        ImGui.pushStyleVar(ImGuiStyleVar.PopupBorderSize, 1.4f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 6f, 6f);
    }

    private void popPopupStyle(){
        ImGui.popStyleVar(3);
        ImGui.popStyleColor(2);
    }

    private void frameColors() {
        ImGui.pushStyleColor(ImGuiCol.FrameBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.92f);
        ImGui.pushStyleColor(ImGuiCol.FrameBgHovered, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.98f);
        ImGui.pushStyleColor(ImGuiCol.FrameBgActive, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 1.00f);
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.45f);
        ImGui.pushStyleColor(ImGuiCol.CheckMark, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 6f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 1.1f);
    }

    private void popFrameColors() {
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(6);
    }
}
