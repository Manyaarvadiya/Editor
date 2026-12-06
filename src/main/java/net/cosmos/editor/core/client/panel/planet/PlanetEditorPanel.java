package net.cosmos.editor.core.client.panel.planet;

import imgui.ImGui;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImString;
import net.cosmos.editor.core.workspace.UniverseCloner;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.Defaults;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.object.Atmosphere;
import net.distant.cosmos.api.universe.data.object.Clouds;
import net.distant.cosmos.api.universe.data.object.Planet;
import net.distant.cosmos.api.universe.data.object.Ring;
import net.distant.cosmos.api.universe.data.sky.Sky;
import net.distant.cosmos.api.universe.data.sky.SkyAtmosphere;
import net.distant.cosmos.api.universe.data.sky.SkyboxSettings;
import net.distant.cosmos.api.universe.data.weather.Weather;
import org.joml.Vector3f;

import java.util.ArrayList;
import net.cosmos.editor.core.client.shell.StarScapeWindow;
import net.cosmos.editor.core.client.widget.PanelStyle;
import net.cosmos.editor.core.client.widget.RowIds;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

public class PlanetEditorPanel extends PlanetRings {
    protected static final float CLOUD_SPEED_MIN = 0f;
    protected static final float CLOUD_SPEED_MAX = 5f;
    protected static final String DEFAULT_FLOW_TEXTURE = "cosmos:textures/planet/flow/default.png";
    protected final ImString texBasic = new ImString(512);
    protected final ImString texNormal = new ImString(512);
    protected final ImString texSpecular = new ImString(512);
    protected ImString texEmissive = new ImString(512);
    protected final ImString texFlow = new ImString(512);
    protected ImString texNight = new ImString(512);
    protected String rememberedTexNormal;
    protected String rememberedTexFlow;
    protected final ImString shardCosmos = new ImString(512);
    protected final ImString shardSpheromatic = new ImString(512);
    protected ImString dimensionId = new ImString(128);
    protected Map<String, ImString> shardExtra = new LinkedHashMap<>();
    protected ImString shardNewKey = new ImString(64);
    protected static final String SHARD_COSMOS = "cosmos";
    protected static final String SHARD_SPHEROMATIC = "spheromatic";

    public PlanetEditorPanel(UniverseWorkspace workspace) {
        super(workspace);
    }


    public void open(Planet planet, StarScape system) {
        attach(planet, system);
        this.dragSensitivity = SENSITIVITY_DEFAULT;
        this.rememberedTexNormal = null;
        this.rememberedTexFlow = null;
        captureOriginal(planet);
        syncTextureBuffers(planet);
        syncShardBuffers(planet);
        syncDimensionBuffers(planet);
        syncRingBuffers(planet);
        jsonEditor.captureSnapshot(planet);
    }

    public void close() {
        detach();
        StarScapeWindow.getInstance().cancelAssetPickMode();
    }

    protected void captureOriginal(Planet planet){
        resetSnapshot = (Planet) UniverseCloner.body(planet);
    }

    protected void syncDimensionBuffers(Planet planet){
        dimensionId.set(planet.dimensionId != null ? planet.dimensionId : "");
    }

    protected void syncTextureBuffers(Planet planet) {
        texBasic.set(planet.textures.albedo != null ? planet.textures.albedo : "");
        texNormal.set(planet.textures.normal != null ? planet.textures.normal : "");
        texSpecular.set(planet.textures.specular != null ? planet.textures.specular : "");
        texEmissive.set(planet.textures.emissive != null ? planet.textures.emissive : "");
        texFlow.set(planet.textures.flow != null ? planet.textures.flow : "");
        texNight.set(planet.textures.night != null ? planet.textures.night : "");
    }

    // the two known shard slots get their own text boxes, shardExtra is for the rest
    protected void syncShardBuffers(Planet planet) {
        shardExtra.clear();
        String cosmos = planet.model.shards().get(SHARD_COSMOS);
        String sphero = planet.model.shards().get(SHARD_SPHEROMATIC);
        shardCosmos.set(cosmos != null ? cosmos : "");
        shardSpheromatic.set(sphero != null ? sphero : "");
    }

    // null path = the box got cleared, so the key goes away completely
    protected void putOrRemoveShard(String key, String shardPath){
        if (shardPath == null) target.model.shards().remove(key);
        else target.model.setShard(key, shardPath);
    }


    protected static boolean isGas(Planet planet) {
        return planet.planetType == Planet.Type.GAS;
    }

    protected void resetTypeSection() {
        // reset = copy back from a fresh snapshot of the original, we dont reopen anything
        Planet snap = freshSnapshot();
        target.planetType = snap.planetType;
        target.textures.normal=snap.textures.normal;
        target.textures.flow = snap.textures.flow;
        rememberedTexNormal = null;
        rememberedTexFlow = null;
        syncTextureBuffers(target);
        fireApplied();
    }

    protected void resetTexturesSection(){
        target.textures = freshSnapshot().textures;
        rememberedTexNormal = null;
        rememberedTexFlow = null;
        syncTextureBuffers(target);
        fireApplied();
    }

    protected void resetAtmosphereSection(){
        target.atmosphere = freshSnapshot().atmosphere;
        fireApplied();
    }

    protected void resetCloudsSection() {
        target.clouds = freshSnapshot().clouds;
        fireApplied();
    }

    protected void resetShardSection(){
        target.model.shards().clear();
        target.model.shards().putAll(resetSnapshot.model.shards());
        syncShardBuffers(target);
        fireApplied();
    }

    protected void resetModelSection(){
        resetShardSection();
        target.model.position.set(resetSnapshot.model.position);
        target.model.rotation.set(resetSnapshot.model.rotation);
        target.model.scale = resetSnapshot.model.scale;
        fireApplied();
    }

    protected void resetDimensionSection(){
        Planet snap = freshSnapshot();
        target.dimensionId = snap.dimensionId;
        target.dimensionGravity = snap.dimensionGravity;
        target.dimensionEscapeRadius = snap.dimensionEscapeRadius;
        Weather keep = target.sky != null && !target.sky.weather.isEmpty() ? target.sky.weather : null;
        Sky restoredSky = snap.sky;
        if (restoredSky == null && keep != null) restoredSky = new Sky();
        if(restoredSky != null && keep != null) restoredSky.weather = keep;
        target.sky = restoredSky;
        syncDimensionBuffers(target);
        fireApplied();
    }

    protected void resetDimensionRelativeRotationSection() {
        if(target.sky == null) return;
        Sky snapSky = freshSnapshot().sky;
        SkyboxSettings snapshotSkybox = snapSky != null ? snapSky.skybox : new SkyboxSettings();
        target.sky.skybox.planetRotation = new Vector3f(snapshotSkybox.planetRotation);
        target.sky.skybox.ringRotation=new Vector3f(snapshotSkybox.ringRotation);
        fireApplied();
    }

    protected void resetDimensionSkyboxSection(){
        if(target.sky == null) return;
        Sky snapSky = freshSnapshot().sky;
        SkyboxSettings snapshotSkybox = snapSky != null ? snapSky.skybox : new SkyboxSettings();
        target.sky.skybox.rotation = new Vector3f(snapshotSkybox.rotation);
        target.sky.skybox.speed = new Vector3f(snapshotSkybox.speed);
        target.sky.skybox.fade = snapshotSkybox.fade;
        target.sky.skybox.meteors = snapshotSkybox.meteors;
        fireApplied();
    }

    protected void resetDimensionAtmosphereSection() {
        if (target.sky == null) return;
        Sky snapSky = freshSnapshot().sky;
        target.sky.atmosphere = snapSky != null ? snapSky.atmosphere : null;
        fireApplied();
    }


    private Supplier<Atmosphere> atmosphereFactory = Atmosphere::new;
    private Supplier<Clouds> cloudsFactory = Clouds::new;

    public void setScratchDefaults(Supplier<Atmosphere> atmosphere, Supplier<Clouds> clouds){
        atmosphereFactory = atmosphere;
        cloudsFactory = clouds;
    }

    public void openScratch(Planet planet) {
        scratch = true;
        attach(planet, null);
        this.dragSensitivity = SENSITIVITY_DEFAULT;
        captureOriginal(planet);
        syncTextureBuffers(planet);
        syncShardBuffers(planet);
    }

    // generator preview uses this one, no tree no title, just atmosphere + clouds
    public void renderScratch(float width, float height) {
        Arrays.fill(sectionBoxTop, BOX_NONE);
        if (target == null) return;
        PanelStyle.pushChild(3f, 8f);

        boolean hasOwnHt = height > 0f;
        if (hasOwnHt) ImGui.beginChild("##GeneratorPlanetSections", width, height, true, ImGuiWindowFlags.None);
        ImGui.indent(5f);
        ImGui.dummy(0f, 2f);
        atmosphereSection();
        cloudsSection();
        closeSectionBox();
        ImGui.unindent(5f);
        if (hasOwnHt) ImGui.endChild();
        PanelStyle.popChild();
    }

    public void render() {
        Arrays.fill(sectionBoxTop, BOX_NONE);
        if(target == null) return;

        float availH = ImGui.getContentRegionAvailY();
        PanelStyle.pushChild(3f, 8f);

        int outerFlags = previewHovered
                ? ImGuiWindowFlags.NoScrollWithMouse
                : ImGuiWindowFlags.None;
        ImGui.beginChild("##PlanetEditorPanel", 0f, availH, true, outerFlags);
        ImGui.indent(5f);

        boolean bailed = titleBar();
        if(!bailed){
            ImGui.dummy(0f, 2f);
            if(title.jsonOn()){
                jsonEditor.render(target, () -> {
                    syncTextureBuffers(target);
                    syncShardBuffers(target);
                    syncDimensionBuffers(target);
                    syncRingBuffers(target);
                    fireApplied();
                });
                ImGui.endChild();
                PanelStyle.popChild();
                return;
            }

            boolean gas = isGas(target);
            typeSection(gas);

            dimensionSection();

            texturesSection(gas);
            atmosphereSection();
            cloudsSection();

            ringsSection();
            modelSection();
            weatherSection();
        }
        closeSectionBox();
        ImGui.endChild();
        ImGui.popStyleVar(3);
        ImGui.popStyleColor(6);
    }

    protected void typeSection(boolean gas){
        if(sectionHeader("sec_type", "planet", "Planet Type", this::resetTypeSection)){
            segmentRow("type", "Type",
                    new String[]{ "normal", "gas" },
                    new String[]{ "Normal", "Gas" },
                    gas ? 1 : 0,
                    pickedIndex -> {
                        boolean pickedGas = pickedIndex == 1;
                        if(pickedGas == gas) return;

                        target.planetType = pickedGas ? Planet.Type.GAS : Planet.Type.NORMAL;
                        if(pickedGas) {
                            rememberedTexNormal = target.textures.normal;
                            target.textures.normal = null;
                            texNormal.set("");
                            target.textures.flow = rememberedTexFlow != null ? rememberedTexFlow : DEFAULT_FLOW_TEXTURE;
                            texFlow.set(target.textures.flow);
                        }else{
                            rememberedTexFlow = target.textures.flow;
                            target.textures.flow = null;
                            texFlow.set("");
                            target.textures.normal = rememberedTexNormal;
                            texNormal.set(rememberedTexNormal != null ? rememberedTexNormal : "");
                        }
                        fireApplied();
                    });
            parentRow();
        }
    }

    protected void dimensionSection(){
        if(sectionHeader("sec_dimension", "dimension", "Dimension", this::resetDimensionSection)){
            dimensionIdRow("id", "ID", dimensionId, newDimensionId -> target.dimensionId = newDimensionId, () -> target.dimensionId);
            float[] gravBuf = { target.dimensionGravity };
            sliderRow("distance", "Gravity", gravBuf, 0f, 4f, "%.2f");
            if(gravBuf[0] != target.dimensionGravity){ target.dimensionGravity = gravBuf[0]; fireApplied(); }


            float[] escBuf = { target.dimensionEscapeRadius };
            sliderRow("altitude", "Horizon", escBuf, 100f, 10000f, "%.1f");
            if (escBuf[0] != target.dimensionEscapeRadius){ target.dimensionEscapeRadius = escBuf[0]; fireApplied(); }

            if(sectionHeader("sec_dimension_relrot", "circle", "Relative Rotation", this::resetDimensionRelativeRotationSection, true)) {
                if(target.sky == null) target.sky = new Sky();
                Sky planetSky = target.sky;
                rawVecRow("circle", "Planet", true, planetSky.skybox.planetRotation, DIM_REL_ROTATION_BASE_SPEED);
                rawVecRow("ring",   "Ring", true, planetSky.skybox.ringRotation, DIM_REL_ROTATION_BASE_SPEED);
            }

            if (sectionHeader("sec_dimension_skybox", "skybox", "Skybox", this::resetDimensionSkyboxSection, true)) {
                if (target.sky == null) target.sky = new Sky();
                Sky planetSky = target.sky;
                rawVecRow("rotation", "Initial Rotation", true, planetSky.skybox.rotation, DIM_REL_ROTATION_BASE_SPEED);
                rawVecSliderRow("speed", "Rotation Speed", true, planetSky.skybox.speed,
                        DIM_SKYBOX_ROTATION_SPEED_MIN, DIM_SKYBOX_ROTATION_SPEED_MAX, "%.3f");

                SkyboxSettings.Fade[] fadeValues =
                        SkyboxSettings.Fade.values();
                int fadeIdx = planetSky.skybox.fade.ordinal();
                segmentRow("fade", "Fade",
                        new String[]{ "sun", "moon", "null" },
                        new String[]{ "Day", "Night", "Never" },
                        fadeIdx,
                        pickedFadeIndex -> {
                            SkyboxSettings.Fade picked=fadeValues[pickedFadeIndex];
                            if (picked == planetSky.skybox.fade) return;
                            planetSky.skybox.fade = picked;
                            fireApplied();
                        }, true);


                boolean shootingStars = checkboxRow("shooting_star", "Shooting Stars", planetSky.skybox.meteors, true);
                // System.out.println("dimensionSection shootingStars=" + shootingStars);
                if (shootingStars != planetSky.skybox.meteors) { planetSky.skybox.meteors = shootingStars; fireApplied(); }
            }

            boolean[] skyAtmOn = { target.sky != null && target.sky.atmosphere != null };
            if(sectionHeader("sec_dimension_atmosphere", "atmosphere", "Atmosphere", this::resetDimensionAtmosphereSection, skyAtmOn, true)) {
                if(target.sky == null) target.sky = new Sky();
                Sky planetSky = target.sky;

                if (skyAtmOn[0] != (planetSky.atmosphere != null)){
                    planetSky.atmosphere = skyAtmOn[0] ? new SkyAtmosphere() : null;
                    fireApplied();
                }

                if (planetSky.atmosphere != null) {
                    SkyAtmosphere skyAtmosphere = planetSky.atmosphere;

                    float[] dayBuf = { skyAtmosphere.dayColor.x, skyAtmosphere.dayColor.y, skyAtmosphere.dayColor.z };
                    colorRow("color", "Day Color", dayBuf, true);
                    if(changed(dayBuf, skyAtmosphere.dayColor)){ skyAtmosphere.dayColor.set(dayBuf[0], dayBuf[1], dayBuf[2]); fireApplied(); }
                    float[] nightBuf = { skyAtmosphere.nightColor.x, skyAtmosphere.nightColor.y, skyAtmosphere.nightColor.z };
                    colorRow("color", "Night Color", nightBuf, true);
                    if (changed(nightBuf, skyAtmosphere.nightColor)) { skyAtmosphere.nightColor.set(nightBuf[0], nightBuf[1], nightBuf[2]); fireApplied(); }

                    float[] glow = { skyAtmosphere.glowColor.x, skyAtmosphere.glowColor.y, skyAtmosphere.glowColor.z };
                    colorRow("color", "Glow Color", glow, true);
                    if (changed(glow, skyAtmosphere.glowColor)){ skyAtmosphere.glowColor.set(glow[0], glow[1], glow[2]); fireApplied(); }


                    float[] haze = { skyAtmosphere.hazeColor.x, skyAtmosphere.hazeColor.y, skyAtmosphere.hazeColor.z };
                    colorRow("color", "Haze Color", haze, true);
                    if (changed(haze, skyAtmosphere.hazeColor)) { skyAtmosphere.hazeColor.set(haze[0], haze[1], haze[2]); fireApplied(); }

                    float[] dens = { skyAtmosphere.density };
                    sliderRow("density", "Density", dens, 0f, 10f, "%.3f", true);
                    if(dens[0] != skyAtmosphere.density) { skyAtmosphere.density = dens[0]; fireApplied(); }
                }
            } else if(skyAtmOn[0] != (target.sky != null && target.sky.atmosphere != null)) {
                if(target.sky == null) target.sky = new Sky();
                target.sky.atmosphere = skyAtmOn[0] ? new SkyAtmosphere() : null;
                fireApplied();
            }
            if (sectionHeaderWithAdd("sec_dimension_sky", "sky", "Sky", "Add Sky Entry", true,
                    this::resetDimensionSkySection, this::addSkyEntry)) {
                if(target.sky == null) target.sky = new Sky();
                Sky ds2 = target.sky;


                if (!ds2.bodies.isEmpty()) {
                    int removeSkyIdx = -1;
                    // System.out.println("removeSkyIdx: " + removeSkyIdx);
                    for (int skyIndex = 0; skyIndex < ds2.bodies.size(); skyIndex++) {
                        if(renderSkyEntryTab(skyIndex)) removeSkyIdx = skyIndex;
                    }
                    if (removeSkyIdx >= 0) {
                        ds2.bodies.remove(removeSkyIdx);

                        renumberSkyExpandState(ds2.bodies.size());
                        fireApplied();
                    }
                } else {
                    fieldRow("sky", "No sky entries added", 2, (valueX, availW) -> {});
                }
            }
        }
    }

    protected void texturesSection(boolean gas){
        if(sectionHeader("sec_textures", "texture", "Textures", this::resetTexturesSection)) {
            assetPathRow("image", "Albedo", texBasic, newPath -> target.textures.albedo = newPath, () -> target.textures.albedo, true);
            assetPathRow("image", "Specular", texSpecular, newPath -> target.textures.specular = newPath, () -> target.textures.specular, true);
            assetPathRow("image", "Emissive", texEmissive, newPath -> target.textures.emissive = newPath, () -> target.textures.emissive, true);
            assetPathRow("image", "Night", texNight, newPath -> target.textures.night = newPath, () -> target.textures.night, true);
            if(!gas){
                assetPathRow("image", "Normal", texNormal, newPath -> target.textures.normal = newPath, () -> target.textures.normal, true);
            }
            if (gas) {
                assetPathRow("image", "Flow", texFlow, newPath -> target.textures.flow=newPath, () -> target.textures.flow, true);
            }

            ImGui.spacing();

            boolean emitNightChanged = checkboxRow("light", "Emission Night", target.textures.emitNight);
            if(emitNightChanged != target.textures.emitNight){ target.textures.emitNight = emitNightChanged; fireApplied(); }

            boolean emitDayChanged = checkboxRow("light", "Emission Day", target.textures.emitDay);
            if (emitDayChanged != target.textures.emitDay){ target.textures.emitDay=emitDayChanged; fireApplied(); }
            if (target.textures.emitDay) {
                float[] dayStrBuf = { target.textures.emitStrength };
                sliderRow("bloom", "Emission Strength", dayStrBuf, 0f, 5f, "%.2f");
                if (dayStrBuf[0] != target.textures.emitStrength) { target.textures.emitStrength=dayStrBuf[0]; fireApplied(); }
            }
        }
    }

    protected void atmosphereSection(){
        boolean[] atmEnabled = { target.atmosphere != null };
        if (sectionHeader("sec_atmosphere", "atmosphere", "Atmosphere", this::resetAtmosphereSection, atmEnabled)){
            if(atmEnabled[0] != (target.atmosphere != null)) {
                target.atmosphere = atmEnabled[0] ? atmosphereFactory.get() : null;
                fireApplied();
            }


            if (target.atmosphere != null) {
                Atmosphere planetAtmosphere = target.atmosphere;
                float[] hfBuf = { planetAtmosphere.falloff };
                sliderRow("height", "Falloff", hfBuf, 0.1f, 20f, "%.2f");
                if (hfBuf[0] != planetAtmosphere.falloff){ planetAtmosphere.falloff = hfBuf[0]; fireApplied(); }

                float[] siBuf = { planetAtmosphere.scatter };
                sliderRow("scatter", "Scatter", siBuf, 0f, 100f, "%.1f");
                if (siBuf[0] != planetAtmosphere.scatter) { planetAtmosphere.scatter = siBuf[0]; fireApplied(); }

                vecSliderRow("lamda", "Wavelength", planetAtmosphere.wavelength, 0f, 1000f, "%.0f");
                float[] thick = { planetAtmosphere.thickness };
                dragRow("size", "Thickness", thick, 0.01f, 0f, 1000f, "%.2f");
                if (thick[0] != planetAtmosphere.thickness) { planetAtmosphere.thickness = thick[0]; fireApplied(); }
            }
        } else if(atmEnabled[0] != (target.atmosphere != null)) {
            target.atmosphere = atmEnabled[0] ? atmosphereFactory.get() : null;
            fireApplied();
        }
    }

    protected void cloudsSection() {
        boolean[] cloudsEnabled = { target.clouds != null };
        if (sectionHeader("sec_clouds", "cloud", "Clouds", this::resetCloudsSection, cloudsEnabled)) {
            if(cloudsEnabled[0] != (target.clouds != null)) {
                target.clouds = cloudsEnabled[0] ? cloudsFactory.get() : null;
                fireApplied();
            }

            if (target.clouds != null) {
                Clouds planetClouds = target.clouds;
                float[] asBuf = { planetClouds.speed };
                sliderRow("speed", "Speed", asBuf, CLOUD_SPEED_MIN, CLOUD_SPEED_MAX, "%.3f");
                if (asBuf[0] != planetClouds.speed) { planetClouds.speed = asBuf[0]; fireApplied(); }


                float[] wsBuf = { planetClouds.wind };
                sliderRow("wind", "Wind", wsBuf, CLOUD_SPEED_MIN, CLOUD_SPEED_MAX, "%.3f");
                if (wsBuf[0] != planetClouds.wind) { planetClouds.wind = wsBuf[0]; fireApplied(); }

                float[] msBuf = { planetClouds.morph };
                sliderRow("morph", "Morph", msBuf, CLOUD_SPEED_MIN, CLOUD_SPEED_MAX, "%.3f");
                if(msBuf[0] != planetClouds.morph) { planetClouds.morph = msBuf[0]; fireApplied(); }

                float[] szBuf = { planetClouds.size };
                sliderRow("size", "Size", szBuf, 0.1f, 10f, "%.2f");
                if (szBuf[0] != planetClouds.size) { planetClouds.size=szBuf[0]; fireApplied(); }

                float[] dnBuf = { planetClouds.density };
                sliderRow("density", "Density", dnBuf, 0f, 1f, "%.3f");
                if (dnBuf[0] != planetClouds.density) { planetClouds.density = dnBuf[0]; fireApplied(); }
                float[] colBuf = { planetClouds.color.x, planetClouds.color.y, planetClouds.color.z, planetClouds.color.w };
                colorRow4("color", "Color", colBuf);
                if(colBuf[0] != planetClouds.color.x || colBuf[1] != planetClouds.color.y || colBuf[2] != planetClouds.color.z || colBuf[3] != planetClouds.color.w){
                    planetClouds.color.set(colBuf[0], colBuf[1], colBuf[2], colBuf[3]);
                    fireApplied();
                }
            }
        } else if (cloudsEnabled[0] != (target.clouds != null)) {
            target.clouds = cloudsEnabled[0] ? cloudsFactory.get() : null;
            fireApplied();
        }
    }

    protected void shardSection() {
        if(sectionHeader("sec_model_shard", "cube", "Shard", this::resetShardSection, true)) {
            assetPathRow("cube", "Cosmos", true, shardCosmos,
                    newShardPath -> putOrRemoveShard(SHARD_COSMOS, newShardPath), () -> target.model.shards().get(SHARD_COSMOS), false);
            assetPathRow("sphere", "Spheromatic", true, shardSpheromatic,
                    newShardPath -> putOrRemoveShard(SHARD_SPHEROMATIC, newShardPath), () -> target.model.shards().get(SHARD_SPHEROMATIC), false);

        for (String shardKey : new ArrayList<>(target.model.shards().keySet())){
            if (shardKey.equals(SHARD_COSMOS) || shardKey.equals(SHARD_SPHEROMATIC)) continue;
            ImString shardPathBuffer = shardExtra.computeIfAbsent(shardKey, existingShardKey -> new ImString(target.model.shards().get(existingShardKey), 256));
            boolean[] gone = { false };
            fieldRow("model", shardKey, true, (valueX, availW) -> {
                ImGui.setNextItemWidth(availW - ImGui.getFrameHeight() - 4f);
                themedFrameColors();
                if (ImGui.inputText(RowIds.uid("##shardExtra_", shardKey), shardPathBuffer) && !shardPathBuffer.get().isBlank()){ target.model.setShard(shardKey, shardPathBuffer.get()); fireApplied(); }
                popThemedFrameColors();
                ImGui.sameLine(0f, 4f);
                if(assetIconButton("##shardDel_" + shardKey, "remove", "Remove Namespace")) gone[0] = true;
            });
            if (gone[0]) { target.model.shards().remove(shardKey); shardExtra.remove(shardKey); fireApplied(); }
        }
        fieldRow("add", "New Namespace", true, (valueX, availW) -> {
            ImGui.setNextItemWidth(availW - ImGui.getFrameHeight() - 4f);
            themedFrameColors();
            ImGui.inputText("##shardNewKey", shardNewKey);
            popThemedFrameColors();
            ImGui.sameLine(0f, 4f);
            if (assetIconButton("##shardAdd", "add", "Add Namespace")){
                String newShardKey = shardNewKey.get().trim();
                if(!newShardKey.isEmpty() && !target.model.shards().containsKey(newShardKey)){ target.model.setShard(newShardKey, Defaults.MODEL_SHARD); shardNewKey.set(""); fireApplied(); }
            }
        });
        }

    }

    protected void modelSection() {
        if(sectionHeader("sec_model", "model", "Model", this::resetModelSection)){
            modelPreview(target, sourceSystem);

            shardSection();


            float[] sensBuf = { dragSensitivity };
            sliderRow("sensitivity", "Sensitivity", sensBuf, SENSITIVITY_MIN, SENSITIVITY_MAX, "%.2f");
            if (sensBuf[0] != dragSensitivity) { dragSensitivity = sensBuf[0]; }

            vecRow("position", "Position", target.model.position, POSITION_BASE_SPEED);
            vecRow("rotation", "Rotation", target.model.rotation, ROTATION_BASE_SPEED);
            float[] scl = { target.model.scale };
            dragRow("scale", "Scale", scl, SCALE_BASE_SPEED, 0.001f, 1_000_000f, "%.3f");
            if (scl[0] != target.model.scale){ target.model.scale = scl[0]; fireApplied(); }
        }else {
            previewHovered = false;
        }
    }
}
