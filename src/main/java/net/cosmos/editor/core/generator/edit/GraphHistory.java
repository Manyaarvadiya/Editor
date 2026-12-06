package net.cosmos.editor.core.generator.edit;

import java.util.ArrayDeque;
import java.util.Deque;
import net.cosmos.editor.core.generator.graph.Graph;
import net.cosmos.editor.core.generator.graph.GraphSnapshot;

public class GraphHistory {
    private static final int LIMIT = 100;

    private final Graph graph;
    private final Deque<GraphSnapshot> undo = new ArrayDeque<>();
    private Deque<GraphSnapshot> redo = new ArrayDeque<>();
    private GraphSnapshot current;
    private int revision;

    public GraphHistory(Graph graph) {
        this.graph = graph;
        this.current = GraphSnapshot.of(graph);
    }

    public int revision() { return revision; }

    public void reset() {
        undo.clear();
        redo.clear();
        current = GraphSnapshot.of(graph);
        revision++;
    }

    public boolean commit(){
        GraphSnapshot now = GraphSnapshot.of(graph);
        // nothing realy changed beeing dragged back to the same spot, so no undo entry
        if(now.same(current)) return false;
        undo.push(current);
        // oldest entry falls off the far end once we are over the limit
        if (undo.size() > LIMIT) undo.removeLast();
        current = now;
        redo.clear();
        revision++;
        return true;
    }

    public boolean undo(){
        if(undo.isEmpty()) return false;
        redo.push(current);
        current = undo.pop();
        current.restore(graph);
        revision++;
        return true;
    }

    public boolean redo() {
        if(redo.isEmpty()) return false;
        undo.push(current);
        current = redo.pop();
        current.restore(graph);
        revision++;
        return true;
    }
}
