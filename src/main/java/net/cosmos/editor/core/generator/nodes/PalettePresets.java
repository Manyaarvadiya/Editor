package net.cosmos.editor.core.generator.nodes;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.cosmos.editor.core.generator.graph.Node;
import net.cosmos.editor.core.generator.graph.ParamSpec;
import net.cosmos.editor.core.util.TinyJsonParser;

// stops for the Random Ass Palette presets (palette_presets.json). picking one copies the stops into the Palette param,
// so the strip and the shader always read the same numbers
public class PalettePresets {
    private PalettePresets() {}

    private static final String NODE = "palette.preset";
    private static Map<String, float[]> presets;
    // the user's own stops, kept while a preset is shown so Custom brings them back (this session only)
    private static final Map<Node, float[]> custom = new WeakHashMap<>();

    public static boolean isPresetNode(Node node){ return node.type.typeId.equals(NODE); }

    private static int indexOf(Node node, String name) {
        for (int paramIndex = 0; paramIndex < node.type.params.size(); paramIndex++) if (node.type.params.get(paramIndex).name.equals(name)) return paramIndex;
        return -1;
    }

    // call after the param at paramIndex was edited
    public static void edited(Node node, int paramIndex) {
        if (!isPresetNode(node)) return;
        int presetAt = indexOf(node, "Preset");
        // System.out.println("presetAt: " + presetAt);
        int paletteAt = indexOf(node, "Palette");
        if (presetAt < 0 || paletteAt < 0) return;
        if (paramIndex == paletteAt) {
            // editing the strip by hand means the colours are the user's own now
            node.values[presetAt][0] = 0f;
            custom.remove(node);
        } else if(paramIndex == presetAt){
            applyChoice(node, presetAt, paletteAt, true);
        }
    }

    // files saved with a preset picked have no stops in the strip yet, fill it from the preset
    public static void afterLoad(Node node) {
        if (!isPresetNode(node)) return;
        int presetAt = indexOf(node, "Preset");
        int paletteAt = indexOf(node, "Palette");
        if (presetAt >= 0 && paletteAt >= 0) applyChoice(node, presetAt, paletteAt, false);
    }

    private static void applyChoice(Node node, int presetAt, int paletteAt, boolean keepCustom){
        ParamSpec spec = node.type.params.get(presetAt);
        int choice = Math.round(node.values[presetAt][0]);
        float[] palette = node.values[paletteAt];
        if (choice <= 0){
            float[] saved = custom.remove(node);
            if (saved != null) System.arraycopy(saved, 0, palette, 0, palette.length);
            return;
        }
        float[] stops = load().get(spec.options.get(Math.min(choice, spec.options.size() - 1)));
        if (stops == null) return;
        // only on the first switch away from Custom, or preset to preset would overwrite the user's colours
        if (keepCustom && !custom.containsKey(node) && !isPresetShown(palette)) custom.put(node, palette.clone());
        Arrays.fill(palette, 0f);
        palette[0] = stops.length / 4;
        System.arraycopy(stops, 0, palette, 1, stops.length);
    }

    // true when the strip is one of the presets and not the user's own colours
    private static boolean isPresetShown(float[] palette) {
        for (float[] stops : load().values()) {
            if (Math.round(palette[0]) != stops.length / 4) continue;
            boolean same = true;
            for (int i = 0; i < stops.length && same; i++) same = palette[1 + i] == stops[i];
            if (same) return true;
        }
        return false;
    }

    private static synchronized Map<String, float[]> load() {
        if(presets != null) return presets;
        Map<String, float[]> out = new HashMap<>();
        try (InputStream in = PalettePresets.class.getResourceAsStream("/assets/editor/generator/palette_presets.json")) {
            Map<String, Object> json = TinyJsonParser.object(TinyJsonParser.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8)));
            for (Map.Entry<String, Object> entry : json.entrySet()) {
                List<Object> tones=TinyJsonParser.array(entry.getValue());
                float[] flat = new float[tones.size() * 4];
                for (int toneIndex = 0; toneIndex < tones.size(); toneIndex++) {
                    List<Object> tone = TinyJsonParser.array(tones.get(toneIndex));
                    for (int channel = 0; channel < 4; channel++) flat[toneIndex*4 + channel] = ((Number) tone.get(channel)).floatValue();
                }
                out.put(entry.getKey(), flat);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("palette presets did not load", ex);
        }
        presets = out;
        return out;
    }
}
