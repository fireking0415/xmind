package org.fireking.xmind.layout;
import org.fireking.xmind.LayoutType;
import org.fireking.xmind.MindNode;
public class RadialLayoutStrategy implements LayoutStrategy {
    private final LayoutEngine engine;
    private final boolean anticlockwise;
    public RadialLayoutStrategy(float horizontalSpacing, float verticalSpacing, boolean anticlockwise) {
        engine = new LayoutEngine(horizontalSpacing, verticalSpacing); this.anticlockwise = anticlockwise;
    }
    @Override public void layout(MindNode root, float x, float y, float width, float height) {
        engine.layout(root, anticlockwise ? LayoutType.RADIAL_ANTICLOCKWISE : LayoutType.RADIAL_CLOCKWISE, x, y);
    }
}
