package net.cosmos.editor.core.client.widget;

import com.mojang.blaze3d.systems.RenderSystem;
import imgui.ImGui;
import net.cosmos.editor.EditorMod;
import net.cosmos.editor.core.workspace.UniverseCloner;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.CosmosCompat;
import net.distant.cosmos.api.universe.Cosmos;
import net.distant.cosmos.api.universe.convert.SkyboxIO;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.object.BlackHole;
import net.distant.cosmos.api.universe.data.object.Planet;
import net.distant.cosmos.api.universe.data.object.Ring;
import net.distant.cosmos.api.universe.data.object.TextureSlots;
import net.distant.cosmos.api.universe.registry.CosmosFramebuffer;
import net.distant.cosmos.api.universe.render.RenderData;
import net.distant.cosmos.core.client.render.universe.UniverseRenderers;
import net.distant.cosmos.core.client.render.universe.body.BodyRenderer;
import net.distant.cosmos.core.client.render.universe.body.BodyRenderers;
import net.distant.cosmos.core.client.render.universe.body.light.BodyLight;
import net.distant.cosmos.core.client.render.universe.skybox.SkyboxRenderer;
import net.soul.shade.api.frame.buffer.SoulFBO;
import net.soul.shade.api.state.render.SoulGLStateRecorder;
import net.soul.shade.impl.client.editor.guizmo.ImguiGizmoCamera;
import net.soul.shade.impl.client.editor.guizmo.ImguiGizmoConfig;
import net.soul.shade.impl.client.editor.guizmo.ImguiGizmoScreen;
import net.soul.shade.impl.client.editor.guizmo.ImguiGizmoTheme;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import net.cosmos.editor.core.client.theme.CosmosColors;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;

public class ModelPreview {
    private static final float FIXED_SCALE = 3f;
    private static final float FOV = 45f;

    private static final int PREVIEW_LOD = 1;
    private static final float SKY_DISTANCE = 512f;
    private static final String BLANK = "editor:textures/gui/editor/bodies/planet_blank.png";
    private static final BodyLight LIGHT = new BodyLight(new Vector3f(1_000_000f, 0f, 0f), new Vector3f(BodyLight.DEFAULT.color()));

    private static final Map<SoulFBO, int[]> SIZES = new IdentityHashMap<>();

    private final UniverseWorkspace workspace;
    private ImguiGizmoScreen gizmo;
    private RenderData renderData = new RenderData();
    private Body source;
    private Body copy;
    private int revision = -1;
    private boolean hovered = false;
    private String lastError;
    private boolean broken;
    private StarScape sky;
    private int skyRevision = -1;
    private StarScape skySource;

    public ModelPreview(String previewId, UniverseWorkspace workspace) {
        this.workspace = workspace;

        ImguiGizmoConfig gizmoConfig = ImguiGizmoConfig.universal()
                .withLockTransform(true)
                .withShowViewCube(false)
                .withShowGrid(true)
                .withGridSize(1f)
                .build();

        ImguiGizmoCamera cam = new ImguiGizmoCamera()
                .setYaw(45f)
                .setPitch(30f)
                .setDistance(8f)
                .setDistanceLimits(1f, 200f)
                .setOrbitSensitivity(0.5f)
                .setZoomSensitivity(0.5f)
                .setFovDeg(FOV)
                .setNearFar(0.1f, 2000f);
        ImguiGizmoTheme theme = ImguiGizmoTheme.dark()
                .withBackgroundArgb(CosmosColors.argb(CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.95f))
                .withBorderArgb(CosmosColors.argb(CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.75f))
                .withBorderThickness(1.5f)
                .withBorderRounding(6f)
                .withGridColor(CosmosColors.argb(CosmosColors.PANEL_R, CosmosColors.PANEL_G, CosmosColors.PANEL_B, 1.0f))
                .build();

        gizmo = new ImguiGizmoScreen(previewId)
                .setConfig(gizmoConfig)
                .setTheme(theme)
                .setCamera(cam)
                .setFlipTextureY(true);
    }

    // only resize when the size realy changed, doing it every frame flickered
    public static void fit(SoulFBO fbo, float width, float height) {
        int fitW = Math.max(1, (int) Math.ceil(width));
        int fitH = Math.max(1, (int) Math.ceil(height));
        int[] size = SIZES.get(fbo);
        if (size != null && size[0] == fitW && size[1] == fitH) return;
        fbo.resize(fitW, fitH);
        SIZES.put(fbo, new int[]{fitW, fitH});
    }

    public boolean hovered() {
        return hovered;
    }

    public void reset() {
        gizmo.getCamera().reset();
    }

    public void release() {
        if(copy instanceof Planet planet) BodyRenderers.PLANET.evict(planet);
        source = null;
        copy = null;
        revision = -1;
        hovered = false;
        lastError = null;
        broken = false;
        sky = null;
        skySource = null;
        skyRevision = -1;
    }

    private static boolean inCurrentSystem(StarScape scape) {
        StarScape now = Cosmos.getCurrent();
        return scape != null && now != null && Objects.equals(scape.folderKey, now.folderKey);
    }

    private void unavailable(float width, float height) {
        float areaX = ImGui.getCursorScreenPosX();
        float areaY = ImGui.getCursorScreenPosY();
        ImGui.dummy(width, height);
        String text = "Preview unavailable";
        //System.out.println("unavailable text [" + text + "]");
        float textW = ImGui.calcTextSize(text).x;
        ImGui.getWindowDrawList().addRectFilled(areaX, areaY, areaX + width, areaY + height, CosmosColors.argb(CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.95f), 6f);
        ImGui.getWindowDrawList().addRect(areaX, areaY, areaX + width, areaY + height, CosmosColors.argb(CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.75f), 6f, 0, 1.5f);
        ImGui.getWindowDrawList().addText(areaX + (width - textW) * 0.5f, areaY + (height-ImGui.getTextLineHeight()) * 0.5f, CosmosColors.argb(0.6f, 0.6f, 0.6f, 1f), text);
    }

    public void render(Body body, StarScape scape, float width, float height) {
        show(body, scape, width, height);
    }

    private void show(Body body, StarScape scape, float width, float height) {
        if (!inCurrentSystem(scape)){
            if (copy != null) release();
            unavailable(width, height);
            return;
        }
        int tex=draw(body, scape, width, height);

        float areaX = ImGui.getCursorScreenPosX();
        float areaY = ImGui.getCursorScreenPosY();
        hovered = ImGui.isMouseHoveringRect(areaX, areaY, areaX + width, areaY + height);

        gizmo.setSize(width, height).setTextureId(tex > 0 ? tex : -1);
        gizmo.render();
    }

    private int draw(Body body, StarScape scape, float width, float height){
        try {
            SoulFBO fbo = CosmosFramebuffer.IMGUI.get();
            if (fbo == null) return -1;
            fit(fbo, width, height);
            sync(body);
            if(broken) return -1;
            BodyRenderer<Body> renderer=BodyRenderers.of(copy);
            if(renderer == null) return -1;
            Matrix4f view = new Matrix4f();
            Matrix4f proj = new Matrix4f();
            ImguiGizmoCamera cam = gizmo.getCamera();
            cam.buildViewMatrix(view);
            cam.buildProjectionMatrix(proj, width, height);

            Matrix4f invView = new Matrix4f(view).invert();
            Vector3f eye = new Vector3f(invView.m30(), invView.m31(), invView.m32());
            frame(view, proj, eye, width, height);

            StarScape live = liveSky(scape);
            boolean sky = live != null;
            if(sky) UniverseRenderers.SKYBOX.bake(live);
            SoulGLStateRecorder recorder = new SoulGLStateRecorder();
            recorder.record();
            try {
                int back = copy instanceof BlackHole ? background(live, width, height) : -1;
                //System.out.println("draw back " + back);
                fbo.bind();
                try {
                    clear();
                    if (sky) UniverseRenderers.SKYBOX.render(renderData, SkyboxRenderer.orientation(live), live, 1f);
                    if(copy instanceof BlackHole hole){
                        if(back > 0) BodyRenderers.BLACK_HOLE.renderPreview(hole, renderData, back);
                    } else {
                        renderer.render(copy, renderData, LIGHT);
                    }
                } finally {
                    fbo.unbind();
                }
            } finally {
                recorder.restore();
            }

            RenderSystem.enableDepthTest();
            // 515 is GL_LEQUAL, putting vanilla back how we found it or the world goes funny aftewards
            RenderSystem.depthFunc(515);
            RenderSystem.depthMask(true);

            return fbo.getColorTexture();
        } catch(Exception | LinkageError failure) {
            // failure.printStackTrace();
            // once it throws it stays broken, retrying every frame just spamms the log
            broken = true;
            fail(failure);
            return -1;
        }
    }

    private int background(StarScape live, float width, float height) {
        SoulFBO fbo = CosmosFramebuffer.COPY.get();
        if(fbo == null) return -1;
        fit(fbo, width, height);
        fbo.bind();
        try {
            clear();
            if(live != null) UniverseRenderers.SKYBOX.render(renderData, SkyboxRenderer.orientation(live), live, 1f);
        } finally {
            fbo.unbind();
        }
        return fbo.getColorTexture();
    }

    private StarScape liveSky(StarScape scape){
        if (scape == skySource && skyRevision == workspace.revision()) return sky;
        skySource=scape;
        skyRevision = workspace.revision();
        sky = null;
        StarScape now=Cosmos.getCurrent();
        if(scape != null && now != null && scape.skybox != null && now.skybox != null
                && Objects.equals(scape.folderKey, now.folderKey)
                && SkyboxIO.write(scape.skybox).equals(SkyboxIO.write(now.skybox))) sky = now;
        return sky;
    }

    private static void clear(){
        RenderSystem.depthMask(true);
        RenderSystem.clearColor(0f, 0f, 0f, 0f);
        RenderSystem.clear(16640, false);
    }

    private void fail(Throwable failure){
        String text = failure.toString();
        if(text.equals(lastError)) return;
        lastError = text;
        EditorMod.LOGGER.error("model preview failed", failure);
    }

    private void frame(Matrix4f view, Matrix4f proj, Vector3f eye, float width, float height){
        renderData.viewMat.set(view);
        renderData.viewMatNoTranslation.set(view).setTranslation(0f, 0f, 0f);
        renderData.projMat.set(proj);
        renderData.projMatNormal.set(proj);
        renderData.cameraPosition.set(eye);
        renderData.cameraPositionD.set(eye.x, eye.y, eye.z);
        renderData.playerPosition.set(eye);
        renderData.screenDimensions.set(width, height);
        renderData.fov=FOV;
        renderData.namespace = CosmosCompat.getActiveNamespace();
        renderData.aspectRatio = width / height;
        renderData.renderDistance = SKY_DISTANCE;
        renderData.lod = PREVIEW_LOD;
    }


    private void sync(Body body){
        if (copy != null && body == source && revision == workspace.revision()) return;
        if(copy instanceof Planet evictedPlanet) BodyRenderers.PLANET.evict(evictedPlanet);

        source = body;
        revision = workspace.revision();
        broken = false;
        copy=UniverseCloner.body(body);

        float ratio = body.model.scale > 0f ? FIXED_SCALE / body.model.scale : 1f;
        // if (ratio > 0) System.out.println("sync got ratio");
        copy.model.position.set(0f, 0f, 0f);
        copy.model.scale = FIXED_SCALE;
        if(copy instanceof Planet planet){
            TextureSlots texSlots = planet.textures;
            texSlots.albedo = present(texSlots.albedo);
            texSlots.normal = present(texSlots.normal);
            texSlots.specular = present(texSlots.specular);
            texSlots.emissive = present(texSlots.emissive);
            texSlots.flow = present(texSlots.flow);
            texSlots.night = present(texSlots.night);
            if (!texSlots.hasAlbedo()) texSlots.albedo = BLANK;
            for(Ring ring : planet.rings) {
                ring.scale.mul(ratio);
                ring.particleSize *= ratio;
                ring.particleHeight *= ratio;
                ring.particleLod *= ratio;
            }
        }
    }

    private static String present(String path) {
        if(path == null) return null;
        ResourceLocation loc = ResourceLocation.tryParse(path);
        if(loc == null) return null;
        return Minecraft.getInstance().getResourceManager().getResource(loc).isPresent() ? path : null;
    }

}
