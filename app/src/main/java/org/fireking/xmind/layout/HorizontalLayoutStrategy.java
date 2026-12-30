package org.fireking.xmind.layout;
import org.fireking.xmind.LayoutType;
import org.fireking.xmind.MindNode;
public class HorizontalLayoutStrategy implements LayoutStrategy {
    private final LayoutEngine engine;

    public HorizontalLayoutStrategy(float horizontalSpacing, float verticalSpacing) {
        engine = new LayoutEngine(horizontalSpacing, verticalSpacing);
    }
    @Override public void layout(MindNode root, float x, float y, float width, float height) {
        engine.layout(root, LayoutType.HORIZONTAL, x, y);
    }
}
