package net.cosmos.editor.core.client.tree;

import net.cosmos.editor.core.client.tree.FolderTreeModel.FolderNode;

final class TreeKey {
    enum Kind { SCAPE, FOLDER, BODY, OTHER }

    Kind kind;
    final String scape;
    final String path;
    final String rest;

    private TreeKey(Kind kind, String scape, String path, String rest) {
        this.kind = kind;
        this.scape = scape;
        this.path = path;
        this.rest=rest;
    }

    // keys start with ss: / folder: / obj:, only folder keys have something to split (scape::path)
    static TreeKey parse(String rawKey){
        if (rawKey.startsWith("ss:")) return new TreeKey(Kind.SCAPE, rawKey.substring(3), null, null);
        if (rawKey.startsWith("folder:")) {
            String rest = rawKey.substring(7);
            int separatorIndex = rest.indexOf("::");
            if(separatorIndex == -1) return new TreeKey(Kind.OTHER, null, null, null);
            return new TreeKey(Kind.FOLDER, rest.substring(0, separatorIndex), rest.substring(separatorIndex + 2), rest);
        }
        if (rawKey.startsWith("obj:")) return new TreeKey(Kind.BODY, null, null, null);
        return new TreeKey(Kind.OTHER, null, null, null);
    }

    // null as soon as one part of the path is gone
    static FolderNode walk(FolderNode root, String path) {
        FolderNode currentFolder = root;
        for (String part : path.split("/")){
            currentFolder = currentFolder.subfolders.get(part);
            if (currentFolder == null) return null;
        }
        return currentFolder;
    }
}
