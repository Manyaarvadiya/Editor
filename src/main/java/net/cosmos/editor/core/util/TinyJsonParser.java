package net.cosmos.editor.core.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// just enough json for the node library files, nothing fancy
public final class TinyJsonParser {
    private String text;
    // evry read method leaves this right after what it ate
    private int cursor;

    private TinyJsonParser(String text) {
        this.text = text;
    }

    public static Object parse(String text) {
        TinyJsonParser json = new TinyJsonParser(text);
        Object parsedValue = json.value();
        json.skip();
        if(json.cursor != text.length()) throw json.fail("trailing data");
        return parsedValue;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> object(Object parsed) {
        return (Map<String, Object>) parsed;
    }

    @SuppressWarnings("unchecked")
    public static List<Object> array(Object parsed) {
        return (List<Object>) parsed;
    }

    private Object value() {
        skip();
        if(cursor >= text.length()) throw fail("unexpected end");
        char firstChar = text.charAt(cursor);
        if (firstChar == '{') return readObject();
        if (firstChar == '[') return readArray();
        if (firstChar == '"') return readString();
        if (text.startsWith("null", cursor)) { cursor += 4; return null; }
        if (text.startsWith("true", cursor)) { cursor += 4; return Boolean.TRUE; }
        if (text.startsWith("false", cursor)) { cursor += 5; return Boolean.FALSE; }
        return readNumber();
    }


    private Map<String, Object> readObject() {
        Map<String, Object> members = new LinkedHashMap<>();
        cursor++;
        skip();
        if (text.charAt(cursor) == '}') { cursor++; return members; }
        while(true){
            skip();
            String key = readString();
            // System.out.println(key);
            skip();
            expect(':');
            members.put(key, value());
            skip();
            if (text.charAt(cursor) == ',') { cursor++; continue; }
            expect('}');
            return members;
        }
    }

    private List<Object> readArray(){
        List<Object> items = new ArrayList<>();
        cursor++;
        skip();
        if (text.charAt(cursor) == ']') { cursor++; return items; }
        while(true) {
            items.add(value());
            skip();
            if (text.charAt(cursor) == ',') { cursor++; continue; }
            expect(']');
            return items;
        }
    }

    private String readString() {
        expect('"');
        StringBuilder decoded = new StringBuilder();
        while(true) {
            char current=text.charAt(cursor++);
            if (current == '"') return decoded.toString();
            if (current != '\\'){ decoded.append(current); continue; }
            char escape = text.charAt(cursor++);
            switch(escape) {
                case 'n' -> decoded.append('\n');
                case 'r' -> decoded.append('\r');
                case 't' -> decoded.append('\t');
                case 'u' -> { decoded.append((char) Integer.parseInt(text.substring(cursor, cursor + 4), 16)); cursor += 4; }
                default -> decoded.append(escape);
            }
        }
    }

    private Float readNumber() {
        int start=cursor;
        while(cursor < text.length() && "+-0123456789.eE".indexOf(text.charAt(cursor)) >= 0) cursor++;
        if(start == cursor) throw fail("unexpected character");
        return Float.parseFloat(text.substring(start, cursor));
    }

    private void expect(char expectedChar) {
        if(cursor >= text.length() || text.charAt(cursor) != expectedChar) throw fail("expected " + expectedChar);
        cursor++;
    }

    private void skip(){
        while (cursor < text.length() && Character.isWhitespace(text.charAt(cursor))) cursor++;
    }

    private IllegalArgumentException fail(String why){
        return new IllegalArgumentException("json: " + why + " at " + cursor);
    }
}
