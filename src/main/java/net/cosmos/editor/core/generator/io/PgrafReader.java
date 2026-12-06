package net.cosmos.editor.core.generator.io;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.InflaterInputStream;
import net.cosmos.editor.core.generator.graph.Graph;
import net.cosmos.editor.core.generator.graph.Node;
import net.cosmos.editor.core.generator.graph.NodeType;
import net.cosmos.editor.core.generator.graph.ParamSpec;
import net.cosmos.editor.core.generator.graph.Section;
import net.cosmos.editor.core.generator.nodes.NodeTypes;
import net.cosmos.editor.core.generator.nodes.PalettePresets;

public class PgrafReader {
    private PgrafReader(){}


    public record Result(Graph graph, List<String> notes){}

    public static Result read(byte[] fileBytes) throws IOException {
        try {
            return parse(fileBytes);
        } catch (BufferUnderflowException e) {
            throw new IOException("file is cut short");
        }
    }

    private static Result parse(byte[] fileBytes) throws IOException {
        if (fileBytes.length < 12) throw new IOException("file is too small");
        for (int i=0; i < 4; i++) {
            if(fileBytes[i] != PgrafFormat.MAGIC[i]) throw new IOException("not a pgraf file");
        }
        ByteBuffer head = ByteBuffer.wrap(fileBytes).order(ByteOrder.LITTLE_ENDIAN);
        head.position(4);
        int version = head.getShort() & 0xFFFF;
        int flags = head.getShort() & 0xFFFF;
        // if (version != 1) throw new IOException("unknown pgraf version " + version);
        if (version < 1 || version > PgrafFormat.VERSION) throw new IOException("unknown pgraf version " + version);
        CRC32 crc = new CRC32();
        crc.update(fileBytes, 0, fileBytes.length - 4);
        head.position(fileBytes.length - 4);
        if ((int) crc.getValue() != head.getInt()) throw new IOException("checksum does not match");

        byte[] raw = new byte[fileBytes.length - 12];
        System.arraycopy(fileBytes, 8, raw, 0, raw.length);
        if ((flags & PgrafFormat.FLAG_DEFLATE) != 0) raw = inflate(raw);
        ByteBuffer buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        List<String> notes = new ArrayList<>();
        Graph graph = new Graph();
        buf.getLong();
        int width = buf.getShort() & 0xFFFF;
        int height = buf.getShort() & 0xFFFF;
        int outputs = buf.get() & 0xFF;
        int nodeCount = count(buf, buf.getInt(), 17);
        int linkCount = count(buf, buf.getInt(), 10);
        int face = width / 4;
        if (width % 4 == 0 && height * 2 == width && face >= 16 && face <= 2048){
            graph.face = face;
        } else{
            notes.add("bad output size, using 512");
        }

        int stringCount = count(buf, buf.getInt(), 2);
        List<String> strings = new ArrayList<>();
        for (int stringNo = 0; stringNo < stringCount; stringNo++) {
            byte[] nameBytes = new byte[buf.getShort() & 0xFFFF];
            buf.get(nameBytes);
            strings.add(new String(nameBytes, StandardCharsets.UTF_8));
        }

        int missing = 0;
        for (int nodeNo = 0; nodeNo < nodeCount; nodeNo++){
            int nodeId = buf.getInt();
            String typeId = string(buf, strings);
            buf.getShort();
            float nodeX = buf.getFloat();
            float nodeY = buf.getFloat();
            int paramCount = buf.get() & 0xFF;
            // if (paramCount > 0) System.out.println("parse got paramCount");
            Map<String, float[]> values = new HashMap<>();
            for(int paramIndex = 0; paramIndex < paramCount; paramIndex++) {
                String name = string(buf, strings);
                String key = name;
                for (int dup = 2; values.containsKey(key); dup++) key = name + "#" + dup;
                values.put(key, value(buf));
            }
            if (nodeId < 1 || graph.find(nodeId) != null) throw new IOException("bad node id " + nodeId);
            NodeType type = NodeTypes.byId(typeId);
            if(type == null) {
                type = new NodeType(typeId, "Missing", typeId, "null", List.of(), List.of());
                missing++;
            }
            Node made = graph.restore(nodeId, type, nodeX, nodeY);
            apply(made, values);
            PalettePresets.afterLoad(made);
            float[] chars = values.get("@label");
            if (chars != null) {
                StringBuilder text = new StringBuilder();
                for (float charValue : chars) {
                    if (charValue >= 32f && charValue < 65535f) text.append((char) Math.round(charValue));
                }
                made.label = text.toString();
            }
            float[] noteBuf = values.get("@note");
            if(noteBuf != null){
                StringBuilder text = new StringBuilder();
                for(float noteValue : noteBuf) {
                    if(noteValue == 10f || (noteValue >= 32f && noteValue < 65535f)) text.append((char) Math.round(noteValue));
                }
                made.note = text.toString();
            }
        }
        if(missing > 0) notes.add(missing + " node type(s) missing");

        int skipped = 0;
        for (int linkNo = 0; linkNo < linkCount; linkNo++){
            Node from = graph.find(buf.getInt());
            int fromPin = buf.get() & 0xFF;
            Node to = graph.find(buf.getInt());
            int toPin = buf.get() & 0xFF;
            boolean linkOk = from != null && to != null
                    && fromPin < from.type.outputs.size() && toPin < to.type.inputs.size()
                    && graph.connect(from, fromPin, to, toPin) != null;
            if(!linkOk) skipped++;
        }
        if(skipped > 0) notes.add(skipped + " link(s) skipped");

        count(buf, outputs, 5);
        for (int outputNo = 0; outputNo < outputs; outputNo++) {
            buf.get();
            buf.getInt();
        }
        if (buf.remaining() >= 2) sections(buf, strings, graph);
        if (buf.remaining() >= 1) {
            int flag = buf.get() & 0xFF;
            // flag 1 is the old layout, atm and cloud are allways on there so those 2 bytes are not stored
            int need = flag == 2 ? 59 : flag == 1 ? 57 : -1;
            if(need > 0 && buf.remaining() >= need) {
                graph.shape = (buf.get() & 0xFF) == 1 ? "sphere" : "cube";
                if (flag == 2) {
                    graph.atmOn = (buf.get() & 0xFF) != 0;
                    graph.cloudOn = (buf.get() & 0xFF) != 0;
                }else{
                    graph.atmOn = true;
                    graph.cloudOn = true;
                }
                for (int i = 0; i < graph.atm.length; i++) graph.atm[i] = buf.getFloat();
                for(int i=0; i < graph.cloud.length; i++) graph.cloud[i] = buf.getFloat();
            }
        }
        return new Result(graph, notes);
    }


    private static void sections(ByteBuffer buf, List<String> strings, Graph graph) throws IOException {
        int total = buf.getShort() & 0xFFFF;
        for (int sectionNo = 0; sectionNo < total; sectionNo++){
            String name = string(buf, strings);
            int tint = buf.getShort() & 0xFFFF;
            float[] color = null;
            if((buf.get() & 0xFF) != 0) color = floats(buf, 3);
            int members = count(buf, buf.getInt(), 4);
            List<Node> found = new ArrayList<>();
            for (int memberIndex = 0; memberIndex < members; memberIndex++){
                Node node = graph.find(buf.getInt());
                if(node != null) found.add(node);
            }
            if (found.isEmpty()) continue;
            Section section = graph.addSection(name, tint, found);
            if (color != null) section.color = color;
        }
    }

    // n comes straight from the file, least is the smallest size one entry can have
    private static int count(ByteBuffer buf, int claimed, int least) throws IOException {
        if (claimed < 0 || (long) claimed * least > buf.remaining()) throw new IOException("bad count " + claimed);
        return claimed;
    }

    private static String string(ByteBuffer buf, List<String> strings) throws IOException {
        int stringIndex = buf.getShort() & 0xFFFF;
        if (stringIndex >= strings.size()) throw new IOException("bad string index " + stringIndex);
        return strings.get(stringIndex);
    }

    private static float[] value(ByteBuffer buf) throws IOException {
        int kind = buf.get() & 0xFF;
        //System.out.printf("value kind %s%n", kind);
        switch(kind) {
            case PgrafFormat.VALUE_FLOAT:
                return new float[] { buf.getFloat() };
            case PgrafFormat.VALUE_INT:
                return new float[] { buf.getInt() };
            case PgrafFormat.VALUE_COLOR:
                return floats(buf, 4);
            case PgrafFormat.VALUE_GRADIENT:
                return floats(buf, (buf.get() & 0xFF)*4);
            case PgrafFormat.VALUE_PALETTE:
                int toneCount = buf.get() & 0xFF;
                if (toneCount < 1 || toneCount > ParamSpec.PALETTE_MAX) throw new IOException("bad palette size " + toneCount);
                float[] tones = floats(buf, toneCount * 4);
                float[] out = new float[1 + ParamSpec.PALETTE_MAX * 4];
                out[0] = toneCount;
                System.arraycopy(tones, 0, out, 1, tones.length);
                return out;
            default:
                throw new IOException("unknown value type " + kind);
        }
    }

    private static float[] floats(ByteBuffer buf, int floatCount) throws IOException {
        count(buf, floatCount, 4);
        float[] out = new float[floatCount];
        for(int i = 0; i < floatCount; i++) out[i] = buf.getFloat();
        return out;
    }

    private static String nextKey(String key, String name) {
        int hashPos = key.indexOf('#');
        int suffixNumber = hashPos < 0 ? 1 : Integer.parseInt(key.substring(hashPos + 1));
        return name + "#" + (suffixNumber + 1);
    }

    private static void apply(Node node, Map<String, float[]> values) {
        for(int paramIndex = 0; paramIndex < node.type.params.size(); paramIndex++){
            ParamSpec spec = node.type.params.get(paramIndex);
            String key = spec.name;
            // same name twice in one graph gets a suffix, nextKey makes sure the key matches what the writer produced
            for(int earlierIndex = 0; earlierIndex < paramIndex; earlierIndex++) {
                if(node.type.params.get(earlierIndex).name.equals(spec.name)) key = nextKey(key, spec.name);
            }
            float[] savedValues = values.get(key);
            if(savedValues == null || savedValues.length != node.values[paramIndex].length) continue;
            boolean good = true;
            // System.out.println("apply good=" + good);
            for(float savedValue : savedValues) good &= Float.isFinite(savedValue);
            if (!good) continue;
            System.arraycopy(savedValues, 0, node.values[paramIndex], 0, savedValues.length);
            if (spec.kind == ParamSpec.Kind.ENUM) {
                node.values[paramIndex][0] = Math.max(0f, Math.min(spec.options.size() - 1, node.values[paramIndex][0]));
            }
        }
    }

    private static byte[] inflate(byte[] raw) throws IOException {
        try (InflaterInputStream zip = new InflaterInputStream(new ByteArrayInputStream(raw))){
            // one past the max so a too big file is noticed
            byte[] out = zip.readNBytes(PgrafFormat.MAX_BODY + 1);
            if (out.length > PgrafFormat.MAX_BODY) throw new IOException("file is too large");
            return out;
        }
    }
}
