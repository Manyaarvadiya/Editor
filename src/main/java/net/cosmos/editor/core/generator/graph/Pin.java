package net.cosmos.editor.core.generator.graph;

public class Pin {
    public final String name;
    public PinType type;
    public float def;
    public String expr;

    public Pin(String name, PinType type) {
        this(name, type, 0f);
    }

    public Pin(String name, PinType type, float def) {
        this(name, type, def, null);
    }

    public Pin(String name, PinType type, float def, String expr) {
        this.name = name;
        this.type = type;
        this.def = def;
        this.expr = expr;
    }
}
