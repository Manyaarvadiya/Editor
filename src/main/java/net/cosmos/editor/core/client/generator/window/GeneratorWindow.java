package net.cosmos.editor.core.client.generator.window;
import com.mojang.blaze3d.platform.Window;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiKey;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImBoolean;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.cosmos.editor.EditorMod;
import net.cosmos.editor.core.client.generator.canvas.FlowHighlight;
import net.cosmos.editor.core.client.generator.preview.TextureBank;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.theme.EditorScale;
import net.cosmos.editor.core.client.widget.BlendMath;
import net.cosmos.editor.core.client.widget.ChromeButton;
import net.cosmos.editor.core.client.widget.SlidingTabUnderline;
import net.cosmos.editor.core.generator.gl.GeneratorGl;
import net.cosmos.editor.core.generator.graph.Graph;
import net.cosmos.editor.core.generator.io.GeneratorFiles;
import net.cosmos.editor.core.generator.io.GeneratorPaths;
import net.cosmos.editor.core.generator.io.PgrafReader;
import net.cosmos.editor.core.generator.nodes.Templates;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import java.io.File;

public class GeneratorWindow implements FilesView.Host {
    private static final float TOP_H = 28f;
    private static final float TAB_BAR_H = 28f;
    private static final float TAB_LEFT = 4f;
    private static final float TAB_ROUNDING = 5f;
    private static final float UNDERLINE_W = 2f;
    private static final float UNDERLINE_SPEED = 20f;
    private static final float BTN_PAD = 6f;
    private static final float TOOL = 24f;
    private static final float TOOL_GAP = 2f;
    private static final float ICON_SZ = 14f;
    private static final float BG_ALPHA = 0.78f;
    private static final float ROW_H = 26f;

    private final ImBoolean isOpen = new ImBoolean(false);
    private List<GraphDoc> docs = new ArrayList<>();
    private FilesView files = new FilesView();
    private ChromeButton closeButton = ChromeButton.danger("##closeGenerator");
    private final AtomicReference<String> picked = new AtomicReference<>();
    private final UniverseWorkspace workspace;

    private GraphDoc active;
    private boolean expanded;
    private boolean importing;
    private volatile String lastDir = System.getProperty("user.home") + File.separator;
    private volatile String importProblem;
    private boolean opened;
    private long lastFrameNanos = 0L;
    private final OutputExportJob exportJob = new OutputExportJob(docs, this::say);
    private final SlidingTabUnderline tabUnderline = new SlidingTabUnderline();
    private float tabScroll;
    private float tabScrollTarget;
    private GraphDoc lastActive;
    private float saveX;
    private float saveY;
    private int rightTab;
    private String enlarged;
    private boolean enlargedFocus;

    public GeneratorWindow(UniverseWorkspace workspace) {
        this.workspace = workspace;
    }

    public boolean isOpen() { return isOpen.get(); }

    public void open() {
        isOpen.set(true);
        lastFrameNanos = 0L;
        if (!opened){
            opened = true;
            if(docs.isEmpty()) add(blank());
        }
    }

    public void close() {
        isOpen.set(false);
        expanded = false;
        for (GraphDoc doc : docs) doc.release();
        GeneratorGl.release();
    }

    @Override
    public GraphDoc active() { return active; }

    @Override
    public void openDoc(String name, String file, Graph graph) {
        if (file != null) {
            for (GraphDoc doc : docs) {
                if(file.equals(doc.file)) {
                    active = doc;
                    return;
                }
            }
        }
        GraphDoc doc = new GraphDoc(name, file, workspace);
        doc.canvas.load(graph);
        doc.loaded();

        if (file != null) doc.bank.autoStart();
        add(doc);
    }

    @Override
    public void saved(GraphDoc doc, String file) {
        doc.markSaved(file);
        say("saved outputs/" + file + "/" + file + ".pgraf");
    }

    @Override
    // empty on purpose, the yellow toast is gone. calls stay so the messages are easy to bring back
    public void say(String text) {}

    private GraphDoc blank() {
        String base = "untitled";
        String name = base;
        int untitledN = 2;
        while (named(name)) name = base + " " + untitledN++;
        return new GraphDoc(name, null, workspace);
    }

    private boolean named(String name) {
        for(GraphDoc doc : docs){
            if(doc.name.equals(name)) return true;
        }
        return false;
    }

    private void add(GraphDoc doc) {
        docs.add(doc);
        active = doc;
        expanded = false;
    }

    private void closeDoc(GraphDoc doc){
        if(doc.dirty() && !doc.closeArmed) {
            doc.closeArmed = true;
            say("unsaved changes, press x again to close " + doc.name);
            return;
        }
        int docIndex = docs.indexOf(doc);
        doc.release();
        docs.remove(doc);
        if(docs.isEmpty()) {
            active = null;
            expanded = false;
            enlarged = null;
            return;
        }
        if (active == doc) active = docs.get(Math.min(docIndex, docs.size() - 1));
    }

    public void render() {
        if(!isOpen.get()) return;

        Window gameWindow = Minecraft.getInstance().getWindow();
        float screenWidth = gameWindow.getScreenWidth();
        float screenHeight = gameWindow.getScreenHeight();

        long now=System.nanoTime();
        float dt = lastFrameNanos == 0L ? 0f : Math.min((now - lastFrameNanos) / 1_000_000_000f, 0.1f);
        lastFrameNanos = now;

        ImGui.setNextWindowPos(0f, 0f);
        ImGui.setNextWindowSize(screenWidth, screenHeight);
        ImGui.setNextWindowCollapsed(false, ImGuiCond.Always);

        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0f, 0f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 0f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 1f);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, BG_ALPHA);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.ACCENT_R, CosmosColors.ACCENT_G, CosmosColors.ACCENT_B, 0.60f);


        int flags = ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoTitleBar
                | ImGuiWindowFlags.NoBringToFrontOnFocus | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse;
        ImGui.begin("##GeneratorWindow", isOpen, flags);
        try {
            try {
                // the right side keeps a floor, at small sizes 5.5/18 of the width left the tabs unreadable
                float leftW = Math.min(Math.round(screenWidth * 12.5f / 18f), screenWidth - EditorScale.px(330f));
                leftW = Math.max(leftW, screenWidth * 0.4f);
                header(dt, screenWidth, leftW);
                body(screenWidth, screenHeight, leftW);
                files.render(this);
                exportJob.tick();
                pollImport();
                shortcuts();
                if (active != null) active.tick();
            } catch (Exception | LinkageError t) {
                EditorMod.LOGGER.error("generator frame failed", t);
            }
        } finally {
            ImGui.end();
            ImGui.popStyleColor(2);
            ImGui.popStyleVar(4);
        }
        if(!isOpen.get()) close();
    }

    private void shortcuts() {
        var io = ImGui.getIO();
        if (io.getWantTextInput()) return;
        if (io.getKeyCtrl() && ImGui.isKeyPressed(ImGuiKey.S)) saveActive();
        if (io.getKeyCtrl() && ImGui.isKeyPressed(ImGuiKey.W) && active != null) closeDoc(active);
        if (io.getKeyCtrl() && ImGui.isKeyPressed(ImGuiKey.Tab) && docs.size() > 1) {
            int activeIndex = docs.indexOf(active);
            //System.out.println("shortcuts activeIndex " + activeIndex);
            int step = io.getKeyShift() ? docs.size() - 1 : 1;
            active=docs.get((Math.max(activeIndex, 0) + step) % docs.size());
            expanded = false;
        }
        if (ImGui.isKeyPressed(ImGuiKey.Escape)) {
            if (enlarged != null) enlarged = null;
            else if(expanded) expanded = false;
        }
    }

    private void body(float screenWidth, float screenHeight, float leftW){
        float rightW=screenWidth - leftW;
        int childFlags = ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse;
        float top = expanded ? 0f : EditorScale.px(TOP_H);
        float leftH = screenHeight - top;
        float rightH=screenHeight - EditorScale.px(TOP_H);

        if (active == null) {
            empty(screenHeight, leftW);
            exportJob.drawProgress(screenWidth, screenHeight);
            return;
        }

        feedFlow();
        ImGui.setCursorPos(0f, top);
        ImGui.beginChild("##genLeft" + (expanded ? "P" : "G") + active.docId, leftW, leftH, false, childFlags);
        try {
            if (expanded) {
                TextureBank.Entry viewed = active.viewSlot == null ? null : active.bank.entry(active.viewSlot);
                if (viewed != null && viewed.texture() != 0) {
                    textureView(viewed, leftW, leftH);
                } else {
                    float spinCursorX = ImGui.getCursorScreenPosX();
                    float spinCursorY = ImGui.getCursorScreenPosY();
                    active.preview.render(active.bank, leftW, leftH);
                    spinButton("##genSpinL", spinCursorX, spinCursorY, leftW);
                }
            }else {
                // node geometry is in world units, so the canvas keeps the plain font size, zoom handles the rest
                EditorScale.pushText(1f / EditorScale.factor());
                try {
                    active.canvas.render();
                } finally {
                    EditorScale.popText();
                }
            }
        } finally {
            ImGui.endChild();
        }

        ImGui.setCursorPos(leftW, EditorScale.px(TOP_H));
        ImGui.beginChild("##genRight" + (expanded ? "O" : rightTab == 0 ? "P" : "I") + active.docId, rightW, rightH, false, childFlags);
        try {
            if (expanded) {
                controls(rightW, rightH);
            } else if(rightTab == 0) {
                previewTab(rightW, rightH);
            }else {
                outputsTab(rightW, rightH);
            }
        } finally {
            ImGui.endChild();
        }

        float lineX = ImGui.getWindowPosX() + leftW;
        float absY = ImGui.getWindowPosY();
        ImGui.getWindowDrawList().addLine(lineX, absY, lineX, absY + screenHeight, CosmosColors.u32(1f, 1f, 1f, 0.85f), 1f);
        exportJob.drawProgress(screenWidth, screenHeight);
        enlargedView(screenWidth, screenHeight);
    }


    private void empty(float screenHeight, float leftW){
        ImDrawList drawList=ImGui.getWindowDrawList();
        float absX = ImGui.getWindowPosX();
        float absY = ImGui.getWindowPosY();
        String hint = "No pgraph open";
        float hintWidth = ImGui.calcTextSize(hint).x;
        drawList.addText(absX + (leftW-hintWidth) * 0.5f, absY + (screenHeight - ImGui.getFontSize())*0.5f, CosmosColors.secondary(0.55f), hint);
    }

    private void textureView(TextureBank.Entry entry, float viewWidth, float viewHeight){
        float viewX = ImGui.getCursorScreenPosX();
        float viewY = ImGui.getCursorScreenPosY();
        ImDrawList drawList = ImGui.getWindowDrawList();
        float pad = 14f;
        float top = viewY + pad + ImGui.getFontSize()+8f;
        float availW = viewWidth - pad * 2f;
        float availH = viewY + viewHeight - pad - top;
        ImGui.dummy(viewWidth, viewHeight);
        drawList.addText(viewX + pad, viewY + pad, CosmosColors.secondary(0.95f), entry.slot() + "  " + entry.width() + "x" + entry.height());
        if(availW < 8f || availH < 8f || entry.width() == 0) return;
        float scale = Math.min(availW / entry.width(), availH / entry.height());
        float imageWidth = entry.width() * scale;
        float imageHeight = entry.height() * scale;
        float imageX = viewX + (viewWidth-imageWidth) * 0.5f;
        float imageY=top + (availH - imageHeight) * 0.5f;
        drawList.addImage(entry.texture(), imageX, imageY, imageX + imageWidth, imageY + imageHeight, 0f, 1f, 1f, 0f, -1);
    }

    private void overlay(String childId, float overlayX, float overlayY, float overlayWidth, float overlayHeight, int extraFlags) {
        ImGui.setCursorScreenPos(overlayX, overlayY);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0f, 0f, 0f, 0f);
        ImGui.beginChild(childId, overlayWidth, overlayHeight, false, ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse | extraFlags);
    }

    private void endOverlay() {
        ImGui.endChild();
        ImGui.popStyleColor();
    }

    private void spinButton(String buttonId, float boxX, float boxY, float boxWidth) {
        float btn = 24f;
        float spinButtonX = boxX + boxWidth - btn - 6f;
        float spinButtonY = boxY + 6f;
        //System.out.printf("spinButton spinButtonY %s%n", spinButtonY);
        overlay(buttonId + "Box", spinButtonX, spinButtonY, btn, btn, 0);
        ImDrawList drawList = ImGui.getWindowDrawList();
        ImGui.setCursorScreenPos(spinButtonX, spinButtonY);
        boolean pressed = ChromeButton.invisible(buttonId, btn, btn);
        boolean hovered = ImGui.isItemHovered();
        boolean isSpinning = active.preview.spinning();
        drawList.addRectFilled(spinButtonX, spinButtonY, spinButtonX + btn, spinButtonY + btn, isSpinning ? CosmosColors.dullBlueSteel(0.55f) : CosmosColors.argb(CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, hovered ? 0.95f : 0.80f), 6f);
        drawList.addRect(spinButtonX, spinButtonY, spinButtonX+btn, spinButtonY + btn, CosmosColors.dullBlueSteel(hovered || isSpinning ? 0.90f : 0.60f), 6f, 0, 1f);
        icon(drawList, "reset", spinButtonX + (btn-EditorScale.px(ICON_SZ)) * 0.5f, spinButtonY + (btn - EditorScale.px(ICON_SZ)) * 0.5f, hovered || isSpinning ? CosmosColors.text(1f) : CosmosColors.secondary(1f));
        if(hovered) ImGui.setTooltip(isSpinning ? "Hide rotation gizmo" : "Rotate planet (gizmo)");
        endOverlay();
        if (pressed) active.preview.toggleSpin();
    }

    private void previewTab(float tabWidth, float tabHeight) {
        float tabX = ImGui.getCursorScreenPosX();
        float tabY=ImGui.getCursorScreenPosY();
        float pad=8f;
        float gizmoHeight = Math.min(Math.round(tabWidth * 0.8f), tabHeight*0.5f);
        float gizmoWidth = tabWidth - pad * 2f;
        float gizmoInnerHt = gizmoHeight - pad;
        ImGui.setCursorScreenPos(tabX + pad, tabY + pad);
        active.preview.render(active.bank, gizmoWidth, gizmoInnerHt);
        spinButton("##genSpinR", tabX + pad, tabY + pad, gizmoWidth);

        float btn = 24f;
        float gizmoX = tabX + pad;
        float gizmoY = tabY + pad;
        String status = status(active.bank);
        if(status != null) {
            overlay("##genStatus", gizmoX, gizmoY + gizmoInnerHt-30f, gizmoWidth - btn - 20f, 26f, ImGuiWindowFlags.NoInputs);
            ImDrawList statusLines = ImGui.getWindowDrawList();
            statusLines.addText(gizmoX + 8f, gizmoY + gizmoInnerHt - 10f-ImGui.getFontSize(), CosmosColors.secondary(0.95f), fit(status, gizmoWidth - btn-40f));
            endOverlay();
        }

        float expandButtonX = gizmoX + gizmoWidth - btn - 6f;
        float expandButtonY = gizmoY + gizmoInnerHt - btn - 6f;
        overlay("##genExpandBox", expandButtonX, expandButtonY, btn, btn, 0);
        ImDrawList drawList = ImGui.getWindowDrawList();
        ImGui.setCursorScreenPos(expandButtonX, expandButtonY);
        boolean pressed = ChromeButton.invisible("##genExpand", btn, btn);
        boolean hovered = ImGui.isItemHovered();
        drawList.addRectFilled(expandButtonX, expandButtonY, expandButtonX + btn, expandButtonY + btn, CosmosColors.argb(CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, hovered ? 0.95f : 0.80f), 6f);
        drawList.addRect(expandButtonX, expandButtonY, expandButtonX + btn, expandButtonY+btn, CosmosColors.dullBlueSteel(hovered ? 0.90f : 0.60f), 6f, 0, 1f);
        icon(drawList, "scale", expandButtonX + (btn - EditorScale.px(ICON_SZ)) * 0.5f, expandButtonY + (btn - EditorScale.px(ICON_SZ)) * 0.5f, hovered ? CosmosColors.text(1f) : CosmosColors.secondary(1f));
        if(hovered) ImGui.setTooltip("Enlarge preview");
        endOverlay();
        if (pressed) expanded = true;

        ImGui.setCursorScreenPos(tabX, tabY + gizmoHeight + 4f);
        controls(tabWidth, tabHeight - gizmoHeight - 4f);
    }

    private static float overall(TextureBank bank) {
        float sum = 0f;
        int busyCount = 0;
        for(TextureBank.Entry entry : bank.entries()) {
            if (!entry.working()) continue;
            sum += entry.progress();
            busyCount++;
        }
        // -1 = nothing is generating, caller hides the bar
        return busyCount == 0 ? -1f : sum / busyCount;
    }

    private float generateButton(ImDrawList drawList, float buttonX, float buttonY, float buttonWidth) {
        TextureBank bank = active.bank;
        boolean fresh = bank.upToDate(active.canvas.graph());
        boolean working = bank.busy();
        float buttonHt = 24f;
        ImGui.setCursorScreenPos(buttonX, buttonY);
        boolean pressed = ChromeButton.invisible("##genGenerate", buttonWidth, buttonHt);
        boolean hovered = ImGui.isItemHovered();
        int fill = fresh ? CosmosColors.u32(0.20f, 0.60f, 0.32f, hovered ? 1f : 0.90f) : CosmosColors.text(hovered ? 0.16f : 0.10f);
        drawList.addRectFilled(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHt, fill, 5f);
        float prog = working ? overall(bank) : -1f;
        if (prog >= 0f) drawList.addRectFilled(buttonX, buttonY, buttonX + Math.max(8f, buttonWidth * Math.min(prog, 1f)), buttonY+buttonHt, CosmosColors.dullBlueSteel(0.55f), 5f);
        drawList.addRect(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHt, fresh ? CosmosColors.u32(0.45f, 0.90f, 0.55f, 0.9f) : CosmosColors.dullBlueSteel(0.55f), 5f, 0, 1f);
        String label = "Generate";
        if (working) {
            String first = status(bank);
            label = first == null ? "Generating" : first;
        }
        int tint = fresh || hovered ? CosmosColors.text(1f) : CosmosColors.secondary(1f);
        // if (tint > 0) System.out.println("generateButton got tint");
        float labelWidth=ImGui.calcTextSize(label).x;
        float contentLeft = buttonX + (buttonWidth - (20f+labelWidth)) * 0.5f;
        gear(drawList, contentLeft + 7f, buttonY + buttonHt * 0.5f, 6.5f, tint);
        drawList.addText(contentLeft + 20f, buttonY + (buttonHt-ImGui.getFontSize()) * 0.5f, tint, label);
        if (pressed && !working) bank.request();
        return buttonHt+4f;
    }

    private float sizeButtons(ImDrawList drawList, float rowX, float rowY, float rowWidth){
        Graph graph = active.canvas.graph();
        String[] labels = { "128x", "256x", "512x", "1024x" };
        int[] faces = { 128, 256, 512, 1024 };
        float gap = 4f;
        // System.out.println("gap: " + gap);
        float buttonHt = 26f;
        float buttonWidth = (rowWidth - gap*3f) / 4f;
        for(int resIndex = 0; resIndex < 4; resIndex++) {
            float buttonX = rowX + resIndex * (buttonWidth + gap);
            if(flatButton(drawList, "##genRes" + resIndex, null, labels[resIndex], buttonX, rowY, buttonWidth, buttonHt, graph.face == faces[resIndex]) && graph.face != faces[resIndex]) {
                graph.face = faces[resIndex];
                active.bank.invalidate();
            }
        }
        return buttonHt + 4f;
    }

    private void feedFlow(){
        String slot = null;
        float prog=0f;
        if(active != null){
            for (TextureBank.Entry bankEntry : active.bank.entries()) {
                if (bankEntry.working()) { slot = bankEntry.slot(); prog = bankEntry.progress(); break; }
            }
        }
        FlowHighlight.report(slot == null ? null : "output." + slot.replace("_sphere", ".sphere"), prog);
    }

    private void controls(float panelWidth, float panelHt) {
        ImGui.beginChild("##genControls" + active.docId, panelWidth, panelHt, false, ImGuiWindowFlags.None);
        try {
            float panelX = ImGui.getCursorScreenPosX();
            float panelY = ImGui.getCursorScreenPosY();
            ImDrawList drawList = ImGui.getWindowDrawList();
            float pad = 12f;
            float gap = 6f;
            float buttonHt = 28f;
            float inner = panelWidth - pad * 2f - 8f;
            float cursorY = panelY + 6f;
            cursorY += generateButton(drawList, panelX + pad, cursorY, inner) + 4f;
            cursorY += sizeButtons(drawList, panelX+pad, cursorY, inner) + 4f;
            float halfW = (inner - gap) * 0.5f;
            if(flatButton(drawList, "##genCube", "cube", null, panelX + pad, cursorY, halfW, buttonHt, "cube".equals(active.preview.shape()))) setShape("cube");
            if(flatButton(drawList, "##genSphere", "sphere", null, panelX + pad + halfW + gap, cursorY, halfW, buttonHt, "sphere".equals(active.preview.shape()))) setShape("sphere");
            cursorY += buttonHt + 10f;
            ImGui.setCursorScreenPos(panelX + pad, cursorY);
            active.panel.renderScratch(inner, 0f);
            ImGui.dummy(1f, 8f);
        } finally {
            ImGui.endChild();
        }
    }

    private void setShape(String shape) {
        if(shape.equals(active.preview.shape())) return;
        active.preview.setShape(shape);
        active.panel.openScratch(active.preview.settings());
        active.edits++;
    }

    private static final String[] ORDER = { "albedo", "albedo_sphere", "normal", "night", "emissive", "specular", "flow", "flow_sphere" };

    private void outputsTab(float tabWidth, float tabHeight) {
        float tabX = ImGui.getCursorScreenPosX();
        float tabY = ImGui.getCursorScreenPosY();
        ImDrawList drawList=ImGui.getWindowDrawList();
        TextureBank bank = active.bank;
        float pad = 6f;
        float cursorY = tabY + pad;
        cursorY += generateButton(drawList, tabX + pad, cursorY, tabWidth - pad * 2f);
        cursorY += sizeButtons(drawList, tabX + pad, cursorY, tabWidth - pad * 2f);
        ImGui.setCursorScreenPos(tabX, cursorY + 2f);
        ImGui.beginChild("##genImages" + active.docId, tabWidth, Math.max(20f, tabY+tabHeight - cursorY - 2f), false, ImGuiWindowFlags.None);
        try {
            ImDrawList imagesList=ImGui.getWindowDrawList();
            float imageWidth = tabWidth - 32f;
            for (String slot : ORDER) {
                TextureBank.Entry entry = bank.entry(slot);
                if (entry == null) continue;
                float rowStartX = ImGui.getCursorScreenPosX();
                float rowStartY = ImGui.getCursorScreenPosY();
                float imageX = rowStartX + 8f;
                float imageY = rowStartY + 4f;
                float imageHeight = entry.width() > 0 ? imageWidth * entry.height() / entry.width() : imageWidth * 0.5f;
                float nameW = ImGui.calcTextSize(slot).x;
                imagesList.addText(imageX, imageY, CosmosColors.secondary(0.95f), slot);

                float bigIconX = imageX + nameW + 6f;
                float bigIconY = imageY - 2f;
                ImGui.setCursorScreenPos(bigIconX, bigIconY);
                boolean open = ChromeButton.invisible("##genEnlarge" + slot, 18f, 18f);
                boolean hovered = ImGui.isItemHovered();
                if (hovered) imagesList.addRectFilled(bigIconX, bigIconY, bigIconX + 18f, bigIconY + 18f, CosmosColors.text(0.10f), 4f);
                icon(imagesList, "scale", bigIconX + 2f, bigIconY + 2f, hovered ? CosmosColors.text(1f) : CosmosColors.secondary(1f));
                if (hovered) ImGui.setTooltip("Enlarge " + slot);
                if(open) {
                    enlarged = slot;
                    enlargedFocus = true;
                }
                float top = imageY + ImGui.getFontSize() + 4f;
                if (entry.texture() != 0){
                    imagesList.addImage(entry.texture(), imageX, top, imageX + imageWidth, top + imageHeight, 0f, 1f, 1f, 0f, -1);
                } else{
                    imagesList.addRectFilled(imageX, top, imageX + imageWidth, top + imageHeight, CosmosColors.text(0.05f), 4f);
                    String previewStatusText = entry.error() != null ? "error" : entry.working() ? Math.round(entry.progress() * 100f) + "%" : "not generated";
                    imagesList.addText(imageX + 8f, top + 6f, CosmosColors.secondary(0.8f), previewStatusText);
                }
                if(entry.working()) {
                    // Minimum width keeps the bar visible as soon as the work begins.
                    float done = Math.max(0.02f, Math.min(1f, entry.progress()));
                    imagesList.addRectFilled(imageX, top + imageHeight - 4f, imageX + imageWidth, top + imageHeight, CosmosColors.text(0.10f), 2f);
                    imagesList.addRectFilled(imageX, top + imageHeight - 4f, imageX+imageWidth * done, top + imageHeight, CosmosColors.dullBlueSteel(1f), 2f);
                }
                imagesList.addRect(imageX, top, imageX + imageWidth, top + imageHeight, CosmosColors.dullBlueSteel(0.5f), 4f, 0, 1f);
                ImGui.setCursorScreenPos(rowStartX, rowStartY);
                ImGui.dummy(imageWidth + 16f, ImGui.getFontSize() + 8f+imageHeight + 6f);
            }
        } finally {
            ImGui.endChild();
        }
    }

    private void enlargedView(float screenWidth, float screenHeight) {
        if(enlarged == null) return;
        TextureBank.Entry entry = active == null ? null : active.bank.entry(enlarged);
        if(entry == null) {
            enlarged = null;
            return;
        }
        float ww=Math.round(screenWidth * 0.62f);
        float wh = Math.round(screenHeight * 0.72f);
        float windowX = ImGui.getWindowPosX() + (screenWidth - ww)*0.5f;
        float windowY = ImGui.getWindowPosY() + (screenHeight - wh) * 0.5f;
        ImGui.setNextWindowPos(windowX, windowY);
        ImGui.setNextWindowSize(ww, wh);
        if (enlargedFocus) {
            ImGui.setNextWindowFocus();
            enlargedFocus = false;
        }
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0f, 0f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 8f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 1.2f);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.98f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.85f);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoCollapse
                | ImGuiWindowFlags.NoSavedSettings | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse;
        boolean close = false;
        ImGui.begin("##genEnlargedWindow", flags);
        try {
            ImDrawList drawList = ImGui.getWindowDrawList();
            float windowLeft = ImGui.getWindowPosX();
            float windowTop = ImGui.getWindowPosY();
            float pad = 12f;
            float availW = ww - pad * 2f;
            //System.out.printf("enlargedView availW %s%n", availW);
            float availH = wh - pad * 2f;
            if (entry.texture() != 0 && entry.width() > 0 && availW > 8f && availH > 8f) {
                float scale = Math.min(availW / entry.width(), availH / entry.height());
                float imageWidth=entry.width() * scale;
                float imageHeight = entry.height() * scale;
                float imageX = windowLeft+(ww - imageWidth)*0.5f;
                float imageY = windowTop+(wh - imageHeight) * 0.5f;
                drawList.addImage(entry.texture(), imageX, imageY, imageX + imageWidth, imageY+imageHeight, 0f, 1f, 1f, 0f, -1);
            } else {
                float textWidth = ImGui.calcTextSize("not generated").x;
                drawList.addText(windowLeft + (ww - textWidth) * 0.5f, windowTop + (wh - ImGui.getFontSize())*0.5f, CosmosColors.secondary(0.8f), "not generated");
            }

            float size = 24f;
            float closeButtonLeft = windowLeft + ww - size - 8f;
            float closeButtonTop = windowTop + 8f;
            ImGui.setCursorScreenPos(closeButtonLeft, closeButtonTop);
            close = ChromeButton.invisible("##genEnlargedClose", size, size);
            boolean hovered = ImGui.isItemHovered();
            drawList.addRectFilled(closeButtonLeft, closeButtonTop, closeButtonLeft + size, closeButtonTop + size, CosmosColors.argb(CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, hovered ? 0.95f : 0.70f), 6f);
            drawList.addRect(closeButtonLeft, closeButtonTop, closeButtonLeft + size, closeButtonTop + size, CosmosColors.dullBlueSteel(hovered ? 0.90f : 0.55f), 6f, 0, 1f);
            cross(drawList, closeButtonLeft + size * 0.5f, closeButtonTop + size * 0.5f, 4.5f, hovered ? CosmosColors.text(1f) : CosmosColors.secondary(1f));
        } finally {
            ImGui.end();
            ImGui.popStyleColor(2);
            ImGui.popStyleVar(3);
        }
        if (close) enlarged=null;
    }

    private static void cross(ImDrawList drawList, float centerX, float centerY, float radius, int tint) {
        drawList.addLine(centerX - radius, centerY - radius, centerX + radius, centerY + radius, tint, 1.6f);
        drawList.addLine(centerX - radius, centerY + radius, centerX + radius, centerY - radius, tint, 1.6f);
    }

    private static void gear(ImDrawList drawList, float centerX, float centerY, float radius, int tint) {
        drawList.addCircle(centerX, centerY, radius * 0.55f, tint, 0, 1.4f);
        for(int spoke = 0; spoke < 8; spoke++) {
            double angle = spoke * Math.PI / 4.0;
            float ca = (float) Math.cos(angle);
            float sa = (float) Math.sin(angle);
            //System.out.printf("gear sa %s%n", sa);
            drawList.addLine(centerX + ca*radius * 0.75f, centerY + sa * radius * 0.75f, centerX + ca * radius, centerY + sa * radius, tint, 1.8f);
        }
    }

    private boolean flatButton(ImDrawList drawList, String buttonId, String icon, String label, float buttonX, float buttonY, float buttonWidth, float buttonHt, boolean toggledOn) {
        ImGui.setCursorScreenPos(buttonX, buttonY);
        boolean pressed = ChromeButton.invisible(buttonId, buttonWidth, buttonHt);
        boolean hovered = ImGui.isItemHovered();
        //System.out.println("hovered " + hovered);
        drawList.addRectFilled(buttonX, buttonY, buttonX + buttonWidth, buttonY+buttonHt, toggledOn ? CosmosColors.dullBlueSteel(0.35f) : hovered ? CosmosColors.dullBlueSteel(0.20f) : CosmosColors.text(0.05f), 5f);
        drawList.addRect(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHt, CosmosColors.dullBlueSteel(toggledOn ? 0.95f : 0.55f), 5f, 0, 1f);
        int tint = toggledOn || hovered ? CosmosColors.text(1f) : CosmosColors.secondary(1f);
        float labelWidth = label == null ? 0f : ImGui.calcTextSize(label).x;
        float total = (icon == null ? 0f : EditorScale.px(ICON_SZ) + (label == null ? 0f : 6f)) + labelWidth;
        float contentLeft = buttonX + (buttonWidth - total) * 0.5f;
        if(icon != null) {
            icon(drawList, icon, contentLeft, buttonY + (buttonHt - EditorScale.px(ICON_SZ))*0.5f, tint);
            contentLeft += EditorScale.px(ICON_SZ) + 6f;
        }
        if (label != null) drawList.addText(contentLeft, buttonY + (buttonHt - ImGui.getFontSize()) * 0.5f, tint, label);
        return pressed;
    }

    private String status(TextureBank bank) {
        String first = null;
        // System.out.println(first);
        for (TextureBank.Entry entry : bank.entries()){
            if (entry.error() != null) return entry.slot() + ": " + entry.error().split("\n")[0];
            if (entry.working() && first == null) first = entry.slot() + " " + Math.round(entry.progress() * 100f) + "%";
        }
        if(first != null) return "Generating " + first;
        if(bank.busy()) return "Preparing preview";
        return null;
    }

    private static String fit(String text, float max) {
        if (ImGui.calcTextSize(text).x <= max) return text;
        String shown = text;
        while (shown.length() > 1 && ImGui.calcTextSize(shown + "...").x > max) shown = shown.substring(0, shown.length() - 1);
        return shown + "...";
    }

    private void header(float dt, float screenWidth, float leftW) {
        ImDrawList drawList = ImGui.getWindowDrawList();
        float absX = ImGui.getWindowPosX();
        float absY = ImGui.getWindowPosY();
        float btnY = (EditorScale.px(TOP_H) - 1f - EditorScale.px(ChromeButton.SIZE)) * 0.5f;
        float closeX = screenWidth - EditorScale.px(ChromeButton.SIZE) - EditorScale.px(BTN_PAD);
        float tabStripHt = EditorScale.px(TOP_H) - 1f;
        float rightX = absX + leftW + 4f;

        drawList.addLine(absX, absY + EditorScale.px(TOP_H) - 0.5f, absX + screenWidth, absY+EditorScale.px(TOP_H) - 0.5f, CosmosColors.accent(0.55f), 1f);

        if(expanded) {
            float bbh = 24f;
            float backButtonY = absY + (EditorScale.px(TOP_H) - 1f - bbh) * 0.5f;
            float bbw = Math.min(110f, screenWidth - leftW - 8f - EditorScale.px(ChromeButton.SIZE) - EditorScale.px(BTN_PAD) - 4f);
            ImGui.setCursorScreenPos(rightX + 8f, backButtonY);
            boolean back = ChromeButton.invisible("##genBack", bbw, bbh);
            boolean hovered = ImGui.isItemHovered();
            drawList.addRectFilled(rightX + 8f, backButtonY, rightX + 8f + bbw, backButtonY + bbh, CosmosColors.text(hovered ? 0.16f : 0.10f), 5f);
            drawList.addRect(rightX + 8f, backButtonY, rightX + 8f + bbw, backButtonY + bbh, CosmosColors.dullBlueSteel(0.55f), 5f, 0, 1f);
            int tint = hovered ? CosmosColors.text(1f) : CosmosColors.secondary(1f);
            float backLabelWidth = ImGui.calcTextSize("Back").x;
            float backContentLeft = rightX + 8f + (bbw - (16f + backLabelWidth)) * 0.5f;
            arrow(drawList, backContentLeft, backButtonY + (bbh-14f) * 0.5f, 14f, tint);
            drawList.addText(backContentLeft + 20f, backButtonY + (bbh - ImGui.getFontSize()) * 0.5f, tint, "Back");
            if (back) expanded = false;
        } else {
            float toolsW = 3f*EditorScale.px(TOOL) + 2f*EditorScale.px(TOOL_GAP);
            float toolsX = absX + leftW - toolsW - 8f;
            float toolY = absY + (EditorScale.px(TOP_H)-1f - EditorScale.px(TOOL)) * 0.5f;
            float sepX=toolsX - 6f;
            drawList.addLine(sepX, absY+6f, sepX, absY + EditorScale.px(TOP_H) - 6f, CosmosColors.accent(0.55f), 1f);

            saveX = toolsX;
            saveY = absY+EditorScale.px(TOP_H) + 4f;
            if (tool(drawList, "##genOpen", "folder", "Open pgraph", toolsX, toolY)) files.begin(FilesView.Mode.OPEN, active, toolsX - 120f, saveY);
            if(tool(drawList, "##genTemplates", "predefined", "Templates", toolsX + EditorScale.px(TOOL) + EditorScale.px(TOOL_GAP), toolY)) files.begin(FilesView.Mode.TEMPLATE, active, toolsX - 120f, saveY);
            if(tool(drawList, "##genExportGraph", "export", "Save pgraph (Ctrl+S)", toolsX + 2f*(EditorScale.px(TOOL) + EditorScale.px(TOOL_GAP)), toolY)) saveActive();

            tabs(dt, sepX - absX - 4f, drawList, absX, absY);

            float roomForX = EditorScale.px(ChromeButton.SIZE) + EditorScale.px(BTN_PAD) + 4f;
            float tabW = (screenWidth - leftW - 8f - roomForX) / 3f;
            float rightTabY = absY + 2f;
            float rightTabH = tabStripHt - 2f;
            if(active != null) {
                if(rightTab(drawList, "##genTabPreview", "view", "Preview", rightX, rightTabY, tabW, rightTabH, rightTab == 0, 0f)) rightTab = 0;
                if (rightTab(drawList, "##genTabOutputs", "image", "Outputs", rightX + tabW, rightTabY, tabW, rightTabH, rightTab == 1, 0f)) rightTab = 1;
                if(rightTab(drawList, "##genTabExport", "export", "Export", rightX + tabW * 2f, rightTabY, tabW, rightTabH, false, exportJob.flash())) exportJob.start(active);
            }
        }

        if (closeButton.draw(closeX, btnY, "remove", dt)) isOpen.set(false);
    }


    private float labelW(String label) {
        return 10f+EditorScale.px(ICON_SZ) + 6f + ImGui.calcTextSize(label).x+10f;
    }

    private boolean rightTab(ImDrawList drawList, String tabId, String icon, String label, float tabX, float tabY, float tabWidth, float tabHeight, boolean selected, float flash) {
        ImGui.setCursorScreenPos(tabX, tabY);
        boolean pressed = ChromeButton.invisible(tabId, tabWidth, tabHeight);
        boolean hovered = ImGui.isItemHovered();
        if (hovered && !selected) drawList.addRectFilled(tabX, tabY, tabX + tabWidth, tabY + tabHeight, CosmosColors.text(0.06f), TAB_ROUNDING);
        if(flash > 0f) drawList.addRectFilled(tabX, tabY, tabX + tabWidth, tabY + tabHeight, CosmosColors.u32(0.25f, 0.85f, 0.40f, 0.45f * flash), TAB_ROUNDING);
        int tint = flash > 0f ? CosmosColors.u32(0.45f, 0.95f, 0.55f, 1f) : selected ? CosmosColors.text(1f) : hovered ? CosmosColors.text(0.85f) : CosmosColors.secondary(1f);
        float total = EditorScale.px(ICON_SZ) + (label == null ? 0f : 6f + ImGui.calcTextSize(label).x);
        float contentX = tabX + (tabWidth - total)*0.5f;
        icon(drawList, icon, contentX, tabY + (tabHeight - EditorScale.px(ICON_SZ)) * 0.5f, tint);
        if (label != null) drawList.addText(contentX + EditorScale.px(ICON_SZ)+6f, tabY + (tabHeight - ImGui.getFontSize()) * 0.5f, tint, label);
        if(selected) drawList.addRectFilled(tabX + 4f, tabY+tabHeight - UNDERLINE_W, tabX+tabWidth - 4f, tabY + tabHeight, CosmosColors.dullBlueSteel(1f), UNDERLINE_W * 0.5f);
        if (hovered && tabId.equals("##genTabExport")) ImGui.setTooltip("Export every generated image");
        return pressed;
    }

    private boolean tool(ImDrawList drawList, String toolId, String icon, String tip, float toolX, float toolY) {
        ImGui.setCursorScreenPos(toolX, toolY);
        boolean pressed = ChromeButton.invisible(toolId, EditorScale.px(TOOL), EditorScale.px(TOOL));
        boolean hovered = ImGui.isItemHovered();
        if(hovered) drawList.addRectFilled(toolX, toolY, toolX + EditorScale.px(TOOL), toolY + EditorScale.px(TOOL), CosmosColors.text(0.08f), TAB_ROUNDING);
        int tint = hovered ? CosmosColors.text(1f) : CosmosColors.secondary(1f);
        //System.out.println("tool tint " + tint);
        float iconX = toolX + (EditorScale.px(TOOL) - EditorScale.px(ICON_SZ)) * 0.5f;
        float iconY = toolY + (EditorScale.px(TOOL) - EditorScale.px(ICON_SZ))*0.5f;
        if (icon == null) {
            floppy(drawList, iconX, iconY, EditorScale.px(ICON_SZ), tint);
        } else{
            icon(drawList, icon, iconX, iconY, tint);
        }
        if (hovered) ImGui.setTooltip(tip);
        return pressed;
    }

    private static void icon(ImDrawList drawList, String name, float iconX, float iconY, int tint) {
        int tex = CosmosTextureLoader.getIcon(name);
        if (tex == -1) return;
        float[] uv = CosmosTextureLoader.uv(name);
        drawList.addImage(tex, iconX, iconY, iconX + EditorScale.px(ICON_SZ), iconY + EditorScale.px(ICON_SZ), uv[0], uv[1], uv[2], uv[3], tint);
    }

    private static void floppy(ImDrawList drawList, float iconX, float iconY, float iconSize, int tint) {
        drawList.addRect(iconX + 0.5f, iconY + 0.5f, iconX + iconSize - 0.5f, iconY + iconSize - 0.5f, tint, 2f, 0, 1.3f);
        drawList.addRectFilled(iconX + iconSize * 0.25f, iconY + 1f, iconX + iconSize*0.7f, iconY + iconSize*0.38f, tint);
        drawList.addRect(iconX + iconSize * 0.22f, iconY + iconSize*0.58f, iconX+iconSize * 0.78f, iconY + iconSize - 1f, tint, 1f, 0, 1.2f);
    }

    private static void arrow(ImDrawList drawList, float iconX, float iconY, float iconSize, int tint) {
        float centerX=iconX + iconSize * 0.5f;
        float centerY = iconY + iconSize*0.5f;
        float arrowHalfLength = 6f;
        drawList.addLine(centerX + arrowHalfLength, centerY, centerX - arrowHalfLength, centerY, tint, 1.6f);
        drawList.addLine(centerX - arrowHalfLength, centerY, centerX-1f, centerY - 5f, tint, 1.6f);
        drawList.addLine(centerX - arrowHalfLength, centerY, centerX - 1f, centerY + 5f, tint, 1.6f);
    }

    private float tabs(float dt, float areaW, ImDrawList drawList, float absX, float absY) {
        int count = docs.size();
        float view = Math.max(60f, areaW - TAB_LEFT - EditorScale.px(TOOL) - 4f);
        float need = 80f;
        for (GraphDoc tabDoc : docs) need = Math.max(need, ImGui.calcTextSize(tabDoc.name).x + 10f + 24f + 12f);
        float tabW = Math.min(170f, need);
        float content=tabW * count;
        float maxScroll = Math.max(0f, content - view);
        boolean over=maxScroll > 0f;
        float absY1 = absY;
        float absY2 = absY + EditorScale.px(TAB_BAR_H);

        if (over) {
            if (ImGui.isMouseHoveringRect(absX, absY1, absX + TAB_LEFT + view, absY2)) {
                tabScrollTarget -= ImGui.getIO().getMouseWheel()*70f;
            }
            if(active != lastActive) {
                float left = tabW*Math.max(0, docs.indexOf(active));
                if (left < tabScrollTarget) tabScrollTarget = left;
                else if (left + tabW > tabScrollTarget + view) tabScrollTarget = left + tabW - view;
            }
            tabScrollTarget = Math.max(0f, Math.min(maxScroll, tabScrollTarget));
            // exp so the ease feels the same at any framerate
            tabScroll += (tabScrollTarget - tabScroll) * BlendMath.glideFraction(20f, dt);
            tabScroll=Math.max(0f, Math.min(maxScroll, tabScroll));
        } else{
            tabScroll = 0f;
            tabScrollTarget = 0f;
        }
        lastActive = active;

        ImGui.pushClipRect(absX + TAB_LEFT, absY1, absX+TAB_LEFT + view, absY2, true);
        GraphDoc clicked = null;
        GraphDoc closing=null;
        for(int tabIndex = 0; tabIndex < count; tabIndex++) {
            GraphDoc doc = docs.get(tabIndex);
            float tabOffset = TAB_LEFT + tabW * tabIndex - tabScroll;
            float tabStartX = absX + tabOffset;
            float tabEndX=tabStartX + tabW;
            boolean selected = doc == active;

            ImGui.setCursorScreenPos(tabStartX, absY1);
            boolean pressed = ChromeButton.invisible("##genTab" + doc.docId, tabW - 20f, EditorScale.px(TAB_BAR_H)-1f);
            boolean hovered = ImGui.isItemHovered();
            if (hovered && !selected) drawList.addRectFilled(tabStartX + 1f, absY1 + 3f, tabEndX - 1f, absY2 - 3f, CosmosColors.text(0.06f), TAB_ROUNDING);

            int tint = selected ? CosmosColors.text(1f) : (hovered ? CosmosColors.text(0.85f) : CosmosColors.secondary(1f));
            float labelY = absY1 + (EditorScale.px(TAB_BAR_H) - 1f-ImGui.getFontSize())*0.5f;
            float textX = tabStartX + 10f;
            float room = tabW - 10f - 24f - (doc.dirty() ? 10f : 0f);
            String label = fit(doc.name, room);
            drawList.addText(textX, labelY, tint, label);
            if (doc.dirty()) {
                float dirtyDotX = textX + ImGui.calcTextSize(label).x+7f;
                drawList.addCircleFilled(dirtyDotX, absY1 + (EditorScale.px(TAB_BAR_H) - 1f) * 0.5f, 2.5f, CosmosColors.dullBlueSteel(1f));
            }

            float tabCloseX = tabEndX-20f;
            ImGui.setCursorScreenPos(tabCloseX, absY1 + 4f);
            boolean close=ChromeButton.invisible("##genTabClose" + doc.docId, 18f, EditorScale.px(TAB_BAR_H) - 9f);
            boolean closeHover = ImGui.isItemHovered();
            if (closeHover) drawList.addRectFilled(tabCloseX, absY1 + 6f, tabCloseX + 18f, absY2 - 7f, CosmosColors.text(0.10f), 4f);
            float crossX = tabCloseX + 9f;
            float crossY = absY1+(EditorScale.px(TAB_BAR_H) - 1f)*0.5f;
            int crossTint = doc.closeArmed ? CosmosColors.u32(0.95f, 0.45f, 0.45f, 1f) : (closeHover ? CosmosColors.text(1f) : CosmosColors.secondary(0.8f));
            drawList.addLine(crossX - 3f, crossY-3f, crossX+3f, crossY + 3f, crossTint, 1.3f);
            drawList.addLine(crossX - 3f, crossY+3f, crossX + 3f, crossY-3f, crossTint, 1.3f);

            boolean middle = hovered && ImGui.isMouseClicked(2);
            if(close || middle) closing = doc;
            else if (pressed) clicked = doc;
        }

        ImGui.popClipRect();

        float plusX = absX + TAB_LEFT + Math.min(content, view) + 4f;
        ImGui.setCursorScreenPos(plusX, absY1 + (EditorScale.px(TAB_BAR_H) - 1f - EditorScale.px(TOOL)) * 0.5f);
        boolean plus = ChromeButton.invisible("##genNewTab", EditorScale.px(TOOL), EditorScale.px(TOOL));
        boolean plusHover = ImGui.isItemHovered();
        float plusButtonY = absY1+(EditorScale.px(TAB_BAR_H) - 1f-EditorScale.px(TOOL)) * 0.5f;
        if(plusHover) drawList.addRectFilled(plusX, plusButtonY, plusX+EditorScale.px(TOOL), plusButtonY + EditorScale.px(TOOL), CosmosColors.text(0.08f), TAB_ROUNDING);
        icon(drawList, "add", plusX + (EditorScale.px(TOOL) - EditorScale.px(ICON_SZ))*0.5f, plusButtonY + (EditorScale.px(TOOL) - EditorScale.px(ICON_SZ)) * 0.5f, plusHover ? CosmosColors.text(1f) : CosmosColors.secondary(1f));
        if(plusHover) ImGui.setTooltip("New pgraph");
        int index = Math.max(0, docs.indexOf(active));
        float targetX = absX + TAB_LEFT+tabW * index - tabScroll;
        if (tabUnderline.neverPlaced() || over) {
            tabUnderline.jumpTo(targetX, tabW);
        } else {
            tabUnderline.slideTo(targetX, tabW, UNDERLINE_SPEED, dt);
        }
        drawList.pushClipRect(absX + TAB_LEFT, absY1, absX + TAB_LEFT + view, absY2, true);
        if (count > 0) drawList.addRectFilled(tabUnderline.left() + 4f, absY2 - UNDERLINE_W, tabUnderline.left() + tabUnderline.width() - 4f, absY2,
                CosmosColors.dullBlueSteel(1f), UNDERLINE_W * 0.5f);
        drawList.popClipRect();
        if(over) {
            float thumb = view*view / content;
            float thumbX = absX + TAB_LEFT + (view - thumb)*(tabScroll / maxScroll);
            drawList.addRectFilled(thumbX, absY1 + 1f, thumbX + thumb, absY1 + 2.5f, CosmosColors.text(0.7f), 1f);
        }

        if (closing != null) {
            closeDoc(closing);
        } else if(plus) {
            add(blank());
        }else if(clicked != null && clicked != active) {
            active = clicked;
            expanded = false;
        }
        return absX + TAB_LEFT + Math.min(content, view) + 4f + EditorScale.px(TOOL);
    }

    private void saveActive() {
        GraphDoc doc = active;
        if(doc == null) return;
        doc.pullPreview();
        if(doc.file == null){
            files.begin(FilesView.Mode.SAVE, doc, saveX, saveY);
            return;
        }
        try {
            GeneratorFiles.save(GeneratorPaths.graphs(), doc.file, doc.canvas.graph());
            saved(doc, doc.file);
        } catch (IOException | RuntimeException e) {
            say("save failed: " + e.getMessage());
            EditorMod.LOGGER.error("generator save failed", e);
        }
    }

    @Override
    public void importFile() {
        if(importing) return;
        importing = true;
        // the native dialog blocks, so it cant run on the render thread
        Thread thread = new Thread(() -> {
            String pickedPath = "";
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filter = stack.mallocPointer(1);
                filter.put(stack.UTF8("*.pgraf"));
                filter.flip();
                String file = TinyFileDialogs.tinyfd_openFileDialog("Import pgraf", lastDir, filter, "Planet graph", false);
                if(file != null) pickedPath = file;
            } catch (Throwable t) {
                EditorMod.LOGGER.error("file dialog failed", t);
                importProblem = "the file dialog is not available here";
            }
            picked.set(pickedPath);
        }, "cosmos-generator-import");
        thread.setDaemon(true);
        thread.start();
    }

    private void pollImport() {
        String file=picked.getAndSet(null);
        if (file == null) return;
        importing = false;
        String problem = importProblem;
        importProblem = null;
        if(problem != null) say(problem);
        if(file.isBlank()) return;
        try {
            Path source = Path.of(file);
            if (source.getParent() != null) lastDir = source.getParent() + File.separator;
            byte[] bytes = Files.readAllBytes(source);
            PgrafReader.Result fresh = PgrafReader.read(bytes);
            String leaf = source.getFileName().toString();
            if (leaf.toLowerCase().endsWith(".pgraf")) leaf=leaf.substring(0, leaf.length() - 6);
            String base = GeneratorFiles.fileName(leaf);
            String name = base;
            int copyN = 2;
            while(GeneratorFiles.exists(GeneratorPaths.graphs(), name)) name = base + "_" + copyN++;
            Files.createDirectories(GeneratorPaths.graphs().resolve(name));
            Files.write(GeneratorPaths.graphs().resolve(name).resolve(name + ".pgraf"), bytes);
            openDoc(name, name, fresh.graph());
            say("imported " + name + ".pgraf");
        } catch (IOException | RuntimeException err){
            say("import failed: " + err.getMessage());
            EditorMod.LOGGER.error("generator import failed", err);
        }
    }
}
