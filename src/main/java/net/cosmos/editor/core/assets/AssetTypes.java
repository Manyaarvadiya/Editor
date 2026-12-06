package net.cosmos.editor.core.assets;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

public class AssetTypes {
    public static final String[] IMAGES = {".png", ".jpg", ".jpeg", ".tga", ".bmp"};
    public static final String[] MODELS = {".obj", ".glb"};
    public static final String SHARD = ".shard";

    private static final Set<String> STRUCTURAL = Set.of("textures", "textures/universe", "models", "soul", "soul/buffers", "soul/buffers/shards");

    private static final String[] ALL = Stream.of(IMAGES, MODELS, new String[]{SHARD}).flatMap(Arrays::stream).toArray(String[]::new);

    private AssetTypes() {}

    public static boolean image(String path) {
        return ends(path, IMAGES);
    }

    public static boolean model(String path) {
        return ends(path, MODELS);
    }

    public static boolean shard(String path) {
        return path.toLowerCase(Locale.ROOT).endsWith(SHARD);
    }

    public static boolean structural(String path){
        return STRUCTURAL.contains(path);
    }

    public static boolean any(String path) {
        return extension(path) != null;
    }

    public static String extension(String path) {
        String lower = path.toLowerCase(Locale.ROOT);
        for(String suffix : ALL) {
            if (lower.endsWith(suffix)) return suffix;
        }
        return null;
    }

    public static String home(String path) {
        if (image(path)) return "textures/universe/";
        if (model(path)) return "models/";
        return "soul/buffers/shards/";
    }

    public static String[] patterns(){
        String[] widget = new String[ALL.length];
        for (int i = 0; i < ALL.length; i++) widget[i] = "*" + ALL[i];
        return widget;
    }


    public static String clean(String raw){
        List<String> parts = new ArrayList<>();
        for (String seg : raw.split("[/\\\\]+")){
            String cleanSegment = seg.toLowerCase(Locale.ROOT).trim().replaceAll("[^a-z0-9_.-]+", "_").replaceAll("^[_.]+|[_.]+$", "");
            if(!cleanSegment.isEmpty()) parts.add(cleanSegment);
        }
        return parts.isEmpty() ? null : String.join("/", parts);
    }

    private static boolean ends(String path, String[] suffixes){
        String lower = path.toLowerCase(Locale.ROOT);
        for (String suffix : suffixes){
            if(lower.endsWith(suffix)) return true;
        }
        return false;
    }
}
