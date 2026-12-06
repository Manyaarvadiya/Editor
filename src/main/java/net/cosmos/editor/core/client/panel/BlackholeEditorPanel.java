package net.cosmos.editor.core.client.panel;

import net.distant.cosmos.api.universe.data.Body;
import imgui.ImGui;
import imgui.flag.ImGuiWindowFlags;
import net.cosmos.editor.core.workspace.UniverseCloner;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.Defaults;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.object.BlackHole;
import org.joml.Vector3f;
import net.cosmos.editor.core.client.widget.PanelStyle;
import java.util.Arrays;

public class BlackholeEditorPanel extends BodyPanel<BlackHole> {
    private static final float VALUE_COL_X = 150f;

    private static final float[] DEFAULT_INNER = { Defaults.BLACKHOLE_INNER_COLOR.x, Defaults.BLACKHOLE_INNER_COLOR.y, Defaults.BLACKHOLE_INNER_COLOR.z };
    private static final float[] DEFAULT_MIDDLE = { Defaults.BLACKHOLE_MIDDLE_COLOR.x, Defaults.BLACKHOLE_MIDDLE_COLOR.y, Defaults.BLACKHOLE_MIDDLE_COLOR.z };
    private static final float[] DEFAULT_OUTER = { Defaults.BLACKHOLE_OUTER_COLOR.x, Defaults.BLACKHOLE_OUTER_COLOR.y, Defaults.BLACKHOLE_OUTER_COLOR.z };
    private static final float[] DEFAULT_BLOOM = { Defaults.BLACKHOLE_BLOOM_COLOR.x, Defaults.BLACKHOLE_BLOOM_COLOR.y, Defaults.BLACKHOLE_BLOOM_COLOR.z };

    private static final float ACC_SPEED_MIN = 0.001f;
    private static final float ACC_SPEED_MAX = 2.0f;

    public BlackholeEditorPanel(UniverseWorkspace workspace){
        super(VALUE_COL_X, Kind.BLACKHOLE, workspace);
    }

    // snapshot* = how the body looked when the panel opened, the section reset buttons copy these back
    private BlackHole.ColorMode snapshotColorMode;
    private float snapshotTempK;
    private Vector3f snapshotInnerColor;
    private Vector3f snapshotMiddleColor;
    private Vector3f snapshotOuterColor;
    private Vector3f snapshotBloomColor;
    private float snapshotAccSpeed;
    private float snapshotAccScale;
    private float snapshotAccTwist;
    private float snapshotBloomStr;

    public void open(BlackHole blackHole, StarScape system){
        attach(blackHole, system);
        this.dragSensitivity = SENSITIVITY_DEFAULT;
        captureOriginal(blackHole);
        jsonEditor.captureSnapshot(blackHole);
    }

    public void close(){
        detach();
    }

    private void captureOriginal(BlackHole blackHole) {
        resetSnapshot = UniverseCloner.body(blackHole);
        snapshotColorMode = blackHole.colorMode;
        snapshotTempK = blackHole.temperatureK;
        snapshotInnerColor = blackHole.accretionInnerColor != null ? new Vector3f(blackHole.accretionInnerColor) : null;
        snapshotMiddleColor = blackHole.accretionMiddleColor != null ? new Vector3f(blackHole.accretionMiddleColor) : null;
        snapshotOuterColor = blackHole.accretionOuterColor != null ? new Vector3f(blackHole.accretionOuterColor) : null;
        snapshotBloomColor = blackHole.bloomColor != null ? new Vector3f(blackHole.bloomColor) : null;
        snapshotAccSpeed = blackHole.accretionSpeed;
        snapshotAccScale = blackHole.accretionScale;
        snapshotAccTwist = blackHole.accretionTwist;
        snapshotBloomStr = blackHole.bloomStrength;
        snapshotModel(blackHole);
    }

    private void resetBlackholeSection() {
        target.colorMode = snapshotColorMode;
        target.temperatureK = snapshotTempK;
        target.accretionInnerColor = snapshotInnerColor != null ? new Vector3f(snapshotInnerColor) : null;
        target.accretionMiddleColor = snapshotMiddleColor != null ? new Vector3f(snapshotMiddleColor) : null;
        target.accretionOuterColor = snapshotOuterColor != null ? new Vector3f(snapshotOuterColor) : null;
        target.bloomColor = snapshotBloomColor != null ? new Vector3f(snapshotBloomColor) : null;
        fireApplied();
    }

    private void resetAccretionSection() {
        target.accretionSpeed = snapshotAccSpeed;
        target.accretionScale = snapshotAccScale;
        target.accretionTwist = snapshotAccTwist;
        target.bloomStrength = snapshotBloomStr;
        fireApplied();
    }

    public void render() {
        Arrays.fill(sectionBoxTop, BOX_NONE);
        if (target == null) return;

        float availH = ImGui.getContentRegionAvailY();
        //System.out.println("render availH " + availH);
        PanelStyle.pushChild(3f, 8f);

        int outerFlags = previewHovered
                ? ImGuiWindowFlags.NoScrollWithMouse
                : ImGuiWindowFlags.None;
        ImGui.beginChild("##BlackholeEditorPanel", 0f, availH, true, outerFlags);
        ImGui.indent(5f);
        boolean wentBack = titleBar();

        if(!wentBack) {
            ImGui.dummy(0f, 2f);
            // json view takes over the whole panel, so close the child and bail out
            if (title.jsonOn()) {
                jsonEditor.render(target, () -> {
                    fireApplied();
                });
                ImGui.endChild();
                PanelStyle.popChild();
                return;
            }

            boolean isPre = (target.colorMode == BlackHole.ColorMode.PRE);
            boolean isWarp = target.isWarpMode();

            blackholeSection(isPre, isWarp);

            accretionSection(isPre, isWarp);

            modelSection();
        }

        closeSectionBox();
        ImGui.endChild();
        ImGui.popStyleVar(3);
        ImGui.popStyleColor(6);
    }

    private void blackholeSection(boolean isPre, boolean isWarp){
        if (sectionHeader("sec_blackhole", "blackhole", "Blackhole", this::resetBlackholeSection)){
            segmentRow("type", "Mode",
                    new String[]{ "temperature", "predefined", "blackhole" },
                    new String[]{ "TEMP", "PRE", "WARP" },
                    target.colorMode.ordinal(),
                    pickedIndex -> {
                        boolean wasWarp = target.isWarpMode();
                        // System.out.println("blackholeSection wasWarp=" + wasWarp);
                        if(pickedIndex == 2){
                            target.warp();
                        }else if(pickedIndex == 1){
                            target.colors(
                                    target.accretionInnerColor != null ? target.accretionInnerColor : new Vector3f(DEFAULT_INNER[0], DEFAULT_INNER[1], DEFAULT_INNER[2]),
                                    target.accretionMiddleColor != null ? target.accretionMiddleColor : new Vector3f(DEFAULT_MIDDLE[0], DEFAULT_MIDDLE[1], DEFAULT_MIDDLE[2]),
                                    target.accretionOuterColor != null ? target.accretionOuterColor : new Vector3f(DEFAULT_OUTER[0], DEFAULT_OUTER[1], DEFAULT_OUTER[2]),
                                    target.bloomColor != null ? target.bloomColor : new Vector3f(DEFAULT_BLOOM[0], DEFAULT_BLOOM[1], DEFAULT_BLOOM[2]));
                        } else {
                            target.temperature(target.temperatureK > 0f ? target.temperatureK : 30000f);
                        }
                        // coming out of warp the accretion numbers go back to the defualts
                        if(wasWarp && pickedIndex != 2) {
                            target.accretionSpeed = Defaults.BLACKHOLE_ACCRETION_SPEED;
                            target.accretionScale = Defaults.BLACKHOLE_ACCRETION_SCALE;
                            target.accretionTwist = Defaults.BLACKHOLE_ACCRETION_TWIST;
                            target.bloomStrength = Defaults.BLACKHOLE_BLOOM_STRENGTH;
                        }
                        fireApplied();
                    });

            if (!isWarp && !isPre){
                float[] tempBuf = { target.temperatureK };
                sliderRow("temperature", "Temperature", tempBuf, 700f, 30000f, "%.0f K");
                if (tempBuf[0] != target.temperatureK){ target.temperatureK = tempBuf[0]; fireApplied(); }
            } else if(!isWarp) {
                ensurePreColors(target);
                float[] innerBuf = { target.accretionInnerColor.x, target.accretionInnerColor.y, target.accretionInnerColor.z };
                float[] middleBuf = { target.accretionMiddleColor.x, target.accretionMiddleColor.y, target.accretionMiddleColor.z };
                float[] outerBuf = { target.accretionOuterColor.x, target.accretionOuterColor.y, target.accretionOuterColor.z };
                colorRow("color", "Inner", innerBuf);
                colorRow("color", "Middle", middleBuf);
                colorRow("color", "Outer", outerBuf);
                if (changed(innerBuf, target.accretionInnerColor)){ target.accretionInnerColor.set(innerBuf[0], innerBuf[1], innerBuf[2]); fireApplied(); }
                if(changed(middleBuf, target.accretionMiddleColor)) { target.accretionMiddleColor.set(middleBuf[0], middleBuf[1], middleBuf[2]); fireApplied(); }
                if (changed(outerBuf, target.accretionOuterColor)) { target.accretionOuterColor.set(outerBuf[0], outerBuf[1], outerBuf[2]); fireApplied(); }
            }
            parentRow();
        }
    }

    private void accretionSection(boolean isPre, boolean isWarp) {
        if (!isWarp && sectionHeader("sec_accretion", "twist", "Accretion Disk", this::resetAccretionSection)){
            float[] speedBuf = { target.accretionSpeed };
            sliderRow("speed", "Speed", speedBuf, ACC_SPEED_MIN, ACC_SPEED_MAX, "%.4f");
            if(speedBuf[0] != target.accretionSpeed) { target.accretionSpeed = speedBuf[0]; fireApplied(); }

            float[] scaleBuf = { target.accretionScale };
            sliderRow("ring", "Scale", scaleBuf, 0.7f, 5.0f, "%.3f");
            if (scaleBuf[0] != target.accretionScale) { target.accretionScale = scaleBuf[0]; fireApplied(); }

            float[] twistBuf = { target.accretionTwist };
            sliderRow("spin", "Twist", twistBuf, 0.0f, 10.0f, "%.2f");
            if (twistBuf[0] != target.accretionTwist) { target.accretionTwist = twistBuf[0]; fireApplied(); }

            if(isPre) {
                ensurePreColors(target);
                float[] bloomColorBuf = { target.bloomColor.x, target.bloomColor.y, target.bloomColor.z };
                colorRow("color", "Bloom Color", bloomColorBuf);
                if (changed(bloomColorBuf, target.bloomColor)) { target.bloomColor.set(bloomColorBuf[0], bloomColorBuf[1], bloomColorBuf[2]); fireApplied(); }
            }

            float[] bloomStrBuf = { target.bloomStrength };
            sliderRow("bloom", "Bloom Strength", bloomStrBuf, 0.01f, 10.0f, "%.3f");
            if(bloomStrBuf[0] != target.bloomStrength) { target.bloomStrength = bloomStrBuf[0]; fireApplied(); }
        }
    }

    private void modelSection() {
        if (sectionHeader("sec_model", "model", "Model", this::resetModelSection)) {
            modelPreview(target, sourceSystem);
            float[] sensBuf = { dragSensitivity };
            sliderRow("sensitivity", "Sensitivity", sensBuf, SENSITIVITY_MIN, SENSITIVITY_MAX, "%.2f");
            if (sensBuf[0] != dragSensitivity){ dragSensitivity = sensBuf[0]; }

            vecRow("position", "Position", target.model.position, POSITION_BASE_SPEED);
            vecRow("rotation", "Rotation", target.model.rotation, ROTATION_BASE_SPEED);
            float[] scaleBuf = { target.model.scale };
            dragRow("scale", "Scale", scaleBuf, SCALE_BASE_SPEED, 0.001f, 1_000_000f, "%.3f");
            if(scaleBuf[0] != target.model.scale) { target.model.scale = scaleBuf[0]; fireApplied(); }
        } else {
            previewHovered = false;
        }
    }


    private void ensurePreColors(BlackHole blackHole){
        if (blackHole.accretionInnerColor == null) blackHole.accretionInnerColor = new Vector3f(DEFAULT_INNER[0], DEFAULT_INNER[1], DEFAULT_INNER[2]);
        if (blackHole.accretionMiddleColor == null) blackHole.accretionMiddleColor = new Vector3f(DEFAULT_MIDDLE[0], DEFAULT_MIDDLE[1], DEFAULT_MIDDLE[2]);
        if (blackHole.accretionOuterColor == null) blackHole.accretionOuterColor = new Vector3f(DEFAULT_OUTER[0], DEFAULT_OUTER[1], DEFAULT_OUTER[2]);
        if(blackHole.bloomColor == null) blackHole.bloomColor = new Vector3f(DEFAULT_BLOOM[0], DEFAULT_BLOOM[1], DEFAULT_BLOOM[2]);
    }

    private Body resetSnapshot;
}
