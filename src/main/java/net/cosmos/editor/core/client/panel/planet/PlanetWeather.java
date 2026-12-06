package net.cosmos.editor.core.client.panel.planet;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.object.Atmosphere;
import net.distant.cosmos.api.universe.data.sky.Sky;
import net.distant.cosmos.api.universe.data.weather.Aurora;
import net.distant.cosmos.api.universe.data.weather.Meteor;
import net.distant.cosmos.api.universe.data.weather.Storm;
import net.distant.cosmos.api.universe.data.weather.Weather;

import java.util.Collections;
import java.util.List;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.widget.RegistryIds;
import net.cosmos.editor.core.client.widget.RowIds;
import java.util.Locale;

abstract class PlanetWeather extends PlanetRows {

    PlanetWeather(UniverseWorkspace workspace) {
        super(workspace);
    }

    protected void resetAuroraSection(){
        Sky snapSky = freshSnapshot().sky;
        Aurora snap=snapSky != null ? snapSky.weather.aurora : null;
        if (snap == null) setAurora(false);
        else ensureWeather().aurora = snap;
        fireApplied();
    }

    protected void resetWeatherSection() {
        Sky snapSky=freshSnapshot().sky;
        if(target.sky == null) {
            if(snapSky == null) return;
            target.sky=new Sky();
        }
        target.sky.weather = snapSky != null ? snapSky.weather : new Weather();
        fireApplied();
    }

    protected void resetMeteorSection() {
        Sky snapSky = freshSnapshot().sky;
        Meteor snap = snapSky != null ? snapSky.weather.meteor : null;
        if(snap == null) setMeteor(false);
        else ensureWeather().meteor = snap;
        fireApplied();
    }


    protected void resetStormSection(){
        Sky snapSky = freshSnapshot().sky;
        Storm snap = snapSky != null ? snapSky.weather.storm : null;
        if (snap == null) setStorm(false);
        else ensureWeather().storm = snap;
        fireApplied();
    }

    // can be null, ensureWeather() is the one that creates it
    protected Weather weather() {
        return target.sky != null ? target.sky.weather : null;
    }

    protected Weather ensureWeather() {
        if(target.sky == null) target.sky = new Sky();
        return target.sky.weather;
    }

    protected Aurora aurora(){
        Weather planetWeather = weather();
        return planetWeather != null ? planetWeather.aurora : null;
    }

    protected Meteor meteor(){
        Weather planetWeather = weather();
        return planetWeather != null ? planetWeather.meteor : null;
    }

    protected Storm storm() {
        Weather planetWeather = weather();
        return planetWeather != null ? planetWeather.storm : null;
    }

    // switching off throws the settings away, switching on starts from a fresh one
    protected void setAurora(boolean enabled){
        if (enabled){ if (aurora() == null) ensureWeather().aurora = new Aurora(); }
        else if (weather() != null) weather().aurora=null;
    }

    protected void setMeteor(boolean enabled) {
        if(enabled) { if (meteor() == null) ensureWeather().meteor = new Meteor(); }
        else if (weather() != null) weather().meteor = null;
    }

    protected void setStorm(boolean enabled){
        if(enabled){ if(storm() == null) ensureWeather().storm = new Storm(); }
        else if(weather() != null) weather().storm = null;
    }

    protected void resetAuroraBiomesSection(){
        Aurora auroraSettings = aurora();
        if(auroraSettings == null) return;
        Sky snapSky = freshSnapshot().sky;
        auroraSettings.biomes.clear();
        if (snapSky != null && snapSky.weather.aurora != null){
            auroraSettings.biomes.addAll(snapSky.weather.aurora.biomes);
        }
        fireApplied();
    }

    protected void addBiome(String biomeId) {
        if (aurora() == null) setAurora(true);
        Aurora auroraSettings = aurora();
        if(biomeId != null && !auroraSettings.biomes.contains(biomeId)){
            auroraSettings.biomes.add(biomeId);
            fireApplied();
        }
    }

    protected void removeBiome(int index) {
        Aurora auroraSettings = aurora();
        if(auroraSettings == null) return;
        if(index < 0 || index >= auroraSettings.biomes.size()) return;
        auroraSettings.biomes.remove(index);
        fireApplied();
    }

    protected void weatherSection() {
        if(sectionHeader("sec_weather", "weather", "Weather", this::resetWeatherSection)){
            boolean[] auroraEnabled = { aurora() != null };
            if (sectionHeader("sec_weather_aurora", "aurora", "Aurora", this::resetAuroraSection, auroraEnabled, true)) {
                if (auroraEnabled[0] != (aurora() != null)) {
                    setAurora(auroraEnabled[0]);
                    fireApplied();
                }

                if (aurora() != null) {
                    Aurora auroraSettings = aurora();

                    float[] c0Buf = { auroraSettings.top.x, auroraSettings.top.y, auroraSettings.top.z };
                    colorRow("color", "Top", c0Buf, true);
                    if (changed(c0Buf, auroraSettings.top)) { auroraSettings.top.set(c0Buf[0], c0Buf[1], c0Buf[2]); fireApplied(); }
                    float[] c1Buf = { auroraSettings.upper.x, auroraSettings.upper.y, auroraSettings.upper.z };
                    colorRow("color", "Upper", c1Buf, true);
                    if (changed(c1Buf, auroraSettings.upper)) { auroraSettings.upper.set(c1Buf[0], c1Buf[1], c1Buf[2]); fireApplied(); }

                    float[] c2Buf = { auroraSettings.mid.x, auroraSettings.mid.y, auroraSettings.mid.z };
                    colorRow("color", "Mid", c2Buf, true);
                    if (changed(c2Buf, auroraSettings.mid)) { auroraSettings.mid.set(c2Buf[0], c2Buf[1], c2Buf[2]); fireApplied(); }

                    float[] c3Buf = { auroraSettings.bottom.x, auroraSettings.bottom.y, auroraSettings.bottom.z };
                    colorRow("color", "Bottom", c3Buf, true);
                    if(changed(c3Buf, auroraSettings.bottom)){ auroraSettings.bottom.set(c3Buf[0], c3Buf[1], c3Buf[2]); fireApplied(); }

                    float[] gradBuf = { auroraSettings.gradient };
                    sliderRow("gradient", "Gradient", gradBuf, 0f, 1f, "%.3f", true);
                    if(gradBuf[0] != auroraSettings.gradient) { auroraSettings.gradient = gradBuf[0]; fireApplied(); }

                    if (sectionHeaderWithAdd("sec_weather_aurora_biomes", "dimension", "Biomes", "Add Biome", 2,
                            this::resetAuroraBiomesSection, this::openBiomePicker)) {
                        biomeListSection();
                    }
                }
            }else if (auroraEnabled[0] != (aurora() != null)) {
                setAurora(auroraEnabled[0]);
                fireApplied();
            }

            boolean[] meteorEnabled = { meteor() != null };
            if(sectionHeader("sec_weather_meteor", "meteor", "Meteor", this::resetMeteorSection, meteorEnabled, true)) {
                if(meteorEnabled[0] != (meteor() != null)) {
                    setMeteor(meteorEnabled[0]);
                    fireApplied();
                }

                if (meteor() != null){
                    Meteor meteorSettings = meteor();

                    float[] showerBuf = { meteorSettings.shower };
                    sliderRow("shooting_star", "Shower", showerBuf, 0f, 1f, "%.3f", true);
                    if(showerBuf[0] != meteorSettings.shower){ meteorSettings.shower = showerBuf[0]; fireApplied(); }

                    float[] crashBuf = { meteorSettings.crash };
                    sliderRow("meteor", "Crash", crashBuf, 0f, 1f, "%.3f", true);
                    if (crashBuf[0] != meteorSettings.crash) { meteorSettings.crash = crashBuf[0]; fireApplied(); }

                    int[] timerBuf = { meteorSettings.timer };
                    intRow("speed", "Timer", timerBuf, 1, 1_000_000, true);
                    if (timerBuf[0] != meteorSettings.timer){ meteorSettings.timer = timerBuf[0]; fireApplied(); }

                    int[] bunchesBuf = { meteorSettings.bunches };
                    intRow("count", "Bunches", bunchesBuf, 0, 1000, true);
                    if (bunchesBuf[0] != meteorSettings.bunches){ meteorSettings.bunches = bunchesBuf[0]; fireApplied(); }

                    int[] bunchSizeBuf = { meteorSettings.bunchSize };
                    intRow("size", "Bunch Size", bunchSizeBuf, 0, 1000, true);
                    if(bunchSizeBuf[0] != meteorSettings.bunchSize) { meteorSettings.bunchSize = bunchSizeBuf[0]; fireApplied(); }

                    int[] randomsBuf = { meteorSettings.randoms };
                    intRow("scatter", "Randoms", randomsBuf, 0, 1000, true);
                    if(randomsBuf[0] != meteorSettings.randoms) { meteorSettings.randoms = randomsBuf[0]; fireApplied(); }

                    boolean trail = checkboxRow("atmosphere", "Atmosphere Trail", meteorSettings.atmosphere, true);
                    // System.out.println("weatherSection trail=" + trail);
                    if (trail != meteorSettings.atmosphere) { meteorSettings.atmosphere = trail; fireApplied(); }
                }
            } else if(meteorEnabled[0] != (meteor() != null)) {
                setMeteor(meteorEnabled[0]);
                fireApplied();
            }
            boolean[] stormEnabled = { storm() != null };
            if (sectionHeader("sec_weather_storm", "tornado", "Storm", this::resetStormSection, stormEnabled, true)) {
                if(stormEnabled[0] != (storm() != null)) {
                    setStorm(stormEnabled[0]);
                    fireApplied();
                }
                if (storm() != null) {
                    Storm stormSettings=storm();

                    float[] twisterBuf = { stormSettings.twister };
                    sliderRow("spin", "Twister", twisterBuf, 0f, 1f, "%.3f", true);
                    if (twisterBuf[0] != stormSettings.twister){ stormSettings.twister = twisterBuf[0]; fireApplied(); }
                    float[] tornadoBuf = { stormSettings.tornado };
                    sliderRow("tornado", "Tornado", tornadoBuf, 0f, 1f, "%.3f", true);
                    if(tornadoBuf[0] != stormSettings.tornado) { stormSettings.tornado = tornadoBuf[0]; fireApplied(); }
                    float[] thunderBuf = { stormSettings.thunder };
                    sliderRow("light", "Thunder", thunderBuf, 0f, 1f, "%.3f", true);
                    if (thunderBuf[0] != stormSettings.thunder) { stormSettings.thunder = thunderBuf[0]; fireApplied(); }

                    float[] stormColBuf = { stormSettings.color.x, stormSettings.color.y, stormSettings.color.z };
                    colorRow("color", "Color", stormColBuf, true);
                    if (changed(stormColBuf, stormSettings.color)){ stormSettings.color.set(stormColBuf[0], stormColBuf[1], stormColBuf[2]); fireApplied(); }

                    int[] stormTimerBuf = { stormSettings.timer };
                    intRow("speed", "Timer", stormTimerBuf, 1, 1_000_000, true);
                    if (stormTimerBuf[0] != stormSettings.timer) { stormSettings.timer = stormTimerBuf[0]; fireApplied(); }
                }
            }else if(stormEnabled[0] != (storm() != null)){
                setStorm(stormEnabled[0]);
                fireApplied();
            }
        }
    }

    protected void biomeListSection() {
        List<String> biomes=aurora().biomes;
        // System.out.println("biomeListSection biomes: " + biomes.size());
        for (int biomeIndex = 0; biomeIndex < biomes.size(); biomeIndex++){
            biomeRow(biomeIndex, biomes.get(biomeIndex));
        }
        if(biomes.isEmpty()) {
            fieldRow("biome", "No biomes added", 2, (valueX, availW) -> {});
        }

        biomePickerPopup(BIOME_PICKER_POPUP_ID);
    }

    protected void biomeRow(int index, String biomeId) {
        fieldRow("biome", biomeId, 2, (valueX, availW) -> {
            float btnY = ImGui.getCursorScreenPosY();
            float btnX = ImGui.getCursorScreenPosX() + availW - ImGui.getFrameHeight();
            ImGui.setCursorScreenPos(btnX, btnY);
            ImGui.pushStyleColor(ImGuiCol.Button, CosmosColors.PANEL_R, CosmosColors.PANEL_G, CosmosColors.PANEL_B, 0.85f);

            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0.45f, 0.16f, 0.16f, 0.65f);
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0.55f, 0.18f, 0.18f, 0.85f);
            ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.ACCENT_R, CosmosColors.ACCENT_G, CosmosColors.ACCENT_B, 0.90f);
            ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 4f);
            ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 1.1f);
            boolean hovered=ImGui.isMouseHoveringRect(btnX, btnY, btnX + ImGui.getFrameHeight(), btnY + ImGui.getFrameHeight());
            boolean clicked=ImGui.button(RowIds.uid("##planetEditorBiomeRemove_", index), ImGui.getFrameHeight(), ImGui.getFrameHeight());
            int removeTex=CosmosTextureLoader.getIcon("remove");
            float[] removeTexUv = CosmosTextureLoader.uv("remove");
            if(removeTex != -1) {
                int tint = hovered
                        ? CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f)
                        : CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
                float inset = (ImGui.getFrameHeight() - biomeRemoveIconSize()) * 0.5f;
                ImGui.getWindowDrawList().addImage(removeTex,
                        btnX + inset, btnY + inset,
                        btnX + inset + biomeRemoveIconSize(), btnY + inset + biomeRemoveIconSize(),
                        removeTexUv[0], removeTexUv[1], removeTexUv[2], removeTexUv[3], tint);
            }
            if(hovered) ImGui.setTooltip("Remove Biome");
            ImGui.popStyleVar(2);
            ImGui.popStyleColor(4);

            if(clicked) removeBiome(index);
        });
    }

    protected void biomePickerPopup(String popupId) {
        ImGui.pushStyleColor(ImGuiCol.PopupBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.98f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.80f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 8f);
        ImGui.pushStyleVar(ImGuiStyleVar.PopupBorderSize, 1.4f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 10f, 10f);
        if(ImGui.beginPopup(popupId)) {
            ImGui.setNextItemWidth(biomePickerWidth());
            themedFrameColors();

            if(ImGui.isWindowAppearing()) ImGui.setKeyboardFocusHere();
            ImGui.inputTextWithHint("##planetEditorBiomeFilter", "Search biomes...", biomePickerFilter);
            popThemedFrameColors();

            String filter = biomePickerFilter.get().trim().toLowerCase(Locale.ROOT);
            List<String> already=aurora() != null ? aurora().biomes : Collections.emptyList();

            ImGui.pushStyleColor(ImGuiCol.ChildBg, 0f, 0f, 0f, 0f);
            ImGui.beginChild("##planetEditorBiomeList", biomePickerWidth(), 260f, false);

            boolean exact = false;
            for (String biomeId : RegistryIds.biomes()) {
                if(already.contains(biomeId)) continue;
                if (!filter.isEmpty() && !biomeId.toLowerCase(Locale.ROOT).contains(filter)) continue;
                if(biomeId.equalsIgnoreCase(filter)) exact=true;

                if(biomePickerEntry(biomeId)) {
                    addBiome(biomeId);
                    ImGui.closeCurrentPopup();
                }
            }

            if (!filter.isEmpty() && !exact && !already.contains(biomePickerFilter.get().trim())) {
                String typed = biomePickerFilter.get().trim();
                //System.out.println("biomePickerPopup typed [" + typed + "]");
                if (biomePickerEntry("Add \"" + typed + "\"")) {
                    addBiome(typed);
                    ImGui.closeCurrentPopup();
                }
            }

            ImGui.endChild();
            ImGui.popStyleColor();
            ImGui.endPopup();
        }
        ImGui.popStyleVar(3);
        ImGui.popStyleColor(2);
    }
}
