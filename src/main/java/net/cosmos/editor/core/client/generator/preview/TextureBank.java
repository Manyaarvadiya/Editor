package net.cosmos.editor.core.client.generator.preview;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.cosmos.editor.EditorMod;
import net.cosmos.editor.core.assets.AssetScanner;
import net.cosmos.editor.core.assets.AssetTypes;
import net.cosmos.editor.core.generator.compile.CompileResult;
import net.cosmos.editor.core.generator.gl.GeneratorRun;
import net.cosmos.editor.core.generator.gl.GeneratorGl;
import net.cosmos.editor.core.generator.graph.Graph;
import net.cosmos.editor.core.generator.graph.PinType;
import net.cosmos.editor.core.generator.io.GeneratorFiles;
import net.cosmos.editor.core.generator.io.GeneratorPaths;
import net.cosmos.editor.core.io.EditorAssetPack;
import net.minecraft.resources.ResourceLocation;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

public class TextureBank {
    // private static final long SETTLE_NANOS = 100_000_000L;
    // private static final long SETTLE_NANOS = 1_000_000_000L;
    private static final long SETTLE_NANOS = 350_000_000L;
    private static final long SLOW_TICK_NANOS = 6_000_000L;
    // after an edit the first run is a low res preview (a fraction of the pixels), the full res run only starts
    // once nothing changed for this long, or right away when an export needs it
    private static final long REFINE_NANOS = 900_000_000L;
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(workerTask -> {
        Thread writerThread = new Thread(workerTask, "cosmos-generator-preview-writer");
        writerThread.setDaemon(true);
        // png encoding is big cpu work, it must never fight the game threads for a core
        writerThread.setPriority(Thread.MIN_PRIORITY);
        return writerThread;
    });
    private AtomicInteger exporting = new AtomicInteger();
    private volatile String exportFailure;

    public static class Entry {
        String slot;
        GeneratorRun run;
        String glsl;
        PinType type;
        int size;
        boolean started;
        boolean delivered;
        // false while only the quick low res preview of the current graph exists
        boolean refined = true;
        // set when the next run is the full res refine of an already shown preview
        boolean refineNext;
        String error;
        volatile String file;
        volatile boolean writing;
        // set once the bank dropped this entry, a read that finishes later must not write anything
        volatile boolean dropped;
        List<String> replacedPaths = new CopyOnWriteArrayList<>();

        Entry(String slot) {
            this.slot = slot;
        }
        public String slot(){ return slot; }

        public String error(){ return error; }

        public boolean ready() { return file != null; }

        public float progress() { return run == null ? 0f : run.progress(); }

        public boolean working() { return run != null && run.working(); }
        public int texture() { return run == null || !delivered || error != null ? 0 : run.texture(); }

        public int width(){ return run == null ? 0 : run.width(); }

        public int height() { return run == null ? 0 : run.height(); }
    }

    private String owner;
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private int seenRevision = -1;
    private long changedAt;
    private int stamp;
    // never reset, not even on release. every finished preview gets a file name nobody used before, the
    // texture cache is keyed by path and would otherwise hand back the image of an earlier session
    private int previewSerial;
    private boolean requested;
    private boolean autoStart;
    private boolean wantAll;
    private String shape = "sphere";

    public TextureBank(String owner) {
        this.owner = owner;
    }

    public List<Entry> entries() {
        return new ArrayList<>(entries.values());
    }

    public int stamp(){ return stamp; }

    public void request() {
        requested = true;
        changedAt = System.nanoTime() - SETTLE_NANOS;
    }

    public void wantAll(boolean all){
        wantAll = all;
    }

    public void shape(String nextShape) {
        shape = nextShape;
    }

    private boolean wanted(String slot, List<String> slots) {
        return true;
    }

    public void autoStart() {
        autoStart = true;
    }

    public void invalidate() {
        requested = false;
    }

    public boolean upToDate(Graph graph) {
        if (!requested || entries.isEmpty()) return false;
        int netW = graph.face * 4;
        for (Entry bankEntry : entries.values()) {
            if(bankEntry.working() || bankEntry.writing || !bankEntry.started || !bankEntry.delivered || !bankEntry.refined || bankEntry.error != null || bankEntry.file == null || bankEntry.size != netW) return false;
        }
        return true;
    }

    public List<String> exportable(){
        List<String> out = new ArrayList<>();
        for (String slot : new String[] { "albedo", "albedo_sphere", "night", "emissive", "normal", "flow", "flow_sphere", "specular" }) {
            Entry slotEntry = entries.get(slot);
            if (slotEntry == null || slotEntry.run == null || !slotEntry.delivered || !slotEntry.refined || slotEntry.error != null || slotEntry.run.working() || slotEntry.run.error() != null) continue;
            out.add(slot);
        }
        return out;
    }

    // true while exports are still being read back / encoded / written in the background
    public boolean exporting() { return exporting.get() > 0; }

    public int exportsInFlight() { return exporting.get(); }

    // the first export failure since the last call, null if everything went fine
    public String takeExportFailure() {
        String failure = exportFailure;
        exportFailure = null;
        return failure;
    }

    // reads and encodes on the generator thread, doing it on the render thread hitched every slot
    public void exportOne(String folder, String slot) throws IOException {
        Entry entry = entries.get(slot);
        if (entry == null || entry.run == null) return;
        int width = entry.run.width();
        int height = entry.run.height();
        Path dir = GeneratorPaths.output(folder);
        ResourceLocation textureId = ResourceLocation.tryParse(space() + ":" + AssetTypes.home(".png")+folder + "/" + slot + ".png");
        exporting.incrementAndGet();
        entry.run.readAsync(pixels -> WRITER.execute(() -> {
            try {
                if (pixels == null) throw new IOException("could not read the generated texture");
                byte[] png = GeneratorFiles.pngBytes(width, height, pixels, false);
                Files.createDirectories(dir);
                Files.write(dir.resolve(slot + ".png"), png);
                if (textureId != null) EditorAssetPack.get().write(textureId, png);
            } catch (IOException | RuntimeException writeFailure) {
                exportFailure = slot + ": " + writeFailure.getMessage();
                EditorMod.LOGGER.error("generator export failed", writeFailure);
            } finally {
                GeneratorRun.recycle(pixels);
                exporting.decrementAndGet();
            }
        }));
    }

    public void exportDone(){
        AssetScanner.invalidateRawCache();
    }

    // cosmos only if the pack alredy knows it, otherwise files land in editor
    private static String space() {
        return EditorAssetPack.get().knew("cosmos") ? "cosmos" : "editor";
    }

    public String path(String slot) {
        Entry entry = entries.get(slot);
        if (entry == null || !entry.ready()) return null;
        return space() + ":" + AssetTypes.home(".png") + entry.file;
    }

    public boolean busy(){
        for (Entry entry : entries.values()) {
            if (entry.working() || entry.writing) return true;
        }
        return false;
    }

    public void tick(Graph graph, CompileResult built, int revision){
        long tickStart = System.nanoTime();
        try {
            tickInner(graph, built, revision);
        } finally {
            // whole render thread cost of this call, anything over ~6ms is a visible hitch
            long tookNs = System.nanoTime() - tickStart;
            if (tookNs > SLOW_TICK_NANOS) EditorMod.LOGGER.info("generator texture bank tick took {} ms on the render thread", tookNs / 1_000_000L);
        }
    }

    private void tickInner(Graph graph, CompileResult built, int revision){
        GeneratorGl.tick();
        long now = System.nanoTime();
        if (revision != seenRevision) {
            seenRevision = revision;
            changedAt = now;
            requested = false;
        }
        if (autoStart) {
            autoStart = false;
            requested = true;
            changedAt = now - SETTLE_NANOS;
        }

        int netW = graph.face * 4;
        int netH = graph.face * 2;
        //System.out.printf("tickInner netH %s%n", netH);
        //System.out.println("netH " + netH);

        List<String> all = new ArrayList<>();
        for (CompileResult.Shader shader : built.shaders()) {
            if (!shader.glsl().isEmpty()) all.add(GeneratorFiles.slot(shader.title()));
        }
        List<CompileResult.Shader> usable = new ArrayList<>();
        for (CompileResult.Shader shader : built.shaders()) {
            if(!shader.glsl().isEmpty() && wanted(GeneratorFiles.slot(shader.title()), all)) usable.add(shader);
        }
        List<String> live = new ArrayList<>();
        for (CompileResult.Shader shader : usable) live.add(GeneratorFiles.slot(shader.title()));
        for (String slot : new ArrayList<>(entries.keySet())) {
            if(live.contains(slot)) continue;
            drop(entries.remove(slot));
            stamp++;
        }

        boolean glWork = false;
        boolean justSettled = requested && now - changedAt >= SETTLE_NANOS;
        for (CompileResult.Shader shader : usable) {
            Entry bankEntry = entries.get(GeneratorFiles.slot(shader.title()));
            if (bankEntry == null
                    || (bankEntry.run != null && bankEntry.started && !bankEntry.delivered && !bankEntry.run.working())
                    || (justSettled && stale(bankEntry, shader, netW))
                    || needsRefine(bankEntry, shader, netW, now)){
                glWork = true;
                break;
            }
        }
        if(!glWork) return;

        // nothing in here touches gl on the render thread (target, close and run all go through the
        // generator thread), so no SoulGLStateRecorder record/restore around it, that was
        // dozens of glGet calls per start
        try {
            Entry running = null;
            for(CompileResult.Shader shader : usable) {
                Entry entry = entries.computeIfAbsent(GeneratorFiles.slot(shader.title()), Entry::new);
                if (entry.run != null && entry.run.working()) running = entry;
                finishIfDone(entry);
            }
            boolean settled = requested && now - changedAt >= SETTLE_NANOS;
            for(CompileResult.Shader shader : usable) {
                Entry entry = entries.get(GeneratorFiles.slot(shader.title()));
                boolean refine = needsRefine(entry, shader, netW, now);
                if(!stale(entry, shader, netW) && !refine) continue;
                if (!settled) break;
                if (running != null && running != entry && running.run.working()) {
                    if(!stale(running, find(usable, running.slot), netW)) continue;
                    running.run.abort();
                    running = null;
                }
                if (running != null && running != entry) continue;
                entry.refineNext = refine;
                start(entry, shader, netW, netH);
                running = entry;
            }
        } catch(Exception | LinkageError e) {
            EditorMod.LOGGER.error("generator texture bank failed", e);
        }
    }


    private static CompileResult.Shader find(List<CompileResult.Shader> usable, String slot) {
        for (CompileResult.Shader shader : usable) {
            if(GeneratorFiles.slot(shader.title()).equals(slot)) return shader;
        }
        return null;
    }

    // the preview of this entry is current but only low res, and it is time to draw the real one
    private boolean needsRefine(Entry bankEntry, CompileResult.Shader shader, int netW, long now) {
        if (bankEntry == null || shader == null || bankEntry.refined || !requested) return false;
        if (bankEntry.run == null || !bankEntry.started || !bankEntry.delivered || bankEntry.writing || bankEntry.error != null || bankEntry.run.working()) return false;
        if (bankEntry.size != netW || bankEntry.type != shader.type() || !shader.glsl().equals(bankEntry.glsl)) return false;
        return wantAll || now - changedAt >= REFINE_NANOS;
    }

    private boolean stale(Entry entry, CompileResult.Shader shader, int netW) {
        if (entry == null || shader == null) return false;
        if (entry.run != null && entry.run.working()) {
            return entry.size != netW || entry.type != shader.type() || !shader.glsl().equals(entry.glsl);
        }
        if(entry.error != null && shader.glsl().equals(entry.glsl) && entry.size == netW) return false;
        return entry.run == null || !entry.started || entry.size != netW || entry.type != shader.type() || !shader.glsl().equals(entry.glsl);
    }

    private void start(Entry entry, CompileResult.Shader shader, int netW, int netH) {
        if (entry.run != null && entry.run.width() != netW) {
            entry.run.close();
            entry.run = null;
        }
        if (entry.run == null) entry.run = new GeneratorRun(netW, netH);
        entry.glsl = shader.glsl();
        entry.type = shader.type();
        entry.size = netW;
        entry.delivered = false;
        entry.started=true;
        // cube plans get the quick low res pass first (sphere plans have no coarse pass), unless an export wants everything
        int face = netH / 2;
        boolean sphere = shader.plan() != null && shader.plan().sphere;
        entry.run.setPreviewDiv(!wantAll && !sphere && !entry.refineNext ? (face >= 1024 ? 8 : face >= 512 ? 4 : 1) : 1);
        entry.refined = entry.run.previewDiv() == 1;
        entry.refineNext = false;
        entry.error=entry.run.build(shader.plan(), shader.type());
        if (entry.error == null) entry.run.begin();
        if(entry.error == null && entry.run.error() != null) entry.error = entry.run.error();
    }

    private void finishIfDone(Entry entry) {
        if(entry.run == null || !entry.started || entry.delivered || entry.run.working()) return;
        if(entry.run.error() != null) {
            entry.error = entry.run.error();
            entry.delivered = true;
            return;
        }
        if(entry.error != null){
            entry.delivered = true;
            return;
        }

        int width = entry.run.width();
        int height = entry.run.height();
        String rel = "generator/" + owner + "/" + entry.slot + "_" + (++previewSerial) + ".png";
        ResourceLocation textureId = ResourceLocation.tryParse(space() + ":" + AssetTypes.home(".png") + rel);
        String previous = entry.file;
        entry.delivered = true;
        entry.writing = true;
        entry.run.readAsync(pixels -> WRITER.execute(() -> {
            try {
                if (entry.dropped) return;
                if (pixels == null) throw new IOException("could not read the generated texture");
                if (textureId == null) throw new IOException("bad preview path " + rel);
                EditorAssetPack.get().write(textureId, GeneratorFiles.pngBytes(width, height, pixels, true));
                if(previous != null) entry.replacedPaths.add(previous);
                entry.file=rel;
                stamp++;
            } catch (IOException | RuntimeException err) {
                entry.error = "preview write failed: " + err.getMessage();
            } finally {
                GeneratorRun.recycle(pixels);
                entry.writing = false;
            }
        }));
    }

    public Entry entry(String slot) {
        return entries.get(slot);
    }

    public boolean export(String graphName) throws IOException {
        String folder = GeneratorFiles.fileName(graphName);
        Path dir = GeneratorPaths.output(folder);
        EditorAssetPack pack = EditorAssetPack.get();
        String space = space();
        boolean all = true;
        boolean any = false;
        for (Entry entry : entries.values()){
            if (!PlanetPreview.isSlot(entry.slot)) continue;
            if (entry.run == null || !entry.delivered || entry.error != null || entry.run.working() || entry.run.error() != null) {
                all = false;
                continue;
            }
            byte[] png = GeneratorFiles.pngBytes(entry.run.width(), entry.run.height(), entry.run.read());
            Files.createDirectories(dir);
            Files.write(dir.resolve(entry.slot + ".png"), png);
            ResourceLocation textureId = ResourceLocation.tryParse(space + ":" + AssetTypes.home(".png") + folder + "/" + entry.slot + ".png");
            if (textureId != null) pack.write(textureId, png);
            any = true;
        }
        if (any) AssetScanner.invalidateRawCache();
        return all && any;
    }

    private void drop(Entry entry){
        if(entry == null) return;
        entry.dropped = true;
        if (entry.run != null) {
            try {
                entry.run.close();
            } catch(Exception | LinkageError e){
                EditorMod.LOGGER.error("generator texture release failed", e);
            }
            entry.run = null;
        }
        List<String> gone = new ArrayList<>(entry.replacedPaths);
        if (entry.file != null) gone.add(entry.file);
        for(String file : gone) {
            try {
                EditorAssetPack.get().delete(space(), AssetTypes.home(".png") + file);
            } catch (IOException ignored) {
            }
        }
    }

    public void release() {
        for (Entry entry : entries.values()) drop(entry);
        entries.clear();
        requested = false;
        autoStart = false;
        wantAll = false;
        stamp++;
    }
}
