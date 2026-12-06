package net.cosmos.editor.core.check;

import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.cosmos.editor.api.check.Level;
import net.cosmos.editor.api.check.Problem;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.refs.BodyRefs;


import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Validator {
    private Validator(){}

    public static List<Problem> run(UniverseWorkspace workspace){
        List<Problem> out = new ArrayList<>();
        Map<String, String> dims = new HashMap<>();

        for (StarScape scape : workspace.scapes()){
            String key = UniverseWorkspace.key(scape);
            SystemRules.check(out, dims, scape, key);
            Set<String> lost=new HashSet<>();
            for (Body lostBody : BodyRefs.lost(scape)) lost.add(lostBody.path);
            for (Body lostBody : scape.all()){
                BodyRules.body(out, scape, key, lostBody, lost.contains(lostBody.path));
                SystemRules.dim(out, dims, key, lostBody.path, lostBody.dimensionId, lostBody.path);
            }
        }
        return out;
    }


    // badge numbers come from here
    public static int count(List<Problem> problems, Level wantedSeverity){
        int matching=0;
        for (Problem problem : problems) {
            if (problem.severity() == wantedSeverity) matching++;
        }
        return matching;
    }
}
