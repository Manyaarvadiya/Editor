package net.cosmos.editor.core.generator.compile;

import java.math.BigDecimal;
import net.cosmos.editor.core.generator.graph.PinType;

final class GlslText {
    private GlslText() {}

    static String number(float floatValue){
        // nan / inf are not valid glsl literals, 0.0 it is
        if(Float.isNaN(floatValue) || Float.isInfinite(floatValue)) return "0.0";
        String text = new BigDecimal(Float.toString(floatValue)).stripTrailingZeros().toPlainString();
        return text.indexOf('.') < 0 ? text + ".0" : text;
    }

    static String color(float[] values, int offset) {
        return "vec4(" + number(values[offset]) + ", " + number(values[offset+1]) + ", "
                + number(values[offset + 2]) + ", " + number(values[offset + 3]) + ")";
    }

    static String type(PinType type){
        return switch (type){
            case FLOAT -> "float";
            case VEC2 -> "vec2";
            case VEC3 -> "vec3";
            case COLOR -> "vec4";
        };
    }

    static String zero(PinType type) {
        return switch(type){
            case FLOAT -> "0.0";
            case VEC2 -> "vec2(0.0)";
            case VEC3 -> "vec3(0.0)";
            case COLOR -> "vec4(0.0)";
        };
    }

    static String coerce(String expr, PinType from, PinType to) {
        if(from == to) return expr;
        if (from == PinType.FLOAT) {
            return switch(to) {
                case VEC2 -> "vec2(" + expr + ")";
                case VEC3 -> "vec3(" + expr + ")";
                default -> "vec4(vec3(" + expr + "), 1.0)";
            };
        }
        if (from == PinType.VEC3 && to == PinType.COLOR) return "vec4(" + expr + ", 1.0)";
        if(from == PinType.COLOR && to == PinType.FLOAT) return "dot(" + expr + ".rgb, vec3(0.2126, 0.7152, 0.0722))";
        if (from == PinType.COLOR && to == PinType.VEC3) return "(" + expr + ").rgb";
        return zero(to);
    }
}
