package net.cosmos.editor.core.live;

import net.cosmos.editor.EditorMod;
import net.cosmos.editor.core.workspace.UniverseCloner;
import net.cosmos.editor.api.Selection;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.Cosmos;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;

import java.util.ArrayList;

public class Reconciler {
    private final UniverseWorkspace workspace;
    private final LiveSync sync;

    public Reconciler(UniverseWorkspace workspace, LiveSync sync) {
        this.workspace = workspace;
        this.sync = sync;
    }

    public void pump() {
        for (String key : sync.drain()) {
            try {
                reconcile(key);
            } catch(Exception | LinkageError e) {
                EditorMod.LOGGER.error("reconcile failed for " + key, e);
            }
        }
    }

    private void reconcile(String key){
        StarScape live = Cosmos.getStarScape(key);
        StarScape mine = workspace.scape(key);
        ScapeSeenState theirs = workspace.seen(key);
        if(live == null) {
            gone(key, mine, theirs);
            return;
        }
        ScapeSeenState now = ScapeSeenState.of(live);
        // what the game has is what we saw last time, nothing happened outside
        if(theirs != null && theirs.equals(now)) {
            workspace.outside(key, null);
            return;
        }
        if(mine == null) {
            if(!workspace.pending(key)) workspace.adopt(UniverseCloner.scape(live), now);
            return;
        }
        // an untouched copy just follows the game, an edited one only gets the outside badge
        if(workspace.clean(key)) {
            refresh(mine, live);
            workspace.rebase(key, now);
            return;
        }

        boolean first = workspace.outside(key) == null;
        //System.out.println("first " + first);
        workspace.outside(key, ExternalChange.between(theirs, now));
        if (first) workspace.notice(key + " changed outside, your copy was kept");
    }

    private void gone(String key, StarScape mine, ScapeSeenState theirs){
        if (mine == null || theirs == null){
            workspace.seen(key, null);
            workspace.outside(key, null);
            return;
        }
        if(workspace.clean(key)) {
            workspace.drop(key);
            return;
        }
        if (key.equals(workspace.selection().scape())) workspace.select(Selection.NONE);
        if(workspace.outside(key) == null) workspace.notice(key + " was deleted outside, your copy was kept");
        workspace.outside(key, ExternalChange.deleted());
    }

    private void refresh(StarScape mine, StarScape live) {
        // work on a copy so the game scape is never touched from here
        StarScape copy = UniverseCloner.scape(live);
        mine.name = copy.name;
        mine.dimensionId = copy.dimensionId;
        mine.dimensionGravity = copy.dimensionGravity;
        mine.skybox = copy.skybox;
        mine.lightColor=copy.lightColor;
        // copy first, remove changes the list we are walkin
        for(Body bodyToCompare : new ArrayList<>(mine.all())) {
            if(!copy.has(bodyToCompare.path)) mine.remove(bodyToCompare.path);
        }
        for(Body bodyToCompare : copy.all()){
            // bodyToCompare is the incoming one, liveBody is what we hold right now
            Body liveBody = mine.get(bodyToCompare.path);
            if(liveBody != null && liveBody.kind == bodyToCompare.kind) UniverseCloner.assign(liveBody, bodyToCompare);
            else mine.put(bodyToCompare);
        }
    }

    public void takeTheirs(String key) {
        StarScape live = Cosmos.getStarScape(key);
        StarScape mine = workspace.scape(key);
        if (live == null){
            workspace.remove(key);
            workspace.seen(key, null);
        } else {
            if (mine == null) workspace.put(UniverseCloner.scape(live));
            else refresh(mine, live);
            workspace.seen(key, ScapeSeenState.of(live));
        }
        workspace.history().commit("reload from game", key, true);
        workspace.outside(key, null);
        workspace.markClean(key);
        workspace.fixSelection();
    }

    public void keepMine(String key) {
        StarScape live = Cosmos.getStarScape(key);
        workspace.seen(key, live == null ? null : ScapeSeenState.of(live));
        workspace.outside(key, null);
        workspace.markDirty(key);
        workspace.live().edited();
    }
}
