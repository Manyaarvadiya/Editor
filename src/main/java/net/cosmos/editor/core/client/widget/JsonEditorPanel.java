package net.cosmos.editor.core.client.widget;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.text.JsonTextEditor;


public final class JsonEditorPanel<T> {
    private static final float APPLY_BTN_H = 30f;
    private static final float FOOTER_GAP = 8f;
    private static final float ERROR_BOX_H=120f;

    private static final float EDITOR_INSET=4f;

    private static final float TOOLBAR_BTN_SZ=22f;
    private static final float TOOLBAR_ICON_SZ=16f;
    private static final float TOOLBAR_GAP = 6f;

    private static final long FLASH_DURATION_MS=1800L;
    private static final float FLASH_GREEN_R = 0.16f, FLASH_GREEN_G = 0.46f, FLASH_GREEN_B = 0.28f;
    private static final float FLASH_RED_R = 0.52f, FLASH_RED_G = 0.14f, FLASH_RED_B = 0.14f;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final JsonTextEditor textEditor = new JsonTextEditor();
    private Function<T, JsonObject> toJson;
    private BiConsumer<T, JsonObject> fromJson;

    private String errorMessage = null;

    private String snapshotText = "";

    private boolean snapshotCaptured = false;

    private long flashStartMs = 0L;
    private boolean flashWasSuccess = false;

    private long copyFlashStartMs = 0L;

    public JsonEditorPanel(Function<T, JsonObject> toJson, BiConsumer<T, JsonObject> fromJson) {
        this.toJson = toJson;
        this.fromJson = fromJson;
    }

    public void captureSnapshot(T target) {
        snapshotText = target == null ? "" : GSON.toJson(toJson.apply(target));
        snapshotCaptured = true;
    }

    public void resetToTarget(T target){
        errorMessage = null;
        flashStartMs = 0L;
        textEditor.setText(snapshotText);
    }

    public void refreshFromTarget(T target) {
        errorMessage=null;
        flashStartMs = 0L;
        String text = target == null ? "" : GSON.toJson(toJson.apply(target));
        textEditor.setText(text);
        if (!snapshotCaptured) captureSnapshot(target);
    }

    public void copyToClipboard(){
        ImGui.setClipboardText(textEditor.getText());
        copyFlashStartMs=System.currentTimeMillis();
    }

    public boolean apply(T target){
        if(target == null) return false;
        try {
            JsonObject parsed = GSON.fromJson(textEditor.getText(), JsonObject.class);
            if (parsed == null) {
                errorMessage = "Empty or invalid JSON document";
                startFlash(false);
                return false;
            }
            fromJson.accept(target, parsed);
            errorMessage=null;
            startFlash(true);
            return true;
        } catch (JsonParseException err) {
            errorMessage = cleanErrorMessage(err);
            startFlash(false);
            return false;
        } catch (Exception ex) {
            errorMessage = cleanErrorMessage(ex);
            startFlash(false);
            return false;
        }
    }

    private void startFlash(boolean success){
        flashStartMs = System.currentTimeMillis();
        flashWasSuccess = success;
    }


    // 1 at the start, 0 when it ends, linear on purpose
    private static float flashStrength(long startMs) {
        if (startMs == 0L) return 0f;
        long elapsed=System.currentTimeMillis() - startMs;
        if (elapsed >= FLASH_DURATION_MS) return 0f;
        return 1f-(elapsed / (float) FLASH_DURATION_MS);
    }

    private static final Pattern GSON_LOCATION_SUFFIX =
            Pattern.compile("\\s+at line (\\d+) column (\\d+) path \\S+\\s*$");

    private String cleanErrorMessage(Exception parseErr) {
        String rawMessage=parseErr.getMessage();
        if (rawMessage == null) return parseErr.getClass().getSimpleName();

        Throwable cause = parseErr.getCause();
        String source = (cause != null && cause.getMessage() != null) ? cause.getMessage() : rawMessage;

        Matcher locationMatcher = GSON_LOCATION_SUFFIX.matcher(source);
        if(!locationMatcher.find()){
            Integer line = locateFieldLine(source);
            return line != null ? source + " (line " + line + ")" : source + " (line 1)";
        }

        String message = source.substring(0, locationMatcher.start()).trim();
        // System.out.println(message);
        int reportedLine = Integer.parseInt(locationMatcher.group(1));
        // the line gson reports is one too far for our text, so -1
        int fixedLine=Math.max(1, reportedLine - 1);
        return message + " (line " + fixedLine + ")";
    }

    // no location in the message? best effort, find the first quoted field name in the text
    private static final Pattern QUOTED_FIELD=Pattern.compile("\"([a-zA-Z0-9_]+)\"");

    private Integer locateFieldLine(String message) {
        Matcher fieldMatcher = QUOTED_FIELD.matcher(message);
        if(!fieldMatcher.find()) return null;
        String field = fieldMatcher.group(1);
        String text = textEditor.getText();
        int matchIndex = text.indexOf("\"" + field + "\"");
        //System.out.println("locateFieldLine matchIndex " + matchIndex);
        if (matchIndex < 0) return null;
        int line = 1;
        for (int i=0; i < matchIndex; i++) if(text.charAt(i) == '\n') line++;
        return line;
    }

    public boolean hasError() { return errorMessage != null; }

    public void render(T target, Runnable onApplied) {
        float footerH = APPLY_BTN_H+FOOTER_GAP + (hasError() ? ERROR_BOX_H + FOOTER_GAP : 0f);
        float totalH = ImGui.getContentRegionAvailY();
        float editorH = Math.max(60f, totalH - footerH);


        ImGui.pushStyleColor(ImGuiCol.ChildBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.85f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 6f);

        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0f, 0f);
        ImGui.beginChild("##jsonEditorArea", 0f, editorH, true, ImGuiWindowFlags.None);
        float startX=ImGui.getCursorScreenPosX();
        float startY = ImGui.getCursorScreenPosY();
        //System.out.printf("render startY %s%n", startY);
        ImVec2 avail = ImGui.getContentRegionAvail();

        ImGui.setCursorScreenPos(startX + EDITOR_INSET, startY + EDITOR_INSET);
        float editorW = Math.max(20f, avail.x - EDITOR_INSET*2f);
        float availH = Math.max(20f, avail.y - EDITOR_INSET * 2f);
        textEditor.render("##JsonEditor", editorW, availH, false);

        ImGui.endChild();
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(2);

        ImGui.dummy(0f, FOOTER_GAP);
        renderApplyButton(target, onApplied);
        if(hasError()) {
            ImGui.dummy(0f, FOOTER_GAP);
            renderErrorBox();
        }
    }

    public static float toolbarWidth() {
        return TOOLBAR_BTN_SZ*2f + TOOLBAR_GAP;
    }

    public static float toolbarButtonSize() { return TOOLBAR_BTN_SZ; }

    public void renderToolbarButtons(T target, float buttonX, float buttonY) {
        boolean resetClicked = toolbarIconButton("##jsonEditorResetBtn", "reset", buttonX, buttonY, "Reset JSON", 0f);
        boolean copyClicked = toolbarIconButton("##jsonEditorCopyBtn",  "copy", buttonX+TOOLBAR_BTN_SZ + TOOLBAR_GAP, buttonY, "Copy JSON", flashStrength(copyFlashStartMs));

        if(resetClicked) resetToTarget(target);
        if (copyClicked) copyToClipboard();
    }

    private boolean toolbarIconButton(String widgetId, String iconName, float buttonX, float buttonY, String tooltip, float flash) {
        ImGui.setCursorScreenPos(buttonX, buttonY);
        float btnR=BlendMath.lerp(CosmosColors.BG_R, FLASH_GREEN_R, flash);
        float btnG = BlendMath.lerp(CosmosColors.BG_G, FLASH_GREEN_G, flash);
        float btnB = BlendMath.lerp(CosmosColors.BG_B, FLASH_GREEN_B, flash);
        float hovR = BlendMath.lerp(CosmosColors.DULL_BLUE_STEEL_R, FLASH_GREEN_R, flash);
        float hovG = BlendMath.lerp(CosmosColors.DULL_BLUE_STEEL_G, FLASH_GREEN_G, flash);
        float hovB = BlendMath.lerp(CosmosColors.DULL_BLUE_STEEL_B, FLASH_GREEN_B, flash);
        ImGui.pushStyleColor(ImGuiCol.Button, btnR, btnG, btnB, 0.55f + 0.25f * flash);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, hovR, hovG, hovB, 0.45f + 0.30f*flash);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, hovR, hovG, hovB, 0.70f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 5f);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 0f, 0f);

        boolean clicked=ImGui.button(widgetId, TOOLBAR_BTN_SZ, TOOLBAR_BTN_SZ);
        boolean hovered = ImGui.isItemHovered();

        int iconTex = CosmosTextureLoader.getIcon(iconName);
        float[] iconTexUv = CosmosTextureLoader.uv(iconName);
        if (iconTex != -1) {
            float iconLeft = buttonX+(TOOLBAR_BTN_SZ - TOOLBAR_ICON_SZ) * 0.5f;
            float iconTop = buttonY + (TOOLBAR_BTN_SZ-TOOLBAR_ICON_SZ) * 0.5f;
            int tint = hovered
                    ? CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f)
                    : CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
            ImGui.getWindowDrawList().addImage(iconTex, iconLeft, iconTop, iconLeft + TOOLBAR_ICON_SZ, iconTop + TOOLBAR_ICON_SZ, iconTexUv[0], iconTexUv[1], iconTexUv[2], iconTexUv[3], tint);
        }

        if(hovered) ImGui.setTooltip(tooltip);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(3);
        return clicked;
    }

    private void renderApplyButton(T target, Runnable onApplied){
        float btnW = ImGui.getContentRegionAvailX();

        float flash=flashStrength(flashStartMs);
        float baseR=CosmosColors.DULL_BLUE_STEEL_R, baseG = CosmosColors.DULL_BLUE_STEEL_G, baseB = CosmosColors.DULL_BLUE_STEEL_B;
        float flashR = flashWasSuccess ? FLASH_GREEN_R : FLASH_RED_R;
        float flashG = flashWasSuccess ? FLASH_GREEN_G : FLASH_RED_G;
        float flashB = flashWasSuccess ? FLASH_GREEN_B : FLASH_RED_B;
        float btnR = BlendMath.lerp(baseR, flashR, flash);
        float btnG = BlendMath.lerp(baseG, flashG, flash);
        float btnB = BlendMath.lerp(baseB, flashB, flash);

        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 5f);
        ImGui.pushStyleColor(ImGuiCol.Button, btnR, btnG, btnB, 0.55f + 0.25f*flash);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, btnR, btnG, btnB, 0.75f + 0.20f*flash);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, btnR, btnG, btnB, 0.90f + 0.05f * flash);
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);

        boolean clicked = ImGui.button("Apply", btnW, APPLY_BTN_H);
        ImGui.popStyleColor(4);
        ImGui.popStyleVar();
        if (clicked) {
            boolean applied = apply(target);
            if(applied && onApplied != null) onApplied.run();
        }
    }

    private void renderErrorBox() {
        ImGui.pushStyleColor(ImGuiCol.Text, 0.88f, 0.58f, 0.58f, 1.0f);
        ImGui.text("JSON Error:");
        ImGui.popStyleColor();

        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0.10f, 0.04f, 0.04f, 0.70f);
        ImGui.pushStyleColor(ImGuiCol.Border, 0.44f, 0.14f, 0.14f, 0.65f);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 4f);
        ImGui.beginChild("##jsonEditorErrorBox", 0f, ERROR_BOX_H, true, ImGuiWindowFlags.None);
        ImGui.pushStyleColor(ImGuiCol.Text, 0.96f, 0.84f, 0.84f, 1.0f);
        ImGui.textWrapped(errorMessage);
        ImGui.popStyleColor();
        ImGui.endChild();
        ImGui.popStyleVar();
        ImGui.popStyleColor(2);
    }
}
