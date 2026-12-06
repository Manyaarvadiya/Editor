package net.cosmos.editor.core.generator.io;

import java.nio.file.Path;
import net.minecraftforge.fml.loading.FMLPaths;

public class GeneratorPaths {
    private GeneratorPaths() {}

    public static Path root() {
        return FMLPaths.GAMEDIR.get().resolve("cosmos").resolve("generator");
    }

    public static Path graphs() {
        return root().resolve("outputs");
    }

    public static Path output(String graphName) {
        return root().resolve("outputs").resolve(graphName);
    }

    // cache just lives straigth in the root folder for now
    public static Path cache() {
        return root();
    }

    public static Path preview() {
        return root().resolve("preview");
    }
}
