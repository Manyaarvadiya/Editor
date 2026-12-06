package net.cosmos.editor.core.generator.compile;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.cosmos.editor.core.generator.graph.Graph;
import net.cosmos.editor.core.generator.graph.Link;
import net.cosmos.editor.core.generator.graph.Node;
import net.cosmos.editor.core.generator.graph.NodeType;
import net.cosmos.editor.core.generator.graph.ParamSpec;
import net.cosmos.editor.core.generator.graph.Pin;
import net.cosmos.editor.core.generator.graph.PinType;

public final class RunPlan {
    public static final int CONST = -1;
    private static final String NORMAL_ID = "height.normal";
    private static final String VALUE_ID = "math.value";

    private static final String COMBINE = GlslAssets.read("combine.glsl");
    private static final String COMBINE_FAST = GlslAssets.read("combine_fast.glsl");

    private static final Map<NodeType, NodeType> COMBINERS = new HashMap<>();
    private static final Map<NodeType, NodeType> FAST_COMBINERS = new HashMap<>();

    public static final class Step {
        public NodeType type;
        public float[][] values;
        public int[] taps = new int[3];
        public int[] src;
        public int[] srcPin;
        public int[] srcType;
        public float[][] def;
        public int[] palette;
        public float[][] palColors;
        public float[][] palCuts;
        public boolean[] used;
        public int[] free = new int[0];
    }

    public List<Step> steps = new ArrayList<>();
    public PinType kind;
    public int finalSrc = CONST;
    public int finalPin;
    public int finalType;
    public float[] finalDef = new float[4];
    public int[] finalFree = new int[0];

    public boolean apron;

    public boolean sphere;

    public boolean pixel;


    private RunPlan(PinType kind) {
        this.kind = kind;
    }


    private void computeFree() {
        int stepCount = steps.size();
        // last step that reads each result, after that one the buffer can be given back
        int[] last = new int[stepCount];
        Arrays.fill(last, -1);
        for (int stepIndex = 0; stepIndex < stepCount; stepIndex++) {
            for (int sourceSlot : steps.get(stepIndex).src) {
                if(sourceSlot >= 0) last[sourceSlot] = Math.max(last[sourceSlot], stepIndex);
            }
        }
        // the final result is never freed by a step, finalFree takes care of it
        if (finalSrc >= 0) last[finalSrc] = stepCount;
        for(int resultStep = 0; resultStep < stepCount; resultStep++) {
            // result nobody reads gets freed right after the step that made it
            int dropAfter = last[resultStep] < 0 ? resultStep : last[resultStep];
            if(dropAfter == stepCount){
                finalFree = append(finalFree, resultStep);
            }else{
                Step host = steps.get(dropAfter);
                host.free = append(host.free, resultStep);
            }
        }
    }

    public static RunPlan of(Graph graph, Node root) {
        if(root.type.inputs.isEmpty()) return null;
        RunPlan plan=new RunPlan(root.type.inputs.get(0).type);
        plan.sphere = root.type.typeId.endsWith(".sphere");
        plan.pixel = root.type.typeId.equals("output.specular");
        Builder builder = new Builder(plan, graph);
        Link link = builder.linkInto(root, 0);
        if(link != null) {
            builder.mark(link.from, link.fromPin);
            plan.finalSrc = builder.make(link.from, new int[0]);
            plan.finalPin = link.fromPin;
            plan.finalType = link.from.type.outputs.get(link.fromPin).type.ordinal();
            plan.steps.get(plan.finalSrc).used[link.fromPin] = true;
        }else {
            plan.finalSrc = CONST;
            plan.finalDef = builder.rootConst(root);
        }
        plan.computeFree();
        return plan;
    }

    private static int[] append(int[] chain, int tapIndex) {
        int[] bruh = Arrays.copyOf(chain, chain.length + 1);
        bruh[chain.length] = tapIndex;
        return bruh;
    }

    public static NodeType combinerFor(NodeType real, boolean fast) {
        return fast ? fastCombiner(real) : combiner(real);
    }

    public static boolean isNormal(NodeType type){
        return NORMAL_ID.equals(type.typeId);
    }

    private static NodeType fastCombiner(NodeType real) {
        return FAST_COMBINERS.computeIfAbsent(real, realType -> new NodeType("height.normal.combine2", realType.category, realType.title, realType.icon,
                List.of(new Pin("h", PinType.FLOAT), realType.inputs.get(1)), realType.outputs, realType.params, COMBINE_FAST));
    }

    private static NodeType combiner(NodeType real) {
        return COMBINERS.computeIfAbsent(real, realType -> new NodeType("height.normal.combine", realType.category, realType.title, realType.icon,
                List.of(new Pin("h0", PinType.FLOAT), new Pin("h1", PinType.FLOAT), new Pin("h2", PinType.FLOAT), realType.inputs.get(1)),
                realType.outputs, realType.params, COMBINE));
    }

    private static float[] constFloat(float fillValue, PinType type) {
        return switch (type) {
            case FLOAT -> new float[] { fillValue, 0f, 0f, 0f };
            case VEC2 -> new float[] { fillValue, fillValue, 0f, 0f };
            case VEC3 -> new float[] { fillValue, fillValue, fillValue, 0f };
            case COLOR -> new float[] { fillValue, fillValue, fillValue, 1f };
        };
    }


    private static final class Builder {
        private final RunPlan plan;
        private final Map<Node, List<Link>> inbound = new HashMap<>();
        private Map<String, Integer> memo = new HashMap<>();
        private final Set<String> active = new HashSet<>();
        private Map<Node, boolean[]> reach = new HashMap<>();
        private int normalDepth;

        Builder(RunPlan plan, Graph graph) {
            this.plan=plan;
            for (Link link : graph.links()) inbound.computeIfAbsent(link.to, linkTarget -> new ArrayList<>()).add(link);
        }
        Link linkInto(Node node, int pin) {
            for (Link link : inbound.getOrDefault(node, List.of())) {
                if(link.toPin == pin) return link;
            }
            return null;
        }

        void mark(Node node, int pin) {
            boolean[] reachedPins = reach.computeIfAbsent(node, reachedNode -> new boolean[Math.max(1, reachedNode.type.outputs.size())]);
            if(reachedPins[pin]) return;
            reachedPins[pin] = true;
            for (int inputIndex = 0; inputIndex < node.type.inputs.size(); inputIndex++) {
                if (!needed(node, inputIndex)) continue;
                Link inLink = linkInto(node, inputIndex);
                if (inLink == null || inLink.from.type.typeId.equals(VALUE_ID)) continue;
                mark(inLink.from, inLink.fromPin);
            }
        }


        boolean needed(Node node, int input) {
            boolean[] reachedPins = reach.get(node);
            if (reachedPins == null) return true;
            for(int outputIndex = 0; outputIndex < reachedPins.length; outputIndex++) {
                if (reachedPins[outputIndex] && node.type.needsInput(outputIndex, input)) return true;
            }
            return false;
        }

        float[] rootConst(Node root) {
            Pin pin = root.type.inputs.get(0);
            if (root.type.typeId.startsWith("output.albedo") && root.values.length > 0){
                float[] albedoValues = root.values[0];
                return new float[] { albedoValues[0], albedoValues[1], albedoValues[2], albedoValues[3] };
            }
            if (root.type.typeId.equals("output.normal")) return new float[] { 0f, 0f, 1f, 0f };
            if(pin.expr != null && pin.expr.startsWith("@p")) {
                return constFloat(root.values[Integer.parseInt(pin.expr.substring(2))][0], pin.type);
            }
            if (pin.expr != null) return new float[4];
            return constFloat(pin.def, pin.type);
        }

        int make(Node node, int[] chain){
            String key = node.nodeId + ":" + Arrays.toString(chain) + (normalDepth > 0 ? "@n" : "");
            // System.out.println(key);
            Integer done=memo.get(key);
            if (done != null) return done;
            if (!active.add(key)) throw new IllegalStateException("cycle in the graph");
            Link heights = node.type.typeId.equals(NORMAL_ID) ? linkInto(node, 0) : null;
            Step planStep;
            if(heights != null && normalDepth == 0 && chain.length == 0) {
                planStep = blank(fastCombiner(node.type), node);
                PinType from = heights.from.type.outputs.get(heights.fromPin).type;
                normalDepth++;
                try {
                    planStep.src[0] = make(heights.from, chain);
                } finally {
                    normalDepth--;
                }
                planStep.srcPin[0] = heights.fromPin;
                planStep.srcType[0] = from.ordinal();
                bind(planStep, 1, node.type.inputs.get(1), linkInto(node, 1), node, chain);
                plan.apron = true;
            } else if(heights != null) {
                planStep = blank(combiner(node.type), node);
                PinType from=heights.from.type.outputs.get(heights.fromPin).type;
                normalDepth++;
                try {
                    for(int tapIndex = 0; tapIndex < 3; tapIndex++) {
                        int[] sub = tapIndex == 0 ? chain : append(chain, tapIndex);
                        planStep.src[tapIndex] = make(heights.from, sub);
                        planStep.srcPin[tapIndex]=heights.fromPin;
                        planStep.srcType[tapIndex] = from.ordinal();
                    }
                } finally {
                    normalDepth--;
                }
                bind(planStep, 3, node.type.inputs.get(1), linkInto(node, 1), node, chain);
            }else {
                planStep = blank(node.type, node);
                for(int inputIndex = 0; inputIndex < node.type.inputs.size(); inputIndex++) {
                    bind(planStep, inputIndex, node.type.inputs.get(inputIndex), needed(node, inputIndex) ? linkInto(node, inputIndex) : null, node, chain);
                }
            }
            if(chain.length > 3) throw new IllegalStateException("normal maps nested too deep");
            for (int tapIndex = 0; tapIndex < 3; tapIndex++) planStep.taps[tapIndex] = tapIndex < chain.length ? chain[tapIndex] : 0;
            for(int srcIndex = 0; srcIndex < planStep.src.length; srcIndex++) {
                if(planStep.src[srcIndex] >= 0) plan.steps.get(planStep.src[srcIndex]).used[planStep.srcPin[srcIndex]] = true;
            }
            int index = plan.steps.size();
            plan.steps.add(planStep);
            memo.put(key, index);
            active.remove(key);
            return index;
        }


        private void bind(Step planStep, int inputIndex, Pin pin, Link link, Node node, int[] chain) {
            if(link != null && link.from.type.typeId.equals(VALUE_ID) && link.from.values.length > 0){
                planStep.src[inputIndex] = CONST;
                planStep.def[inputIndex] = constFloat(link.from.values[0][0], pin.type);
            } else if(link != null) {
                planStep.src[inputIndex] = make(link.from, chain);
                planStep.srcPin[inputIndex] = link.fromPin;
                planStep.srcType[inputIndex] = link.from.type.outputs.get(link.fromPin).type.ordinal();
            }else if (pin.expr != null && pin.expr.startsWith("@p")) {
                planStep.src[inputIndex] = CONST;
                planStep.def[inputIndex] = constFloat(node.values[Integer.parseInt(pin.expr.substring(2))][0], pin.type);
            } else if(pin.expr != null) {
                planStep.src[inputIndex] = (-2);
            } else {
                planStep.src[inputIndex]=CONST;
                planStep.def[inputIndex]=constFloat(pin.def, pin.type);
            }
        }

        private Step blank(NodeType type, Node node) {
            Step planStep = new Step();
            planStep.type = type;
            int inputCount = type.inputs.size();
            planStep.src = new int[inputCount];
            planStep.srcPin = new int[inputCount];
            planStep.srcType = new int[inputCount];
            planStep.def = new float[inputCount][4];
            planStep.used = new boolean[type.outputs.size()];
            int paramCount = type.params.size();
            // System.out.println("ps: " + ps);
            planStep.values = new float[paramCount][];
            planStep.palette = new int[paramCount];
            planStep.palColors = new float[paramCount][];
            planStep.palCuts = new float[paramCount][];
            for (int paramIndex = 0; paramIndex < paramCount; paramIndex++) {
                planStep.values[paramIndex] = node.values[paramIndex].clone();
                if (type.params.get(paramIndex).kind != ParamSpec.Kind.PALETTE) continue;
                float[] paletteValues = planStep.values[paramIndex];
                int paletteSize = Math.max(1, Math.min(ParamSpec.PALETTE_MAX, Math.round(paletteValues[0])));
                planStep.palette[paramIndex] = paletteSize;
                planStep.palColors[paramIndex] = new float[paletteSize * 3];
                planStep.palCuts[paramIndex] = new float[paletteSize];
                float total = 0f;
                for(int stopIndex = 0; stopIndex < paletteSize; stopIndex++) total += Math.max(0f, paletteValues[4+stopIndex * 4]);
                float run = 0f;
                for (int stopIndex = 0; stopIndex < paletteSize; stopIndex++) {
                    planStep.palColors[paramIndex][stopIndex*3] = paletteValues[1 + stopIndex * 4];
                    planStep.palColors[paramIndex][stopIndex * 3 + 1] = paletteValues[2 + stopIndex*4];
                    planStep.palColors[paramIndex][stopIndex*3+2]=paletteValues[3 + stopIndex * 4];
                    run += total > 0f ? Math.max(0f, paletteValues[4 + stopIndex * 4]) / total : 1f / paletteSize;
                    planStep.palCuts[paramIndex][stopIndex] = stopIndex == paletteSize-1 ? 1f : run;
                }
            }
            return planStep;
        }
    }
}
