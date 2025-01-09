package org.fireking.xmind.layout;

import org.fireking.xmind.MindNode;
import java.util.List;

public class BalancedLayoutStrategy implements LayoutStrategy {
    private final float horizontalSpacing;
    private final float verticalSpacing;
    private final boolean horizontal;

    public BalancedLayoutStrategy(float horizontalSpacing, float verticalSpacing, boolean horizontal) {
        this.horizontalSpacing = horizontalSpacing;
        this.verticalSpacing = verticalSpacing;
        this.horizontal = horizontal;
    }

    @Override
    public void layout(MindNode rootNode, float centerX, float centerY, float availableWidth, float availableHeight) {
        rootNode.setX(centerX);
        rootNode.setY(centerY);

        if (rootNode.getChildren() != null && !rootNode.getChildren().isEmpty()) {
            List<MindNode> firstLevelNodes = rootNode.getChildren();
            int midPoint = firstLevelNodes.size() / 2;

            for (int i = 0; i < firstLevelNodes.size(); i++) {
                MindNode firstLevelNode = firstLevelNodes.get(i);
                boolean isFirstHalf = i < midPoint;

                if (horizontal) {
                    float x = isFirstHalf ?
                            centerX - (horizontalSpacing * (midPoint - i + 1)) :
                            centerX + (horizontalSpacing * (i - midPoint + 1));
                    firstLevelNode.setX(x);
                    firstLevelNode.setY(centerY);
                    layoutSubtree(firstLevelNode, x, centerY, isFirstHalf, true);
                } else {
                    float y = isFirstHalf ?
                            centerY - (verticalSpacing * (midPoint - i + 1)) :
                            centerY + (verticalSpacing * (i - midPoint + 1));
                    firstLevelNode.setX(centerX);
                    firstLevelNode.setY(y);
                    layoutSubtree(firstLevelNode, centerX, y, isFirstHalf, false);
                }
            }
        }
    }

    private void layoutSubtree(MindNode node, float parentX, float parentY, boolean isFirstHalf, boolean horizontal) {
        if (node.getChildren() == null || node.getChildren().isEmpty()) {
            return;
        }

        List<MindNode> children = node.getChildren();
        float spacing = horizontal ? verticalSpacing : horizontalSpacing;
        float levelSpacing = horizontal ? horizontalSpacing : verticalSpacing;

        float totalSpacing = spacing * (children.size() - 1);
        float startOffset = -totalSpacing / 2;

        for (int i = 0; i < children.size(); i++) {
            MindNode child = children.get(i);
            float offset = startOffset + (i * spacing);

            if (horizontal) {
                float childX = parentX + (isFirstHalf ? -levelSpacing : levelSpacing);
                float childY = parentY + offset;
                child.setX(childX);
                child.setY(childY);
            } else {
                float childX = parentX + offset;
                float childY = parentY + (isFirstHalf ? -levelSpacing : levelSpacing);
                child.setX(childX);
                child.setY(childY);
            }

            layoutSubtree(child, child.getX(), child.getY(), isFirstHalf, horizontal);
        }
    }
} 