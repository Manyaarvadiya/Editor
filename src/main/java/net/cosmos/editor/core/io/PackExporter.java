package net.cosmos.editor.core.io;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.cosmos.editor.core.assets.AssetTypes;
import net.cosmos.editor.core.workspace.Changes;
import net.cosmos.editor.core.workspace.UniverseCloner;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.convert.StarScapeIO;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.object.Planet;
import net.distant.cosmos.api.universe.data.object.Ring;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class PackExporter {
    private PackExporter(){}
    public static final String UNIVERSE = "data/cosmos/universe/";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    static byte[] text(JsonObject json){
        return (GSON.toJson(json) + "\n").getBytes(StandardCharsets.UTF_8);
    }

    // pack.mcmeta is boring, only the description changes
    private static byte[] mcmeta(String description){
        JsonObject pack = new JsonObject();
        pack.addProperty("pack_format", 15);
        pack.addProperty("description", description);
        JsonObject blob = new JsonObject();
        blob.add("pack", pack);
        return text(blob);
    }

    public static Map<String, byte[]> data(Collection<StarScape> scapes, String name) {
        Map<String, byte[]> blob = new LinkedHashMap<>();
        //System.out.println("blob " + blob.size());
        blob.put("pack.mcmeta", mcmeta(name + " (cosmos editor universe)"));
        for (StarScape scape : scapes){
            String key=UniverseWorkspace.key(scape);
            blob.put(UNIVERSE + key + "/" + key + ".json", text(StarScapeIO.write(scape)));
            for (Body scapeBody : scape.all()) blob.put(UNIVERSE + scapeBody.path + ".json", text(UniverseCloner.write(scapeBody)));
        }
        return blob;
    }

    private record Picked(Set<String> headers, Map<String, Set<String>> bodies) {}

    private static Picked pick(UniverseWorkspace workspace, ExportSelection sel) {
        Set<String> headers=new LinkedHashSet<>();
        Map<String, Set<String>> bodies = new LinkedHashMap<>();
        for(StarScape scape : workspace.scapes()) {
            String key = UniverseWorkspace.key(scape);
            Changes.Diff diff = workspace.changes().of(key);

            Set<String> paths = new LinkedHashSet<>();
            for (String bodyPath : sel.bodies(key)){
                if (diff.bodies().containsKey(bodyPath) && scape.has(bodyPath)) paths.add(bodyPath);
            }
            for (String bodyPath : new ArrayList<>(paths)) {
                // a picked body drags its parents along while they are NEW, otherwise the export would have orphans
                Body bodyAtPath = scape.get(bodyPath);
                while (bodyAtPath != null && bodyAtPath.hasParent() && scape.has(bodyAtPath.parent) && diff.bodies().get(bodyAtPath.parent) == Changes.State.NEW){
                    if (!paths.add(bodyAtPath.parent)) break;
                    bodyAtPath = scape.get(bodyAtPath.parent);
                }
            }

            boolean head = sel.header(key) && diff.header() != null;
            if (!paths.isEmpty() && diff.header() == Changes.State.NEW) head = true;
            if (head) headers.add(key);
            if(!paths.isEmpty()) bodies.put(key, paths);
        }
        return new Picked(headers, bodies);
    }

    public static Map<String, byte[]> data(UniverseWorkspace workspace, ExportSelection sel, String name) {
        Picked pick = pick(workspace, sel);
        Map<String, byte[]> blob = new LinkedHashMap<>();
        blob.put("pack.mcmeta", mcmeta(name + " (cosmos editor universe)"));
        for (StarScape scape : workspace.scapes()) {
            String key = UniverseWorkspace.key(scape);
            //System.out.println("data key [" + key + "]");
            if (pick.headers().contains(key)) blob.put(UNIVERSE + key + "/" + key + ".json", text(StarScapeIO.write(scape)));
            for(String bodyPath : pick.bodies().getOrDefault(key, Set.of())) {
                blob.put(UNIVERSE + bodyPath + ".json", text(UniverseCloner.write(scape.get(bodyPath))));
            }
        }
        return blob;
    }

    public static Set<String> refs(Body body) {
        Set<String> blob = new LinkedHashSet<>();
        if(body == null) return blob;
        for (String shape : body.model.shards().values()) blob.add(shardFile(shape));
        if(body instanceof Planet planet){
            blob.add(planet.textures.albedo);
            blob.add(planet.textures.normal);
            blob.add(planet.textures.specular);
            blob.add(planet.textures.emissive);
            blob.add(planet.textures.flow);
            blob.add(planet.textures.night);
            for (Ring ring : planet.rings) {
                blob.add(ring.texture);
                blob.add(ring.particleTexture);
            }
        }
        blob.remove(null);
        return blob;
    }


    private static String shardFile(String shardAssetId){
        if (shardAssetId == null) return null;
        int colon = shardAssetId.indexOf(':');
        String space = colon < 0 ? "minecraft" : shardAssetId.substring(0, colon);
        String path = colon < 0 ? shardAssetId : shardAssetId.substring(colon + 1);
        return space + ":soul/buffers/shards/" + path + ".shard";
    }

    public static Set<String> used(UniverseWorkspace workspace, ExportSelection sel){
        Picked pick = pick(workspace, sel);
        Set<String> ids = new LinkedHashSet<>();
        for (StarScape scape : workspace.scapes()){
            String key = UniverseWorkspace.key(scape);
            for (String bodyPath : pick.bodies().getOrDefault(key, Set.of())) {
                Set<String> now = refs(scape.get(bodyPath));
                now.removeAll(refs(workspace.changes().before(key, bodyPath)));
                ids.addAll(now);
            }
            if (!pick.headers().contains(key) || scape.skybox == null || scape.skybox.texturePath == null) continue;
            StarScape was = workspace.changes().beforeScape(key);
            String oldText = was == null || was.skybox == null ? null : was.skybox.texturePath;
            if (!scape.skybox.texturePath.equals(oldText)) ids.add(scape.skybox.texturePath);
        }
        ids.removeIf(assetId -> assetId.indexOf(':') < 0 || assetId.startsWith("minecraft:") || !AssetTypes.any(assetId));
        return ids;
    }

    public static Map<String, byte[]> assets(UniverseWorkspace workspace, ExportSelection sel, String name, Function<String, byte[]> read) {
        Map<String, byte[]> blob = new LinkedHashMap<>();
        blob.put("pack.mcmeta", mcmeta(name + " (cosmos editor assets)"));
        for (String usedId : used(workspace, sel)) keep(blob, usedId, read);
        return blob;
    }

    // missing asset is skipped on purpose, the pack shuold still export
    private static void keep(Map<String, byte[]> blob, String assetId, Function<String, byte[]> read){
        byte[] bytes = read.apply(assetId);
        if (bytes == null) return;
        int colon = assetId.indexOf(':');
        blob.put("assets/" + assetId.substring(0, colon) + "/" + assetId.substring(colon + 1), bytes);
    }

    public static void write(Map<String, byte[]> files, Path target, boolean zip) throws IOException {
        if (zip){
            Files.createDirectories(target.toAbsolutePath().getParent());
            try (OutputStream fileOut = Files.newOutputStream(target); ZipOutputStream zipOut = new ZipOutputStream(fileOut)) {
                for(Map.Entry<String, byte[]> blobEntry : files.entrySet()){
                    zipOut.putNextEntry(new ZipEntry(blobEntry.getKey()));
                    zipOut.write(blobEntry.getValue());
                    zipOut.closeEntry();
                }
            }
            return;
        }
        wipe(target);
        for(Map.Entry<String, byte[]> blobEntry : files.entrySet()) {
            Path targetFile = target.resolve(blobEntry.getKey());
            Files.createDirectories(targetFile.getParent());
            Files.write(targetFile, blobEntry.getValue());
        }
    }

    static void wipe(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)){
            for(Path doomedPath : walk.sorted(Comparator.reverseOrder()).toList()) Files.delete(doomedPath);
        }
    }
}
