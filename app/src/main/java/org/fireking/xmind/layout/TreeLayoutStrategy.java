package org.fireking.xmind.layout;
import org.fireking.xmind.LayoutType;
import org.fireking.xmind.MindNode;
public class TreeLayoutStrategy implements LayoutStrategy {
    private final LayoutEngine engine;

    public TreeLayoutStrategy(float horizontalSpacing, float verticalSpacing) {
        engine = new LayoutEngine(horizontalSpacing, verticalSpacing);
    }
    @Override public void layout(MindNode root, float x, float y, float width, float height) {
        engine.layout(root, LayoutType.TREE, x, y);
    }
}
