package net.cosmos.editor.core.client.asset;

import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiMouseCursor;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.widget.TextFit;


public class ImageViewer {
    private static final float MIN_ZOOM = 0.02f;
    private static final float MAX_ZOOM = 32f;

    private static final float ZOOM_STEP = 1.15f;

    private static final float CHECKER_SZ = 16f;

    private static final float HUD_H = 50f;

    private int currentTexId = -1;
    private String currentPath = null;
    private float imgW = 0f;
    private float imgH = 0f;
    private int fileByteSize=0;
    private float zoom = 1f;

    private float panX = 0f;
    private float panY = 0f;

    private boolean dragging = false;

    private boolean needsInitialFit = false;

    private static final long COPY_FLASH_DURATION_MS = 900L;
    private long copyFlashStartMs = -1L;

    public void setImage(int texId, String path){
        if (texId == currentTexId){
            currentPath = path;
            return;
        }
        currentTexId = texId;
        currentPath = path;

        CosmosTextureLoader.TexSize size = (texId != -1) ? CosmosTextureLoader.getTexSize(texId) : null;
        imgW = (size != null) ? size.width : 0f;
        imgH = (size != null) ? size.height : 0f;
        fileByteSize = (size != null) ? size.byteSize : 0;
        panX = 0f;
        panY = 0f;
        zoom = 1f;
        needsInitialFit = true;
        copyFlashStartMs = -1L;
    }

    public void resetToNativeSize() {
        if (imgW <= 0f || imgH <= 0f) return;
        zoom = 1f;
        panX = 0f;
        panY = 0f;
    }

    public void render() {
        float availW = ImGui.getContentRegionAvailX();
        float availH = ImGui.getContentRegionAvailY();
        if(availW <= 0f || availH <= 0f) return;
        ImGui.pushStyleColor(ImGuiCol.ChildBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 1.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0f, 0f);
        ImGui.beginChild("##ImageViewerCanvas", availW, availH, false,
                ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse | ImGuiWindowFlags.NoMove);

        ImVec2 winPos = ImGui.getWindowPos();
        float viewportW = ImGui.getContentRegionAvailX();
        float viewportH = ImGui.getContentRegionAvailY();
        float centerX = winPos.x+viewportW*0.5f;
        float centerY=winPos.y + viewportH * 0.5f;
        if(currentTexId == -1 || imgW <= 0f || imgH <= 0f) {
            renderEmptyState(viewportW, viewportH);
            ImGui.endChild();
            ImGui.popStyleVar();
            ImGui.popStyleColor();
            return;
        }
        if(needsInitialFit){
            zoom = computeFitZoom(viewportW, viewportH);
            needsInitialFit = false;
        }

        boolean hovered = ImGui.isWindowHovered();
        ImVec2 mousePos=ImGui.getMousePos();
        boolean overHud = mousePos.y >= winPos.y + viewportH - HUD_H;
        boolean overEdge = mousePos.x <= winPos.x + 8f;
        hovered = hovered && !overHud && !overEdge;
        float wheel = ImGui.getIO().getMouseWheel();
        if (hovered && wheel != 0f) {
            zoomAt(mousePos.x - centerX, mousePos.y - centerY, wheel);
            clampPan(viewportW, viewportH);
        }

        if (hovered && ImGui.isMouseClicked(0)) {
            dragging = true;
        }
        if (dragging){
            if(overEdge) {
                dragging = false;
            } else if (ImGui.isMouseDown(0)) {
                ImGui.setMouseCursor(ImGuiMouseCursor.ResizeAll);
                ImVec2 delta = ImGui.getIO().getMouseDelta();
                panX += delta.x;
                panY += delta.y;
                clampPan(viewportW, viewportH);
            } else{
                dragging = false;
            }
        }

        drawCheckerboard(winPos.x, winPos.y, viewportW, viewportH);
        float drawW = imgW*zoom;
        float drawH = imgH*zoom;
        float imgLeft = centerX + panX-drawW * 0.5f;
        float imgTop = centerY + panY - drawH * 0.5f;
        float imgRight = imgLeft + drawW;
        float imgBottom = imgTop + drawH;

        ImGui.getWindowDrawList().addImage(currentTexId, imgLeft, imgTop, imgRight, imgBottom, 0, 0, 1, 1);

        renderHud(viewportW, viewportH);

        ImGui.endChild();
        ImGui.popStyleVar();
        ImGui.popStyleColor();
    }

    private float computeFitZoom(float viewportW, float viewportH) {
        if (imgW <= 0f || imgH <= 0f || viewportW <= 0f || viewportH <= 0f) return 1f;
        float fit = Math.min(viewportW / imgW, viewportH / imgH);
        // System.out.println("fit: " + fit);
        fit *= 0.92f;
        return Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, fit));
    }

    private void zoomAt(float pointX, float pointY, float scroll) {
        float oldZoom = zoom;
        // float factor = 1f + wheelTicks * 0.1f;
        // pow so evry wheel tick zooms by the same ratio
        float factor = (float) Math.pow(ZOOM_STEP, scroll);
        //System.out.println("factor " + factor);
        float newZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, oldZoom * factor));
        if (newZoom == oldZoom) return;

        float imgPointX = (pointX - panX) / oldZoom;
        float imgPointY = (pointY - panY) / oldZoom;

        panX = pointX - imgPointX*newZoom;
        panY = pointY - imgPointY*newZoom;
        zoom = newZoom;
    }

    private void clampPan(float viewportW, float viewportH) {
        float drawSize = Math.max(imgW, imgH) * zoom;
        float bound=(drawSize * 2f) * 0.5f;

        panX = Math.max(-bound, Math.min(bound, panX));
        panY = Math.max(-bound, Math.min(bound, panY));
    }

    private void drawCheckerboard(float screenX, float screenY, float width, float height) {
        var drawList = ImGui.getWindowDrawList();
        int colA=CosmosColors.u32(CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 1.0f);
        int colB = CosmosColors.u32(CosmosColors.PANEL_R, CosmosColors.PANEL_G, CosmosColors.PANEL_B, 0.35f);
        drawList.addRectFilled(screenX, screenY, screenX + width, screenY+height, colA);

        int cols = (int) Math.ceil(width / CHECKER_SZ);
        int rows = (int) Math.ceil(height / CHECKER_SZ);
        for (int chkRow = 0; chkRow < rows; chkRow++) {
            for(int chkCol = 0; chkCol < cols; chkCol++) {
                if (((chkCol + chkRow) & 1) == 0) continue;
                float cellX=screenX + chkCol * CHECKER_SZ;
                float cellY = screenY + chkRow * CHECKER_SZ;
                //System.out.println("drawCheckerboard cellY " + cellY);
                drawList.addRectFilled(cellX, cellY, Math.min(cellX+CHECKER_SZ, screenX + width), Math.min(cellY + CHECKER_SZ, screenY + height), colB);
            }
        }
    }

    private void drawHudBackdrop(float viewportW, float viewportH, float topY){
        var drawList = ImGui.getWindowDrawList();
        ImVec2 winPos = ImGui.getWindowPos();
        float viewLeft = winPos.x;
        float viewTop = winPos.y + topY;
        float viewRight = winPos.x + viewportW;
        float viewBottom = winPos.y + viewportH;
        drawList.addRectFilled(viewLeft, viewTop, viewRight, viewBottom, CosmosColors.panel(0.55f));
    }

    private void renderEmptyState(float viewportW, float viewportH) {
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.MUTED_R, CosmosColors.MUTED_G, CosmosColors.MUTED_B, 1.0f);
        String hint = "No image open";
        float hintW = ImGui.calcTextSize(hint).x;
        float hintH = ImGui.calcTextSize(hint).y;
        ImGui.setCursorPos((viewportW - hintW)*0.5f, (viewportH-hintH) * 0.5f);
        ImGui.text(hint);
        ImGui.popStyleColor();
    }


    private void renderHud(float viewportW, float viewportH) {
        String sizeLabel = Math.round(zoom*1000f) / 10f + "%  |  " + formatBytes(fileByteSize)
                + "  |  " + (int) imgW + " x " + (int) imgH + "px";

        float pad = 8f;
        float lineGap = 4f;
        float lineH=ImGui.getFontSize();
        float pathY = viewportH - pad-lineH;
        float sizeY = pathY - lineGap - lineH;

        drawHudBackdrop(viewportW, viewportH, sizeY - pad);

        ImGui.setCursorPos(pad, sizeY);
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 0.9f);
        ImGui.text(sizeLabel);
        ImGui.popStyleColor();

        float btnW = 68f, btnH = 22f;
        ImGui.setCursorPos(viewportW - btnW-pad, sizeY - (btnH - lineH)*0.5f);
        ImGui.pushStyleColor(ImGuiCol.Button, CosmosColors.PANEL_R, CosmosColors.PANEL_G, CosmosColors.PANEL_B, 0.75f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.80f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 4f);
        if (ImGui.button("100%##nativeZoom", btnW, btnH)){
            resetToNativeSize();
        }
        ImGui.popStyleVar();
        ImGui.popStyleColor(3);
        renderPathRow(pad, pathY, viewportW);
    }

    private void renderPathRow(float pad, float pathY, float viewportW) {
        if (currentPath == null || currentPath.isEmpty()) return;


        float copyBtnSz = 20f;
        float gap = 6f;
        float maxTw = viewportW - pad * 2f - copyBtnSz - gap;

        String display=TextFit.truncate(currentPath, maxTw);
        ImGui.setCursorPos(pad, pathY);
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.MUTED_R, CosmosColors.MUTED_G, CosmosColors.MUTED_B, 0.95f);
        ImGui.text(display);
        ImGui.popStyleColor();

        float flashT = 0f;
        if (copyFlashStartMs >= 0L){
            long elapsed = System.currentTimeMillis() - copyFlashStartMs;
            if (elapsed >= COPY_FLASH_DURATION_MS){
                copyFlashStartMs = -1L;
            } else {
                flashT = 1f - (elapsed / (float) COPY_FLASH_DURATION_MS);
            }
        }
        float btnX = pad + ImGui.calcTextSize(display).x + gap;
        ImGui.setCursorPos(btnX, pathY - (copyBtnSz - ImGui.getFontSize()) * 0.5f);

        if (flashT > 0f) {
            ImGui.pushStyleColor(ImGuiCol.Button, CosmosColors.DULL_PURPLE_R, CosmosColors.DULL_PURPLE_G, CosmosColors.DULL_PURPLE_B, 0.30f + flashT * 0.35f);
        }else{
            ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        }
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.35f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 4f);

        float btnScreenX = ImGui.getCursorScreenPosX();
        float btnScreenY = ImGui.getCursorScreenPosY();
        boolean clicked = ImGui.button("##copyImagePath", copyBtnSz, copyBtnSz);


        int copyTex = CosmosTextureLoader.getIcon("copy");
        float[] copyTexUv = CosmosTextureLoader.uv("copy");
        if (copyTex != -1) {
            int tint = flashT > 0f
                    ? CosmosColors.dullPurple(1.0f)
                    : CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
            float inset = 3f;
            ImGui.getWindowDrawList().addImage(copyTex,
                    btnScreenX+inset, btnScreenY + inset,
                    btnScreenX + copyBtnSz - inset, btnScreenY+copyBtnSz - inset,
                    copyTexUv[0], copyTexUv[1], copyTexUv[2], copyTexUv[3], tint);
        }

        ImGui.popStyleVar();
        ImGui.popStyleColor(3);

        if (clicked){
            ImGui.setClipboardText(currentPath);
            copyFlashStartMs = System.currentTimeMillis();
        }
    }

    private static String formatBytes(int bytes){
        if (bytes <= 0) return "0 KB";
        if (bytes < 1024) return bytes + " B";
        float kb=bytes / 1024f;
        if (kb < 1024f) return Math.round(kb * 10f) / 10f + " KB";
        float mb = kb / 1024f;
        return Math.round(mb * 10f) / 10f + " MB";
    }
}
