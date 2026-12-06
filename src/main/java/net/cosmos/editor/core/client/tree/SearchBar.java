package net.cosmos.editor.core.client.tree;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import imgui.type.ImString;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.theme.EditorScale;

import java.util.Locale;

public final class SearchBar {

    private static final float HEIGHT = 30f;
    private static final float ICON_SZ = 15f;
    private static final float PAD_X = 8f;
    private static final float GAP = 6f;

    private String searchWidgetId;
    private final boolean trim;
    private final ImString buffer = new ImString(64);
    private String query = "";

    public SearchBar(String searchId, boolean trim) {
        this.searchWidgetId = searchId;
        this.trim = trim;
    }

    public String query() {
        return query;
    }

    public boolean active() {
        return !query.isEmpty();
    }

    public boolean matches(String text) {
        return query.isEmpty() || text.toLowerCase(Locale.ROOT).contains(query);
    }

    public void render() {
        float avail = ImGui.getContentRegionAvailX();
        ImGui.pushStyleColor(ImGuiCol.FrameBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.92f);
        ImGui.pushStyleColor(ImGuiCol.FrameBgHovered, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.98f);
        ImGui.pushStyleColor(ImGuiCol.FrameBgActive, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 1.00f);
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.45f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 6f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 1.1f);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, PAD_X + EditorScale.px(ICON_SZ) + GAP, (HEIGHT - ImGui.getFontSize())*0.5f);
        float fieldX = ImGui.getCursorScreenPosX();
        float fieldY = ImGui.getCursorScreenPosY();

        ImGui.pushItemWidth(avail);
        ImGui.inputTextWithHint(searchWidgetId, "Search...", buffer);
        ImGui.popItemWidth();
        ImGui.popStyleVar(3);
        ImGui.popStyleColor(5);
        int iconTex = CosmosTextureLoader.getIcon("search");
        // if (iconTexture > 0) System.out.println("render got iconTexture");
        float[] iconUv = CosmosTextureLoader.uv("search");
        if (iconTex != -1) {
            float iconTop = fieldY + (HEIGHT - EditorScale.px(ICON_SZ)) * 0.5f;
            float iconLeft = fieldX+PAD_X;
            int tint = CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
            ImGui.getWindowDrawList().addImage(iconTex, iconLeft, iconTop, iconLeft + EditorScale.px(ICON_SZ), iconTop+EditorScale.px(ICON_SZ), iconUv[0], iconUv[1], iconUv[2], iconUv[3], tint);
        }

        String raw = buffer.get().toLowerCase(Locale.ROOT);
        query = trim ? raw.trim() : raw;
    }
}
