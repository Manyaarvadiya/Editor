package net.cosmos.editor.core.client.theme;

public final class CosmosColors {
    private CosmosColors() {}


    public static final float BG_R = 0x0D / 255f;
    public static final float BG_G = 0x0E / 255f;
    public static final float BG_B = 0x11 / 255f;

    public static final float PANEL_R = 0x17 / 255f;
    public static final float PANEL_G = 0x19 / 255f;
    public static final float PANEL_B = 0x1E / 255f;

    public static final float ACCENT_R = 0x2C / 255f;
    public static final float ACCENT_G = 0x30 / 255f;
    public static final float ACCENT_B = 0x37 / 255f;


    public static final float TEXT_R = 0xE6 / 255f;
    public static final float TEXT_G = 0xE8 / 255f;
    public static final float TEXT_B = 0xEC / 255f;

    public static final float SECONDARY_R = 0x9A / 255f;
    public static final float SECONDARY_G = 0x9F / 255f;
    public static final float SECONDARY_B = 0xA8 / 255f;

    public static final float MUTED_R = 0x65 / 255f;
    public static final float MUTED_G = 0x6A / 255f;
    public static final float MUTED_B = 0x73 / 255f;

    public static final float DULL_BLUE_STEEL_R = 0xB4 / 255f;
    public static final float DULL_BLUE_STEEL_G = 0xB8 / 255f;
    public static final float DULL_BLUE_STEEL_B = 0xC0 / 255f;


    public static final float DULL_PURPLE_R = 0x7B / 255f;
    public static final float DULL_PURPLE_G = 0x6B / 255f;
    public static final float DULL_PURPLE_B = 0xB0 / 255f;

    public static int u32(float red, float green, float blue, float alpha){
        return imgui.ImGui.getColorU32(red, green, blue, alpha);
    }

    public static int bg(float alpha) { return u32(BG_R, BG_G, BG_B, alpha); }
    public static int panel(float alpha) { return u32(PANEL_R, PANEL_G, PANEL_B, alpha); }
    public static int accent(float alpha) { return u32(ACCENT_R, ACCENT_G, ACCENT_B, alpha); }
    public static int text(float alpha) { return u32(TEXT_R, TEXT_G, TEXT_B, alpha); }
    public static int secondary(float alpha) { return u32(SECONDARY_R, SECONDARY_G, SECONDARY_B, alpha); }
    public static int muted(float alpha) { return u32(MUTED_R, MUTED_G, MUTED_B, alpha); }
    public static int dullBlueSteel(float alpha){ return u32(DULL_BLUE_STEEL_R, DULL_BLUE_STEEL_G, DULL_BLUE_STEEL_B, alpha); }
    public static int dullPurple(float alpha) { return u32(DULL_PURPLE_R, DULL_PURPLE_G, DULL_PURPLE_B, alpha); }

    // imgui wants abgr so red lands in the low byte, the name is a lie
    public static int argb(float red, float green, float blue, float alpha){
        int redByte = Math.round(red*255f) & 0xFF;
        int greenByte = Math.round(green * 255f) & 0xFF;
        int blueByte = Math.round(blue*255f) & 0xFF;
        int alphaByte = Math.round(alpha * 255f) & 0xFF;
        return (alphaByte << 24) | (blueByte << 16) | (greenByte << 8) | redByte;
    }
}
