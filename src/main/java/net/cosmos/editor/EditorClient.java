package net.cosmos.editor;

import net.cosmos.editor.core.client.shell.CosmosTab;
import net.cosmos.editor.core.client.shell.EditorReloader;
import net.distant.cosmos.api.universe.render.CosmosEngine;
import net.cosmos.editor.core.io.EditorAssetPack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.soul.shade.api.events.imgui.ImGuiRenderEvent;
import net.cosmos.editor.core.generator.gl.GeneratorGl;

@Mod.EventBusSubscriber(bus=Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class EditorClient {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event){
        // todo preload mabye races the first reload
        // true = also in production (shade itself stays dev only), 10 = after shade in the tab strip
        ImGuiRenderEvent.subscribe(CosmosTab.getInstance()::render, true, 10);
        CosmosEngine.register(new EditorReloader());
        event.enqueueWork(() -> {
            try {
                GeneratorGl.preload();
            // preload is only a warmup, never let it kill client setup
            } catch (Throwable err){
                EditorMod.LOGGER.warn("generator shader preload failed", err);
            }
        });
    }

    @SubscribeEvent
    public static void onPackFinders(AddPackFindersEvent event){
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        Pack.Info packInfo = new Pack.Info(Component.literal("Textures imported by the cosmos editor"), 15, FeatureFlagSet.of());
        event.addRepositorySource(out -> out.accept(Pack.create(EditorAssetPack.ID, Component.literal("Cosmos editor assets"), true,
                requestedPackId -> EditorAssetPack.get(), packInfo, PackType.CLIENT_RESOURCES, Pack.Position.TOP, false, PackSource.BUILT_IN)));
    }
}
