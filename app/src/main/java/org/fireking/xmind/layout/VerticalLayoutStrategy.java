package org.fireking.xmind.layout;

import org.fireking.xmind.MindNode;
import java.util.Map;
import java.util.List;
import java.util.HashMap;
import java.util.ArrayList;

public class VerticalLayoutStrategy implements LayoutStrategy {
    private final float horizontalSpacing;
    private final float verticalSpacing;
    private final boolean upward;

    public VerticalLayoutStrategy(float horizontalSpacing, float verticalSpacing, boolean upward) {
        this.horizontalSpacing = horizontalSpacing;
        this.verticalSpacing = verticalSpacing;
        this.upward = upward;
    }

    @Override
    public void layout(MindNode rootNode, float centerX, float centerY, float availableWidth, float availableHeight) {
        float startY = upward ? availableHeight * 0.9f : availableHeight * 0.1f;
        rootNode.setX(centerX);
        rootNode.setY(startY);

        Map<Integer, List<MindNode>> levelMap = new HashMap<>();
        calculateLevels(rootNode, 0, levelMap);

        for (Map.Entry<Integer, List<MindNode>> entry : levelMap.entrySet()) {
            int level = entry.getKey();
            if (level == 0) continue;

            List<MindNode> nodes = entry.getValue();
            float totalWidth = (nodes.size() - 1) * horizontalSpacing;
            float startX = centerX - totalWidth / 2;

            float y = upward
                    ? startY - (level * verticalSpacing)
                    : startY + (level * verticalSpacing);

            for (int i = 0; i < nodes.size(); i++) {
                MindNode node = nodes.get(i);
                float x = startX + (i * horizontalSpacing);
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