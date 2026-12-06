package net.cosmos.editor.core.live;

import net.distant.cosmos.api.universe.Cosmos;
import net.distant.cosmos.api.universe.event.UniverseChange;
import net.distant.cosmos.api.universe.event.UniverseChange.*;
import net.distant.cosmos.api.universe.event.UniverseListener;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class LiveSync implements UniverseListener {
    private Set<String> keys = ConcurrentHashMap.newKeySet();


    public void attach(){
        Cosmos.addListener(this);
    }

    @Override
    public void changed(UniverseChange change) {
        // our own pushes come back as events too, those are not outside changes
        if(LiveEditOrigin.active()) return;
        // evry kind of change just marks its scape key dirty, Reconciler decides later what that means
        if (change instanceof ReplacedAll typedChange){
            keys.addAll(typedChange.before().keySet());
            keys.addAll(typedChange.after().keySet());
        }else if (change instanceof ScapeAdded typedChange) keys.add(typedChange.scapeKey());
        else if (change instanceof ScapeRemoved typedChange) keys.add(typedChange.scapeKey());
        else if(change instanceof ScapeReplaced typedChange) keys.add(typedChange.scapeKey());
        else if(change instanceof BodyAdded typedChange) keys.add(typedChange.scape().key());
        else if(change instanceof BodyRemoved typedChange) keys.add(typedChange.scape().key());
        else if(change instanceof BodyChanged typedChange) keys.add(typedChange.scape().key());
        else if (change instanceof BodyRenamed typedChange) keys.add(typedChange.scape().key());
        else if (change instanceof BodyReparented typedChange) keys.add(typedChange.scape().key());
    }

    public Set<String> drain(){
        Set<String> out=new LinkedHashSet<>(keys);
        keys.removeAll(out);
        return out;
    }

    public void clear(){
        keys.clear();
    }
}