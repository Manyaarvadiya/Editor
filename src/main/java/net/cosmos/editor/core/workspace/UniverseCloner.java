package net.cosmos.editor.core.workspace;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.distant.cosmos.api.universe.convert.BodyIO;
import net.distant.cosmos.api.universe.convert.StarScapeIO;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.object.BlackHole;
import net.distant.cosmos.api.universe.data.object.Planet;
import net.distant.cosmos.api.universe.data.object.Star;


import java.util.Map;

public class UniverseCloner {
    private UniverseCloner(){}

    public static JsonObject write(Body body){
        JsonObject json = BodyIO.write(body);

        if (body.name == null) json.addProperty("name", body.path);
        return json;
    }

    public static Body body(Body original){
        return BodyIO.read(original.path, write(original));
    }

    public static String pack(StarScape starScape) {
        JsonObject bodies = new JsonObject();
        for(Body bodyToWrite : starScape.all()) bodies.add(bodyToWrite.path, write(bodyToWrite));
        JsonObject out = new JsonObject();
        out.add("scape", StarScapeIO.write(starScape));
        out.add("bodies", bodies);
        return out.toString();
    }

    public static StarScape unpack(String text) {
        JsonObject packed = JsonParser.parseString(text).getAsJsonObject();
        StarScape starScape = StarScapeIO.read(packed.getAsJsonObject("scape"));
        for (Map.Entry<String, JsonElement> bodyEntry : packed.getAsJsonObject("bodies").entrySet()){
            starScape.put(BodyIO.read(bodyEntry.getKey(), bodyEntry.getValue().getAsJsonObject()));
        }
        return starScape;
    }

    public static StarScape scape(StarScape starScape){
        StarScape copy = unpack(pack(starScape));
        copy.folderKey = starScape.folderKey;
        return copy;
    }

    public static void assign(Body to, Body from){
        if(to.kind != from.kind) throw new IllegalArgumentException("the type of a body cannot change here");
        to.name = from.name;
        to.parent = from.parent;
        to.model = from.model;
        to.info = from.info;
        to.dimensionId = from.dimensionId;
        to.dimensionGravity = from.dimensionGravity;
        to.dimensionEscapeRadius = from.dimensionEscapeRadius;
        to.sky = from.sky;

        // kind specific fields, the shared ones were copied above. kinds that differ copy nothing (caller checks kind first)
        if(to instanceof Star typedTo && from instanceof Star typedFrom) {
            typedTo.colorMode = typedFrom.colorMode;
            typedTo.temperatureK = typedFrom.temperatureK;
            typedTo.rim = typedFrom.rim;
            typedTo.core = typedFrom.core;
            typedTo.bloom = typedFrom.bloom;
            typedTo.luminosity = typedFrom.luminosity;
        } else if(to instanceof BlackHole typedTo && from instanceof BlackHole typedFrom){
            typedTo.colorMode = typedFrom.colorMode;
            typedTo.temperatureK=typedFrom.temperatureK;
            typedTo.accretionInnerColor = typedFrom.accretionInnerColor;
            typedTo.accretionMiddleColor=typedFrom.accretionMiddleColor;
            typedTo.accretionOuterColor = typedFrom.accretionOuterColor;
            typedTo.bloomColor = typedFrom.bloomColor;
            typedTo.accretionSpeed = typedFrom.accretionSpeed;
            typedTo.accretionScale = typedFrom.accretionScale;
            typedTo.accretionTwist = typedFrom.accretionTwist;
            typedTo.bloomStrength = typedFrom.bloomStrength;
        } else if(to instanceof Planet typedTo && from instanceof Planet typedFrom){
            typedTo.planetType = typedFrom.planetType;
            typedTo.textures = typedFrom.textures;
            typedTo.atmosphere = typedFrom.atmosphere;
            typedTo.clouds = typedFrom.clouds;
            typedTo.rings.clear();
            typedTo.rings.addAll(typedFrom.rings);
        }
    }
}
