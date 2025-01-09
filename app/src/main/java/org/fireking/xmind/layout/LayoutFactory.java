package org.fireking.xmind.layout;

import org.fireking.xmind.LayoutType;

public class LayoutFactory {
    private final float horizontalSpacing;
    private final float verticalSpacing;

    public LayoutFactory(float horizontalSpacing, float verticalSpacing) {
        this.horizontalSpacing = horizontalSpacing;
        this.verticalSpacing = verticalSpacing;
    }

    public LayoutStrategy createLayout(LayoutType type) {
        switch (type) {
            case HORIZONTAL:
                return new HorizontalLayoutStrategy(horizontalSpacing, verticalSpacing);
            case VERTICAL_DOWN:
                return new VerticalLayoutStrategy(horizontalSpacing, verticalSpacing, false);
            case VERTICAL_UP:
                return new VerticalLayoutStrategy(horizontalSpacing, verticalSpacing, true);
            case RADIAL_CLOCKWISE:
                return new RadialLayoutStrategy(horizontalSpacing, verticalSpacing, false);
            case RADIAL_ANTICLOCKWISE:
                return new RadialLayoutStrategy(horizontalSpacing, verticalSpacing, true);
            case TREE:
                return new TreeLayoutStrategy(horizontalSpacing, verticalSpacing);
            case BALANCED_HORIZONTAL:
                return new BalancedLayoutStrategy(horizontalSpacing, verticalSpacing, true);
            case BALANCED_VERTICAL:
                return new BalancedLayoutStrategy(horizontalSpacing, verticalSpacing, false);
            default:
                return new HorizontalLayoutStrategy(horizontalSpacing, verticalSpacing);
        }
    }
} 