package net.cosmos.editor.core.generator.gl;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.cosmos.editor.core.generator.compile.RunPlan;
import net.cosmos.editor.core.generator.graph.ParamSpec;
import net.cosmos.editor.core.generator.graph.PinType;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL32;
import java.util.function.Consumer;
import net.cosmos.editor.EditorMod;
import org.lwjgl.system.MemoryUtil;

public class GeneratorRun {
    // gpu time per slice. evry slice can delay the game frame queued behind it, so keep them short
    private static final long TARGET = 4_000_000L;
    // pixels drawn before the first sync, small on purpose: a heavy noise step costs ~200ns a pixel, so this is a few ms
    private static final long INITIAL_BUDGET = 16_000L;
    private static final long URGENT_TARGET = 16_000_000L;
    private static final Map<Integer, ArrayDeque<Integer>> POOLS = new HashMap<>();

    private int width;
    private final int height;
    // tile size + rects, rebuilt on every build() even when the size did not change, cheap so nobody cared
    private TileGrid tileGrid;
    private final AtomicInteger gen = new AtomicInteger();
    // made on the generator thread (fbos are not shared between contexts), null until that task ran
    private volatile GeneratorTarget target;
    private boolean targetPending;
    private boolean closed;
    private RunPlan plan;
    private volatile boolean ready;
    private volatile boolean working;
    private volatile boolean compiling;
    private volatile boolean urgent;
    private volatile boolean cleared;
    private volatile int done;
    private volatile float frac;
    private volatile String error;
    private volatile int previewDiv = 1;

    public GeneratorRun(int width, int height) {
        this.width = width;
        this.height = height;
        this.tileGrid = new TileGrid(width, height);
    }

    public void setPreviewDiv(int divisor) {
        int face = height / 2;
        previewDiv = divisor > 1 && face % divisor == 0 && face / divisor >= 64 ? divisor : 1;
    }


    public int previewDiv() { return previewDiv; }

    public boolean ready() { return ready; }

    public String error() { return error; }

    public boolean working(){ return working; }

    public boolean compiling(){ return compiling; }

    public float progress() { return frac; }

    public int[] tile(int tileIndex){ return tileGrid.tile(tileIndex); }


    public int width() { return width; }

    public int height(){ return height; }

    public ByteBuffer read() { return target.read(); }

    private static final long READ_BAND_BYTES = 4_000_000L;

    // hands a buffer from readAsync back. whoever got it has to call this when the pixels are no longer needed
    public static void recycle(ByteBuffer pixels) {
        ReadbackBufferShelf.giveBack(pixels);
    }

    // reads the finished texture on the generator thread so the render thread never waits on the gpu. done gets null on failure
    // the read goes in bands of about 4mb with a short pause when the game is struggling, so one huge copy does not
    // hog the gpu in a single go. buffer is native memory that gets reused, give it back with recycle()
    public void readAsync(Consumer<ByteBuffer> done){
        GeneratorTarget liveTarget = target;
        if(liveTarget == null || !GeneratorGlWorker.usable()) {
            done.accept(null);
            return;
        }
        int tex = liveTarget.texture();
        int readWidth = width;
        //System.out.println("readAsync readWidth " + readWidth);
        int readHeight = height;
        GeneratorGlWorker.post(() -> {
            ByteBuffer pixels = null;
            int bound=GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
            int fbo = GL30.glGenFramebuffers();
            try {
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
                GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, tex, 0);
                if(GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) == GL30.GL_FRAMEBUFFER_COMPLETE) {
                    int rowBytes = readWidth * 4;
                    pixels = ReadbackBufferShelf.take(rowBytes * readHeight);
                    int rowsLeft = (int) Math.max(1L, READ_BAND_BYTES / rowBytes);
                    for (int row = 0; row < readHeight; row += rowsLeft){
                        int rows = Math.min(rowsLeft, readHeight - row);
                        pixels.clear();
                        pixels.position(row * rowBytes);
                        ByteBuffer band = pixels.slice();
                        GL11.glReadPixels(0, row, readWidth, rows, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, band);
                        if (row + rows < readHeight) LockSupport.parkNanos(GeneratorGlWorker.struggling() ? 3_000_000L : 200_000L);
                    }
                    pixels.clear();
                    pixels.limit(rowBytes * readHeight);
                }
            } catch(RuntimeException | LinkageError runFailure){
                recycle(pixels);
                pixels = null;
            } finally {
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, bound);
                GL30.glDeleteFramebuffers(fbo);
            }
            try {
                done.accept(pixels);
            } catch (RuntimeException t) {
                recycle(pixels);
            }
        });
    }

    public int texture() { return target == null ? 0 : target.texture(); }

    public String build(RunPlan planToRun, PinType type) {
        if(planToRun == null) return "nothing to run";
        for(RunPlan.Step planStep : planToRun.steps) {
            if (planStep.type.outputs.size() > 8) return planStep.type.title + ": more than 8 outputs";
        }
        if (!GeneratorGlWorker.ensure()) return "generator: " + GeneratorGlWorker.reason();
        gen.incrementAndGet();
        working=false;
        compiling = false;
        makeTarget();
        tileGrid.refit(planToRun, planToRun.sphere);
        plan = planToRun;
        error = null;
        done = 0;
        frac = 0f;
        return null;
    }

    // texture + fbo are made on the generator thread, its queue is fifo so they exist before the run starts
    private void makeTarget() {
        synchronized (this) {
            if (target != null || targetPending || closed) return;
            targetPending = true;
            cleared = false;
        }
        GeneratorGlWorker.post(() -> {
            GeneratorTarget made = null;
            String failure = null;
            // System.out.println(failure);
            try {
                made = new GeneratorTarget(width, height);
            } catch (RuntimeException | LinkageError t) {
                failure = t.getMessage() == null ? t.toString() : t.getMessage();
            }
            synchronized (this) {
                targetPending = false;
                if (made != null && closed) {
                    made.close();
                    made = null;
                }
                if (made != null) target = made;
            }
            if (failure != null) error = "generator: " + failure;
        });
    }

    public void abort() {
        gen.incrementAndGet();
        working = false;
        compiling = false;
    }

    public void begin() {
        if(plan == null) return;
        int generation = gen.incrementAndGet();
        error = null;
        done = 0;
        frac = 0f;
        if(!GeneratorGlWorker.ensure()) {
            error = "generator: " + GeneratorGlWorker.reason();
            working = false;
            compiling = false;
            return;
        }
        working = true;
        compiling = true;
        Exec exec = new Exec(this, generation, plan, tileGrid.tiles(), tileGrid.size(), previewDiv);
        GeneratorGlWorker.post(exec::execute);
    }

    public void draw() {
        begin();
        finish();
    }

    public void finish() {
        if(!working) return;
        urgent = true;
        try {
            while(working) LockSupport.parkNanos(500_000L);
        } finally {
            urgent = false;
        }
    }

    private void fail(int generation, String message) {
        if (gen.get() != generation) return;
        error = message == null || message.isEmpty() ? "generator failed" : message;
        working = false;
        compiling=false;
    }

    public void close() {
        gen.incrementAndGet();
        working = false;
        compiling = false;
        ready=false;
        plan = null;
        GeneratorTarget workerTarget;
        synchronized (this){
            closed = true;
            workerTarget = target;
            target = null;
        }
        // the fbo belongs to the worker context, so both go away over there (after any queued read of it)
        if(workerTarget != null) GeneratorGlWorker.post(workerTarget::close);
    }

    static void trimPools() {
        for(ArrayDeque<Integer> pool : POOLS.values()) {
            for(int tex : pool) GL11.glDeleteTextures(tex);
            pool.clear();
        }
        POOLS.clear();
    }

    private static class Exec {
        GeneratorRun run;
        final int generation;
        final RunPlan plan;
        final int[][] tiles;
        final int fine;
        int texture;
        final int preview;
        int side;
        float scale = 1f;
        int dest;
        int lowFbo;
        int lowTex;
        NodePrograms.Prog[] progs;
        NodePrograms.Prog last;
        int[][] live;
        int work;
        int out;
        int attached;
        final GpuBabysitter babysitter;
        long lastShow;
        boolean onTarget;
        Exec(GeneratorRun run, int generation, RunPlan plan, int[][] tiles, int side, int preview) {
            this.preview = preview;
            this.run = run;
            this.generation = generation;
            this.plan = plan;
            this.tiles = tiles;
            this.fine = side;
            this.side = side;
            this.babysitter = new GpuBabysitter(this::alive, () -> run.urgent, TARGET, URGENT_TARGET, INITIAL_BUDGET);
            babysitter.rowsPerDraw = babysitter.rowsFor(side);
        }

        // a newer run bumped the counter, so this one is stale and just stops
        boolean alive() { return run.gen.get() == generation; }


        void execute() {
            if(!GeneratorGlWorker.usable()) {
                run.fail(generation, "generator: " + GeneratorGlWorker.reason());
                return;
            }
            boolean glStarted = false;
            long runStart = System.nanoTime();
            long shadersNs = 0L;
            // System.out.println("shadersNs: " + shadersNs);
            long frameBefore = GeneratorGlWorker.frameNanos();
            GeneratorGlWorker.busy(1);
            try {
                if (!alive()) return;
                GeneratorTarget made = run.target;
                if(made == null) {
                    run.fail(generation, run.error != null ? run.error : "generator: no target texture");
                    return;
                }
                texture = made.texture();
                resolve();
                shadersNs = System.nanoTime() - runStart;
                if(!alive()) return;
                glStarted = true;
                setup();
                run.compiling = false;
                loop();
                if (alive()) {
                    run.frac = 1f;
                    run.working = false;
                    long totalNs = System.nanoTime() - runStart;
                    EditorMod.LOGGER.info("generator run {}x{} (preview div {}), {} steps, {} tiles: total {} ms, shaders {} ms, sleeping {} ms, {} syncs, game frame {} ms before / {} ms during, struggling in {} syncs, rest factor {}",
                            run.width, run.height, preview, plan.steps.size(), tiles.length, totalNs / 1_000_000L, shadersNs / 1_000_000L, babysitter.sleptNanos / 1_000_000L, babysitter.syncCount,
                            frameBefore / 1_000_000L, (babysitter.syncCount == 0 ? 0L : babysitter.gameFrameNanosSum / babysitter.syncCount) / 1_000_000L, babysitter.strugglingSyncs, String.format("%.2f", GeneratorGlWorker.restFactor()));
                }
            } catch (RuntimeException | LinkageError t) {
                run.fail(generation, t.getMessage() == null ? t.toString() : t.getMessage());
            } finally {
                if(glStarted) cleanup();
                GeneratorGlWorker.busy(-1);
            }
        }

        void resolve() {
            int stepCount = plan.steps.size();
            //System.out.printf("resolve stepCount %s%n", stepCount);
            progs = new NodePrograms.Prog[stepCount];
            for (int stepIndex = 0; stepIndex < stepCount; stepIndex++){
                if (!alive()) return;
                RunPlan.Step planStep = plan.steps.get(stepIndex);
                boolean any = false;
                for(boolean touched : planStep.used) any |= touched;
                if(!any) continue;
                progs[stepIndex] = NodePrograms.node(planStep.type, planStep.palette);
                if (GeneratorGlWorker.struggling()){
                    long napBegan = System.nanoTime();
                    LockSupport.parkNanos(15_000_000L);
                    babysitter.sleptNanos += System.nanoTime() - napBegan;
                }
            }
            last = NodePrograms.finish(plan.kind);
        }
        void setup() {
            live = new int[progs.length][];
            work = GL30.glGenFramebuffers();
            out = GL30.glGenFramebuffers();
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, out);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            if(!run.cleared){
                GL11.glClearColor(0f, 0f, 0f, 0f);
                GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
                run.cleared = true;
            }
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL30.glBindVertexArray(GeneratorGlWorker.vao());
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, work);
            onTarget = false;
            attached = 0;
            dest = out;
            babysitter.lastSyncNanos = System.nanoTime();
        }

        void coarse() {
            if(plan.sphere) return;
            int face = run.height / 2;
            int div = preview > 1 ? preview : face >= 1024 ? 8 : face >= 512 ? 4 : face >= 256 ? 2 : 1;
            if (div == 1) return;
            int smallFace = face / div;
            //System.out.printf("coarse smallFace %s%n", smallFace);
            int smallW = smallFace * 4;
            int smallH = smallFace * 2;
            lowTex = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, lowTex);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, smallW, smallH, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            lowFbo = GL30.glGenFramebuffers();
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, lowFbo);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, lowTex, 0);
            onTarget = true;
            side = Math.min(smallFace, fine);
            scale = div;
            dest = lowFbo;
            babysitter.rowsPerDraw = side;
            pass(TileGrid.faceTiles(smallFace, side, smallH), 0f, 0.2f);
            if (!alive()) return;
            babysitter.sync(true, side);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, lowFbo);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, out);
            for(int[] cell : TileGrid.FACES) {
                int srcX = cell[0]*smallFace;
                int srcY = smallH - (cell[1] + 1) * smallFace;
                int dstX = cell[0] * face;
                int dstY = run.height - (cell[1] + 1) * face;
                GL30.glBlitFramebuffer(srcX, srcY, srcX + smallFace, srcY + smallFace, dstX, dstY, dstX + face, dstY+face, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
            }
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, work);
            onTarget = false;
            side = fine;
            scale = 1f;
            dest = out;
            babysitter.rowsPerDraw = babysitter.rowsFor(fine);
            babysitter.sync(true, side);
            run.ready = true;
        }

        void loop() {
            coarse();
            if (!alive()) return;
            if(preview > 1) {
                run.done = tiles.length;
                return;
            }
            pass(tiles, 0.2f, 0.8f);
        }


        void pass(int[][] tileRects, float base, float span) {
            int stepCount = plan.steps.size();
            boolean fineLevel = tileRects == tiles;
            for (int tileIndex = 0; tileIndex < tileRects.length && alive(); tileIndex++){
                int[] tileRect = tileRects[tileIndex];
                for (int stepIndex = 0; stepIndex < stepCount && alive(); stepIndex++){
                    runStep(tileRect, stepIndex);
                    release(plan.steps.get(stepIndex).free);
                    //run.frac = (ti + 1f) / list.length;
                    run.frac = base+span*(tileIndex + (stepIndex + 1f) / (stepCount + 1f)) / tileRects.length;
                }
                if (!alive()) return;
                blit(tileRect);
                if (fineLevel){

                    long now = System.nanoTime();
                    //System.out.println("pass now " + now);
                    // show a partial result every 40ms at most, the last one always goes through
                    if (tileIndex == tileRects.length - 1 || now - lastShow > 40_000_000L) {
                        babysitter.sync(true, side);
                        run.ready = true;
                        run.done = tileIndex + 1;
                        lastShow = System.nanoTime();
                    }
                }
            }
        }
        int acquire() {
            Integer free = pool().pollFirst();
            if (free != null) return free;
            int tex = GL11.glGenTextures();
            // if (tex > 0) System.out.println("acquire got tex");
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA32F, side + 1, side + 1, 0, GL11.GL_RGBA, GL11.GL_FLOAT, (ByteBuffer) null);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL13.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL13.GL_CLAMP_TO_EDGE);
            return tex;
        }

        ArrayDeque<Integer> pool() {
            return POOLS.computeIfAbsent(side, sideKey -> new ArrayDeque<>());
        }
        void release(int[] freedSteps) {
            for (int dropped : freedSteps){
                int[] texs = live[dropped];
                if (texs == null) continue;
                for(int tex : texs){
                    if (tex != 0) pool().addFirst(tex);
                }
                live[dropped] = null;
            }
        }

        void cleanup(){
            try {
                if (live != null) {
                    for (int liveIndex = 0; liveIndex < live.length; liveIndex++) {
                        if(live[liveIndex] == null) continue;
                        for (int tex : live[liveIndex]){
                            if (tex != 0) pool().addFirst(tex);
                        }
                        live[liveIndex] = null;
                    }
                }
                GL11.glFinish();
                babysitter.settle();
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
                if (work != 0) GL30.glDeleteFramebuffers(work);
                if(out != 0) GL30.glDeleteFramebuffers(out);
                if (lowFbo != 0) GL30.glDeleteFramebuffers(lowFbo);
                if(lowTex != 0) GL11.glDeleteTextures(lowTex);
            } catch(RuntimeException | LinkageError err) {
            }
        }

        void runStep(int[] tileRect, int index) {
            NodePrograms.Prog stepProgram = progs[index];
            if (stepProgram == null) return;
            RunPlan.Step planStep = plan.steps.get(index);
            int outs = planStep.used.length;
            // if (outs > 0) System.out.println("runStep got outs");
            if (onTarget){
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, work);
                onTarget = false;
            }
            int[] texs = new int[outs];
            int[] bufs = new int[outs];
            for (int attachmentIndex = 0; attachmentIndex < outs; attachmentIndex++) {
                if (planStep.used[attachmentIndex]) {
                    texs[attachmentIndex] = acquire();
                    bufs[attachmentIndex] = GL30.GL_COLOR_ATTACHMENT0 + attachmentIndex;
                } else {
                    bufs[attachmentIndex]=GL11.GL_NONE;
                }
                GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0 + attachmentIndex, GL11.GL_TEXTURE_2D, texs[attachmentIndex], 0);
            }
            for (int attachmentIndex = outs; attachmentIndex < attached; attachmentIndex++){
                GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0 + attachmentIndex, GL11.GL_TEXTURE_2D, 0, 0);
            }
            attached = outs;
            live[index] = texs;
            GL20.glDrawBuffers(bufs);
            int pad = plan.apron ? 1 : 0;
            int viewHt = tileRect[3] + pad;
            GL11.glViewport(0, 0, tileRect[2]+pad, viewHt);
            stepProgram.program.use();
            stepProgram.wire();
            uniforms(stepProgram, planStep, tileRect);
            int row = 0;
            while (row < viewHt) {
                int rows = Math.min(babysitter.rowsPerDraw, viewHt - row);
                GL11.glScissor(0, row, tileRect[2] + pad, rows);
                GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
                row += rows;
                babysitter.pixelsSinceSync += (long) rows * (tileRect[2] + pad);
                if(babysitter.pixelsSinceSync >= babysitter.pixelBudget) babysitter.sync(false, side);
                if(!alive()) return;
            }
        }

        void uniforms(NodePrograms.Prog program, RunPlan.Step planStep, int[] tileRect) {
            if (program.locSize >= 0) GL20.glUniform2f(program.locSize, run.width, run.height);
            if (program.locMode >= 0) GL20.glUniform1i(program.locMode, plan.sphere ? 1 : 0);
            if (program.locPix >= 0) {
                int face = Math.max(1, run.height / 2);
                int block = 0;
                if(plan.pixel){
                    block = Math.max(1, face / 128);
                    while(block > 1 && face % block != 0) block--;
                    if (block < 2) block = 0;
                }
                GL20.glUniform1i(program.locPix, block);
            }
            if (program.locSkip >= 0) {
                int skip = 0;
                for (int paramIndex = 0; paramIndex < planStep.used.length; paramIndex++) {
                    if(!planStep.used[paramIndex]) skip |= 1 << paramIndex;
                }
                GL20.glUniform1i(program.locSkip, skip);
            }
            int pad = plan.apron ? 1 : 0;
            if (program.locTile >= 0) GL20.glUniform2f(program.locTile, tileRect[0], tileRect[1] - pad);
            if (program.locApron >= 0) GL20.glUniform4f(program.locApron, pad, pad, tileRect[2], tileRect[3]);
            if (program.locScale >= 0) GL20.glUniform1f(program.locScale, scale);
            for (int tapSlot = 0; tapSlot < 3; tapSlot++){
                if (program.locTap[tapSlot] >= 0) GL20.glUniform1i(program.locTap[tapSlot], planStep.taps[tapSlot]);
            }
            int inputCount = planStep.src.length;
            // System.out.println("inputCount: " + inputCount);
            for(int inputIndex=0; inputIndex < inputCount; inputIndex++){
                int src = planStep.src[inputIndex];
                if (program.srcLoc[inputIndex] >= 0) GL20.glUniform1i(program.srcLoc[inputIndex], src >= 0 ? planStep.srcType[inputIndex] : src);
                if (src == RunPlan.CONST && program.defLoc[inputIndex] >= 0){
                    float[] constantColor = planStep.def[inputIndex];
                    GL20.glUniform4f(program.defLoc[inputIndex], constantColor[0], constantColor[1], constantColor[2], constantColor[3]);
                }
                if(src >= 0) {
                    GL13.glActiveTexture(GL13.GL_TEXTURE0 + inputIndex);
                    GL11.glBindTexture(GL11.GL_TEXTURE_2D, live[src][planStep.srcPin[inputIndex]]);
                }
            }
            for(int paramIndex = 0; paramIndex < planStep.values.length; paramIndex++) param(program.paramLoc[paramIndex], planStep, paramIndex);
        }

        // keep nan and inf out of the uniforms
        float finite(float raw) {
            return Float.isNaN(raw) || Float.isInfinite(raw) ? 0f : raw;
        }

        void param(int[] loc, RunPlan.Step planStep, int paramIndex) {
            float[] paramValues = planStep.values[paramIndex];
            ParamSpec.Kind kind = planStep.type.params.get(paramIndex).kind;
            switch (kind) {
                case FLOAT -> {
                    if(loc[0] >= 0) GL20.glUniform1f(loc[0], finite(paramValues[0]));
                }
                case COLOR -> {
                    if (loc[0] >= 0) GL20.glUniform4f(loc[0], finite(paramValues[0]), finite(paramValues[1]), finite(paramValues[2]), finite(paramValues[3]));
                }
                case GRADIENT -> {
                    if(loc[0] >= 0) GL20.glUniform4f(loc[0], finite(paramValues[0]), finite(paramValues[1]), finite(paramValues[2]), finite(paramValues[3]));
                    if (loc[1] >= 0) GL20.glUniform4f(loc[1], finite(paramValues[4]), finite(paramValues[5]), finite(paramValues[6]), finite(paramValues[7]));
                }
                case PALETTE -> {
                    if (loc[0] >= 0) GL20.glUniform3fv(loc[0], planStep.palColors[paramIndex]);
                    if (loc[1] >= 0) GL20.glUniform1fv(loc[1], planStep.palCuts[paramIndex]);
                    if(loc[2] >= 0) GL20.glUniform1i(loc[2], planStep.palette[paramIndex]);
                }
                default -> {
                    if (loc[0] >= 0) GL20.glUniform1i(loc[0], Math.round(finite(paramValues[0])));
                }
            }
        }


        void blit(int[] tileRect){
            if (!onTarget) {
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, dest);
                onTarget = true;
            }
            GL11.glViewport(tileRect[0], tileRect[1], tileRect[2], tileRect[3]);
            GL11.glScissor(tileRect[0], tileRect[1], tileRect[2], tileRect[3]);
            last.program.use();
            last.wire();
            if (last.locTile >= 0) GL20.glUniform2f(last.locTile, tileRect[0], tileRect[1]);
            if (last.locOff >= 0) GL20.glUniform2i(last.locOff, 0, plan.apron ? 1 : 0);
            if (plan.finalSrc >= 0){
                if (last.srcLoc[0] >= 0) GL20.glUniform1i(last.srcLoc[0], plan.finalType);
                GL13.glActiveTexture(GL13.GL_TEXTURE0);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, live[plan.finalSrc][plan.finalPin]);
            } else {
                if (last.srcLoc[0] >= 0) GL20.glUniform1i(last.srcLoc[0], -1);
                float[] lastColor = plan.finalDef;
                if(last.defLoc[0] >= 0) GL20.glUniform4f(last.defLoc[0], lastColor[0], lastColor[1], lastColor[2], lastColor[3]);
            }
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
            release(plan.finalFree);
        }
    }

    // native readback buffers are huge, allocating a fresh one per read made the driver gc, so two stay on the shelf
    private static class ReadbackBufferShelf {
        private static final ConcurrentLinkedQueue<ByteBuffer> SHELF = new ConcurrentLinkedQueue<>();

        private ReadbackBufferShelf() {}

        static ByteBuffer take(int bytes) {
            ByteBuffer spare;
            while ((spare = SHELF.poll()) != null) {
                if (spare.capacity() >= bytes) {
                    spare.clear();
                    spare.limit(bytes);
                    return spare;
                }
                MemoryUtil.memFree(spare);
            }
            ByteBuffer fresh = MemoryUtil.memAlloc(bytes);
            fresh.limit(bytes);
            return fresh;
        }

        static void giveBack(ByteBuffer pixels) {
            if (pixels == null) return;
            if (SHELF.size() < 2) SHELF.add(pixels);
            else MemoryUtil.memFree(pixels);
        }
    }
}
