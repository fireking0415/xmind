package org.fireking.xmind.layout;

import org.fireking.xmind.LayoutType;
import org.fireking.xmind.MindNode;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Size-aware subtree layout shared by every entry point. */
public final class LayoutEngine {
    private final float gap, siblingGap;
    private final Map<MindNode, Float> spans = new IdentityHashMap<>();
    public LayoutEngine(float gap, float siblingGap) { this.gap = gap; this.siblingGap = siblingGap; }
    private List<MindNode> children(MindNode node) { return node.isCollapsed() ? java.util.Collections.emptyList() : node.getChildren(); }
    private float cross(MindNode node, boolean horizontal) { return horizontal ? node.getHeight() : node.getWidth(); }
    private float along(MindNode node, boolean horizontal) { return horizontal ? node.getWidth() : node.getHeight(); }
    private float measure(MindNode node, boolean horizontal) {
        float childrenSpan = 0; List<MindNode> children = children(node);
        for (MindNode child : children) childrenSpan += measure(child, horizontal);
        childrenSpan += Math.max(0, children.size() - 1) * siblingGap;
        float result = Math.max(cross(node, horizontal), childrenSpan);
        spans.put(node, result); return result;
    }
    private void place(MindNode parent, List<MindNode> nodes, boolean horizontal, int direction) {
        float total = 0; for (MindNode node : nodes) total += spans.get(node);
        total += Math.max(0, nodes.size() - 1) * siblingGap;
        float cursor = (horizontal ? parent.getY() : parent.getX()) - total / 2;
        for (MindNode node : nodes) {
            float axis = (horizontal ? parent.getX() : parent.getY()) + direction * (along(parent, horizontal) / 2 + gap + along(node, horizontal) / 2);
            float perpendicular = cursor + spans.get(node) / 2;
            node.setX(horizontal ? axis : perpendicular); node.setY(horizontal ? perpendicular : axis);
            cursor += spans.get(node) + siblingGap;
            place(node, children(node), horizontal, direction);
        }
    }
    public void layout(MindNode root, LayoutType type, float x, float y) {
        if (root == null) return;
        spans.clear(); root.setX(x); root.setY(y);
        if (type == LayoutType.RADIAL_CLOCKWISE || type == LayoutType.RADIAL_ANTICLOCKWISE) {
            radial(root, type == LayoutType.RADIAL_ANTICLOCKWISE); return;
        }
        boolean horizontal = type == LayoutType.HORIZONTAL || type == LayoutType.BALANCED_HORIZONTAL;
        measure(root, horizontal);
        if (type == LayoutType.BALANCED_HORIZONTAL || type == LayoutType.BALANCED_VERTICAL) {
            List<MindNode> first = new ArrayList<>(), second = new ArrayList<>();
            float firstWeight = 0, secondWeight = 0;
            for (MindNode node : children(root)) {
                if (firstWeight <= secondWeight) { first.add(node); firstWeight += spans.get(node) + siblingGap; }
                else { second.add(node); secondWeight += spans.get(node) + siblingGap; }
            }
            place(root, first, horizontal, 1); place(root, second, horizontal, -1);
        } else place(root, children(root), horizontal, type == LayoutType.VERTICAL_UP ? -1 : 1);
    }
    private float weight(MindNode node) {
        float value = 0; for (MindNode child : children(node)) value += weight(child);
        float own = (float) Math.hypot(node.getWidth(), node.getHeight()) + siblingGap;
        float result = Math.max(own, value); spans.put(node, result); return result;
    }
    private void radial(MindNode root, boolean reverse) {
        weight(root);
        List<List<MindNode>> levels = new ArrayList<>(); collectLevels(root, 0, levels);
        float[] radii = new float[levels.size()];
        float previousSize = (float) Math.hypot(root.getWidth(), root.getHeight());
        for (int depth = 1; depth < levels.size(); depth++) {
            float maxSize = 0, required = 0;
            for (MindNode node : levels.get(depth)) {
                float size = (float) Math.hypot(node.getWidth(), node.getHeight());
                maxSize = Math.max(maxSize, size);
                float sector = (float) (2 * Math.PI * spans.get(node) / spans.get(root));
                // Node diagonal fits inside its angular sector, including very narrow sectors.
                required = Math.max(required, (size + siblingGap) / (2 * (float) Math.sin(Math.min(Math.PI / 2, sector / 2))));
            }
            radii[depth] = Math.max(radii[depth - 1] + (previousSize + maxSize) / 2 + gap, required);
            previousSize = maxSize;
        }
        placeRadial(root, root, -(float) Math.PI / 2, (float) (Math.PI * 2), 1, radii, reverse ? -1 : 1);
    }
    private void collectLevels(MindNode node, int depth, List<List<MindNode>> levels) {
        if (levels.size() <= depth) levels.add(new ArrayList<>());
        levels.get(depth).add(node); for (MindNode child : children(node)) collectLevels(child, depth + 1, levels);
    }
    private void placeRadial(MindNode root, MindNode parent, float start, float sweep, int depth, float[] radii, int direction) {
        float total = 0; for (MindNode node : children(parent)) total += spans.get(node);
        float cursor = start;
        for (MindNode node : children(parent)) {
            float sector = sweep * spans.get(node) / total;
            float angle = cursor + direction * sector / 2;
            node.setX(root.getX() + radii[depth] * (float) Math.cos(angle));
            node.setY(root.getY() + radii[depth] * (float) Math.sin(angle));
            placeRadial(root, node, cursor, sector, depth + 1, radii, direction);
            cursor += direction * sector;
        }
    }
}
