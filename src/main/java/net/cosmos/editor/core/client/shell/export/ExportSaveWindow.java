package net.cosmos.editor.core.client.shell.export;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiInputTextFlags;
import imgui.flag.ImGuiKey;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImString;
import net.cosmos.editor.EditorMod;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.tree.FolderTree;
import net.cosmos.editor.core.client.tree.TreeWidgets;
import net.cosmos.editor.core.io.EditorAssetPack;
import net.cosmos.editor.core.io.EditorWorldStore;
import net.cosmos.editor.core.io.ExportSelection;
import net.cosmos.editor.core.io.PackExporter;
import net.cosmos.editor.core.io.EditorPaths;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;


import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.nio.file.Files;

public class ExportSaveWindow {
    private static final String ID = "##ExportSave";
    private static final float PAD = 16f;

    private record Target(Path root, String name, String shown) {}

    private final UniverseWorkspace workspace;
    private FolderTree folderTree;
    private ImString folder = new ImString("cosmos_export", 256);

    private boolean isOpen;
    private boolean requestOpen;
    private boolean focusInput;
    private boolean shown;
    private String error;

    public ExportSaveWindow(UniverseWorkspace workspace, FolderTree folderTree){
        this.workspace = workspace;
        this.folderTree = folderTree;
    }


    public void open(){
        if (folderTree.exportSelection().empty() && !EditorWorldStore.any()) return;
        isOpen = true;
        requestOpen = true;
        focusInput = true;
        error = null;
        folderTree.lockExport(true);
    }

    public void close() {
        if (!isOpen) return;
        isOpen = false;
        requestOpen = false;
        folderTree.lockExport(false);
    }

    public boolean isOpen() {
        return isOpen;
    }

    private Target target() {
        List<String> parts = new ArrayList<>();
        // System.out.println("target parts: " + parts.size());
        for(String pathSegment : folder.get().split("[/\\\\]+")){
            if (pathSegment.isBlank()) continue;
            if(pathSegment.equals("..") || pathSegment.contains(":")) return null;
            parts.add(EditorPaths.sanitise(pathSegment));
        }
        if (parts.isEmpty()) return null;
        Path root = FMLPaths.GAMEDIR.get();
        for (String part : parts) root = root.resolve(part);
        return new Target(root, parts.get(parts.size() - 1), String.join("/", parts));
    }

    private static byte[] read(String resourcePath) {
        try {
            ResourceLocation assetLocation = new ResourceLocation(resourcePath);
            if (!EditorAssetPack.get().owns(assetLocation.getNamespace(), assetLocation.getPath())) return null;
            var resource=Minecraft.getInstance().getResourceManager().getResource(new ResourceLocation(resourcePath));
            if (resource.isEmpty()) return null;
            try (InputStream in = resource.get().open()) {
                return in.readAllBytes();
            }
        } catch (Exception e) {
            return null;
        }
    }

    public void render() {
        if(!isOpen && !shown) return;
        if(requestOpen) {
            ImGui.openPopup(ID);
            requestOpen = false;
        }

        var size = ImGui.getMainViewport().getSize();
        ImGui.setNextWindowPos(size.x * 0.5f, size.y*0.5f, ImGuiCond.Always, 0.5f, 0.5f);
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
        if (visible){
            shown = true;
            boolean closing = !isOpen || content();
            if (closing || ImGui.isKeyPressed(ImGuiKey.Escape)) {
                ImGui.closeCurrentPopup();
                close();
                shown = false;
            }
            ImGui.endPopup();
        }

        ImGui.popStyleColor(3);
        ImGui.popStyleVar(3);
    }

    private boolean content() {
        float startCursorY = ImGui.getCursorPosY();
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1f);
        ImGui.text("Save export");
        ImGui.popStyleColor();
        boolean closed = TreeWidgets.renderTreeRemoveButton("##exportClose", ImGui.getWindowWidth() - PAD - TreeWidgets.TREE_REMOVE_BTN_SZ, startCursorY - 4f);
        ImGui.setCursorPos(PAD, startCursorY + 28f);

        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1f);
        ImGui.textWrapped("You will find one zip with the data and the assets inside the run folder.");
        ImGui.popStyleColor();
        ImGui.dummy(0f, 8f);


        if(focusInput) {
            ImGui.setKeyboardFocusHere();
            focusInput = false;
        }
        ImGui.setNextItemWidth(ImGui.getContentRegionAvailX());
        ImGui.pushStyleColor(ImGuiCol.FrameBg, CosmosColors.PANEL_R, CosmosColors.PANEL_G, CosmosColors.PANEL_B, 1f);
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 5f);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 8f, 6f);
        boolean entered = ImGui.inputTextWithHint("##exportFolder", "folder inside the run folder", folder, ImGuiInputTextFlags.EnterReturnsTrue);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(2);

        Target target = target();
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.MUTED_R, CosmosColors.MUTED_G, CosmosColors.MUTED_B, 1f);
        ImGui.dummy(0f, 2f);
        ImGui.text(target == null ? "enter a folder name" : "run/" + target.shown() + "/" + target.name() + ".zip");
        ImGui.popStyleColor();


        if (error != null){
            ImGui.pushStyleColor(ImGuiCol.Text, 0.95f, 0.45f, 0.45f, 1f);
            ImGui.textWrapped(error);
            ImGui.popStyleColor();
        }

        ImGui.dummy(0f, 8f);
        boolean exportClicked = TreeWidgets.pillButton("##exportGo", ImGui.getCursorScreenPosX(), ImGui.getCursorScreenPosY(),
                ImGui.getContentRegionAvailX(), 34f, "export", "Export", target != null, true);
        if ((exportClicked || entered) && target != null) return save(target);
        return closed;
    }

    // old exports left _datapack / _resourcepack zips behind, the deleteIfExists lines clean those up
    private boolean save(Target target) {
        ExportSelection exportChoice = folderTree.exportSelection();
        try {
            Map<String, byte[]> pack = PackExporter.data(workspace, exportChoice, target.name());
            //System.out.println("save " + pack);
            pack.putAll(EditorWorldStore.files());
            Map<String, byte[]> assets = PackExporter.assets(workspace, exportChoice, target.name(), ExportSaveWindow::read);
            assets.remove("pack.mcmeta");
            pack.putAll(assets);
            PackExporter.write(pack, target.root().resolve(target.name() + ".zip"), true);
            Files.deleteIfExists(target.root().resolve(target.name() + "_datapack.zip"));
            Files.deleteIfExists(target.root().resolve(target.name() + "_resourcepack.zip"));
            folderTree.cancelExport();
            return true;
        } catch (Exception ex) {
            error = "Export failed: " + (ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName());
            EditorMod.LOGGER.error("export failed", ex);
            return false;
        }
    }
}
