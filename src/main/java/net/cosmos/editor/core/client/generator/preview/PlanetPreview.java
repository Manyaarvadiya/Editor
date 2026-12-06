package net.cosmos.editor.core.client.generator.preview;

import com.mojang.blaze3d.systems.RenderSystem;
import imgui.ImGui;
import imgui.flag.ImGuiHoveredFlags;
import net.cosmos.editor.EditorMod;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.widget.BlendMath;
import net.cosmos.editor.core.client.widget.ModelPreview;
import net.cosmos.editor.core.generator.graph.Graph;
import net.cosmos.editor.core.workspace.UniverseCloner;
import net.distant.cosmos.CosmosCompat;
import net.distant.cosmos.api.universe.Cosmos;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.object.Atmosphere;
import net.distant.cosmos.api.universe.data.object.Clouds;
import net.distant.cosmos.api.universe.data.object.Planet;
import net.distant.cosmos.api.universe.data.object.TextureSlots;
import net.distant.cosmos.api.universe.registry.CosmosFramebuffer;
import net.distant.cosmos.api.universe.render.RenderData;
import net.distant.cosmos.api.universe.render.panorama.Panorama;
import net.distant.cosmos.api.universe.render.panorama.PanoramaEngine;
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
import imgui.extension.imguizmo.flag.Mode;

public final class PlanetPreview {
    private static final float FIXED_SCALE=3f;
    private static final float FOV = 45f;

    private static final int PREVIEW_LOD = 1;
    private static final float SKY_DISTANCE = 512f;
    private static final float DIST_START = 8f;
    private static final float ZOOM_STEP = 0.05f;
    private static final float ZOOM_SPEED = 11f;
    private static final long SLOW_BAKE_NANOS = 12_000_000L;
    private static final String BLANK = "editor:textures/gui/editor/bodies/planet_blank.png";
    private static final BodyLight LIGHT = new BodyLight(new Vector3f(1_000_000f, 0f, 0f), new Vector3f(BodyLight.DEFAULT.color()));
    private static final String[] SLOTS = { "albedo", "normal", "specular", "emissive", "flow", "night" };


    private final String previewId;
    private ImguiGizmoScreen gizmo;
    private RenderData gpuRenderData = new RenderData();
    private boolean[] slotOn = { true, true, true, true, true, true };
    private final Planet settings;
    private Planet planet;
    private String key = "";
    private boolean changed = true;
    private boolean broken;
    private String lastError;
    private float dist = DIST_START;
    private float distTarget = DIST_START;
    private boolean spin;
    private final ImguiGizmoConfig viewCfg;
    private final ImguiGizmoConfig rotateCfg;

    public PlanetPreview(String previewId) {
        this.previewId = previewId;
        this.settings = defaults(previewId);
        setShape(shape);

        ImguiGizmoConfig gizmoConfig = ImguiGizmoConfig.universal()
                .withLockTransform(true)
                .withShowViewCube(false)
                .withShowGrid(false)
                .withGridSize(1f)
                .build();

        viewCfg = gizmoConfig;
        rotateCfg = ImguiGizmoConfig.rotate()
                .withMode(Mode.WORLD)
                .withShowViewCube(false)
                .withShowGrid(false)
                .withGridSize(1f)
                .build();

        ImguiGizmoCamera cam = new ImguiGizmoCamera()
                .setYaw(45f)
                .setPitch(30f)
                .setDistance(DIST_START)
                .setDistanceLimits(1f, 200f)
                .setOrbitSensitivity(0.5f)
                .setZoomSensitivity(0f)
                .setFovDeg(FOV)
                .setNearFar(0.1f, 2000f);

        ImguiGizmoTheme theme=ImguiGizmoTheme.dark()
                .withBackgroundArgb(CosmosColors.argb(CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.95f))
                .withBorderArgb(CosmosColors.argb(CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.75f))
                .withBorderThickness(0f)
                .withBorderRounding(0f)
                .withGridColor(CosmosColors.argb(CosmosColors.PANEL_R, CosmosColors.PANEL_G, CosmosColors.PANEL_B, 1.0f))
                .build();

        gizmo = new ImguiGizmoScreen("##genPlanet" + previewId)
                .setConfig(gizmoConfig)
                .setTheme(theme)
                .setCamera(cam)
                .setFlipTextureY(true);
    }

    private static Planet defaults(String planetId) {
        Planet fresh = new Planet();
        fresh.model.setShard("cosmos", "cosmos:shape/cube");
        fresh.path = "generator/preview_" + planetId;
        fresh.name = "Preview";
        fresh.atmosphere = null;
        fresh.clouds = null;
        return fresh;
    }

    private String shape = "sphere";

    public Planet settings() { return settings; }


    public boolean spinning() { return spin; }

    public void toggleSpin() {
        spin = !spin;
        gizmo.setConfig(spin ? rotateCfg : viewCfg);
    }

    public String shape() { return shape; }

    public void setShape(String nextShape){
        shape = "sphere".equals(nextShape) ? "sphere" : "cube";
        settings.model.shards().clear();
        settings.model.setShard("cosmos", "cosmos:shape/cube");
        if (shape.equals("sphere")) {
            settings.model.setShard("spheromatic", "spheromatic:shape/sphere");
            String active=otherNamespace();
            if (active != null) settings.model.setShard(active, "spheromatic:shape/sphere");
        }
        changed = true;
    }

    private String namespace() {
        String active = otherNamespace();
        if (shape.equals("sphere") && active != null) return active;
        return "cosmos";
    }

    // cosmos is the base shard already, so only a modded active namespace gets an extra one
    private static String otherNamespace() {
        String active = CosmosCompat.getActiveNamespace();
        return active != null && !active.equals("cosmos") ? active : null;
    }

    public static Atmosphere freshAtmosphere(){
        Atmosphere atmosphere = new Atmosphere();
        atmosphere.falloff = 3.6f;
        atmosphere.scatter = 23.2f;
        atmosphere.wavelength.set(710f, 540f, 440f);
        return atmosphere;
    }

    public static Clouds freshClouds() {
        Clouds clouds=new Clouds();
        clouds.speed = 0.05f;
        clouds.wind = 0.2f;
        clouds.morph = 0.15f;
        clouds.density=0.535f;
        clouds.size = 0.25f;
        clouds.color.set(1f, 1f, 1f, 0.8f);
        return clouds;
    }

    public void apply(Graph graph) {
        setShape(graph.shape);
        if (graph.atmOn) {
            Atmosphere startingAtmosphere = freshAtmosphere();
            startingAtmosphere.falloff = graph.atm[0];
            startingAtmosphere.scatter = graph.atm[1];
            startingAtmosphere.wavelength.set(graph.atm[2], graph.atm[3], graph.atm[4]);
            settings.atmosphere = startingAtmosphere;
        } else {
            settings.atmosphere = null;
        }
        if(graph.cloudOn) {
            Clouds startingClouds = freshClouds();
            startingClouds.speed = graph.cloud[0];
            startingClouds.wind = graph.cloud[1];
            startingClouds.morph = graph.cloud[2];
            startingClouds.density = graph.cloud[3];
            startingClouds.size = graph.cloud[4];
            startingClouds.color.set(graph.cloud[5], graph.cloud[6], graph.cloud[7], graph.cloud[8]);
            settings.clouds = startingClouds;
        }else{
            settings.clouds = null;
        }
        changed = true;
    }

    public void store(Graph graph) {
        graph.shape = shape;
        graph.atmOn = settings.atmosphere != null;
        graph.cloudOn = settings.clouds != null;
        Atmosphere settingsAtmosphere = settings.atmosphere;
        if (settingsAtmosphere != null) {
            graph.atm[0] = settingsAtmosphere.falloff;
            graph.atm[1] = settingsAtmosphere.scatter;
            graph.atm[2] = settingsAtmosphere.wavelength.x;
            graph.atm[3] = settingsAtmosphere.wavelength.y;
            graph.atm[4] = settingsAtmosphere.wavelength.z;
        }
        Clouds settingsClouds = settings.clouds;
        if (settingsClouds != null) {
            graph.cloud[0] = settingsClouds.speed;
            graph.cloud[1] = settingsClouds.wind;
            graph.cloud[2] = settingsClouds.morph;
            graph.cloud[3] = settingsClouds.density;
            graph.cloud[4] = settingsClouds.size;
            graph.cloud[5] = settingsClouds.color.x;
            graph.cloud[6] = settingsClouds.color.y;
            graph.cloud[7] = settingsClouds.color.z;
            graph.cloud[8] = settingsClouds.color.w;
        }
    }

    public void changed() { changed = true; }

    public boolean slotOn(String slot) {
        for (int slotIndex = 0; slotIndex < SLOTS.length; slotIndex++) {
            if(SLOTS[slotIndex].equals(slot)) return slotOn[slotIndex];
        }
        return false;
    }

    public void slotOn(String slot, boolean enabled) {
        for (int slotIndex = 0; slotIndex < SLOTS.length; slotIndex++){
            if(SLOTS[slotIndex].equals(slot)) slotOn[slotIndex] = enabled;
        }
    }

    public static boolean isSlot(String slot) {
        if (slot.equals("albedo_sphere") || slot.equals("flow_sphere")) return true;
        for (String name : SLOTS) {
            if (name.equals(slot)) return true;
        }
        return false;
    }

    public void release() {
        if (planet != null) BodyRenderers.PLANET.evict(planet);
        planet = null;
        key = "";
        broken = false;
    }

    public boolean render(TextureBank bank, float viewWidth, float viewHt) {
        float viewX = ImGui.getCursorScreenPosX();
        float viewY = ImGui.getCursorScreenPosY();
        // System.out.println("y: " + y);
        boolean hovered = ImGui.isMouseHoveringRect(viewX, viewY, viewX + viewWidth, viewY + viewHt);
        zoom(hovered && ImGui.isWindowHovered(ImGuiHoveredFlags.ChildWindows));
        spin(hovered);
        int tex = draw(bank, viewWidth, viewHt);
        //System.out.println(tex);
        gizmo.setSize(viewWidth, viewHt).setTextureId(tex > 0 ? tex : -1);
        gizmo.render();
        ImGui.getWindowDrawList().addRect(viewX, viewY, viewX + viewWidth, viewY + viewHt, CosmosColors.dullBlueSteel(0.95f), 6f, 0, 2f);
        return hovered;
    }

    private void spin(boolean hovered){
        if(!spin) return;
        Matrix4f gizmoModelMatrix = gizmo.getMatrices().getModelMatrix();
        if (gizmoModelMatrix == null || planet == null) return;
        Vector3f eulerRad=new Vector3f();
        // gizmo gives a matrix, the model wants degrees, so go through euler angles (can drift a bit, shruggie)
        new Matrix4f(gizmoModelMatrix).getEulerAnglesXYZ(eulerRad);
        planet.model.rotation.set((float) Math.toDegrees(eulerRad.x), (float) Math.toDegrees(eulerRad.y), (float) Math.toDegrees(eulerRad.z));
    }

    private void zoom(boolean hovered) {
        var io = ImGui.getIO();
        float wheel = hovered ? io.getMouseWheel() : 0f;
        if(wheel != 0f) {
            distTarget = Math.max(1f, Math.min(200f, distTarget * (float) Math.exp(-wheel*ZOOM_STEP)));
        }
        float zoomLerp = BlendMath.glideFraction(ZOOM_SPEED, Math.min(io.getDeltaTime(), 0.1f));
        // if (zoomLerp > 0) System.out.println("zoom got zoomLerp");
        dist=(float) Math.exp(Math.log(dist)+(Math.log(distTarget) - Math.log(dist)) * zoomLerp);
        gizmo.getCamera().setDistance(dist);
    }

    private void sync(TextureBank bank) {
        String[] paths = new String[SLOTS.length];
        // key of the current texture setup, same as last time means nothing to reupload
        StringBuilder slotKey = new StringBuilder();
        boolean uv = shape.equals("sphere") && bank.path("albedo_sphere") != null;
        for(int slotIndex=0; slotIndex < SLOTS.length; slotIndex++) {
            String use = SLOTS[slotIndex];
            if(uv && (use.equals("albedo") || use.equals("flow"))) use = use + "_sphere";
            paths[slotIndex] = slotOn[slotIndex] ? bank.path(use) : null;
            slotKey.append(paths[slotIndex]).append('|');
        }
        slotKey.append(uv);
        String built = slotKey.toString();
        if (planet != null && built.equals(key) && !changed) return;
        if (planet != null) BodyRenderers.PLANET.evict(planet);
        key = built;
        changed = false;
        broken = false;

        Planet fresh = (Planet) UniverseCloner.body(settings);
        fresh.path = settings.path;
        fresh.model.position.set(0f, 0f, 0f);
        fresh.model.scale = FIXED_SCALE;
        if(uv) {
            fresh.model.shards().clear();
            fresh.model.setShard("cosmos", "cosmos:shape/cube");
            fresh.model.setShard("spheromatic", "spheromatic:shape/sphere_uv");
            String active = otherNamespace();
            if(active != null) fresh.model.setShard(active, "spheromatic:shape/sphere_uv");
        }
        TextureSlots slots = fresh.textures;
        slots.albedo=paths[0];
        slots.normal = paths[1];
        slots.specular = paths[2];
        slots.emissive = paths[3];
        slots.flow = paths[4];
        slots.night = paths[5];
        if(paths[4] != null && paths[1] == null) fresh.planetType = Planet.Type.GAS;
        if (!slots.hasAlbedo()) slots.albedo=BLANK;
        planet=fresh;
    }

    private int draw(TextureBank bank, float viewWidth, float viewHt) {
        try {
            SoulFBO fbo = CosmosFramebuffer.IMGUI.get();
            if(fbo == null) return -1;
            ModelPreview.fit(fbo, viewWidth, viewHt);
            sync(bank);
            spin(false);
            if(broken || planet == null) return -1;
            Body body = planet;
            BodyRenderer<Body> renderer = BodyRenderers.of(body);
            if(renderer == null) return -1;
            Matrix4f view = new Matrix4f();
            Matrix4f proj = new Matrix4f();
            ImguiGizmoCamera cam = gizmo.getCamera();
            cam.buildViewMatrix(view);
            cam.buildProjectionMatrix(proj, viewWidth, viewHt);

            Matrix4f invView = new Matrix4f(view).invert();
            Vector3f eye=new Vector3f(invView.m30(), invView.m31(), invView.m32());
            frame(view, proj, eye, viewWidth, viewHt);

            StarScape sky = pickSky();
            boolean skyOn = sky != null && bakeSky(sky);

            SoulGLStateRecorder recorder = new SoulGLStateRecorder();
            recorder.record();
            try {
                fbo.bind();
                try {
                    RenderSystem.depthMask(true);
                    RenderSystem.clearColor(0f, 0f, 0f, 0f);
                    // 16640 = color + depth bit
                    RenderSystem.clear(16640, false);
                    if(skyOn) drawSky(sky);
                    renderer.render(planet, gpuRenderData, LIGHT);
                } finally {
                    fbo.unbind();
                }
            } finally {
                recorder.restore();
            }
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(515);
            RenderSystem.depthMask(true);
            return fbo.getColorTexture();
        } catch(Exception | LinkageError t) {
            broken=true;
            String text = t.toString();
            if(!text.equals(lastError)) EditorMod.LOGGER.error("generator planet preview failed", t);
            lastError = text;
            return -1;
        }
    }

    private static boolean skyBroken;
    private static int slowBakes;

    private static StarScape pickSky() {
        if (skyBroken) return null;
        StarScape live = Cosmos.getCurrent();
        if (live != null && live.skybox != null) return live;
        Panorama panorama = PanoramaEngine.active();
        if (panorama == null) panorama = PanoramaEngine.get(PanoramaEngine.HOME);
        StarScape menu = panorama == null ? null : panorama.scape;
        return menu != null && menu.skybox != null ? menu : null;
    }

    private static boolean bakeSky(StarScape sky) {
        try {
            long began = System.nanoTime();
            UniverseRenderers.SKYBOX.bake(sky);
            if(System.nanoTime() - began > SLOW_BAKE_NANOS){
                if(++slowBakes >= 3) skyBroken=true;
            } else {
                slowBakes = 0;
            }
            return !skyBroken;
        } catch(Exception | LinkageError t) {
            skyBroken = true;
            EditorMod.LOGGER.error("generator preview skybox failed", t);
            return false;
        }
    }

    private void drawSky(StarScape sky) {
        try {
            UniverseRenderers.SKYBOX.render(gpuRenderData, SkyboxRenderer.orientation(sky), sky, 1f);
        } catch(Exception | LinkageError ex) {
            skyBroken = true;
            EditorMod.LOGGER.error("generator preview skybox failed", ex);
        }
    }

    private void frame(Matrix4f view, Matrix4f proj, Vector3f eye, float viewWidth, float viewHt) {
        gpuRenderData.viewMat.set(view);
        gpuRenderData.viewMatNoTranslation.set(view).setTranslation(0f, 0f, 0f);
        gpuRenderData.projMat.set(proj);
        gpuRenderData.projMatNormal.set(proj);
        gpuRenderData.cameraPosition.set(eye);
        gpuRenderData.cameraPositionD.set(eye.x, eye.y, eye.z);
        gpuRenderData.playerPosition.set(eye);
        gpuRenderData.screenDimensions.set(viewWidth, viewHt);
        gpuRenderData.fov = FOV;
        gpuRenderData.namespace = namespace();
        gpuRenderData.aspectRatio = viewWidth / viewHt;
        gpuRenderData.renderDistance = SKY_DISTANCE;
        gpuRenderData.lod = PREVIEW_LOD;
    }
}
