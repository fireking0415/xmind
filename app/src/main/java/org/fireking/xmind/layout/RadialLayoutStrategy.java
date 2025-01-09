package org.fireking.xmind.layout;

import org.fireking.xmind.MindNode;

import java.util.Map;
import java.util.List;
import java.util.HashMap;
import java.util.ArrayList;

public class RadialLayoutStrategy implements LayoutStrategy {
    private final float horizontalSpacing;
    private final boolean anticlockwise;

    public RadialLayoutStrategy(float horizontalSpacing, float verticalSpacing, boolean anticlockwise) {
        this.horizontalSpacing = horizontalSpacing;
        this.anticlockwise = anticlockwise;
    }

    @Override
    public void layout(MindNode rootNode, float centerX, float centerY, float availableWidth, float availableHeight) {
        rootNode.setX(centerX);
        rootNode.setY(centerY);

        Map<Integer, List<MindNode>> levelMap = new HashMap<>();
        calculateLevels(rootNode, 0, levelMap);

        for (Map.Entry<Integer, List<MindNode>> entry : levelMap.entrySet()) {
            int level = entry.getKey();
            if (level == 0) continue;

            List<MindNode> nodes = entry.getValue();
            float radius = level * horizontalSpacing;

            for (int i = 0; i < nodes.size(); i++) {
                MindNode node = nodes.get(i);
                float angle = anticlockwise
                        ? (float) (-i * 2 * Math.PI / nodes.size())
                        : (float) (i * 2 * Math.PI / nodes.size());

                angle += (float) (Math.PI / 2);

                float x = centerX + (float) (radius * Math.cos(angle));
                float y = centerY - (float) (radius * Math.sin(angle));
                node.setX(x);
                node.setY(y);
            }
        }
    }

    private void calculateLevels(MindNode node, int level, Map<Integer, List<MindNode>> levelMap) {
        if (node == null) return;
        levelMap.computeIfAbsent(level, k -> new ArrayList<>()).add(node);
        if (node.getChildren() != null) {
            for (MindNode child : node.getChildren()) {
                calculateLevels(child, level + 1, levelMap);
            }
        }
    }
} 