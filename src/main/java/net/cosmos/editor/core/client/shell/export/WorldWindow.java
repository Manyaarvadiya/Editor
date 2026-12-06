package net.cosmos.editor.core.client.shell.export;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiInputTextFlags;
import imgui.flag.ImGuiKey;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImBoolean;
import imgui.type.ImString;
import net.cosmos.editor.EditorMod;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.tree.TreeWidgets;
import net.cosmos.editor.core.client.widget.RegistryIds;
import net.cosmos.editor.core.io.EditorWorldStore;
import net.cosmos.editor.core.io.EditorPaths;
import net.cosmos.editor.core.io.LiveWorld;
import net.cosmos.editor.core.io.WorldFiles;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.server.MinecraftServer;

public class WorldWindow {
    private static final String ID = "##WorldCreate";
    private static final float PAD = 16f;

    private ImString space = new ImString(64);
    private ImString name = new ImString(64);
    private ImBoolean inSpace = new ImBoolean(true);
    private UniverseWorkspace workspace;

    private boolean isOpen;
    private boolean requestOpen;
    private boolean focusInput;
    private boolean shown;

    public WorldWindow(UniverseWorkspace workspace){
        this.workspace = workspace;
    }

    // first try, mc screen
    // public void open(){
    //     Minecraft.getInstance().setScreen(new CreateWorldScreen(null));
    // }
    // TODO flat world option
    public void open(){
        isOpen = true;
        requestOpen = true;
        focusInput = true;
    }

    public void close() {
        if(!isOpen) return;
        isOpen = false;
        requestOpen = false;
    }

    public boolean isOpen() {
        return isOpen;
    }

    public void render(){
        if (!isOpen && !shown) return;
        if(requestOpen) {
            ImGui.openPopup(ID);
            requestOpen = false;
        }

        var size = ImGui.getMainViewport().getSize();
        ImGui.setNextWindowPos(size.x*0.5f, size.y * 0.5f, ImGuiCond.Always, 0.5f, 0.5f);
        ImGui.setNextWindowSize(440f, 0f, ImGuiCond.Always);

        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 8f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 1.3f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, PAD, 14f);
        ImGui.pushStyleColor(ImGuiCol.PopupBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.98f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.ACCENT_R, CosmosColors.ACCENT_G, CosmosColors.ACCENT_B, 0.90f);
        ImGui.pushStyleColor(ImGuiCol.ModalWindowDimBg, 0f, 0f, 0f, 0.45f);

        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoResize
                | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;
        boolean visible = ImGui.beginPopupModal(ID, flags);
        // System.out.println("render visible=" + visible);
        if(visible) {
            shown = true;
            boolean closing = !isOpen || content();
            if(closing || ImGui.isKeyPressed(ImGuiKey.Escape)){
                ImGui.closeCurrentPopup();
                close();
                shown = false;
            }
            ImGui.endPopup();
        }

        ImGui.popStyleColor(3);
        ImGui.popStyleVar(3);
    }

    private void field(String widgetId, String hint, ImString textBuf) {
        ImGui.setNextItemWidth(ImGui.getContentRegionAvailX());
        ImGui.pushStyleColor(ImGuiCol.FrameBg, CosmosColors.PANEL_R, CosmosColors.PANEL_G, CosmosColors.PANEL_B, 1f);
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 5f);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 8f, 6f);
        ImGui.inputTextWithHint(widgetId, hint, textBuf, ImGuiInputTextFlags.None);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(2);
    }

    private boolean content() {
        float startCursorY = ImGui.getCursorPosY();
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1f);
        ImGui.text("Create world");
        ImGui.popStyleColor();
        boolean closed = TreeWidgets.renderTreeRemoveButton("##worldClose", ImGui.getWindowWidth() - PAD - TreeWidgets.TREE_REMOVE_BTN_SZ, startCursorY - 4f);
        ImGui.setCursorPos(PAD, startCursorY + 28f);
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1f);
        ImGui.textWrapped("Creates a live dimension with this id in the open world. It is saved with that world and goes into every export.");
        ImGui.popStyleColor();
        ImGui.dummy(0f, 8f);

        if(focusInput) {
            ImGui.setKeyboardFocusHere();
            focusInput = false;
        }
        field("##worldSpace", "namespace, like cosmos", space);
        ImGui.dummy(0f, 2f);
        field("##worldName", "id, like trappist", name);
        ImGui.dummy(0f, 4f);

        ImGui.pushStyleColor(ImGuiCol.FrameBg, CosmosColors.PANEL_R, CosmosColors.PANEL_G, CosmosColors.PANEL_B, 1f);
        ImGui.pushStyleColor(ImGuiCol.CheckMark, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1f);
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1f);
        ImGui.checkbox("space", inSpace);
        ImGui.popStyleColor(3);


        String dimensionNamespace = space.get().isBlank() ? null : EditorPaths.sanitise(space.get());
        String dimensionName = name.get().isBlank() ? null : EditorPaths.sanitise(name.get());
        boolean ready = dimensionNamespace != null && dimensionName != null;

        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.MUTED_R, CosmosColors.MUTED_G, CosmosColors.MUTED_B, 1f);
        ImGui.dummy(0f, 2f);
        ImGui.text(ready ? dimensionNamespace + ":" + dimensionName : "enter a namespace and an id");
        ImGui.popStyleColor();

        ImGui.dummy(0f, 8f);
        boolean createClicked = TreeWidgets.pillButton("##worldGo", ImGui.getCursorScreenPosX(), ImGui.getCursorScreenPosY(),
                ImGui.getContentRegionAvailX(), 34f, "dimension", "Create", ready, true);
        if (createClicked && ready) return create(dimensionNamespace, dimensionName);
        return closed;
    }

    private boolean create(String dimensionNamespace, String dimensionName) {
        boolean space = inSpace.get();
        // System.out.println("create space=" + space);
        try {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            if (server == null) {
                tell("Open a world first, dimensions are saved per world.");
                return false;
            }
            EditorWorldStore.write(EditorWorldStore.root(server), WorldFiles.files(dimensionNamespace, dimensionName, space));
            ResourceKey<Level> dimensionKey = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(dimensionNamespace, dimensionName));
            var conn = Minecraft.getInstance().getConnection();
            if (conn != null && conn.levels() != null) conn.levels().add(dimensionKey);
            RegistryIds.forget();
            server.execute(() -> live(server, dimensionNamespace, dimensionName, space));
            return true;
        } catch (Exception e) {
            fail(e);
            return false;
        }
    }

    private void live(MinecraftServer server, String dimensionNamespace, String dimensionName, boolean space) {
        try {
            boolean made = LiveWorld.create(server, dimensionNamespace, dimensionName, space);
            tell(made ? "Created " + dimensionNamespace + ":" + dimensionName : dimensionNamespace + ":" + dimensionName + " is already loaded, the new files apply after reopening the world.");
        } catch(Exception e) {
            fail(e);
        }
    }

    private void fail(Exception failure) {
        tell("Create failed: " + (failure.getMessage() != null ? failure.getMessage() : failure.getClass().getSimpleName()));
        EditorMod.LOGGER.error("world create failed", failure);
    }

    private void tell(String text) {
        Minecraft.getInstance().execute(() -> workspace.notice(text));
    }
}
