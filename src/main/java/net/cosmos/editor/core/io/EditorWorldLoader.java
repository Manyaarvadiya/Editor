package net.cosmos.editor.core.io;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.cosmos.editor.EditorMod;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

@Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class EditorWorldLoader {
    private EditorWorldLoader(){}

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        Path dataFolder = EditorWorldStore.root(server).resolve("data");
        if (!Files.isDirectory(dataFolder)) return;
        try (Stream<Path> spaces = Files.list(dataFolder)) {
            for(Path space : spaces.filter(Files::isDirectory).toList()) load(server, space);
        } catch(IOException err){
            EditorMod.LOGGER.error("world files could not be listed", err);
        }
    }


    private static void load(MinecraftServer server, Path space) throws IOException {
        Path dims = space.resolve("dimension");
        if(!Files.isDirectory(dims)) return;
        List<Path> files;
        try (Stream<Path> dimensionFiles = Files.list(dims)) {
            files = dimensionFiles.filter(jsonFile -> jsonFile.getFileName().toString().endsWith(".json")).toList();
        }
        for(Path file : files) {
            String name = file.getFileName().toString();
            name = name.substring(0, name.length() - 5);
            try {
                JsonElement json = JsonParser.parseString(Files.readString(file));
                LiveWorld.create(server, space.getFileName().toString(), name, json);
            } catch (Exception failure){
                EditorMod.LOGGER.error("world " + space.getFileName() + ":" + name + " failed to load", failure);
            }
        }
    }
}
