package net.cosmos.editor.core.generator.nodes;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.cosmos.editor.core.generator.graph.NodeType;
import net.cosmos.editor.core.generator.graph.ParamSpec;
import net.cosmos.editor.core.generator.graph.Pin;
import net.cosmos.editor.core.generator.graph.PinType;
import net.cosmos.editor.core.util.TinyJsonParser;

final class NodeLibrary {
    private static final String ROOT = "/assets/editor/generator/";

    private NodeLibrary() {}

    // nodes were a static block in NodeTypes once
    // static {
    //     add(new NodeType("noise.perlin", "Noise", "Perlin", "noise", List.of(), List.of(new Pin("out", PinType.COLOR, null, null)), List.of(), "..."));
    //     add(new NodeType("math.add", "Math", "Add", "math", ...));
    //     // ... 70 more
    // }
    static List<NodeType> load() {
        List<NodeType> out = new ArrayList<>();
        for(Object file : TinyJsonParser.array(TinyJsonParser.parse(read("nodes/index.json")))){
            Map<String, Object> category = TinyJsonParser.object(TinyJsonParser.parse(read("nodes/" + file + ".json")));
            String name = (String) category.get("category");
            for(Object node : TinyJsonParser.array(category.get("nodes"))) out.add(node(name, TinyJsonParser.object(node)));
        }
        return List.copyOf(out);
    }

    private static NodeType node(String category, Map<String, Object> json) {
        String shader = (String) json.get("glsl");
        // System.out.println(shader);
        NodeType type=new NodeType(
                (String) json.get("id"), category, (String) json.get("title"), (String) json.get("icon"),
                pins(json.get("inputs")), pins(json.get("outputs")), params(json.get("params")),
                shader.isEmpty() ? "" : read("shaders/" + shader));
        if(json.get("needs") != null) {
            List<Object> masks = TinyJsonParser.array(json.get("needs"));
            int[] needs = new int[masks.size()];
            for (int i = 0; i < needs.length; i++) needs[i] = ((Float) masks.get(i)).intValue();
            type.needMasks(needs);
        }
        return type;
    }

    private static List<Pin> pins(Object json) {
        List<Pin> out = new ArrayList<>();
        for(Object jsonEntry : TinyJsonParser.array(json)) {
            Map<String, Object> pin = TinyJsonParser.object(jsonEntry);
            out.add(new Pin((String) pin.get("name"), PinType.valueOf((String) pin.get("type")), (Float) pin.get("def"), (String) pin.get("expr")));
        }
        return List.copyOf(out);
    }

    private static List<ParamSpec> params(Object json){
        List<ParamSpec> out = new ArrayList<>();
        for (Object rawEntry : TinyJsonParser.array(json)) {
            Map<String, Object> param = TinyJsonParser.object(rawEntry);
            List<String> options = new ArrayList<>();
            for (Object option : TinyJsonParser.array(param.get("options"))) options.add((String) option);
            List<Object> init = TinyJsonParser.array(param.get("init"));
            float[] values = new float[init.size()];
            for (int i = 0; i < values.length; i++) values[i] = (Float) init.get(i);
            out.add(ParamSpec.of((String) param.get("name"), ParamSpec.Kind.valueOf((String) param.get("kind")),
                    (Float) param.get("min"), (Float) param.get("max"), options, values));
        }
        return List.copyOf(out);
    }

    private static String read(String path){
        try (InputStream in = NodeLibrary.class.getResourceAsStream(ROOT + path)) {
            if (in == null) throw new IllegalStateException("missing asset " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("unreadable asset " + path, e);
        }
    }
}
