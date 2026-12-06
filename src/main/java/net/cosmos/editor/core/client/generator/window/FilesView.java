package net.cosmos.editor.core.client.generator.window;

import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiInputTextFlags;
import imgui.flag.ImGuiKey;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImString;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.cosmos.editor.EditorMod;
import net.cosmos.editor.core.client.generator.canvas.ChipButton;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.widget.ChromeButton;
import net.cosmos.editor.core.generator.graph.Graph;
import net.cosmos.editor.core.generator.io.GeneratorFiles;
import net.cosmos.editor.core.generator.io.GeneratorPaths;
import net.cosmos.editor.core.generator.io.PgrafReader;
import net.cosmos.editor.core.generator.nodes.Templates;

class FilesView {
    enum Mode { SAVE, OPEN, TEMPLATE }


    interface Host {
        GraphDoc active();

        void openDoc(String name, String file, Graph graph);
        void saved(GraphDoc doc, String file);

        void say(String message);

        void importFile();
    }

    private static final String ID = "##generatorFiles";
    private static final float WIDTH=270f;
    private static final float LIST_H = 190f;
    private static final float PAD = 8f;
    private static final float ROW_H = 26f;
    private static final float FIELD_H=28f;
    private static final float EDGE=8f;

    private final ImString name = new ImString(48);
    private List<String> names = new ArrayList<>();
    private Mode mode = Mode.OPEN;
    private boolean pendingOpen;
    private boolean open;
    private boolean focus;
    private float openX;
    private float openY;

    void begin(Mode mode, GraphDoc doc, float windowX, float windowY){
        this.mode = mode;
        openX = windowX;
        openY = windowY;
        names = mode == Mode.TEMPLATE ? Templates.listing() : GeneratorFiles.list(GeneratorPaths.graphs());
        name.set(doc == null || doc.file == null ? "" : doc.file);
        pendingOpen=true;
        open = true;
        focus = true;
    }

    void render(Host host) {
        if (pendingOpen) {
            ImGui.openPopup(ID);
            pendingOpen = false;
        }
        if (!open) return;

        ImVec2 display = ImGui.getIO().getDisplaySize();
        boolean saving = mode == Mode.SAVE;
        float windowHeight = PAD * 2f + (saving ? FIELD_H + 6f + ChipButton.CHIP_H + 8f : 0f)+(mode == Mode.OPEN ? ChipButton.CHIP_H + 8f : 0f) + LIST_H;
        float windowX = Math.max(EDGE, Math.min(openX, display.x - WIDTH-EDGE));
        float windowY = Math.max(EDGE, Math.min(openY, display.y - windowHeight - EDGE));
        //System.out.printf("render windowY %s%n", windowY);
        ImGui.setNextWindowPos(windowX, windowY);
        ImGui.setNextWindowSize(WIDTH, windowHeight);

        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, PAD, PAD);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 7f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 1.2f);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.PopupBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.98f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.80f);

        int flags=ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
                | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse | ImGuiWindowFlags.NoSavedSettings;
        try {
            if (ImGui.beginPopup(ID, flags)) {
                try {
                    content(host, saving);
                } finally {
                    ImGui.endPopup();
                }
            } else {
                open = false;
            }
        } finally {
            ImGui.popStyleColor(2);
            ImGui.popStyleVar(4);
        }
    }

    private void content(Host host, boolean saving) {
        boolean done = ImGui.isKeyPressed(ImGuiKey.Escape);
        if (mode == Mode.OPEN) {
            float importX = ImGui.getCursorScreenPosX();
            float importY = ImGui.getCursorScreenPosY();
            boolean pick = ChipButton.chip(ImGui.getWindowDrawList(), "##generatorImportGo", "Import pgraf...", importX, importY, false);
            ImGui.setCursorScreenPos(importX, importY + ChipButton.CHIP_H + 8f);
            if (pick){
                host.importFile();
                done = true;
            }
        }
        if (saving) {
            if(focus) {
                ImGui.setKeyboardFocusHere();
                focus = false;
            }
            ImGui.pushStyleColor(ImGuiCol.FrameBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.92f);
            ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1f);
            ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.45f);
            ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 6f);
            ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 1.1f);
            ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 8f, (FIELD_H - ImGui.getFontSize()) * 0.5f);
            ImGui.pushItemWidth(ImGui.getContentRegionAvailX());
            boolean enter = ImGui.inputText("##generatorFileName", name, ImGuiInputTextFlags.EnterReturnsTrue);
            ImGui.popItemWidth();
            ImGui.popStyleVar(3);
            ImGui.popStyleColor(3);

            float saveButtonX = ImGui.getCursorScreenPosX();
            // if (saveButtonX > 0) System.out.println("content got saveButtonX");
            float saveButtonY = ImGui.getCursorScreenPosY() + 6f;
            boolean pressed = ChipButton.chip(ImGui.getWindowDrawList(), "##generatorSaveGo", "Save as pgraf", saveButtonX, saveButtonY, false);
            ImGui.setCursorScreenPos(saveButtonX, saveButtonY + ChipButton.CHIP_H + 8f);
            if (enter || pressed){
                save(host);
                done = true;
            }
        }

        ImGui.beginChild("##generatorFilesList", 0f, 0f, false);
        try {
            ImDrawList drawList = ImGui.getWindowDrawList();
            if (names.isEmpty() && mode != Mode.TEMPLATE) {
                float rowX = ImGui.getCursorScreenPosX();
                float rowY = ImGui.getCursorScreenPosY();
                ImGui.dummy(ImGui.getContentRegionAvailX(), ROW_H);
                drawList.addText(rowX + 8f, rowY + (ROW_H - ImGui.getFontSize()) * 0.5f, CosmosColors.secondary(0.8f), "No pgraf files yet");
            }
            GraphDoc active=host.active();
            for (int rowIndex = 0; rowIndex < names.size(); rowIndex++){
                String file = names.get(rowIndex);
                float rowX=ImGui.getCursorScreenPosX();
                float rowY = ImGui.getCursorScreenPosY();
                float rowWidth = ImGui.getContentRegionAvailX();
                if (file.startsWith("#")){
                    float headerRowH = ROW_H + (rowIndex == 0 ? 0f : 6f);
                    ImGui.dummy(rowWidth, headerRowH);
                    String title = file.substring(1);
                    float titleY = rowY + headerRowH - ROW_H + (ROW_H - ImGui.getFontSize())*0.5f;
                    drawList.addText(rowX+8f, titleY, CosmosColors.accent(1f), title);
                    float lineStartX = rowX + 8f + ImGui.calcTextSize(title).x + 8f;
                    drawList.addLine(lineStartX, titleY + ImGui.getFontSize() * 0.5f, rowX + rowWidth - 8f, titleY + ImGui.getFontSize() * 0.5f, CosmosColors.dullBlueSteel(0.45f), 1f);
                    continue;
                }
                boolean clicked = ChromeButton.invisible("##generatorFileRow" + rowIndex, rowWidth, ROW_H);
                boolean hovered = ImGui.isItemHovered();
                boolean isCurrent = mode != Mode.TEMPLATE && active != null && file.equals(active.file);
                if (hovered || isCurrent) {
                    drawList.addRectFilled(rowX, rowY, rowX + rowWidth, rowY + ROW_H, CosmosColors.dullBlueSteel(hovered ? 0.28f : 0.14f), 5f);
                }
                if(hovered) drawList.addRect(rowX, rowY, rowX + rowWidth, rowY + ROW_H, CosmosColors.dullBlueSteel(0.70f), 5f, 0, 1f);
                drawList.addText(rowX+8f, rowY + (ROW_H - ImGui.getFontSize()) * 0.5f, hovered || isCurrent ? CosmosColors.text(1f) : CosmosColors.secondary(1f), file);
                if(clicked) {
                    if (saving) {
                        name.set(file);
                    } else if (mode == Mode.TEMPLATE) {
                        template(host, file);
                        done=true;
                    }else{
                        load(host, file);
                        done = true;
                    }
                }
            }
        } finally {
            ImGui.endChild();
        }

        if (done) {
            ImGui.closeCurrentPopup();
            open = false;
        }
    }

    private void save(Host host) {
        GraphDoc doc = host.active();
        if (doc == null) return;
        String text = name.get().trim();
        doc.pullPreview();
        try {
            String file = GeneratorFiles.save(GeneratorPaths.graphs(), text.isEmpty() ? "untitled" : text, doc.canvas.graph());
            host.saved(doc, file);
        } catch (IOException | RuntimeException e) {
            host.say("save failed: " + e.getMessage());
            EditorMod.LOGGER.error("generator save failed", e);
        }
    }

    private void load(Host host, String file){
        try {
            PgrafReader.Result loadedPgraf = GeneratorFiles.load(GeneratorPaths.graphs(), file);
            host.openDoc(file, file, loadedPgraf.graph());
            // notes from the reader (old file stuff it had to fix), user shuold at least see them
            if (!loadedPgraf.notes().isEmpty()) host.say(String.join(", ", loadedPgraf.notes()));
        } catch (IOException | RuntimeException err){
            host.say("open failed: " + err.getMessage());
            EditorMod.LOGGER.error("generator open failed", err);
        }
    }

    private void template(Host host, String file) {
        Graph graph=Templates.build(file);
        // templates open with no file name on purpose
        if(graph == null) {
            host.say("no template " + file);
            return;
        }
        host.openDoc(file, null, graph);
    }
}
