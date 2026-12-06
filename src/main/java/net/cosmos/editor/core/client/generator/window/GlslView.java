package net.cosmos.editor.core.client.generator.window;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import java.util.ArrayList;
import java.util.List;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.generator.compile.CompileResult;
import net.cosmos.editor.core.generator.compile.GraphCompiler;
import net.cosmos.editor.core.generator.graph.Graph;

public class GlslView {
    private static final float PAD_X = 14f;
    private static final float GAP = 10f;

    private final GraphCompiler compiler = new GraphCompiler();
    private List<String[]> lines = new ArrayList<>();
    private CompileResult compileResult;
    private int seen = -1;
    private String glError;

    public CompileResult refresh(Graph graph, int revision) {
        if(compileResult == null || revision != seen) {
            compileResult = compiler.compile(graph);
            seen = revision;
            lines.clear();
        }
        return compileResult;
    }

    public void invalidate() {
        compileResult = null;
        seen = -1;
        lines.clear();
    }

    public void glError(String error){
        glError = error;
    }

    public void render(Graph graph, int revision) {
        refresh(graph, revision);

        float availableWidth=ImGui.getContentRegionAvailX();
        float availableHt = ImGui.getContentRegionAvailY();
        // System.out.println("availableHeight: " + availableHeight);
        if(availableWidth < 4f || availableHt < 4f) return;
        ImGui.pushStyleColor(ImGuiCol.ChildBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, PAD_X, 10f);
        ImGui.beginChild("##glslView", availableWidth, availableHt, false, ImGuiWindowFlags.HorizontalScrollbar);
        body();
        ImGui.endChild();
        ImGui.popStyleVar(1);
        ImGui.popStyleColor(1);
    }

    private void body() {
        if (lines.size() != compileResult.shaders().size()) {
            lines.clear();
            for (CompileResult.Shader shader : compileResult.shaders()) lines.add(shader.glsl().split("\n"));
        }
        for(String note : compileResult.notes()) {
            line(note, CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B);
        }
        if(glError != null) {
            for(String text : glError.split("\n")) {
                line("GL: " + text, CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B);
            }
        }
        if(!compileResult.notes().isEmpty() || glError != null) gap();

        for(int shaderIndex = 0; shaderIndex < compileResult.shaders().size(); shaderIndex++){
            line(compileResult.shaders().get(shaderIndex).title(), CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B);
            gap();
            for (String text : lines.get(shaderIndex)){
                line(text.isEmpty() ? " " : text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B);
            }
            gap();
        }
    }

    private void line(String text, float red, float green, float blue) {
        ImGui.pushStyleColor(ImGuiCol.Text, red, green, blue, 1f);
        ImGui.text(text);
        ImGui.popStyleColor(1);
    }

    private void gap() {
        ImGui.setCursorPosY(ImGui.getCursorPosY() + GAP);
    }
}
