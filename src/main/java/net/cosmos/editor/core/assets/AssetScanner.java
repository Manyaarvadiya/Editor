package net.cosmos.editor.core.assets;

import net.cosmos.editor.core.assets.AssetTreeModel.AssetFolderNode;
import net.cosmos.editor.core.assets.AssetTreeModel.AssetLeaf;
import net.cosmos.editor.core.io.EditorAssetPack;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.soul.shade.ShadeMod;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;


public final class AssetScanner {
    private static final Logger LOGGER = ShadeMod.LOGGER;

    private static final List<Runnable> ON_RELOAD_LISTENERS = new CopyOnWriteArrayList<>();
    private static volatile boolean registered = false;

    public static void addReloadListener(Runnable listener) {
        ON_RELOAD_LISTENERS.add(listener);
    }

    public static void registerSelf() {
        if(registered) return;
        synchronized (AssetScanner.class) {
            if (registered) return;
            Object packResources = Minecraft.getInstance().getResourceManager();
            if (packResources instanceof ReloadableResourceManager reloadable) {
                reloadable.registerReloadListener(
                        (PreparableReloadListener.PreparationBarrier barrier,
                         ResourceManager resourceManager,
                         ProfilerFiller prepareProfiler,
                         ProfilerFiller applyProfiler,
                         Executor backgroundExecutor,
                         Executor gameExecutor) ->
                                CompletableFuture.completedFuture((Void) null)
                                        .thenCompose(barrier::wait)
                                        .thenRunAsync(AssetScanner::onReload, gameExecutor));
                registered = true;
                LOGGER.info("[AssetScanner] Registered as a resource-reload listener");
            }else {
                LOGGER.warn("[AssetScanner] ResourceManager is not reloadable ({}); "
                        + "assets will only refresh via manual Rescan", packResources);
            }
        }
    }

    private static void onReload() {
        invalidateRawCache();
        LOGGER.info("[AssetScanner] Resource reload detected - asset cache invalidated");
        for (Runnable listener : ON_RELOAD_LISTENERS) {
            try {
                listener.run();
            } catch(Exception e) {
                LOGGER.warn("[AssetScanner] Reload listener threw: {}", e.getMessage(), e);
            }
        }
    }


    public static final String UNIVERSE_TEXTURES_ROOT = "textures/universe";
    private static final String UNIVERSE_TEXTURES_PREFIX = UNIVERSE_TEXTURES_ROOT + "/";

    private static final String TEXTURES_ROOT = "textures";

    private static final String SHARD_SUFFIX=AssetTypes.SHARD;

    private static final String[] EXTRA_SCAN_ROOTS = {
            "models", "soul/buffers/shards"
    };

    private static final String[] ALL_SCAN_ROOTS;
    static {
        ALL_SCAN_ROOTS = new String[1 + EXTRA_SCAN_ROOTS.length];
        ALL_SCAN_ROOTS[0] = TEXTURES_ROOT;
        System.arraycopy(EXTRA_SCAN_ROOTS, 0, ALL_SCAN_ROOTS, 1, EXTRA_SCAN_ROOTS.length);
    }

    private static final ExecutorService SCAN_POOL = Executors.newFixedThreadPool(
            ALL_SCAN_ROOTS.length,
            new ThreadFactory() {
                private final AtomicInteger threadCounter = new AtomicInteger(1);
                // named threads so the thread dump is readable at 2am
                @Override public Thread newThread(Runnable worker) {
                    Thread scanThread = new Thread(worker, "Cosmos-AssetScanner-" + threadCounter.getAndIncrement());
                    scanThread.setDaemon(true);
                    return scanThread;
                }
            });

    private static final Map<String, Map<ResourceLocation, ?>> rawResultsByRoot = new HashMap<>();
    private static final Object rawCacheLock = new Object();
    private static volatile boolean rawCacheValid = false;

    public enum Kind { TEXTURE, SHAPE }

    private static volatile Set<String> knownTextures;
    private static volatile Set<String> knownShards;

    private static void index() {
        if (knownTextures != null) return;
        Set<String> textures = new HashSet<>();
        Set<String> shards = new HashSet<>();
        for(AssetFolderNode root : scan().values()) collect(root, textures, shards);
        knownShards = shards;
        knownTextures = textures;
    }

    private static void collect(AssetFolderNode node, Set<String> textures, Set<String> shards) {
        for(AssetLeaf leaf : node.leaves){
            if (leaf.kind == AssetTreeModel.AssetKind.IMAGE) textures.add(leaf.locationString());
            else if (leaf.kind == AssetTreeModel.AssetKind.SHARD) shards.add(leaf.locationString());
        }
        for(AssetFolderNode sub : node.subfolders.values()) collect(sub, textures, shards);
    }

    public static boolean isEmpty() {
        index();
        return knownTextures.isEmpty() && knownShards.isEmpty();
    }

    public static boolean has(Kind kind, String assetId) {
        index();
        //return knownTextures.contains(id);
        String key=assetId.indexOf(':') < 0 ? "minecraft:" + assetId : assetId;
        return kind == Kind.TEXTURE ? knownTextures.contains(key) : knownShards.contains(key);
    }

    private AssetScanner() {}

    // rawScanResults is the slow part, only drop it when resources reload
    public static void invalidateRawCache() {
        synchronized (rawCacheLock) {
            rawResultsByRoot.clear();
            rawCacheValid = false;
            knownTextures = null;
            knownShards=null;
        }
    }

    // old scan, ran on the render thread
    // public static Map<String, AssetFolderNode> scan() {
    //     Map<ResourceLocation, Resource> all = Minecraft.getInstance().getResourceManager().listResources("textures", l -> true);
    //     for (ResourceLocation loc : all.keySet()) addLeaf(root(loc.getNamespace()), loc);
    //     return result;
    // }
    public static Map<String, AssetFolderNode> scan() {
        Map<String, Map<ResourceLocation, ?>> raw = rawScanResults();

        Map<String, AssetFolderNode> scannedFolders = new LinkedHashMap<>();
        Set<ResourceLocation> have = new HashSet<>();
        for(Map<ResourceLocation, ?> found : raw.values()){
            for (ResourceLocation loc : found.keySet()){
                have.add(loc);
                addLeaf(scannedFolders.computeIfAbsent(loc.getNamespace(), AssetScanner::newNamespaceRoot), loc);
            }
        }
        EditorAssetPack pack = EditorAssetPack.get();
        for (ResourceLocation loc : pack.files()){
            // the pack is on the resource manager too, dont list a file twice
            if(!AssetTypes.any(loc.getPath()) || have.contains(loc)) continue;
            addLeaf(scannedFolders.computeIfAbsent(loc.getNamespace(), AssetScanner::newNamespaceRoot), loc);
        }
        // a namespace made in the editor has no files yet but still has to show
        for(String namespace : pack.namespaces()) scannedFolders.computeIfAbsent(namespace, AssetScanner::newNamespaceRoot);
        for (ResourceLocation loc : pack.folders()) {
            AssetFolderNode curFolder = scannedFolders.computeIfAbsent(loc.getNamespace(), AssetScanner::newNamespaceRoot);
            for(String part : loc.getPath().split("/")) curFolder = curFolder.subfolders.computeIfAbsent(part, folderName -> new AssetFolderNode());
        }
        Map<String, AssetFolderNode> sorted = new LinkedHashMap<>();
        //System.out.println("scan " + sorted);
        for(String namespace : new TreeSet<>(scannedFolders.keySet())){
            sorted.put(namespace, scannedFolders.get(namespace));
        }

        LOGGER.info("[AssetScanner] Scan complete: {} namespace(s) with scannable assets",
                sorted.size());
        return sorted;
    }

    private static Map<String, Map<ResourceLocation, ?>> rawScanResults() {
        // double checked
        if (rawCacheValid){
            synchronized (rawCacheLock) {
                if(rawCacheValid) return rawResultsByRoot;
            }
        }
        synchronized (rawCacheLock){
            if (rawCacheValid) return rawResultsByRoot;

            ResourceManager packResources = Minecraft.getInstance().getResourceManager();
            List<CompletableFuture<Map.Entry<String, Map<ResourceLocation, ?>>>> futures =
                    new ArrayList<>(ALL_SCAN_ROOTS.length);

            for (String root : ALL_SCAN_ROOTS) {
                futures.add(CompletableFuture.supplyAsync(() -> {
                    try {
                        Map<ResourceLocation, ?> found=packResources.listResources(root, loc -> {
                            String path = loc.getPath();
                            //System.out.println("rawScanResults path [" + path + "]");
                            if(root.equals(TEXTURES_ROOT) && AssetTypes.image(path)) {
                                return path.startsWith(UNIVERSE_TEXTURES_PREFIX);
                            }
                            return isModelOrShardPath(path);
                        });
                        return Map.entry(root, found);
                    } catch (Exception failure) {
                        //failure.printStackTrace();
                        LOGGER.warn("[AssetScanner] Failed scanning '{}': {}", root, failure.getMessage());
                        // one bad root shuold not sink the whole scan
                        return Map.entry(root, Collections.<ResourceLocation, Object>emptyMap());
                    }
                }, SCAN_POOL));
            }
            rawResultsByRoot.clear();
            for(CompletableFuture<Map.Entry<String, Map<ResourceLocation, ?>>> pendingScan : futures) {
                Map.Entry<String, Map<ResourceLocation, ?>> entry = pendingScan.join();
                rawResultsByRoot.put(entry.getKey(), entry.getValue());
            }

            rawCacheValid = true;
            return rawResultsByRoot;
        }
    }

    private static AssetFolderNode newNamespaceRoot(String namespace) {
        AssetFolderNode root = new AssetFolderNode();
        root.namespaceId = namespace;
        return root;
    }

    private static boolean isModelOrShardPath(String path) {
        return AssetTypes.shard(path) || AssetTypes.model(path);
    }

    private static final String SHARD_STORAGE_PREFIX = "soul/buffers/shards/";

    private static void addLeaf(AssetFolderNode root, ResourceLocation loc) {
        String fullPath = loc.getPath();
        String[] parts = fullPath.split("/");

        AssetFolderNode curFolder = root;
        for (int partIndex = 0; partIndex < parts.length - 1; partIndex++) {
            curFolder.subfolders.putIfAbsent(parts[partIndex], new AssetFolderNode());
            curFolder = curFolder.subfolders.get(parts[partIndex]);
        }

        String fileName=parts[parts.length - 1];
        // System.out.println(fileName);
        String displayName = stripKnownExtension(fileName);
        AssetTreeModel.AssetKind kind;
        String resourcePath;
        if(AssetTypes.image(fileName)) {
            kind = AssetTreeModel.AssetKind.IMAGE;
            resourcePath = fullPath;
        } else if(AssetTypes.shard(fileName)) {
            kind = AssetTreeModel.AssetKind.SHARD;
            resourcePath = shardStorageKey(fullPath);
        } else{
            kind = AssetTreeModel.AssetKind.MODEL;
            resourcePath = fullPath;
        }
        curFolder.leaves.add(new AssetLeaf(displayName, resourcePath, loc.getNamespace(), kind, fullPath));
    }

    private static String shardStorageKey(String fullPath) {
        String key = fullPath;
        if (key.startsWith(SHARD_STORAGE_PREFIX)) key = key.substring(SHARD_STORAGE_PREFIX.length());
        if (key.endsWith(SHARD_SUFFIX)) key = key.substring(0, key.length() - SHARD_SUFFIX.length());
        return key;
    }

    private static String stripKnownExtension(String fileName) {
        String ext = AssetTypes.extension(fileName);
        return ext == null ? fileName : fileName.substring(0, fileName.length() - ext.length());
    }

    public static Comparator<String> nameComparator(){
        return String.CASE_INSENSITIVE_ORDER;
    }
}
