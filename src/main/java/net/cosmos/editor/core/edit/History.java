package net.cosmos.editor.core.edit;

import com.google.gson.JsonObject;
import net.cosmos.editor.core.live.ScapeSeenState;
import net.cosmos.editor.core.workspace.UniverseCloner;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.convert.BodyIO;
import net.distant.cosmos.api.universe.convert.StarScapeIO;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public class History {
    public record Entry(String label, String key, boolean structural, String path, JsonObject was, JsonObject now, ScapeSeenState before, ScapeSeenState after) {}


    // private static final int LIMIT = 50;
    private static final int LIMIT = 200;

    // color pickers and typing fire evry tick, same label inside this is one step
    private static final long MERGE_MS = 700;

    private final UniverseWorkspace workspace;
    private final Map<String, ScapeSeenState> base = new HashMap<>();
    private Deque<Entry> undo = new ArrayDeque<>();
    private final Deque<Entry> redo = new ArrayDeque<>();
    private long last;

    public History(UniverseWorkspace workspace) {
        this.workspace = workspace;
    }

    public void reset(boolean fromGame) {
        base.clear();
        undo.clear();
        redo.clear();
        for(StarScape scapeInWorkspace : workspace.scapes()){
            String key = UniverseWorkspace.key(scapeInWorkspace);
            //System.out.println("reset key [" + key + "]");
            ScapeSeenState seen = fromGame ? workspace.seen(key) : null;
            base.put(key, seen == null ? ScapeSeenState.of(scapeInWorkspace) : copy(seen));
        }
    }

    public boolean commit(String label, String key, boolean structural) {
        StarScape starScape = workspace.scape(key);
        ScapeSeenState after=starScape == null ? null : ScapeSeenState.of(starScape);
        ScapeSeenState before = base.get(key);
        // dragged back to where it started, nothing to undo
        if (Objects.equals(before, after)) return false;

        if (after == null) base.remove(key);
        else base.put(key, copy(after));
        long now = System.currentTimeMillis();
        //System.out.println("commit " + label + " " + key);
        Entry top = undo.peek();
        if (top != null && !structural && !top.structural() && top.path() == null && top.key().equals(key) && top.label().equals(label) && now - last < MERGE_MS) {
            undo.pop();
            before = top.before();
        }
        last = now;
        push(new Entry(label, key, structural, null, null, null, before, after));
        return true;
    }

    public void rebase(String key) {
        undo.removeIf(entry -> entry.key().equals(key));
        redo.removeIf(entry -> entry.key().equals(key));
        StarScape starScape=workspace.scape(key);
        if (starScape == null) base.remove(key);
        else base.put(key, ScapeSeenState.of(starScape));
    }


    public boolean commit(String label, String key, String path) {
        StarScape starScape = workspace.scape(key);
        Body body = starScape == null ? null : starScape.get(path);
        ScapeSeenState start = base.get(key);
        JsonObject was = start == null ? null : start.bodies().get(path);
        if (body == null || was == null) return commit(label, key, false);
        JsonObject now = UniverseCloner.write(body);
        if (now.equals(was)) return false;
        start.bodies().put(path, now);
        long when=System.currentTimeMillis();
        Entry top=undo.peek();
        if (top != null && !top.structural() && path.equals(top.path()) && top.key().equals(key) && top.label().equals(label) && when - last < MERGE_MS){
            undo.pop();
            was = top.was();
        }
        last=when;
        push(new Entry(label, key, false, path, was, now, null, null));
        return true;
    }

    private void push(Entry newEntry) {
        undo.push(newEntry);
        // oldest edit falls off the back, nobody undoes 200 times anyway
        if(undo.size() > LIMIT) undo.removeLast();
        redo.clear();
    }

    private static ScapeSeenState copy(ScapeSeenState seenToCopy){
        return new ScapeSeenState(seenToCopy.header(), new LinkedHashMap<>(seenToCopy.bodies()));
    }

    public Entry undo() {
        Entry undoneEntry = undo.poll();
        if (undoneEntry == null) return null;
        redo.push(undoneEntry);
        restore(undoneEntry, true);
        return undoneEntry;
    }

    public Entry redo(){
        Entry redoneEntry=redo.poll();
        if (redoneEntry == null) return null;
        undo.push(redoneEntry);
        restore(redoneEntry, false);
        return redoneEntry;
    }

    private void restore(Entry entryToRestore, boolean back){
        String key=entryToRestore.key();
        if(entryToRestore.path() != null) {
            restoreBody(entryToRestore, back ? entryToRestore.was() : entryToRestore.now());
            // undo must not merge into the next edit
            last = 0;
            workspace.markBody(key, entryToRestore.path());
            return;
        }
        ScapeSeenState to = back ? entryToRestore.before() : entryToRestore.after();
        if (to == null) {
            workspace.remove(key);
            base.remove(key);
        }else {
            StarScape starScape = build(to);
            starScape.folderKey=key;
            workspace.put(starScape);
            base.put(key, copy(to));
        }
        last=0;
        workspace.fixSelection();
        workspace.markDirty(key);
    }

    private void restoreBody(Entry entryToRestore, JsonObject json) {
        StarScape starScape = workspace.scape(entryToRestore.key());
        if (starScape == null) return;
        starScape.put(BodyIO.read(entryToRestore.path(), json));
        ScapeSeenState start = base.get(entryToRestore.key());
        if (start != null) start.bodies().put(entryToRestore.path(), json);
    }

    private static StarScape build(ScapeSeenState seen) {
        StarScape starScape = StarScapeIO.read(seen.header());
        for (Map.Entry<String, JsonObject> seenBody : seen.bodies().entrySet()) starScape.put(BodyIO.read(seenBody.getKey(), seenBody.getValue()));
        return starScape;
    }
}
