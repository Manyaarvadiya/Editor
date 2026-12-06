package net.cosmos.editor.core.generator.gl;

import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL32;

class GpuBabysitter {
    private BooleanSupplier stillWanted;
    private final BooleanSupplier urgent;
    private final long normalTargetNanos;
    private final long urgentTargetNanos;

    int rowsPerDraw;
    long pixelBudget;
    long pixelsSinceSync;
    long lastSyncNanos;
    long fence;
    long sleptNanos;
    int syncCount;
    long gameFrameNanosSum;
    int strugglingSyncs;

    GpuBabysitter(BooleanSupplier stillWanted, BooleanSupplier urgent, long normalTargetNanos, long urgentTargetNanos, long firstBudget) {
        this.stillWanted = stillWanted;
        this.urgent = urgent;
        this.normalTargetNanos = normalTargetNanos;
        this.urgentTargetNanos = urgentTargetNanos;
        this.pixelBudget = firstBudget;
    }

    // rows per draw so that one draw is about one pixelBudget, never less than 8 rows and never more than the tile
    int rowsFor(int tileSide) {
        return (int) Math.max(8L, Math.min(tileSide, pixelBudget / Math.max(1, tileSide)));
    }

    // polls the fence in 2ms slices so it can bail out when the run dies
    void settle() {
        if (fence == 0L) return;
        while(GL32.glClientWaitSync(fence, GL32.GL_SYNC_FLUSH_COMMANDS_BIT, 2_000_000L) == GL32.GL_TIMEOUT_EXPIRED) {
            if (!stillWanted.getAsBoolean()) break;
        }
        GL32.glDeleteSync(fence);
        fence = 0L;
    }

    void sync(boolean force, int tileSide) {
        if (force) {
            GL11.glFinish();
            settle();
        } else {
            long newFence = GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
            GL11.glFlush();
            settle();
            fence = newFence;
        }
        long now = System.nanoTime();
        long took = now - lastSyncNanos;
        if(!force) {
            gameFrameNanosSum += GeneratorGlWorker.frameNanos();
            if (GeneratorGlWorker.struggling()) strugglingSyncs++;
            long goal = urgent.getAsBoolean() ? urgentTargetNanos : normalTargetNanos;
            if (GeneratorGlWorker.struggling()) goal = Math.min(goal, 3_000_000L);
            // how many pixels fit in a slice of goal ns, judged from the pixels drawn since the last sync
            double fits = Math.max(pixelsSinceSync, 1L) * goal / (double) Math.max(took, 100_000L);
            pixelBudget=(long) Math.max(4_096.0, Math.min(16_000_000.0, Math.max(pixelBudget / 2.0, Math.min(pixelBudget * 2.0, fits))));
            rowsPerDraw = rowsFor(tileSide);
        }
        if(!GeneratorGlWorker.turboOn()) {
            long rest = urgent.getAsBoolean() ? took : (long) (took * GeneratorGlWorker.restFactor());
            if (GeneratorGlWorker.struggling()) rest *= 2L;
            long napBegan = System.nanoTime();
            //System.out.printf("sync napBegan %s%n", napBegan);
            LockSupport.parkNanos(Math.min(rest, urgent.getAsBoolean() ? 8_000_000L : 24_000_000L));
            sleptNanos += System.nanoTime() - napBegan;
        }
        lastSyncNanos = System.nanoTime();
        pixelsSinceSync = 0;
        syncCount++;
    }
}
