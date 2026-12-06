package net.cosmos.editor.core.client.generator.canvas;

import net.cosmos.editor.core.generator.graph.Node;

public class PinRef {
    public Node node;
    public int index;
    public final boolean output;

    public PinRef(Node node, int index, boolean output) {
        this.node = node;
        this.index = index;
        this.output = output;
    }

    public boolean matches(Node other, int otherIndex, boolean otherOutput) {
        return node == other && index == otherIndex && output == otherOutput;
    }
}
