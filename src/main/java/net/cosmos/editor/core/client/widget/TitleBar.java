package net.cosmos.editor.core.client.widget;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiInputTextFlags;
import imgui.flag.ImGuiKey;
import imgui.flag.ImGuiStyleVar;
import imgui.type.ImString;
import java.util.function.Consumer;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.widget.row.RowPanel;

public final class TitleBar<T> {








    private RowPanel panel;
    private JsonEditorPanel<T> json;
    private final String iconName;
    private String backId;
    private String jsonId;
    private final String renameFieldId;
    private final String renameBtnId;
    private final Consumer<String> rename;
    private Runnable jsonClosed;
    private ImString buffer = new ImString(96);

    private boolean renaming=false;
    private boolean jsonOn = false;

    public TitleBar(RowPanel panel, JsonEditorPanel<T> json, String iconName, String idPrefix,
                    Consumer<String> rename, Runnable jsonClosed){
        this.panel = panel;
        this.json = json;
        this.iconName = iconName;
        this.backId = "##" + idPrefix + "Back";
        this.jsonId = "##" + idPrefix + "JsonBtn";
        this.renameFieldId = "##" + idPrefix + "TitleRename";
        this.renameBtnId = "##" + idPrefix + "RenameBtn";
        this.rename = rename;
        this.jsonClosed = jsonClosed;
    }

    public boolean jsonOn() {
        return jsonOn;
    }

    public void reset(){
        renaming = false;
        jsonOn = false;
    }

    private void commit(){
        String name=buffer.get().trim();
        if(!name.isEmpty()) rename.accept(name);
        renaming = false;
    }

    private static void flatButtonColors(){
        ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        hoverColors();
    }

    private static void hoverColors(){
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.30f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.50f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 5f);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 0f, 0f);
    }

    private static void icon(String name, float iconX, float iconY, int tint) {
        int iconTex = CosmosTextureLoader.getIcon(name);
        float[] iconUv = CosmosTextureLoader.uv(name);
        if (iconTex == -1) return;
        float iconLeft = iconX+(RowPanel.renameButtonSize() - RowPanel.renameIconSize()) * 0.5f;
        float iconTop = iconY + (RowPanel.renameButtonSize() - RowPanel.renameIconSize()) * 0.5f;
        ImGui.getWindowDrawList().addImage(iconTex, iconLeft, iconTop, iconLeft + RowPanel.renameIconSize(), iconTop + RowPanel.renameIconSize(), iconUv[0], iconUv[1], iconUv[2], iconUv[3], tint);
    }

    public boolean render(T target, String name, Runnable onBack) {
        float startX = ImGui.getCursorScreenPosX();
        float startY = ImGui.getCursorScreenPosY();
        var drawList = ImGui.getWindowDrawList();

        flatButtonColors();

        float backY = startY + (RowPanel.titleRowHeight() - RowPanel.backButtonSize()) * 0.5f;
        ImGui.setCursorScreenPos(startX + RowPanel.contentX(), backY);
        boolean backClicked = ImGui.button(backId, RowPanel.backButtonSize(), RowPanel.backButtonSize());
        int arrowCol = CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
        float backCenterX = startX + RowPanel.contentX() + RowPanel.backButtonSize() * 0.5f;
        float backCenterY = backY+RowPanel.backButtonSize() * 0.5f;
        float half = RowPanel.backButtonSize() * 0.19f;
        drawList.addLine(backCenterX + half * 0.7f, backCenterY - half, backCenterX - half * 0.7f, backCenterY, arrowCol, 2f);
        drawList.addLine(backCenterX - half * 0.7f, backCenterY, backCenterX + half * 0.7f, backCenterY + half, arrowCol, 2f);
        if (ImGui.isItemHovered()) ImGui.setTooltip("Back");
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(3);
        if(backClicked && onBack != null) {
            onBack.run();
            return true;
        }

        float iconX = startX + RowPanel.contentX() + RowPanel.backButtonSize() + RowPanel.gap();
        int iconTex = CosmosTextureLoader.getIcon(iconName);
        float[] iconTexUv = CosmosTextureLoader.uv(iconName);
        float iconY = startY + (RowPanel.titleRowHeight() - RowPanel.iconSize()) * 0.5f;
        if (iconTex != -1) {
            drawList.addImage(iconTex, iconX, iconY, iconX + RowPanel.iconSize(), iconY + RowPanel.iconSize(),
                    iconTexUv[0], iconTexUv[1], iconTexUv[2], iconTexUv[3], CosmosColors.dullBlueSteel(1.0f));
        }
        float rightEdge = startX + ImGui.getContentRegionAvailX();
        // System.out.println("rightEdge: " + rightEdge);
        float renameBtnX = rightEdge - RowPanel.renameButtonSize();
        float renameBtnY = startY + (RowPanel.titleRowHeight() - RowPanel.renameButtonSize()) * 0.5f;
        float jsonToolbarW = jsonOn ? JsonEditorPanel.toolbarWidth() + RowPanel.gap() : 0f;
        float jsonBtnX = renameBtnX - RowPanel.renameButtonSize() - RowPanel.gap()-jsonToolbarW;
        float jsonBtnY=renameBtnY;


        if (jsonOn){
            float toolbarBtnSz = JsonEditorPanel.toolbarButtonSize();
            // System.out.println("toolbarBtnSz: " + toolbarBtnSz);
            float toolbarY = renameBtnY + (RowPanel.renameButtonSize()-toolbarBtnSz) * 0.5f;
            json.renderToolbarButtons(target, jsonBtnX + RowPanel.renameButtonSize() + RowPanel.gap(), toolbarY);
        }
        ImGui.setCursorScreenPos(jsonBtnX, jsonBtnY);
        if(jsonOn){
            ImGui.pushStyleColor(ImGuiCol.Button, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.45f);
            hoverColors();
        } else{
            flatButtonColors();
        }
        boolean jsonClicked = ImGui.button(jsonId, RowPanel.renameButtonSize(), RowPanel.renameButtonSize());
        int jsonTint = jsonOn
                ? CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f)
                : CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
        icon(jsonOn ? "editor" : "json", jsonBtnX, jsonBtnY, jsonTint);
        if(ImGui.isItemHovered()) ImGui.setTooltip(jsonOn ? "Back to editor" : "Edit as JSON");
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(3);

        if(jsonClicked){
            jsonOn = !jsonOn;
            if (jsonOn) {
                json.refreshFromTarget(target);
            } else {
                if (jsonClosed != null) jsonClosed.run();
                renaming = false;
            }
        }

        float nameX = iconX + RowPanel.iconSize() + RowPanel.gap();
        float nameAreaRight = jsonBtnX - RowPanel.gap();
        float nameAreaW = Math.max(20f, nameAreaRight - nameX);

        if(renaming){
            float fieldH = ImGui.getFontSize() + 6f;
            float fieldY = startY + (RowPanel.titleRowHeight() - fieldH) * 0.5f;
            ImGui.setCursorScreenPos(nameX, fieldY);
            ImGui.pushItemWidth(nameAreaW);
            panel.themedFrameColors();
            boolean committed = ImGui.inputText(renameFieldId, buffer,
                    ImGuiInputTextFlags.EnterReturnsTrue | ImGuiInputTextFlags.AutoSelectAll);
            panel.popThemedFrameColors();
            ImGui.popItemWidth();

            boolean cancelled = ImGui.isKeyPressed(ImGuiKey.Escape);
            boolean clickedOutside = !ImGui.isItemHovered() && ImGui.isMouseClicked(0);
            if (committed){
                commit();
            }else if (cancelled || clickedOutside) {
                renaming = false;
            }
        } else{
            String shown = (name != null && !name.isEmpty()) ? name : "(unnamed)";
            float nameY=startY + (RowPanel.titleRowHeight() - ImGui.getFontSize()) * 0.5f;
            ImGui.setCursorScreenPos(nameX, nameY);
            ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
            ImGui.pushTextWrapPos(nameAreaRight);
            ImGui.text(shown);
            ImGui.popTextWrapPos();
            ImGui.popStyleColor();
        }

        ImGui.setCursorScreenPos(renameBtnX, renameBtnY);
        flatButtonColors();
        boolean renameClicked = ImGui.button(renameBtnId, RowPanel.renameButtonSize(), RowPanel.renameButtonSize());
        icon("rename", renameBtnX, renameBtnY, CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f));
        if (ImGui.isItemHovered()) ImGui.setTooltip("Rename");
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(3);

        // clicking the pen again commits, so you dont need enter
        if (renameClicked) {
            if (renaming){
                commit();
            } else {
                buffer.set(name != null ? name : "");
                renaming=true;
            }
        }

        ImGui.setCursorScreenPos(startX, startY + RowPanel.titleRowHeight());
        return false;
    }
}
