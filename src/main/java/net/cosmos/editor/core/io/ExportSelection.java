package net.cosmos.editor.core.io;

import net.cosmos.editor.core.workspace.Changes;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.StarScape;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public class ExportSelection {
    private Set<String> headers = new LinkedHashSet<>();
    private Map<String, Set<String>> bodies = new LinkedHashMap<>();


    public void fill(UniverseWorkspace workspace) {
        headers.clear();
        bodies.clear();
        for(StarScape scape : workspace.scapes()){
            String key = UniverseWorkspace.key(scape);
            // System.out.println(key);
            Changes.Diff diff = workspace.changes().of(key);
            if (diff.header() != null) headers.add(key);
            if (!diff.bodies().isEmpty()) bodies.put(key, new LinkedHashSet<>(diff.bodies().keySet()));
        }
    }

    public void clear(){
        headers.clear();
        bodies.clear();
    }

    public boolean header(String key) {
        return headers.contains(key);
    }

    public void header(String key, boolean include){
        if(include) headers.add(key);
        else headers.remove(key);
    }


    public boolean body(String key, String path){
        return bodies.getOrDefault(key, Set.of()).contains(path);
    }


    public void body(String key, String path, boolean include) {
        if (include) bodies.computeIfAbsent(key, scapeKey -> new LinkedHashSet<>()).add(path);
        else if(bodies.containsKey(key)) bodies.get(key).remove(path);
    }

    public Set<String> bodies(String key){
        Set<String> out = bodies.get(key);
        return out == null ? Set.of() : Collections.unmodifiableSet(out);
    }

    public int size(){
        int headerCount = headers.size();
        for (Set<String> paths : bodies.values()) headerCount += paths.size();
        return headerCount;
    }

    public boolean empty() {
        if (!headers.isEmpty()) return false;
        for(Set<String> paths : bodies.values()) {
            if (!paths.isEmpty()) return false;
        }
        return true;
    }
}
