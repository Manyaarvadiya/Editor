package net.cosmos.editor.core.io;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

public final class EditorWorldStore {
    public static final String ID = "cosmos_editor_worlds";

    private static Path cachedRoot;
    private static boolean cachedAny;

    private EditorWorldStore(){}

    public static Path root(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().resolve(ID);
    }

    public static Path root() {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        return server == null ? null : root(server);
    }

    public static boolean any() {
        Path root = root();
        if(root == null) return false;
        if(!root.equals(cachedRoot)) {
            cachedRoot = root;
            cachedAny = !files(root).isEmpty();
        }
        return cachedAny;
    }

    public static Map<String, byte[]> files() {
        Path root = root();
        return root == null ? new LinkedHashMap<>() : files(root);
    }

    public static Map<String, byte[]> files(Path root) {
        Map<String, byte[]> out = new LinkedHashMap<>();
        Path dataFolder=root.resolve("data");
        if (!Files.isDirectory(dataFolder)) return out;
        try (Stream<Path> walk = Files.walk(dataFolder)) {
            for (Path file : walk.filter(Files::isRegularFile).sorted().toList()){
                out.put(root.relativize(file).toString().replace('\\', '/'), Files.readAllBytes(file));
            }
        } catch (IOException ignored){}
        return out;
    }

    public static void write(Path root, Map<String, byte[]> files) throws IOException {
        for (Map.Entry<String, byte[]> fileEntry : files.entrySet()) {
            Path file = root.resolve(fileEntry.getKey());
            Files.createDirectories(file.getParent());
            Files.write(file, fileEntry.getValue());
        }
        if (root.equals(cachedRoot)) cachedAny = true;
    }
}
