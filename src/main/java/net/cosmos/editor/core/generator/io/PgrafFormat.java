package net.cosmos.editor.core.generator.io;

public class PgrafFormat {
    private PgrafFormat() {}

    public static final byte[] MAGIC = { 'P', 'G', 'R', 'F' };
    public static final int VERSION = 1;
    public static final int FLAG_DEFLATE = 1;
    public static final int MAX_BODY = 16 * 1024 * 1024;

    public static final int VALUE_FLOAT = 0;
    public static final int VALUE_INT = 1;
    public static final int VALUE_COLOR = 2;
    public static final int VALUE_GRADIENT = 3;
    public static final int VALUE_PALETTE = 4;

    public static int outputKind(String typeId) {
        return switch (typeId) {
            case "output.albedo" -> 0;
            case "output.normal" -> 1;
            case "output.specular" -> 2;
            case "output.night" -> 3;
            case "output.height" -> 4;
            case "output.emissive" -> 5;
            case "output.flow" -> 6;
            case "output.albedo.sphere" -> 7;
            case "output.flow.sphere" -> 8;
            // 255 = an output type this format does not know
            // not like its going to get more outputs anyways , but just for future
            default -> 255;
        };
    }
}
