package net.cosmos.editor.core.generator.compile;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.cosmos.editor.core.generator.graph.NodeType;
import net.cosmos.editor.core.generator.graph.ParamSpec;
import net.cosmos.editor.core.generator.graph.Pin;
import net.cosmos.editor.core.generator.graph.PinType;

public final class NodeSource {
    private static final String PRELUDE = GlslAssets.read("prelude.glsl");
    private static final Pattern TOKEN = Pattern.compile("\\{([iop])(\\d+)(?:\\.([abncs]))?\\}");


    private static final String CONVERT = GlslAssets.read("convert.glsl");
    private static final String VERTEX = GlslAssets.read("vertex.glsl");
    private static final String UNIFORMS = GlslAssets.read("uniforms.glsl");

    private static final String[][] CELLS = {
        { "0.0", "1.0", "vec3(s, 1.0, t)", "vec3(0.0, 1.0, 0.0)", "vec3(1.0, 0.0, 0.0)", "vec3(0.0, 0.0, 1.0)" },
        { "0.0", "2.0", "vec3(s, -1.0, -t)", "vec3(0.0, -1.0, 0.0)", "vec3(1.0, 0.0, 0.0)", "vec3(0.0, 0.0, -1.0)" },
        { "1.0", "0.0", "vec3(-1.0, -t, s)", "vec3(-1.0, 0.0, 0.0)", "vec3(0.0, 0.0, 1.0)", "vec3(0.0, -1.0, 0.0)" },
        { "1.0", "1.0", "vec3(s, -t, 1.0)", "vec3(0.0, 0.0, 1.0)", "vec3(1.0, 0.0, 0.0)", "vec3(0.0, -1.0, 0.0)" },
        { "1.0", "2.0", "vec3(1.0, -t, -s)", "vec3(1.0, 0.0, 0.0)", "vec3(0.0, 0.0, -1.0)", "vec3(0.0, -1.0, 0.0)" },
        { "1.0", "3.0", "vec3(-s, -t, -1.0)", "vec3(0.0, 0.0, -1.0)", "vec3(-1.0, 0.0, 0.0)", "vec3(0.0, -1.0, 0.0)" },
    };

    private NodeSource(){}

    private static String head(boolean modern) {
        return modern ? "#version 330 core\n" : "#version 150\n#extension GL_ARB_explicit_attrib_location : enable\n";
    }

    public static String vertex(boolean modern) {
        return (modern ? "#version 330 core\n" : "#version 150\n") + VERTEX;
    }

    public static String fragment(NodeType type, int[] pal, String images, boolean modern) {
        StringBuilder out = new StringBuilder(head(modern));
        out.append("#pragma optionNV(unroll none)\n");
        out.append(PRELUDE.stripTrailing()).append('\n');
        out.append(UNIFORMS);
        out.append(images);
        out.append(CONVERT);
        for(int inputIndex = 0; inputIndex < type.inputs.size(); inputIndex++) {
            out.append("uniform sampler2D uIn").append(inputIndex).append(";\n");
            out.append("uniform int uSrc").append(inputIndex).append(";\n");
            out.append("uniform vec4 uDef").append(inputIndex).append(";\n");
        }
        for(int paramIndex = 0; paramIndex < type.params.size(); paramIndex++) declare(out, type.params.get(paramIndex), paramIndex);
        for(int outputIndex = 0; outputIndex < type.outputs.size(); outputIndex++) {
            out.append("layout(location = ").append(outputIndex).append(") out vec4 fo").append(outputIndex).append(";\n");
        }
        out.append("\nvoid main() {\n");
        // every output starts at zero, a node whose glsl never writes it still gives something
        StringBuilder zeros = new StringBuilder();
        for(int outputIndex = 0; outputIndex < type.outputs.size(); outputIndex++) zeros.append("fo").append(outputIndex).append(" = vec4(0.0); ");
        faces(out, zeros.toString());
        for (int tapIndex = 0; tapIndex < 3; tapIndex++) {
            String tap = tapIndex == 0 ? "uTapA" : tapIndex == 1 ? "uTapB" : "uTapC";
            // System.out.println(tap);
            out.append("    if (").append(tap).append(" == 1) p = foldCube(p + pdx * pstep, pn);\n");
            out.append("    else if (").append(tap).append(" == 2) p = foldCube(p + pdy * pstep, pn);\n");
        }
        for(int outputIndex = 0; outputIndex < type.outputs.size(); outputIndex++){
            PinType outputType = type.outputs.get(outputIndex).type;
            out.append("    ").append(GlslText.type(outputType)).append(" o").append(outputIndex).append(" = ").append(GlslText.zero(outputType)).append(";\n");
        }
        if(!type.glsl.isEmpty()) {
            out.append("    {\n");
            for (int inputIndex = 0; inputIndex < type.inputs.size(); inputIndex++) input(out, type.inputs.get(inputIndex), inputIndex);
            for (String line : expand(type, pal).split("\n")) {
                if (!line.isBlank()) out.append("        ").append(line).append('\n');
            }
            out.append("    }\n");
        }
        for(int outputIndex=0; outputIndex < type.outputs.size(); outputIndex++) {
            out.append("    fo").append(outputIndex).append(" = ").append(pack(type.outputs.get(outputIndex).type, "o" + outputIndex)).append(";\n");
        }
        out.append("}\n");
        return out.toString();
    }

    private static void faces(StringBuilder out, String zeros) {
        out.append("    float face = uSize.y * 0.5;\n");
        out.append("    vec2 fl = gl_FragCoord.xy;\n");
        out.append("    vec2 ext = vec2(0.0);\n");
        out.append("    if (uApron.x > 0.5) {\n");
        out.append("        if (fl.x > uApron.z) { fl.x -= 1.0; ext.x = 1.0; }\n");
        out.append("        if (fl.y < 1.0) { fl.y += 1.0; ext.y = 1.0; }\n");
        out.append("    }\n");
        out.append("    vec2 netFc = (fl + uTile) * uScale;\n");
        out.append("    if (uPix > 0) netFc = (floor(netFc / float(uPix)) + 0.5) * float(uPix);\n");
        out.append("    vec2 px = vec2(netFc.x, uSize.y - netFc.y);\n");
        out.append("    float col = floor(px.x / face);\n");
        out.append("    float row = floor(px.y / face);\n");
        out.append("    vec2 st = (px - vec2(col, row) * face) / face * 2.0 - 1.0;\n");
        out.append("    float s = st.x;\n");
        out.append("    float t = st.y;\n");
        out.append("    vec3 p;\n    vec3 pn;\n    vec3 pdx;\n    vec3 pdy;\n");
        out.append("    float pstep = 2.0 / face;\n");
        out.append("    if (uMode == 1) {\n");
        out.append("        vec2 uvs = (uPix > 0 ? netFc : (fl + uTile) * uScale + vec2(0.5 * uScale)) / uSize;\n");
        out.append("        float lonS = (uvs.x - 0.5) * 6.2831853;\n");
        out.append("        float latS = (uvs.y - 0.5) * 3.1415927;\n");
        out.append("        p = vec3(cos(latS) * cos(lonS), sin(latS), cos(latS) * sin(lonS));\n");
        out.append("        pn = p;\n");
        out.append("        pdx = vec3(-sin(lonS), 0.0, cos(lonS));\n");
        out.append("        pdy = vec3(-sin(latS) * cos(lonS), cos(latS), -sin(latS) * sin(lonS));\n");
        out.append("        pstep = 6.2831853 / uSize.x;\n");
        out.append("    }\n");
        for (int cellIndex = 0; cellIndex < CELLS.length; cellIndex++){
            String[] cell = CELLS[cellIndex];
            out.append("    else ").append("if (row == ").append(cell[0]).append(" && col == ").append(cell[1]).append(") {\n");
            out.append("        p = ").append(cell[2]).append(";\n");
            out.append("        pn = ").append(cell[3]).append(";\n");
            out.append("        pdx = ").append(cell[4]).append(";\n");
            out.append("        pdy = ").append(cell[5]).append(";\n");
            out.append("    }\n");
        }
        out.append("    else {\n        ").append(zeros).append("\n        return;\n    }\n");
        out.append("    if (ext.x > 0.5) p = foldCube(p + pdx * pstep, pn);\n");
        out.append("    if (ext.y > 0.5) p = foldCube(p + pdy * pstep, pn);\n");
    }

    public static String finish(PinType kind, boolean modern) {
        StringBuilder out = new StringBuilder(head(modern));
        out.append(CONVERT);
        out.append("uniform vec2 uTile;\nuniform ivec2 uOff;\nuniform sampler2D uIn0;\nuniform int uSrc0;\nuniform vec4 uDef0;\nout vec4 fragColor;\n");
        out.append("void main() {\n");
        out.append("    vec4 tx = uSrc0 >= 0 ? texelFetch(uIn0, ivec2(gl_FragCoord.xy - uTile) + uOff, 0) : vec4(0.0);\n");
        out.append("    ").append(GlslText.type(kind)).append(" result;\n");
        out.append("    if (uSrc0 < 0) result = ").append(unpack(kind, "uDef0")).append(";\n");
        out.append("    else result = ").append(convert(kind, "tx", "uSrc0")).append(";\n");

        out.append("    vec2 dc = gl_FragCoord.xy;\n");
        out.append("    vec3 dth = vec3(fract(52.9829189 * fract(dot(dc, vec2(0.06711056, 0.00583715)))),\n");
        out.append("                    fract(52.9829189 * fract(dot(dc + vec2(17.0, 31.0), vec2(0.06711056, 0.00583715)))),\n");
        out.append("                    fract(52.9829189 * fract(dot(dc + vec2(53.0, 7.0), vec2(0.06711056, 0.00583715)))));\n");
        out.append("    dth = (dth - 0.5) / 255.0;\n");
        String shown = switch (kind) {
            case COLOR -> "vec4(result.rgb + dth, result.a)";
            case VEC3 -> "vec4(result * 0.5 + 0.5 + (dot(result.xy, result.xy) < 0.00000001 ? vec3(0.0) : dth), 1.0)";
            case VEC2 -> "vec4(result + dth.xy, 0.0, 1.0)";
            case FLOAT -> "vec4(vec3(result) + dth, 1.0)";
        };
        out.append("    fragColor = ").append(shown).append(";\n");
        out.append("}\n");
        return out.toString();
    }

    private static void input(StringBuilder out, Pin pin, int inputIndex) {
        String glslType = GlslText.type(pin.type);
        //System.out.println("input glslType [" + glslType + "]");
        out.append("        vec4 inTex").append(inputIndex).append(" = uSrc").append(inputIndex).append(" >= 0 ? texelFetch(uIn").append(inputIndex)
                .append(", ivec2(gl_FragCoord.xy), 0) : vec4(0.0);\n");
        out.append("        ").append(glslType).append(" i").append(inputIndex).append(";\n");
        out.append("        if (uSrc").append(inputIndex).append(" == -1) i").append(inputIndex).append(" = ").append(unpack(pin.type, "uDef" + inputIndex)).append(";\n");
        if (pin.expr != null && !pin.expr.startsWith("@p")) {
            out.append("        else if (uSrc").append(inputIndex).append(" == -2) i").append(inputIndex).append(" = ").append(pin.expr).append(";\n");
        }
        out.append("        else i").append(inputIndex).append(" = ").append(convert(pin.type, "inTex" + inputIndex, "uSrc" + inputIndex)).append(";\n");
    }

    private static String unpack(PinType type, String texelText) {
        return switch (type){
            case FLOAT -> texelText + ".x";
            case VEC2 -> texelText + ".xy";
            case VEC3 -> texelText + ".xyz";
            case COLOR -> texelText;
        };
    }

    private static String convert(PinType type, String texName, String src) {
        return switch (type) {
            case FLOAT -> "cvF(" + texName + ", " + src + ")";
            case VEC2 -> "cvV2(" + texName + ", " + src + ")";
            case VEC3 -> "cvV3(" + texName + ", " + src + ")";
            case COLOR -> "cvC(" + texName + ", " + src + ")";
        };
    }

    private static String pack(PinType type, String valueText) {
        return switch(type) {
            case FLOAT -> "vec4(" + valueText + ", 0.0, 0.0, 0.0)";
            case VEC2 -> "vec4(" + valueText + ", 0.0, 0.0)";
            case VEC3 -> "vec4(" + valueText + ", 0.0)";
            case COLOR -> valueText;
        };
    }

    private static void declare(StringBuilder out, ParamSpec spec, int paramIndex) {
        switch (spec.kind){
            case FLOAT -> out.append("uniform float uP").append(paramIndex).append(";\n");
            case COLOR -> out.append("uniform vec4 uP").append(paramIndex).append(";\n");
            case GRADIENT -> out.append("uniform vec4 uP").append(paramIndex).append("A;\nuniform vec4 uP").append(paramIndex).append("B;\n");
            case PALETTE -> out.append("uniform int uP").append(paramIndex).append("N;\nuniform vec3 uP").append(paramIndex).append("C[").append(ParamSpec.PALETTE_MAX).append("];\nuniform float uP")
                    .append(paramIndex).append("S[").append(ParamSpec.PALETTE_MAX).append("];\n");
            default -> out.append("uniform int uP").append(paramIndex).append(";\n");
        }
    }

    private static String expand(NodeType type, int[] pal) {
        Matcher match = TOKEN.matcher(type.glsl.replaceAll("\\[\\{p(\\d+)\\.n\\}\\]", "[" + ParamSpec.PALETTE_MAX + "]"));
        StringBuilder out = new StringBuilder();
        while (match.find()) {
            String tokenText = token(type, match.group(1), Integer.parseInt(match.group(2)), match.group(3), pal);
            if (tokenText == null) tokenText = "0";
            match.appendReplacement(out, Matcher.quoteReplacement(tokenText));
        }
        match.appendTail(out);
        return out.toString();
    }

    private static String token(NodeType type, String kind, int index, String part, int[] pal) {
        switch (kind) {
            case "i":
                return part == null && index < type.inputs.size() ? "i" + index : null;
            case "o":
                return part == null && index < type.outputs.size() ? "o" + index : null;
            default:
                return index < type.params.size() ? param(type.params.get(index), index, part, pal) : null;
        }
    }

    private static String param(ParamSpec spec, int paramIndex, String part, int[] pal) {
        switch (spec.kind){
            case GRADIENT:
                if (part == null || !(part.equals("a") || part.equals("b"))) return null;
                return "uP" + paramIndex + part.toUpperCase();
            case PALETTE:
                if (part == null) return null;
                if(part.equals("n")) return "uP" + paramIndex + "N";
                if (part.equals("c")) return "uP" + paramIndex + "C";
                if (part.equals("s")) return "uP" + paramIndex + "S";
                return null;
            default:
                if (part != null) return null;
                return "uP" + paramIndex;
        }
    }
}
