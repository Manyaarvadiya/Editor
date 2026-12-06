package net.cosmos.editor.core.generator.compile;


import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.cosmos.editor.core.generator.graph.Graph;
import net.cosmos.editor.core.generator.graph.Link;
import net.cosmos.editor.core.generator.graph.Node;
import net.cosmos.editor.core.generator.graph.ParamSpec;
import net.cosmos.editor.core.generator.graph.Pin;
import net.cosmos.editor.core.generator.graph.PinType;

public class GraphCompiler {
    public static final String MAIN_MARK = "//@@MAIN\n";
    private static final String NORMAL_ID = "height.normal";
    private static final Pattern TOKEN = Pattern.compile("\\{([iop])(\\d+)(?:\\.([abncs]))?\\}");

    private Map<Node, List<Link>> inbound = new HashMap<>();
    private Map<Node, List<Link>> outbound = new HashMap<>();

    public CompileResult compile(Graph graph) {
        List<CompileResult.Shader> shaders = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        List<Node> roots = new ArrayList<>();
        inbound=new HashMap<>();
        outbound = new HashMap<>();
        for (Link link : graph.links()){
            // two maps keyed by node, one lookup says what feeds it and what it feeds
            inbound.computeIfAbsent(link.to, linkedNode -> new ArrayList<>()).add(link);
            outbound.computeIfAbsent(link.from, linkedNode -> new ArrayList<>()).add(link);
        }
        for (Node node : graph.nodes()) {
            if(node.type.typeId.startsWith("output.")) roots.add(node);
        }
        // for (Node n : graph.nodes()) if (n.type.typeId.equals("output.color")) roots.add(n);
        // single output only at first
        roots.sort(Comparator.comparingInt((Node node) -> node.nodeId));
        if (roots.isEmpty()) notes.add("No output node in the graph");
        //System.out.println("roots " + roots.size());
        for(Node root : roots) shaders.add(build(graph, root, notes));
        return new CompileResult(shaders, notes);
    }

    // old build, no cycle check
    // private String build(Graph graph, Node root) {
    //     StringBuilder out = new StringBuilder();
    //     for (Node n : graph.nodes()) {
    //         out.append(n.type.glsl);
    //     }
    //     return out.toString();
    // }
    private CompileResult.Shader build(Graph graph, Node root, List<String> notes){
        String title = root.type.title + " #" + root.nodeId;
        PinType kind = root.type.inputs.isEmpty() ? PinType.COLOR : root.type.inputs.get(0).type;
        Set<Node> reached = new HashSet<>();
        collect(graph, root, reached);
        List<Node> order = order(graph, reached);
        if (order == null){
            note(notes, title + ": cycle in the graph");
            return new CompileResult.Shader(title, "", kind);
        }
        StringBuilder out = new StringBuilder();
        StringBuilder funcs = new StringBuilder();
        for(Node node : order) {
            if (node == root) continue;
            emit(graph, node, out, funcs, notes);
        }
        if (root.type.inputs.isEmpty()) {
            note(notes, title + ": output has no input pin");
            return new CompileResult.Shader(title, "", kind);
        }
        Pin pin = root.type.inputs.get(0);
        out.append(GlslText.type(pin.type)).append(" result = ").append(rootValue(graph, root)).append(";\n");
        String text = funcs.length() == 0 ? out.toString() : funcs + MAIN_MARK + out;
        RunPlan plan = null;
        try {
            plan = RunPlan.of(graph, root);
        } catch (IllegalStateException planFailure) {
            note(notes, title + ": " + planFailure.getMessage());
            return new CompileResult.Shader(title, "", kind);
        }
        return new CompileResult.Shader(title, text, kind, plan);
    }

    private void collect(Graph graph, Node node, Set<Node> out){
        if (!out.add(node)) return;
        for(Link link : inbound.getOrDefault(node, List.of())) {
            // height input of a normal node ends up in its own heightOf function, dont emit it twice
            if (node.type.typeId.equals(NORMAL_ID) && link.toPin == 0 && !node.type.glsl.isEmpty()) continue;
            collect(graph, link.from, out);
        }
    }

    private List<Node> order(Graph graph, Set<Node> reached){
        Map<Node, Integer> pending = new HashMap<>();
        for (Node node : reached) pending.put(node, 0);
        for(Node node : reached){
            for(Link link : inbound.getOrDefault(node, List.of())) {
                if(reached.contains(link.from)) pending.merge(node, 1, Integer::sum);
            }
        }
        // kahn with the queue sorted by id so the same graph allways gives the same text
        PriorityQueue<Node> ready = new PriorityQueue<>(Comparator.comparingInt((Node node) -> node.nodeId));
        for(Node node : reached){
            if (pending.get(node) == 0) ready.add(node);
        }
        List<Node> order = new ArrayList<>();
        while (!ready.isEmpty()){
            Node node = ready.poll();
            order.add(node);
            for (Link link : outbound.getOrDefault(node, List.of())) {
                if (!reached.contains(link.to)) continue;
                int left = pending.merge(link.to, -1, Integer::sum);
                if (left == 0) ready.add(link.to);
            }
        }
        return order.size() == reached.size() ? order : null;
    }

    private void emit(Graph graph, Node node, StringBuilder out, StringBuilder funcs, List<String> notes) {
        if(node.type.typeId.equals(NORMAL_ID) && linkInto(node, 0) != null && emitNormal(graph, node, out, funcs, notes)) return;
        for (int outputIndex = 0; outputIndex < node.type.outputs.size(); outputIndex++){
            out.append(GlslText.type(node.type.outputs.get(outputIndex).type)).append(' ').append(var(node, outputIndex)).append(";\n");
        }
        if (node.type.glsl.isEmpty()){
            for (int outputIndex = 0; outputIndex < node.type.outputs.size(); outputIndex++) {
                out.append(var(node, outputIndex)).append(" = ").append(GlslText.zero(node.type.outputs.get(outputIndex).type)).append(";\n");
            }
            note(notes, node.type.title + ": glsl not implemented yet");
            out.append('\n');
            return;
        }
        out.append("{\n");
        for (int inputIndex = 0; inputIndex < node.type.inputs.size(); inputIndex++) {
            out.append("    ").append(GlslText.type(node.type.inputs.get(inputIndex).type)).append(" i").append(inputIndex)
                    .append(" = ").append(input(graph, node, inputIndex)).append(";\n");
        }
        for (String line : expand(node, notes).split("\n")) {
            if (!line.isBlank()) out.append("    ").append(line).append('\n');
        }
        out.append("}\n\n");
    }

    private boolean emitNormal(Graph graph, Node node, StringBuilder out, StringBuilder funcs, List<String> notes){
        Link source = linkInto(node, 0);
        Set<Node> upstream = new HashSet<>();
        collect(graph, source.from, upstream);
        List<Node> order = order(graph, upstream);
        if(order == null) return false;
        String name = "heightOf" + node.nodeId;
        funcs.append("float ").append(name).append("(vec3 p) {\n");
        for (Node feeder : order) emit(graph, feeder, funcs, funcs, notes);
        Pin pin=source.from.type.outputs.get(source.fromPin);
        funcs.append("    return ").append(GlslText.coerce(var(source.from, source.fromPin), pin.type, PinType.FLOAT)).append(";\n}\n\n");
        out.append(GlslText.type(node.type.outputs.get(0).type)).append(' ').append(var(node, 0)).append(";\n");
        out.append("{\n");
        out.append("    float k = ").append(input(graph, node, 1)).append(";\n");
        out.append("    float cap = ").append(param(node.type.params.get(0), node.values[0], null)).append(";\n");
        // the 3 taps go trough a loop so the height graph is only compiled once
        out.append("    vec3 ex = pdx * pstep;\n");
        out.append("    vec3 ey = pdy * pstep;\n");
        out.append("    float hs[3];\n");
        out.append("    for (int q = 0; q < uTaps; q++) {\n");
        out.append("        vec3 pq = p;\n");
        out.append("        if (q == 1) pq = foldCube(p + ex, pn);\n");
        out.append("        if (q == 2) pq = foldCube(p + ey, pn);\n");
        out.append("        hs[q] = ").append(name).append("(pq);\n");
        out.append("    }\n");
        out.append("    float h0 = hs[0];\n");
        out.append("    float gx = hs[1] - h0;\n");
        out.append("    float gy = hs[2] - h0;\n");
        // tanh keeps the slope length under cap without a hard edge
        out.append("    vec2 s = vec2(-gx, -gy) * k * (cap > 0.0 ? 1.0 : 64.0) * (0.00390625 / pstep);\n");
        out.append("    if (cap > 0.0) {\n");
        out.append("        float m = length(s) + 0.000001;\n");
        out.append("        s *= cap * tanh(m / cap) / m;\n");
        out.append("        ").append(var(node, 0)).append(" = vec3(s, sqrt(max(1.0 - dot(s, s), 0.000001)));\n");
        out.append("    } else {\n");
        out.append("        ").append(var(node, 0)).append(" = normalize(vec3(s, 1.0));\n");
        out.append("    }\n");
        out.append("}\n\n");
        return true;
    }

    private String expand(Node node, List<String> notes) {
        Matcher match = TOKEN.matcher(node.type.glsl);
        StringBuilder out = new StringBuilder();
        while (match.find()){
            String tokenText = token(node, match.group(1), Integer.parseInt(match.group(2)), match.group(3));
            if(tokenText == null) {
                note(notes, node.type.title + ": bad template token " + match.group());
                tokenText = "0";
            }
            match.appendReplacement(out, Matcher.quoteReplacement(tokenText));
        }
        match.appendTail(out);
        return out.toString();
    }

    private String token(Node node, String kind, int index, String part){
        switch (kind) {
            case "i":
                return part == null && index < node.type.inputs.size() ? "i" + index : null;
            case "o":
                return part == null && index < node.type.outputs.size() ? var(node, index) : null;
            default:
                return index < node.type.params.size() ? param(node.type.params.get(index), node.values[index], part) : null;
        }
    }

    private String param(ParamSpec spec, float[] values, String part) {
        if(spec.kind == ParamSpec.Kind.GRADIENT) {
            if(part == null || !(part.equals("a") || part.equals("b"))) return null;
            return GlslText.color(values, part.equals("a") ? 0 : 4);
        }
        if (spec.kind == ParamSpec.Kind.PALETTE) return palette(values, part);
        if(part != null) return null;
        return switch (spec.kind) {
            case FLOAT -> GlslText.number(values[0]);
            case COLOR -> GlslText.color(values, 0);
            default -> String.valueOf(Math.round(values[0]));
        };
    }

    private String palette(float[] values, String part){
        int count = Math.max(1, Math.min(ParamSpec.PALETTE_MAX, Math.round(values[0])));
        if (part == null) return null;
        if (part.equals("n")) return String.valueOf(count);
        StringBuilder out = new StringBuilder();
        if (part.equals("c")) {
            out.append("vec3[").append(count).append("](");
            for (int stopIndex = 0; stopIndex < count; stopIndex++){
                if (stopIndex > 0) out.append(", ");
                out.append("vec3(").append(GlslText.number(values[1 + stopIndex * 4])).append(", ")
                        .append(GlslText.number(values[2 + stopIndex * 4])).append(", ")
                        .append(GlslText.number(values[3+stopIndex*4])).append(")");
            }
            return out.append(")").toString();
        }
        if (!part.equals("s")) return null;
        // stops are weights, they turn into running cuts and the last cut is forced to 1
        float total = 0f;
        //System.out.printf("palette total %s%n", total);
        for (int stopIndex = 0; stopIndex < count; stopIndex++) total += Math.max(0f, values[4 + stopIndex * 4]);
        out.append("float[").append(count).append("](");
        float run = 0f;
        for (int stopIndex = 0; stopIndex < count; stopIndex++) {
            run += total > 0f ? Math.max(0f, values[4 + stopIndex * 4]) / total : 1f / count;
            if(stopIndex > 0) out.append(", ");
            out.append(GlslText.number(stopIndex == count - 1 ? 1f : run));
        }
        return out.append(")").toString();
    }

    private String input(Graph graph, Node node, int index) {
        Pin pin = node.type.inputs.get(index);
        Link link = linkInto(node, index);
        if(link == null && pin.expr != null && pin.expr.startsWith("@p")) {
            float paramValue = node.values[Integer.parseInt(pin.expr.substring(2))][0];
            return GlslText.coerce(GlslText.number(paramValue), PinType.FLOAT, pin.type);
        }
        if (link == null && pin.expr != null) return pin.expr;
        if (link == null) return GlslText.coerce(GlslText.number(pin.def), PinType.FLOAT, pin.type);
        Pin source = link.from.type.outputs.get(link.fromPin);
        return GlslText.coerce(var(link.from, link.fromPin), source.type, pin.type);
    }

    private String rootValue(Graph graph, Node root) {
        if (linkInto(root, 0) == null){
            if (root.type.typeId.startsWith("output.albedo") && root.values.length > 0) return GlslText.color(root.values[0], 0);
            if (root.type.typeId.equals("output.normal")) return "vec3(0.0, 0.0, 1.0)";
        }
        return input(graph, root, 0);
    }

    private Link linkInto(Node node, int pin) {
        for (Link link : inbound.getOrDefault(node, List.of())){
            if (link.toPin == pin) return link;
        }
        return null;
    }

    private String var(Node node, int pin) {
        return "n" + node.nodeId + "_o" + pin;
    }

    private void note(List<String> notes, String text) {
        if (!notes.contains(text)) notes.add(text);
    }
}
