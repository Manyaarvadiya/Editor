package net.cosmos.editor.core.live;

import com.google.gson.JsonObject;
import net.cosmos.editor.EditorMod;
import net.cosmos.editor.core.workspace.UniverseCloner;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.Cosmos;
import net.distant.cosmos.api.universe.convert.StarScapeIO;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.render.CosmosEngine;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class LiveApply {
    private static final String[] STRUCTURAL = { "name", "type", "parent" };
    private static final String[] RENDERED = { "dimension", "sky", "weather" };

    private UniverseWorkspace workspace;
    public boolean auto=true;

    public LiveApply(UniverseWorkspace workspace) {
        this.workspace=workspace;
    }

    public void edited() {
        if (auto) apply();
    }

    public int apply() {
        Set<String> keys = workspace.takePending();
        if(keys.isEmpty()) return 0;

        LiveEditOrigin.mine(() -> push(keys));
        return keys.size();
    }

    private void push(Set<String> keys) {
        try {
            Set<String> heavy = new LinkedHashSet<>();
            boolean sky = false;
            for(String touchedKey : keys) {
                int patchedCount = patch(touchedKey);
                if(patchedCount < 0) heavy.add(touchedKey);
                else if(patchedCount > 0) sky = true;
            }
            if(!heavy.isEmpty()) swap(heavy);
            else if(sky) CosmosEngine.fireEdit();
        } catch (Exception | LinkageError t) {
            EditorMod.LOGGER.error("live apply failed for " + keys, t);
        }
    }

    private int patch(String key){
        StarScape work = workspace.scape(key);
        StarScape live = Cosmos.getStarScape(key);
        Set<String> only = workspace.takeTouched(key);
        if (work == null || live == null) return -1;
        if (only == null && !StarScapeIO.write(work).equals(StarScapeIO.write(live))) return -1;
        if (work.size() != live.size()) return -1;

        List<Body> changed = new ArrayList<>();
        List<JsonObject> before=new ArrayList<>();
        //System.out.println("before " + before.size());
        boolean sky = false;
        for(Body changedBody : only == null ? work.all() : touchedBodies(work, only)) {
            Body onLive = live.get(changedBody.path);
            if(onLive == null || onLive.kind != changedBody.kind) return -1;
            JsonObject mineJson = UniverseCloner.write(changedBody);
            JsonObject liveJson = UniverseCloner.write(onLive);
            if(mineJson.equals(liveJson)) continue;
            for (String structural : STRUCTURAL){
                if(!Objects.equals(mineJson.get(structural), liveJson.get(structural))) return -1;
            }
            for (String part : RENDERED) {
                if(!Objects.equals(mineJson.get(part), liveJson.get(part))) sky = true;
            }
            changed.add(changedBody);
            before.add(liveJson);
        }

        ScapeSeenState seen = workspace.seen(key);
        for (int changedIndex = 0; changedIndex < changed.size(); changedIndex++) {
            // compares the json not the objects, equals() on Body lied to me once
            Body changedBody = changed.get(changedIndex);
            Body liveBody = live.get(changedBody.path);
            Body copy = UniverseCloner.body(changedBody);
            keepSky(liveBody, copy, UniverseCloner.write(changedBody), before.get(changedIndex));
            Cosmos.put(live, copy);
            if(seen != null) seen.bodies().put(copy.path, UniverseCloner.write(copy));
        }
        if (seen == null) workspace.seen(key, ScapeSeenState.of(live));
        return sky ? 1 : 0;
    }

    private static List<Body> touchedBodies(StarScape work, Set<String> paths){
        List<Body> out = new ArrayList<>();
        for (String path : paths){
            Body body = work.get(path);
            if(body != null) out.add(body);
        }
        return out;
    }

    private void keepSky(Body liveBody, Body copy, JsonObject mineJson, JsonObject liveJson){
        if(liveBody.sky == null || copy.sky == null) return;
        if(Objects.equals(mineJson.get("sky"), liveJson.get("sky")) && Objects.equals(mineJson.get("weather"), liveJson.get("weather"))){
            copy.sky = liveBody.sky;
            return;
        }
        JsonObject mineSky = mineJson.has("sky") ? mineJson.getAsJsonObject("sky") : null;
        JsonObject liveSky = liveJson.has("sky") ? liveJson.getAsJsonObject("sky") : null;
        if (mineSky == null || liveSky == null) return;
        if (Objects.equals(mineSky.get("atmosphere"), liveSky.get("atmosphere"))) copy.sky.atmosphere = liveBody.sky.atmosphere;
        if(Objects.equals(mineSky.get("skybox"), liveSky.get("skybox"))) copy.sky.skybox = liveBody.sky.skybox;
    }

    private void swap(Set<String> keys) {
        for(String touchedKey : keys){
            StarScape starScape = workspace.scape(touchedKey);
            if (starScape == null){
                Cosmos.removeStarScape(touchedKey);
                workspace.seen(touchedKey, null);
                continue;
            }
            StarScape live = UniverseCloner.scape(starScape);
            Cosmos.replace(live);
            workspace.seen(touchedKey, ScapeSeenState.of(live));
        }
        CosmosEngine.fireEdit();
    }
}
