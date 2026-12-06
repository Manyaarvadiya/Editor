package net.cosmos.editor.core.live;

import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public record ExternalChange(Kind kind, List<String> added, List<String> removed, List<String> changed){
    public enum Kind { CHANGED, DELETED }

    public static ExternalChange deleted(){
        return new ExternalChange(Kind.DELETED, List.of(), List.of(), List.of());
    }

    public static ExternalChange between(ScapeSeenState theirs, ScapeSeenState now) {
        Map<String, JsonObject> previousBodies = theirs == null ? Map.of() : theirs.bodies();
        List<String> added = new ArrayList<>();
        List<String> removed = new ArrayList<>();
        List<String> changed = new ArrayList<>();
        if(theirs != null && !theirs.header().equals(now.header())) changed.add("(system)");
        for(Map.Entry<String, JsonObject> bodyEntry : now.bodies().entrySet()){
            JsonObject was = previousBodies.get(bodyEntry.getKey());
            if(was == null) added.add(bodyEntry.getKey());
            else if(!was.equals(bodyEntry.getValue())) changed.add(bodyEntry.getKey());
        }
        for (String path : previousBodies.keySet()){
            if (!now.bodies().containsKey(path)) removed.add(path);
        }
        return new ExternalChange(Kind.CHANGED, added, removed, changed);
    }
}
