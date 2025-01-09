package org.fireking.xmind.layout;

import org.fireking.xmind.MindNode;
import java.util.Map;
import java.util.List;
import java.util.HashMap;
import java.util.ArrayList;

public class HorizontalLayoutStrategy implements LayoutStrategy {
    private final float horizontalSpacing;
    private final float verticalSpacing;

    public HorizontalLayoutStrategy(float horizontalSpacing, float verticalSpacing) {
        this.horizontalSpacing = horizontalSpacing;
        this.verticalSpacing = verticalSpacing;
    }

    @Override
    public void layout(MindNode rootNode, float centerX, float centerY, float availableWidth, float availableHeight) {
        // 放置根节点
        rootNode.setX(centerX);
        rootNode.setY(centerY);

        // 计算每个层级的节点
        Map<Integer, List<MindNode>> levelMap = new HashMap<>();
        calculateLevels(rootNode, 0, levelMap);

        // 布局每一层的节点
        for (Map.Entry<Integer, List<MindNode>> entry : levelMap.entrySet()) {
            int level = entry.getKey();
            if (level == 0) continue; // 跳过根节点

            List<MindNode> nodes = entry.getValue();
            float totalHeight = (nodes.size() - 1) * verticalSpacing;
            float startY = centerY - totalHeight / 2;

            // 左右分布
            float x;
            if (level % 2 == 1) {
                // 奇数层级放在右边
                x = centerX + (level * horizontalSpacing);
            } else {
                // 偶数层级放在左边
                x = centerX - (level * horizontalSpacing);
            }

            // 布局节点
            for (int i = 0; i < nodes.size(); i++) {
                MindNode node = nodes.get(i);
                float y = startY + (i * verticalSpacing);
                node.setX(x);
                node.setY(y);
            }
        }
    }

    private void calculateLevels(MindNode node, int level, Map<Integer, List<MindNode>> levelMap) {
        if (node == null) return;
        
        // 将节点添加到对应层级的列表中
        levelMap.computeIfAbsent(level, k -> new ArrayList<>()).add(node);
        
        // 递归处理子节点
        if (node.getChildren() != null) {
            for (MindNode child : node.getChildren()) {
                calculateLevels(child, level + 1, levelMap);
            }
        }
    }

    // 计算子树大小，用于调整间距
    private int calculateSubtreeSize(MindNode node) {
        if (node == null || node.getChildren() == null) {
            return 1;
        }
        int size = 1;
        for (MindNode child : node.getChildren()) {
            size += calculateSubtreeSize(child);
        }
        return size;
    }

    // 调整间距以避免节点重叠
    private float calculateOptimalSpacing(float availableSpace, int maxNodesInLevel) {
        return Math.min(verticalSpacing, availableSpace / (maxNodesInLevel + 1));
    }
} 