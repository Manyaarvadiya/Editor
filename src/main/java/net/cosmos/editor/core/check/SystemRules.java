package net.cosmos.editor.core.check;

import net.cosmos.editor.api.check.Level;
import net.cosmos.editor.api.check.Problem;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.sky.Skybox;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

final class SystemRules {
    private SystemRules() {}

    private static final Pattern DIM = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    static void check(List<Problem> out, Map<String, String> dims, StarScape starScape, String key) {
        if(starScape.name == null || starScape.name.isBlank()) out.add(new Problem(Level.ERROR, key, null, "name", "the system has no name"));
        dim(out, dims, key, null, starScape.dimensionId, key);
        skybox(out, starScape, key);
    }

    static void dim(List<Problem> out, Map<String, String> dims, String key, String path, String dimensionId, String owner) {
        if (dimensionId == null) return;
        if (!DIM.matcher(dimensionId).matches()) out.add(new Problem(Level.ERROR, key, path, "dimension id", "\"" + dimensionId + "\" is not namespace:path"));
        String first = dims.putIfAbsent(dimensionId, owner);
        if(first != null) out.add(new Problem(Level.ERROR, key, path, "dimension id", "\"" + dimensionId + "\" is already used by " + first));
    }

    private static void skybox(List<Problem> out, StarScape starScape, String key){
        Skybox skyboxToCheck = starScape.skybox;
        if (skyboxToCheck == null) return;

        if (skyboxToCheck.type == Skybox.Type.TEXTURE && skyboxToCheck.texturePath == null) out.add(new Problem(Level.WARN, key, null, "skybox", "texture skybox without a texture"));
        if(skyboxToCheck.type == Skybox.Type.PRE){
            if(skyboxToCheck.coreColor == null || skyboxToCheck.middleColor == null || skyboxToCheck.edgeColor == null) out.add(new Problem(Level.WARN, key, null, "skybox", "PRE skybox with a missing color"));
            if(skyboxToCheck.isQuasar() && skyboxToCheck.quasarColor == null) out.add(new Problem(Level.WARN, key, null, "skybox", "quasar skybox without a quasar color"));
        }
    }
}
