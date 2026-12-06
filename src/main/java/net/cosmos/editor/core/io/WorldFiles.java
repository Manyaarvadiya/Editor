package net.cosmos.editor.core.io;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.LinkedHashMap;
import java.util.Map;

public final class WorldFiles {
    private WorldFiles() {}

    private static JsonObject layer(String block, int height) {
        JsonObject layerJson=new JsonObject();
        layerJson.addProperty("block", block);
        layerJson.addProperty("height", height);
        return layerJson;
    }

    public static JsonObject dimension(String space, String name, boolean inSpace){
        JsonArray layers = new JsonArray();
        if (!inSpace) {
            layers.add(layer("minecraft:bedrock", 1));
            layers.add(layer("minecraft:stone", 127));
        }
        JsonObject settings = new JsonObject();
        settings.addProperty("biome", inSpace ? "cosmos:space" : "minecraft:plains");
        settings.addProperty("lakes", false);
        settings.addProperty("features", false);
        settings.add("layers", layers);
        settings.add("structure_overrides", new JsonArray());
        JsonObject generator = new JsonObject();
        generator.addProperty("type", "minecraft:flat");
        generator.add("settings", settings);
        JsonObject dimensionJson = new JsonObject();
        dimensionJson.addProperty("type", inSpace ? "cosmos:solar_system" : "minecraft:overworld");
        dimensionJson.add("generator", generator);
        return dimensionJson;
    }

    public static Map<String, byte[]> files(String space, String name, boolean inSpace){
        Map<String, byte[]> blob = new LinkedHashMap<>();
        blob.put("data/" + space + "/dimension/" + name + ".json", PackExporter.text(dimension(space, name, inSpace)));
        return blob;
    }
}
