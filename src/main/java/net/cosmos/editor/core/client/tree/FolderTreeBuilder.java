package net.cosmos.editor.core.client.tree;

import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.object.BlackHole;
import net.distant.cosmos.api.universe.data.object.Planet;
import net.distant.cosmos.api.universe.data.object.Star;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import net.cosmos.editor.core.client.tree.FolderTreeModel.FolderLeaf;
import net.cosmos.editor.core.client.tree.FolderTreeModel.FolderNode;

public class FolderTreeBuilder {
    private FolderTreeBuilder() {}

    public static FolderNode buildFolderTree(StarScape starScape, String ssKey,
                                      Map<String, Set<String>> virtualFolders) {
        FolderNode root = new FolderNode();

        for (Star star : starScape.stars()) addToTree(root, stripSsPrefix(star.path, ssKey), star.name, "sun", star);
        for (Planet planet : starScape.planets()) addToTree(root, stripSsPrefix(planet.path, ssKey), planet.name, "planet", planet);
        for (BlackHole blackHole : starScape.blackHoles()) addToTree(root, stripSsPrefix(blackHole.path, ssKey), blackHole.name, "blackhole", blackHole);

        Set<String> vfPaths = virtualFolders.getOrDefault(ssKey, Collections.emptySet());
        for (String vfPath : vfPaths){
            String stripped = stripSsPrefix(vfPath, ssKey);
            // System.out.println(stripped);


            if (!stripped.isEmpty()) addVirtualFolder(root, stripped);
        }
        return root;
    }

    private static String stripSsPrefix(String path, String ssKey) {
        if(path == null || ssKey == null || ssKey.isEmpty()) return path;
        String trimmedKey=ssKey.trim();
        String remaining = path;
        while(remaining != null && !remaining.isEmpty()){
            int slashIndex = remaining.indexOf('/');
            String firstSegment = (slashIndex == -1 ? remaining : remaining.substring(0, slashIndex)).trim();
            if(!firstSegment.equalsIgnoreCase(trimmedKey)) break;
            remaining = slashIndex == -1 ? "" : remaining.substring(slashIndex + 1);
        }
        return remaining;
    }

    // virtual means a folder with no body in it yet, it only exists in the tree
    public static void addVirtualFolder(FolderNode root, String fullPath){
        String[] parts = fullPath.split("/");
        FolderNode curFolder = root;
        for(String part : parts){
            curFolder.subfolders.putIfAbsent(part, new FolderNode());
            curFolder = curFolder.subfolders.get(part);
            curFolder.userCreated = true;
        }
    }

    public static void addToTree(FolderNode root, String path, String objectName, String iconName,
                          Body source){
        String displayName = (objectName != null && !objectName.isEmpty())
                ? objectName
                : ((path != null && !path.isEmpty())
                ? path.substring(path.lastIndexOf('/') + 1)
                : "(unnamed)");

        FolderNode curFolder = root;
        if(path != null && !path.isEmpty()) {
            String[] parts = path.split("/");
            for (int partIndex = 0; partIndex < parts.length - 1; partIndex++){
                curFolder.subfolders.putIfAbsent(parts[partIndex], new FolderNode());
                curFolder = curFolder.subfolders.get(parts[partIndex]);
            }
        }
        curFolder.leaves.add(new FolderLeaf(displayName, iconName, false, source));
    }

    public static boolean folderExistsAt(FolderNode tree, String targetPath, String folderName){
        FolderNode curFolder = tree;
        if(targetPath != null && !targetPath.isEmpty()) {
            for (String part : targetPath.split("/")) {
                curFolder = curFolder.subfolders.get(part);
                if(curFolder == null) return false;
            }
        }
        return curFolder.subfolders.containsKey(folderName);
    }

    // query comes in already lowercased
    public static boolean leafMatchesSearch(FolderLeaf leaf, String searchQueryLower) {
        if (searchQueryLower.isEmpty()) return true;
        return leaf.displayName.toLowerCase(Locale.ROOT).contains(searchQueryLower);
    }

    public static boolean subtreeMatchesSearch(FolderNode node, String searchQueryLower) {
        if(searchQueryLower.isEmpty()) return true;
        for (FolderLeaf leaf : node.leaves) {
            if(leafMatchesSearch(leaf, searchQueryLower)) return true;
        }
        for(Map.Entry<String, FolderNode> subfolderEntry : node.subfolders.entrySet()) {
            if (subfolderEntry.getKey().toLowerCase(Locale.ROOT).contains(searchQueryLower)) return true;
            if(subtreeMatchesSearch(subfolderEntry.getValue(), searchQueryLower)) return true;
        }
        return false;
    }
}
