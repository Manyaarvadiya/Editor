package net.cosmos.editor.api;

import java.util.Objects;

public record Selection(String scape, String path) {
    public static final Selection NONE=new Selection(null, null);

    public boolean isNone() {
        return scape == null;
    }

    public boolean isScape() {
        return scape != null && path == null;
    }

    public boolean isBody() {
        return scape != null && path != null;
    }

    public boolean is(String key, String bodyPath){
        return scape != null && scape.equals(key) && Objects.equals(path, bodyPath);
    }
}
