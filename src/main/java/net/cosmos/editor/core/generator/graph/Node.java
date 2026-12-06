package net.cosmos.editor.core.generator.graph;

import java.util.ArrayList;
import java.util.List;

public class Node {
    public final int nodeId;
    public NodeType type;
    public final float[][] values;
    public float nodeX;
    public float nodeY;

    public String label;

    public String note;

    public Node(int nodeId, NodeType type, float nodeX, float nodeY){
        this.nodeId = nodeId;
        this.type = type;
        this.nodeX = nodeX;
        this.nodeY = nodeY;
        this.values = new float[type.params.size()][];
        for(int i = 0; i < values.length; i++) values[i] = type.params.get(i).defaults();
    }

    public List<Float> flat(){
        List<Float> out = new ArrayList<>();
        for(float[] paramValues : values) {
            for (float oneValue : paramValues) out.add(oneValue);
        }
        return out;
    }

    public void load(List<Float> flat) {
        // flat can be shorter than the params (old files), the rest keeps its defaults
        int flatIndex=0;
        for (float[] paramValues : values){
            for (int valueIndex = 0; valueIndex < paramValues.length; valueIndex++) {
                if (flatIndex < flat.size()) paramValues[valueIndex] = flat.get(flatIndex);
                flatIndex++;
            }
        }
    }
}
