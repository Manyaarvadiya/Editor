package net.cosmos.editor.core.io;

import net.distant.cosmos.api.universe.data.StarScape;

import java.util.Locale;

public final class EditorPaths {
    private EditorPaths() {}

    // anything weird becomes an underscore, windows is the reason
    public static String sanitise(String raw) {
        String cleaned = raw.toLowerCase(Locale.ROOT).trim().replaceAll("[^a-z0-9_]+", "_").replaceAll("^_+|_+$", "");
        return cleaned.isEmpty() ? "unnamed" : cleaned;
    }

    public static String uniquePath(StarScape scape, String path){
        if(!scape.has(path)) return path;
        int number = 2;
        while(scape.has(path + "_" + number)) number++;
        return path + "_" + number;
    }

    public static String leaf(String path){
        return path.substring(path.lastIndexOf('/') + 1);
    }


    public static String dir(String path){
        int slash = path.lastIndexOf('/');
        return slash < 0 ? "" : path.substring(0, slash);
    }

    public static String title(String leaf){
        StringBuilder titled = new StringBuilder();
        for (String word : leaf.split("_")) {
            if(word.isEmpty()) continue;
            if(titled.length() > 0) titled.append(' ');
            titled.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return titled.toString();
    }

    public static String reroot(String path, String from, String to){
        if (path == null) return null;
        if(path.equals(from)) return to;
        return path.startsWith(from + "/") ? to+path.substring(from.length()) : path;
    }
}
