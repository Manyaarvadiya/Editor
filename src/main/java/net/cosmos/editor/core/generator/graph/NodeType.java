package net.cosmos.editor.core.generator.graph;

import java.util.List;
import java.util.Arrays;

public class NodeType {
    public String typeId;
    public String category;
    public final String title;
    public String icon;
    public final List<Pin> inputs;
    public final List<Pin> outputs;
    public final List<ParamSpec> params;
    public String glsl;
    private int[] needs;

    public static String standardCategory(String rawCategory){
        if(rawCategory == null) return "Math";
        switch (rawCategory) {
            case "Cracks": return "Features";
            case "Textures": case "Field": return "Noise";
            case "Convert": return "Math";
            case "Geometry": return "Vector";
            case "Planet": case "World": case "Relief": case "Moon": return "Terrain";
            case "Image": return "Input";
            default: return rawCategory;
        }
    }

    public NodeType(String typeId, String category, String title, String icon, List<Pin> inputs, List<Pin> outputs) {
        this(typeId, category, title, icon, inputs, outputs, List.of(), "");
    }

    public NodeType(String typeId, String category, String title, String icon, List<Pin> inputs, List<Pin> outputs, List<ParamSpec> params, String glsl){
        this.typeId = typeId;
        this.category = standardCategory(category);
        this.title = title;
        this.icon = icon;
        this.inputs = inputs;
        this.outputs = outputs;
        this.params = params;
        this.glsl = glsl;
    }

    public NodeType needs(int output, int... inputs) {
        if (needs == null) {
            needs = new int[outputs.size()];
            Arrays.fill(needs, -1);
        }
        int mask = 0;
        for(int input : inputs) mask |= 1 << input;
        needs[output] = mask;
        return this;
    }

    public int[] needMasks() { return needs == null ? null : needs.clone(); }

    public NodeType needMasks(int[] masks){
        needs = masks == null ? null : masks.clone();
        return this;
    }

    public boolean needsInput(int output, int input){
        return needs == null || (needs[output] & (1 << input)) != 0;
    }
}
