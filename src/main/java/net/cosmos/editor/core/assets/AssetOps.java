package net.cosmos.editor.core.assets;

import net.cosmos.editor.core.io.EditorAssetPack;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

public class AssetOps {
    private AssetOps() {}

    public static boolean taken(String namespace, String path){
        ResourceLocation resourceId = ResourceLocation.tryParse(namespace + ":" + path);
        if (resourceId == null) return true;
        return EditorAssetPack.get().owns(namespace, path) || Minecraft.getInstance().getResourceManager().getResource(resourceId).isPresent();
    }

    public static String unique(String namespace, String dir, String base, String ext) {
        String name = base + "_copy";
        int copyNumber = 2;
        while (taken(namespace, dir + name + ext)) name = base + "_copy_" + copyNumber++;
        return dir + name + ext;
    }

    public static void copyFile(String fromNamespace, String from, String toNamespace, String to) throws IOException {
        ResourceLocation target = ResourceLocation.tryParse(toNamespace + ":" + to);
        if (target == null) throw new IOException(toNamespace + ":" + to + " is not a valid resource location");
        EditorAssetPack pack = EditorAssetPack.get();
        pack.write(target, read(fromNamespace, from));
        if (!AssetTypes.image(from)) return;
        ResourceLocation meta = ResourceLocation.tryParse(fromNamespace + ":" + from + ".mcmeta");
        ResourceLocation metaTgt = ResourceLocation.tryParse(toNamespace + ":" + to + ".mcmeta");
        if(meta == null || metaTgt == null) return;
        Optional<Resource> sidecar = Minecraft.getInstance().getResourceManager().getResource(meta);
        if (sidecar.isEmpty()) return;
        try (InputStream in = sidecar.get().open()){
            pack.write(metaTgt, in.readAllBytes());
        }
    }

    private static byte[] read(String namespace, String path) throws IOException {
        ResourceManager manager = Minecraft.getInstance().getResourceManager();
        ResourceLocation resourceId = ResourceLocation.tryParse(namespace + ":" + path);
        Optional<Resource> found=resourceId == null ? Optional.empty() : manager.getResource(resourceId);
        if (found.isEmpty()) throw new IOException(namespace + ":" + path + " is not loaded");
        try (InputStream in = found.get().open()){
            return in.readAllBytes();
        }
    }
}
