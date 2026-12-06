package net.cosmos.editor.core.generator.graph;

public class Link {
    public Node from;
    public int fromPin;
    public final Node to;
    public int toPin;

    public Link(Node from, int fromPin, Node to, int toPin) {
        this.from = from;
        this.fromPin = fromPin;
        this.to = to;
        this.toPin = toPin;
    }
}
