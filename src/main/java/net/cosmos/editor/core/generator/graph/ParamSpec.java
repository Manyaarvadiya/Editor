package net.cosmos.editor.core.generator.graph;

import java.util.List;

public final class ParamSpec {
    public enum Kind { FLOAT, INT, COLOR, ENUM, SEED, GRADIENT, PALETTE }

    public static final int PALETTE_MAX = 64;

    public String name;
    public Kind kind;
    public final float min;
    public final float max;
    public final List<String> options;
    private final float[] init;

    private ParamSpec(String name, Kind kind, float min, float max, List<String> options, float[] init){
        this.name = name;
        this.kind = kind;
        this.min = min;
        this.max = max;
        this.options = options;
        this.init=init;
    }

    public static ParamSpec number(String name, float def, float min, float max){
        return new ParamSpec(name, Kind.FLOAT, min, max, List.of(), new float[] { def });
    }

    public static ParamSpec seed(String name, int def) {
        return new ParamSpec(name, Kind.SEED, 0f, 999999f, List.of(), new float[] { def });
    }

    public static ParamSpec color(String name, float red, float green, float blue) {
        return new ParamSpec(name, Kind.COLOR, 0f, 1f, List.of(), new float[] { red, green, blue, 1f });
    }

    public static ParamSpec choice(String name, int def, String... options){
        return new ParamSpec(name, Kind.ENUM, 0f, options.length - 1, List.of(options), new float[] { def });
    }

    public static ParamSpec gradient(String name, float[] from, float[] to){
        return new ParamSpec(name, Kind.GRADIENT, 0f, 1f, List.of(),
                new float[] { from[0], from[1], from[2], 1f, to[0], to[1], to[2], 1f });
    }

    public static ParamSpec palette(String name, float[][] tones) {
        float[] init = new float[1 + PALETTE_MAX*4];
        // slot 0 is the tone count, then r g b a per tone (rgb come in as 0..255)
        init[0]=tones.length;
        for (int toneIndex = 0; toneIndex < tones.length; toneIndex++) {
            init[1 + toneIndex*4] = tones[toneIndex][0] / 255f;
            init[2 + toneIndex * 4] = tones[toneIndex][1] / 255f;
            init[3 + toneIndex*4] = tones[toneIndex][2] / 255f;
            init[4 + toneIndex * 4] = tones[toneIndex][3];
        }
        return new ParamSpec(name, Kind.PALETTE, 0f, 1f, List.of(), init);
    }


    public static ParamSpec of(String name, Kind kind, float min, float max, List<String> options, float[] init) {
        return new ParamSpec(name, kind, min, max, List.copyOf(options), init.clone());
    }


    public float[] defaults() { return init.clone(); }
}
