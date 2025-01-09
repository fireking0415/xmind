package org.fireking.xmind.layout;


import org.fireking.xmind.MindNode;

public interface LayoutStrategy {
    void layout(MindNode rootNode, float centerX, float centerY, float availableWidth, float availableHeight);
} 