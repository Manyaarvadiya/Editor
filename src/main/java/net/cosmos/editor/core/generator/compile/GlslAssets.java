package net.cosmos.editor.core.generator.compile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

// reads the glsl text from assets/editor/generator/glsl once, at class load
public final class GlslAssets {
    private static final String ROOT = "/assets/editor/generator/glsl/";

    private GlslAssets() {}

    public static String read(String name) {
        try (InputStream in = GlslAssets.class.getResourceAsStream(ROOT + name)) {
            if (in == null) throw new IllegalStateException("missing glsl asset " + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException unreadableGlsl) {
            throw new IllegalStateException("unreadable glsl asset " + name, unreadableGlsl);
        }
    }
}
