package net.cosmos.editor.core.client.generator.canvas;


import imgui.ImDrawList;

public final class LinkView {
    private static final int SEGMENTS = 28;

    private LinkView() {}

    public static void draw(ImDrawList drawList, float startX, float startY, float endX, float endY, int color, float zoom) {
        draw(drawList, startX, startY, endX, endY, color, zoom, 0f, 0f, 0f, 0f);
    }

    public static void draw(ImDrawList drawList, float startX, float startY, float endX, float endY, int color, float zoom, float startTangentX, float startTangentY, float endTangentX, float endTangentY) {
        draw(drawList, startX, startY, endX, endY, color, color, zoom, startTangentX, startTangentY, endTangentX, endTangentY);
    }

    private static int mix(int fromColor, int toColor, float fraction){
        int out = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int fromChannel = (fromColor >>> shift) & 255;
            int toChannel = (toColor >>> shift) & 255;
            out |= (Math.round(fromChannel + (toChannel - fromChannel) * fraction) & 255) << shift;
        }
        return out;
    }


    public static void drawPart(ImDrawList drawList, float startX, float startY, float endX, float endY, int color, int colorTo, float zoom, float startTangentX, float startTangentY, float endTangentX, float endTangentY, float upTo, float extra) {
        if(upTo <= 0f) return;
        upTo=Math.min(1f, upTo);
        float thickness = Math.max(1.2f, Math.min(3f, 2.2f * zoom)) + extra;
        // if (thickness > 0) System.out.println("drawPart got thickness");
        int steps = Math.max(4, (int) Math.ceil(Math.max(6, Math.min(SEGMENTS, (int) (Math.hypot(endX-startX, endY - startY) / 14f))) * upTo));
        float prevX = startX;
        float prevY = startY;
        for (int segment = 1; segment <= steps; segment++) {
            float along = upTo * segment / steps;
            float[] curvePoint = at(startX, startY, endX, endY, startTangentX, startTangentY, endTangentX, endTangentY, along);
            if (segment == 1){
                float[] startPoint = at(startX, startY, endX, endY, startTangentX, startTangentY, endTangentX, endTangentY, 0f);
                prevX = startPoint[0];
                prevY = startPoint[1];
            }
            drawList.addLine(prevX, prevY, curvePoint[0], curvePoint[1], mix(color, colorTo, along), thickness);
            prevX=curvePoint[0];
            prevY = curvePoint[1];
        }
    }

    public static void head(ImDrawList drawList, float startX, float startY, float endX, float endY, int color, float zoom, float startTangentX, float startTangentY, float endTangentX, float endTangentY, float along) {
        float[] tip = at(startX, startY, endX, endY, startTangentX, startTangentY, endTangentX, endTangentY, along);
        drawList.addCircleFilled(tip[0], tip[1], Math.max(3f, 5.5f * zoom), (color & 0x00FFFFFF) | 0x55000000, 14);
        drawList.addCircleFilled(tip[0], tip[1], Math.max(1.6f, 2.6f*zoom), 0xFFFFFFFF, 10);
    }

    public static float[] at(float startX, float startY, float endX, float endY, float startTangentX, float startTangentY, float endTangentX, float endTangentY, float along){
        float[] controlPoints = controls(startX, startY, endX, endY, startTangentX, startTangentY, endTangentX, endTangentY);
        float remaining = 1f - along;
        return new float[] {
                remaining*remaining*remaining*startX + 3f*remaining*remaining*along*controlPoints[0] + 3f*remaining*along*along*controlPoints[2] + along*along*along*endX,
                remaining*remaining*remaining*startY + 3f*remaining*remaining*along*controlPoints[1] + 3f*remaining*along*along*controlPoints[3] + along*along*along*endY };
    }

    public static void packet(ImDrawList drawList, float startX, float startY, float endX, float endY, int color, float zoom, float startTangentX, float startTangentY, float endTangentX, float endTangentY, float along) {
        for(int trailStep = 0; trailStep < 6; trailStep++){
            float trailT = along - trailStep*0.025f;
            if (trailT < 0f || trailT > 1f) continue;
            float[] curvePoint=at(startX, startY, endX, endY, startTangentX, startTangentY, endTangentX, endTangentY, trailT);
            float fade = 1f - trailStep / 6f;
            int fadeAlpha = (int) (255 * fade * 0.9f);
            int fadedColor = (color & 0x00FFFFFF) | (fadeAlpha << 24);
            drawList.addCircleFilled(curvePoint[0], curvePoint[1], Math.max(1.8f, (4.2f - trailStep * 0.5f)*zoom), fadedColor, 10);
        }
        float[] tip = at(startX, startY, endX, endY, startTangentX, startTangentY, endTangentX, endTangentY, along);
        drawList.addCircleFilled(tip[0], tip[1], Math.max(1.2f, 2.2f * zoom), 0xFFFFFFFF, 10);
    }


    public static void draw(ImDrawList drawList, float startX, float startY, float endX, float endY, int color, int colorTo, float zoom, float startTangentX, float startTangentY, float endTangentX, float endTangentY){
        float thickness = Math.max(1.2f, Math.min(3f, 2.2f * zoom));
        float[] controlPoints = controls(startX, startY, endX, endY, startTangentX, startTangentY, endTangentX, endTangentY);
        int steps = Math.max(6, Math.min(SEGMENTS, (int) (Math.hypot(endX - startX, endY - startY) / 14f)));
        float prevX = startX;
        float prevY = startY;
        for (int segment = 1; segment <= steps; segment++) {
            float along = segment / (float) steps;
            float remaining = 1f - along;
            // cubic bezier weights, same formula as at() just spelled out once per segment (yes thats duplicated)
            float startWeight=remaining * remaining * remaining;
            float firstControlWeight = 3f * remaining * remaining * along;
            float secondControlWeight=3f * remaining * along * along;
            float endWeight = along*along * along;
            float nextX=startWeight*startX + firstControlWeight * controlPoints[0] + secondControlWeight * controlPoints[2] + endWeight * endX;
            float nextY = startWeight * startY + firstControlWeight * controlPoints[1]+secondControlWeight * controlPoints[3] + endWeight * endY;
            drawList.addLine(prevX, prevY, nextX, nextY, mix(color, colorTo, along), thickness);
            prevX = nextX;
            prevY = nextY;
        }
    }

    private static float[] controls(float startX, float startY, float endX, float endY, float startTangentX, float startTangentY, float endTangentX, float endTangentY) {
        float reach = Math.abs(endX - startX) * 0.5f;
        float soft = (float) Math.hypot(endX - startX, endY - startY) * 0.35f;
        boolean dotFrom = startTangentX != 0f || startTangentY != 0f;
        boolean dotTo = endTangentX != 0f || endTangentY != 0f;
        return new float[] {
                dotFrom ? startX + startTangentX * soft : startX + reach,
                dotFrom ? startY + startTangentY*soft : startY,
                dotTo ? endX - endTangentX * soft : endX - reach,
                dotTo ? endY - endTangentY * soft : endY };
    }

    public static float distance(float startX, float startY, float endX, float endY, float pointX, float pointY, float startTangentX, float startTangentY, float endTangentX, float endTangentY){
        float[] controlPoints = controls(startX, startY, endX, endY, startTangentX, startTangentY, endTangentX, endTangentY);
        float best = Float.MAX_VALUE;
        float lastX = startX;
        float lastY = startY;
        for(int segment = 1; segment <= 24; segment++) {
            float along = segment / 24f;
            float remaining = 1f-along;
            float nextX = remaining*remaining*remaining*startX + 3f*remaining*remaining*along*controlPoints[0] + 3f*remaining*along*along*controlPoints[2]+along*along*along*endX;
            float nextY = remaining*remaining*remaining*startY + 3f*remaining*remaining*along*controlPoints[1] + 3f*remaining*along*along*controlPoints[3] + along*along*along*endY;
            float stepX = nextX - lastX;
            float stepY = nextY - lastY;
            float squaredLen = stepX*stepX + stepY*stepY;
            float closestT = squaredLen == 0f ? 0f : Math.max(0f, Math.min(1f, ((pointX-lastX)*stepX + (pointY-lastY)*stepY) / squaredLen));
            float gapX = lastX + stepX * closestT - pointX;
            float gapY = lastY + stepY * closestT - pointY;
            best = Math.min(best, gapX*gapX + gapY*gapY);
            lastX = nextX;
            lastY = nextY;
        }
        return (float) Math.sqrt(best);
    }
}
