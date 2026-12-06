package net.cosmos.editor;

import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.LogManager;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.MinecraftForge;

@Mod("editor")
public class EditorMod {
	public static final Logger LOGGER = LogManager.getLogger(EditorMod.class);

	public static final String MODID = "editor";

	public EditorMod(){
		MinecraftForge.EVENT_BUS.register(this);
	}
}
