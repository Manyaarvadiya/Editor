package net.cosmos.editor.core.generator.io;


import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.cosmos.editor.core.generator.graph.Graph;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;
import java.util.zip.Deflater;

public final class GeneratorFiles {
    private GeneratorFiles() {}

    public static String fileName(String title) {
        String name = title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
        return name.isEmpty() ? "output" : name;
    }

    public static String slot(String title){
        int hash=title.indexOf(" #");
        String base = hash < 0 ? title : title.substring(0, hash);
        base = base.trim();
        if (base.toLowerCase(Locale.ROOT).endsWith(" output")) base = base.substring(0, base.length() - 7);
        return fileName(base);
    }

    public static boolean exists(Path dir, String name){
        return Files.isRegularFile(dir.resolve(name).resolve(name + ".pgraf"));
    }

    public static String save(Path dir, String name, Graph graph) throws IOException {
        String file = fileName(name);
        Files.createDirectories(dir.resolve(file));
        Files.write(dir.resolve(file).resolve(file + ".pgraf"), PgrafWriter.write(graph));
        return file;
    }

    public static PgrafReader.Result load(Path dir, String name) throws IOException {
        return PgrafReader.read(Files.readAllBytes(dir.resolve(name).resolve(name + ".pgraf")));
    }


    public static List<String> list(Path dir) {
        List<String> names = new ArrayList<>();
        // System.out.println("list names: " + names.size());
        if(!Files.isDirectory(dir)) return names;
        try (Stream<Path> files = Files.list(dir)) {
            files.forEach(path -> {
                String name = path.getFileName().toString();
                if (Files.isRegularFile(path.resolve(name + ".pgraf"))) names.add(name);
            });
        } catch(IOException listFailure) {
            return names;
        }
        names.sort(String::compareTo);
        return names;
    }

    public static byte[] pngBytes(int width, int height, ByteBuffer rgba) throws IOException {
        return pngBytes(width, height, rgba, false);
    }

    // streams the rgba rows straight into a deflater, no BufferedImage and no per pixel loop, so a big
    // texture does not allocate a second copy of itself. quick = level 1 (preview files), otherwise level 6
    // buffer is read through a duplicate so the callers position stays where it was
    public static byte[] pngBytes(int width, int height, ByteBuffer rgba, boolean quick) throws IOException {
        int stride = width * 4;
        ByteBuffer src = rgba.duplicate();
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(4096, width * height / 2));
        out.write(new byte[] { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A });
        byte[] head = new byte[13];
        putInt(head, 0, width);
        putInt(head, 4, height);
        head[8] = 8;
        head[9] = 6;
        chunk(out, "IHDR", head, head.length);


        Deflater deflater = new Deflater(quick ? 1 : 6);
        byte[] raw = new byte[stride];
        byte[] line = new byte[stride + 1];
        byte[] packed = new byte[1 << 16];
        try {
            for (int row = 0; row < height; row++) {
                // gl rows come bottom up, png wants top down
                src.clear();
                src.position((height - 1 - row) * stride);
                src.get(raw, 0, stride);
                line[0] = 1;
                for (int i = 0; i < stride; i++) {
                    line[i + 1] = (byte) (raw[i] - (i >= 4 ? raw[i - 4] : 0));
                }
                deflater.setInput(line, 0, line.length);
                while (!deflater.needsInput()) {
                    int packedLen = deflater.deflate(packed, 0, packed.length, Deflater.NO_FLUSH);
                    if (packedLen > 0) chunk(out, "IDAT", packed, packedLen);
                    else break;
                }
            }
            deflater.finish();
            while (!deflater.finished()) {
                int packedLen = deflater.deflate(packed, 0, packed.length);
                if (packedLen > 0) chunk(out, "IDAT", packed, packedLen);
            }
        } finally {
            deflater.end();
        }
        chunk(out, "IEND", new byte[0], 0);
        return out.toByteArray();
    }

    private static void putInt(byte[] target, int off, int intValue) {
        target[off] = (byte) (intValue >>> 24);
        target[off + 1] = (byte) (intValue >>> 16);
        target[off + 2] = (byte) (intValue >>> 8);
        target[off + 3] = (byte) intValue;
    }

    // png chunk = lenght, type, body, crc over type + body
    private static void chunk(ByteArrayOutputStream out, String type, byte[] body, int length) {
        byte[] chunkTypeBytes = type.getBytes(StandardCharsets.US_ASCII);
        byte[] size = new byte[4];
        putInt(size, 0, length);
        CRC32 crc = new CRC32();
        crc.update(chunkTypeBytes, 0, 4);
        crc.update(body, 0, length);
        byte[] sum = new byte[4];
        putInt(sum, 0, (int) crc.getValue());
        out.write(size, 0, 4);
        out.write(chunkTypeBytes, 0, 4);
        out.write(body, 0, length);
        out.write(sum, 0, 4);
    }
}
