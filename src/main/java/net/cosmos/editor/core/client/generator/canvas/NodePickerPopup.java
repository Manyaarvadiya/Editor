package net.cosmos.editor.core.client.generator.canvas;

import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiKey;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import java.util.ArrayList;
import java.util.List;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.tree.SearchBar;
import net.cosmos.editor.core.client.widget.ChromeButton;
import net.cosmos.editor.core.generator.graph.NodeType;
import net.cosmos.editor.core.generator.graph.ParamSpec;
import net.cosmos.editor.core.generator.nodes.NodeTypes;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import net.cosmos.editor.core.generator.nodes.NodeFusion;

public class NodePickerPopup {
    private static final String ID = "##generatorPalette";
    private static final float WIDTH = 580f;
    private static final float CAT_W = 124f;
    private static final float LIST_H = 380f;
    private static final float PAD = 8f;
    private static final float ROW_H = 26f;
    private static final float HEAD_H = 22f;
    private static final float ICON = 14f;
    private static final float EDGE = 8f;

    private SearchBar search = new SearchBar("##generatorPaletteSearch", true);
    private boolean pendingOpen;
    private boolean open;
    private boolean focus;
    private float openX;
    private float openY;
    private int cursor;
    private String lastQuery = "";
    private float lastMouseX;
    private float lastMouseY;
    private String category;
    private static final float CHIP_H = 20f;
    private float chipsH = 0f;

    public Predicate<NodeType> hidden = nodeType -> false;

    public void openAt(float anchorX, float anchorY) {
        search = new SearchBar("##generatorPaletteSearch", true);
        openX = anchorX;
        openY = anchorY;
        pendingOpen=true;
        open = true;
        focus = true;
        cursor = 0;
        lastQuery = "";
        category = null;
    }

    public boolean isOpen() { return open; }

    public NodeType render() {
        // openPopup wants the same id stack as the begin below, so the caller only sets a flag
        if(pendingOpen){
            ImGui.openPopup(ID);
            pendingOpen = false;
        }
        if(!open) return null;

        ImVec2 display = ImGui.getIO().getDisplaySize();
        float popupHeight = Math.min(PAD*2f + 30f + 6f + chipsH + 6f + LIST_H, display.y - EDGE * 2f);
        float popupX = Math.max(EDGE, Math.min(openX, display.x - WIDTH - EDGE));
        float popupY = Math.max(EDGE, Math.min(openY, display.y-popupHeight - EDGE));
        //System.out.printf("render popupY %s%n", popupY);
        ImGui.setNextWindowPos(popupX, popupY);
        ImGui.setNextWindowSize(WIDTH, popupHeight);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, PAD, PAD);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 7f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 1.2f);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.PopupBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.98f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.80f);


        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
                | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse | ImGuiWindowFlags.NoSavedSettings;

        NodeType picked = null;
        if (ImGui.beginPopup(ID, flags)){
            picked = content();
            ImGui.endPopup();
        } else {
            open = false;
        }
        ImGui.popStyleColor(2);
        ImGui.popStyleVar(4);
        return picked;
    }

    private NodeType content(){
        if(focus) {
            ImGui.setKeyboardFocusHere();
            focus = false;
        }
        search.render();
        catColumn(ImGui.getWindowDrawList());
        ImGui.sameLine(0f, 6f);


        List<NodeType> items = filtered();
        if (!search.query().equals(lastQuery)){
            lastQuery = search.query();
            cursor = 0;
        }
        cursor = Math.max(0, Math.min(cursor, items.size() - 1));
        // arrows moved by 1 at first
        if(ImGui.isKeyPressed(ImGuiKey.DownArrow)) cursor = Math.min(cursor + 2, items.size() - 1);
        if (ImGui.isKeyPressed(ImGuiKey.UpArrow)) cursor = Math.max(cursor - 2, 0);
        if (ImGui.isKeyPressed(ImGuiKey.RightArrow)) cursor = Math.min(cursor + 1, items.size() - 1);
        if (ImGui.isKeyPressed(ImGuiKey.LeftArrow)) cursor = Math.max(cursor - 1, 0);

        NodeType picked = null;
        if (ImGui.isKeyPressed(ImGuiKey.Enter) && !items.isEmpty()) picked = items.get(cursor);
        boolean escape = ImGui.isKeyPressed(ImGuiKey.Escape);


        float mouseX = ImGui.getMousePosX();
        float mouseY = ImGui.getMousePosY();
        boolean moved = mouseX != lastMouseX || mouseY != lastMouseY;
        lastMouseX = mouseX;
        lastMouseY = mouseY;

        ImGui.beginChild("##generatorPaletteList", 0f, 0f, false);
        ImGui.dummy(0f, 6f);
        ImDrawList drawList = ImGui.getWindowDrawList();
        if (items.isEmpty()) {
            float contentX = ImGui.getCursorScreenPosX();
            float contentY = ImGui.getCursorScreenPosY();
            ImGui.dummy(ImGui.getContentRegionAvailX(), ROW_H);
            drawList.addText(contentX + 8f, contentY + (ROW_H - ImGui.getFontSize()) * 0.5f, CosmosColors.secondary(0.8f), "No nodes found");
        }
        String last = null;
        String lastGroup = null;
        int col = 0;
        float full = ImGui.getContentRegionAvailX();
        float cell = (full - 4f) * 0.5f;
        for (int itemIndx=0; itemIndx < items.size(); itemIndx++) {
            NodeType type = items.get(itemIndx);
            if(!type.category.equals(last)){
                header(drawList, type.category);
                last = type.category;
                lastGroup = null;
                col = 0;
            }
            String grp = groups.get(type);
            if(grp != null && !grp.isEmpty() && !grp.equals(lastGroup)){
                if (col == 1) { ImGui.newLine(); col = 0; }
                subHeader(drawList, grp);
            }
            lastGroup = grp;
            if (col == 1) ImGui.sameLine(0f, 4f);
            if(row(drawList, type, itemIndx, moved, cell)) picked=type;
            col = 1 - col;
        }
        ImGui.endChild();

        if (picked != null || escape) {
            ImGui.closeCurrentPopup();
            open = false;
        }
        return picked;
    }

    static int catColor(String name, float alpha){
        float[][] tints = { { 0.45f, 0.65f, 0.98f }, { 0.98f, 0.66f, 0.30f }, { 0.92f, 0.45f, 0.50f }, { 0.45f, 0.85f, 0.58f },
                { 0.78f, 0.55f, 0.95f }, { 0.40f, 0.85f, 0.90f }, { 0.92f, 0.86f, 0.40f }, { 0.88f, 0.60f, 0.76f },
                { 0.70f, 0.90f, 0.35f }, { 0.95f, 0.55f, 0.25f }, { 0.60f, 0.60f, 0.98f }, { 0.55f, 0.75f, 0.70f },
                { 0.86f, 0.74f, 0.50f }, { 0.75f, 0.42f, 0.30f }, { 0.30f, 0.70f, 0.98f }, { 0.25f, 0.75f, 0.45f }, { 0.95f, 0.40f, 0.70f }, { 0.65f, 0.65f, 0.70f } };
        String[] known = { "Input", "Noise", "Features", "Terrain", "Mask", "Math", "Vector", "Color", "Textures", "Convert", "Scatter", "Output", "Gas Giant", "Cracks", "Geometry", "World", "Planet", "Dots" };
        int paletteIndex = -1;
        for (int knownIndex = 0; knownIndex < known.length; knownIndex++) if(known[knownIndex].equals(name)) paletteIndex = knownIndex;
        if (paletteIndex < 0 && name.startsWith("Noise")) paletteIndex = 1;
        if (paletteIndex < 0 && name.equals("World Gen")) paletteIndex = 3;
        if (paletteIndex < 0 && (name.equals("Palette") || name.equals("Stylise"))) paletteIndex = 7;
        if (paletteIndex < 0) paletteIndex = Math.abs(name.hashCode()) % tints.length;
        float[] baseColor = tints[paletteIndex % tints.length];
        return CosmosColors.u32(baseColor[0], baseColor[1], baseColor[2], alpha);
    }

    static int nodeColor(NodeType type, float alpha){
        String lastStageId = NodeFusion.lastStage(type.typeId);
        String palGroup = switch(lastStageId){
            case "tex4.field", "tex4.cells", "tex4.noise4", "tex4.generated" -> "Noise";
            case "tex4.ramp", "math.op", "math.opk", "math.value" -> "Math";
            case "tex4.blend", "tex4.spot" -> "Mask";
            case "tex4.stack", "tex4.crater", "height.normal" -> "Terrain";
            case "tex4.distort", "tex4.warp", "tex4.rotate" -> "Vector";
            case "tex4.centres", "crack.net" -> "Features";
            case "tex4.steps", "tex4.tonemap", "tex4.gradient", "tex4.mixcolors" -> "Color";
            default -> lastStageId.startsWith("output.") ? "Output" : type.category;
        };
        return catColor(palGroup, alpha);
    }

    private void catColumn(ImDrawList drawList) {
        List<String> cats = new ArrayList<>();
        for (NodeType type : NodeTypes.all()){
            if (NodeLayout.isDot(type) || hidden.test(type)) continue;
            if (!cats.contains(type.category)) cats.add(type.category);
        }
        List<String> labels = new ArrayList<>();
        labels.add("All");
        labels.addAll(cats);
        ImGui.beginChild("##generatorPaletteCats", CAT_W, 0f, false);
        ImDrawList chipList = ImGui.getWindowDrawList();
        boolean searching = !search.query().isEmpty();
        for(int chipIndex = 0; chipIndex < labels.size(); chipIndex++){
            String label = labels.get(chipIndex);
            float chipX = ImGui.getCursorScreenPosX();
            float chipY = ImGui.getCursorScreenPosY();
            boolean hit = ChromeButton.invisible("##generatorPaletteCat" + chipIndex, CAT_W - 4f, 26f);
            boolean hovered = ImGui.isItemHovered();
            String chipCategory = chipIndex == 0 ? null : label;
            if (hit && !searching && !Objects.equals(category, chipCategory)){
                category = chipCategory;
                cursor = 0;
            }
            boolean chipOn = !searching && Objects.equals(category, chipCategory);
            int accent = chipIndex == 0 ? CosmosColors.dullBlueSteel(1f) : catColor(label, 1f);
            if (chipOn) {
                chipList.addRectFilled(chipX, chipY, chipX + CAT_W - 4f, chipY + 26f, (accent & 0x00FFFFFF) | 0x38000000, 5f);
                chipList.addRectFilled(chipX, chipY + 4f, chipX + 3f, chipY + 22f, accent, 2f);
            }
            chipList.addCircleFilled(chipX + 14f, chipY+13f, 3.5f, accent, 12);
            chipList.addText(chipX + 24f, chipY + (26f - ImGui.getFontSize()) * 0.5f, chipOn || hovered ? CosmosColors.text(1f) : CosmosColors.secondary(1f), fit(label, CAT_W - 34f));
        }
        ImGui.endChild();
    }

    private static String fit(String text, float maxW){
        String trimmed = text;
        while (trimmed.length() > 1 && ImGui.calcTextSize(trimmed).x > maxW) trimmed = trimmed.substring(0, trimmed.length() - 1);
        return trimmed;
    }

    private List<NodeType> filtered() {
        List<String> cats = new ArrayList<>();
        for (NodeType type : NodeTypes.all()){
            if (NodeLayout.isDot(type) || hidden.test(type)) continue;
            if (!cats.contains(type.category)) cats.add(type.category);
        }
        List<NodeType> dude = new ArrayList<>();
        groups.clear();
        for (String cat : cats) {
            List<NodeType> mine = new ArrayList<>();
            for (NodeType type : NodeTypes.all()){
                if (!NodeLayout.isDot(type) && !hidden.test(type) && type.category.equals(cat) && (category == null || !search.query().isEmpty() || category.equals(cat)) && search.matches(type.title + " " + cat + presetWords(type))) mine.add(type);
            }
            Map<String, Integer> count = new HashMap<>();
            for (NodeType candidate : mine) count.merge(first(candidate), 1, Integer::sum);
            LinkedHashMap<String, List<NodeType>> byGroup = new LinkedHashMap<>();
            List<NodeType> other = new ArrayList<>();
            for (NodeType candidate : mine) {
                String groupName = first(candidate);
                // System.out.println(groupName);
                if (count.get(groupName) >= 3) byGroup.computeIfAbsent(groupName, groupKey -> new ArrayList<>()).add(candidate);
                else other.add(candidate);
            }
            for (Map.Entry<String, List<NodeType>> groupEntry : byGroup.entrySet()) for(NodeType candidate : groupEntry.getValue()) { groups.put(candidate, groupEntry.getKey()); dude.add(candidate); }
            for (NodeType candidate : other) { groups.put(candidate, byGroup.isEmpty() ? "" : "Other"); dude.add(candidate); }
        }
        return dude;
    }

    private final Map<NodeType, String> groups = new HashMap<>();

    // palette nodes carry thier presets in an enum, so typing "desert" or "snow" should still find them
    private static String presetWords(NodeType nodeType) {
        boolean hasPalette = false;
        // System.out.println("presetWords hasPalette=" + hasPalette);
        for (ParamSpec spec : nodeType.params) hasPalette |= spec.kind == ParamSpec.Kind.PALETTE;
        if (!hasPalette) return "";
        StringBuilder words = new StringBuilder();
        for (ParamSpec spec : nodeType.params) {
            if (spec.kind == ParamSpec.Kind.ENUM) for (String option : spec.options) words.append(' ').append(option);
        }
        return words.toString();
    }


    // first word of the title is the group, "Noise Field" and "Noise Cells" end up together
    private static String first(NodeType nodeType) {
        int spacePos = nodeType.title.indexOf(' ');
        return spacePos > 0 ? nodeType.title.substring(0, spacePos) : nodeType.title;
    }

    private void subHeader(ImDrawList drawList, String name){
        float rowX = ImGui.getCursorScreenPosX();
        float rowY = ImGui.getCursorScreenPosY();
        float rowWidth = ImGui.getContentRegionAvailX();
        ImGui.dummy(rowWidth, 18f);
        drawList.addText(rowX + 18f, rowY + 3f, CosmosColors.secondary(0.6f), name);
        drawList.addLine(rowX + 22f + ImGui.calcTextSize(name).x, rowY + 10f, rowX + rowWidth - 4f, rowY + 10f, CosmosColors.accent(0.35f), 1f);
    }

    private void header(ImDrawList drawList, String name){
        float rowX = ImGui.getCursorScreenPosX();
        float rowY = ImGui.getCursorScreenPosY();
        ImGui.dummy(ImGui.getContentRegionAvailX(), HEAD_H);
        drawList.addCircleFilled(rowX+8f, rowY + HEAD_H - ImGui.getFontSize() * 0.5f - 3f, 3f, catColor(name, 1f), 10);
        drawList.addText(rowX + 18f, rowY + HEAD_H - ImGui.getFontSize() - 3f, catColor(name, 0.95f), name);
    }


    private boolean row(ImDrawList drawList, NodeType type, int index, boolean moved, float rowWidth) {
        float rowX = ImGui.getCursorScreenPosX();
        float rowY = ImGui.getCursorScreenPosY();
        boolean clicked = ChromeButton.invisible("##generatorPaletteRow" + index, rowWidth, ROW_H);
        boolean hovered = ImGui.isItemHovered();
        if (hovered && moved) cursor = index;
        boolean current = index == cursor;

        if (current) {
            drawList.addRectFilled(rowX, rowY, rowX + rowWidth, rowY + ROW_H, CosmosColors.dullBlueSteel(0.28f), 5f);
            drawList.addRect(rowX, rowY, rowX + rowWidth, rowY + ROW_H, CosmosColors.dullBlueSteel(0.70f), 5f, 0, 1f);
        }
        int tint = current ? CosmosColors.text(1f) : CosmosColors.secondary(1f);
        drawList.addText(rowX + 10f, rowY + (ROW_H - ImGui.getFontSize())*0.5f, tint, fit(type.title, rowWidth - 24f));
        if (hovered) {
            StringBuilder tip = new StringBuilder(type.title).append("\nIn: ");
            for (int pinIndex = 0; pinIndex < type.inputs.size(); pinIndex++) tip.append(pinIndex > 0 ? ", " : "").append(type.inputs.get(pinIndex).name);
            if (type.inputs.isEmpty()) tip.append("-");
            tip.append("\nOut: ");
            for (int pinIndex = 0; pinIndex < type.outputs.size(); pinIndex++) tip.append(pinIndex > 0 ? ", " : "").append(type.outputs.get(pinIndex).name);
            if(type.outputs.isEmpty()) tip.append("-");
            ImGui.setTooltip(tip.toString());
        }
        return clicked;
    }
}
