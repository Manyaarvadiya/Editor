package net.cosmos.editor.core.io;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.cosmos.editor.EditorMod;
import net.cosmos.editor.mixins.MinecraftServerAccessor;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.border.BorderChangeListener;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.WorldData;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.LevelEvent;

import java.util.List;
import java.util.Map;

public class LiveWorld {
    private LiveWorld() {}

    private static final ChunkProgressListener QUIET = new ChunkProgressListener() {
        public void updateSpawnPos(ChunkPos chunkPos){}
        public void onStatusChange(ChunkPos chunkPos, ChunkStatus status){}
        public void start() {}
        public void stop() {}
    };

    public static boolean create(MinecraftServer server, String space, String name, boolean inSpace){
        return create(server, space, name, WorldFiles.dimension(space, name, inSpace));
    }

    public static boolean create(MinecraftServer server, String space, String name, JsonElement dimension) {
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(space, name));
        Map<ResourceKey<Level>, ServerLevel> levels = server.forgeGetWorldMap();
        if(levels.containsKey(key)) return false;

        RegistryOps<JsonElement> ops=RegistryOps.create(JsonOps.INSTANCE, server.registryAccess());
        LevelStem stem = LevelStem.CODEC.parse(ops, dimension).getOrThrow(false, msg -> EditorMod.LOGGER.error(msg));

        ServerLevel overworld = server.overworld();
        WorldData worldData = server.getWorldData();
        DerivedLevelData derivedLevelData = new DerivedLevelData(worldData, worldData.overworldData());
        ServerLevel liveServerLevel = new ServerLevel(server, Util.backgroundExecutor(), ((MinecraftServerAccessor) server).editor$storage(), derivedLevelData, key, stem, QUIET,
                worldData.isDebugWorld(), BiomeManager.obfuscateSeed(worldData.worldGenOptions().seed()), List.of(), false, overworld.getRandomSequences());
        overworld.getWorldBorder().addListener(new BorderChangeListener.DelegateBorderChangeListener(liveServerLevel.getWorldBorder()));
        levels.put(key, liveServerLevel);
        MinecraftForge.EVENT_BUS.post(new LevelEvent.Load(liveServerLevel));
        server.markWorldsDirty();
        return true;
    }
}
