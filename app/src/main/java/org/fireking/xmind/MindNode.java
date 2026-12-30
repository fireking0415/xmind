package org.fireking.xmind;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A document node. Coordinates belong to the canvas, never to the screen. */
public class MindNode {
    private String id = UUID.randomUUID().toString();
    private String content;
    private String note = "";
    private float x, y;
    private int level, color;
    private boolean collapsed;
    private final List<MindNode> children = new ArrayList<>();
    private transient float width = 160, height = 60;

    public MindNode(String content) { this.content = content; }
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public float getX() { return x; }
    public void setX(float x) { this.x = x; }
    public float getY() { return y; }
    public void setY(float y) { this.y = y; }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
    public int getColor() { return color; }
    public void setColor(int color) { this.color = color; }
    public boolean isCollapsed() { return collapsed; }
    public void setCollapsed(boolean collapsed) { this.collapsed = collapsed; }
    public float getWidth() { return width; }
    public float getHeight() { return height; }
    public void setSize(float width, float height) { this.width = width; this.height = height; }
    public List<MindNode> getChildren() { return children; }
    public void addChild(MindNode child) { children.add(child); }
    public MindNode copy(boolean newIds) {
        MindNode copy = new MindNode(content);
        copy.id = newIds ? UUID.randomUUID().toString() : id;
        copy.note = note; copy.x = x; copy.y = y; copy.level = level; copy.color = color;
        copy.collapsed = collapsed; copy.width = width; copy.height = height;
        for (MindNode child : children) copy.addChild(child.copy(newIds));
        return copy;
    }
}
