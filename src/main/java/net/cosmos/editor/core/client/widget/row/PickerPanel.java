package net.cosmos.editor.core.client.widget.row;

import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import imgui.type.ImString;
import net.cosmos.editor.core.client.asset.ShardViewer;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.theme.EditorScale;
import net.cosmos.editor.core.client.widget.RegistryIds;
import net.cosmos.editor.core.client.widget.RowIds;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

public abstract class PickerPanel extends SectionPanel {


    protected static final float DIMENSION_PICKER_W = 320f;
    protected ImString dimensionPickerFilter = new ImString(128);
    protected static float assetIconSize() { return EditorScale.px(13f); }
    protected static float clearIconSize() { return EditorScale.px(15f); }
    protected static final float PREVIEW_POPUP_PAD = 8f;
    protected static final float PREVIEW_POPUP_SCREEN_MARGIN=4f;
    protected static final float SHARD_PREVIEW_SZ=180f;
    protected static final float PREVIEW_CHECKER_SZ = 10f;
    protected static final String BIOME_PICKER_POPUP_ID = "##planetEditorBiomePickerPopup";
    protected final ImString biomePickerFilter = new ImString(128);

    protected PickerPanel(float valueColX, String previewId, UniverseWorkspace workspace){
        super(valueColX, previewId, workspace);
    }

    protected boolean dimensionSelectButton(String widgetId, float width, float height, boolean filled, String current) {
        return selectButton(widgetId, width, height, filled, current, "Select dimension...", "dimension");
    }

    protected boolean selectButton(String widgetId, float width, float height, boolean filled, String current, String placeholder, String chevronIconName) {
        float startX = ImGui.getCursorScreenPosX();
        float startY = ImGui.getCursorScreenPosY();

        if(filled){
            ImGui.pushStyleColor(ImGuiCol.Button, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.45f);
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.65f);
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.80f);
            ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.85f);
        }else{
            ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.35f);
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
            ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
        }
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 5f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 1.1f);

        boolean clicked = ImGui.button(widgetId, width, height);
        var drawList = ImGui.getWindowDrawList();
        String display = filled ? current : placeholder;
        int textCol=filled
                ? CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f)
                : CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);

        int chevronTex=CosmosTextureLoader.getIcon(chevronIconName);
        float[] chevUv = CosmosTextureLoader.uv(chevronIconName);
        float chevSz=clearIconSize();
        // System.out.println("chevronSz: " + chevronSz);
        float chevronPad = rowPad();
        float textX=startX+rowPad();
        float textY = startY + (height - ImGui.getFontSize()) * 0.5f;

        drawList.pushClipRect(startX, startY, startX + width, startY + height, true);
        drawList.addText(textX, textY, textCol, display);
        drawList.popClipRect();

        if(chevronTex != -1) {
            float chevronX = startX + width - chevronPad - chevSz;
            float chevronY = startY + (height - chevSz) * 0.5f;
            drawList.addImage(chevronTex, chevronX, chevronY, chevronX + chevSz, chevronY + chevSz, chevUv[0], chevUv[1], chevUv[2], chevUv[3], textCol);
        }


        ImGui.popStyleVar(2);
        ImGui.popStyleColor(4);
        return clicked;
    }

    protected void dimensionPickerPopup(String popupId, Consumer<String> onPick,
                                      Supplier<String> curVal){
        ImGui.pushStyleColor(ImGuiCol.PopupBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.98f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.80f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 8f);
        ImGui.pushStyleVar(ImGuiStyleVar.PopupBorderSize, 1.4f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 10f, 10f);
        if (ImGui.beginPopup(popupId)){
            ImGui.setNextItemWidth(DIMENSION_PICKER_W);
            themedFrameColors();
            if(ImGui.isWindowAppearing()) ImGui.setKeyboardFocusHere();
            ImGui.inputTextWithHint("##planetEditorDimensionFilter", "Search dimensions...", dimensionPickerFilter);
            popThemedFrameColors();
            String filter = dimensionPickerFilter.get().trim().toLowerCase(Locale.ROOT);
            String current = curVal.get();

            ImGui.pushStyleColor(ImGuiCol.ChildBg, 0f, 0f, 0f, 0f);
            ImGui.beginChild("##planetEditorDimensionList", DIMENSION_PICKER_W, 260f, false);

            if (current != null && !current.isBlank() && dimensionPickerEntry("Clear")) {
                onPick.accept(null);
                ImGui.closeCurrentPopup();
            }

            boolean exact = false;
            for(String dimensionId : RegistryIds.dimensions()) {
                if (!filter.isEmpty() && !dimensionId.toLowerCase(Locale.ROOT).contains(filter)) continue;
                if (dimensionId.equalsIgnoreCase(filter)) exact = true;

                if(dimensionPickerEntry(dimensionId)){
                    onPick.accept(dimensionId);
                    ImGui.closeCurrentPopup();
                }
            }
            if (!filter.isEmpty() && !exact){
                String typed = dimensionPickerFilter.get().trim();
                if(dimensionPickerEntry("Add \"" + typed + "\"")) {
                    onPick.accept(typed);
                    ImGui.closeCurrentPopup();
                }
            }
            ImGui.endChild();
            ImGui.popStyleColor();
            ImGui.endPopup();
        }
        ImGui.popStyleVar(3);
        ImGui.popStyleColor(2);
    }

    protected boolean dimensionPickerEntry(String label) {
        float rowH = rowHeight() - 6f;
        float rowW = ImGui.getContentRegionAvailX();
        float rowX=ImGui.getCursorScreenPosX();
        float rowY = ImGui.getCursorScreenPosY();

        boolean hovered=ImGui.isMouseHoveringRect(rowX, rowY, rowX + rowW, rowY + rowH);
        var drawList = ImGui.getWindowDrawList();
        if(hovered) {
            drawList.addRectFilled(rowX, rowY, rowX + rowW, rowY + rowH, CosmosColors.dullBlueSteel(0.30f), ROW_ROUNDING);
        }
        int iconTex = CosmosTextureLoader.getIcon("dimension");
        float[] iconTexUv=CosmosTextureLoader.uv("dimension");
        float textX = rowX + rowPad();
        if(iconTex != -1){
            float iconTop=rowY + (rowH - assetIconSize()) * 0.5f;
            drawList.addImage(iconTex, rowX + rowPad(), iconTop, rowX + rowPad() + assetIconSize(), iconTop+assetIconSize(),
                    iconTexUv[0], iconTexUv[1], iconTexUv[2], iconTexUv[3], CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f));
            textX = rowX + rowPad() + assetIconSize() + gap();
        }
        float textY = rowY + (rowH-ImGui.getFontSize()) * 0.5f;
        drawList.addText(textX, textY, CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f), label);

        ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0f, 0f, 0f, 0f);
        boolean clicked=ImGui.invisibleButton(RowIds.uid("##planetEditorDimensionEntry_", label), rowW, rowH);
        ImGui.popStyleColor(3);
        ImGui.dummy(0f, 2f);
        return clicked;
    }

    protected boolean assetClearButton(String widgetId, float width, float height, boolean showView, boolean hasPath, String path, String label) {
        float startX = ImGui.getCursorScreenPosX();
        float startY = ImGui.getCursorScreenPosY();

        boolean filled = hasPath;
        boolean showThumb = showView && filled;
        int previewTex = -1;
        CosmosTextureLoader.TexSize size=null;
        if (showThumb){
            int colon = path.indexOf(':');
            String namespace = colon >= 0 ? path.substring(0, colon) : "cosmos";
            String texPath = colon >= 0 ? path.substring(colon + 1) : path;
            previewTex = CosmosTextureLoader.loadPreviewTexture(namespace, texPath, "PlanetEditorPanel.assetPathRow");
            if (previewTex != -1) size = CosmosTextureLoader.getTexSize(previewTex);
        }
        if(filled) {
            ImGui.pushStyleColor(ImGuiCol.Button, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.75f);
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.90f);
            ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.85f);
        }else{
            ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.35f);
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
            ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
        }
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 5f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 1.1f);

        boolean clicked = ImGui.button(widgetId, width, height);
        boolean hovered = ImGui.isItemHovered();
        var drawList = ImGui.getWindowDrawList();

        String iconName = filled ? (showView ? "image" : "shard") : "select";
        int iconTex = CosmosTextureLoader.getIcon(iconName);
        float[] iconTexUv = CosmosTextureLoader.uv(iconName);
        if (iconTex != -1) {
            int tint;
            if (filled) {
                tint=CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
            } else {
                tint = hovered
                        ? CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f)
                        : CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
            }
            float centerX = startX + width * 0.5f;
            float centerY = startY + height * 0.5f;
            float clearLeft = centerX - clearIconSize() * 0.5f;
            float clearTop = centerY-clearIconSize() * 0.5f;
            drawList.addImage(iconTex, clearLeft, clearTop, clearLeft + clearIconSize(), clearTop + clearIconSize(),
                    iconTexUv[0], iconTexUv[1], iconTexUv[2], iconTexUv[3], tint);
        }
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(4);
        if (hovered && showThumb){
            renderAssetPreviewPopup(widgetId, startX, startY, width, path, previewTex, size);
        } else if(hovered && filled && !showView) {
            renderShardHoverPreviewPopup(startX, startY, width, path);
        }

        return clicked;
    }


    protected void renderAssetPreviewPopup(String popupId, float btnX, float btnY, float btnW,
                                         String path, int previewTexture, CosmosTextureLoader.TexSize size) {
        float maxW = 260f, maxH = 200f;
        float srcW = size.width, srcH = size.height;


        float fitScale=Math.min(maxW / srcW, maxH / srcH);
        float drawW = srcW*fitScale;
        float drawH = srcH*fitScale;
        // System.out.println("drawH: " + drawH);
        float panelW = drawW + PREVIEW_POPUP_PAD*2f;
        float panelH = drawH + PREVIEW_POPUP_PAD * 2f;

        float panelX = btnX+(btnW - panelW) * 0.5f;
        float panelY = btnY-panelH - 8f;

        ImVec2 display = ImGui.getIO().getDisplaySize();
        panelX=Math.max(PREVIEW_POPUP_SCREEN_MARGIN,
                Math.min(panelX, display.x - panelW - PREVIEW_POPUP_SCREEN_MARGIN));
        if (panelY < PREVIEW_POPUP_SCREEN_MARGIN) panelY = btnY + ImGui.getFrameHeight()+8f;
        panelY = Math.max(PREVIEW_POPUP_SCREEN_MARGIN,
                Math.min(panelY, display.y - panelH - PREVIEW_POPUP_SCREEN_MARGIN));

        var drawList = ImGui.getForegroundDrawList();
        drawList.addRectFilled(panelX, panelY, panelX + panelW, panelY+panelH,
                CosmosColors.u32(CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.97f), 8f);
        drawList.addRect(panelX, panelY, panelX + panelW, panelY + panelH,
                CosmosColors.dullBlueSteel(0.85f), 8f, 0, 1.4f);

        float imgX = panelX + PREVIEW_POPUP_PAD;
        float imgY = panelY + PREVIEW_POPUP_PAD;

        drawPreviewCheckerBackdrop(drawList, imgX, imgY, drawW, drawH);
        drawList.addImage(previewTexture, imgX, imgY, imgX + drawW, imgY + drawH, 0, 0, 1, 1);
        drawList.addRect(imgX, imgY, imgX + drawW, imgY + drawH, CosmosColors.dullBlueSteel(0.55f), 0f, 0, 1f);
    }

    protected void renderShardHoverPreviewPopup(float btnX, float btnY, float btnW, String path){
        float drawW = SHARD_PREVIEW_SZ, drawH = SHARD_PREVIEW_SZ;
        float panelW = drawW + PREVIEW_POPUP_PAD * 2f;
        float panelH = drawH+PREVIEW_POPUP_PAD*2f;
        float panelX = btnX + (btnW - panelW) * 0.5f;
        //System.out.println(panelX);
        float panelY = btnY - panelH - 8f;
        ImVec2 display = ImGui.getIO().getDisplaySize();
        panelX = Math.max(PREVIEW_POPUP_SCREEN_MARGIN,
                Math.min(panelX, display.x - panelW-PREVIEW_POPUP_SCREEN_MARGIN));
        if(panelY < PREVIEW_POPUP_SCREEN_MARGIN) panelY=btnY + ImGui.getFrameHeight() + 8f;
        panelY = Math.max(PREVIEW_POPUP_SCREEN_MARGIN,
                Math.min(panelY, display.y - panelH-PREVIEW_POPUP_SCREEN_MARGIN));
        var drawList = ImGui.getForegroundDrawList();
        drawList.addRectFilled(panelX, panelY, panelX + panelW, panelY + panelH,
                CosmosColors.u32(CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.97f), 8f);
        drawList.addRect(panelX, panelY, panelX + panelW, panelY + panelH,
                CosmosColors.dullBlueSteel(0.85f), 8f, 0, 1.4f);

        float imgX = panelX + PREVIEW_POPUP_PAD;
        float imgY = panelY + PREVIEW_POPUP_PAD;

        int previewTexture = ShardViewer.renderHoverPreview(path, drawW, drawH);
        if(previewTexture != -1){
            drawList.addImage(previewTexture, imgX, imgY, imgX + drawW, imgY + drawH, 0, 0, 1, 1);
        }else{
            String hint = "Model not found";
            float hintW = ImGui.calcTextSize(hint).x;
            drawList.addText(imgX + (drawW-hintW) * 0.5f, imgY + (drawH-ImGui.getFontSize()) * 0.5f,
                    CosmosColors.muted(1.0f), hint);
        }
        drawList.addRect(imgX, imgY, imgX + drawW, imgY + drawH, CosmosColors.dullBlueSteel(0.55f), 0f, 0, 1f);
    }

    // checker behind the preview so transparent textures stay readable
    protected void drawPreviewCheckerBackdrop(imgui.ImDrawList drawList, float screenX, float screenY, float width, float height) {
        int light = CosmosColors.u32(CosmosColors.PANEL_R, CosmosColors.PANEL_G, CosmosColors.PANEL_B, 1.0f);
        int dark = CosmosColors.u32(CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 1.0f);
        drawList.pushClipRect(screenX, screenY, screenX + width, screenY + height, true);
        int cols = (int) Math.ceil(width / PREVIEW_CHECKER_SZ) + 1;
        int rows = (int) Math.ceil(height / PREVIEW_CHECKER_SZ) + 1;
        for(int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++){
                // plain checkerboard behind transparent previews, the +1 on cols / rows covers the half tile at the edge
                boolean isLight = ((row + col) % 2) == 0;
                float chkX = screenX + col * PREVIEW_CHECKER_SZ;
                float chkY = screenY + row*PREVIEW_CHECKER_SZ;
                drawList.addRectFilled(chkX, chkY, chkX + PREVIEW_CHECKER_SZ, chkY + PREVIEW_CHECKER_SZ, isLight ? light : dark);
            }
        }
        drawList.popClipRect();
    }

    protected boolean biomePickerEntry(String label) {
        float rowH = rowHeight() - 6f;
        float rowW = ImGui.getContentRegionAvailX();
        float rowX = ImGui.getCursorScreenPosX();
        float rowY = ImGui.getCursorScreenPosY();
        boolean hovered = ImGui.isMouseHoveringRect(rowX, rowY, rowX + rowW, rowY + rowH);
        var drawList = ImGui.getWindowDrawList();
        if(hovered){
            drawList.addRectFilled(rowX, rowY, rowX + rowW, rowY+rowH, CosmosColors.dullBlueSteel(0.30f), ROW_ROUNDING);
        }

        int iconTex = CosmosTextureLoader.getIcon("biome");
        float[] iconTexUv = CosmosTextureLoader.uv("biome");
        float textX = rowX + rowPad();
        if (iconTex != -1){
            float iconTop = rowY + (rowH-assetIconSize())*0.5f;
            drawList.addImage(iconTex, rowX+rowPad(), iconTop, rowX + rowPad() + assetIconSize(), iconTop + assetIconSize(),
                    iconTexUv[0], iconTexUv[1], iconTexUv[2], iconTexUv[3], CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f));
            textX = rowX + rowPad() + assetIconSize() + gap();
        }
        float textY = rowY + (rowH - ImGui.getFontSize()) * 0.5f;
        drawList.addText(textX, textY, CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f), label);

        ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0f, 0f, 0f, 0f);
        boolean clicked = ImGui.invisibleButton(RowIds.uid("##planetEditorBiomeEntry_", label), rowW, rowH);
        ImGui.popStyleColor(3);
        ImGui.dummy(0f, 2f);
        return clicked;
    }

    protected void openBiomePicker(){
        biomePickerFilter.set("");
        ImGui.openPopup(BIOME_PICKER_POPUP_ID);
    }

    protected boolean assetIconButton(String buttonId, String iconName, String tooltip) {
        return assetIconButton(buttonId, iconName, tooltip, true);
    }

    protected boolean assetIconButton(String widgetId, String iconName, String tooltip, boolean enabled){
        float startX = ImGui.getCursorScreenPosX();
        float startY = ImGui.getCursorScreenPosY();
        ImGui.pushStyleColor(ImGuiCol.Button, CosmosColors.PANEL_R, CosmosColors.PANEL_G, CosmosColors.PANEL_B, 0.85f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.80f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.ACCENT_R, CosmosColors.ACCENT_G, CosmosColors.ACCENT_B, 0.90f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 4f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 1.1f);

        boolean hovered = ImGui.isMouseHoveringRect(startX, startY, startX + ImGui.getFrameHeight(), startY + ImGui.getFrameHeight());
        boolean clicked = ImGui.button(widgetId, ImGui.getFrameHeight(), ImGui.getFrameHeight()) && enabled;

        int iconTex = CosmosTextureLoader.getIcon(iconName);
        float[] iconTexUv = CosmosTextureLoader.uv(iconName);
        if (iconTex != -1) {
            int tint;
            if(!enabled) tint = CosmosColors.u32(CosmosColors.MUTED_R, CosmosColors.MUTED_G, CosmosColors.MUTED_B, 1.0f);
            else if(hovered) tint = CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
            else tint = CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
            float inset=(ImGui.getFrameHeight() - assetIconSize()) * 0.5f;
            ImGui.getWindowDrawList().addImage(iconTex,
                    startX + inset, startY + inset,
                    startX+inset+assetIconSize(), startY + inset + assetIconSize(),
                    iconTexUv[0], iconTexUv[1], iconTexUv[2], iconTexUv[3], tint);
        }

        if(hovered && enabled) ImGui.setTooltip(tooltip);

        ImGui.popStyleVar(2);
        ImGui.popStyleColor(4);
        return clicked;
    }
}
