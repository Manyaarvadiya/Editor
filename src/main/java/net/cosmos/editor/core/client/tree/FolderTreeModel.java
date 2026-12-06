package net.cosmos.editor.core.client.tree;

import net.distant.cosmos.api.universe.data.Body;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class FolderTreeModel {
    private FolderTreeModel() {}

    public static final class FolderNode {
        final Map<String, FolderNode> subfolders = new LinkedHashMap<>();
        final List<FolderLeaf> leaves = new ArrayList<>();
        boolean userCreated = false;

        String starScapeDisplayName = null;
    }

    public static final class FolderLeaf {
        final String displayName;
        final String iconName;
        final boolean isSystemFile;
        Body source;
        FolderLeaf(String displayName, String iconName, boolean isSystemFile,
                   Body source) {
            this.displayName = displayName;
            this.iconName = iconName;
            this.isSystemFile = isSystemFile;
            this.source = source;
        }
    }
}
