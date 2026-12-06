package net.cosmos.editor.core.client.panel.planet;

import imgui.ImGui;
import imgui.flag.ImGuiInputTextFlags;
import imgui.type.ImString;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.object.Planet;
import net.distant.cosmos.api.universe.data.object.Ring;
import net.distant.cosmos.api.universe.data.sky.Sky;
import net.distant.cosmos.api.universe.data.sky.SkyBody;

import java.util.ArrayList;
import java.util.List;
import net.cosmos.editor.core.client.shell.StarScapeWindow;
import net.cosmos.editor.core.client.widget.RowIds;
import net.cosmos.editor.core.client.widget.row.XyzDragStrip;

abstract class PlanetRings extends PlanetWeather {

    protected static final float RING_SCALE_MIN = 0.001f;
    protected static final float RING_SCALE_MAX = 100000f;
    protected static final float RING_ROTATION_BASE_SPEED = 0.03f;
    protected static final int RING_PARTICLE_COUNT_MAX = 1_000_000;
    protected static final String DEFAULT_RING_TEXTURE = "cosmos:textures/universe/system/solar_system/saturn/ring.png";
    protected static final String DEFAULT_RING_PARTICLE_TEX = "cosmos:textures/universe/misc/particle.png";
    protected final List<ImString> ringName=new ArrayList<>();
    protected final List<ImString> ringTexture = new ArrayList<>();
    protected List<ImString> ringParticleTexture = new ArrayList<>();


    PlanetRings(UniverseWorkspace workspace) {
        super(workspace);
    }

    protected void resetRingsSection(){
        target.rings.clear();
        target.rings.addAll(freshSnapshot().rings);
        syncRingBuffers(target);
        fireApplied();
    }

    protected void syncRingBuffers(Planet planet) {
        ringName.clear();
        ringTexture.clear();
        ringParticleTexture.clear();
        for(Ring ring : planet.rings){
            ImString name = new ImString(96);
            name.set(ring.name != null ? ring.name : "");
            ringName.add(name);

            ImString texPathBuf = new ImString(512);
            texPathBuf.set(ring.texture != null ? ring.texture : "");
            ringTexture.add(texPathBuf);

            ImString ptex = new ImString(512);
            ptex.set(ring.particleTexture != null ? ring.particleTexture : "");
            ringParticleTexture.add(ptex);
        }
    }

    protected void resetDimensionSkySection() {
        if (target.sky == null) return;
        Sky snapSky = freshSnapshot().sky;
        target.sky.bodies.clear();
        if(snapSky != null) target.sky.bodies.addAll(snapSky.bodies);
        fireApplied();
    }

    protected void addRing() {
        Ring ring = new Ring();
        ring.name = "Ring " + (target.rings.size() + 1);
        ring.texture = DEFAULT_RING_TEXTURE;
        ring.particleTexture = DEFAULT_RING_PARTICLE_TEX;
        ring.rotation.set(target.model.rotation);
        target.rings.add(ring);
        syncRingBuffers(target);
        sectionExpanded.put("sec_ring_" + (target.rings.size() - 1), true);
        fireApplied();
    }

    protected void addSkyEntry(){
        if(target.sky == null) target.sky = new Sky();
        target.sky.bodies.add(new SkyBody());
        sectionExpanded.put("sec_sky_entry_" + (target.sky.bodies.size() - 1), true);
        fireApplied();
    }

    // true = this ring got removed, the caller has to bail out of its loop (the list changed under it)
    protected boolean renderRingTab(int ringIndex) {
        Ring ring=target.rings.get(ringIndex);
        String key = "sec_ring_" + ringIndex;
        String label = (ring.name != null && !ring.name.isEmpty()) ? ring.name : "Ring " + (ringIndex + 1);

        boolean[] removed = { false };
        boolean expanded = nestedSubTabHeader(key, "ring", label, () -> removed[0] = true, 1);
        if (removed[0]) return true;

        if(expanded){
            ImString nameBuf = ringName.get(ringIndex);
            fieldRow("rename", "Name", true, (valueX, availW) -> {
                ImGui.setNextItemWidth(availW);
                themedFrameColors();
                boolean confirmed = ImGui.inputText(RowIds.uid("##planetEditorRingName_", ringIndex), nameBuf, ImGuiInputTextFlags.EnterReturnsTrue);
                popThemedFrameColors();
                if (confirmed) {
                    String typedName = nameBuf.get().trim();
                    //System.out.println("renderRingTab typedName [" + typedName + "]");
                    ring.name=typedName.isEmpty() ? null : typedName;
                    fireApplied();
                } else if (ImGui.isItemDeactivatedAfterEdit()){
                    nameBuf.set(ring.name != null ? ring.name : "");
                }
            });

            float[] innerBuf = { ring.scale.x };
            float[] outerBuf = { ring.scale.y };
            fieldRow("scale", "Inner Radius", true, (valueX, availW) -> {
                ImGui.setNextItemWidth(availW);
                themedFrameColors();
                ImGui.dragFloat(RowIds.uid("##planetEditorRingInner_", ringIndex), innerBuf, 0.5f, RING_SCALE_MIN, RING_SCALE_MAX, "%.2f");
                popThemedFrameColors();
            });
            // scale.x is the inner radius and scale.y the outer one, a Vector2 pretending to be a pair
            if (innerBuf[0] != ring.scale.x) { ring.scale.x = innerBuf[0]; fireApplied(); }

            fieldRow("scale", "Outer Radius", true, (valueX, availW) -> {
                ImGui.setNextItemWidth(availW);
                themedFrameColors();
                ImGui.dragFloat(RowIds.uid("##planetEditorRingOuter_", ringIndex), outerBuf, 0.5f, RING_SCALE_MIN, RING_SCALE_MAX, "%.2f");
                popThemedFrameColors();
            });
            if(outerBuf[0] != ring.scale.y) { ring.scale.y = outerBuf[0]; fireApplied(); }

            ringVecRow(ringIndex, ring);
            ImString texBuf = ringTexture.get(ringIndex);
            assetPathRow("image", "Texture", true, texBuf,
                    pickedPath -> ring.texture = pickedPath, () -> ring.texture, true, "RingTex_" + ringIndex);

            ImString ptexBuf = ringParticleTexture.get(ringIndex);
            assetPathRow("image", "Particle Texture", true, ptexBuf,
                    pickedPath -> ring.particleTexture = pickedPath, () -> ring.particleTexture, true, "RingPTex_" + ringIndex);

            int[] countBuf = { ring.particleCount };
            fieldRow("count", "Particle Count", true, (valueX, availW) -> {
                ImGui.setNextItemWidth(availW);
                themedFrameColors();
                ImGui.dragInt(RowIds.uid("##planetEditorRingCount_", ringIndex), countBuf, 1f, 0, RING_PARTICLE_COUNT_MAX);
                popThemedFrameColors();
            });
            if (countBuf[0] != ring.particleCount) { ring.particleCount = countBuf[0]; fireApplied(); }


            float[] sizeBuf = { ring.particleSize };
            fieldRow("size", "Particle Size", true, (valueX, availW) -> {
                ImGui.setNextItemWidth(availW);
                themedFrameColors();
                ImGui.dragFloat(RowIds.uid("##planetEditorRingSize_", ringIndex), sizeBuf, 0.5f, 0.001f, 10000f, "%.2f");
                popThemedFrameColors();
            });
            if (sizeBuf[0] != ring.particleSize){ ring.particleSize=sizeBuf[0]; fireApplied(); }


            float[] heightBuf = { ring.particleHeight };
            fieldRow("height", "Particle Height", true, (valueX, availW) -> {
                ImGui.setNextItemWidth(availW);
                themedFrameColors();
                ImGui.dragFloat(RowIds.uid("##planetEditorRingHeight_", ringIndex), heightBuf, 1f, 0f, 100000f, "%.1f");
                popThemedFrameColors();
            });
            if(heightBuf[0] != ring.particleHeight) { ring.particleHeight = heightBuf[0]; fireApplied(); }

            float[] lodBuf = { ring.particleLod };
            fieldRow("view", "Particle LOD", true, (valueX, availW) -> {
                ImGui.setNextItemWidth(availW);
                themedFrameColors();
                ImGui.dragFloat(RowIds.uid("##planetEditorRingLod_", ringIndex), lodBuf, 1f, 0f, 100000f, "%.1f");
                popThemedFrameColors();
            });
            if(lodBuf[0] != ring.particleLod) { ring.particleLod = lodBuf[0]; fireApplied(); }
        }

        return false;
    }

    protected void ringVecRow(int ringIndex, Ring ring){
        fieldRow("rotation", "Rotation", true, (valueX, availW) -> {
            float compW = (availW - VEC_COMP_GAP * 2f) / 3f;
            float speed = RING_ROTATION_BASE_SPEED*dragSensitivity;
            themedFrameColors();
            boolean moved = XyzDragStrip.draw(ring.rotation, compW, VEC_COMP_GAP, "##planetEditorRingRot", ringIndex, speed, -Float.MAX_VALUE, Float.MAX_VALUE, "%.3f");
            //System.out.println("moved " + moved);
            popThemedFrameColors();

            if(moved) fireApplied();
        });
    }

    // scale / phases / orbit rows make no sense untill the entry points at an object
    protected boolean renderSkyEntryTab(int skyIndex) {
        Sky planetSky = target.sky;
        SkyBody entry = planetSky.bodies.get(skyIndex);
        String key = "sec_sky_entry_" + skyIndex;
        //System.out.println("renderSkyEntryTab key [" + key + "]");
        String label = skyEntryLabel(entry);

        boolean[] removed = { false };
        boolean expanded = skyEntrySubTabHeader(key, bodyIcon(entry.objectPath), label, () -> removed[0] = true);
        if (removed[0]) return true;
        if (expanded){
            skyObjectRow(skyIndex, entry);

            boolean hasObject = entry.objectPath != null && !entry.objectPath.isEmpty();
            if (hasObject){
                float[] scaleBuf = { entry.scale };
                dragRow("scale", "Scale_" + skyIndex, 2, scaleBuf, SKY_ENTRY_SCALE_BASE_SPEED, -Float.MAX_VALUE, Float.MAX_VALUE, "%.3f");
                if (scaleBuf[0] != entry.scale) { entry.scale = scaleBuf[0]; fireApplied(); }

                int[] phasesBuf = { entry.phases };
                fieldRow("moon", "Phases_" + skyIndex, 2, (valueX, availW) -> {
                    ImGui.setNextItemWidth(availW);
                    themedFrameColors();
                    ImGui.dragInt(RowIds.uid("##skyPhases_", skyIndex), phasesBuf, 1f, 0, 64);
                    popThemedFrameColors();
                });
                if(phasesBuf[0] != entry.phases) { entry.phases = phasesBuf[0]; fireApplied(); }

                rawVecRow("rotation", "Rotation_" + skyIndex, 2, entry.rotation, SKY_ENTRY_ROTATION_BASE_SPEED);

                if(skyOrbitSubTabHeader("sec_sky_orbit_" + skyIndex, "Orbit")){
                    rawVecRow("rotation", "Initial Rotation_" + skyIndex, 3, entry.orbit.rotation, DIM_REL_ROTATION_BASE_SPEED);
                    rawVecSliderRow("speed", "Rotation Speed_" + skyIndex, 3, entry.orbit.speed,
                            SKY_ORBIT_ROTATION_SPEED_MIN, SKY_ORBIT_ROTATION_SPEED_MAX, "%.3f");
                    float[] distBuf = { entry.orbit.distance };
                    dragRow("distance", "Distance_" + skyIndex, 3, distBuf, SKY_ORBIT_DISTANCE_BASE_SPEED,
                            0f, 100000f, "%.2f");
                    if (distBuf[0] != entry.orbit.distance) { entry.orbit.distance = distBuf[0]; fireApplied(); }
                }
            }
        }

        return false;
    }

    protected String skyEntryLabel(SkyBody entry) {
        if(entry.objectPath == null || entry.objectPath.isEmpty()) return "Unassigned";
        return bodyLabel(entry.objectPath);
    }

    protected void skyObjectRow(int entryIndex, SkyBody entry) {
        fieldRow("object", "Object", 2, (valueX, availW) -> {
            boolean hasValue = entry.objectPath != null && !entry.objectPath.isEmpty();
            String display = hasValue ? skyEntryLabel(entry) : null;
            boolean clicked = selectButton("##planetEditorSkyObjectPopup_" + entryIndex + "_btn", availW, ImGui.getFrameHeight(), hasValue, display, "Select object...", bodyIcon(entry.objectPath));
            if(clicked) {
                StarScapeWindow.getInstance().enterObjectPickMode(sourceSystem, null, true, pickedBodyPath -> {
                    entry.objectPath = pickedBodyPath;
                    fireApplied();
                });
            }
        });
    }

    protected void ringsSection(){
        if(sectionHeaderWithAdd("sec_rings", "rings", "Rings", "Add Ring", false, this::resetRingsSection, this::addRing)){
            if (!target.rings.isEmpty()){
                int removeIdx = -1;
                for (int ringIndex = 0; ringIndex < target.rings.size(); ringIndex++) {
                    if(renderRingTab(ringIndex)) removeIdx = ringIndex;
                }
                if (removeIdx >= 0){
                    target.rings.remove(removeIdx);
                    syncRingBuffers(target);
                    fireApplied();
                }
            }
        }
    }
}
