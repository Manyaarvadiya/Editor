package net.cosmos.editor.core.client.panel;

import net.distant.cosmos.api.universe.data.Body;
import imgui.ImGui;
import imgui.flag.ImGuiWindowFlags;
import net.cosmos.editor.core.workspace.UniverseCloner;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.Defaults;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.object.Star;
import org.joml.Vector3f;
import net.cosmos.editor.core.client.widget.PanelStyle;
import java.util.Arrays;

public class StarEditorPanel extends BodyPanel<Star> {
    private static final float VALUE_COL_X = 150f;

    private static final float[] DEFAULT_SUN = { Defaults.STAR_SUN_COLOR.x, Defaults.STAR_SUN_COLOR.y, Defaults.STAR_SUN_COLOR.z };
    private static final float[] DEFAULT_INNER = { Defaults.STAR_INNER_COLOR.x, Defaults.STAR_INNER_COLOR.y, Defaults.STAR_INNER_COLOR.z };
    private static final float[] DEFAULT_BLOOM = { Defaults.STAR_BLOOM_COLOR.x, Defaults.STAR_BLOOM_COLOR.y, Defaults.STAR_BLOOM_COLOR.z };

    public StarEditorPanel(UniverseWorkspace workspace) {
        super(VALUE_COL_X, Kind.STAR, workspace);
    }

    private Star.ColorMode snapshotColorMode;
    private float snapshotTempK;
    private Vector3f snapshotSunColor;
    private Vector3f snapshotInnerColor;
    private Vector3f snapshotBloomColor;
    private float snapshotLuminosity;

    public void close() {
        detach();
    }

    public void open(Star star, StarScape system) {
        attach(star, system);
        this.dragSensitivity = SENSITIVITY_DEFAULT;
        captureOriginal(star);
        jsonEditor.captureSnapshot(star);
    }

    private void captureOriginal(Star star) {
        resetSnapshot = UniverseCloner.body(star);
        snapshotColorMode = star.colorMode;
        snapshotTempK = star.temperatureK;
        snapshotSunColor = star.rim != null ? new Vector3f(star.rim) : null;
        snapshotInnerColor = star.core != null ? new Vector3f(star.core) : null;
        snapshotBloomColor = star.bloom != null ? new Vector3f(star.bloom) : null;
        snapshotLuminosity = star.luminosity;
        snapshotModel(star);
    }

    private void resetStarSection() {
        target.colorMode = snapshotColorMode;
        target.temperatureK = snapshotTempK;
        target.rim = snapshotSunColor != null ? new Vector3f(snapshotSunColor) : null;
        target.core=snapshotInnerColor != null ? new Vector3f(snapshotInnerColor) : null;
        target.bloom = snapshotBloomColor != null ? new Vector3f(snapshotBloomColor) : null;
        target.luminosity = snapshotLuminosity;
        fireApplied();
    }

    public void render(){
        Arrays.fill(sectionBoxTop, BOX_NONE);
        if (target == null) return;

        float availH = ImGui.getContentRegionAvailY();
        //System.out.println("render availH " + availH);
        PanelStyle.pushChild(3f, 8f);
        int outerFlags=previewHovered
                ? ImGuiWindowFlags.NoScrollWithMouse
                : ImGuiWindowFlags.None;
        ImGui.beginChild("##StarEditorPanel", 0f, availH, true, outerFlags);
        ImGui.indent(5f);

        boolean wentBack = titleBar();


        if (!wentBack) {
            ImGui.dummy(0f, 2f);

            // same json takeover as the blackhole panel
            if(title.jsonOn()){
                jsonEditor.render(target, () -> {
                    fireApplied();
                });
                ImGui.endChild();
                PanelStyle.popChild();
                return;
            }

            // PRE = hand picked colours, otherwise they come from the temperature
            boolean isPre = (target.colorMode == Star.ColorMode.PRE);

            starSection(isPre);
            modelSection();
        }

        closeSectionBox();
        ImGui.endChild();
        ImGui.popStyleVar(3);
        ImGui.popStyleColor(6);
    }

    private void starSection(boolean isPre){
        if(sectionHeader("sec_star", "sun", "Star", this::resetStarSection)) {
            segmentRow("type", "Mode",
                    new String[]{ "temperature", "predefined" },
                    new String[]{ "TEMP", "PRE" },
                    isPre ? 1 : 0,
                    pickedIndex -> {
                        if(pickedIndex == 1) {
                            target.colors(
                                    target.rim != null ? target.rim : new Vector3f(DEFAULT_SUN[0], DEFAULT_SUN[1], DEFAULT_SUN[2]),
                                    target.core != null ? target.core : new Vector3f(DEFAULT_INNER[0], DEFAULT_INNER[1], DEFAULT_INNER[2]),
                                    target.bloom != null ? target.bloom : new Vector3f(DEFAULT_BLOOM[0], DEFAULT_BLOOM[1], DEFAULT_BLOOM[2]));
                        } else {
                            target.temperature(target.temperatureK > 0f ? target.temperatureK : Defaults.STAR_TEMPERATURE_K);
                        }
                        fireApplied();
                    });

            if (!isPre){
                float[] tempBuf = { target.temperatureK };
                sliderRow("temperature", "Temperature", tempBuf, 700f, 30000f, "%.0f K");
                if (tempBuf[0] != target.temperatureK) { target.temperatureK = tempBuf[0]; fireApplied(); }
            } else {
                ensurePreColors(target);
                float[] sunBuf = { target.rim.x, target.rim.y, target.rim.z };
                float[] innerBuf = { target.core.x, target.core.y, target.core.z };
                float[] bloomBuf = { target.bloom.x, target.bloom.y, target.bloom.z };
                colorRow("color", "Inner", innerBuf);
                colorRow("color", "Sun", sunBuf);
                colorRow("color", "Bloom", bloomBuf);
                if(changed(sunBuf, target.rim)) { target.rim.set(sunBuf[0], sunBuf[1], sunBuf[2]); fireApplied(); }
                if(changed(innerBuf, target.core)) { target.core.set(innerBuf[0], innerBuf[1], innerBuf[2]); fireApplied(); }
                if (changed(bloomBuf, target.bloom)) { target.bloom.set(bloomBuf[0], bloomBuf[1], bloomBuf[2]); fireApplied(); }
            }

            float[] lumBuf = { target.luminosity };
            sliderRow("luminosity", "Luminosity", lumBuf, 0f, 1.45f, "%.2f");
            if(lumBuf[0] != target.luminosity) { target.luminosity = lumBuf[0]; fireApplied(); }

            parentRow();
        }
    }

    private void modelSection(){
        if(sectionHeader("sec_model", "model", "Model", this::resetModelSection)) {
            modelPreview(target, sourceSystem);

            float[] sensBuf = { dragSensitivity };
            sliderRow("sensitivity", "Sensitivity", sensBuf, SENSITIVITY_MIN, SENSITIVITY_MAX, "%.2f");
            if(sensBuf[0] != dragSensitivity){ dragSensitivity = sensBuf[0]; }

            vecRow("position", "Position", target.model.position, POSITION_BASE_SPEED);
            vecRow("rotation", "Rotation", target.model.rotation, ROTATION_BASE_SPEED);
            float[] scaleBuf = { target.model.scale };
            dragRow("scale", "Scale", scaleBuf, SCALE_BASE_SPEED, 0.001f, 1_000_000f, "%.3f");
            if (scaleBuf[0] != target.model.scale) { target.model.scale = scaleBuf[0]; fireApplied(); }
        } else{
            previewHovered = false;
        }
    }

    private void ensurePreColors(Star star){
        if (star.rim == null) star.rim = new Vector3f(DEFAULT_SUN[0], DEFAULT_SUN[1], DEFAULT_SUN[2]);
        if(star.core == null) star.core = new Vector3f(DEFAULT_INNER[0], DEFAULT_INNER[1], DEFAULT_INNER[2]);
        if (star.bloom == null) star.bloom=new Vector3f(DEFAULT_BLOOM[0], DEFAULT_BLOOM[1], DEFAULT_BLOOM[2]);
    }

    private Body resetSnapshot;
}
