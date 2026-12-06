package net.cosmos.editor.core.client.widget;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

public class RowIds {
    private static final Pattern INDEX_SUFFIX = Pattern.compile("_\\d+$");
    private static final int IDS_CAP = 4096;

    private static final Map<String, String> ROW_LABELS = new HashMap<>();
    private static final Map<String, Map<String, String>> IDS = new HashMap<>();
    private static final Map<String, Map<Integer, String>> INDEX_IDS = new HashMap<>();


    private RowIds() {}

    public static String uid(String prefix, int index) {
        Map<Integer, String> byIndex = INDEX_IDS.computeIfAbsent(prefix, prefixKey -> new HashMap<>());
        String rowId = byIndex.get(index);
        if (rowId == null) {
            // nothing else clears these, so cap them
            if (byIndex.size() >= IDS_CAP) byIndex.clear();
            rowId = prefix + index;
            byIndex.put(index, rowId);
        }
        return rowId;
    }

    public static String uid(String prefix, String idKey){
        Map<String, String> byKey = IDS.computeIfAbsent(prefix, prefixKey -> new HashMap<>());
        String rowId = byKey.get(idKey);
        if(rowId == null) {
            if (byKey.size() >= IDS_CAP) byKey.clear();
            rowId = prefix + idKey;
            byKey.put(idKey, rowId);
        }
        return rowId;
    }

    public static String rowLabel(String label){
        return ROW_LABELS.computeIfAbsent(label, rawLabel -> INDEX_SUFFIX.matcher(rawLabel).replaceAll(""));
    }
}
