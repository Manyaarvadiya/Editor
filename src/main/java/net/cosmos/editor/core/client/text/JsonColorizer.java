package net.cosmos.editor.core.client.text;

import net.soul.shade.impl.client.editor.text.color.AbstractBaseColorizer;
import net.soul.shade.impl.client.editor.text.editor.EditorGlyph;


import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class JsonColorizer extends AbstractBaseColorizer {
    public static final int COLOR_DEFAULT = 0xFFB9C3C9;
    public static final int COLOR_KEY = 0xFF7FC4F2;


    private static final Pattern TOKEN_PATTERN = Pattern.compile(
            "(\"(?:\\\\.|[^\"\\\\])*\")"
                    + "|(-?\\d+\\.?\\d*(?:[eE][+-]?\\d+)?)"
                    + "|\\b(true|false|null)\\b"
                    + "|([{}])"
                    + "|(\\[|\\])"
                    + "|(:)"
                    + "|(,)"
    );

    @Override
    public int getDefaultColor() { return COLOR_DEFAULT; }

    @Override
    protected void analyzeDocument(List<List<EditorGlyph>> lines){ }

    @Override
    protected void colorizeLineImpl(List<EditorGlyph> line, int lineIdx, String text) {
        // groups follow TOKEN_PATTERN: 1 string, 2 number, 3 true/false/null, 4 braces, 5 brakets, 6 colon, anything else is the comma
        Matcher tokenMatcher = TOKEN_PATTERN.matcher(text);
        int glyphIndex = 0;
        while(tokenMatcher.find()) {
            while(glyphIndex < tokenMatcher.start() && glyphIndex < line.size()) line.get(glyphIndex++).color = COLOR_DEFAULT;
            if (tokenMatcher.group(1) != null){
                boolean key = isKey(text, tokenMatcher.end());
                // System.out.println("colorizeLineImpl key=" + key);
                colorizeString(line, tokenMatcher.start(), tokenMatcher.end(), key);
            } else if (tokenMatcher.group(2) != null){
                colorizeNumber(line, text, tokenMatcher.start(), tokenMatcher.end());
            } else if (tokenMatcher.group(3) != null) {
                paint(line, tokenMatcher.start(), tokenMatcher.end(), 0xFFC98FE0);
            }else if (tokenMatcher.group(4) != null) {
                paint(line, tokenMatcher.start(), tokenMatcher.end(), 0xFF74DBE6);
            } else if(tokenMatcher.group(5) != null){
                paint(line, tokenMatcher.start(), tokenMatcher.end(), 0xFF4F8FBF);
            }else if(tokenMatcher.group(6) != null) {
                paint(line, tokenMatcher.start(), tokenMatcher.end(), 0xFF8A97A0);
            }else {
                paint(line, tokenMatcher.start(), tokenMatcher.end(), 0xFF6B7880);
            }

            glyphIndex = tokenMatcher.end();
        }
        while(glyphIndex < text.length() && glyphIndex < line.size()) line.get(glyphIndex++).color = COLOR_DEFAULT;
    }

    private static void paint(List<EditorGlyph> line, int start, int end, int color) {
        for (int i = start; i < end && i < line.size(); i++) line.get(i).color = color;
    }

    private static void colorizeString(List<EditorGlyph> line, int start, int end, boolean key) {
        int contentColor = key ? COLOR_KEY : 0xFF8FD9A8;
        int quoteColor=key ? COLOR_KEY : 0xFF5C9E76;
        if (end - start >= 1) paint(line, start, start + 1, quoteColor);
        if(end-start >= 2) paint(line, end - 1, end, quoteColor);
        if (end-start > 2) paint(line, start + 1, end - 1, contentColor);
    }

    private static void colorizeNumber(List<EditorGlyph> line, String text, int start, int end) {
        for (int i = start; i < end && i < line.size(); i++){
            char currentChar=text.charAt(i);
            line.get(i).color = (currentChar == '.') ? 0xFFB3823F : 0xFFE0B571;
        }
    }


    private static boolean isKey(String text, int afterQuote) {
        int i = afterQuote;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) i++;
        return i < text.length() && text.charAt(i) == ':';
    }
}
