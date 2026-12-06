package net.cosmos.editor.core.client.generator.canvas;

import imgui.ImDrawList;
import imgui.ImGui;
import imgui.flag.ImGuiButtonFlags;
import imgui.flag.ImGuiKey;
import java.util.ArrayList;
import java.util.List;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.widget.BlendMath;
import net.cosmos.editor.core.client.widget.ChromeButton;
import net.cosmos.editor.core.generator.edit.GraphHistory;
import net.cosmos.editor.core.generator.graph.Graph;
import net.cosmos.editor.core.generator.graph.GraphSnapshot;
import net.cosmos.editor.core.generator.graph.Link;
import net.cosmos.editor.core.generator.graph.Node;
import net.cosmos.editor.core.generator.graph.NodeType;
import net.cosmos.editor.core.generator.graph.ParamSpec;
import net.cosmos.editor.core.generator.graph.PinType;
import net.cosmos.editor.core.generator.graph.Section;
import net.cosmos.editor.core.generator.nodes.NodeTypes;
import net.cosmos.editor.core.generator.nodes.Templates;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiHoveredFlags;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImString;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

public class GeneratorCanvas {
    private static final float CELL = 32f;
    private static final float SNAP = 8f;


    private static final float HUD_PAD=10f;
    private static final float HUD_H = 24f;
    private static final float HUD_ICON = 14f;
    private static final float DUPLICATE_OFFSET = 32f;

    private final Graph graph = Templates.blank();
    private GraphHistory history = new GraphHistory(graph);
    private final NodePickerPopup palette = new NodePickerPopup();
    private final NodeParamInspector inspector = new NodeParamInspector();
    private final List<Node> selection = new ArrayList<>();
    private Section pickedSection;
    private Link pickedLink;
    private Link menuLink;
    private float menuX;
    private float menuY;
    private float menuWX;
    private float menuWY;
    private final Map<Node, float[]> dotDirs = new HashMap<>();
    private static final float[] NO_DIR = { 0f, 0f };

    private float viewW = 800f;
    private float viewH = 500f;
    private final SectionRename sectionRename = new SectionRename();

    private boolean sameAsSection(Collection<Node> sel) {
        for (Section sec : graph.sections()) if (sec.members.size() == sel.size() && sec.members.containsAll(sel)) return true;
        return false;
    }
    private static GraphSnapshot clip;
    private Node dragged;
    private Map<Node, float[]> dragOrigin;
    private float dragAccX;
    private float dragAccY;
    private Node collapse;
    private Node paramNode;
    private int paramIndex;
    private float paramAcc;
    private PinRef pending;
    private PinRef dropPin;
    private float addX;
    private float addY;
    private boolean boxing;
    private float boxX;
    private float boxY;
    private boolean rightHeld;
    private float rightX;
    private float rightY;
    private boolean dirty = false;
    private boolean snapOn = false;
    // zoom + pan
    private final CanvasViewport viewport = new CanvasViewport();
    private FlowHighlight flow = new FlowHighlight();
    private float lastMouseX;
    private float lastMouseY;
    private boolean centred = false;
    private Node noteNode;
    private boolean noteFresh;
    private ImString noteBuf = new ImString(2000);

    public float zoom() { return viewport.zoom; }

    public Graph graph(){ return graph; }

    public int revision(){ return history.revision(); }

    public void load(Graph loaded) {
        graph.take(loaded);
        selection.clear();
        dragged = null;
        dragOrigin = null;
        collapse = null;
        paramNode = null;
        pending=null;
        dropPin = null;
        pickedLink = null;
        menuLink = null;
        pickedSection = null;
        boxing = false;
        dirty = false;
        centred = false;
        viewport.zoom = 1f;
        viewport.zoomTarget = 1f;
        history.reset();
    }

    // called when the generator window closes. anything half done (an edit waiting for the mouse to come up,
    // a drag, a link in the air) would otherwise still be sitting here when it opens again and block the commit
    public void settle() {
        if (dirty) {
            history.commit();
            dirty = false;
        }
        dragged = null;
        dragOrigin = null;
        paramNode = null;
        pending = null;
        dropPin = null;
        collapse = null;
        boxing = false;
        inspector.reset();
    }

    public void render(){
        float cw = ImGui.getContentRegionAvailX();
        float ch = ImGui.getContentRegionAvailY();
        if (cw < 4f || ch < 4f) return;
        viewW = cw;
        viewH = ch;
        float canvasX = ImGui.getCursorScreenPosX();
        float canvasY = ImGui.getCursorScreenPosY();

        if (!centred){
            viewport.panX = cw * 0.5f;
            viewport.panY = ch * 0.5f;
            centred = true;
        }

        String label = Math.round(viewport.zoom*100f) + "%";
        float hudW = 8f + HUD_ICON + 6f + ImGui.calcTextSize(label).x + 10f;
        float hudX = canvasX + HUD_PAD;
        float hudY = canvasY + ch - HUD_PAD - HUD_H;
        ImGui.setCursorScreenPos(hudX, hudY);
        boolean resetClicked = ChromeButton.invisible("##generatorViewReset", hudW, HUD_H);
        boolean hudOver=ImGui.isItemHovered();
        ImGui.setCursorScreenPos(canvasX, canvasY);
        ImGui.invisibleButton("##generatorCanvas", cw, ch,
                ImGuiButtonFlags.MouseButtonLeft | ImGuiButtonFlags.MouseButtonRight | ImGuiButtonFlags.MouseButtonMiddle);
        boolean hovered = ImGui.isItemHovered();
        boolean active = ImGui.isItemActive();
        boolean clicked = ImGui.isItemClicked(0);
        boolean rightClicked = ImGui.isItemClicked(1);

        float mouseX = ImGui.getMousePosX();
        float mouseY=ImGui.getMousePosY();
        float worldX = (mouseX - canvasX - viewport.panX) / viewport.zoom;
        float worldY = (mouseY - canvasY - viewport.panY) / viewport.zoom;
        boolean additive = ImGui.getIO().getKeyShift();

        buildDotDirs();
        if (menuLink != null && ImGui.isMouseClicked(0)) {
            int row = menuRow(mouseX, mouseY);
            if (row == 0){
                graph.disconnect(menuLink);
                if(pickedLink == menuLink) pickedLink = null;
                dirty = true;
            } else if (row == 1) {
                addDot(menuLink, menuWX, menuWY);
            }
            menuLink = null;
            if(row >= 0) clicked = false;
        }
        if (clicked) {
            PinRef pin = pickPin(worldX, worldY);
            Node infoNode = pin == null ? pickInfo(worldX, worldY) : null;
            Node body = pin == null && infoNode == null ? pick(worldX, worldY) : null;
            Link wire = body == null && pin == null && infoNode == null ? pickLink(worldX, worldY) : null;
            if(infoNode != null){
                noteNode = infoNode;
                noteFresh = true;
                noteBuf.set(infoNode.note == null ? "" : infoNode.note);
            } else if(pin != null) {
                pickedLink = null;
                beginLink(pin);
            } else if (wire != null) {
                pickedLink = wire;
                pickedSection = null;
                selection.clear();
            } else {
                pickedLink = null;
                Node hit = body;
                int param = hit == null || additive ? -1 : NodeLayout.paramAt(hit, worldX, worldY);
                if (param >= 0){
                    pressParam(hit, param);
                } else if (hit != null) {
                    pressNode(hit, additive);
                } else if (SectionView.labelAt(graph, worldX, worldY) != null) {
                    Section section = SectionView.labelAt(graph, worldX, worldY);
                    pickedSection = section;
                    selection.clear();
                    selection.addAll(section.members);
                    if (ImGui.isMouseDoubleClicked(0)) sectionRename.open(section, mouseX, mouseY);
                    else if(!section.members.isEmpty()) dragged = section.members.get(0);
                } else {
                    pickedSection = null;
                    if (!additive) selection.clear();
                    boxing = true;
                    boxX = mouseX;
                    boxY = mouseY;
                }
            }
        }
        if (rightClicked){
            rightHeld = true;
            rightX = mouseX;
            rightY = mouseY;
        }
        if (rightHeld && !ImGui.isMouseDown(1)) {
            rightHeld = false;
            if (hovered && near(mouseX, mouseY, rightX, rightY, 4f)) {
                Link wire = pick(worldX, worldY) == null ? pickLink(worldX, worldY) : null;
                if (wire != null){
                    menuLink = wire;
                    menuX = mouseX;
                    menuY = mouseY;
                    menuWX = worldX;
                    menuWY = worldY;
                } else if (pick(worldX, worldY) == null) openPalette(null, mouseX, mouseY, worldX, worldY);
            }
        }
        if (!ImGui.isMouseDown(0)){
            dragged = null;
            dragOrigin = null;
            paramNode = null;
            if (collapse != null) {
                selection.clear();
                selection.add(collapse);
                collapse = null;
            }
            if (boxing) finishBox(canvasX, canvasY, mouseX, mouseY);
            if (pending != null) finishLink(pickPin(worldX, worldY), hovered, mouseX, mouseY, worldX, worldY);
        }

        keys(hovered, worldX, worldY);
        if(pickedLink != null && !graph.links().contains(pickedLink)) pickedLink = null;
        if (active && pending == null && !boxing) {
            float mouseDeltaX = mouseX - lastMouseX;
            float mouseDeltaY = mouseY - lastMouseY;
            if(paramNode != null) {
                if (mouseDeltaX != 0f){
                    editParam(mouseDeltaX / viewport.zoom);
                    dirty = true;
                }
            } else if (dragged != null) {
                if (mouseDeltaX != 0f || mouseDeltaY != 0f){
                    if (dragOrigin == null) beginDrag();
                    dragAccX += mouseDeltaX / viewport.zoom;
                    dragAccY += mouseDeltaY / viewport.zoom;
                    float moveX = dragAccX;
                    float moveY = dragAccY;
                    float[] anchor = dragOrigin.get(dragged);
                    if ((snapOn != ImGui.getIO().getKeyCtrl()) && anchor != null) {
                        moveX = Math.round((anchor[0] + dragAccX) / SNAP)*SNAP - anchor[0];
                        moveY = Math.round((anchor[1]+dragAccY) / SNAP) * SNAP - anchor[1];
                    }
                    for (Node node : selection) {
                        float[] origin = dragOrigin.get(node);
                        if (origin == null) continue;
                        node.nodeX = origin[0] + moveX;
                        node.nodeY = origin[1] + moveY;
                    }
                    collapse = null;
                    dirty = true;
                }
            } else if (ImGui.isMouseDown(1) || ImGui.isMouseDown(2)) {
                viewport.panX += mouseDeltaX;
                viewport.panY += mouseDeltaY;
            }
        }
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        if (hovered) viewport.wheel(ImGui.getIO().getMouseWheel(), mouseX-canvasX, mouseY - canvasY);
        viewport.ease();

        Node under = hovered && dragged == null && pending == null && !boxing ? pick(worldX, worldY) : null;
        PinRef hot = hovered && !boxing ? pickPin(worldX, worldY) : null;
        boolean hotValid = hot != null && (pending == null || canFinish(hot));

        ImDrawList drawList = ImGui.getWindowDrawList();
        drawList.pushClipRect(canvasX, canvasY, canvasX + cw, canvasY + ch, true);
        grid(drawList, canvasX, canvasY, cw, ch);
        float originX = canvasX + viewport.panX;
        float originY = canvasY + viewport.panY;
        SectionView.draw(drawList, graph, originX, originY, viewport.zoom, pickedSection);
        flow.update(graph);
        for (Link link : graph.links()){
            float fromX = originX+NodeLayout.pinWorldX(link.from, true) * viewport.zoom;
            float fromY = originY + NodeLayout.pinWorldY(link.from, link.fromPin, true) * viewport.zoom;
            float toX = originX + NodeLayout.pinWorldX(link.to, false) * viewport.zoom;
            float toY = originY + NodeLayout.pinWorldY(link.to, link.toPin, false)*viewport.zoom;
            float reach = Math.max(40f * viewport.zoom, Math.abs(toX - fromX) * 0.5f);
            if (Math.max(fromX, toX)+reach < canvasX || Math.min(fromX, toX) - reach > canvasX + cw || Math.max(fromY, toY) < canvasY || Math.min(fromY, toY) > canvasY + ch) continue;
            int color = wireTone(link.from, true);
            int colorTo = wireTone(link.to, false);
            float[] fromDir = dirOf(link.from);
            float[] toDir = dirOf(link.to);
            Float fromRank = flow.rankOf(link.from);
            Float toRank = flow.rankOf(link.to);
            if (fromRank != null && toRank != null) {

                float lit = Math.max(0f, Math.min(1f, (flow.shown() - fromRank) / Math.max(0.0001f, toRank - fromRank)));
                LinkView.draw(drawList, fromX, fromY, toX, toY, dim(color, 0.38f), dim(colorTo, 0.38f), viewport.zoom, fromDir[0], fromDir[1], toDir[0], toDir[1]);
                if(lit > 0f){
                    LinkView.drawPart(drawList, fromX, fromY, toX, toY, color, colorTo, viewport.zoom, fromDir[0], fromDir[1], toDir[0], toDir[1], lit, 0.8f);
                    if (lit < 0.999f) {
                        float run = (float) ((ImGui.getTime() * 1.2) % 1.0) * lit;
                        LinkView.packet(drawList, fromX, fromY, toX, toY, colorTo, viewport.zoom, fromDir[0], fromDir[1], toDir[0], toDir[1], run);
                        LinkView.head(drawList, fromX, fromY, toX, toY, colorTo, viewport.zoom, fromDir[0], fromDir[1], toDir[0], toDir[1], lit);
                    }
                }
            } else {
                LinkView.draw(drawList, fromX, fromY, toX, toY, color, colorTo, viewport.zoom, fromDir[0], fromDir[1], toDir[0], toDir[1]);
            }
            if (link == pickedLink) LinkView.draw(drawList, fromX, fromY, toX, toY, CosmosColors.text(0.95f), viewport.zoom + 1f, fromDir[0], fromDir[1], toDir[0], toDir[1]);
        }
        for (Node node : graph.nodes()) {
            float nsx = originX + node.nodeX * viewport.zoom;
            float nsy=originY + node.nodeY * viewport.zoom;
            if(nsx + (NodeLayout.width(node) + 16f) * viewport.zoom < canvasX || nsx-16f*viewport.zoom > canvasX + cw || nsy + (NodeLayout.height(node) + 16f) * viewport.zoom < canvasY || nsy - 16f * viewport.zoom > canvasY + ch) continue;
            NodeView.draw(drawList, node, originX, originY, viewport.zoom, selection.contains(node), node == under, hot, hotValid);
        }
        if (flow.isActive()) {
            float pulse = 0.5f + 0.5f * (float) Math.sin(ImGui.getTime() * 5.0);
            for(Node node : graph.nodes()) {
                Float rank=flow.rankOf(node);
                if (rank == null || rank > flow.shown()) continue;
                float gx0 = originX + node.nodeX * viewport.zoom;
                float gy0 = originY + node.nodeY * viewport.zoom;
                float gx1 = gx0 + NodeLayout.width(node) * viewport.zoom;
                float gy1 = gy0 + NodeLayout.height(node) * viewport.zoom;
                if (gx1 < canvasX || gx0 > canvasX + cw || gy1 < canvasY || gy0 > canvasY + ch) continue;
                int tone = NodePickerPopup.nodeColor(node.type, 1f);
                int rgb = tone & 0x00FFFFFF;
                boolean edge = rank > flow.shown() - 0.05f;
                float glowRound = 7f * viewport.zoom;
                drawList.addRectFilled(gx0, gy0, gx1, gy1, rgb | ((int) ((edge ? 22f+22f * pulse : 16f)) << 24), glowRound);
                drawList.addRect(gx0, gy0, gx1, gy1, rgb | ((int) (edge ? 150f + 70f * pulse : 90f) << 24), glowRound, 0, edge ? 1.8f : 1.2f);
            }
        }
        if (pickedLink != null) {
            NodeView.mark(drawList, originX + NodeLayout.pinWorldX(pickedLink.from, true) * viewport.zoom, originY+NodeLayout.pinWorldY(pickedLink.from, pickedLink.fromPin, true) * viewport.zoom, viewport.zoom);
            NodeView.mark(drawList, originX+NodeLayout.pinWorldX(pickedLink.to, false) * viewport.zoom, originY + NodeLayout.pinWorldY(pickedLink.to, pickedLink.toPin, false) * viewport.zoom, viewport.zoom);
        }
        if(pending != null) pendingLink(drawList, originX, originY, mouseX, mouseY);
        if(boxing) boxRect(drawList, mouseX, mouseY);
        drawList.popClipRect();

        if (menuLink != null) drawMenu(drawList, mouseX, mouseY);
        hud(drawList, label, hudX, hudY, hudW, hudOver);
        float arrangeX = hudX + hudW + 6f;
        ImGui.setCursorScreenPos(arrangeX, hudY);
        float arrW = 10f+ImGui.calcTextSize("Arrange").x + 10f;
        boolean kondoClicked = ChromeButton.invisible("##generatorArrange", arrW, HUD_H);
        boolean kondoOver = ImGui.isItemHovered();
        toolChip(drawList, "Arrange", arrangeX, hudY, arrW, kondoOver, false);
        if (kondoOver) {
            ImGui.beginTooltip();
            ImGui.textUnformatted("Arrange sections and nodes as blocks (L)");
            ImGui.endTooltip();
        }
        float snapX = arrangeX + arrW + 6f;
        ImGui.setCursorScreenPos(snapX, hudY);
        float snapW = 10f + ImGui.calcTextSize("Snap").x + 10f;
        boolean snapClicked = ChromeButton.invisible("##generatorSnap", snapW, HUD_H);
        toolChip(drawList, "Snap", snapX, hudY, snapW, ImGui.isItemHovered(), snapOn);
        if(snapClicked) snapOn = !snapOn;
        boolean kondoPressed = ImGui.isMouseClicked(0) && ImGui.isMouseHoveringRect(arrangeX, hudY, arrangeX+arrW, hudY+HUD_H);
        if (kondoClicked || kondoPressed) arrange();
        if(resetClicked) {
            viewport.zoom = 1f;
            viewport.zoomTarget = 1f;
            centred = false;
        }
        if (noteNode == null && hovered && pending == null && !boxing && dragged == null) {
            Node tip = pickInfo(worldX, worldY);
            if (tip != null) {
                ImGui.beginTooltip();
                ImGui.pushTextWrapPos(320f);
                ImGui.textUnformatted(tip.note != null && !tip.note.isBlank() ? tip.note : "Click to add a note");
                ImGui.popTextWrapPos();
                ImGui.endTooltip();
            }
        }
        if(hovered && pending == null && !boxing && dragged == null) {
            if (pick(worldX, worldY) == null && pickLink(worldX, worldY) != null){
                ImGui.beginTooltip();
                ImGui.textUnformatted("Right-click for options - click, then Delete");
                ImGui.endTooltip();
            } else if (pickDotBody(worldX, worldY) != null && pickPin(worldX, worldY) == null) {
                ImGui.beginTooltip();
                ImGui.textUnformatted("Drag the center to connect - drag the edge to move");
                ImGui.endTooltip();
            }
        }
        if (noteNode != null) noteBox(originX, originY);

        if (!selection.isEmpty() && inspector.render(canvasX, canvasY, cw, ch, selection)) dirty = true;

        palette.hidden = graph::hasOutput;
        NodeType picked = palette.render();
        if(picked != null) place(picked);
        if (!palette.isOpen()) dropPin = null;

        if(dirty && !ImGui.isMouseDown(0) && pending == null && dragged == null && paramNode == null && !boxing) {
            history.commit();
            dirty = false;
        }
    }

    private Node pickInfo(float worldX, float worldY) {
        return topmost(node -> NodeLayout.overInfo(node, worldX, worldY));
    }

    // nodes later in the list draw on top, so walk backwards
    // every pick method goes through here
    // for (Node n : graph.nodes()) if (NodeLayout.contains(n, wx, wy)) return n;
    // return null;
    private Node topmost(Predicate<Node> test) {
        var nodes = graph.nodes();
        for (int nodeIndex=nodes.size() - 1; nodeIndex >= 0; nodeIndex--){
            if (test.test(nodes.get(nodeIndex))) return nodes.get(nodeIndex);
        }
        return null;
    }

    private void noteBox(float originX, float originY) {
        if (!graph.nodes().contains(noteNode)) {
            noteNode = null;
            return;
        }
        imgui.ImVec2 disp = ImGui.getIO().getDisplaySize();
        float popupX = Math.max(8f, Math.min(originX + (noteNode.nodeX+NodeLayout.width(noteNode) + 8f) * viewport.zoom, disp.x - 380f));
        float popupY = Math.max(8f, Math.min(originY + noteNode.nodeY * viewport.zoom, disp.y - 230f));
        ImGui.setNextWindowPos(popupX, popupY);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize
                | ImGuiWindowFlags.NoSavedSettings | ImGuiWindowFlags.AlwaysAutoResize;
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 8f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 1f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 10f, 8f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 5f);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, CosmosColors.panel(0.98f));
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.dullBlueSteel(0.8f));
        ImGui.pushStyleColor(ImGuiCol.FrameBg, CosmosColors.bg(0.7f));
        if (ImGui.begin("##generatorNote", flags)){
            ImGui.textDisabled("Note");
            if (noteFresh) ImGui.setKeyboardFocusHere();
            if (ImGui.inputTextMultiline("##generatorNoteText", noteBuf, 340f, 150f)) {
                String text = noteBuf.get();
                noteNode.note = text.isBlank() ? null : text;
                dirty=true;
            }
            boolean inside = ImGui.isWindowHovered(ImGuiHoveredFlags.RootAndChildWindows);
            if (!noteFresh && !inside && (ImGui.isMouseClicked(0) || ImGui.isMouseClicked(1))) noteNode = null;
        }
        ImGui.end();
        ImGui.popStyleColor(3);
        ImGui.popStyleVar(4);
        noteFresh=false;
    }

    private void pressNode(Node hit, boolean additive) {
        boolean inside = selection.contains(hit);
        // System.out.println("pressNode inside=" + inside);
        if (additive) {
            if (inside) selection.remove(hit);
            else selection.add(hit);
            dragged = inside ? null : hit;
        } else {
            if (!inside){
                selection.clear();
                selection.add(hit);
            } else if(selection.size() > 1) collapse = hit;
            dragged=hit;
        }
        if (dragged != null) graph.raise(hit);
    }

    private void pressParam(Node hit, int index) {
        selection.clear();
        selection.add(hit);
        graph.raise(hit);
        ParamSpec spec = hit.type.params.get(index);
        if (spec.kind == ParamSpec.Kind.ENUM) {
            float[] paramValues = hit.values[index];
            paramValues[0] = (Math.round(paramValues[0]) + 1) % spec.options.size();
            dirty = true;
        }else if (spec.kind == ParamSpec.Kind.FLOAT || spec.kind == ParamSpec.Kind.INT || spec.kind == ParamSpec.Kind.SEED) {
            paramNode = hit;
            paramIndex = index;
            paramAcc = 0f;
        }
    }

    private void editParam(float deltaX) {
        ParamSpec spec = paramNode.type.params.get(paramIndex);
        float[] paramValues = paramNode.values[paramIndex];
        float nextValue;
        if (spec.kind == ParamSpec.Kind.FLOAT) {
            nextValue = paramValues[0] + deltaX*(spec.max - spec.min) / 160f;
        } else {
            paramAcc += deltaX / 6f;
            int whole = (int) paramAcc;
            paramAcc -= whole;
            nextValue = Math.round(paramValues[0]) + whole;
        }
        paramValues[0] = Math.max(spec.min, Math.min(spec.max, nextValue));
    }

    private void finishBox(float canvasX, float canvasY, float mouseX, float mouseY) {
        boxing = false;
        float wl = (Math.min(boxX, mouseX) - canvasX - viewport.panX) / viewport.zoom;
        float wt = (Math.min(boxY, mouseY) - canvasY - viewport.panY) / viewport.zoom;
        float wr = (Math.max(boxX, mouseX) - canvasX - viewport.panX) / viewport.zoom;
        float wb = (Math.max(boxY, mouseY) - canvasY - viewport.panY) / viewport.zoom;
        for (Node node : graph.nodes()){
            if (NodeLayout.overlaps(node, wl, wt, wr, wb) && !selection.contains(node)) selection.add(node);
        }
    }

    private void boxRect(ImDrawList drawList, float mouseX, float mouseY) {
        float left = Math.min(boxX, mouseX);
        float top = Math.min(boxY, mouseY);
        float right = Math.max(boxX, mouseX);
        float bottom = Math.max(boxY, mouseY);
        drawList.addRectFilled(left, top, right, bottom, CosmosColors.dullBlueSteel(0.14f), 0f);
        drawList.addRect(left, top, right, bottom, CosmosColors.dullBlueSteel(0.85f), 0f, 0, 1f);
    }

    private void keys(boolean hovered, float worldX, float worldY) {
        if (!hovered || palette.isOpen() || ImGui.getIO().getWantTextInput()) return;
        // no shortcuts mid gesture, they would change the graph under the thing being dragged
        if(pending != null || dragged != null || paramNode != null || boxing) return;


        boolean ctrl = ImGui.getIO().getKeyCtrl();
        boolean shift = ImGui.getIO().getKeyShift();
        //System.out.println("shift " + shift);
        if (ImGui.isKeyPressed(ImGuiKey.Delete)){
            if (pickedLink != null) {
                graph.disconnect(pickedLink);
                pickedLink = null;
                dirty = true;
            }else if(selection.isEmpty() && pickedSection != null) {
                graph.removeSection(pickedSection);
                pickedSection = null;
                dirty = true;
            } else deleteSelected();
        }
        if (ImGui.isKeyPressed(ImGuiKey.Escape)) { selection.clear(); pickedLink = null; }
        if (!ctrl){
            if(ImGui.isKeyPressed(ImGuiKey.B, false) && !selection.isEmpty()) {
                if (shift) graph.unsection(selection);
                else if (!sameAsSection(selection)) pickedSection = graph.addSection("Section " + (graph.sections().size() + 1), graph.sections().size(), new ArrayList<>(selection));
                dirty = true;
            }
            if (!shift && ImGui.isKeyPressed(ImGuiKey.L, false)) arrange();
            if (shift && ImGui.isKeyPressed(ImGuiKey.A)) openPalette(null, ImGui.getMousePosX(), ImGui.getMousePosY(), worldX, worldY);
            return;
        }
        if (ImGui.isKeyPressed(ImGuiKey.C)) {
            if (!selection.isEmpty()) clip = GraphSnapshot.of(graph, new ArrayList<>(selection));
        } else if(ImGui.isKeyPressed(ImGuiKey.X)){
            if (!selection.isEmpty()) {
                clip = GraphSnapshot.of(graph, new ArrayList<>(selection));
                deleteSelected();
            }
        } else if(ImGui.isKeyPressed(ImGuiKey.A)) {
            selection.clear();
            selection.addAll(graph.nodes());
            pickedLink = null;
        } else if (ImGui.isKeyPressed(ImGuiKey.V)){
            paste(worldX, worldY);
        } else if (ImGui.isKeyPressed(68)) {
            duplicate();
        } else if(ImGui.isKeyPressed(ImGuiKey.Z) && !shift) {
            stepHistory(false);
        } else if(ImGui.isKeyPressed(ImGuiKey.Y) || ImGui.isKeyPressed(ImGuiKey.Z) && shift) {
            stepHistory(true);
        }
    }

    private void bridge(Node dot){
        Link incomingLink = graph.linkInto(dot, 0);
        if(incomingLink == null || selection.contains(incomingLink.from)) return;
        for(Link out : new ArrayList<>(graph.links())) {
            if (out.from != dot || selection.contains(out.to)) continue;
            graph.connect(incomingLink.from, incomingLink.fromPin, out.to, out.toPin);
        }
    }


    private void addDot(Link link, float worldX, float worldY){
        PinType type = link.from.type.outputs.get(link.fromPin).type;
        NodeType kind = NodeTypes.dot(type);
        Node from = link.from;
        Node to = link.to;
        int fromPin = link.fromPin;
        int toPin = link.toPin;
        Node dot = graph.add(kind, worldX - NodeLayout.DOT_SIZE * 0.5f, worldY - NodeLayout.DOT_SIZE * 0.5f);
        graph.disconnect(link);
        graph.connect(from, fromPin, dot, 0);
        graph.connect(dot, 0, to, toPin);
        for (Section section : graph.sections()) {
            if(section.members.contains(from) && section.members.contains(to)) section.members.add(dot);
        }
        selection.clear();
        selection.add(dot);
        dirty = true;
    }

    private void buildDotDirs() {
        dotDirs.clear();
        Map<Node, Link> into = new HashMap<>();
        //System.out.println("buildDotDirs " + into);
        Map<Node, Link> outOf = new HashMap<>();
        for (Link link : graph.links()) {
            if(NodeLayout.isDot(link.to)) into.put(link.to, link);
            if (NodeLayout.isDot(link.from)) outOf.putIfAbsent(link.from, link);
        }
        for(Node node : graph.nodes()){
            if (!NodeLayout.isDot(node)) continue;
            float centerX = NodeLayout.pinWorldX(node, true);
            float centerY = NodeLayout.pinWorldY(node, 0, true);
            Link incomingLink = into.get(node);
            Link out = outOf.get(node);
            float sourceX = incomingLink == null ? centerX : NodeLayout.pinWorldX(incomingLink.from, true);
            float sourceY = incomingLink == null ? centerY : NodeLayout.pinWorldY(incomingLink.from, incomingLink.fromPin, true);
            float targetX = out == null ? centerX : NodeLayout.pinWorldX(out.to, false);
            float targetY = out == null ? centerY : NodeLayout.pinWorldY(out.to, out.toPin, false);
            float spanX = targetX-sourceX;
            float spanY = targetY - sourceY;
            float len = (float) Math.hypot(spanX, spanY);
            dotDirs.put(node, len < 0.001f ? new float[] { 1f, 0f } : new float[] { spanX / len, spanY / len });
        }
    }

    private float[] dirOf(Node node){
        float[] dir = dotDirs.get(node);
        return dir == null ? NO_DIR : dir;
    }

    private static final String[] MENU_ROWS = { "Delete", "Dot" };
    private static final float MENU_W = 84f;
    private static final float MENU_ROW = 24f;

    private int menuRow(float mouseX, float mouseY){
        if (mouseX < menuX || mouseX > menuX + MENU_W) return -1;
        int row = (int) Math.floor((mouseY - menuY - 4f) / MENU_ROW);
        return row >= 0 && row < MENU_ROWS.length && mouseY >= menuY + 4f ? row : -1;
    }


    private void drawMenu(ImDrawList drawList, float mouseX, float mouseY) {
        if (ImGui.isKeyPressed(ImGuiKey.Escape)) {
            menuLink = null;
            return;
        }
        float menuHt = MENU_ROWS.length * MENU_ROW + 8f;
        drawList.addRectFilled(menuX, menuY, menuX + MENU_W, menuY + menuHt, CosmosColors.panel(0.98f), 6f);
        drawList.addRect(menuX, menuY, menuX + MENU_W, menuY + menuHt, CosmosColors.dullBlueSteel(0.8f), 6f, 0, 1f);
        int hover = menuRow(mouseX, mouseY);
        for (int entryIndex = 0; entryIndex < MENU_ROWS.length; entryIndex++){
            float top = menuY + 4f + entryIndex * MENU_ROW;
            // System.out.println("top: " + top);
            if (entryIndex == hover) drawList.addRectFilled(menuX + 4f, top, menuX + MENU_W - 4f, top + MENU_ROW, CosmosColors.dullBlueSteel(0.35f), 4f);
            drawList.addText(menuX + 12f, top + (MENU_ROW - ImGui.getFontSize()) * 0.5f, CosmosColors.text(entryIndex == hover ? 1f : 0.85f), MENU_ROWS[entryIndex]);
        }
    }

    private void beginDrag(){
        dragOrigin = new HashMap<>();
        for(Node node : selection) dragOrigin.put(node, new float[] { node.nodeX, node.nodeY });
        dragAccX = 0f;
        dragAccY = 0f;
    }

    private void deleteSelected() {
        if (selection.isEmpty()) return;
        for (Node node : selection) {
            if (NodeLayout.isDot(node)) bridge(node);
            graph.remove(node);
        }
        selection.clear();
        dirty = true;
    }

    private void duplicate(){
        if (selection.isEmpty()) return;
        GraphSnapshot now = GraphSnapshot.of(graph, new ArrayList<>(selection));
        adopt(now.paste(graph, DUPLICATE_OFFSET, DUPLICATE_OFFSET));
    }

    private void paste(float worldX, float worldY){
        if (clip == null || clip.isEmpty()) return;
        adopt(clip.paste(graph, worldX - clip.left(), worldY - clip.top()));
    }

    private void adopt(List<Node> made){
        selection.clear();
        selection.addAll(made);
        dirty = true;
    }

    private void stepHistory(boolean redo) {
        if (dirty) {
            history.commit();
            dirty = false;
        }
        // undo rebuilds the nodes, so the selection is kept by id and looked up agian after
        List<Integer> ids = new ArrayList<>();
        for (Node node : selection) ids.add(node.nodeId);
        if(!(redo ? history.redo() : history.undo())) return;
        selection.clear();
        for (int nodeId : ids){
            Node node = graph.find(nodeId);
            if (node != null) selection.add(node);
        }
    }


    private void openPalette(PinRef from, float mouseX, float mouseY, float worldX, float worldY) {
        dropPin = from;
        addX = worldX;
        addY = worldY;
        palette.openAt(mouseX, mouseY);
    }

    private void place(NodeType type) {
        float placeX = addX;
        float placeY = addY;
        // System.out.println("placeY: " + placeY);
        if (dropPin != null){
            if (NodeLayout.isDot(type)){
                placeX -= NodeLayout.DOT_SIZE * 0.5f;
                placeY -= NodeLayout.DOT_SIZE * 0.5f;
            } else {
                placeY -= NodeLayout.pinY(0);
                if (!dropPin.output) placeX -= NodeLayout.WIDTH;
            }
        }
        if(ImGui.getIO().getKeyCtrl()) {
            if (snapOn) {
                placeX = Math.round(placeX / SNAP) * SNAP;
                placeY = Math.round(placeY / SNAP) * SNAP;
            }
        }
        if (graph.hasOutput(type)){
            dropPin = null;
            return;
        }
        Node node = graph.add(type, placeX, placeY);
        if (dropPin != null) autoLink(node);
        dropPin = null;
        selection.clear();
        selection.add(node);
        dirty = true;
    }

    private void autoLink(Node node){
        if (dropPin.output){
            for(int pinIndex = 0; pinIndex < node.type.inputs.size(); pinIndex++) {
                if (graph.connect(dropPin.node, dropPin.index, node, pinIndex) != null) return;
            }
        } else {
            for (int pinIndex = 0; pinIndex < node.type.outputs.size(); pinIndex++) {
                if (graph.connect(node, pinIndex, dropPin.node, dropPin.index) != null) return;
            }
        }
    }

    private void beginLink(PinRef pin) {
        if (!pin.output) {
            Link existing = graph.linkInto(pin.node, pin.index);
            if (existing != null) {
                graph.disconnect(existing);
                dirty = true;
                pending = new PinRef(existing.from, existing.fromPin, true);
                return;
            }
        }
        pending = pin;
    }

    private PinRef fit(PinRef target) {
        if (target != null && NodeLayout.isDot(target.node) && target.output == pending.output) return new PinRef(target.node, 0, !target.output);
        return target;
    }

    private boolean canFinish(PinRef target){
        target = fit(target);
        if(target.output == pending.output) return false;
        PinRef out = pending.output ? pending : target;
        PinRef inputRef = pending.output ? target : pending;
        return graph.canConnect(out.node, out.index, inputRef.node, inputRef.index);
    }

    private void finishLink(PinRef target, boolean over, float mouseX, float mouseY, float worldX, float worldY) {
        if (target != null) {
            target = fit(target);
            if(canFinish(target)) {
                PinRef out = pending.output ? pending : target;
                PinRef inputRef = pending.output ? target : pending;
                graph.connect(out.node, out.index, inputRef.node, inputRef.index);
                dirty = true;
            }
        }else if(over && pick(worldX, worldY) == null) {
            PinRef from = pending;
            pending = null;
            openPalette(from, mouseX, mouseY, worldX, worldY);
        }
        pending = null;
    }

    private void pendingLink(ImDrawList drawList, float originX, float originY, float mouseX, float mouseY) {
        float pinX = originX + NodeLayout.pinWorldX(pending.node, pending.output) * viewport.zoom;
        float pinY = originY + NodeLayout.pinWorldY(pending.node, pending.index, pending.output) * viewport.zoom;
        // System.out.println("pinY: " + pinY);
        var pins = pending.output ? pending.node.type.outputs : pending.node.type.inputs;
        int color = NodeView.pinColor(pins.get(pending.index).type);
        float[] aim = NO_DIR;
        if (NodeLayout.isDot(pending.node)){
            float awayX = pending.output ? mouseX - pinX : pinX - mouseX;
            float awayY = pending.output ? mouseY - pinY : pinY - mouseY;
            float len = (float) Math.hypot(awayX, awayY);
            aim = len < 0.001f ? new float[] { 1f, 0f } : new float[] { awayX / len, awayY / len };
        }
        if (pending.output) LinkView.draw(drawList, pinX, pinY, mouseX, mouseY, color, viewport.zoom, aim[0], aim[1], 0f, 0f);
        else LinkView.draw(drawList, mouseX, mouseY, pinX, pinY, color, viewport.zoom, 0f, 0f, aim[0], aim[1]);
    }

    private Node pickDotBody(float worldX, float worldY) {
        return topmost(node -> NodeLayout.isDot(node) && NodeLayout.contains(node, worldX, worldY));
    }

    private PinRef pickPin(float worldX, float worldY) {
        float grab = 9f / viewport.zoom;
        var nodes = graph.nodes();
        for (int nodeIndex = nodes.size() - 1; nodeIndex >= 0; nodeIndex--) {
            Node node = nodes.get(nodeIndex);
            if (NodeLayout.isDot(node)) {
                float reach = pending != null ? grab : 4f / viewport.zoom;
                if (near(worldX, worldY, NodeLayout.pinWorldX(node, true), NodeLayout.pinWorldY(node, 0, true), reach)) return new PinRef(node, 0, true);
                continue;
            }
            for (int pinIndex = 0; pinIndex < node.type.inputs.size(); pinIndex++) {
                if(near(worldX, worldY, NodeLayout.pinWorldX(node, false), NodeLayout.pinWorldY(node, pinIndex, false), grab)) return new PinRef(node, pinIndex, false);
            }
            for (int pinIndex = 0; pinIndex < node.type.outputs.size(); pinIndex++) {
                if (near(worldX, worldY, NodeLayout.pinWorldX(node, true), NodeLayout.pinWorldY(node, pinIndex, true), grab)) return new PinRef(node, pinIndex, true);
            }
        }
        return null;
    }

    private Link pickLink(float worldX, float worldY){
        float tolerance = 7f / viewport.zoom;
        // if (tolerance > 0) System.out.println("pickLink got tolerance");
        List<Link> links = graph.links();
        for (int linkIndex = links.size() - 1; linkIndex >= 0; linkIndex--) {
            Link link = links.get(linkIndex);
            float fromX = NodeLayout.pinWorldX(link.from, true);
            float fromY = NodeLayout.pinWorldY(link.from, link.fromPin, true);
            float toX = NodeLayout.pinWorldX(link.to, false);
            float toY = NodeLayout.pinWorldY(link.to, link.toPin, false);
            float[] fromDir = dirOf(link.from);
            float[] toDir = dirOf(link.to);
            if (LinkView.distance(fromX, fromY, toX, toY, worldX, worldY, fromDir[0], fromDir[1], toDir[0], toDir[1]) <= tolerance) return link;
        }
        return null;
    }

    private boolean near(float firstX, float firstY, float secondX, float secondY, float range){
        float gapX = firstX - secondX;
        float gapY = firstY - secondY;
        return gapX*gapX + gapY * gapY <= range*range;
    }

    private Node pick(float worldX, float worldY) {
        return topmost(node -> NodeLayout.contains(node, worldX, worldY));
    }

    private void grid(ImDrawList drawList, float gridX, float gridY, float gridWidth, float gridHeight) {
        float step = CELL * viewport.zoom;
        int minor=CosmosColors.text(0.045f);
        int major = CosmosColors.text(0.10f);
        int origin = CosmosColors.dullBlueSteel(0.38f);

        int firstCol = (int) Math.floor(-viewport.panX / step);
        int lastCol = (int) Math.ceil((gridWidth - viewport.panX) / step);
        for (int colLine = firstCol; colLine <= lastCol; colLine++) {
            float lineX = Math.round(gridX + viewport.panX + colLine * step) + 0.5f;
            drawList.addLine(lineX, gridY, lineX, gridY + gridHeight, lineColor(colLine, minor, major, origin), 1f);
        }

        int firstRow = (int) Math.floor(-viewport.panY / step);
        int lastRow = (int) Math.ceil((gridHeight - viewport.panY) / step);
        for (int rowLine = firstRow; rowLine <= lastRow; rowLine++) {
            float lineY = Math.round(gridY + viewport.panY + rowLine * step) + 0.5f;
            //System.out.printf("grid lineY %s%n", lineY);
            drawList.addLine(gridX, lineY, gridX+gridWidth, lineY, lineColor(rowLine, minor, major, origin), 1f);
        }
    }

    private int lineColor(int index, int minor, int major, int origin) {
        if (index == 0) return origin;
        return Math.floorMod(index, 4) == 0 ? major : minor;
    }

    private void toolChip(ImDrawList drawList, String text, float chipX, float chipY, float chipW, boolean over, boolean chipOn) {
        drawList.addRectFilled(chipX, chipY, chipX + chipW, chipY + HUD_H, chipOn ? CosmosColors.dullBlueSteel(0.35f) : CosmosColors.bg(over ? 0.90f : 0.70f), 5f);
        drawList.addRect(chipX, chipY, chipX + chipW, chipY + HUD_H, chipOn ? CosmosColors.dullBlueSteel(0.95f) : CosmosColors.accent(0.60f), 5f, 0, 1f);
        int tint = over || chipOn ? CosmosColors.text(1f) : CosmosColors.secondary(1f);
        drawList.addText(chipX + 10f, chipY + (HUD_H - ImGui.getFontSize()) * 0.5f, tint, text);
    }

    private static int dim(int color, float alpha) {
        return (color & 0x00FFFFFF) | (Math.round(((color >>> 24) & 255) * alpha) << 24);
    }

    private int wireTone(Node node, boolean source) {
        Node underMouse = node;
        // dots are only reroute points, follow them to a real node (16 hops is plenty, wich also stops loops)
        for (int hops = 0; hops < 16 && NodeLayout.isDot(underMouse); hops++){
            Node nextNode = null;
            if (source) {
                Link incomingLink = graph.linkInto(underMouse, 0);
                if (incomingLink != null) nextNode = incomingLink.from;
            } else{
                for (Link link : graph.links()) if (link.from == underMouse) { nextNode = link.to; break; }
            }
            if (nextNode == null) return NodeView.pinColor(underMouse.type.outputs.get(0).type);
            underMouse = nextNode;
        }
        if (NodeLayout.isDot(underMouse)) return NodeView.pinColor(underMouse.type.outputs.get(0).type);
        return NodePickerPopup.nodeColor(underMouse.type, 1f);
    }

    private void arrange(){
        AutoArrange.run(graph, viewW / Math.max(1f, viewH));
        selection.retainAll(graph.nodes());
        pickedLink = null;
        menuLink = null;
        centred=false;
        dirty = true;
    }

    private void hud(ImDrawList drawList, String label, float chipX, float chipY, float chipW, boolean over) {
        drawList.addRectFilled(chipX, chipY, chipX+chipW, chipY + HUD_H, CosmosColors.bg(over ? 0.90f : 0.70f), 5f);
        drawList.addRect(chipX, chipY, chipX + chipW, chipY + HUD_H, CosmosColors.accent(0.60f), 5f, 0, 1f);

        int tint = over ? CosmosColors.text(1f) : CosmosColors.secondary(1f);
        // if (tint > 0) System.out.println("hud got tint");
        int tex = CosmosTextureLoader.getIcon("reset");
        if (tex != -1) {
            float[] uv = CosmosTextureLoader.uv("reset");
            float iconY = chipY + (HUD_H-HUD_ICON) * 0.5f;
            drawList.addImage(tex, chipX + 8f, iconY, chipX + 8f + HUD_ICON, iconY + HUD_ICON, uv[0], uv[1], uv[2], uv[3], tint);
        }
        drawList.addText(chipX + 8f + HUD_ICON + 6f, chipY + (HUD_H - ImGui.getFontSize()) * 0.5f, tint, label);
    }

    // where the graph is looking: zoom, pan, and the eased wheel zoom that glides towards zoomTarget
    static final class CanvasViewport {
        static final float MIN_ZOOM = 0.1875f;
        static final float MAX_ZOOM = 3f;
        static final float ZOOM_STEP = 1.07f;

        float zoom = 1f;
        float zoomTarget = 1f;
        float panX;
        float panY;
        private float anchorScreenX;
        private float anchorScreenY;
        private long lastEaseNanos;

        void wheel(float wheel, float cursorX, float cursorY) {
            if (wheel == 0f) return;
            float notch = Math.signum(wheel) * Math.min(Math.abs(wheel), 1f);
            zoomTarget = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoomTarget * (float) Math.pow(ZOOM_STEP, notch)));
            anchorScreenX = cursorX;
            anchorScreenY = cursorY;
        }

        void ease() {
            long now = System.nanoTime();
            // capped so a lag spike dosnt fling the zoom across the whole graph
            float dt = Math.min(0.1f, (now - lastEaseNanos) / 1.0e9f);
            lastEaseNanos = now;
            if (zoomTarget == zoom) return;
            float easedZoom = Math.abs(zoomTarget - zoom) < 0.001f ? zoomTarget : zoom + (zoomTarget - zoom) * BlendMath.glideFraction(14f, dt);
            float zoomRatio = easedZoom / zoom;
            panX = anchorScreenX - (anchorScreenX - panX) * zoomRatio;
            panY = anchorScreenY - (anchorScreenY - panY) * zoomRatio;
            zoom = easedZoom;
        }
    }
}
