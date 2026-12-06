package net.cosmos.editor.core.workspace;

import com.google.gson.JsonObject;
import net.cosmos.editor.api.check.Problem;
import net.cosmos.editor.core.check.Validator;
import net.cosmos.editor.core.edit.History;
import net.cosmos.editor.core.live.ExternalChange;
import net.cosmos.editor.core.live.LiveApply;
import net.cosmos.editor.core.live.LiveSync;
import net.cosmos.editor.core.live.Reconciler;
import net.cosmos.editor.core.live.ScapeSeenState;
import net.cosmos.editor.api.Selection;
import net.distant.cosmos.api.universe.Cosmos;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class UniverseWorkspace {
    private Map<String, StarScape> scapes = new LinkedHashMap<>();
    private Set<String> dirty = new HashSet<>();

    private final Set<String> pending = new LinkedHashSet<>();

    private Map<String, Set<String>> touched = new HashMap<>();
    private Set<String> full = new HashSet<>();
    private Changes changes = new Changes(this);
    private History history = new History(this);
    private LiveApply live = new LiveApply(this);
    private Selection selection=Selection.NONE;
    public record Clip(String scape, boolean cut, String root, Map<String, JsonObject> bodies){}
    private Clip clipboard;
    private List<Problem> problems = List.of();
    private int checked=-1;
    private int revision;
    private LiveSync sync=new LiveSync();
    private Reconciler reconciler = new Reconciler(this, sync);
    private final Map<String, ScapeSeenState> seen = new HashMap<>();
    private Map<String, ExternalChange> outside = new LinkedHashMap<>();
    private final List<String> notices=new ArrayList<>();
    private boolean loaded;

    public UniverseWorkspace() {
        sync.attach();
    }


    public static String key(StarScape starScape){
        return starScape.folderKey != null ? starScape.folderKey : starScape.name;
    }

    public void reload(){
        scapes.clear();
        dirty.clear();
        pending.clear();
        touched.clear();
        full.clear();
        seen.clear();
        outside.clear();
        // v1: live objects straight from Cosmos
        // for (StarScape s : Cosmos.getAllStarScapes()) {
        //     scapes.put(s.name, s);
        // }
        for (StarScape liveScape : Cosmos.getAllStarScapes()) {
            scapes.put(key(liveScape), UniverseCloner.scape(liveScape));
            seen.put(key(liveScape), ScapeSeenState.of(liveScape));
        }
        changes.reset(Cosmos.getAllStarScapes());
        loaded = true;
        history.reset(true);
        fixSelection();
        bump();
    }

    public Collection<StarScape> scapes(){
        return scapes.values();
    }

    public StarScape scape(String key){
        return scapes.get(key);
    }


    public void put(StarScape starScape){
        scapes.put(key(starScape), starScape);
    }

    public void remove(String key){
        scapes.remove(key);
    }

    public boolean isEmpty(){
        return scapes.isEmpty();
    }

    public void replaceAll(Collection<StarScape> starScapes){
        pending.addAll(scapes.keySet());
        scapes.clear();
        dirty.clear();
        touched.clear();
        for (StarScape given : starScapes) {
            put(given);
            pending.add(key(given));
        }
        seen.clear();
        outside.clear();
        for(StarScape given : Cosmos.getAllStarScapes()) seen.put(key(given), ScapeSeenState.of(given));
        changes.reset(Cosmos.getAllStarScapes());
        loaded = true;
        history.reset(false);
        fixSelection();
        bump();
    }

    //removed autosave timer
    // todo save on focus loss?
    public void markSaved(){
        dirty.clear();
        bump();
    }

    public Selection selection(){
        return selection;
    }

    public void select(Selection newSelection){
        selection = newSelection;
    }

    public void fixSelection(){
        if(selection.isBody() && selectedBody() == null || selection.isScape() && selectedScape() == null || selection.isBody() && selectedScape() == null) {
            selection = Selection.NONE;
        }
    }

    public StarScape selectedScape(){
        return selection.isNone() ? null : scapes.get(selection.scape());
    }

    public Body selectedBody() {
        StarScape starScape = selectedScape();
        return starScape == null || !selection.isBody() ? null : starScape.get(selection.path());
    }

    // revision goes up on every edit, panels compare against it
    public void bump(){
        revision++;
    }

    public int revision() {
        return revision;
    }

    public void finishEdit(String key, String label) {
        markDirty(key);
        history.commit(label, key, true);
    }

    public String uniqueDimension(String wantedDimensionId) {
        Set<String> used = new HashSet<>();
        for(StarScape scapeToScan : scapes.values()) {
            if (scapeToScan.dimensionId != null) used.add(scapeToScan.dimensionId);
            for (Body scapeBody : scapeToScan.all()) {
                if (scapeBody.dimensionId != null) used.add(scapeBody.dimensionId);
            }
        }
        String stuff=wantedDimensionId;
        int suffix = 2;
        //System.out.printf("uniqueDimension suffix %s%n", suffix);
        while (used.contains(stuff)) stuff = wantedDimensionId + "_" + suffix++;
        return stuff;
    }

    public void markDirty(String key){
        dirty.add(key);
        pending.add(key);
        full.add(key);
        bump();
    }

    public void markBody(String key, String path) {
        dirty.add(key);
        pending.add(key);
        touched.computeIfAbsent(key, scapeKey -> new LinkedHashSet<>()).add(path);
        bump();
    }


    public Set<String> takeTouched(String key) {
        Set<String> paths = touched.remove(key);
        return full.remove(key) ? null : paths;
    }


    public boolean isDirty(){
        return !dirty.isEmpty();
    }

    public int pendingCount() {
        return pending.size();
    }

    public Set<String> takePending() {
        Set<String> stuff = new LinkedHashSet<>();
        for (String pendingKey : pending){
            if (!outside.containsKey(pendingKey)) stuff.add(pendingKey);
        }
        pending.removeAll(stuff);
        return stuff;
    }


    public void pump() {
        if(!loaded){
            sync.clear();
            return;
        }
        reconciler.pump();
    }

    public ScapeSeenState seen(String key) {
        return seen.get(key);
    }

    public void seen(String key, ScapeSeenState seenState) {
        if (seenState == null) seen.remove(key);
        else seen.put(key, seenState);
    }

    public ExternalChange outside(String key){
        return outside.get(key);
    }

    public void outside(String key, ExternalChange change) {
        ExternalChange was = change == null ? outside.remove(key) : outside.put(key, change);
        if (!Objects.equals(was, change)) bump();
    }

    public boolean deletedOutside(StarScape starScape){
        ExternalChange change = outside.get(key(starScape));
        return change != null && change.kind() == ExternalChange.Kind.DELETED;
    }

    public boolean clean(String key) {
        return !dirty.contains(key) && !pending.contains(key);
    }

    public boolean pending(String key) {
        return pending.contains(key);
    }

    public void markClean(String key) {
        dirty.remove(key);
        pending.remove(key);
        touched.remove(key);
        full.remove(key);
        bump();
    }

    public void adopt(StarScape starScape, ScapeSeenState now) {
        put(starScape);
        seen.put(key(starScape), now);
        history.rebase(key(starScape));
        bump();
    }

    public void drop(String key) {
        scapes.remove(key);
        seen.remove(key);
        outside.remove(key);
        history.rebase(key);
        fixSelection();
        bump();
    }

    public void rebase(String key, ScapeSeenState now){
        seen.put(key, now);
        outside.remove(key);
        history.rebase(key);
        fixSelection();
        bump();
    }

    public void reloadFromGame(String key) {
        reconciler.takeTheirs(key);
    }

    // two answers to an outside change, keep ours or take theirs (reloadFromGame)
    public void keepMine(String key) {
        reconciler.keepMine(key);
    }

    public void notice(String text) {
        notices.add(text);
    }

    public List<String> takeNotices() {
        List<String> stuff = new ArrayList<>(notices);
        notices.clear();
        return stuff;
    }

    public Changes changes() {
        return changes;
    }

    public History history() {
        return history;
    }

    public LiveApply live() {
        return live;
    }

    public Clip clip(){
        return clipboard;
    }

    public void clip(Clip copiedClip) {
        clipboard = copiedClip;
    }

    public List<Problem> problems() {
        if(checked != revision){
            problems = Validator.run(this);
            checked = revision;
        }
        return problems;
    }
}
