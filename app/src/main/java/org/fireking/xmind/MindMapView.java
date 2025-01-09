package org.fireking.xmind;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;

import org.fireking.xmind.layout.LayoutFactory;
import org.fireking.xmind.layout.LayoutStrategy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MindMapView extends View {
    private MindNode rootNode;
    private Paint linePaint;
    private ScaleGestureDetector scaleDetector;
    private GestureDetector gestureDetector;
    private Paint textPaint;
    private Path path;
    private Paint shadowPaint;
    private RectF nodeRect;
    private static final float NODE_PADDING = 30f;     // 增加内边距
    private static final float CORNER_RADIUS = 25f;    // 增加圆角
    private static final float ROOT_TEXT_SIZE = 50f;   // 根节点文字大小
    private static final float L1_TEXT_SIZE = 40f;     // 一级节点文字大小
    private static final float L2_TEXT_SIZE = 35f;     // 二级节点文字大小
    private static final float L3_TEXT_SIZE = 30f;     // 三级节点文字大小

    private static final int COLOR_ROOT = 0xFF5C6BC0;      // 靛蓝色根节点
    private static final int COLOR_LEVEL1 = 0xFF66BB6A;    // 绿色一级节点
    private static final int COLOR_LEVEL2 = 0xFFFF7043;    // 橙色二级节点
    private static final int COLOR_LEVEL3 = 0xFFEC407A;    // 粉色三级节点
    private static final int COLOR_TEXT = 0xFFFFFFFF;      // 白色文字
    private static final int COLOR_LINE = 0x99FFFFFF;      // 半透明白色连接线
    private MindNode selectedNode = null;  // 当前选中的节点
    private float lastTouchX, lastTouchY;  // 上次触摸位置
    private boolean isDragging = false;    // 是否正在拖动
    private static final float TOUCH_TOLERANCE = 30f; // 触摸判定范围
    private float scaleFactor = 1.0f;         // 缩放比例
    private float viewportX = 0f, viewportY = 0f;  // 视图偏移量
    private RectF viewBounds;                 // 视图边界
    private ValueAnimator currentAnimator;    // 动画对象
    private static final float MIN_SCALE = 0.5f;
    private static final float MAX_SCALE = 2.0f;
    private LayoutType currentLayout = LayoutType.HORIZONTAL;
    private static final float MIN_SPACING = 10f;        // 最小间距
    private static float HORIZONTAL_LEVEL_SPACING = 300f; // 默认水平间距
    private static float VERTICAL_LEVEL_SPACING = 150f;   // 默认垂直间距

    private final List<NodeEventListener> listeners = new ArrayList<>();
    private final LayoutFactory layoutFactory;
    private OnNodeClickListener onNodeClickListener; // 保留旧的监听器以保持兼容性

    // 添加连接点的常量
    private static final float CONNECTION_DOT_RADIUS = 4f;  // 连接点圆点半径
    private static final int CONNECTION_DOT_COLOR = 0xFF42A5F5;  // 连接点颜色
    private Paint connectionDotPaint;  // 连接点画笔

    public interface NodeEventListener {
        void onNodeClick(MindNode node);

        void onNodeDrag(MindNode node, float dx, float dy);
    }

    public void addNodeEventListener(NodeEventListener listener) {
        listeners.add(listener);
    }

    public void removeNodeEventListener(NodeEventListener listener) {
        listeners.remove(listener);
    }

    private void notifyNodeClick(MindNode node) {
        for (NodeEventListener listener : listeners) {
            listener.onNodeClick(node);
        }
    }

    // 添加节点点击监听器接口
    public interface OnNodeClickListener {
        void onNodeClick(MindNode node);
    }

    // 设置节点点击监听器
    public void setOnNodeClickListener(OnNodeClickListener listener) {
        this.onNodeClickListener = listener;
    }

    // 添加选中节点的边框颜色常量
    private static final int COLOR_SELECTED_BORDER = 0xFF42A5F5;  // 蓝色选中边框
    private static final float SELECTED_BORDER_WIDTH = 4f;        // 边框宽度
    private static final float SELECTED_BORDER_PADDING = 4f;      // 边框内边距

    // 添加缺失的常量
    private static final float SHADOW_RADIUS = 15f;        // 阴影半径
    private static final float SHADOW_DX = 0f;             // 阴影X偏移
    private static final float SHADOW_DY = 8f;             // 阴影Y偏移
    private static final int SHADOW_COLOR = 0x40000000;    // 阴影颜色
    private static final float LINE_WIDTH = 3f;            // 连接线宽度
    private static final float LINE_ALPHA = 0.6f;          // 连接线透明度

    private LineStyle lineStyle = LineStyle.BEZIER;  // 默认使用贝塞尔曲线

    // 修改 getter 和 setter 方法
    public LineStyle getLineStyle() {
        return lineStyle;
    }

    public void setLineStyle(LineStyle style) {
        if (this.lineStyle != style) {
            this.lineStyle = style;
            invalidate();  // 确保重绘
        }
    }

    // 修改手势监听器实现
    private final GestureDetector.SimpleOnGestureListener gestureListener = new GestureDetector.SimpleOnGestureListener() {
        @Override
        public boolean onDown(MotionEvent e) {
            // 转换触摸坐标
            float[] point = transformPoint(e.getX(), e.getY());
            selectedNode = findTouchedNode(rootNode, point[0], point[1]);
            lastTouchX = e.getX();
            lastTouchY = e.getY();
            return true;
        }

        @Override
        public boolean onScroll(MotionEvent e1, @NonNull MotionEvent e2, float distanceX, float distanceY) {
            if (selectedNode != null) {
                isDragging = true;
                // 计算实际移动距离（考虑缩放）
                float dx = (e2.getX() - lastTouchX) / scaleFactor;
                float dy = (e2.getY() - lastTouchY) / scaleFactor;

                selectedNode.setX(selectedNode.getX() + dx);
                selectedNode.setY(selectedNode.getY() + dy);

                lastTouchX = e2.getX();
                lastTouchY = e2.getY();

                invalidate();
                return true;
            }
            return false;
        }

        @Override
        public boolean onSingleTapUp(@NonNull MotionEvent e) {
            if (!isDragging) {
                float[] point = transformPoint(e.getX(), e.getY());
                MindNode clickedNode = findTouchedNode(rootNode, point[0], point[1]);

                if (clickedNode != null) {
                    selectedNode = clickedNode;
                    invalidate();

                    // 调用 performClick 而不是直接处理点击事件
                    performClick();
                    return true;
                } else {
                    selectedNode = null;
                    invalidate();
                }
            }
            return false;
        }
    };

    // 构造函数
    public MindMapView(Context context) {
        super(context);
        layoutFactory = new LayoutFactory(HORIZONTAL_LEVEL_SPACING, VERTICAL_LEVEL_SPACING);
        init();
    }

    public MindMapView(Context context, AttributeSet attrs) {
        super(context, attrs);
        layoutFactory = new LayoutFactory(HORIZONTAL_LEVEL_SPACING, VERTICAL_LEVEL_SPACING);
        init();
    }

    public MindMapView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        layoutFactory = new LayoutFactory(HORIZONTAL_LEVEL_SPACING, VERTICAL_LEVEL_SPACING);
        init();
    }

    private void init() {
        // 初始化画笔
        Paint nodePaint = new Paint();
        nodePaint.setAntiAlias(true);
        nodePaint.setStyle(Paint.Style.FILL);
        nodePaint.setColor(0xFFFFFFFF); // 白色背景

        linePaint = new Paint();
        linePaint.setAntiAlias(true);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(LINE_WIDTH);
        linePaint.setColor(COLOR_LINE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setAlpha((int) (255 * LINE_ALPHA));

        // 初始化手势检测器
        scaleDetector = new ScaleGestureDetector(getContext(), new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(@NonNull ScaleGestureDetector detector) {
                float oldScale = scaleFactor;
                scaleFactor *= detector.getScaleFactor();
                scaleFactor = Math.max(MIN_SCALE, Math.min(scaleFactor, MAX_SCALE));

                // 调整缩放中心点
                float focusX = detector.getFocusX();
                float focusY = detector.getFocusY();

                // 计算缩放补偿
                float scaleDiff = scaleFactor / oldScale;
                viewportX += (focusX - viewportX) * (1 - scaleDiff);
                viewportY += (focusY - viewportY) * (1 - scaleDiff);

                invalidate();
                return true;
            }
        });

        gestureDetector = new GestureDetector(getContext(), gestureListener);

        // 添加阴影画笔
        shadowPaint = new Paint();
        shadowPaint.setAntiAlias(true);
        shadowPaint.setStyle(Paint.Style.FILL);
        shadowPaint.setShadowLayer(SHADOW_RADIUS, SHADOW_DX, SHADOW_DY, SHADOW_COLOR);

        // 修改文字画笔
        textPaint = new Paint();
        textPaint.setAntiAlias(true);
        textPaint.setColor(COLOR_TEXT);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        nodeRect = new RectF();

        // 确保view能够绘制阴影
        setLayerType(LAYER_TYPE_SOFTWARE, null);

        path = new Path();

        viewBounds = new RectF();

        // 设置可点击和可获得焦点
        setClickable(true);
        setFocusable(true);

        // 初始化连接点画笔
        connectionDotPaint = new Paint();
        connectionDotPaint.setAntiAlias(true);
        connectionDotPaint.setStyle(Paint.Style.FILL);
        connectionDotPaint.setColor(CONNECTION_DOT_COLOR);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        // 更新视图边界
        viewBounds.set(0, 0, w, h);
        // 初始化时自动布局并居中
        post(() -> {
            autoLayout();
            centerContent();
        });
    }

    @Override
    protected void onDraw(Canvas canvas) {
        // 应用视图变换
        canvas.save();
        canvas.translate(viewportX, viewportY);
        canvas.scale(scaleFactor, scaleFactor);

        if (rootNode != null) {
            drawNode(canvas, rootNode);
        }

        canvas.restore();
    }

    private void drawNode(Canvas canvas, MindNode node) {
        float x = node.getX();
        float y = node.getY();
        String content = node.getContent();

        // 根据层级设置文字大小
        switch (node.getLevel()) {
            case 0:
                textPaint.setTextSize(ROOT_TEXT_SIZE);
                break;
            case 1:
                textPaint.setTextSize(L1_TEXT_SIZE);
                break;
            case 2:
                textPaint.setTextSize(L2_TEXT_SIZE);
                break;
            default:
                textPaint.setTextSize(L3_TEXT_SIZE);
                break;
        }

        // 计算文字尺寸
        Paint.FontMetrics fontMetrics = textPaint.getFontMetrics();
        float textWidth = textPaint.measureText(content);
        float textHeight = fontMetrics.bottom - fontMetrics.top;

        // 计算节点矩形区域
        float rectWidth = textWidth + NODE_PADDING * 2;
        float rectHeight = textHeight + NODE_PADDING * 2;
        nodeRect.set(
                x - rectWidth / 2,
                y - rectHeight / 2,
                x + rectWidth / 2,
                y + rectHeight / 2
        );

        // 根据层级设置颜色
        int color;
        switch (node.getLevel()) {
            case 0:
                color = COLOR_ROOT;
                break;
            case 1:
                color = COLOR_LEVEL1;
                break;
            case 2:
                color = COLOR_LEVEL2;
                break;
            default:
                color = COLOR_LEVEL3;
                break;
        }
        shadowPaint.setColor(color);

        // 绘制节点背景时添加渐变效果
        int baseColor = getNodeColor(node.getLevel());
        int darkColor = getDarkerColor(baseColor);

        LinearGradient gradient = new LinearGradient(
                nodeRect.left, nodeRect.top,
                nodeRect.right, nodeRect.bottom,
                baseColor, darkColor,
                Shader.TileMode.CLAMP
        );

        shadowPaint.setShader(gradient);
        canvas.drawRoundRect(nodeRect, CORNER_RADIUS, CORNER_RADIUS, shadowPaint);
        shadowPaint.setShader(null);

        // 绘制文字时添加描边效果
        textPaint.setStyle(Paint.Style.FILL_AND_STROKE);
        textPaint.setStrokeWidth(1f);
        canvas.drawText(content, x, y - (fontMetrics.top + fontMetrics.bottom) / 2, textPaint);

        // 如果是选中的节点，绘制选中效果
        if (node == selectedNode) {
            // 创建选中效果的矩形，比节点稍大
            RectF selectedRect = new RectF(
                    nodeRect.left - SELECTED_BORDER_PADDING,
                    nodeRect.top - SELECTED_BORDER_PADDING,
                    nodeRect.right + SELECTED_BORDER_PADDING,
                    nodeRect.bottom + SELECTED_BORDER_PADDING
            );

            // 绘制选中边框
            Paint selectedPaint = new Paint(shadowPaint);
            selectedPaint.setStyle(Paint.Style.STROKE);
            selectedPaint.setStrokeWidth(SELECTED_BORDER_WIDTH);
            selectedPaint.setColor(COLOR_SELECTED_BORDER);
            selectedPaint.setPathEffect(null);
            selectedPaint.setShadowLayer(0, 0, 0, 0); // 移除阴影效果

            canvas.drawRoundRect(selectedRect, CORNER_RADIUS + SELECTED_BORDER_PADDING,
                    CORNER_RADIUS + SELECTED_BORDER_PADDING, selectedPaint);
        }

        // 绘制连接线和子节点
        if (node.getChildren() != null) {
            for (MindNode child : node.getChildren()) {
                drawConnection(canvas, node, child);
                drawNode(canvas, child);
            }
        }
    }

    // 修改连接线绘制方法
    private void drawConnection(Canvas canvas, MindNode start, MindNode end) {
        // 获取节点的实际边界
        RectF startBounds = getNodeBounds(start);
        RectF endBounds = getNodeBounds(end);
        
        // 计算连接点
        float[] points = calculateConnectionPoints(startBounds, endBounds);
        float startX = points[0];
        float startY = points[1];
        float endX = points[2];
        float endY = points[3];

        // 绘制连接线
        path.reset();
        if (lineStyle == LineStyle.STRAIGHT) {
            // 直线连接
            path.moveTo(startX, startY);
            path.lineTo(endX, endY);
        } else {
            // 贝塞尔曲线连接
            float dx = endX - startX;
            float dy = endY - startY;
            float distance = (float) Math.hypot(dx, dy);
            float controlDistance = distance * 0.5f;
            
            float controlX1, controlY1, controlX2, controlY2;
            
            if (Math.abs(dx) > Math.abs(dy)) {
                // 水平方向的连接
                controlX1 = startX + (dx > 0 ? controlDistance : -controlDistance);
                controlY1 = startY;
                controlX2 = endX + (dx > 0 ? -controlDistance : controlDistance);
                controlY2 = endY;
            } else {
                // 垂直方向的连接
                controlX1 = startX;
                controlY1 = startY + (dy > 0 ? controlDistance : -controlDistance);
                controlX2 = endX;
                controlY2 = endY + (dy > 0 ? -controlDistance : controlDistance);
            }
            
            path.moveTo(startX, startY);
            path.cubicTo(controlX1, controlY1, controlX2, controlY2, endX, endY);
        }

        // 绘制连接线
        canvas.drawPath(path, linePaint);

        // 只绘制起点和终点的小圆点
        canvas.drawCircle(startX, startY, CONNECTION_DOT_RADIUS, connectionDotPaint);
        canvas.drawCircle(endX, endY, CONNECTION_DOT_RADIUS, connectionDotPaint);
    }

    private float[] calculateConnectionPoints(RectF parent, RectF child) {
        float[] points = new float[4];
        
        // 计算节点中心点
        float parentCenterX = parent.centerX();
        float parentCenterY = parent.centerY();
        float childCenterX = child.centerX();
        float childCenterY = child.centerY();
        
        // 计算节点间的方向向量
        float dx = childCenterX - parentCenterX;
        float dy = childCenterY - parentCenterY;
        
        // 根据节点位置关系确定连接点
        if (Math.abs(dx) > Math.abs(dy)) {
            // 水平方向连接
            if (dx > 0) {
                // 子节点在右边
                points[0] = parent.right;
                points[2] = child.left;
            } else {
                // 子节点在左边
                points[0] = parent.left;
                points[2] = child.right;
            }
            // Y坐标使用中心点
            points[1] = parentCenterY;
            points[3] = childCenterY;
        } else {
            // 垂直方向连接
            if (dy > 0) {
                // 子节点在下方
                points[1] = parent.bottom;
                points[3] = child.top;
            } else {
                // 子节点在上方
                points[1] = parent.top;
                points[3] = child.bottom;
            }
            // X坐标使用中心点
            points[0] = parentCenterX;
            points[2] = childCenterX;
        }
        
        return points;
    }

    // 查找触摸点所在的节点
    private MindNode findTouchedNode(MindNode node, float x, float y) {
        if (node == null) return null;

        // 计算节点区域
        Paint.FontMetrics fontMetrics = textPaint.getFontMetrics();
        float textWidth = textPaint.measureText(node.getContent());
        float textHeight = fontMetrics.bottom - fontMetrics.top;
        float rectWidth = textWidth + NODE_PADDING * 2;
        float rectHeight = textHeight + NODE_PADDING * 2;

        RectF nodeRect = new RectF(
                node.getX() - rectWidth / 2,
                node.getY() - rectHeight / 2,
                node.getX() + rectWidth / 2,
                node.getY() + rectHeight / 2
        );

        // 检查点击是否在节点区域内
        if (nodeRect.contains(x, y)) {
            return node;
        }

        // 递归检查子节点
        if (node.getChildren() != null) {
            for (MindNode child : node.getChildren()) {
                MindNode touched = findTouchedNode(child, x, y);
                if (touched != null) {
                    return touched;
                }
            }
        }

        return null;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // 处理缩放事件
        boolean handled = scaleDetector.onTouchEvent(event);

        // 如果不是缩放操作，则处理拖动和点击
        if (!scaleDetector.isInProgress()) {
            handled |= gestureDetector.onTouchEvent(event);

            // 处理触摸事件结束
            if (event.getAction() == MotionEvent.ACTION_UP ||
                    event.getAction() == MotionEvent.ACTION_CANCEL) {
                isDragging = false;
                selectedNode = null;
            }
        }

        return handled || super.onTouchEvent(event);
    }

    // 设置根节点的方法
    public void setRootNode(MindNode node) {
        this.rootNode = node;
        invalidate();
    }

    // 修改拖动处理
    private void moveNode(MindNode node, float dx, float dy) {
        float newX = node.getX() + dx;
        float newY = node.getY() + dy;

        // 检查边界
        float margin = 50f; // 边界留白
        newX = Math.max(margin, Math.min(newX, viewBounds.width() - margin));
        newY = Math.max(margin, Math.min(newY, viewBounds.height() - margin));

        // 检查与其他节点的碰撞
        if (!checkCollision(node, newX, newY)) {
            // 使用动画移动到新位置
            animateNodeMove(node, newX, newY);
        }
    }

    // 节点碰撞检测
    private boolean checkCollision(MindNode node, float newX, float newY) {
        if (rootNode == null) return false;
        return checkCollisionRecursive(rootNode, node, newX, newY);
    }

    private boolean checkCollisionRecursive(MindNode current, MindNode moving, float newX, float newY) {
        if (current == moving) return false;

        // 计算两个节点的边界
        RectF currentBounds = getNodeBounds(current);
        RectF newBounds = new RectF(
                newX - NODE_PADDING,
                newY - NODE_PADDING,
                newX + NODE_PADDING,
                newY + NODE_PADDING
        );

        // 检查碰撞
        if (RectF.intersects(currentBounds, newBounds)) {
            return true;
        }

        // 递归检查子节点
        if (current.getChildren() != null) {
            for (MindNode child : current.getChildren()) {
                if (checkCollisionRecursive(child, moving, newX, newY)) {
                    return true;
                }
            }
        }

        return false;
    }

    // 获取节点边界
    private RectF getNodeBounds(MindNode node) {
        // 计算文字尺寸
        textPaint.setTextSize(getTextSizeForLevel(node.getLevel()));
        float textWidth = textPaint.measureText(node.getContent());
        Paint.FontMetrics fontMetrics = textPaint.getFontMetrics();
        float textHeight = fontMetrics.bottom - fontMetrics.top;
        
        // 计算节点矩形区域
        float rectWidth = textWidth + NODE_PADDING * 2;
        float rectHeight = textHeight + NODE_PADDING * 2;
        
        return new RectF(
            node.getX() - rectWidth / 2,
            node.getY() - rectHeight / 2,
            node.getX() + rectWidth / 2,
            node.getY() + rectHeight / 2
        );
    }

    private float getTextSizeForLevel(int level) {
        switch (level) {
            case 0:
                return ROOT_TEXT_SIZE;
            case 1:
                return L1_TEXT_SIZE;
            case 2:
                return L2_TEXT_SIZE;
            default:
                return L3_TEXT_SIZE;
        }
    }

    // 节点移动动画
    private void animateNodeMove(final MindNode node, float targetX, float targetY) {
        if (currentAnimator != null) {
            currentAnimator.cancel();
        }

        float startX = node.getX();
        float startY = node.getY();

        currentAnimator = ValueAnimator.ofFloat(0f, 1f);
        currentAnimator.setDuration(200);
        currentAnimator.setInterpolator(new DecelerateInterpolator());

        currentAnimator.addUpdateListener(animation -> {
            float fraction = animation.getAnimatedFraction();
            node.setX(startX + (targetX - startX) * fraction);
            node.setY(startY + (targetY - startY) * fraction);
            invalidate();
        });

        currentAnimator.start();
    }

    // 添加内容居中方法
    private void centerContent() {
        if (rootNode == null) return;

        // 计算所有节点的边界
        RectF contentBounds = calculateContentBounds();

        // 计算需要的偏移量使内容居中
        float dx = viewBounds.centerX() - contentBounds.centerX();
        float dy = viewBounds.centerY() - contentBounds.centerY();

        // 移动所有节点
        moveAllNodes(dx, dy);

        // 重置视图变换
        scaleFactor = 1.0f;
        viewportX = 0;
        viewportY = 0;

        invalidate();
    }

    // 计算所有节点的边界
    private RectF calculateContentBounds() {
        RectF bounds = new RectF();
        if (rootNode != null) {
            calculateNodeBounds(rootNode, bounds);
        }
        return bounds;
    }

    private void calculateNodeBounds(MindNode node, RectF bounds) {
        // 获取当前节点的边界
        RectF nodeBounds = getNodeBounds(node);

        // 第一个节点或边界扩展
        if (bounds.isEmpty()) {
            bounds.set(nodeBounds);
        } else {
            bounds.union(nodeBounds);
        }

        // 递归计算子节点的边界
        if (node.getChildren() != null) {
            for (MindNode child : node.getChildren()) {
                calculateNodeBounds(child, bounds);
            }
        }
    }

    // 移动所有节点
    private void moveAllNodes(float dx, float dy) {
        if (rootNode != null) {
            moveNodeAndChildren(rootNode, dx, dy);
        }
    }

    private void moveNodeAndChildren(MindNode node, float dx, float dy) {
        // 移动当前节点
        node.setX(node.getX() + dx);
        node.setY(node.getY() + dy);

        // 递归移动子节点
        if (node.getChildren() != null) {
            for (MindNode child : node.getChildren()) {
                moveNodeAndChildren(child, dx, dy);
            }
        }
    }

    // 修改布局切换方法
    public void switchLayout(LayoutType layoutType) {
        this.currentLayout = layoutType;
        // 重置缩放和偏移
        scaleFactor = 1.0f;
        viewportX = 0;
        viewportY = 0;

        // 使用布局策略
        LayoutStrategy strategy = layoutFactory.createLayout(layoutType);
        strategy.layout(rootNode, viewBounds.centerX(), viewBounds.centerY(),
                viewBounds.width() * 0.8f, viewBounds.height() * 0.8f);

        // 居中显示
        centerContent();
        invalidate();
    }

    // 添加间距调整方法
    private void adjustSpacing(float availableWidth, float availableHeight) {
        // 计算节点数量
        Map<Integer, List<MindNode>> levelMap = new HashMap<>();
        calculateLevels(rootNode, 0, levelMap);

        // 找出最大层级数和每层最大节点数
        int maxLevel = 0;
        int maxNodesInLevel = 0;
        for (Map.Entry<Integer, List<MindNode>> entry : levelMap.entrySet()) {
            maxLevel = Math.max(maxLevel, entry.getKey());
            maxNodesInLevel = Math.max(maxNodesInLevel, entry.getValue().size());
        }

        // 计算合适的间距
        float horizontalSpacing = Math.max(MIN_SPACING,
                Math.min(HORIZONTAL_LEVEL_SPACING, availableWidth / (maxLevel + 1)));
        float verticalSpacing = Math.max(MIN_SPACING,
                Math.min(VERTICAL_LEVEL_SPACING, availableHeight / (maxNodesInLevel + 1)));

        // 更新间距
        HORIZONTAL_LEVEL_SPACING = horizontalSpacing;
        VERTICAL_LEVEL_SPACING = verticalSpacing;
    }

    // 修改自动布局方法
    public void autoLayout() {
        if (rootNode == null) return;

        // 获取可用空间
        float availableWidth = viewBounds.width() * 0.8f;  // 留出边距
        float availableHeight = viewBounds.height() * 0.8f;

        // 调整间距
        adjustSpacing(availableWidth, availableHeight);

        switch (currentLayout) {
            case HORIZONTAL:
                applyHorizontalLayout();
                break;
            case VERTICAL_DOWN:
                applyVerticalLayout(false);
                break;
            case VERTICAL_UP:
                applyVerticalLayout(true);
                break;
            case RADIAL_CLOCKWISE:
                applyRadialLayout(false);
                break;
            case RADIAL_ANTICLOCKWISE:
                applyRadialLayout(true);
                break;
            case TREE:
                applyTreeLayout();
                break;
            case BALANCED_HORIZONTAL:
                applyBalancedLayout(true);
                break;
            case BALANCED_VERTICAL:
                applyBalancedLayout(false);
                break;
        }

        // 布局后居中显示
        centerContent();
    }

    private void calculateLevels(MindNode node, int level, Map<Integer, List<MindNode>> levelMap) {
        if (node == null) return;

        levelMap.computeIfAbsent(level, k -> new ArrayList<>()).add(node);

        if (node.getChildren() != null) {
            for (MindNode child : node.getChildren()) {
                calculateLevels(child, level + 1, levelMap);
            }
        }
    }

    // 添加坐标转换方法
    private float[] transformPoint(float x, float y) {
        // 将触摸坐标转换为视图坐标系
        float[] point = new float[2];
        // 减去视图偏移量
        point[0] = (x - viewportX) / scaleFactor;
        point[1] = (y - viewportY) / scaleFactor;
        return point;
    }

    // 水平布局
    private void applyHorizontalLayout() {
        float centerX = viewBounds.width() / 2;
        float centerY = viewBounds.height() / 2;

        // 放置根节点
        rootNode.setX(centerX);
        rootNode.setY(centerY);

        // 计算每个层级的节点
        Map<Integer, List<MindNode>> levelMap = new HashMap<>();
        calculateLevels(rootNode, 0, levelMap);

        // 布局每一层的节点
        for (Map.Entry<Integer, List<MindNode>> entry : levelMap.entrySet()) {
            int level = entry.getKey();
            if (level == 0) continue; // 跳过根节点

            List<MindNode> nodes = entry.getValue();
            float totalHeight = (nodes.size() - 1) * VERTICAL_LEVEL_SPACING;
            float startY = centerY - totalHeight / 2;

            // 左右分布
            float x;
            if (level % 2 == 1) {
                // 奇数层级放在右边
                x = centerX + (level * HORIZONTAL_LEVEL_SPACING);
            } else {
                // 偶数层级放在左边
                x = centerX - (level * HORIZONTAL_LEVEL_SPACING);
            }

            // 布局节点
            for (int i = 0; i < nodes.size(); i++) {
                MindNode node = nodes.get(i);
                float y = startY + (i * VERTICAL_LEVEL_SPACING);
                node.setX(x);
                node.setY(y);
            }
        }
        invalidate();
    }

    // 垂直布局
    private void applyVerticalLayout(boolean upward) {
        float centerX = viewBounds.width() / 2;
        float startY = upward ? viewBounds.height() * 0.9f : viewBounds.height() * 0.1f;

        // 放置根节点
        rootNode.setX(centerX);
        rootNode.setY(startY);

        // 计算每个层级的节点
        Map<Integer, List<MindNode>> levelMap = new HashMap<>();
        calculateLevels(rootNode, 0, levelMap);

        // 布局每一层的节点
        for (Map.Entry<Integer, List<MindNode>> entry : levelMap.entrySet()) {
            int level = entry.getKey();
            if (level == 0) continue;

            List<MindNode> nodes = entry.getValue();
            float totalWidth = (nodes.size() - 1) * HORIZONTAL_LEVEL_SPACING;
            float startX = centerX - totalWidth / 2;

            // 根据方向计算Y坐标
            float y = upward
                    ? startY - (level * VERTICAL_LEVEL_SPACING)  // 向上布局
                    : startY + (level * VERTICAL_LEVEL_SPACING); // 向下布局

            // 布局节点
            for (int i = 0; i < nodes.size(); i++) {
                MindNode node = nodes.get(i);
                float x = startX + (i * HORIZONTAL_LEVEL_SPACING);
                node.setX(x);
                node.setY(y);
            }
        }
        invalidate();
    }

    // 辐射布局
    private void applyRadialLayout(boolean anticlockwise) {
        float centerX = viewBounds.width() / 2;
        float centerY = viewBounds.height() / 2;

        // 放置根节点
        rootNode.setX(centerX);
        rootNode.setY(centerY);

        // 计算每个层级的节点
        Map<Integer, List<MindNode>> levelMap = new HashMap<>();
        calculateLevels(rootNode, 0, levelMap);

        // 布局每一层的节点
        for (Map.Entry<Integer, List<MindNode>> entry : levelMap.entrySet()) {
            int level = entry.getKey();
            if (level == 0) continue;

            List<MindNode> nodes = entry.getValue();
            float radius = level * HORIZONTAL_LEVEL_SPACING;

            // 布局节点
            for (int i = 0; i < nodes.size(); i++) {
                MindNode node = nodes.get(i);
                // 显式转换为 float
                float angle = anticlockwise
                        ? (float) (-i * 2.0f * Math.PI / nodes.size())
                        : (float) (i * 2.0f * Math.PI / nodes.size());

                angle += (float) (Math.PI / 2);

                float x = centerX + (float) (radius * Math.cos(angle));
                float y = centerY - (float) (radius * Math.sin(angle));
                node.setX(x);
                node.setY(y);
            }
        }
        invalidate();
    }

    // 树形布局
    private void applyTreeLayout() {
        float centerX = viewBounds.width() / 2;
        float startY = viewBounds.height() * 0.1f;

        // 放置根节点
        rootNode.setX(centerX);
        rootNode.setY(startY);

        // 计算每个层级的节点数量，用于确定合适的间距
        Map<Integer, List<MindNode>> levelMap = new HashMap<>();
        calculateLevels(rootNode, 0, levelMap);

        // 找出节点最多的层级，用于计算最小间距
        int maxNodesInLevel = 0;
        for (List<MindNode> nodes : levelMap.values()) {
            maxNodesInLevel = Math.max(maxNodesInLevel, nodes.size());
        }

        // 计算合适的水平间距
        float horizontalSpacing = Math.min(
                HORIZONTAL_LEVEL_SPACING,
                (viewBounds.width() * 0.8f) / maxNodesInLevel
        );

        // 递归布局子节点
        layoutTreeNode(rootNode, centerX, startY, viewBounds.width() * 0.8f, horizontalSpacing);

        // 不要忘记调用 invalidate()
        invalidate();
    }

    private void layoutTreeNode(MindNode node, float x, float y, float availableWidth, float horizontalSpacing) {
        if (node.getChildren() == null || node.getChildren().isEmpty()) {
            return;
        }

        List<MindNode> children = node.getChildren();
        int childCount = children.size();

        // 计算子节点的总宽度
        float totalWidth = (childCount - 1) * horizontalSpacing;

        // 计算第一个子节点的起始X坐标
        float startX = x - (totalWidth / 2);
        float childY = y + VERTICAL_LEVEL_SPACING;

        // 布局所有子节点
        for (int i = 0; i < childCount; i++) {
            MindNode child = children.get(i);
            float childX = startX + (i * horizontalSpacing);

            // 设置子节点位置
            child.setX(childX);
            child.setY(childY);

            // 递归布局子节点的子节点
            // 对于每一层，可用宽度稍微减小，以确保子树不会过于展开
            float nextAvailableWidth = horizontalSpacing * 0.9f * childCount;
            layoutTreeNode(child, childX, childY, nextAvailableWidth, horizontalSpacing * 0.9f);
        }
    }

    // 添加均匀布局方法
    private void applyBalancedLayout(boolean horizontal) {
        float centerX = viewBounds.width() / 2;
        float centerY = viewBounds.height() / 2;

        // 放置根节点
        rootNode.setX(centerX);
        rootNode.setY(centerY);

        // 计算每个层级的节点
        Map<Integer, List<MindNode>> levelMap = new HashMap<>();
        calculateLevels(rootNode, 0, levelMap);

        // 将子树分成左右或上下两部分
        if (rootNode.getChildren() != null && !rootNode.getChildren().isEmpty()) {
            List<MindNode> firstLevelNodes = rootNode.getChildren();
            int midPoint = firstLevelNodes.size() / 2;

            // 分别处理两边的子树
            for (int i = 0; i < firstLevelNodes.size(); i++) {
                MindNode firstLevelNode = firstLevelNodes.get(i);
                boolean isFirstHalf = i < midPoint;

                // 计算每个一级节点的子树节点总数
                int subtreeSize = calculateSubtreeSize(firstLevelNode);

                if (horizontal) {
                    // 水平布局：左右分布
                    float x = isFirstHalf ?
                            centerX - (HORIZONTAL_LEVEL_SPACING * (midPoint - i + 1)) :
                            centerX + (HORIZONTAL_LEVEL_SPACING * (i - midPoint + 1));

                    // 布局一级节点
                    firstLevelNode.setX(x);
                    firstLevelNode.setY(centerY);

                    // 布局子树
                    layoutSubtree(firstLevelNode, x, centerY, isFirstHalf, horizontal, subtreeSize);
                } else {
                    // 垂直布局：上下分布
                    float y = isFirstHalf ?
                            centerY - (VERTICAL_LEVEL_SPACING * (midPoint - i + 1)) :
                            centerY + (VERTICAL_LEVEL_SPACING * (i - midPoint + 1));

                    // 布局一级节点
                    firstLevelNode.setX(centerX);
                    firstLevelNode.setY(y);

                    // 布局子树
                    layoutSubtree(firstLevelNode, centerX, y, isFirstHalf, horizontal, subtreeSize);
                }
            }
        }

        invalidate();
    }

    // 计算子树大小
    private int calculateSubtreeSize(MindNode node) {
        if (node == null || node.getChildren() == null) {
            return 1;
        }
        int size = 1;
        for (MindNode child : node.getChildren()) {
            size += calculateSubtreeSize(child);
        }
        return size;
    }

    // 布局子树
    private void layoutSubtree(MindNode node, float parentX, float parentY,
                               boolean isFirstHalf, boolean horizontal, int subtreeSize) {
        if (node.getChildren() == null || node.getChildren().isEmpty()) {
            return;
        }

        List<MindNode> children = node.getChildren();
        float spacing = horizontal ? VERTICAL_LEVEL_SPACING : HORIZONTAL_LEVEL_SPACING;
        float levelSpacing = horizontal ? HORIZONTAL_LEVEL_SPACING : VERTICAL_LEVEL_SPACING;

        // 计算子节点分布范围
        float totalSpacing = spacing * (children.size() - 1);
        float startOffset = -totalSpacing / 2;

        for (int i = 0; i < children.size(); i++) {
            MindNode child = children.get(i);
            float offset = startOffset + (i * spacing);

            if (horizontal) {
                // 水平布局时的子节点位置
                float childX = parentX + (isFirstHalf ? -levelSpacing : levelSpacing);
                float childY = parentY + offset;
                child.setX(childX);
                child.setY(childY);
            } else {
                // 垂直布局时的子节点位置
                float childX = parentX + offset;
                float childY = parentY + (isFirstHalf ? -levelSpacing : levelSpacing);
                child.setX(childX);
                child.setY(childY);
            }

            // 递归布局子节点的子树
            int childSubtreeSize = calculateSubtreeSize(child);
            layoutSubtree(child, child.getX(), child.getY(), isFirstHalf, horizontal, childSubtreeSize);
        }
    }

    // 获取节点颜色
    private int getNodeColor(int level) {
        switch (level) {
            case 0:
                return COLOR_ROOT;
            case 1:
                return COLOR_LEVEL1;
            case 2:
                return COLOR_LEVEL2;
            default:
                return COLOR_LEVEL3;
        }
    }

    // 获取深色版本的颜色
    private int getDarkerColor(int color) {
        int a = Color.alpha(color);
        int r = Math.round(Color.red(color) * (float) 0.9);
        int g = Math.round(Color.green(color) * (float) 0.9);
        int b = Math.round(Color.blue(color) * (float) 0.9);
        return Color.argb(a,
                Math.min(r, 255),
                Math.min(g, 255),
                Math.min(b, 255));
    }

    @Override
    public boolean performClick() {
        // 调用父类的 performClick
        boolean handled = super.performClick();

        // 如果有选中的节点，触发点击事件
        if (selectedNode != null) {
            notifyNodeClick(selectedNode);
            if (onNodeClickListener != null) {
                onNodeClickListener.onNodeClick(selectedNode);
            }
            handled = true;
        }

        return handled;
    }
} 