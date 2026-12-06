package net.cosmos.editor.core.client.widget;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.theme.EditorScale;

public class ChromeButton {
    public static final float SIZE = 27f;
    private static final float ICON_SIZE = 14f;
    private static final float HOVER_SPEED = 9f;

    private final String buttonId;
    private float[] wash;
    private final float[] tint;
    private float hoverAlpha;
    private float activeAlpha;
    private float hover = 0f;

    private ChromeButton(String buttonId, float[] wash, float hoverAlpha, float activeAlpha, float[] tint){
        this.buttonId = buttonId;
        this.wash = wash;
        this.hoverAlpha = hoverAlpha;
        this.activeAlpha = activeAlpha;
        this.tint = tint;
    }

    public static ChromeButton plain(String buttonId) {
        float[] steel = { CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B };
        return new ChromeButton(buttonId, steel, 0.32f, 0.50f, steel);
    }

    public static ChromeButton danger(String buttonId) {
        return new ChromeButton(buttonId, new float[] { 0.90f, 0.32f, 0.34f }, 0.30f, 0.50f, new float[] { 0.95f, 0.42f, 0.44f });
    }

    public boolean draw(float buttonX, float buttonY, String icon, float dt) {
        ImGui.setCursorPos(buttonX, buttonY);
        ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, wash[0], wash[1], wash[2], hoverAlpha);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, wash[0], wash[1], wash[2], activeAlpha);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 5f);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 0f, 0f);

        float buttonScreenX = ImGui.getCursorScreenPosX();
        float buttonScreenY = ImGui.getCursorScreenPosY();
        // if (buttonScreenY > 0) System.out.println("draw got buttonScreenY");
        boolean clicked = ImGui.button(buttonId, EditorScale.px(SIZE), EditorScale.px(SIZE));
        hover=approach(hover, ImGui.isItemHovered(), dt);
        float eased = hover * hover * (3f-2f * hover);

        int iconTexture = CosmosTextureLoader.getIcon(icon);
        if(iconTexture != -1) {
            float[] iconUv = CosmosTextureLoader.uv(icon);
            float inset = (EditorScale.px(SIZE) - EditorScale.px(ICON_SIZE)) * 0.5f;
            int color = CosmosColors.u32(
                    BlendMath.lerp(CosmosColors.TEXT_R, tint[0], eased),
                    BlendMath.lerp(CosmosColors.TEXT_G, tint[1], eased),
                    BlendMath.lerp(CosmosColors.TEXT_B, tint[2], eased), 1f);
            ImGui.getWindowDrawList().addImage(iconTexture,
                    buttonScreenX + inset, buttonScreenY + inset, buttonScreenX + inset + EditorScale.px(ICON_SIZE), buttonScreenY + inset + EditorScale.px(ICON_SIZE),
                    iconUv[0], iconUv[1], iconUv[2], iconUv[3], color);
        }

        ImGui.popStyleVar(2);
        ImGui.popStyleColor(3);
        return clicked;
    }

    public static boolean invisible(String widgetId, float width, float height) {
        ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0f, 0f, 0f, 0f);
        boolean clicked = ImGui.button(widgetId, width, height);
        ImGui.popStyleColor(3);
        return clicked;
    }

    private static float approach(float current, boolean hovered, float dt) {
        float target = hovered ? 1f : 0f;
        float step = HOVER_SPEED * dt;
        if (current < target) return Math.min(target, current + step);
        return Math.max(target, current-step);
    }
}
