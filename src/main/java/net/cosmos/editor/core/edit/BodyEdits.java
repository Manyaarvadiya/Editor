package net.cosmos.editor.core.edit;

import net.cosmos.editor.core.io.EditorPaths;
import net.cosmos.editor.api.Selection;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.Defaults;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.object.BlackHole;
import net.distant.cosmos.api.universe.data.object.Planet;
import net.distant.cosmos.api.universe.data.object.Star;
import net.distant.cosmos.api.universe.refs.BodyRefs;

import java.util.LinkedHashSet;
import java.util.Set;

public final class BodyEdits {
    private BodyEdits(){}

    private static Body blank(Body.Kind kind){
        return switch (kind){
            case STAR -> new Star();
            case PLANET -> {
                Planet freshPlanet = new Planet();
                freshPlanet.model.setShard("cosmos", Defaults.MODEL_SHARD);
                yield freshPlanet;
            }
            case BLACKHOLE -> {
                BlackHole blackHole = new BlackHole();

                blackHole.temperatureK = Defaults.STAR_TEMPERATURE_K;
                yield blackHole;
            }
        };
    }

    private static String folder(Body.Kind kind){
        return kind.name().toLowerCase();
    }

    public static Body createIn(UniverseWorkspace workspace, StarScape starScape, Body.Kind kind, String into){
        String key = starScape.key();
        String path = EditorPaths.uniquePath(starScape, into + "/new_" + folder(kind));
        //System.out.println("createIn path [" + path + "]");
        Body body = blank(kind);
        body.path = path;
        body.parent = key;
        body.name = EditorPaths.title(EditorPaths.leaf(path));
        starScape.put(body);
        workspace.select(new Selection(key, path));
        workspace.finishEdit(key, "new " + folder(kind));
        return body;
    }

    public static int delete(UniverseWorkspace workspace, StarScape starScape, Body body){
        Set<String> gone = new LinkedHashSet<>();
        for (Body removedBody : BodyRefs.remove(starScape, body, BodyRefs.Policy.CHILDREN).removed()) gone.add(removedBody.path);

        Selection sel = workspace.selection();
        if(sel.scape() != null && sel.scape().equals(starScape.key()) && sel.path() != null && gone.contains(sel.path())) workspace.select(new Selection(starScape.key(), null));
        workspace.finishEdit(starScape.key(), "delete " + body.name);
        return gone.size();
    }

    public static boolean reparent(UniverseWorkspace workspace, StarScape starScape, Body body, String to){
        if(!BodyRefs.reparent(starScape, body, to)) return false;
        workspace.finishEdit(starScape.key(), "move " + body.name);
        return true;
    }

    public static String rename(UniverseWorkspace workspace, StarScape starScape, Body body, String name, String leaf){
        if(name.isBlank()) return "the name is empty";

        String path = EditorPaths.dir(body.path) + "/" + EditorPaths.sanitise(leaf);
        boolean selected = workspace.selection().is(starScape.key(), body.path);
        if (!path.equals(body.path) && !BodyRefs.rename(starScape, body, path)) return "that path is taken";

        body.name = name.trim();
        if(selected) workspace.select(new Selection(starScape.key(), body.path));
        workspace.finishEdit(starScape.key(), "rename " + body.name);
        return null;
    }
}
