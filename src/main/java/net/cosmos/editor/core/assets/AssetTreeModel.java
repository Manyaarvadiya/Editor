package net.cosmos.editor.core.assets;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


public class AssetTreeModel {
    private AssetTreeModel() {}


    public static class AssetFolderNode {
        public final Map<String, AssetFolderNode> subfolders = new LinkedHashMap<>();
        public List<AssetLeaf> leaves = new ArrayList<>();


        public String namespaceId = null;
    }

    public enum AssetKind {
        IMAGE,
        MODEL,
        SHARD
    }

    public static class AssetLeaf {
        public String displayName;
        public final String resourcePath;

        public final String namespace;
        public final AssetKind kind;

        public String file;

        public AssetLeaf(String displayName, String resourcePath, String namespace, AssetKind kind, String file){
            this.displayName = displayName;
            this.resourcePath=resourcePath;
            this.namespace = namespace;
            this.kind = kind;
            this.file=file;
        }
        public String locationString(){
            return namespace + ":" + resourcePath;
        }
    }
}
