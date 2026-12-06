package net.cosmos.editor.api.check;

public record Problem(Level severity, String scape, String path, String field, String text) {}
