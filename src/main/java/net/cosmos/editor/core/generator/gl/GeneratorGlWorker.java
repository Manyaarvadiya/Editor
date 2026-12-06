package net.cosmos.editor.core.generator.gl;


import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL30;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.cosmos.editor.EditorMod;
import org.lwjgl.opengl.ARBParallelShaderCompile;
import org.lwjgl.opengl.KHRParallelShaderCompile;

final class GeneratorGlWorker {
    private static final boolean MAC = System.getProperty("os.name", "").toLowerCase().contains("mac");

    private static final int COMPILERS = MAC ? 1 : Math.max(1, Math.min(2, Runtime.getRuntime().availableProcessors() / 4));
    private static final int DRIVER_THREADS = Math.max(1, Math.min(2, Runtime.getRuntime().availableProcessors() / 8));
    private static int[][] versions;
    private static volatile boolean turbo;
    private static final LinkedBlockingQueue<Runnable> QUEUE = new LinkedBlockingQueue<>();
    private static volatile boolean started;
    private static volatile boolean broken;
    private static final AtomicInteger BUSY = new AtomicInteger();
    private static volatile String reason = "";
    private static volatile long frame;
    // lowest frame average seen with the generator idle, what "the game is fine" is measured against
    private static volatile long floor;
    // rest after a gpu slice as a multiple of the slice, nudged every frame by beat() (aimd: back off fast, speed up slowly)
    private static volatile double rest = 1.0;
    private static long window;
    private static volatile long lastBeat;
    private static int vao;

    private GeneratorGlWorker() {}

    private static int[][] pickVersions(long shared) {
        List<int[]> versionsToTry = new ArrayList<>();
        //System.out.println("versionsToTry " + versionsToTry.size());
        if (!MAC) {
            int major = GLFW.glfwGetWindowAttrib(shared, GLFW.GLFW_CONTEXT_VERSION_MAJOR);
            int minor = GLFW.glfwGetWindowAttrib(shared, GLFW.GLFW_CONTEXT_VERSION_MINOR);
            if(major >= 3) versionsToTry.add(new int[] { major, minor });
        }
        // mac gets its own short list, everything else tries from 4.6 downwards
        int[][] fallback = MAC ? new int[][] { { 3, 2 }, { 3, 3 }, { 4, 0 } } : new int[][] { { 4, 6 }, { 4, 5 }, { 4, 3 }, { 4, 1 }, { 4, 0 }, { 3, 3 }, { 3, 2 } };
        for(int[] fallbackVersion : fallback){
            boolean have = false;
            for(int[] knownVersion : versionsToTry) have |= knownVersion[0] == fallbackVersion[0] && knownVersion[1] == fallbackVersion[1];
            if (!have) versionsToTry.add(fallbackVersion);
        }
        // mac keeps the fallback order (3.2 first), only the others get sorted
        if (!MAC) versionsToTry.sort((versionA, versionB) -> versionA[0] != versionB[0] ? versionB[0] - versionA[0] : versionB[1] - versionA[1]);
        return versionsToTry.toArray(new int[0][]);
    }

    private static long makeWindow(long shared) {
        long made = 0L;
        for(int[] windowVersion : versions) {
            GLFW.glfwDefaultWindowHints();
            GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, windowVersion[0]);
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, windowVersion[1]);
            GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
            // macos refuses a core context without this one
            GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, GLFW.GLFW_TRUE);
            made = GLFW.glfwCreateWindow(1, 1, "cosmos generator", 0L, shared);
            if(made != 0L) break;
        }
        GLFW.glfwDefaultWindowHints();
        return made;
    }

    static boolean ensure() {
        if (started) return !broken;
        if(broken) return false;
        // the worker windows share objects with the context the game draws in
        long shared = GLFW.glfwGetCurrentContext();
        if(shared == 0L) {
            broken = true;
            reason = "no current gl context";
            return false;
        }
        versions = pickVersions(shared);
        // window = shared;
        window = makeWindow(shared);
        if(window == 0L){
            broken = true;
            reason = "could not create the background gl context";
            return false;
        }
        long[] extra = new long[COMPILERS];
        for (int i = 0; i < COMPILERS; i++) extra[i] = makeWindow(shared);
        started = true;
        Thread thread = new Thread(GeneratorGlWorker::loop, "cosmos-generator");
        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY - 2);
        thread.start();
        for (int compilerIndex = 0; compilerIndex < COMPILERS; compilerIndex++) {
            if (extra[compilerIndex] == 0L) continue;
            long win = extra[compilerIndex];
            // if (win > 0) System.out.println("ensure got win");
            Thread compiler = new Thread(() -> compileLoop(win), "cosmos-shader-compiler-" + compilerIndex);
            compiler.setDaemon(true);
            compiler.setPriority(Thread.MIN_PRIORITY);
            compiler.start();
        }
        return true;
    }


    static boolean usable() { return started && !broken; }

    static String reason(){ return reason; }

    static int vao() { return vao; }

    static void post(Runnable task) {
        if (started) QUEUE.add(task);
    }

    static void beat(){
        long frameT0 = System.nanoTime();
        long dt = frameT0 - lastBeat;
        lastBeat = frameT0;
        // running average of the frame time, a hitch over 250ms resets it
        if(dt > 250_000_000L) frame = 0L;
        else frame = frame == 0L ? dt : (frame * 7L + dt) / 8L;
        long avgNanos = frame;
        if (avgNanos == 0L) return;
        boolean generating = BUSY.get() > 0;
        // the floor follows the game down at once, and only creeps back up while nothing generates
        if (floor == 0L || avgNanos < floor) floor = avgNanos;
        else if (!generating) floor += floor / 2000L;
        if (generating) {
            long over = avgNanos - floor;
            long allowed = Math.max(1_500_000L, floor / 12L);
            if (over > allowed) rest = Math.min(4.0, rest * 1.12);
            else if (over < allowed / 2L) rest = Math.max(0.15, rest * 0.97);
        } else {
            rest += (1.0 - rest) * 0.05;
        }
    }

    static void busy(int busyDelta) { BUSY.addAndGet(busyDelta); }

    static void turbo(boolean goFast) { turbo = goFast; }

    static boolean turboOn() { return turbo; }

    // how long the run rests after a gpu slice, as a multiple of the slice. while the game holds roughly 60fps
    // there is headroom and the rest is short, as soon as the frame average slips it goes back to the old 2x
    static double restFactor() {
        if (System.nanoTime() - lastBeat > 500_000_000L) return 2.0;
        return rest;
    }

    // running average of the game frame time in ns, 0 when unknown
    static long frameNanos() { return frame; }

    static boolean struggling() {
        if(turbo) return false;
        if (System.nanoTime() - lastBeat > 500_000_000L) return false;
        // 24ms average and the run starts throttling itself, see sync in GeneratorRun
        return frame > Math.max(24_000_000L, floor * 7L / 5L);
    }

    private static void parallelCompile() {
        try {
            var caps = GL.getCapabilities();
            if (caps.GL_KHR_parallel_shader_compile) KHRParallelShaderCompile.glMaxShaderCompilerThreadsKHR(DRIVER_THREADS);
            else if (caps.GL_ARB_parallel_shader_compile) ARBParallelShaderCompile.glMaxShaderCompilerThreadsARB(DRIVER_THREADS);
        } catch(Throwable swallowed) {
        }
    }

    private static void compileLoop(long win){
        try {
            GLFW.glfwMakeContextCurrent(win);
            GL.createCapabilities();
            parallelCompile();
        } catch (Throwable swallowed){
            return;
        }
        while(true) {
            boolean wanted = NodePrograms.warmWanted();
            if(turbo && !wanted) turbo = false;
            if(broken || (!turbo && (BUSY.get() > 0 || struggling())) || !wanted) {
                LockSupport.parkNanos(turbo ? 20_000_000L : 200_000_000L);
                continue;
            }
            try {
                NodePrograms.warmCompile();
            } catch (Throwable swallowed) {
            }
            if(!turbo) LockSupport.parkNanos(150_000_000L);
        }
    }

    private static void loop() {
        try {
            GLFW.glfwMakeContextCurrent(window);
            GL.createCapabilities();
            parallelCompile();
            vao = GL30.glGenVertexArrays();
            var caps = GL.getCapabilities();
            String glVersionText = caps.OpenGL46 ? "4.6" : caps.OpenGL45 ? "4.5" : caps.OpenGL43 ? "4.3" : caps.OpenGL41 ? "4.1" : caps.OpenGL40 ? "4.0" : caps.OpenGL33 ? "3.3" : "3.2";
            EditorMod.LOGGER.info("generator gl context {}", glVersionText);
        } catch (Throwable e) {
            broken = true;
            reason = e.toString();
        }
        boolean dirty = false;
        while (true){
            Runnable task = QUEUE.poll();
            if(task == null && dirty) {
                dirty = false;
                if (!broken){
                    try {
                        GeneratorRun.trimPools();
                    } catch(Throwable contextFailure) {
                        //contextFailure.printStackTrace();
                    }
                }
            }
            if (task == null){
                try {
                    task = QUEUE.poll(100L, TimeUnit.MILLISECONDS);
                } catch(InterruptedException err) {
                    return;
                }
                if(task == null) continue;
            }
            try {
                task.run();
            } catch (Throwable err) {
            }
            dirty = true;
        }
    }
}
