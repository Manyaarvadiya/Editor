package net.cosmos.editor.core.generator.io;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;
import net.cosmos.editor.core.generator.graph.Graph;
import net.cosmos.editor.core.generator.graph.Link;
import net.cosmos.editor.core.generator.graph.Node;
import net.cosmos.editor.core.generator.graph.ParamSpec;
import net.cosmos.editor.core.generator.graph.Section;

public final class PgrafWriter {
    private PgrafWriter() {}

    private static final class Out {
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        void u8(int byteValue) { bytes.write(byteValue & 0xFF); }

        void u16(int shortValue) {
            u8(shortValue);
            u8(shortValue >> 8);
        }

        void u32(int intValue){
            u16(intValue);
            u16(intValue >>> 16);
        }
        void i64(long longValue){
            u32((int) longValue);
            u32((int) (longValue >>> 32));
        }

        void f32(float floatValue) { u32(Float.floatToIntBits(floatValue)); }

        void raw(byte[] rawBytes) { bytes.write(rawBytes, 0, rawBytes.length); }

        byte[] toBytes() { return bytes.toByteArray(); }
    }

    public static byte[] write(Graph graph){
        List<String> strings = new ArrayList<>();
        Map<String, Integer> index = new HashMap<>();
        Out nodes = new Out();
        for (Node node : graph.nodes()) {
            nodes.u32(node.nodeId);
            nodes.u16(intern(strings, index, node.type.typeId));
            nodes.u16(1);
            nodes.f32(node.nodeX);
            nodes.f32(node.nodeY);
            boolean titled = node.label != null && !node.label.isBlank();
            boolean noted = node.note != null && !node.note.isBlank();
            // System.out.println("write noted=" + noted);
            nodes.u8(node.type.params.size() + (titled ? 1 : 0) + (noted ? 1 : 0));
            for(int paramIndex = 0; paramIndex < node.type.params.size(); paramIndex++) {
                ParamSpec spec = node.type.params.get(paramIndex);
                nodes.u16(intern(strings, index, spec.name));
                param(nodes, spec.kind, node.values[paramIndex]);
            }
            if (titled){
                String text = node.label.length() > 60 ? node.label.substring(0, 60) : node.label;
                float[] chars = new float[64];
                for(int charIndex = 0; charIndex < text.length(); charIndex++) chars[charIndex] = text.charAt(charIndex);
                nodes.u16(intern(strings, index, "@label"));
                param(nodes, ParamSpec.Kind.GRADIENT, chars);
            }
            if(noted) {
                // TODO: notes longer than 500 characters are truncated without a warning.
                String text = node.note.length() > 500 ? node.note.substring(0, 500) : node.note;
                // gradient stops are 4 floats each, pad to a whole stop
                float[] chars = new float[(text.length() + 3) / 4*4];
                for (int charIndex = 0; charIndex < text.length(); charIndex++) chars[charIndex] = text.charAt(charIndex);
                nodes.u16(intern(strings, index, "@note"));
                param(nodes, ParamSpec.Kind.GRADIENT, chars);
            }
        }
        Out links = new Out();
        for (Link link : graph.links()) {
            links.u32(link.from.nodeId);
            links.u8(link.fromPin);
            links.u32(link.to.nodeId);
            links.u8(link.toPin);
        }

        Out outputs = new Out();
        int outputCount = 0;
        for (Node node : graph.nodes()) {
            // count is a single byte in the file
            if (!node.type.typeId.startsWith("output.") || outputCount == 255) continue;
            outputs.u8(PgrafFormat.outputKind(node.type.typeId));
            outputs.u32(node.nodeId);
            outputCount++;
        }

        Out sections = new Out();
        sections.u16(graph.sections().size());
        for(Section section : graph.sections()) {
            sections.u16(intern(strings, index, section.name == null ? "" : section.name));
            sections.u16(section.tint);
            boolean tinted = section.color != null && section.color.length >= 3;
            sections.u8(tinted ? 1 : 0);
            if(tinted) {
                for(int colorIndex = 0; colorIndex < 3; colorIndex++) sections.f32(section.color[colorIndex]);
            }
            sections.u32(section.members.size());
            for (Node member : section.members) sections.u32(member.nodeId);
        }
        Out body = new Out();
        body.i64(0L);
        body.u16(graph.face * 4);
        body.u16(graph.face * 2);
        body.u8(outputCount);
        body.u32(graph.nodes().size());
        body.u32(graph.links().size());
        body.u32(strings.size());
        for (String text : strings) {
            byte[] utf = text.getBytes(StandardCharsets.UTF_8);
            body.u16(utf.length);
            body.raw(utf);
        }
        body.raw(nodes.toBytes());
        body.raw(links.toBytes());
        body.raw(outputs.toBytes());
        body.raw(sections.toBytes());
        body.u8(2);
        body.u8("sphere".equals(graph.shape) ? 1 : 0);
        body.u8(graph.atmOn ? 1 : 0);
        body.u8(graph.cloudOn ? 1 : 0);
        // atmosphere then clouds, plain floats, the reader expects exactly this order
        for (float atmosphereValue : graph.atm) body.f32(atmosphereValue);
        for (float cloudValue : graph.cloud) body.f32(cloudValue);

        Out file = new Out();
        file.raw(PgrafFormat.MAGIC);
        file.u16(PgrafFormat.VERSION);
        file.u16(PgrafFormat.FLAG_DEFLATE);
        file.raw(deflate(body.toBytes()));
        byte[] head = file.toBytes();
        CRC32 crc = new CRC32();
        crc.update(head, 0, head.length);
        file.u32((int) crc.getValue());
        return file.toBytes();
    }

    private static void param(Out bruh, ParamSpec.Kind kind, float[] paramValues) {
        switch (kind) {
            case FLOAT -> {
                bruh.u8(PgrafFormat.VALUE_FLOAT);
                bruh.f32(paramValues[0]);
            }
            case INT, SEED, ENUM -> {
                bruh.u8(PgrafFormat.VALUE_INT);
                bruh.u32(Math.round(paramValues[0]));
            }
            case COLOR -> {
                bruh.u8(PgrafFormat.VALUE_COLOR);
                for (int valueIndex = 0; valueIndex < 4; valueIndex++) bruh.f32(paramValues[valueIndex]);
            }
            case GRADIENT -> {
                bruh.u8(PgrafFormat.VALUE_GRADIENT);
                bruh.u8(paramValues.length / 4);
                for (float paramValue : paramValues) bruh.f32(paramValue);
            }
            case PALETTE -> {
                int count = Math.max(1, Math.min(ParamSpec.PALETTE_MAX, Math.round(paramValues[0])));
                //System.out.printf("param count %s%n", count);
                bruh.u8(PgrafFormat.VALUE_PALETTE);
                bruh.u8(count);
                for (int valueIndex = 1; valueIndex <= count * 4; valueIndex++) bruh.f32(paramValues[valueIndex]);
            }
        }
    }

    private static int intern(List<String> strings, Map<String, Integer> index, String text) {
        Integer knownIndex = index.get(text);
        if (knownIndex != null) return knownIndex;
        strings.add(text);
        index.put(text, strings.size() - 1);
        return strings.size() - 1;
    }

    private static byte[] deflate(byte[] raw) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DeflaterOutputStream zip = new DeflaterOutputStream(bytes)) {
            zip.write(raw);
        } catch (IOException err){
            throw new IllegalStateException(err);
        }
        return bytes.toByteArray();
    }
}
