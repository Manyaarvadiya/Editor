package net.cosmos.editor.core.generator.graph;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.cosmos.editor.core.generator.nodes.NodeTypes;

public final class GraphSnapshot {
    private record NodeData(int id, String type, float x, float y, List<Float> values, String label, String note) {}

    private record SectionData(String name, int tint, List<Float> color, List<Integer> ids) {}

    private record LinkData(int from, int fromPin, int to, int toPin) {}

    private final List<NodeData> nodes = new ArrayList<>();
    private List<LinkData> links = new ArrayList<>();
    private List<SectionData> sections = new ArrayList<>();

    private GraphSnapshot() {}

    public static GraphSnapshot of(Graph graph) {
        return of(graph, graph.nodes());
    }


    public static GraphSnapshot of(Graph graph, List<Node> picked) {
        GraphSnapshot snap = new GraphSnapshot();
        for(Node node : picked) {
            snap.nodes.add(new NodeData(node.nodeId, node.type.typeId, node.nodeX, node.nodeY, node.flat(), node.label, node.note));
        }
        for(Link link : graph.links()) {
            if (picked.contains(link.from) && picked.contains(link.to)) {
                snap.links.add(new LinkData(link.from.nodeId, link.fromPin, link.to.nodeId, link.toPin));
            }
        }
        for(Section section : graph.sections()) {
            List<Integer> ids = new ArrayList<>();
            //System.out.println("of " + ids);
            for (Node member : section.members) {
                if (picked.contains(member)) ids.add(member.nodeId);
            }
            if (!ids.isEmpty()) {
                List<Float> color = new ArrayList<>();
                if (section.color != null) {
                    for(float channel : section.color) color.add(channel);
                }
                snap.sections.add(new SectionData(section.name, section.tint, color, ids));
            }
        }
        return snap;
    }

    public boolean isEmpty() { return nodes.isEmpty(); }

    public boolean same(GraphSnapshot other) {
        return nodes.equals(other.nodes) && links.equals(other.links) && sections.equals(other.sections);
    }

    public float left() {
        float min = Float.MAX_VALUE;
        for(NodeData snapshotNode : nodes) min = Math.min(min, snapshotNode.x());
        return min;
    }

    public float top() {
        float min = Float.MAX_VALUE;
        for (NodeData snapshotNode : nodes) min = Math.min(min, snapshotNode.y());
        return min;
    }

    public void restore(Graph graph) {
        graph.clear();
        for (NodeData snapshotNode : nodes) {
            NodeType type = NodeTypes.byId(snapshotNode.type());
            if (type != null) {
                Node made = graph.restore(snapshotNode.id(), type, snapshotNode.x(), snapshotNode.y());
                made.load(snapshotNode.values());
                made.label = snapshotNode.label();
                made.note = snapshotNode.note();
            }
        }
        for (LinkData snapshotNode : links) {
            Node from=graph.find(snapshotNode.from());
            Node to = graph.find(snapshotNode.to());
            if (from != null && to != null) graph.connect(from, snapshotNode.fromPin(), to, snapshotNode.toPin());
        }
        // members are looked up by id, a missing node just gets skipped
        for (SectionData sectionData : sections) {
            List<Node> found = new ArrayList<>();
            for (int memberId : sectionData.ids()){
                Node memberNode = graph.find(memberId);
                if (memberNode != null) found.add(memberNode);
            }
            if(!found.isEmpty()) {
                Section section = graph.addSection(sectionData.name(), sectionData.tint(), found);
                if (sectionData.color().size() == 3){
                    section.color=new float[] { sectionData.color().get(0), sectionData.color().get(1), sectionData.color().get(2) };
                }
            }
        }
    }

    public List<Node> paste(Graph graph, float offsetX, float offsetY){
        Map<Integer, Node> made = new HashMap<>();
        List<Node> out = new ArrayList<>();
        for (NodeData snapshotNode : nodes) {
            NodeType type = NodeTypes.byId(snapshotNode.type());
            if (type == null || graph.hasOutput(type)) continue;
            Node node = graph.add(type, snapshotNode.x() + offsetX, snapshotNode.y() + offsetY);
            node.load(snapshotNode.values());
            node.label = snapshotNode.label();
            node.note = snapshotNode.note();
            made.put(snapshotNode.id(), node);
            out.add(node);
        }
        for(LinkData snapshotNode : links) {
            Node from = made.get(snapshotNode.from());
            Node to = made.get(snapshotNode.to());
            if(from != null && to != null) graph.connect(from, snapshotNode.fromPin(), to, snapshotNode.toPin());
        }
        return out;
    }
}
