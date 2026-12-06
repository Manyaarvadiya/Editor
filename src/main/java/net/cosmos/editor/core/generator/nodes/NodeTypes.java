package net.cosmos.editor.core.generator.nodes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.cosmos.editor.core.generator.graph.NodeType;
import net.cosmos.editor.core.generator.graph.PinType;

public class NodeTypes {
    private static final List<NodeType> ALL = NodeLibrary.load();
    private static final Map<String, NodeType> BY_ID = new HashMap<>();
    static {
        for(NodeType type : ALL) BY_ID.putIfAbsent(type.typeId, type);
    }

    private NodeTypes() {}

    public static List<NodeType> all() { return ALL; }

    public static NodeType byId(String typeId){
        NodeType type = BY_ID.get(typeId);
        if(type != null) return type;
        return typeId.startsWith("fuse(") ? NodeFusion.build(typeId) : null;
    }

    public static NodeType dot(PinType kind) {
        return byId(switch (kind){
            case FLOAT -> "dot.float";
            case VEC2 -> "dot.vec2";
            case VEC3 -> "dot.vec3";
            case COLOR -> "dot.color";
        });
    }
}
