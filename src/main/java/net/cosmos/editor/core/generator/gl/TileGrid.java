package net.cosmos.editor.core.generator.gl;

import net.cosmos.editor.core.generator.compile.RunPlan;

// how the output texture is cut into tiles that the gpu draws one slice at a time
// cube faces for normal runs (6 faces in a 3 x 2 layout), plain rows for sphere runs, tile size shrinks when a plan keeps many textures alive
// pure arithmetic on purpose, no gl in here, so it can be read (and tested) without a context
class TileGrid {
    static final int[][] FACES = { { 1, 0 }, { 2, 0 }, { 0, 1 }, { 1, 1 }, { 2, 1 }, { 3, 1 } };
    private static final double POOL_BYTES = 134_217_728.0;

    private final int width;
    private final int height;
    private int size;
    private int[][] tiles;
    private boolean sphere;

    TileGrid(int width, int height) {
        this.width = width;
        this.height = height;
        int face = height / 2;
        this.size = Math.min(512, face);
        this.tiles = faceTiles(face, size, height);
    }

    int size() { return size; }

    int[][] tiles() { return tiles; }

    int count() { return tiles.length; }

    int[] tile(int tileIndex) { return tiles[tileIndex]; }

    // order matters: layout() may rebuild with the old sphere flag, the real rebuild follows right after
    void refit(RunPlan runPlan, boolean sphereRun) {
        layout(runPlan);
        sphere = sphereRun;
        tiles = sphere ? sphereTiles(size) : faceTiles(height / 2, size, height);
    }

    static int[][] faceTiles(int face, int size, int height) {
        int tilesPerSide = (face + size - 1) / size;
        int[][] tileRects = new int[FACES.length * tilesPerSide * tilesPerSide][];
        int tileWriteIndex = 0;
        for (int tileRow = 0; tileRow < tilesPerSide; tileRow++) {
            for(int tileCol=0; tileCol < tilesPerSide; tileCol++) {
                for (int[] cell : FACES) {
                    int faceX = cell[0] * face;
                    // fy is flipped on purpose, dont "fix" it
                    int faceY = height - (cell[1]+1) * face;
                    int tileX = faceX + tileCol * size;
                    int tileY = faceY + tileRow * size;
                    tileRects[tileWriteIndex++] = new int[] { tileX, tileY, Math.min(size, faceX + face - tileX), Math.min(size, faceY + face - tileY) };
                }
            }
        }
        return tileRects;
    }

    private int[][] sphereTiles(int side){
        int columns = (width + side - 1) / side;
        int rows = (height + side - 1) / side;
        int[][] tileRects = new int[columns * rows][];
        int tileWriteIndex = 0;
        for (int tileRow = 0; tileRow < rows; tileRow++) {
            for (int tileCol = 0; tileCol < columns; tileCol++) {
                int tileX = tileCol * side;
                int tileY = tileRow * side;
                tileRects[tileWriteIndex++] = new int[] { tileX, tileY, Math.min(side, width - tileX), Math.min(side, height - tileY) };
            }
        }
        return tileRects;
    }

    // most textures alive at the same time, layout() uses it to pick the tile size
    private static int peak(RunPlan runPlan){
        int stepCount = runPlan.steps.size();
        int[] count = new int[stepCount];
        int now = 0;
        int most = 1;
        for(int stepIndex = 0; stepIndex < stepCount; stepIndex++) {
            RunPlan.Step planStep=runPlan.steps.get(stepIndex);
            boolean any = false;
            //System.out.println("any " + any);
            for (boolean usedFlag : planStep.used) any |= usedFlag;
            if(any) {
                for (boolean usedFlag : planStep.used) {
                    if (usedFlag) count[stepIndex]++;
                }
            }
            now += count[stepIndex];
            most = Math.max(most, now);
            for(int freedStep : planStep.free) now -= count[freedStep];
        }
        return most;
    }

    private void layout(RunPlan runPlan) {
        int face = height / 2;
        // biggest tile that still fits the pool, in steps of 32 and clamped to 64..512
        int fit = (int) Math.sqrt(POOL_BYTES / (16.0 * peak(runPlan)));
        int nextSize = Math.min(face, Math.min(512, Math.max(64, fit / 32*32)));
        if (nextSize == size) return;
        size = nextSize;
        tiles = sphere ? sphereTiles(size) : faceTiles(face, size, height);
    }
}
