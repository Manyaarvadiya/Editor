package net.cosmos.editor.core.client.tree;

import net.cosmos.editor.core.client.theme.CosmosColors;

public final class RowFlash {
    private static final long GLOW_MS = 1800L;

    private FadingMarks copied = new FadingMarks(GLOW_MS);
    private final FadingMarks cut = new FadingMarks(GLOW_MS);
    private final FadingMarks pasted = new FadingMarks(GLOW_MS);
    private final FadingMarks refused = new FadingMarks(420L);

    public void copied(String rowKey){
        copied.mark(rowKey);
        cut.unmark(rowKey);
    }

    public void cut(String rowKey) {
        cut.mark(rowKey);
        copied.unmark(rowKey);
    }

    // a cut row that got pasted is not "cut" anymore, the yellow should not stick around
    public void uncut(String rowKey){
        cut.unmark(rowKey);
    }

    public void pasted(String rowKey) {
        pasted.mark(rowKey);
    }

    public void refused(String rowKey) {
        if (rowKey != null) refused.mark(rowKey);
    }

    public int fill(String rowKey, boolean selected, boolean hovered) {
        // copied beats cut beats pasted, only then the normal fill
        float glow = copied.strength(rowKey);
        if (glow > 0f) return CosmosColors.u32(0.2f, 0.8f, 0.2f, glow * 0.40f);
        glow = cut.strength(rowKey);
        if (glow > 0f) return CosmosColors.u32(0.9f, 0.8f, 0.1f, glow * 0.40f);
        glow = pasted.strength(rowKey);
        if (glow > 0f) return CosmosColors.u32(0.35f, 0.55f, 0.95f, glow * 0.40f);
        return TreeWidgets.rowFill(selected, hovered);
    }

    public float[] shake(String rowKey) {
        float t = refused.fractionElapsed(rowKey);
        if (t < 0f) return null;
        float decay = 1f - t;
        return new float[]{(float) Math.sin(t*Math.PI * 8f) * 4f * decay, 0.32f*decay};
    }

    // forgot this for a week and the maps just kept growing
    public void sweep() {
        copied.sweep();
        cut.sweep();
        pasted.sweep();
        refused.sweep();
    }
}
