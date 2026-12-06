package net.cosmos.editor;

import net.cosmos.editor.core.client.shell.CosmosTab;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.FORGE, value=Dist.CLIENT)
public class EditorWorldSwitchListener {
    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        // CosmosTab.getInstance().close();
        // reload in here did nothing on servers
        CosmosTab.getInstance().worldChanged();
    }

    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        CosmosTab.getInstance().worldChanged();
    }
}
