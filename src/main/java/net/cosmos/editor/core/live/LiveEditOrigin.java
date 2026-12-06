package net.cosmos.editor.core.live;

public final class LiveEditOrigin {
    private static final ThreadLocal<int[]> depth = ThreadLocal.withInitial(() -> new int[1]);

    private LiveEditOrigin(){}

    public static void mine(Runnable work) {
        int[] depthHolder = depth.get();
        depthHolder[0]++;
        try {
            work.run();
        } finally {
            depthHolder[0]--;
        }
    }

    public static boolean active() {
        return depth.get()[0] > 0;
    }
}
