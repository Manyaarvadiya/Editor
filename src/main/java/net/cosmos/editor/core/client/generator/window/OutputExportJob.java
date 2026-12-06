package net.cosmos.editor.core.client.generator.window;

import imgui.ImDrawList;
import imgui.ImGui;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.cosmos.editor.EditorMod;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.generator.io.GeneratorFiles;

// the "export every generated image" button, as one job: wait for the bank to finish, queue every slot, write pngs a couple at a time
// only needs the open doc list and a way to say things, so it is its own class
class OutputExportJob {
    private final List<GraphDoc> openDocs;
    private final Consumer<String> say;
    private long lastFinishedAtNanos;
    private List<String> slotsLeft=new ArrayList<>();
    private int slotTotal;
    private String outputFolder;
    private GraphDoc docBeingExported;
    private GraphDoc docWaitingForGeneration;
    private int framesWaited;
    private int framesIdle;

    OutputExportJob(List<GraphDoc> openDocs, Consumer<String> say) {
        this.openDocs = openDocs;
        this.say = say;
    }

    // 1 right after an export finished, fades to 0 over 1.4 seconds, the export tab uses it to glow
    float flash() {
        return Math.max(0f, 1f - (System.nanoTime() - lastFinishedAtNanos) / 1_400_000_000f);
    }

    void start(GraphDoc doc) {
        if (doc == null || slotTotal > 0 || docWaitingForGeneration != null) return;
        doc.bank.wantAll(true);
        if(!doc.bank.upToDate(doc.canvas.graph())) {
            doc.bank.request();
            docWaitingForGeneration = doc;
            framesWaited = 0;
            framesIdle = 0;
            return;
        }
        begin(doc);
    }

    private void begin(GraphDoc doc) {
        slotsLeft.clear();
        slotsLeft.addAll(doc.bank.exportable());
        slotTotal = slotsLeft.size();
        docBeingExported = doc;
        outputFolder = GeneratorFiles.fileName(doc.name);
        if (slotTotal == 0) say.accept("nothing to export");
    }

    void tick() {
        if(docWaitingForGeneration != null) {
            GraphDoc doc = docWaitingForGeneration;
            framesWaited++;
            framesIdle = doc.bank.busy() ? 0 : framesIdle + 1;
            if(!openDocs.contains(doc)) {
                docWaitingForGeneration = null;
            } else if(framesWaited > 5 && framesIdle > 3) {
                docWaitingForGeneration = null;
                if (doc.bank.upToDate(doc.canvas.graph())) {
                    begin(doc);
                }else {
                    say.accept("generation did not finish, nothing exported");
                }
            }
        }
        if (slotTotal <= 0) return;
        if(slotsLeft.isEmpty() || !openDocs.contains(docBeingExported)) {
            // the reads and png writes run in the background now, wait until they are really finished
            if(docBeingExported != null && docBeingExported.bank.exporting()) return;
            String failure = docBeingExported == null ? null : docBeingExported.bank.takeExportFailure();
            if(docBeingExported != null && openDocs.contains(docBeingExported)) {
                docBeingExported.bank.exportDone();
                docBeingExported.bank.wantAll(false);
            }
            slotTotal = 0;
            slotsLeft.clear();
            lastFinishedAtNanos = System.nanoTime();
            say.accept(failure != null ? "export failed: " + failure : "exported to cosmos/generator/outputs/" + outputFolder);
            return;
        }
        // each read holds a full size native buffer until its png is written, so keep only a couple in flight
        if (docBeingExported.bank.exportsInFlight() >= 2) return;
        String slot = slotsLeft.remove(0);
        // System.out.println(slot);
        try {
            docBeingExported.bank.exportOne(outputFolder, slot);
        } catch (IOException | RuntimeException e) {
            say.accept("export failed: " + e.getMessage());
            EditorMod.LOGGER.error("generator export failed", e);
            slotsLeft.clear();
        }
    }

    // v1, text in the corner
    // void drawProgress(float sw, float sh) {
    //     if (slotTotal <= 0) return;
    //     ImGui.getForegroundDrawList().addText(sw - 120f, sh - 30f, -1, "exporting " + (slotTotal - slotsLeft.size()) + "/" + slotTotal);
    // }
    void drawProgress(float screenW, float screenH) {
        if(slotTotal <= 0) return;
        float done = (slotTotal - slotsLeft.size()) / (float) slotTotal;
        float barWidth=260f;
        float barHeight = 8f;
        float barX = (screenW - barWidth) * 0.5f;
        float barY=(screenH - barHeight) * 0.5f;
        ImDrawList drawList = ImGui.getForegroundDrawList();
        String text = "Exporting " + (slotTotal-slotsLeft.size()) + "/" + slotTotal;
        float textW=ImGui.calcTextSize(text).x;
        drawList.addRectFilled(barX - 16f, barY - 30f, barX + barWidth + 16f, barY+barHeight + 16f, CosmosColors.argb(CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.95f), 8f);
        drawList.addText(barX + (barWidth - textW)*0.5f, barY - 22f, CosmosColors.text(1f), text);
        drawList.addRectFilled(barX, barY, barX + barWidth, barY+barHeight, CosmosColors.text(0.12f), 4f);
        drawList.addRectFilled(barX, barY, barX + Math.max(barHeight, barWidth*done), barY+barHeight, CosmosColors.dullBlueSteel(1f), 4f);
    }
}
