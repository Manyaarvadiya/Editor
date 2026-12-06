package net.cosmos.editor.core.generator.nodes;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import net.cosmos.editor.core.generator.graph.Graph;
import net.cosmos.editor.core.generator.graph.Node;
import net.cosmos.editor.core.generator.io.PgrafReader;

public final class Templates {
    private static final String FOLDER = "/assets/editor/templates/";

    private static final List<String> NAMES = List.of("Mercury", "Venus", "Earth", "Moon", "Mars", "Jupiter", "Europa", "Saturn", "Titan", "Uranus", "Neptune", "Pluto", "Boreas", "Sin", "J1407b", "Erebus");

    private static final List<String> LISTING = List.of(
            "#Solar System", "Mercury", "Venus", "Earth", "Moon", "Mars", "Jupiter", "Europa", "Saturn", "Titan", "Uranus", "Neptune", "Pluto",
            "#Alpha Centauri", "Boreas",
            "#B1400 Centauri", "Sin", "J1407b",
            "#Gaia BH1", "Erebus");

    private Templates() {}

    public static List<String> names() { return NAMES; }

    public static List<String> listing() { return LISTING; }

    public static Graph blank(){
        Graph graph = new Graph();
        Node pos = graph.add(NodeTypes.byId("input.position"), -200f, -40f);
        Node albedo = graph.add(NodeTypes.byId("output.albedo"), 100f, -40f);
        graph.connect(pos, 0, albedo, 0);
        return graph;
    }

    // file is the lowercased name + .pgraf, so NAMES and the file names have to stay in sync
    public static Graph build(String name){
        String path = FOLDER + name.toLowerCase(Locale.ROOT) + ".pgraf";
        try (InputStream in = Templates.class.getResourceAsStream(path)){
            if (in == null) return null;
            return PgrafReader.read(in.readAllBytes()).graph();
        } catch(IOException t) {
            return null;
        }
    }
}
