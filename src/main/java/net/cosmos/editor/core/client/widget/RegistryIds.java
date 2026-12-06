package net.cosmos.editor.core.client.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;


public class RegistryIds {


    private static List<String> biomeIds = Collections.emptyList();
    private static Registry<Biome> biomeSource;
    private static List<String> dimensionIds = Collections.emptyList();
    private static ClientPacketListener dimensionSource;
    private static int dimensionCount = -1;

    private RegistryIds() {}

    public static List<String> biomes() {
        ClientLevel clientLevel = Minecraft.getInstance().level;
        if(clientLevel == null) return Collections.emptyList();

        Registry<Biome> registry = clientLevel.registryAccess().registryOrThrow(Registries.BIOME);
        if (registry == biomeSource) return biomeIds;
        List<String> registryIds = new ArrayList<>();
        for(ResourceLocation location : registry.keySet()) registryIds.add(location.toString());
        Collections.sort(registryIds);
        biomeSource = registry;
        biomeIds = registryIds;
        return registryIds;
    }

    public static List<String> dimensions() {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if(connection == null) return Collections.emptyList();
        if(connection.levels() == null) return dimensionIds;
        if(connection == dimensionSource && connection.levels().size() == dimensionCount) return dimensionIds;

        List<String> levelIds = new ArrayList<>();
        for (ResourceKey<Level> levelKey : connection.levels()) {
            levelIds.add(levelKey.location().toString());
        }
        Collections.sort(levelIds);

        dimensionSource = connection;
        dimensionCount = connection.levels().size();
        dimensionIds = levelIds;
        return levelIds;
    }

    public static void forget() {
        biomeSource = null;
        biomeIds = Collections.emptyList();
        dimensionSource = null;
        dimensionCount = -1;
        dimensionIds = Collections.emptyList();
    }
}
