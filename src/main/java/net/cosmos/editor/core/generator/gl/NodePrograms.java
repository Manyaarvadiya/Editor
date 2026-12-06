package net.cosmos.editor.core.generator.gl;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.cosmos.editor.core.generator.compile.NodeSource;
import net.cosmos.editor.core.generator.compile.RunPlan;
import net.cosmos.editor.core.generator.graph.NodeType;
import net.cosmos.editor.core.generator.graph.ParamSpec;
import net.cosmos.editor.core.generator.graph.PinType;
import net.cosmos.editor.core.generator.nodes.NodeTypes;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL20;

final class NodePrograms {
    static final class Prog {
        final ShaderProgram program;
        final NodeType type;
        String title;
        private boolean wired;
        int locSize = -1;
        int locTile = -1;
        int locScale = -1;
        int locApron = -1;
        int locMode = -1;
        int locSkip = -1;
        int locPix = -1;
        int locOff = -1;
        int[] locTap = { -1, -1, -1 };
        int[] srcLoc = new int[0];
        int[] defLoc = new int[0];
        int[][] paramLoc = new int[0][];

        Prog(ShaderProgram program, NodeType type, String title) {
            this.program = program;
            this.type = type;
            this.title = title;
        }

        void wire() {
            if (wired) return;
            wired = true;
            int programId = program.programId();
            locSize=GL20.glGetUniformLocation(programId, "uSize");
            locTile = GL20.glGetUniformLocation(programId, "uTile");
            locScale = GL20.glGetUniformLocation(programId, "uScale");
            locApron = GL20.glGetUniformLocation(programId, "uApron");
            locMode = GL20.glGetUniformLocation(programId, "uMode");
            locSkip = GL20.glGetUniformLocation(programId, "uSkip");
            locPix=GL20.glGetUniformLocation(programId, "uPix");
            locOff = GL20.glGetUniformLocation(programId, "uOff");
            locTap[0] = GL20.glGetUniformLocation(programId, "uTapA");
            locTap[1] = GL20.glGetUniformLocation(programId, "uTapB");
            locTap[2] = GL20.glGetUniformLocation(programId, "uTapC");
            int inputCount = type == null ? 1 : type.inputs.size();
            srcLoc = new int[inputCount];
            defLoc = new int[inputCount];
            for(int inputIndex = 0; inputIndex < inputCount; inputIndex++) {
                srcLoc[inputIndex]=GL20.glGetUniformLocation(programId, "uSrc" + inputIndex);
                defLoc[inputIndex] = GL20.glGetUniformLocation(programId, "uDef" + inputIndex);
                int sampler = GL20.glGetUniformLocation(programId, "uIn" + inputIndex);
                if(sampler >= 0) GL20.glUniform1i(sampler, inputIndex);
            }
            int paramCount=type == null ? 0 : type.params.size();
            paramLoc = new int[paramCount][];
            for (int paramIndex = 0; paramIndex < paramCount; paramIndex++) {
                String base = "uP" + paramIndex;
                switch (type.params.get(paramIndex).kind) {
                    case GRADIENT -> paramLoc[paramIndex] = new int[] { GL20.glGetUniformLocation(programId, base + "A"), GL20.glGetUniformLocation(programId, base + "B") };
                    case PALETTE -> paramLoc[paramIndex] = new int[] { GL20.glGetUniformLocation(programId, base + "C"), GL20.glGetUniformLocation(programId, base + "S"), GL20.glGetUniformLocation(programId, base + "N") };
                    default -> paramLoc[paramIndex] = new int[] { GL20.glGetUniformLocation(programId, base), -1 };
                }
            }
        }

        void close(){
            program.close();
        }
    }


    private static class Warm {
        final NodeType type;
        int[] pal;
        PinType kind;

        Warm(NodeType type, int[] pal) {
            this.type = type;
            this.pal = pal;
            this.kind=null;
        }

        Warm(PinType kind){
            this.type = null;
            this.pal = null;
            this.kind = kind;
        }
    }

    private static final Map<String, Prog> CACHE = new HashMap<>();
    private static final ConcurrentLinkedQueue<Warm> WARM = new ConcurrentLinkedQueue<>();
    private static volatile boolean warmBuilt;

    private NodePrograms() {}

    private static boolean modern() {
        return GL.getCapabilities().OpenGL33;
    }

    private static int[] fixed(NodeType type){
        int[] pal = new int[type.params.size()];
        for (int paletteIndex = 0; paletteIndex < pal.length; paletteIndex++) {
            if(type.params.get(paletteIndex).kind == ParamSpec.Kind.PALETTE) pal[paletteIndex] = ParamSpec.PALETTE_MAX;
        }
        return pal;
    }

    static Prog node(NodeType type, int[] ignored) {
        int[] pal = fixed(type);
        String key = type.typeId + "|" + Arrays.toString(pal);
        Prog found = CACHE.get(key);
        if (found != null) return found;
        boolean modern = modern();
        String source = NodeSource.fragment(type, pal, "", modern);
        ShaderProgram program;
        try {
            program = ShaderProgram.create(NodeSource.vertex(modern), source);
        } catch (IllegalStateException t){
            throw new IllegalStateException(type.title + ": " + t.getMessage());
        }
        Prog made = new Prog(program, type, type.title);
        CACHE.put(key, made);
        return made;
    }

    static Prog finish(PinType kind) {
        String key = "final|" + kind;
        Prog found = CACHE.get(key);
        if(found != null) return found;
        boolean modern = modern();
        ShaderProgram program;
        try {
            program = ShaderProgram.create(NodeSource.vertex(modern), NodeSource.finish(kind, modern));
        } catch (IllegalStateException e){
            throw new IllegalStateException("Output: " + e.getMessage());
        }
        Prog made = new Prog(program, null, "Output");
        CACHE.put(key, made);
        return made;
    }

    // v1 warmup, everything on the gl thread
    // static void warmAll() {
    //     for (NodeType type : NodeTypes.all()) {
    //         try {
    //             long t0 = System.nanoTime();
    //             build(type);
    //             System.out.println("warm " + type.typeId + " " + (System.nanoTime() - t0) / 1000000 + "ms");
    //         } catch (Exception e) {
    //             e.printStackTrace();
    //         }
    //     }
    // }
    
    // tried a pool here too
    static synchronized void arm(){
        if (warmBuilt) return;
        int added = 0;
        // if (added > 0) System.out.println("arm got added");
        for(NodeType type : NodeTypes.all()){
            if(!type.glsl.isEmpty()) {
                WARM.add(new Warm(type, fixed(type)));
                added++;
            }
            if(RunPlan.isNormal(type)){
                WARM.add(new Warm(RunPlan.combinerFor(type, true), fixed(type)));
                WARM.add(new Warm(RunPlan.combinerFor(type, false), fixed(type)));
            }
        }
        if(added == 0) return;
        for(PinType kind : PinType.values()) WARM.add(new Warm(kind));
        warmBuilt = true;
    }

    static boolean warmWanted(){
        return !WARM.isEmpty();
    }

    static void warmCompile(){
        Warm warmEntry = WARM.poll();
        if (warmEntry == null) return;
        try {
            boolean modern = modern();
            String vertex = NodeSource.vertex(modern);
            String source;
            if (warmEntry.type == null) {
                source = NodeSource.finish(warmEntry.kind, modern);
            } else {
                source = NodeSource.fragment(warmEntry.type, warmEntry.pal, "", modern);
            }
            if(ShaderProgram.cached(vertex, source)) return;
            ShaderProgram.create(vertex, source).close();
        } catch (RuntimeException warmFailure){
        }
    }

    static void release() {
        for (Prog program : CACHE.values()) program.close();
        CACHE.clear();
    }
}
