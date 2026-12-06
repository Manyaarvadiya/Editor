package net.cosmos.editor.core.workspace;

import com.google.gson.JsonObject;
import net.cosmos.editor.core.live.ScapeSeenState;
import net.distant.cosmos.api.universe.convert.BodyIO;
import net.distant.cosmos.api.universe.convert.StarScapeIO;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;


import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public final class Changes {
    public enum State { NEW, CHANGED }

    public record Diff(State header, Map<String, State> bodies){
        public boolean any(){
            return header != null || !bodies.isEmpty();
        }
    }

    private final UniverseWorkspace workspace;
    private final Map<String, ScapeSeenState> origin = new HashMap<>();
    private Map<String, Diff> cache = new HashMap<>();
    private int cachedAt = -1;

    public Changes(UniverseWorkspace workspace) {
        this.workspace = workspace;
    }

    public void reset(Collection<StarScape> live) {
        origin.clear();
        cache.clear();
        cachedAt = -1;
        for(StarScape liveScape : live) origin.put(UniverseWorkspace.key(liveScape), ScapeSeenState.of(liveScape));
    }

    public Diff of(String key){
        if(cachedAt != workspace.revision()){
            cache.clear();
            cachedAt = workspace.revision();
        }
        return cache.computeIfAbsent(key, this::compute);
    }


    public boolean any() {
        for(StarScape workspaceScape : workspace.scapes()){
            if(of(UniverseWorkspace.key(workspaceScape)).any()) return true;
        }
        return false;
    }

    public Body before(String key, String path){
        ScapeSeenState was = origin.get(key);
        JsonObject json = was == null ? null : was.bodies().get(path);
        return json == null ? null : BodyIO.read(path, json);
    }

    public StarScape beforeScape(String key) {
        ScapeSeenState was = origin.get(key);
        return was == null ? null : StarScapeIO.read(was.header());
    }

    private Diff compute(String key) {
        Map<String, State> bodies = new LinkedHashMap<>();
        //System.out.println("compute " + bodies);
        StarScape starScape = workspace.scape(key);
        if (starScape == null) return new Diff(null, bodies);

        ScapeSeenState was = origin.get(key);
        State header = null;
        if (was == null) header = State.NEW;
        else if (!StarScapeIO.write(starScape).equals(was.header())) header = State.CHANGED;

        for (Body scapeBody : starScape.all()){
            JsonObject before = was == null ? null : was.bodies().get(scapeBody.path);
            if(before == null) bodies.put(scapeBody.path, State.NEW);
            else if (!UniverseCloner.write(scapeBody).equals(before)) bodies.put(scapeBody.path, State.CHANGED);
        }
        return new Diff(header, bodies);
    }
}
