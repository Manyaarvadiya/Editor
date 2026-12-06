package net.cosmos.editor.core.assets;

import net.cosmos.editor.EditorMod;
import net.cosmos.editor.core.io.EditorAssetPack;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public class TextureImporter {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G'};

    private Runnable done;
    private Consumer<String> failed;
    private final AtomicReference<String> picked = new AtomicReference<>();

    private volatile boolean busy;
    private volatile String problem;
    private volatile String last=System.getProperty("user.home") + File.separator;
    private String space;
    private String folder;

    public TextureImporter(Runnable done, Consumer<String> failed){
        this.done = done;
        this.failed = failed;
    }


    public void start(String space, String folder){
        if(busy) return;
        busy = true;
        this.space = space;
        this.folder = folder;
        // the native dialog blocks, tick() picks the answer up on the render thread
        Thread thread = new Thread(this::ask, "cosmos-import");
        thread.setDaemon(true);
        thread.start();
    }

    public void tick() {
        String files = picked.getAndSet(null);
        if(files == null) return;
        busy = false;
        String bad=problem;
        problem = null;
        if (bad != null) failed.accept(bad);
        boolean added = false;
        String[] importedPaths = files.split("\\|");
        for (int pathIndex = 0; pathIndex < importedPaths.length; pathIndex++) {
            if (importedPaths[pathIndex].isBlank()) continue;
            Path file = Path.of(importedPaths[pathIndex]);
            if (pathIndex == 0 && file.getParent() != null) last = file.getParent() + File.separator;
            added |= add(file);
        }
        if (added) done.run();
    }

    // the dialog blocks, so this only runs on its own thread
    private void ask(){
        String chosenFiles = "";
        try (MemoryStack stack = MemoryStack.stackPush()) {
            String[] patterns = AssetTypes.patterns();
            PointerBuffer filter = stack.mallocPointer(patterns.length);
            for (String pattern : patterns) filter.put(stack.UTF8(pattern));
            filter.flip();
            String file = TinyFileDialogs.tinyfd_openFileDialog("Import assets", last, filter, "Images, models and shards", true);
            if (file != null) chosenFiles = file;
        } catch(Throwable e){
            EditorMod.LOGGER.error("file dialog failed", e);
            problem = "the file dialog is not available here";
        }
        picked.set(chosenFiles);
    }


    private static String nameOf(Path source, String ext) {
        String name = source.getFileName().toString().toLowerCase(Locale.ROOT);
        name = name.substring(0, name.length() - ext.length()).replaceAll("[^a-z0-9_.-]+", "_");
        return (name.isEmpty() ? "asset" : name) + ext;
    }

    private boolean add(Path source){
        try {
            String ext = AssetTypes.extension(source.getFileName().toString());
            if (ext == null) throw new IllegalStateException("unsupported file type");
            byte[] bytes = Files.readAllBytes(source);
            if(bytes.length == 0) throw new IllegalStateException("empty file");
            if (ext.equals(".png") && (bytes.length < 8 || !Arrays.equals(Arrays.copyOf(bytes, 4), PNG))) throw new IllegalStateException("not a png");
            String dir = folder == null ? AssetTypes.home(ext) : folder;
            //System.out.println("add dir [" + dir + "]");
            ResourceLocation resourceId = ResourceLocation.tryParse(space + ":" + dir + nameOf(source, ext));
            if (resourceId == null) throw new IllegalStateException("not a valid resource location");
            EditorAssetPack pack=EditorAssetPack.get();
            // never shadow something the game already loads
            if (Minecraft.getInstance().getResourceManager().getResource(resourceId).isPresent()) throw new IllegalStateException(resourceId + " already exists");
            pack.write(resourceId, bytes);
            return true;
        } catch(Exception ex) {
            EditorMod.LOGGER.error("texture import failed", ex);
            failed.accept(source.getFileName() + ": " + (ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName()));
            return false;
        }
    }
}
