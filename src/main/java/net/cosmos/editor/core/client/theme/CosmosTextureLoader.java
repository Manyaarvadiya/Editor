package net.cosmos.editor.core.client.theme;

import static org.lwjgl.system.MemoryStack.stackPush;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.locks.ReentrantReadWriteLock;

import net.soul.shade.ShadeMod;
import org.apache.logging.log4j.Logger;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.stb.STBImage;
import org.lwjgl.stb.STBImageResize;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.lwjgl.system.MemoryUtil;

public final class CosmosTextureLoader {
    private static final Logger LOGGER = ShadeMod.LOGGER;

    public static class TexSize {
        public final int width;
        public final int height;
        public int byteSize;
        public TexSize(int width, int height, int byteSize) {
            this.width = width;
            this.height = height;
            this.byteSize = byteSize;
        }
    }

    private static final String NAMESPACE = "editor";
    private static final String BASE_PATH = "textures/gui/editor/";

    public static final String[] ALL_ICONS = {
            "add", "altitude", "apply", "atmosphere", "aurora", "biome",
            "blackhole", "bloom", "circle", "class", "classic", "cloud",
            "color", "copy", "copy_path", "count", "cube", "cull",
            "cut", "delete", "density", "dimension", "distance", "editor",
            "export", "fade", "folder", "galaxy", "gas", "generate",
            "gradient", "height", "id", "image", "import", "json",
            "lamda", "light", "luminosity", "meteor", "minimise", "model",
            "moon", "morph", "normal", "null", "object", "orbit",
            "paste", "planet", "planet_blank", "position", "predefined", "quasar",
            "remove", "rename", "reset", "restore", "ring", "rings",
            "rotation", "scale", "scatter", "search", "seed", "select",
            "sensitivity", "shard", "shooting_star", "size", "sky", "skybox",
            "speed", "sphere", "spin", "starscape", "sun", "temperature",
            "texture", "tornado", "twist", "type", "uv", "view",
            "weather", "wind", "wireframe", "zip"
    };

    private static final Map<String, String> ICON_PATH = new HashMap<>();

    private static String iconRel(String name) {
        return ICON_PATH.getOrDefault(name, name);
    }

    private static volatile int FALLBACK_TEX_ID=-1;
    private static final String FALLBACK_KEY = "__fallback__";

    private static final Map<String, Integer> ICON_CACHE = new HashMap<>();
    private static final List<Integer> ALL_TEX_IDS = new ArrayList<>();

    private static final Map<Integer, TexSize> TEX_SIZES=new HashMap<>();
    private static final ReentrantReadWriteLock LOCK = new ReentrantReadWriteLock();

    private static volatile boolean preloaded = false;

    private static final int CELL = 48;
    private static final int COLS = 10;
    private static final float[] FULL_UV = { 0f, 0f, 1f, 1f };
    private static final Map<String, float[]> ICON_UV = new HashMap<>();
    private static final Map<String, String> ALIASES = Map.of(
            "cloud_density", "density",
            "cloud_morph", "morph",
            "cloud_size", "size",
            "clouds", "cloud",
            "objects", "object",
            "plus", "add",
            "star", "sun",
            "tick", "apply",
            "universe", "galaxy",
            "upload", "import");
    private static int atlasTex = -1;
    private static boolean atlasFailed = false;

    private CosmosTextureLoader(){}

    // fallback texture, a missing icon shuold not crash the gui
    // white 1x1 so a missing icon draws a white square and not a crash
    private static void ensureFallbackCreated() {
        if(FALLBACK_TEX_ID != -1) return;
        // checked again inside the lock, two threads can get here at once
        LOCK.writeLock().lock();
        try {
            if (FALLBACK_TEX_ID != -1) return;

            int tex=GL32C.glGenTextures();
            GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, tex);
            GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MIN_FILTER, GL32C.GL_NEAREST);
            GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MAG_FILTER, GL32C.GL_NEAREST);
            GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_WRAP_S, GL32C.GL_CLAMP_TO_EDGE);
            GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_WRAP_T, GL32C.GL_CLAMP_TO_EDGE);
            ByteBuffer snowPixel = ByteBuffer.allocateDirect(4);
            snowPixel.put((byte) 255).put((byte) 255).put((byte) 255).put((byte) 255);
            snowPixel.flip();
            GL32C.glTexImage2D(GL32C.GL_TEXTURE_2D, 0, GL32C.GL_RGBA8, 1, 1, 0,
                    GL32C.GL_RGBA, GL32C.GL_UNSIGNED_BYTE, snowPixel);
            GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, 0);

            FALLBACK_TEX_ID=tex;
            ALL_TEX_IDS.add(FALLBACK_TEX_ID);
            ICON_CACHE.put(FALLBACK_KEY, FALLBACK_TEX_ID);
            LOGGER.debug("[CosmosTextureLoader] Fallback white texture created (id={})", FALLBACK_TEX_ID);
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    public static void preloadAll() {
        if (preloaded) return;
        preloaded = true;

        ensureFallbackCreated();
        ensureAtlas();
    }

    public static int loadIcon(String name, String logTag) {
        ensureAtlas();
        return ICON_UV.containsKey(name) ? atlasTex : FALLBACK_TEX_ID;
    }

    public static int getIcon(String name){
        return loadIcon(name, "CosmosTextureLoader");
    }

    public static float[] uv(String name) {
        ensureAtlas();
        float[] uv = ICON_UV.get(name);
        return uv != null ? uv : FULL_UV;
    }

    private static void ensureAtlas() {
        if (atlasTex != -1 || atlasFailed) return;
        ensureFallbackCreated();
        LOCK.writeLock().lock();
        try {
            if (atlasTex != -1 || atlasFailed) return;
            buildAtlas();
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    // every icon goes into one atlas, uv() hands out the rects
    private static void buildAtlas(){
        Set<String> names = new LinkedHashSet<>(List.of(ALL_ICONS));
        // System.out.println("buildAtlas names: " + names.size());
        // hardcoded names + aliases first, then the resource scan adds every png it finds
        names.addAll(ALIASES.keySet());
        Minecraft.getInstance().getResourceManager()
                .listResources(BASE_PATH.substring(0, BASE_PATH.length() - 1), location -> location.getNamespace().equals(NAMESPACE) && location.getPath().endsWith(".png"))
                .keySet().forEach(pngLocation -> {
                    String texPath=pngLocation.getPath();
                    String rel = texPath.substring(BASE_PATH.length(), texPath.length() - 4);
                    String icon = rel.substring(rel.lastIndexOf('/') + 1);
                    ICON_PATH.put(icon, rel);
                    names.add(icon);
                });
        // names without a real png in the resource stack get dropped here
        List<String> packed = new ArrayList<>();
        for(String name : names) {
            ResourceLocation loc = new ResourceLocation(NAMESPACE, BASE_PATH + iconRel(name) + ".png");
            if (!Minecraft.getInstance().getResourceManager().getResourceStack(loc).isEmpty()) packed.add(name);
        }

        int rows = (packed.size() + COLS - 1) / COLS;
        int atlasW = COLS * CELL;
        int atlasH = rows * CELL;
        ByteBuffer atlas = MemoryUtil.memCalloc(atlasW * atlasH * 4);
        Map<String, float[]> uvs = new HashMap<>();
        try {
            for (int iconIndex = 0; iconIndex < packed.size(); iconIndex++) {
                String name = packed.get(iconIndex);
                int atlasColumn = iconIndex % COLS;
                int atlasRow = iconIndex / COLS;
                if(!blit(atlas, atlasW, name, atlasColumn * CELL, atlasRow*CELL)) continue;
                float padU = 0.5f / atlasW;
                float padV = 0.5f / atlasH;
                uvs.put(name, new float[] {
                        atlasColumn * CELL / (float) atlasW + padU, atlasRow * CELL / (float) atlasH + padV,
                        (atlasColumn+1) * CELL / (float) atlasW - padU, (atlasRow + 1) * CELL / (float) atlasH-padV });
            }

            for (String name : names){
                if(uvs.containsKey(name)) continue;
                float[] alias = uvs.get(ALIASES.get(name));
                if(alias != null) uvs.put(name, alias);
                else LOGGER.warn("[CosmosTextureLoader] No icon art for '{}'", name);
            }


            GL32C.glGetError();
            int[] saved = beginUpload();
            int tex = GL32C.glGenTextures();
            GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, tex);
            GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MIN_FILTER, GL32C.GL_NEAREST);
            GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MAG_FILTER, GL32C.GL_NEAREST);
            GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_WRAP_S, GL32C.GL_CLAMP_TO_EDGE);
            GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_WRAP_T, GL32C.GL_CLAMP_TO_EDGE);
            GL32C.glTexImage2D(GL32C.GL_TEXTURE_2D, 0, GL32C.GL_RGBA8, atlasW, atlasH, 0,
                    GL32C.GL_RGBA, GL32C.GL_UNSIGNED_BYTE, atlas);
            int glErr = GL32C.glGetError();
            endUpload(saved);
            if(glErr != GL32C.GL_NO_ERROR) {
                LOGGER.warn("[CosmosTextureLoader] GL error 0x{} uploading the icon atlas", Integer.toHexString(glErr));
                GL32C.glDeleteTextures(tex);
                atlasFailed=true;
                return;
            }
            atlasTex = tex;
            ALL_TEX_IDS.add(tex);
            TEX_SIZES.put(tex, new TexSize(atlasW, atlasH, 0));
            ICON_UV.putAll(uvs);
            LOGGER.info("[CosmosTextureLoader] Icon atlas {}x{} with {} icons (id={})", atlasW, atlasH, packed.size(), tex);
        } finally {
            MemoryUtil.memFree(atlas);
        }
    }

    private static boolean blit(ByteBuffer atlas, int atlasW, String name, int atlasX, int atlasY){
        ResourceLocation loc = new ResourceLocation(NAMESPACE, BASE_PATH + iconRel(name) + ".png");
        List<Resource> resourceStack =
                Minecraft.getInstance().getResourceManager().getResourceStack(loc);
        if(resourceStack.isEmpty()) return false;

        try (InputStream in = resourceStack.get(0).open(); var stack = stackPush()){
            byte[] fileBytes = in.readAllBytes();
            ByteBuffer buf = ByteBuffer.allocateDirect(fileBytes.length);
            buf.put(fileBytes);
            buf.flip();
            IntBuffer wBuf = stack.mallocInt(1);
            IntBuffer hBuf = stack.mallocInt(1);
            IntBuffer comp = stack.mallocInt(1);
            ByteBuffer decoded = STBImage.stbi_load_from_memory(buf, wBuf, hBuf, comp, 4);
            if (decoded == null){
                LOGGER.warn("[CosmosTextureLoader] STBImage failed to decode '{}': {}", name, STBImage.stbi_failure_reason());
                return false;
            }

            ByteBuffer cell = decoded;
            ByteBuffer resized = null;
            try {
                if (wBuf.get(0) != CELL || hBuf.get(0) != CELL) {
                    resized = MemoryUtil.memAlloc(CELL*CELL * 4);
                    STBImageResize.stbir_resize_uint8(decoded, wBuf.get(0), hBuf.get(0), 0, resized, CELL, CELL, 0, 4);
                    cell = resized;
                }
                for(int pixelRow = 0; pixelRow < CELL; pixelRow++) {
                    for (int pixelColumn = 0; pixelColumn < CELL; pixelColumn++){
                        int src = (pixelRow * CELL + pixelColumn) * 4;
                        int dst = ((atlasY + pixelRow) * atlasW+atlasX + pixelColumn) * 4;
                        atlas.put(dst, (byte) 0xFF);
                        atlas.put(dst + 1, (byte) 0xFF);
                        atlas.put(dst + 2, (byte) 0xFF);
                        atlas.put(dst + 3, cell.get(src + 3));
                    }
                }
                return true;
            } finally {
                STBImage.stbi_image_free(decoded);
                if(resized != null) MemoryUtil.memFree(resized);
            }
        } catch (Exception ex) {
            LOGGER.warn("[CosmosTextureLoader] Failed to load icon '{}': {}", name, ex.getMessage());
            return false;
        }
    }

    public static TexSize getTexSize(int texId){
        LOCK.readLock().lock();
        try {
            return TEX_SIZES.get(texId);
        } finally {
            LOCK.readLock().unlock();
        }
    }

    public static int loadTexture(String namespace, String path, String logTag){
        return loadTexture(namespace, path, logTag, true);
    }

    // anything bigger is just wasted vram for a viewer this small

    public static int loadPreviewTexture(String namespace, String path, String logTag) {
        return loadTexture(namespace, path, logTag, false, 2048);
    }

    public static void releaseTexture(String namespace, String path, boolean preserveColor) {
        String cacheKey = namespace + ":" + path+(preserveColor ? ":rgb" : "");

        LOCK.writeLock().lock();
        try {
            Integer texId = ICON_CACHE.get(cacheKey);
            if(texId == null || texId == FALLBACK_TEX_ID) return;
            ICON_CACHE.remove(cacheKey);
            TEX_SIZES.remove(texId);
            ALL_TEX_IDS.remove((Integer) texId);
            GL32C.glDeleteTextures(texId);
            LOGGER.debug("[CosmosTextureLoader] Released texture '{}' (id={})", path, texId);
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    private static int loadTexture(String namespace, String path, String logTag, boolean forceWhiteRgb){
        return loadTexture(namespace, path, logTag, forceWhiteRgb, -1);
    }

    private static int loadTexture(String namespace, String path, String logTag, boolean forceWhiteRgb, int maxEdge) {
        ensureFallbackCreated();

        String cacheKey = namespace + ":" + path + (forceWhiteRgb ? "" : ":rgb");


        LOCK.readLock().lock();
        try {
            Integer cached = ICON_CACHE.get(cacheKey);
            if (cached != null) return cached;
        } finally {
            LOCK.readLock().unlock();
        }

        LOCK.writeLock().lock();
        try {
            Integer dupe = ICON_CACHE.get(cacheKey);
            if(dupe != null) return dupe;


            int texId = tryLoadTexture(namespace, path, logTag, forceWhiteRgb, maxEdge);
            //System.out.printf("loadTexture texId %s%n", texId);
            if (texId != -1){
                ICON_CACHE.put(cacheKey, texId);
                ALL_TEX_IDS.add(texId);
                return texId;
            } else{
                LOGGER.warn("[{}] Using fallback white texture for '{}'", logTag, path);
                ICON_CACHE.put(cacheKey, FALLBACK_TEX_ID);
                return FALLBACK_TEX_ID;
            }
        } finally {
            LOCK.writeLock().unlock();
        }
    }


    private static int tryLoadTexture(String namespace, String path, String logTag, boolean forceWhiteRgb, int maxEdge){
        ResourceLocation loc = new ResourceLocation(namespace, path);

        List<Resource> resourceStack =
                Minecraft.getInstance().getResourceManager().getResourceStack(loc);
        if (resourceStack.isEmpty()) {
            LOGGER.warn("[{}] Resource not found: {}", logTag, loc);
            return -1;
        }
        Resource winner = resourceStack.get(0);
        LOGGER.debug("[{}] Loading '{}' from pack '{}' ({} pack(s) provide it)",
                logTag, loc, winner.sourcePackId(), resourceStack.size());

        try (InputStream in = winner.open()) {
            byte[] fileBytes = in.readAllBytes();
            int fileSize = fileBytes.length;
            ByteBuffer buf = ByteBuffer.allocateDirect(fileBytes.length);
            buf.put(fileBytes);
            buf.flip();

            try (var stack=stackPush()) {
                IntBuffer wBuf = stack.mallocInt(1);
                IntBuffer hBuf = stack.mallocInt(1);
                IntBuffer comp = stack.mallocInt(1);
                ByteBuffer decoded = STBImage.stbi_load_from_memory(buf, wBuf, hBuf, comp, 4);
                if (decoded == null) {
                    LOGGER.warn("[{}] STBImage failed to decode '{}': {}",
                            logTag, path, STBImage.stbi_failure_reason());
                    return -1;
                }
                ByteBuffer image;
                int uploadW, uploadH;
                boolean squished = false;
                try {
                    int decodedW = wBuf.get(0);
                    int decodedH = hBuf.get(0);
                    //System.out.printf("tryLoadTexture decodedH %s%n", decodedH);

                    if(decodedW <= 0 || decodedH <= 0) {
                        LOGGER.warn("[{}] Decoded '{}' with invalid dimensions {}x{}, skipping",
                                logTag, path, decodedW, decodedH);
                        return -1;
                    }

                    if (forceWhiteRgb) forceRgbWhite(decoded, decodedW, decodedH);

                    image = decoded;
                    uploadW = decodedW;
                    uploadH = decodedH;
                    if(maxEdge > 0 && (decodedW > maxEdge || decodedH > maxEdge)) {
                        float scale = Math.min(maxEdge / (float) decodedW, maxEdge / (float) decodedH);
                        int targetW = Math.max(1, Math.round(decodedW * scale));
                        int targetH = Math.max(1, Math.round(decodedH * scale));

                        ByteBuffer resized = MemoryUtil.memAlloc(targetW * targetH * 4);
                        STBImageResize.stbir_resize_uint8(
                                decoded, decodedW, decodedH, 0,
                                resized, targetW, targetH, 0,
                                4);
                        image = resized;
                        uploadW = targetW;
                        uploadH = targetH;
                        squished = true;

                        LOGGER.debug("[{}] Downsampled preview '{}' {}x{} -> {}x{}",
                                logTag, path, decodedW, decodedH, targetW, targetH);
                    }

                    GL32C.glGetError();

                    int[] saved = beginUpload();
                    int texId=GL32C.glGenTextures();
                    GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, texId);
                    GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MIN_FILTER, GL32C.GL_NEAREST);
                    GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MAG_FILTER, GL32C.GL_NEAREST);
                    GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_WRAP_S, GL32C.GL_CLAMP_TO_EDGE);
                    GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_WRAP_T, GL32C.GL_CLAMP_TO_EDGE);
                    GL32C.glTexImage2D(GL32C.GL_TEXTURE_2D, 0, GL32C.GL_RGBA8,
                            uploadW, uploadH, 0,
                            GL32C.GL_RGBA, GL32C.GL_UNSIGNED_BYTE, image);

                    int glErr = GL32C.glGetError();
                    endUpload(saved);
                    if(squished) MemoryUtil.memFree(image);

                    if (glErr != GL32C.GL_NO_ERROR){
                        LOGGER.warn("[{}] GL error 0x{} uploading '{}' ({}x{}), discarding texture",
                                logTag, Integer.toHexString(glErr), path, uploadW, uploadH);
                        GL32C.glDeleteTextures(texId);
                        return -1;
                    }

                    TEX_SIZES.put(texId, new TexSize(uploadW, uploadH, fileSize));
                    LOGGER.debug("[{}] Loaded texture '{}' (id={})", logTag, path, texId);
                    return texId;
                } finally {
                    STBImage.stbi_image_free(decoded);
                }
            }
        } catch(Exception failure) {
            // failure.printStackTrace();
            LOGGER.warn("[{}] Failed to load texture '{}': {}", logTag, path, failure.getMessage());
            return -1;
        }
    }


    // remember the gl bindings + unpack state, endUpload puts them back so imgui never notices
    private static int[] beginUpload() {
        int[] saved = {
                GL32C.glGetInteger(GL32C.GL_TEXTURE_BINDING_2D),
                GL32C.glGetInteger(GL32C.GL_PIXEL_UNPACK_BUFFER_BINDING),
                GL32C.glGetInteger(GL32C.GL_UNPACK_ROW_LENGTH),
                GL32C.glGetInteger(GL32C.GL_UNPACK_SKIP_PIXELS),
                GL32C.glGetInteger(GL32C.GL_UNPACK_SKIP_ROWS),
                GL32C.glGetInteger(GL32C.GL_UNPACK_ALIGNMENT)
        };
        GL32C.glBindBuffer(GL32C.GL_PIXEL_UNPACK_BUFFER, 0);
        GL32C.glPixelStorei(GL32C.GL_UNPACK_ROW_LENGTH, 0);
        GL32C.glPixelStorei(GL32C.GL_UNPACK_SKIP_PIXELS, 0);
        GL32C.glPixelStorei(GL32C.GL_UNPACK_SKIP_ROWS, 0);
        GL32C.glPixelStorei(GL32C.GL_UNPACK_ALIGNMENT, 4);
        return saved;
    }

    private static void endUpload(int[] saved) {
        GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, saved[0]);
        GL32C.glBindBuffer(GL32C.GL_PIXEL_UNPACK_BUFFER, saved[1]);
        GL32C.glPixelStorei(GL32C.GL_UNPACK_ROW_LENGTH, saved[2]);
        GL32C.glPixelStorei(GL32C.GL_UNPACK_SKIP_PIXELS, saved[3]);
        GL32C.glPixelStorei(GL32C.GL_UNPACK_SKIP_ROWS, saved[4]);
        GL32C.glPixelStorei(GL32C.GL_UNPACK_ALIGNMENT, saved[5]);
    }

    // alpha stays, only rgb goes white
    private static void forceRgbWhite(ByteBuffer rgba, int width, int height){
        int pixelCount=width * height;
        // System.out.println("pixelCount: " + pixelCount);
        for(int i = 0; i < pixelCount; i++) {
            int base = i * 4;
            rgba.put(base, (byte) 0xFF);
            rgba.put(base + 1, (byte) 0xFF);
            rgba.put(base + 2, (byte) 0xFF);
        }
    }

    public static void freeAll() {
        LOCK.writeLock().lock();
        try {
            if(ALL_TEX_IDS.isEmpty()) return;
            for (int textureId : ALL_TEX_IDS){
                if(textureId != -1 && textureId != 0) {
                    GL32C.glDeleteTextures(textureId);
                }
            }
            int freedCount = ALL_TEX_IDS.size();
            //System.out.printf("freeAll freedCount %s%n", freedCount);
            ALL_TEX_IDS.clear();
            ICON_CACHE.clear();
            TEX_SIZES.clear();
            ICON_UV.clear();
            atlasTex = -1;
            atlasFailed = false;
            FALLBACK_TEX_ID = -1;
            preloaded = false;
            LOGGER.info("[CosmosTextureLoader] All GUI textures freed ({} entries).", freedCount);
        } finally {
            LOCK.writeLock().unlock();
        }
    }
}
