package net.cosmos.editor.core.client.generator.canvas;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.cosmos.editor.core.generator.graph.Graph;
import net.cosmos.editor.core.generator.graph.Link;
import net.cosmos.editor.core.generator.graph.Node;
import net.cosmos.editor.core.generator.graph.Section;

public final class AutoArrange {
    private static final float UNIT = 8f;
    public static final float GAP_X = 3f * UNIT;
    public static final float GAP_Y = 2f * UNIT;
    //private static final float GRID = 16f;
    private static final float GRID = 8f;

    //public static final int MAX_STACK = 6;
    public static final int MAX_STACK = 5;

    private static final List<String> ORDER = List.of("World", "Terrain", "Features", "Palette", "Water Colors", "Ice Colors", "Land Colors", "Albedo", "Normal", "Night", "Output", "Flow");

    private static int rank(String name) { return ORDER.indexOf(name); }

    private AutoArrange() {}

    private static float snap(float coordinate) { return Math.round(coordinate / GRID) * GRID; }

    private static class Block {
        final List<Node> nodes = new ArrayList<>();
        Map<Node, float[]> rel=new HashMap<>();
        boolean boxed;
        int rank = -1;
        float boxWidth;
        float boxHeight;
        int layer;
        float cy;
        float order;
    }

    public static void run(Graph graph) { run(graph, 1.7f); }

    // reroute dots die befor layout, whatever fed the dot gets wired straight to what it fed
    private static void removeDots(Graph graph) {
        for(Node dotNode : new ArrayList<>(graph.nodes())) {
            if (!NodeLayout.isDot(dotNode)) continue;
            Link wireIn = graph.linkInto(dotNode, 0);
            List<Link> outgoingLinks = new ArrayList<>();
            for(Link link : graph.links()) if (link.from == dotNode) outgoingLinks.add(link);
            // dot with outputs but no input stays, there is nothing to wire through
            if (wireIn == null && !outgoingLinks.isEmpty()) continue;
            if(wireIn != null) for (Link outgoingLink : outgoingLinks) graph.connect(wireIn.from, wireIn.fromPin, outgoingLink.to, outgoingLink.toPin);
            graph.remove(dotNode);
            //System.out.println("dot gone " + dotNode.nodeId);
        }
    }

    public static void run(Graph graph, float aspect) {
        removeDots(graph);
        List<Node> nodes = graph.nodes();
        if (nodes.isEmpty()) return;
        float left = Float.MAX_VALUE;
        float top=Float.MAX_VALUE;
        for (Node gn : nodes) {
            left = Math.min(left, gn.nodeX);
            top = Math.min(top, gn.nodeY);
        }

        left=snap(left);
        top = snap(top);
        //System.out.println("origin " + left + " " + top);

        Map<Node, Block> blockOfNode = new HashMap<>();
        List<Block> chonks = new ArrayList<>();
        for (Section section : graph.sections()) {
            Block chonk = new Block();
            for(Node gn : section.members) {
                if (!nodes.contains(gn) || blockOfNode.containsKey(gn)) continue;
                chonk.nodes.add(gn);
                blockOfNode.put(gn, chonk);
            }
            if(chonk.nodes.isEmpty()) continue;
            chonk.boxed = true;
            // todo: rank only blocks backwards links, columns inside a layer could use it too
            chonk.rank = rank(section.name);
            chonks.add(chonk);
        }
        List<Node> byId = new ArrayList<>(nodes);
        byId.sort(Comparator.comparingInt((Node gn) -> gn.nodeId));
        for (Node gn : byId) {
            if (blockOfNode.containsKey(gn)) continue;
            Block chonk = new Block();
            chonk.nodes.add(gn);
            blockOfNode.put(gn, chonk);
            chonks.add(chonk);
        }
        for(Block chonk : chonks) inner(chonk, graph);
        //for (Block b : chonks) System.out.println(b.boxed + " " + b.nodes.size() + " " + b.boxWidth + "x" + b.boxHeight);

        Map<Block, Set<Block>> downstream = new LinkedHashMap<>();
        Map<Block, Set<Block>> upstream = new LinkedHashMap<>();
        for (Block chonk : chonks) {
            downstream.put(chonk, new LinkedHashSet<>());
            upstream.put(chonk, new LinkedHashSet<>());
        }
        // links inside one block do not count, only links between two different blocks make a column order
        for(Link link : graph.links()) {
            Block fromBlock = blockOfNode.get(link.from);
            Block toBlock = blockOfNode.get(link.to);
            if (fromBlock == null || toBlock == null || fromBlock == toBlock) continue;
            downstream.get(fromBlock).add(toBlock);
            upstream.get(toBlock).add(fromBlock);
        }
        Map<Block, Set<Block>> layerPrev = new LinkedHashMap<>();
        for(Block chonk : chonks) {
            Set<Block> okEarlier = new LinkedHashSet<>();
            for(Block earlierBlock : upstream.get(chonk)) if (!(earlierBlock.rank >= 0 && chonk.rank >= 0 && earlierBlock.rank > chonk.rank)) okEarlier.add(earlierBlock);
            layerPrev.put(chonk, okEarlier);
        }
        Map<Block, Integer> seenLayer = new HashMap<>();
        for (Block chonk : chonks) layer(chonk, layerPrev, seenLayer);

        for (Block chonk : chonks) {
            if (chonk.boxed || !upstream.get(chonk).isEmpty() || downstream.get(chonk).isEmpty()) continue;
            int earliestLaterLayer = Integer.MAX_VALUE;
            for(Block laterBlock : downstream.get(chonk)) earliestLaterLayer = Math.min(earliestLaterLayer, laterBlock.layer);
            chonk.layer = Math.max(0, earliestLaterLayer - 1);
        }

        int columns = 0;
        for (Block chonk : chonks) columns = Math.max(columns, chonk.layer + 1);
        //System.out.println("layers " + columns);
        List<List<Block>> cols = new ArrayList<>();
        for(int columnIndex = 0; columnIndex < columns; columnIndex++) cols.add(new ArrayList<>());
        chonks.sort(Comparator.comparingInt((Block chonk) -> minId(chonk)));
        int blockSequence = 0;
        for(Block chonk : chonks) {
            cols.get(chonk.layer).add(chonk);
            chonk.cy = blockSequence++ * 100f;
        }

        //for (int pass = 0; pass < 3; pass++) {
        for (int pass = 0; pass < 10; pass++) {
            boolean forward = pass % 2 == 0;
            for(int columnStep = 0; columnStep < columns; columnStep++) {
                int columnIndex = forward ? columnStep : columns - 1 - columnStep;
                stack(cols.get(columnIndex), forward ? upstream : downstream);
            }
        }

        Map<Node, float[]> finalSpots = new LinkedHashMap<>();
        // first try with one row, the real aspect ratio fit happens after
        layout(cols, columns, MAX_STACK, 1, finalSpots, upstream);
        //float[] size = layout(cols, columns, MAX_STACK, 1, finalSpots, upstream);
        //for (int bands = 2; bands <= 4; bands++) { if (size[0] / size[1] <= aspect) break; finalSpots.clear(); size = layout(cols, columns, MAX_STACK, bands, finalSpots, upstream); }
        //System.out.println("layout " + size[0] + " x " + size[1] + " aspect " + aspect);

        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX=-Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for(Node gn : nodes) {
            float[] spot = finalSpots.get(gn);
            if(spot == null) continue;
            minX = Math.min(minX, spot[0]);
            minY = Math.min(minY, spot[1]);
            maxX = Math.max(maxX, spot[0] + NodeLayout.width(gn));
            maxY=Math.max(maxY, spot[1] + NodeLayout.height(gn));
        }
        //System.out.println("bounds " + minX + " " + minY + " " + maxX + " " + maxY);
        float centerX = (minX + maxX) * 0.5f;
        float centerY = (minY + maxY) * 0.5f;
        for(Node gn : nodes) {
            float[] spot = finalSpots.get(gn);
            if (spot == null) continue;
            gn.nodeX = snap(spot[0] - centerX);
            gn.nodeY = snap(spot[1] - centerY);
        }
    }


    private static float[] layout(List<List<Block>> cols, int columns, int maxStackSize, int bandCount, Map<Node, float[]> posOut, Map<Block, Set<Block>> incomingBlocks) {
        // columns get cut into chunks (stacks) first, then chunks of columns are packed into bands, aspect ratio decides how many bands
        List<List<List<Block>>> chunkCols=new ArrayList<>();
        List<Float> columnWidths = new ArrayList<>();
        List<Float> columnHeights=new ArrayList<>();
        for (int columnIndex = 0; columnIndex < columns; columnIndex++) {
            List<Block> column = cols.get(columnIndex);
            List<List<Block>> chunks = new ArrayList<>();
            if (!column.isEmpty()) {
                int chunkCount = (int) Math.min(Integer.MAX_VALUE, ((long) column.size() + maxStackSize - 1) / maxStackSize);
                float colTotalH = 0f;
                for (Block stackedChonk : column) colTotalH += stackedChonk.boxHeight+GAP_Y;
                float chunkGoal = colTotalH / chunkCount;
                List<Block> curChunk=new ArrayList<>();
                float hSoFar = 0f;
                for (Block stackedChonk : column) {
                    if (!curChunk.isEmpty() && (curChunk.size() >= maxStackSize || (hSoFar+stackedChonk.boxHeight * 0.5f > chunkGoal && chunks.size() < chunkCount - 1))) {
                        chunks.add(curChunk);
                        curChunk = new ArrayList<>();
                        hSoFar=0f;
                    }
                    curChunk.add(stackedChonk);
                    hSoFar += stackedChonk.boxHeight + GAP_Y;
                }
                if(!curChunk.isEmpty()) chunks.add(curChunk);
            }
            float columnWidth = 0f;
            float columnHt = 0f;
            for (List<Block> chunk : chunks) {
                float widestBlockWidth = 0f;
                for (Block chunkBlock : chunk) widestBlockWidth = Math.max(widestBlockWidth, chunkBlock.boxWidth);
                columnWidth += widestBlockWidth + GAP_X;
                columnHt=Math.max(columnHt, height(chunk));
            }
            chunkCols.add(chunks);
            columnWidths.add(Math.max(0f, columnWidth));
            columnHeights.add(columnHt);
        }
        float totalColumnWidth = 0f;
        for(float eachColumnWidth : columnWidths) totalColumnWidth += eachColumnWidth;
        //System.out.println("total width " + totalColumnWidth + " bands " + bandCount);

        List<List<Integer>> bands = new ArrayList<>();
        List<Integer> curBand = new ArrayList<>();
        float bandWidthSoFar = 0f;
        float targetBandWidth = totalColumnWidth / bandCount;
        for (int columnIndex = 0; columnIndex < columns; columnIndex++) {
            if (!curBand.isEmpty() && bands.size() < bandCount - 1 && bandWidthSoFar + columnWidths.get(columnIndex)*0.5f > targetBandWidth){
                bands.add(curBand);
                curBand = new ArrayList<>();
                bandWidthSoFar = 0f;
            }
            curBand.add(columnIndex);
            bandWidthSoFar += columnWidths.get(columnIndex);
        }
        if(!curBand.isEmpty()) bands.add(curBand);
        Map<Block, float[]> landingSpots = new LinkedHashMap<>();
        float bandY = 0f;
        float width = 1f;
        for (List<Integer> band : bands) {
            float bandHeight = 0f;
            for(int columnIndex : band) bandHeight=Math.max(bandHeight, columnHeights.get(columnIndex));
            float chunkX = 0f;
            for (int columnIndex : band) {
                for(List<Block> chunk : chunkCols.get(columnIndex)) {
                    float chunkWidth = 0f;
                    for (Block chunkBlock : chunk) chunkWidth = Math.max(chunkWidth, chunkBlock.boxWidth);
                    float blockY = bandY + (bandHeight - height(chunk)) * 0.5f;
                    for (Block chunkBlock : chunk) {
                        landingSpots.put(chunkBlock, new float[] { chunkX, blockY });
                        blockY += chunkBlock.boxHeight + GAP_Y;
                    }
                    chunkX += chunkWidth + GAP_X;
                }
            }
            width = Math.max(width, chunkX-GAP_X);
            bandY += bandHeight + GAP_Y * 2f;
        }
        compact(landingSpots, incomingBlocks);
        for (Map.Entry<Block, float[]> positionEntry : landingSpots.entrySet()) {
            Block placedBlock = positionEntry.getKey();
            for (Node blockNode : placedBlock.nodes) {
                float[] relativeOffset = placedBlock.rel.get(blockNode);
                posOut.put(blockNode, new float[] { positionEntry.getValue()[0] + relativeOffset[0], positionEntry.getValue()[1]+relativeOffset[1] });
            }
        }
        return new float[] { width, Math.max(1f, bandY - GAP_Y * 2f) };
    }

    private static void compact(Map<Block, float[]> blockPositions, Map<Block, Set<Block>> incomingBlocks) {
        List<Block> orderedByX = new ArrayList<>(blockPositions.keySet());
        orderedByX.sort(Comparator.comparingDouble((Block chonk) -> blockPositions.get(chonk)[0]).thenComparingInt(AutoArrange::minId));
        List<Block> donePlacing = new ArrayList<>();
        for (Block chonk : orderedByX){
            float[] blockPos = blockPositions.get(chonk);
            float wallX = 0f;
            for (Block placedBlock : donePlacing) {
                float[] otherPos = blockPositions.get(placedBlock);
                boolean bumping = blockPos[1] < otherPos[1]+placedBlock.boxHeight + GAP_Y && otherPos[1] < blockPos[1] + chonk.boxHeight+GAP_Y;
                if(bumping || incomingBlocks.get(chonk).contains(placedBlock)) wallX = Math.max(wallX, otherPos[0] + placedBlock.boxWidth + GAP_X);
            }
            if(wallX < blockPos[0]) blockPos[0]=wallX;
            donePlacing.add(chonk);
            // n^2 over everything placed so far, fine for planet sized graphs
        }
    }

    private static float height(List<Block> chunk) {
        float towerH = -GAP_Y;
        for(Block chonk : chunk) towerH += chonk.boxHeight+GAP_Y;
        return Math.max(0f, towerH);
    }

    private static int minId(Block chonk) {
        int lowId = Integer.MAX_VALUE;
        for(Node member : chonk.nodes) lowId = Math.min(lowId, member.nodeId);
        return lowId;
    }

    private static int layer(Block chonk, Map<Block, Set<Block>> incomingBlocks, Map<Block, Integer> visitMarks) {
        Integer mark=visitMarks.get(chonk);
        if (mark != null) return mark == -1 ? 0 : chonk.layer;
        // -1 means this block is on the stack right now, so a cycle just gets layer 0 and we move on
        visitMarks.put(chonk, -1);
        int depth = 0;
        for (Block incoming : incomingBlocks.get(chonk)) depth = Math.max(depth, layer(incoming, incomingBlocks, visitMarks) + 1);
        chonk.layer = depth;
        visitMarks.put(chonk, 1);
        return depth;
    }

    private static void inner(Block chonk, Graph graph) {
        List<Node> blockNodes = chonk.nodes;
        Set<Node> nodesInBlock = new HashSet<>(blockNodes);
        Map<Node, List<Link>> incomingLinks = new HashMap<>();
        Map<Node, List<Link>> outgoingLinks = new HashMap<>();
        for (Node inode : blockNodes) {
            incomingLinks.put(inode, new ArrayList<>());
            outgoingLinks.put(inode, new ArrayList<>());
        }
        for (Link link : graph.links()) {
            if(!nodesInBlock.contains(link.from) || !nodesInBlock.contains(link.to) || link.from == link.to) continue;
            incomingLinks.get(link.to).add(link);
            outgoingLinks.get(link.from).add(link);
        }
        Map<Node, Integer> depthOfNode = new HashMap<>();
        for(Node inode : blockNodes) nodeDepth(inode, incomingLinks, depthOfNode, new HashSet<>());
        for (Node inode : blockNodes) {
            if (!incomingLinks.get(inode).isEmpty() || outgoingLinks.get(inode).isEmpty()) continue;
            int firstConsumerDepth = Integer.MAX_VALUE;
            for (Link link : outgoingLinks.get(inode)) firstConsumerDepth = Math.min(firstConsumerDepth, depthOfNode.get(link.to));
            depthOfNode.put(inode, Math.max(0, firstConsumerDepth - 1));
        }
        int columns = 0;
        for (int columnDepth : depthOfNode.values()) columns = Math.max(columns, columnDepth + 1);
        List<List<Node>> nodeColumns = new ArrayList<>();
        for (int columnIndex = 0; columnIndex < columns; columnIndex++) nodeColumns.add(new ArrayList<>());
        List<Node> order=new ArrayList<>(blockNodes);
        order.sort(Comparator.comparingInt((Node node) -> node.nodeId));
        for(Node inode : order) nodeColumns.get(depthOfNode.get(inode)).add(inode);

        List<List<Node>> splitColumns = new ArrayList<>();
        for (List<Node> column : nodeColumns) {
            if (column.size() <= MAX_STACK) { splitColumns.add(column); continue; }
            int partCount = (column.size() + MAX_STACK - 1) / MAX_STACK;
            int nodesPerPart = (column.size()+partCount - 1) / partCount;
            for (int partStart = 0; partStart < column.size(); partStart += nodesPerPart) splitColumns.add(new ArrayList<>(column.subList(partStart, Math.min(column.size(), partStart + nodesPerPart))));
        }
        nodeColumns = splitColumns;
        columns=nodeColumns.size();
        //System.out.println("inner cols " + columns + " nodes " + blockNodes.size());
        Map<Node, Float> cyOf = new HashMap<>();
        int nodeSequence = 0;
        for (Node inode : order) cyOf.put(inode, nodeSequence++ * 100f);
        //for (int pass = 0; pass < 8; pass++) {
        for (int pass = 0; pass < 4; pass++) {
            boolean forward = pass % 2 == 0;
            for (int columnStep = 0; columnStep < columns; columnStep++) {
                int columnIndex = forward ? columnStep : columns - 1 - columnStep;
                List<Node> column = nodeColumns.get(columnIndex);
                Map<Node, Float> wantedCenterY = new HashMap<>();
                for(Node inode : column) {
                    float sumY=0f;
                    int otherEndCount = 0;
                    for (Link link : forward ? incomingLinks.get(inode) : outgoingLinks.get(inode)) {
                        Node otherEnd = forward ? link.from : link.to;
                        sumY += cyOf.get(otherEnd);
                        otherEndCount++;
                    }
                    wantedCenterY.put(inode, otherEndCount == 0 ? cyOf.get(inode) : sumY / otherEndCount);
                }
                column.sort(Comparator.comparingDouble((Node node) -> wantedCenterY.get(node)).thenComparingInt((Node node) -> node.nodeId));
                float cursorY = -Float.MAX_VALUE;
                for (Node inode : column) {
                    float nodeHeight=NodeLayout.height(inode);
                    float centerY = Math.max(wantedCenterY.get(inode), cursorY + nodeHeight * 0.5f);
                    cyOf.put(inode, centerY);
                    cursorY = centerY + nodeHeight*0.5f+GAP_Y;
                }
            }
        }

        // boxed blocks (sections) need room for the frame and the label, loose ones are just the nodes
        float padX = chonk.boxed ? Section.PAD : 0f;
        float padTop = chonk.boxed ? Section.PAD + Section.LABEL : 0f;
        float padBottom = chonk.boxed ? Section.PAD : 0f;
        float tallest = 0f;
        for (List<Node> column : nodeColumns) {
            float columnHt = -GAP_Y;
            for (Node inode : column) columnHt += NodeLayout.height(inode) + GAP_Y;
            tallest = Math.max(tallest, columnHt);
        }
        float columnX = padX;
        for (int colunmIndex=0; colunmIndex < columns; colunmIndex++) {
            List<Node> column = nodeColumns.get(colunmIndex);
            float columnWidth=0f;
            float columnHt = -GAP_Y;
            for (Node inode : column) {
                columnWidth = Math.max(columnWidth, NodeLayout.width(inode));
                columnHt += NodeLayout.height(inode) + GAP_Y;
            }
            float nodeY = padTop + (tallest - columnHt) * 0.5f;
            for(Node inode : column) {
                chonk.rel.put(inode, new float[] { columnX, nodeY });
                nodeY += NodeLayout.height(inode) + GAP_Y;
            }
            columnX += columnWidth + GAP_X;
        }
        chonk.boxWidth = columnX-GAP_X + padX;
        chonk.boxHeight = padTop + tallest + padBottom;
        //System.out.println(chonk.nodes.size() + " nodes -> " + chonk.boxWidth + " x " + chonk.boxHeight);
        if (!chonk.boxed){

            chonk.boxWidth = NodeLayout.width(blockNodes.get(0));
            chonk.boxHeight = NodeLayout.height(blockNodes.get(0));
            chonk.rel.put(blockNodes.get(0), new float[] { 0f, 0f });
        }else{
            chonk.boxWidth += 0f;
        }
    }

    private static int nodeDepth(Node node, Map<Node, List<Link>> linksInto, Map<Node, Integer> depthCache, Set<Node> visiting) {
        Integer known = depthCache.get(node);
        if(known != null) return known;
        if (!visiting.add(node)) return 0;
        int depth = 0;
        for(Link link : linksInto.get(node)) depth = Math.max(depth, nodeDepth(link.from, linksInto, depthCache, visiting) + 1);
        visiting.remove(node);
        depthCache.put(node, depth);
        return depth;
    }

    // sorts a column by where the neighbours sit, boxed blocks first so frames never end up between loose nodes
    private static void stack(List<Block> column, Map<Block, Set<Block>> neighbors) {
        if (column.isEmpty()) return;
        Map<Block, Float> wantedCenterY = new HashMap<>();
        for (Block stackedChonk : column) {
            float neighborCenterSum = 0f;
            int neighborCount = 0;
            for (Block neighborBlock : neighbors.get(stackedChonk)) {
                neighborCenterSum += neighborBlock.cy;
                neighborCount++;
            }
            wantedCenterY.put(stackedChonk, neighborCount == 0 ? stackedChonk.cy : neighborCenterSum / neighborCount);
        }
        column.sort(Comparator.comparingDouble((Block chonk) -> wantedCenterY.get(chonk)).thenComparingInt(AutoArrange::minId));

        List<Block> boxed = new ArrayList<>();
        List<Block> loose = new ArrayList<>();
        for (Block stackedChonk : column) (stackedChonk.boxed ? boxed : loose).add(stackedChonk);
        column.clear();
        column.addAll(boxed);
        column.addAll(loose);
        float cursorY = -Float.MAX_VALUE;
        for(Block stackedChonk : column) {
            float centerY = Math.max(wantedCenterY.get(stackedChonk), cursorY + stackedChonk.boxHeight * 0.5f);
            // System.out.println("c: " + c);
            stackedChonk.cy = centerY;
            cursorY = centerY + stackedChonk.boxHeight*0.5f + GAP_Y;
        }
    }
}
