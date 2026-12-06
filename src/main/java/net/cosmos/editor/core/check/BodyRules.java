package net.cosmos.editor.core.check;

import net.cosmos.editor.core.assets.AssetScanner;
import net.cosmos.editor.api.check.Level;
import net.cosmos.editor.api.check.Problem;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.object.BlackHole;
import net.distant.cosmos.api.universe.data.object.Planet;
import net.distant.cosmos.api.universe.data.object.Ring;
import net.distant.cosmos.api.universe.data.object.Star;
import net.distant.cosmos.api.universe.data.sky.SkyBody;
import net.distant.cosmos.api.universe.refs.BodyRefs;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class BodyRules {
    private BodyRules() {}

    private static void err(List<Problem> foundProblems, String key, Body body, String field, String text) {
        foundProblems.add(new Problem(Level.ERROR, key, body.path, field, text));
    }


    private static void warn(List<Problem> foundProblems, String key, Body body, String field, String text){
        foundProblems.add(new Problem(Level.WARN, key, body.path, field, text));
    }

    static void body(List<Problem> foundProblems, StarScape starScape, String key, Body bodyToCheck, boolean lost){
        if (bodyToCheck.name == null || bodyToCheck.name.isBlank()) err(foundProblems, key, bodyToCheck, "name", "empty name");
        if (!bodyToCheck.path.startsWith(key + "/")) err(foundProblems, key, bodyToCheck, "path", "the path is outside the folder of its system");
        if (lost) err(foundProblems, key, bodyToCheck, "parent", why(starScape, bodyToCheck));

        for (var fieldEntry : bodyToCheck.info.fields().entrySet()) {
            String fieldName = fieldEntry.getKey();
            // System.out.println(fieldName);
            if ((fieldName.equals("temperature") || fieldName.equals("life")) && !numeric(fieldEntry.getValue())) warn(foundProblems, key, bodyToCheck, "info", fieldName + " is not a number, the game reads 0");
        }

        if(bodyToCheck.sky != null) {
            if(!bodyToCheck.isPlayable()) warn(foundProblems, key, bodyToCheck, "sky", "has a sky but no dimension id");
            for(SkyBody skyEntry : bodyToCheck.sky.bodies){
                if (skyEntry.objectPath == null || !starScape.has(skyEntry.objectPath)) err(foundProblems, key, bodyToCheck, "sky body", "\"" + skyEntry.objectPath + "\" is not in this system");
            }
        }
        switch(bodyToCheck.kind){
            case STAR -> star(foundProblems, key, (Star) bodyToCheck);
            case BLACKHOLE -> hole(foundProblems, key, (BlackHole) bodyToCheck);
            case PLANET -> planet(foundProblems, key, (Planet) bodyToCheck);
        }

        for (String shape : bodyToCheck.model.shards().values()) missing(foundProblems, AssetScanner.Kind.SHAPE, key, bodyToCheck, "shard", shape);
    }

    private static void missing(List<Problem> foundProblems, AssetScanner.Kind kind, String key, Body body, String field, String assetId){
        if (assetId == null || assetId.isEmpty() || AssetScanner.isEmpty() || AssetScanner.has(kind, assetId)) return;
        warn(foundProblems, key, body, field, (kind == AssetScanner.Kind.SHAPE ? "shape" : "texture") + " \"" + assetId + "\" is not loaded");
    }

    private static String why(StarScape starScape, Body body){
        if (body.path.equals(body.parent)) return "is its own parent";
        if (!starScape.has(body.parent)) return "parent \"" + body.parent + "\" does not exist";

        Set<String> seen = new HashSet<>();
        Body walker = body;
        while (walker != null && !BodyRefs.isRoot(starScape, walker)) {
            if (!seen.add(walker.path)) return "is part of a parent cycle";
            walker = starScape.get(walker.parent);
        }
        return "hangs under a body that is lost";
    }

    private static boolean numeric(String text) {
        try {
            Float.parseFloat(text);
            return true;
        } catch (NumberFormatException err) {
            return false;
        }
    }

    private static void star(List<Problem> foundProblems, String key, Star starToCheck){
        if (starToCheck.isTemperatureMode() && (starToCheck.temperatureK < 700f || starToCheck.temperatureK > 30000f)) err(foundProblems, key, starToCheck, "temperature", "temperature must stay between 700 and 30000");
        if (starToCheck.luminosity > 1.56f) warn(foundProblems, key, starToCheck, "luminosity", "luminosity past 1.56 gets ugly");
        if(!starToCheck.isTemperatureMode() && (starToCheck.rim == null || starToCheck.core == null || starToCheck.bloom == null)) warn(foundProblems, key, starToCheck, "colors", "PRE mode with a missing color");
    }

    private static void hole(List<Problem> foundProblems, String key, BlackHole blackHole){
        if (blackHole.isTemperatureMode() && (blackHole.temperatureK < 700f || blackHole.temperatureK > 30000f)) err(foundProblems, key, blackHole, "temperature", "temperature must stay between 700 and 30000");
        if(blackHole.colorMode == BlackHole.ColorMode.PRE && (blackHole.accretionInnerColor == null || blackHole.accretionMiddleColor == null || blackHole.accretionOuterColor == null || blackHole.bloomColor == null)) warn(foundProblems, key, blackHole, "colors", "PRE mode with a missing color");
        if (blackHole.isWarpMode() && (blackHole.accretionInnerColor != null || blackHole.bloomColor != null)) warn(foundProblems, key, blackHole, "colors", "WARP drops the colors when it is written");
    }

    private static void planet(List<Problem> foundProblems, String key, Planet planetToCheck) {
        if (planetToCheck.planetType == Planet.Type.GAS && !planetToCheck.textures.hasFlow()) warn(foundProblems, key, planetToCheck, "flow", "gas planet without a flow texture");
        if (planetToCheck.planetType == Planet.Type.NORMAL && planetToCheck.textures.hasFlow()) warn(foundProblems, key, planetToCheck, "flow", "flow texture is ignored on a normal planet");
        if(planetToCheck.hasAtmosphere()) {
            var atmoWavelength = planetToCheck.atmosphere.wavelength;
            if (Math.min(atmoWavelength.x, Math.min(atmoWavelength.y, atmoWavelength.z)) < 300f || Math.max(atmoWavelength.x, Math.max(atmoWavelength.y, atmoWavelength.z)) > 800f) warn(foundProblems, key, planetToCheck, "atmosphere", "wavelength is outside 300 to 800");
            if(planetToCheck.isPlayable() && planetToCheck.dimensionEscapeRadius <= 0f) warn(foundProblems, key, planetToCheck, "horizon", "playable planet with an atmosphere but no horizon radius");
        }
        for(Ring ring : planetToCheck.rings){
            if (ring.scale.x >= ring.scale.y) warn(foundProblems, key, planetToCheck, "rings", "ring \"" + ring.name + "\" has inner scale >= outer scale");
            missing(foundProblems, AssetScanner.Kind.TEXTURE, key, planetToCheck, "rings", ring.texture);
            missing(foundProblems, AssetScanner.Kind.TEXTURE, key, planetToCheck, "rings", ring.particleTexture);
        }
        var texSlots = planetToCheck.textures;
        missing(foundProblems, AssetScanner.Kind.TEXTURE, key, planetToCheck, "albedo", texSlots.albedo);
        missing(foundProblems, AssetScanner.Kind.TEXTURE, key, planetToCheck, "normal", texSlots.normal);
        missing(foundProblems, AssetScanner.Kind.TEXTURE, key, planetToCheck, "specular", texSlots.specular);
        missing(foundProblems, AssetScanner.Kind.TEXTURE, key, planetToCheck, "emissive", texSlots.emissive);
        missing(foundProblems, AssetScanner.Kind.TEXTURE, key, planetToCheck, "night", texSlots.night);
        missing(foundProblems, AssetScanner.Kind.TEXTURE, key, planetToCheck, "flow", texSlots.flow);
    }
}
