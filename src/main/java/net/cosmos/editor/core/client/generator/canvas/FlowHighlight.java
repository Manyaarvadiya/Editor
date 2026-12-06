package net.cosmos.editor.core.client.generator.canvas;


import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import net.cosmos.editor.core.generator.graph.Graph;
import net.cosmos.editor.core.generator.graph.Link;
import net.cosmos.editor.core.generator.graph.Node;

// the lit up trail while an output is generating: every node that feeds the running output gets a rank (0 at the far
// end, 1 at the output) and the glow front walks along the ranks as the progress comes in
public class FlowHighlight {
    // written by the window evry frame, read by whichever canvas is drawn (one generation runs at a time)
    private static volatile String runningOutputTypeId;
    private static volatile float runningProgress;

    public static void report(String outputTypeId, float progress) {
        runningOutputTypeId = outputTypeId;
        runningProgress = progress;
    }

    private final Map<Node, Float> rankByNode = new HashMap<>();
    private String lastGraphKey = "";
    private float shown;
    private double lastClock;

    boolean isActive() {
        return !rankByNode.isEmpty();
    }

    Float rankOf(Node node) {
        return rankByNode.get(node);
    }

    float shown() {
        return shown;
    }

    void update(Graph graph) {
        String outputTypeId = runningOutputTypeId;
        double now = imgui.ImGui.getTime();
        float dt = (float) Math.max(0.0, Math.min(0.1, now - lastClock));
        lastClock = now;
        if (outputTypeId == null) {
            rankByNode.clear();
            lastGraphKey = "";
            shown = 0f;
            return;
        }
        float target = runningProgress;
        if(target < shown - 0.3f) shown = 0f;
        shown += (target - shown) * Math.min(1f, dt * 2.2f);
        String graphKey = outputTypeId + graph.nodes().size() + ":" + graph.links().size();
        if (graphKey.equals(lastGraphKey)) return;
        lastGraphKey = graphKey;
        rankByNode.clear();
        Node root = null;
        for (Node node : graph.nodes()) if (node.type.typeId.equals(outputTypeId)) { root = node; break; }
        if (root == null) return;
        Map<Node, List<Node>> feeds=new HashMap<>();
        for (Link link : graph.links()) feeds.computeIfAbsent(link.to, feedKey -> new ArrayList<>()).add(link.from);
        Map<Node, Integer> depth=new HashMap<>();
        ArrayDeque<Node> todo = new ArrayDeque<>();
        Set<Node> seen = new HashSet<>();
        todo.add(root);
        seen.add(root);
        while(!todo.isEmpty()) {
            Node node = todo.poll();
            for (Node feeder : feeds.getOrDefault(node, List.of())) if(seen.add(feeder)) todo.add(feeder);
        }
        int max = 1;
        for(Node node : seen) max = Math.max(max, nodeDepth(node, feeds, depth, seen, 0));
        for (Node node : seen) rankByNode.put(node, depth.get(node) / (float) max);
    }

    private static int nodeDepth(Node node, Map<Node, List<Node>> feeds, Map<Node, Integer> depth, Set<Node> set, int guard) {
        Integer known = depth.get(node);
        if (known != null) return known;
        if(guard > 4000) return 0;
        int depthOfFeeders = 0;
        //System.out.println("nodeDepth depthOfFeeders " + depthOfFeeders);
        for(Node feeder : feeds.getOrDefault(node, List.of())) if(set.contains(feeder)) depthOfFeeders = Math.max(depthOfFeeders, nodeDepth(feeder, feeds, depth, set, guard+1) + 1);
        depth.put(node, depthOfFeeders);
        return depthOfFeeders;
    }
}
