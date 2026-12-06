package net.cosmos.editor.core.generator.graph;

public enum PinType {
    FLOAT,
    VEC2,
    VEC3,
    COLOR;

    public static boolean accepts(PinType from, PinType to) {
        if (from == to) return true;
        return switch (from) {
            case FLOAT -> true;
            case VEC3 -> to == COLOR;
            case COLOR -> to == FLOAT || to == VEC3;
            case VEC2 -> false;
        };
    }
}
