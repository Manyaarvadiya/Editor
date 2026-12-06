package net.cosmos.editor.core.generator.gl;

import java.nio.ByteBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

public final class GeneratorTarget {
    public int width;
    public final int height;
    private int texture;
    private final int fbo;

    public GeneratorTarget(int width, int height){
        this.width = width;
        this.height = height;

        // put the old bindings back at the end, we dont want to mess with whoever called us
        int boundTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int boundFbo = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);

        texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, boundTex);

        fbo = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, boundFbo);
        GL11.glFlush();
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE){
            close();
            throw new IllegalStateException("generator framebuffer incomplete: " + status);
        }
    }

    public int texture() { return texture; }

    public int fbo() { return fbo; }

    public ByteBuffer read(){
        int boundFbo = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        ByteBuffer pixels = BufferUtils.createByteBuffer(width * height*4);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
        GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, boundFbo);
        return pixels;
    }

    public void close(){
        GL30.glDeleteFramebuffers(fbo);
        GL11.glDeleteTextures(texture);
    }
}
