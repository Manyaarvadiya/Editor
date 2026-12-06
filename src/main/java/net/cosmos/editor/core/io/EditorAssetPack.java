package net.cosmos.editor.core.io;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraftforge.fml.loading.FMLPaths;


import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.cosmos.editor.core.generator.io.GeneratorPaths;

public class EditorAssetPack implements PackResources {
    public static final String ID = "cosmos_editor_assets";
    public static final String PREVIEW_PREFIX = "textures/generator_preview/";

    private static final EditorAssetPack INSTANCE = new EditorAssetPack();

    private final Path root = FMLPaths.GAMEDIR.get().resolve(ID);
    private volatile Set<String> seen = Set.of();


    public static EditorAssetPack get() {
        return INSTANCE;
    }

    public boolean knew(String namespace) {
        return seen.contains(namespace);
    }

    public static boolean validNamespace(String namespace) {
        // tryParse on a dummy path reuses the vanilla namespace rules
        return namespace != null && !namespace.isEmpty() && ResourceLocation.tryParse(namespace + ":x") != null;
    }

    public void makeNamespace(String namespace) throws IOException {
        Files.createDirectories(root.resolve("assets").resolve(namespace));
    }

    public List<String> namespaces() {
        List<String> dude = new ArrayList<>();
        //System.out.println("namespaces " + dude);
        Path assets = root.resolve("assets");
        if(!Files.isDirectory(assets)) return dude;
        try (Stream<Path> assetFiles=Files.list(assets)) {
            assetFiles.filter(Files::isDirectory).forEach(folder -> dude.add(folder.getFileName().toString()));
        } catch (IOException ignored) {}
        return dude;
    }

    public void write(ResourceLocation assetId, byte[] bytes) throws IOException {
        Path file = root.resolve("assets").resolve(assetId.getNamespace()).resolve(assetId.getPath());
        Files.createDirectories(file.getParent());
        Files.write(file, bytes);
    }

    public boolean owns(String namespace, String path) {
        return Files.isRegularFile(spot(namespace, path));
    }

    public boolean ownsFolder(String namespace, String path) {
        return !path.isEmpty() && Files.isDirectory(spot(namespace, path));
    }

    public void delete(String namespace, String path) throws IOException {
        Path file=spot(namespace, path);
        Files.deleteIfExists(file);
        // a texture can have an animaton mcmeta next to it
        Files.deleteIfExists(file.resolveSibling(file.getFileName() + ".mcmeta"));
    }

    public void makeFolder(String namespace, String path) throws IOException {
        Files.createDirectories(spot(namespace, path));
    }

    public void deleteFolder(String namespace, String path) throws IOException {
        if(path.isEmpty() || !Files.isDirectory(spot(namespace, path))) return;
        try (Stream<Path> walk = Files.walk(spot(namespace, path))) {
            for (Path doomedPath : walk.sorted(Comparator.reverseOrder()).toList()) Files.delete(doomedPath);
        }
    }

    public void move(String fromNamespace, String from, String toNamespace, String to) throws IOException {
        Path source = spot(fromNamespace, from);
        Path target = spot(toNamespace, to);
        Files.createDirectories(target.getParent());
        Files.move(source, target);
        Path meta = source.resolveSibling(source.getFileName() + ".mcmeta");
        if(Files.isRegularFile(meta)) Files.move(meta, target.resolveSibling(target.getFileName() + ".mcmeta"));
    }


    public void moveFolder(String fromNamespace, String from, String toNamespace, String to) throws IOException {
        Path target = spot(toNamespace, to);
        Files.createDirectories(target.getParent());
        Files.move(spot(fromNamespace, from), target);
    }

    public List<ResourceLocation> files() {
        return entries(true);
    }

    public List<ResourceLocation> folders(){
        return entries(false);
    }

    private Path spot(String namespace, String path) {
        return root.resolve("assets").resolve(namespace).resolve(path);
    }

    private List<ResourceLocation> entries(boolean files) {
        List<ResourceLocation> dude = new ArrayList<>();
        Path assets = root.resolve("assets");
        if(!Files.isDirectory(assets)) return dude;
        try (Stream<Path> walk = Files.walk(assets)){
            for(Path filePath : walk.toList()) {
                Path rel = assets.relativize(filePath);
                if(rel.getNameCount() < 2 || Files.isRegularFile(filePath) != files) continue;
                String path = rel.subpath(1, rel.getNameCount()).toString().replace('\\', '/');
                ResourceLocation resourceId = ResourceLocation.tryParse(rel.getName(0) + ":" + path);
                if(resourceId != null) dude.add(resourceId);
            }
        } catch (IOException ignored) {}
        return dude;
    }


    @Override
    // everything from here down is the PackResources interface, mc calls it not us
    public IoSupplier<InputStream> getRootResource(String... parts){
        Path file = root;
        for(String part : parts) file=file.resolve(part);
        return Files.isRegularFile(file) ? IoSupplier.create(file) : null;
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType type, ResourceLocation assetId){
        if (type != PackType.CLIENT_RESOURCES) return null;
        Path file = root.resolve("assets").resolve(assetId.getNamespace()).resolve(assetId.getPath());
        // generator previews live in the generator folder, not in the pack root
        if(assetId.getNamespace().equals("editor") && assetId.getPath().startsWith(PREVIEW_PREFIX)) {
            file = GeneratorPaths.preview().resolve(assetId.getPath().substring(PREVIEW_PREFIX.length()));
        }
        return Files.isRegularFile(file) ? IoSupplier.create(file) : null;
    }

    @Override
    public void listResources(PackType type, String namespace, String prefix, ResourceOutput dude){
        if(type != PackType.CLIENT_RESOURCES) return;
        Path base = root.resolve("assets").resolve(namespace);
        Path start = base.resolve(prefix);
        if(!Files.isDirectory(start)) return;
        try (Stream<Path> walk = Files.walk(start)) {
            for (Path file : walk.filter(Files::isRegularFile).toList()) {
                String rel = base.relativize(file).toString().replace('\\', '/');
                dude.accept(new ResourceLocation(namespace, rel), IoSupplier.create(file));
            }
        } catch (IOException ignored){}
    }


    @Override
    public Set<String> getNamespaces(PackType type) {
        if (type != PackType.CLIENT_RESOURCES) return Set.of();
        Set<String> dude = new HashSet<>();
        //System.out.println("dude " + dude.size());
        // allways listed so an empty pack can still take cosmos files
        dude.add("cosmos");
        Minecraft mc = Minecraft.getInstance();
        if(mc != null && mc.getResourceManager() != null) dude.addAll(mc.getResourceManager().getNamespaces());
        Path assets=root.resolve("assets");
        if(Files.isDirectory(assets)) {
            try (Stream<Path> assetFiles = Files.list(assets)){
                assetFiles.filter(Files::isDirectory).forEach(folder -> dude.add(folder.getFileName().toString()));
            } catch (IOException ignored) {}
        }
        // knew() reads this from other threads
        seen = Set.copyOf(dude);
        return dude;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getMetadataSection(MetadataSectionSerializer<T> serializer) {
        if (serializer == PackMetadataSection.TYPE) return (T) new PackMetadataSection(Component.literal("Cosmos editor assets"), 15);
        return null;
    }

    @Override
    public String packId() {
        return ID;
    }


    @Override
    public void close() {}
}
