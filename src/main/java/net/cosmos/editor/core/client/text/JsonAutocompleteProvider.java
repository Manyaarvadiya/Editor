package net.cosmos.editor.core.client.text;

import net.soul.shade.impl.client.editor.text.autocomplete.AutocompleteItem;
import net.soul.shade.impl.client.editor.text.autocomplete.IAutocompleteProvider;
import net.soul.shade.impl.client.editor.text.editor.EditorCoordinates;
import net.soul.shade.impl.client.editor.text.editor.EditorGlyph;

import java.util.Collections;
import java.util.List;

public final class JsonAutocompleteProvider implements IAutocompleteProvider {
    @Override
    public List<AutocompleteItem> getCandidates(String prefix, List<List<EditorGlyph>> lines, EditorCoordinates cursor) {
        return Collections.emptyList();
    }

    @Override
    // autocomplete is off on purpose, json has nothing useful to offer here
    public boolean shouldSuppress(String prefix, List<List<EditorGlyph>> lines, EditorCoordinates cursor) {
        return true;
    }

    @Override
    public int minPrefixLength() { return Integer.MAX_VALUE; }

    @Override
    public boolean appendParens() { return false; }
}
