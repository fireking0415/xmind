package org.fireking.xmind.layout;

import org.fireking.xmind.MindNode;
import java.util.List;

public class TreeLayoutStrategy implements LayoutStrategy {
    private final float horizontalSpacing;
    private final float verticalSpacing;

    public TreeLayoutStrategy(float horizontalSpacing, float verticalSpacing) {
        this.horizontalSpacing = horizontalSpacing;
        this.verticalSpacing = verticalSpacing;
    }

    @Override
    public void layout(MindNode rootNode, float centerX, float centerY, float availableWidth, float availableHeight) {
        rootNode.setX(centerX);
        rootNode.setY(centerY * 0.2f);
        layoutNode(rootNode, centerX, centerY * 0.2f, availableWidth);
    }

    private void layoutNode(MindNode node, float x, float y, float availableWidth) {
        if (node.getChildren() == null || node.getChildren().isEmpty()) {
            return;
        }

        List<MindNode> children = node.getChildren();
        float totalWidth = (children.size() - 1) * horizontalSpacing;
        float startX = x - totalWidth / 2;
        float childY = y + verticalSpacing;

        for (int i = 0; i < children.size(); i++) {
            MindNode child = children.get(i);
            float childX = startX + (i * horizontalSpacing);
            child.setX(childX);
            child.setY(childY);
            layoutNode(child, childX, childY, horizontalSpacing * children.size());
        }
    }
} 