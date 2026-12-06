package net.cosmos.editor.core.client.asset;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.cosmos.editor.core.assets.AssetScanner;
import net.cosmos.editor.core.assets.AssetTreeModel.AssetFolderNode;
import net.cosmos.editor.core.assets.AssetTreeModel.AssetLeaf;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import static net.cosmos.editor.core.client.tree.TreeWidgets.*;
import java.util.LinkedHashMap;

abstract class AssetPreviews {
    protected Map<String, AssetFolderNode> namespaceRoots = null;
    protected CompletableFuture<Map<String, AssetFolderNode>> scanFuture = null;
    protected AssetLeaf selectedLeaf = null;
    private static final int PREVIEW_CACHE_CAP = 40;
    private static final long PREVIEW_VRAM_BUDGET_BYTES = 512L*1024 * 1024;
    private Map<String, AssetLeaf> previewLeafByKey = new HashMap<>();
    private final Map<String, Long> previewBytesByKey = new HashMap<>();
    private long previewBytesTotal = 0L;

    private final Map<String, Integer> previewTexCache = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        // lru, the eldest one gets its texture deleted too
        protected boolean removeEldestEntry(Map.Entry<String, Integer> eldest) {
            if(size() <= PREVIEW_CACHE_CAP) return false;
            evictPreviewEntry(eldest.getKey());
            return true;
        }
    };

    private void evictPreviewEntry(String key){
        AssetLeaf evicted = previewLeafByKey.remove(key);
        Long bytes = previewBytesByKey.remove(key);
        if(bytes != null) previewBytesTotal -= bytes;
        if(evicted != null) {
            CosmosTextureLoader.releaseTexture(evicted.namespace, evicted.resourcePath, true);
        }
    }

    // previews are real gl textures so there is a cap
    private void enforceVramBudget(){
        if (previewBytesTotal <= PREVIEW_VRAM_BUDGET_BYTES) return;
        var cacheIter=previewTexCache.entrySet().iterator();
        while(cacheIter.hasNext() && previewBytesTotal > PREVIEW_VRAM_BUDGET_BYTES && previewTexCache.size() > 1) {
            String key = cacheIter.next().getKey();
            // System.out.println(key);
            cacheIter.remove();
            evictPreviewEntry(key);
        }
    }

    protected void dropCurrentView(){
        namespaceRoots = null;
        scanFuture = null;
        evictAllPreviews();
    }

    protected boolean pollScan() {
        if(namespaceRoots == null && scanFuture == null) scanFuture = CompletableFuture.supplyAsync(AssetScanner::scan);
        if (scanFuture == null || !scanFuture.isDone()) return false;
        boolean failed = scanFuture.isCompletedExceptionally();
        Map<String, AssetFolderNode> found = failed ? null : scanFuture.join();
        scanFuture = null;
        if (failed) {
            if (namespaceRoots == null) namespaceRoots = Collections.emptyMap();
            return false;
        }
        namespaceRoots = found;
        return true;
    }


    protected void restartScan() {
        AssetScanner.invalidateRawCache();
        evictAllPreviews();
        scanFuture = CompletableFuture.supplyAsync(AssetScanner::scan);
    }

    private void evictAllPreviews() {
        selectedLeaf = null;
        if (previewTexCache.isEmpty()) return;
        List<String> keys = new ArrayList<>(previewTexCache.keySet());
        previewTexCache.clear();
        for(String key : keys) evictPreviewEntry(key);
    }

    protected int resolveLeafPreview(AssetLeaf leaf){
        String key = leaf.locationString();
        boolean alreadyCached = previewTexCache.containsKey(key);

        previewLeafByKey.put(key, leaf);
        int texId = previewTexCache.computeIfAbsent(key,
                previewKey -> CosmosTextureLoader.loadPreviewTexture(leaf.namespace, leaf.resourcePath, "AssetTree.preview"));

        if(!alreadyCached) {
            CosmosTextureLoader.TexSize size = CosmosTextureLoader.getTexSize(texId);
            long bytes=(size != null) ? (long) size.width * size.height * 4L : 0L;
            previewBytesByKey.put(key, bytes);
            previewBytesTotal += bytes;
            enforceVramBudget();
        }
        return texId;
    }
}
