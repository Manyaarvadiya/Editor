package net.cosmos.editor.core.generator.graph;

import java.util.List;

public class Section {
    public static final float PAD = 16f;
    public static final float LABEL = 22f;

    public String name;
    public int tint;
    public float[] color;
    public final List<Node> members;

    public Section(String name, int tint, List<Node> members) {
        this.name = name;
        this.tint = tint;
        this.members = members;
    }
}
