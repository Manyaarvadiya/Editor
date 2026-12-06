package net.cosmos.editor.core.client.text;

import net.soul.shade.impl.client.editor.text.ImguiCoreTextEditor;
import net.soul.shade.impl.client.editor.text.editor.EditorTheme;

public class JsonTextEditor {
    private final JsonColorizer colorizer;
    private final JsonAutocompleteProvider provider;
    private final ImguiCoreTextEditor core;

    public JsonTextEditor() {
        this(EditorTheme.dark().build());
    }

    public JsonTextEditor(EditorTheme theme) {
        colorizer = new JsonColorizer();
        provider = new JsonAutocompleteProvider();
        core = new ImguiCoreTextEditor(colorizer, provider, theme);
    }

    public void render(String widgetId, float width, float height, boolean isResizing) {
        core.render(widgetId, width, height, isResizing);
    }

    public void setText(String text) { core.setText(text); }
    public String getText() { return core.getText(); }
    public int getTotalLines() { return core.getTotalLines(); }
    public void setReadOnly(boolean readOnly) { core.setReadOnly(readOnly); }
    public boolean isReadOnly() { return core.isReadOnly(); }
}
