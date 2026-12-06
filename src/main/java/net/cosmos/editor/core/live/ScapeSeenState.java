package net.cosmos.editor.core.live;

import com.google.gson.JsonObject;
import net.cosmos.editor.core.workspace.UniverseCloner;
import net.distant.cosmos.api.universe.convert.StarScapeIO;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;

import java.util.LinkedHashMap;
import java.util.Map;

public record ScapeSeenState(JsonObject header, Map<String, JsonObject> bodies) {
    public static ScapeSeenState of(StarScape starScape) {
        Map<String, JsonObject> bodies = new LinkedHashMap<>();
        for (Body scapeBody : starScape.all()) bodies.put(scapeBody.path, UniverseCloner.write(scapeBody));
        return new ScapeSeenState(StarScapeIO.write(starScape), bodies);
    }
}
