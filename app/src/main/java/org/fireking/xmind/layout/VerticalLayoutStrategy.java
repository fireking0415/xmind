package org.fireking.xmind.layout;
import org.fireking.xmind.LayoutType;
import org.fireking.xmind.MindNode;
public class VerticalLayoutStrategy implements LayoutStrategy {
    private final LayoutEngine engine;
    private final boolean upward;
    public VerticalLayoutStrategy(float horizontalSpacing, float verticalSpacing, boolean upward) {
        engine = new LayoutEngine(horizontalSpacing, verticalSpacing); this.upward = upward;
    }
    @Override public void layout(MindNode root, float x, float y, float width, float height) {
        engine.layout(root, upward ? LayoutType.VERTICAL_UP : LayoutType.VERTICAL_DOWN, x, y);
    }
}
