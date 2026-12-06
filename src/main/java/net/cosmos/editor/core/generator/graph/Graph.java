package net.cosmos.editor.core.generator.graph;


import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Graph {
    private final List<Node> nodes = new ArrayList<>();
    private final List<Link> links = new ArrayList<>();
    private final List<Section> sections = new ArrayList<>();
    private int nextId=1;
    public int face = 512;
    public String shape = "sphere";
    public boolean atmOn;
    public boolean cloudOn;
    public float[] atm = { 3.6f, 23.2f, 710f, 540f, 440f };
    public float[] cloud = { 0.05f, 0.2f, 0.15f, 0.535f, 0.25f, 1f, 1f, 1f, 0.8f };

    public List<Node> nodes() { return nodes; }

    public List<Link> links() { return links; }

    public List<Section> sections() { return sections; }

    public Section addSection(String name, int tint, List<Node> members) {
        for (Section otherSection : sections) otherSection.members.removeAll(members);
        sections.removeIf(otherSection -> otherSection.members.isEmpty());
        Section made=new Section(name, tint, new ArrayList<>(members));
        sections.add(made);
        return made;
    }

    public void removeSection(Section section){
        sections.remove(section);
    }

    public void unsection(List<Node> picked) {
        for (Section section : sections) section.members.removeAll(picked);
        sections.removeIf(section -> section.members.isEmpty());
    }


    public boolean hasOutput(NodeType type) {
        if (!type.typeId.startsWith("output.")) return false;
        for (Node graphNode : nodes) if (graphNode.type.typeId.equals(type.typeId)) return true;
        return false;
    }

    public Node add(NodeType type, float nodeX, float nodeY){
        Node node = new Node(nextId++, type, nodeX, nodeY);
        nodes.add(node);
        return node;
    }

    public Node restore(int nodeId, NodeType type, float nodeX, float nodeY) {
        Node node = new Node(nodeId, type, nodeX, nodeY);
        nodes.add(node);
        // has to jump past restored ids, wich is the only way add() never hands out a duplicate
        nextId = Math.max(nextId, nodeId + 1);
        return node;
    }

    // linear scan is fine here, graphs are tiny
    public Node find(int nodeId) {
        for(Node node : nodes){
            if(node.nodeId == nodeId) return node;
        }
        return null;
    }

    public void remove(Node node){
        links.removeIf(link -> link.from == node || link.to == node);
        nodes.remove(node);
        for (Section section : sections) section.members.remove(node);
        sections.removeIf(section -> section.members.isEmpty());
    }

    public void clear() {
        sections.clear();
        nodes.clear();
        links.clear();
    }


    public void take(Graph other){
        nodes.clear();
        nodes.addAll(other.nodes);
        links.clear();
        links.addAll(other.links);
        sections.clear();
        sections.addAll(other.sections);
        nextId = other.nextId;
        face = other.face;
        shape = other.shape;
        atmOn=other.atmOn;
        cloudOn=other.cloudOn;
        atm = other.atm.clone();
        cloud = other.cloud.clone();
    }

    public void raise(Node node) {
        if(nodes.remove(node)) nodes.add(node);
    }

    public Link linkInto(Node node, int pin) {
        for (Link link : links) {
            if(link.to == node && link.toPin == pin) return link;
        }
        return null;
    }

    public boolean canConnect(Node from, int fromPin, Node to, int toPin){
        if(from == to) return false;
        PinType out = from.type.outputs.get(fromPin).type;
        PinType inputType = to.type.inputs.get(toPin).type;
        if (!PinType.accepts(out, inputType)) return false;
        return !reaches(to, from, new HashSet<>());
    }

    public Link connect(Node from, int fromPin, Node to, int toPin) {
        if (!canConnect(from, fromPin, to, toPin)) return null;
        links.removeIf(link -> link.to == to && link.toPin == toPin);
        Link link = new Link(from, fromPin, to, toPin);
        links.add(link);
        return link;
    }

    public void disconnect(Link link){
        links.remove(link);
    }

    private boolean reaches(Node start, Node goal, Set<Node> seen){
        if (start == goal) return true;
        if (!seen.add(start)) return false;
        for (Link link : links){
            if (link.from == start && reaches(link.to, goal, seen)) return true;
        }
        return false;
    }
}
