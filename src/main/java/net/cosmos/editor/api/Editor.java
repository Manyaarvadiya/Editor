package net.cosmos.editor.api;

public interface Editor<T> {

    boolean isOpen();

    T getTarget();

    void render();

    void close();

    void setOnBack(Runnable onBack);

    void setOnApplied(Runnable onApplied);

    default boolean isPreviewHovered() {
        return false;
    }

    default void reloaded() {}

    default void worldChanged() {}
}
