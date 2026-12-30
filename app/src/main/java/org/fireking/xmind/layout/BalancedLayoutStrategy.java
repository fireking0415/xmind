package org.fireking.xmind.layout;
import org.fireking.xmind.LayoutType;
import org.fireking.xmind.MindNode;
public class BalancedLayoutStrategy implements LayoutStrategy {
    private final LayoutEngine engine;
    private final boolean horizontal;
    public BalancedLayoutStrategy(float horizontalSpacing, float verticalSpacing, boolean horizontal) {
        engine = new LayoutEngine(horizontalSpacing, verticalSpacing); this.horizontal = horizontal;
    }
    @Override public void layout(MindNode root, float x, float y, float width, float height) {
        engine.layout(root, horizontal ? LayoutType.BALANCED_HORIZONTAL : LayoutType.BALANCED_VERTICAL, x, y);
    }
}
