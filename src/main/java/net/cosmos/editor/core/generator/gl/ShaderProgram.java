package net.cosmos.editor.core.generator.gl;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import net.minecraftforge.fml.loading.FMLPaths;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.ARBGetProgramBinary;
import org.lwjgl.opengl.GL41;
import net.cosmos.editor.core.generator.io.GeneratorPaths;

public final class ShaderProgram {

    private static volatile boolean binaryBroken;
    private int programId;


    private ShaderProgram(int programId) {
        this.programId = programId;
    }

    public int programId() { return programId; }

    public static ShaderProgram create(String vertex, String fragment) {
        boolean binary = binarySupported();
        Path file=binary ? cacheFile(vertex, fragment) : null;
        if (file != null) {
            ShaderProgram cached = load(file);
            if(cached != null) return cached;
        }
        ShaderProgram made = build(vertex, fragment, binary);
        if (file != null) save(file, made.programId);
        return made;
    }

    public static boolean cached(String vertex, String fragment){
        try {
            if(!binarySupported()) return false;
            Path file = cacheFile(vertex, fragment);
            return file != null && Files.isRegularFile(file);
        } catch (RuntimeException | LinkageError ex) {
            return false;
        }
    }

    private static boolean binarySupported() {
        var caps = GL.getCapabilities();
        return !binaryBroken && (caps.OpenGL41 || caps.GL_ARB_get_program_binary);
    }

    private static void programBinary(int program, int format, ByteBuffer binaryBytes) {
        try {
            if (GL.getCapabilities().OpenGL41) GL41.glProgramBinary(program, format, binaryBytes);
            else ARBGetProgramBinary.glProgramBinary(program, format, binaryBytes);
        } catch (RuntimeException | LinkageError e){
            binaryBroken = true;
            throw e;
        }
    }

    private static void getProgramBinary(int program, IntBuffer size, IntBuffer format, ByteBuffer binaryBytes) {
        try {
            if (GL.getCapabilities().OpenGL41) GL41.glGetProgramBinary(program, size, format, binaryBytes);
            else ARBGetProgramBinary.glGetProgramBinary(program, size, format, binaryBytes);
        } catch (RuntimeException | LinkageError e) {
            binaryBroken = true;
            throw e;
        }
    }

    private static Path cacheFile(String vertex, String fragment) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            sha.update(vertex.getBytes());
            sha.update(fragment.getBytes());
            sha.update(String.valueOf(GL11.glGetString(GL11.GL_VERSION)).getBytes());
            sha.update(String.valueOf(GL11.glGetString(GL11.GL_RENDERER)).getBytes());
            StringBuilder name = new StringBuilder();
            for (byte digestByte : sha.digest()) name.append(String.format("%02x", digestByte));
            Path dir = GeneratorPaths.cache().resolve("shader_cache");
            Files.createDirectories(dir);
            return dir.resolve(name + ".bin");
        } catch (Exception cachePathFailure){
            //cachePathFailure.printStackTrace();
            return null;
        }
    }

    private static void retrievable(int program) {
        try {
            if (GL.getCapabilities().OpenGL41) GL41.glProgramParameteri(program, GL41.GL_PROGRAM_BINARY_RETRIEVABLE_HINT, 1);
            else ARBGetProgramBinary.glProgramParameteri(program, ARBGetProgramBinary.GL_PROGRAM_BINARY_RETRIEVABLE_HINT, 1);
        } catch (RuntimeException | LinkageError err) {
            binaryBroken = true;
        }
    }

    // TODO: cache files written by other drivers are never removed.
    private static ShaderProgram load(Path file) {
        try {
            if(!Files.isRegularFile(file)) return null;
            byte[] raw = Files.readAllBytes(file);
            if (raw.length < 8) return null;
            ByteBuffer binaryBytes = BufferUtils.createByteBuffer(raw.length - 4);
            binaryBytes.put(raw, 4, raw.length - 4).flip();
            // cache file is the 4 byte binary format (big endian) and then the program binary
            int format = ((raw[0] & 255) << 24) | ((raw[1] & 255) << 16) | ((raw[2] & 255) << 8) | (raw[3] & 255);
            int program = GL20.glCreateProgram();
            try {
                programBinary(program, format, binaryBytes);
            } catch (RuntimeException | LinkageError err) {
                GL20.glDeleteProgram(program);
                return null;
            }
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
                GL20.glDeleteProgram(program);
                Files.deleteIfExists(file);
                return null;
            }
            return new ShaderProgram(program);
        } catch (Exception | LinkageError loadFailure) {
            // loadFailure.printStackTrace();
            return null;
        }
    }

    // file = 4 byte binary format + the program binary, written to .tmp first so a crash never leaves half a file
    private static void save(Path file, int program){
        try {
            int length = GL20.glGetProgrami(program, ARBGetProgramBinary.GL_PROGRAM_BINARY_LENGTH);
            if (length <= 0) return;
            ByteBuffer programBinary = BufferUtils.createByteBuffer(length);
            IntBuffer size = BufferUtils.createIntBuffer(1);
            IntBuffer format = BufferUtils.createIntBuffer(1);
            getProgramBinary(program, size, format, programBinary);
            int binaryLength = size.get(0);
            if(binaryLength <= 0) return;
            byte[] out = new byte[binaryLength + 4];
            int binaryFormat = format.get(0);
            out[0] = (byte) (binaryFormat >>> 24);
            out[1] = (byte) (binaryFormat >>> 16);
            out[2] = (byte) (binaryFormat >>> 8);
            out[3] = (byte) binaryFormat;
            programBinary.get(out, 4, binaryLength);
            Path tempFile = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tempFile, out);
            Files.move(tempFile, file, StandardCopyOption.REPLACE_EXISTING);
        // the cache is optional, if it cant be written we just compile agian next time
        } catch(IOException | RuntimeException | LinkageError e){
        }
    }

    private static ShaderProgram build(String vertex, String fragment, boolean binary) {
        int vertexShader = compile(GL20.GL_VERTEX_SHADER, vertex);
        int fragmentShader;
        try {
            fragmentShader = compile(GL20.GL_FRAGMENT_SHADER, fragment);
        } catch(IllegalStateException t) {
            GL20.glDeleteShader(vertexShader);
            throw t;
        }
        int program = GL20.glCreateProgram();
        //System.out.printf("build program %s%n", program);
        if (binary) retrievable(program);
        GL20.glAttachShader(program, vertexShader);
        GL20.glAttachShader(program, fragmentShader);
        GL20.glLinkProgram(program);
        GL20.glDeleteShader(vertexShader);
        GL20.glDeleteShader(fragmentShader);
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
            String log = GL20.glGetProgramInfoLog(program, 4096).trim();
            GL20.glDeleteProgram(program);
            throw new IllegalStateException("link: " + log);
        }
        return new ShaderProgram(program);
    }

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
            String log = GL20.glGetShaderInfoLog(shader, 4096).trim();
            // System.out.println(log);
            GL20.glDeleteShader(shader);
            throw new IllegalStateException(log);
        }
        return shader;
    }

    public void use(){
        GL20.glUseProgram(programId);
    }

    public void close(){
        if (programId != 0) GL20.glDeleteProgram(programId);
        programId = 0;
    }
}
