package org.fireking.xmind.editor;

import org.fireking.xmind.LayoutType;
import org.fireking.xmind.LineStyle;
import org.fireking.xmind.MindNode;
import java.util.UUID;

public class MindDocument {
    public static final int VERSION = 1;
    public String id = UUID.randomUUID().toString();
    public MindNode root;
    public LayoutType layout = LayoutType.BALANCED_HORIZONTAL;
    public LineStyle lineStyle = LineStyle.BEZIER;
    public long updatedAt = System.currentTimeMillis();
    public float density;
    public MindDocument(MindNode root) { this.root = root; }
    public MindDocument copy() {
        MindDocument copy = new MindDocument(root.copy(false));
        copy.id = id; copy.layout = layout; copy.lineStyle = lineStyle; copy.updatedAt = updatedAt; copy.density = density;
        return copy;
    }
    public static MindDocument welcome() {
        MindNode root = new MindNode("我的思维导图");
        MindNode ideas = new MindNode("捕捉灵感");
        ideas.addChild(new MindNode("双击节点编辑文字"));
        ideas.addChild(new MindNode("长按节点拖动分支"));
        MindNode organize = new MindNode("梳理思路");
        organize.addChild(new MindNode("添加子主题与同级主题"));
        organize.addChild(new MindNode("折叠、搜索与撤销"));
        MindNode share = new MindNode("保存与分享");
        share.addChild(new MindNode("内容自动保存到本机"));
        share.addChild(new MindNode("导出 JSON、Markdown 或图片"));
        root.addChild(ideas); root.addChild(organize); root.addChild(share);
        return new MindDocument(root);
    }
}
