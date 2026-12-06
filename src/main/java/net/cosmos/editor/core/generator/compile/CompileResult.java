package net.cosmos.editor.core.generator.compile;

import java.util.List;
import net.cosmos.editor.core.generator.graph.PinType;

public record CompileResult(List<Shader> shaders, List<String> notes) {
    public record Shader(String title, String glsl, PinType type, RunPlan plan) {
        public Shader(String title, String glsl, PinType type) {
            this(title, glsl, type, null);
        }
    }
}
