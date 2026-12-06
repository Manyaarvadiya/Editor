package net.cosmos.editor.core.client.asset;

import com.mojang.blaze3d.systems.RenderSystem;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.extension.imguizmo.flag.Mode;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.widget.ModelPreview;
import net.cosmos.editor.core.client.widget.TextFit;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.soul.shade.api.buffer.SoulBuffer;
import net.soul.shade.api.context.SoulTransformBuilder;
import net.soul.shade.api.frame.buffer.SoulFBO;
import net.soul.shade.api.render.soul.SoulRenderer;
import net.soul.shade.api.sampler.SoulSampler;
import net.soul.shade.api.sampler.SoulSamplerMap;
import net.soul.shade.api.shard.Shard;
import net.soul.shade.api.state.SoulBlendMode;
import net.soul.shade.api.state.render.SoulGLStateRecorder;
import net.soul.shade.api.storage.buffer.frame.SoulFBOStorage;
import net.soul.shade.api.storage.shard.ShardBufferStorage;
import net.soul.shade.api.uniform.SoulUniformMap;
import net.soul.shade.impl.client.editor.guizmo.ImguiGizmoCamera;
import net.soul.shade.impl.client.editor.guizmo.ImguiGizmoConfig;
import net.soul.shade.impl.client.editor.guizmo.ImguiGizmoScreen;
import net.soul.shade.impl.client.editor.guizmo.ImguiGizmoTheme;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class ShardViewer {
    public enum ViewMode {
        LIGHTING("light", "Lighting"),
        NORMAL("position", "Normal"),
        UV("uv", "UV"),
        WIREFRAME("wireframe", "Wireframe");

        final String iconName;
        final String label;

        ViewMode(String iconName, String label){
            this.iconName = iconName;
            this.label = label;
        }
    }

    private static final float HUD_H = 28f;
    private static final float COPY_BTN_SZ = 20f;


    private static final long COPY_FLASH_DURATION_MS = 900L;
    private long copyFlashStartMs = -1L;

    private ResourceLocation currentLocation = null;
    private String currentPath = null;

    private final Shard previewShard;
    private final ImguiGizmoScreen gizmoScreen;
    private final ShardToolbar toolbar;

    public ShardViewer() {
        previewShard = new Shard("cosmosShardViewer")
                .setDepthTest(true)
                .setCull(true)
                .setBlend(true)
                .setBlendMode(SoulBlendMode.DEFAULT);

        ImguiGizmoConfig gizmoConfig = ImguiGizmoConfig.rotate()
                .withMode(Mode.WORLD)
                .withShowGrid(true)
                .withGridSize(1f)
                .withShowViewCube(false)
                .build();
        ImguiGizmoCamera cam = new ImguiGizmoCamera()
                .setYaw(45f)
                .setPitch(30f)
                .setDistance(5f)
                .setDistanceLimits(1f, 150f)
                .setOrbitSensitivity(0.5f)
                .setZoomSensitivity(0.5f)
                .setFovDeg(45f)
                .setNearFar(0.1f, 200f);
        ImguiGizmoTheme theme = ImguiGizmoTheme.dark()
                .withBackgroundArgb(CosmosColors.argb(CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 1.0f))
                .withBorderArgb(CosmosColors.argb(CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.0f))
                .withBorderThickness(0f)
                .withBorderRounding(0f)
                .withGridColor(CosmosColors.argb(CosmosColors.PANEL_R, CosmosColors.PANEL_G, CosmosColors.PANEL_B, 1.0f))
                .build();
        gizmoScreen = new ImguiGizmoScreen("cosmosShardViewerViewport")
                .setConfig(gizmoConfig)
                .setTheme(theme)
                .setCamera(cam)
                .setFlipTextureY(true);
        toolbar = new ShardToolbar(gizmoScreen);
    }

    public void setPath(String path) {
        if (path == null || path.isBlank()) {
            currentLocation = null;
            currentPath = null;
            return;
        }
        if (path.equals(currentPath)) return;
        int colon=path.indexOf(':');
        // no colon = cosmos namespace
        String namespace = colon >= 0 ? path.substring(0, colon) : "cosmos";
        String resPath = colon >= 0 ? path.substring(colon + 1) : path;

        currentLocation = new ResourceLocation(namespace, shardStorageKey(resPath));
        currentPath = path;
        toolbar.restoreDefaults();
        copyFlashStartMs = -1L;
    }

    // shards sit under soul/buffers/shards/ but the ResourceLocation wants the bare key
    private static final String SHARD_STORAGE_PREFIX = "soul/buffers/shards/";
    private static final String SHARD_SUFFIX = ".shard";

    private static String shardStorageKey(String path) {
        String key=path;
        if (key.startsWith(SHARD_STORAGE_PREFIX)) key = key.substring(SHARD_STORAGE_PREFIX.length());
        if(key.endsWith(SHARD_SUFFIX)) key=key.substring(0, key.length() - SHARD_SUFFIX.length());
        return key;
    }

    public void render() {
        float availW = ImGui.getContentRegionAvailX();
        float availH = ImGui.getContentRegionAvailY();
        if(availW <= 0f || availH <= 0f) return;

        ImGui.pushStyleColor(ImGuiCol.ChildBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 1.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0f, 0f);
        ImGui.beginChild("##ShardViewerCanvas", availW, availH, false,
                ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse | ImGuiWindowFlags.NoMove);

        if (currentLocation == null){
            renderEmptyState(availW, availH);
            ImGui.endChild();
            ImGui.popStyleVar();
            ImGui.popStyleColor();
            return;
        }


        toolbar.render(availW);

        float viewportY = ImGui.getCursorPosY();
        float viewportW = availW;
        float viewportH = Math.max(0f, availH - viewportY - HUD_H);

        SoulBuffer buffer=ShardBufferStorage.get(currentLocation);
        if (buffer == null) {
            renderMissingState(viewportW, viewportH);
        }else {
            int fboTex = renderToFBO(buffer, viewportW, viewportH);
            gizmoScreen
                    .setSize(viewportW, viewportH)
                    .setTextureId(fboTex > 0 ? fboTex : -1);
            gizmoScreen.render();
        }

        ImGui.setCursorPos(0f, availH - HUD_H);
        renderHud(availW);


        ImGui.endChild();
        ImGui.popStyleVar();
        ImGui.popStyleColor();
    }

    private int renderToFBO(SoulBuffer buffer, float width, float height) {
        if (width <= 0f || height <= 0f) return -1;
        try {
            SoulFBO fbo = SoulFBOStorage.get("shade", "imgui/model");
            if(fbo == null) return -1;
            ModelPreview.fit(fbo, width, height);
            previewShard.setBuffer(buffer);
            previewShard.setBlend(true);
            previewShard.setBlendMode(SoulBlendMode.DEFAULT);
            if (toolbar.viewMode == ViewMode.WIREFRAME) {
                previewShard.setCull(false);
                previewShard.setShader("shade", "imgui/wireframe");
                previewShard.setSamplerMap(null);
                previewShard.setUniformMap(null);
            }else{
                previewShard.setCull(toolbar.enableCull);
                previewShard.setShader("shade", "imgui/default");

                SoulSamplerMap samplerMap = new SoulSamplerMap();
                samplerMap.set("Albedo", new SoulSampler("shade:textures/default.png"));
                previewShard.setSamplerMap(samplerMap);
                previewShard.setUniformMap(createUniformsForViewMode());
            }

            ImguiGizmoCamera cam = gizmoScreen.getCamera();
            Matrix4f view = new Matrix4f();
            Matrix4f proj = new Matrix4f();
            cam.buildViewMatrix(view);
            cam.buildProjectionMatrix(proj, width, height);

            Matrix4f model = new Matrix4f(gizmoScreen.getMatrices().getModelMatrix())
                    .scale(toolbar.scale);

            previewShard.setModel(model);
            previewShard.setView(view);
            previewShard.setProjection(proj);
            SoulGLStateRecorder recorder = new SoulGLStateRecorder();
            recorder.record();
            try {
                fbo.bind();
                SoulRenderer.render(new Shard(previewShard));
                fbo.unbind();
            } finally {
                recorder.restore();
            }


            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(515);
            RenderSystem.depthMask(true);
            return fbo.getColorTexture();
        } catch (Exception t) {
            System.err.println("Failed to render shard preview: " + t.getMessage());
            return -1;
        }
    }

    private SoulUniformMap createUniformsForViewMode(){
        SoulUniformMap modeUni = new SoulUniformMap();
        modeUni.setBool("SHOW_ALBEDO", false);
        modeUni.setBool("SHOW_UV", false);
        modeUni.setBool("SHOW_NORMAL", false);
        modeUni.setBool("SHOW_LIGHTING", false);

        switch (toolbar.viewMode) {
            case LIGHTING -> modeUni.setBool("SHOW_LIGHTING", true);
            case UV -> modeUni.setBool("SHOW_UV", true);
            case NORMAL -> modeUni.setBool("SHOW_NORMAL", true);
            default -> { }
        }
        return modeUni;
    }
    private static final float HOVER_CAM_DISTANCE = 6f;
    private static final float HOVER_MODEL_SCALE = 2.6f;

    private static final Shard HOVER_PREVIEW_SHARD = new Shard("cosmosShardHoverPreview")
            .setDepthTest(true)
            .setCull(true)
            .setBlend(true)
            .setBlendMode(SoulBlendMode.DEFAULT);

    public static int renderHoverPreview(String resourcePath, float width, float height) {
        if (resourcePath == null || resourcePath.isBlank() || width <= 0f || height <= 0f) return -1;

        int colon = resourcePath.indexOf(':');
        String namespace = colon >= 0 ? resourcePath.substring(0, colon) : "cosmos";
        String path = colon >= 0 ? resourcePath.substring(colon + 1) : resourcePath;
        ResourceLocation loc = new ResourceLocation(namespace, shardStorageKey(path));

        SoulBuffer buffer = ShardBufferStorage.get(loc);
        if(buffer == null) return -1;

        try {
            SoulFBO fbo = SoulFBOStorage.get("shade", "imgui/model");
            if (fbo == null) return -1;

            float yawRad = (float) Math.toRadians((-45f));
            float pitchRad = (float) Math.toRadians((-45f));
            float eyeX=(float) (HOVER_CAM_DISTANCE * Math.cos(pitchRad) * Math.sin(yawRad));
            float eyeY = (float) (HOVER_CAM_DISTANCE * Math.sin(pitchRad));
            // System.out.println("eyeY: " + eyeY);
            float eyeZ = (float) (HOVER_CAM_DISTANCE * Math.cos(pitchRad)*Math.cos(yawRad));
            Vector3f eye = new Vector3f(eyeX, eyeY, eyeZ);
            Vector3f center = new Vector3f(0f, 0f, 0f);
            Vector3f upAxis = new Vector3f(0f, 1f, 0f);
            Matrix4f view = new Matrix4f().lookAt(eye, center, upAxis);
            float aspect = width / height;
            Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(45f), aspect, 0.1f, 200f);

            // float spinYaw = 0f;
            float spinYaw = (float) ImGui.getTime() * 45f % 360f;
            Matrix4f model = SoulTransformBuilder.getModelMatrix(Vec3.ZERO,
                    new Vec3(0,spinYaw,0),
                    new Vec3(HOVER_MODEL_SCALE,HOVER_MODEL_SCALE,HOVER_MODEL_SCALE));

            HOVER_PREVIEW_SHARD.setBuffer(buffer);
            HOVER_PREVIEW_SHARD.setBlend(true);
            HOVER_PREVIEW_SHARD.setBlendMode(SoulBlendMode.DEFAULT);
            HOVER_PREVIEW_SHARD.setCull(false);
            HOVER_PREVIEW_SHARD.setShader("shade", "imgui/wireframe");
            HOVER_PREVIEW_SHARD.setSamplerMap(null);
            HOVER_PREVIEW_SHARD.setUniformMap(null);

            HOVER_PREVIEW_SHARD.setModel(model);
            HOVER_PREVIEW_SHARD.setView(view);
            HOVER_PREVIEW_SHARD.setProjection(proj);
            SoulGLStateRecorder recorder = new SoulGLStateRecorder();
            recorder.record();
            try {
                fbo.bind();
                SoulRenderer.render(new Shard(HOVER_PREVIEW_SHARD));
                fbo.unbind();
            } finally {
                recorder.restore();
            }

            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(515);
            RenderSystem.depthMask(true);
            return fbo.getColorTexture();
        } catch (Exception failure){
            System.err.println("Failed to render shard hover preview: " + failure.getMessage());
            return -1;
        }
    }

    private void renderMissingState(float viewportW, float viewportH){
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.MUTED_R, CosmosColors.MUTED_G, CosmosColors.MUTED_B, 1.0f);
        String hint = "Model not found";
        float hintW = ImGui.calcTextSize(hint).x;
        ImGui.setCursorPos((viewportW - hintW)*0.5f, Math.max(0f, (viewportH - ImGui.getFontSize())*0.5f));
        ImGui.text(hint);
        ImGui.popStyleColor();
    }

    private void renderEmptyState(float viewportW, float viewportH) {
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.MUTED_R, CosmosColors.MUTED_G, CosmosColors.MUTED_B, 1.0f);
        String hint = "No model open";
        float hintW=ImGui.calcTextSize(hint).x;
        float hintH = ImGui.calcTextSize(hint).y;
        ImGui.setCursorPos((viewportW - hintW) * 0.5f, (viewportH - hintH) * 0.5f);
        ImGui.text(hint);
        ImGui.popStyleColor();
    }

    private void renderHud(float viewportW){
        if(currentPath == null || currentPath.isEmpty()) return;

        float pad = 8f;
        float lineH = ImGui.getFontSize();
        float rowY = (HUD_H - lineH) * 0.5f;

        var drawList = ImGui.getWindowDrawList();
        ImVec2 winPos = ImGui.getWindowPos();
        drawList.addRectFilled(winPos.x, winPos.y + ImGui.getCursorPosY(),
                winPos.x+viewportW, winPos.y + ImGui.getCursorPosY() + HUD_H,
                CosmosColors.panel(0.55f));

        float maxTextW = viewportW - pad * 2f - COPY_BTN_SZ - 6f;
        String display = TextFit.truncate(currentPath, maxTextW);

        ImGui.setCursorPos(pad, ImGui.getCursorPosY() + rowY);
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.MUTED_R, CosmosColors.MUTED_G, CosmosColors.MUTED_B, 0.95f);
        ImGui.text(display);
        ImGui.popStyleColor();
        float flashT = 0f;
        if(copyFlashStartMs >= 0L){
            long elapsed = System.currentTimeMillis() - copyFlashStartMs;
            if (elapsed >= COPY_FLASH_DURATION_MS) {
                copyFlashStartMs = -1L;
            }else{
                flashT = 1f-(elapsed / (float) COPY_FLASH_DURATION_MS);
            }
        }

        float btnX = viewportW - pad - COPY_BTN_SZ;
        ImGui.setCursorPos(btnX, ImGui.getCursorPosY());

        if (flashT > 0f) {
            ImGui.pushStyleColor(ImGuiCol.Button, CosmosColors.DULL_PURPLE_R, CosmosColors.DULL_PURPLE_G, CosmosColors.DULL_PURPLE_B, 0.30f + flashT * 0.35f);
        } else {
            ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        }
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.35f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 4f);

        float btnScreenX=ImGui.getCursorScreenPosX();
        //System.out.println("btnScreenX " + btnScreenX);
        float btnY = ImGui.getCursorScreenPosY();
        boolean clicked = ImGui.button("##copyShardPath", COPY_BTN_SZ, COPY_BTN_SZ);
        int copyTex = CosmosTextureLoader.getIcon("copy");
        float[] copyTexUv = CosmosTextureLoader.uv("copy");
        if(copyTex != -1) {
            int tint = flashT > 0f
                    ? CosmosColors.dullPurple(1.0f)
                    : CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
            float inset=3f;
            ImGui.getWindowDrawList().addImage(copyTex,
                    btnScreenX + inset, btnY + inset,
                    btnScreenX + COPY_BTN_SZ - inset, btnY+COPY_BTN_SZ - inset,
                    copyTexUv[0], copyTexUv[1], copyTexUv[2], copyTexUv[3], tint);
        }

        ImGui.popStyleVar();
        ImGui.popStyleColor(3);

        if (clicked){
            ImGui.setClipboardText(currentPath);
            copyFlashStartMs = System.currentTimeMillis();
        }
    }


}
