package org.fireking.xmind.model;

import org.fireking.xmind.MindNode;

public class MindNodeBuilder {
    private final MindNode node;

    public MindNodeBuilder(String content) {
        node = new MindNode(content);
    }

    public MindNodeBuilder setPosition(float x, float y) {
        node.setX(x);
        node.setY(y);
        return this;
    }

    public MindNodeBuilder setLevel(int level) {
        node.setLevel(level);
        return this;
    }

    public MindNodeBuilder addChild(MindNode child) {
        node.addChild(child);
        return this;
    }

    public MindNode build() {
        return node;
    }
} 