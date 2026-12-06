package net.cosmos.editor.core.generator.nodes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.cosmos.editor.core.generator.graph.NodeType;
import net.cosmos.editor.core.generator.graph.ParamSpec;
import net.cosmos.editor.core.generator.graph.Pin;
import net.cosmos.editor.core.generator.graph.PinType;

public final class NodeFusion {
    private static final Pattern TOKEN = Pattern.compile("\\{([iop])(\\d+)((?:\\.[abncs])?)\\}");
    private static final Map<String, NodeType> CACHE = new HashMap<>();

    private NodeFusion() {}

    public static String lastStage(String fusedId) {
        String currentStage = fusedId;
        while (currentStage.startsWith("fuse(") && currentStage.endsWith(")")) {
            List<String> parts = split(currentStage.substring(5, currentStage.length() - 1));
            if(parts.size() != 4) break;
            currentStage = parts.get(1);
        }
        return currentStage;
    }

    public static String id(String first, String second, int pin, int output) {
        return "fuse(" + first + "|" + second + "|" + pin + "|" + output + ")";
    }


    // CACHE is a plain HashMap, thats why the whole method is synchronized
    public static synchronized NodeType build(String fusedId){
        NodeType cached = CACHE.get(fusedId);
        if(cached != null) return cached;
        // Note: the second node's param indices are shifted by the parameter count of the first.
        //NodeType made = fuse(id, first, second, pin);
        if (!fusedId.startsWith("fuse(") || !fusedId.endsWith(")")) return null;
        List<String> parts = split(fusedId.substring(5, fusedId.length() - 1));
        if (parts.size() != 4) return null;
        NodeType first = NodeTypes.byId(parts.get(0));
        NodeType second = NodeTypes.byId(parts.get(1));
        if (first == null || second == null) return null;
        int pin;
        int output;
        try {
            pin = Integer.parseInt(parts.get(2));
            output = Integer.parseInt(parts.get(3));
        } catch (NumberFormatException err) {
            return null;
        }
        if (pin < 0 || pin >= second.inputs.size() || output < 0 || output >= first.outputs.size()) return null;
        NodeType made = fuse(fusedId, first, second, pin, output);
        CACHE.put(fusedId, made);
        return made;
    }


    private static List<String> split(String body) {
        List<String> out = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for(int charPos = 0; charPos < body.length(); charPos++) {
            char symbol = body.charAt(charPos);
            if (symbol == '(') depth++;
            else if (symbol == ')') depth--;
            else if (symbol == '|' && depth == 0) {
                out.add(body.substring(start, charPos));
                start = charPos+1;
            }
        }
        out.add(body.substring(start));
        return out;
    }

    private static NodeType fuse(String fusedId, NodeType first, NodeType second, int pin, int output) {
        int shift = first.params.size();
        // if (shift > 0) System.out.println("fuse got shift");
        List<Pin> inputs = new ArrayList<>(first.inputs);
        String[] firstIn = new String[first.inputs.size()];
        for (int pinIndex = 0; pinIndex < firstIn.length; pinIndex++) firstIn[pinIndex] = "{i" + pinIndex + "}";
        String[] secondIn = new String[second.inputs.size()];
        String name = "fz0";
        // first fzN that neither glsl uses yet
        for (int suffixCount = 0; ; suffixCount++) {
            name = "fz" + suffixCount;
            if (!first.glsl.contains(name) && !second.glsl.contains(name)) break;
        }
        for(int secondIdx = 0; secondIdx < secondIn.length; secondIdx++) {
            if(secondIdx == pin) {
                secondIn[secondIdx] = name;
                continue;
            }
            Pin secondPin = second.inputs.get(secondIdx);
            String expr = secondPin.expr;
            if (expr != null && expr.startsWith("@p")) expr = "@p" + (Integer.parseInt(expr.substring(2)) + shift);
            secondIn[secondIdx] = "{i" + inputs.size() + "}";
            inputs.add(new Pin(secondPin.name, secondPin.type, secondPin.def, expr));
        }
        String[] firstOut = new String[first.outputs.size()];
        StringBuilder decl = new StringBuilder();
        for(int outputIndex = 0; outputIndex < firstOut.length; outputIndex++) {
            firstOut[outputIndex] = outputIndex == output ? name : name + "_" + outputIndex;
            PinType outputPinType = first.outputs.get(outputIndex).type;
            decl.append(typeName(outputPinType)).append(' ').append(firstOut[outputIndex]).append(" = ").append(zero(outputPinType)).append(";\n");
        }
        String[] secondOut=new String[second.outputs.size()];
        for(int outputIndex = 0; outputIndex < secondOut.length; outputIndex++) secondOut[outputIndex] = "{o" + outputIndex + "}";
        List<ParamSpec> params = new ArrayList<>(first.params);
        params.addAll(second.params);
        StringBuilder glsl = new StringBuilder(decl);
        glsl.append("{\n").append(rewrite(first.glsl, firstIn, firstOut, 0, first.params.size())).append("\n}\n");
        glsl.append("{\n").append(rewrite(second.glsl, secondIn, secondOut, shift, second.params.size())).append("\n}\n");
        return new NodeType(fusedId, second.category, first.title + " > " + second.title, second.icon, inputs, second.outputs, params, glsl.toString());
    }

    private static String rewrite(String glsl, String[] inNames, String[] outNames, int shift, int paramCount){
        Matcher match = TOKEN.matcher(glsl);
        StringBuilder text = new StringBuilder();
        while (match.find()) {
            String kind=match.group(1);
            int index = Integer.parseInt(match.group(2));
            String part = match.group(3);
            String replacement;
            if (kind.equals("i")) replacement = part.isEmpty() && index < inNames.length ? inNames[index] : "0";
            else if(kind.equals("o")) replacement = part.isEmpty() && index < outNames.length ? outNames[index] : "0";
            else replacement = index < paramCount ? "{p" + (index + shift) + part + "}" : "0";
            match.appendReplacement(text, Matcher.quoteReplacement(replacement));
        }
        match.appendTail(text);
        return text.toString();
    }

    private static String typeName(PinType type) {
        return switch (type){
            case FLOAT -> "float";
            case VEC2 -> "vec2";
            case VEC3 -> "vec3";
            case COLOR -> "vec4";
        };
    }

    private static String zero(PinType type) {
        return switch (type) {
            case FLOAT -> "0.0";
            case VEC2 -> "vec2(0.0)";
            case VEC3 -> "vec3(0.0)";
            case COLOR -> "vec4(0.0)";
        };
    }
}
