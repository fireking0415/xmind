package org.fireking.xmind;

import java.util.ArrayList;
import java.util.List;

public class MindNode {
    private String content;
    private float x;
    private float y;
    private int level;
    private List<MindNode> children;
    
    public MindNode(String content) {
        this.content = content;
        this.children = new ArrayList<>();
    }
    
    public String getContent() {
        return content;
    }
    
    public float getX() {
        return x;
    }
    
    public void setX(float x) {
        this.x = x;
    }
    
    public float getY() {
        return y;
    }
    
    public void setY(float y) {
        this.y = y;
    }
    
    public int getLevel() {
        return level;
    }
    
    public void setLevel(int level) {
        this.level = level;
    }
    
    public List<MindNode> getChildren() {
        return children;
    }
    
    public void addChild(MindNode child) {
        if (children == null) {
            children = new ArrayList<>();
        }
        children.add(child);
    }
} 