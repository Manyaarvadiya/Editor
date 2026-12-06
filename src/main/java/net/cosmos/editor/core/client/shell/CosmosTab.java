package net.cosmos.editor.core.client.shell;


import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import net.cosmos.editor.core.assets.AssetScanner;
import net.cosmos.editor.core.client.generator.window.GeneratorWindow;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.soul.shade.ShadeMod;
import net.soul.shade.api.events.imgui.ImGuiTabStrip;
import org.apache.logging.log4j.Logger;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.theme.EditorScale;

public class CosmosTab {
    private static final Logger LOGGER = ShadeMod.LOGGER;
    private static CosmosTab INSTANCE;

    private static final float LENS_BUTTON_SIZE = 34f;
    private static final float WINDOW_PADDING = 5f;
    private static final float WINDOW_ROUNDING = 8f;
    private static final float LAUNCHER_GAP = 4f;

    private int logoTextureId = -1;
    private float[] logoUv = { 0f, 0f, 1f, 1f };
    private int generatorTextureId = -1;
    private float[] generatorUv = { 0f, 0f, 1f, 1f };
    private boolean texturesLoaded = false;

    private UniverseWorkspace workspace;
    private StarScapeWindow starScapesWindow;
    private GeneratorWindow generatorWindow;

    private CosmosTab() {
        INSTANCE = this;
        this.workspace = new UniverseWorkspace();
        this.starScapesWindow = new StarScapeWindow(workspace);
        this.generatorWindow = new GeneratorWindow(workspace);

        AssetScanner.registerSelf();
        LOGGER.info("CosmosTab instance created");
    }

    public static CosmosTab getInstance(){
        if (INSTANCE == null) INSTANCE = new CosmosTab();
        return INSTANCE;
    }

    private void ensureTexturesLoaded(){
        if (texturesLoaded) return;
        texturesLoaded = true;

        CosmosTextureLoader.preloadAll();
        logoTextureId = CosmosTextureLoader.loadIcon("universe", "CosmosTab.logo");
        logoUv = CosmosTextureLoader.uv("universe");
        generatorTextureId = CosmosTextureLoader.loadIcon("planet", "CosmosTab.generator");
        generatorUv = CosmosTextureLoader.uv("planet");
        LOGGER.info("CosmosTab textures loaded (logo texId={})", logoTextureId);
    }

    public void render(){
        ensureTexturesLoaded();
        float scale = EditorScale.refresh();
        // text has to grow with the chrome or the bigger tab bars just look empty
        EditorScale.pushText(scale);
        try {
            renderScaled();
        } finally {
            EditorScale.popText();
        }
    }

    private void renderScaled(){
        // the strip hands out our x: after shade when its there, the left edge when its not (production).
        // -1 = an earlier tab is open wide and covers us, same as the old "shade menu open, hide" check
        float xPos = ImGuiTabStrip.claim(EditorScale.px(LENS_BUTTON_SIZE) * 2 + EditorScale.px(LAUNCHER_GAP) + (EditorScale.px(WINDOW_PADDING) * 2));
        //System.out.println("renderScaled xPos " + xPos);
        if (xPos < 0f) return;

        try {
            workspace.pump();
            if (generatorWindow.isOpen()) {
                generatorWindow.render();
            } else {
                starScapesWindow.render();
            }
        // a broken frame shuold not take the whole game down, log it and carry on
        } catch(Exception | LinkageError t){
            LOGGER.error("editor frame failed", t);
        }
        if(generatorWindow.isOpen()) return;

        float launcherW = EditorScale.px(LENS_BUTTON_SIZE) * 2+EditorScale.px(LAUNCHER_GAP) + (EditorScale.px(WINDOW_PADDING) * 2);
        float launcherH = EditorScale.px(LENS_BUTTON_SIZE) + (EditorScale.px(WINDOW_PADDING)*2);
        float yPos = ImGuiTabStrip.TOP_Y;
        ImGui.setNextWindowPos(xPos, yPos);
        ImGui.setNextWindowSize(launcherW, launcherH);


        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, EditorScale.px(WINDOW_PADDING), EditorScale.px(WINDOW_PADDING));
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, WINDOW_ROUNDING);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 2f);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 0f, 0f);

        ImGui.pushStyleColor(ImGuiCol.WindowBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.85f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.95f);
        int flags = ImGuiWindowFlags.NoTitleBar |
                ImGuiWindowFlags.NoResize |
                ImGuiWindowFlags.NoMove |
                ImGuiWindowFlags.NoScrollbar |
                ImGuiWindowFlags.NoScrollWithMouse |
                ImGuiWindowFlags.NoBringToFrontOnFocus;

        ImGui.begin("##CosmosTabWindow", flags);

        if (launcherButton("##universeButton", logoTextureId, logoUv, starScapesWindow.isOpen())) onUniverseClicked();
        ImGui.sameLine(0f, EditorScale.px(LAUNCHER_GAP));
        if(launcherButton("##generatorButton", generatorTextureId, generatorUv, false)){
            starScapesWindow.close();
            generatorWindow.open();
        }

        ImGui.end();
        ImGui.popStyleColor(2);
        ImGui.popStyleVar(4);
    }

    private boolean launcherButton(String widgetId, int texId, float[] iconUv, boolean active) {
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, WINDOW_ROUNDING);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildBorderSize, 0f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0f, 0f);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.82f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.80f);

        ImGui.beginChild(widgetId + "Box", EditorScale.px(LENS_BUTTON_SIZE), EditorScale.px(LENS_BUTTON_SIZE), false,
                ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse);

        float innerSize = EditorScale.px(LENS_BUTTON_SIZE)-8f;
        float innerOffset = (EditorScale.px(LENS_BUTTON_SIZE) - innerSize) * 0.5f;
        ImGui.setCursorPos(innerOffset, innerOffset);

        ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.ACCENT_R, CosmosColors.ACCENT_G, CosmosColors.ACCENT_B, 0.45f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.ACCENT_R, CosmosColors.ACCENT_G, CosmosColors.ACCENT_B, 0.70f);


        float btnScreenX = ImGui.getCursorScreenPosX();
        float btnScreenY = ImGui.getCursorScreenPosY();
        boolean clicked = ImGui.button(widgetId, innerSize, innerSize);
        if(texId != -1) {
            int tint = active ? CosmosColors.u32(0.80f, 0.83f, 0.88f, 1.0f) : CosmosColors.u32(0.50f, 0.52f, 0.56f, 1.0f);
            ImGui.getWindowDrawList().addImage(texId,
                    btnScreenX, btnScreenY,
                    btnScreenX + innerSize, btnScreenY + innerSize,
                    iconUv[0], iconUv[1], iconUv[2], iconUv[3], tint);
        }
        if (active) {
            float windowX = ImGui.getWindowPosX();
            // if (windowX > 0) System.out.println("launcherButton got windowX");
            float windowY = ImGui.getWindowPosY();
            ImGui.getWindowDrawList().addRect(windowX + 1f, windowY + 1f, windowX + EditorScale.px(LENS_BUTTON_SIZE) - 1f, windowY + EditorScale.px(LENS_BUTTON_SIZE) - 1f,
                    CosmosColors.dullBlueSteel(0.55f), WINDOW_ROUNDING, 0, 1f);
        }

        ImGui.popStyleColor(3);
        ImGui.endChild();
        ImGui.popStyleColor(2);
        ImGui.popStyleVar(4);
        return clicked;
    }

    private void onUniverseClicked() {
        if (starScapesWindow.isOpen()) {
            starScapesWindow.close();
            return;
        }
        LOGGER.info("CosmosTab: universe button clicked, opening StarScapes panel");
        if (!workspace.isDirty() && workspace.pendingCount() == 0) workspace.reload();
        starScapesWindow.open();
    }

    public void reloaded(){
        CosmosTextureLoader.freeAll();
        texturesLoaded = false;
        AssetScanner.invalidateRawCache();
        starScapesWindow.reloaded();
    }

    public void worldChanged() {
        starScapesWindow.worldChanged();
    }

    public void shutdown(){
        CosmosTextureLoader.freeAll();
        starScapesWindow.shutdown();
    }
}
