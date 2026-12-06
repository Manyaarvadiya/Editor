package net.cosmos.editor.core.generator.gl;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

// start / tick / stop of the generator gl side, the real work is in the worker and NodePrograms
public final class GeneratorGl {
    private GeneratorGl() {}

    public static void tick(){
        if (!GeneratorGlWorker.ensure()) return;
        GeneratorGlWorker.beat();
        NodePrograms.arm();
    }

    public static void preload() {
        purgeOldResults();
        if(!GeneratorGlWorker.ensure()) return;
        GeneratorGlWorker.turbo(true);
        NodePrograms.arm();
    }

    private static void purgeOldResults(){
        // old result_cache folder, delete it on a daemon thread so nothing waits on it
        Thread purgeThread = new Thread(() -> {
            try {
                // nothing reads this folder anymore, so deleting is safe
                Path dir = FMLPaths.GAMEDIR.get().resolve("cosmos_editor_generators").resolve("result_cache");
                if(!Files.isDirectory(dir)) return;
                try (var stream = Files.list(dir)) {
                    for (Path staleFile : (Iterable<Path>) stream::iterator) Files.deleteIfExists(staleFile);
                }
                Files.deleteIfExists(dir);
            } catch (IOException | RuntimeException couldNotDelete) {
                // couldNotDelete.printStackTrace();
            }
        }, "cosmos-result-cache-purge");
        purgeThread.setDaemon(true);
        purgeThread.setPriority(Thread.MIN_PRIORITY);
        purgeThread.start();
    }

    public static void release() {
        GeneratorGlWorker.post(NodePrograms::release);
    }
}
