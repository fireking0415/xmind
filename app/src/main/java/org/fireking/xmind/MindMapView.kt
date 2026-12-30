package org.fireking.xmind

import android.content.Context
import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.AttributeSet
import android.view.*
import org.fireking.xmind.editor.MindDocument
import org.fireking.xmind.layout.LayoutEngine
import kotlin.math.*

/** Canvas renderer; document mutations and history are owned by the editor. */
class MindMapView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null, style: Int = 0) : View(context, attrs, style) {
    interface EditorListener {
        fun onSelect(node: MindNode)
        fun onEdit(node: MindNode)
        fun onToggle(node: MindNode)
        fun onDragStart(node: MindNode)
        fun onDragEnd(node: MindNode)
        fun onViewportChanged(scale: Float)
    }
    var listener: EditorListener? = null
    private var document: MindDocument? = null
    private var selectedId: String? = null
    private var searchIds = emptySet<String>()
    private val density = resources.displayMetrics.density
    private fun dp(value: Float) = value * density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val texts = mutableMapOf<String, StaticLayout>()
    private val visible = mutableListOf<MindNode>()
    private val colors = mutableMapOf<String, Int>()
    private val branchColors = intArrayOf(0xff3a8b7b.toInt(), 0xffd18c4e.toInt(), 0xff7788bb.toInt(), 0xffb87587.toInt(), 0xff7e9b55.toInt(), 0xff599ab2.toInt())
    private var scale = 1f
    private var panX = 0f
    private var panY = 0f
    private var initialized = false
    private var dragNode: MindNode? = null
    private var dragStarted = false
    private var lastX = 0f
    private var lastY = 0f
    private var multiTouch = false
    private var exporting = false

    init { isClickable = true; isFocusable = true; contentDescription = "思维导图画布，单击选中，双击编辑，长按拖动分支" }

    fun bind(value: MindDocument, selection: String?, relayout: Boolean = false) {
        document = value; selectedId = selection
        if (value.density > 0 && value.density != density) {
            fun rescale(node: MindNode) { node.x *= density / value.density; node.y *= density / value.density; node.children.forEach { rescale(it) } }
            rescale(value.root)
        }
        value.density = density
        texts.clear(); visible.clear(); colors.clear()
        measureNodes(value.root, 0, branchColors[0])
        rebuildVisible()
        if (relayout) autoLayout() else invalidate()
    }
    private fun measureNodes(node: MindNode, level: Int, inheritedColor: Int) {
        node.level = level
        text.textSize = dp(if (level == 0) 19f else 15f)
        text.typeface = if (level <= 1) Typeface.create("sans-serif-medium", Typeface.NORMAL) else Typeface.create("sans-serif", Typeface.NORMAL)
        text.color = if (level == 0) Color.WHITE else 0xff233e39.toInt()
        val maxWidth = dp(if (level == 0) 240f else 220f)
        val naturalWidth = node.content.split('\n').maxOfOrNull { text.measureText(it) } ?: 0f
        val textWidth = min(maxWidth, max(dp(52f), naturalWidth + dp(2f))).toInt().coerceAtLeast(1)
        val layout = StaticLayout.Builder.obtain(node.content, 0, node.content.length, TextPaint(text), textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false).setLineSpacing(dp(3f), 1f).build()
        texts[node.id] = layout
        node.setSize(textWidth + dp(32f), layout.height + dp(if (node.note.isBlank()) 26f else 42f))
        colors[node.id] = if (node.color != 0) node.color else inheritedColor
        for ((index, child) in node.children.withIndex()) measureNodes(child, level + 1, if (level == 0) branchColors[index % branchColors.size] else colors.getValue(node.id))
    }
    private fun rebuildVisible() {
        visible.clear()
        fun visit(node: MindNode) { visible.add(node); if (!node.isCollapsed) node.children.forEach { visit(it) } }
        document?.root?.let { visit(it) }
    }
    fun autoLayout() {
        document?.let { LayoutEngine(dp(58f), dp(26f)).layout(it.root, it.layout, 0f, 0f) }
        rebuildVisible(); invalidate()
    }
    fun selectNode(node: MindNode) { selectedId = node.id; invalidate() }
    fun setSearchResults(ids: Set<String>) { searchIds = ids; invalidate() }
    fun getViewport(): FloatArray = floatArrayOf(scale, panX, panY)
    fun restoreViewport(values: FloatArray) {
        if (values.size == 3 && values.all { it.isFinite() }) { scale = values[0].coerceIn(.02f, 4f); panX = values[1]; panY = values[2]; initialized = true; viewportChanged() }
    }
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (!initialized && w > 0 && h > 0) { fitContent(); initialized = true }
        else { panX += (w - oldw) / 2f; panY += (h - oldh) / 2f }
    }
    fun fitContent() {
        if (width == 0 || height == 0 || visible.isEmpty()) return
        val bounds = contentBounds()
        scale = min((width - dp(64f)).coerceAtLeast(1f) / bounds.width().coerceAtLeast(1f), (height - dp(80f)).coerceAtLeast(1f) / bounds.height().coerceAtLeast(1f)).coerceIn(.02f, 1.25f)
        panX = width / 2f - bounds.centerX() * scale; panY = height / 2f - bounds.centerY() * scale
        viewportChanged()
    }
    fun focusNode(node: MindNode) {
        scale = max(scale, .8f).coerceAtMost(1.5f)
        panX = width / 2f - node.x * scale; panY = height / 2f - node.y * scale; viewportChanged()
    }
    fun zoomBy(factor: Float) { zoomAt(factor, width / 2f, height / 2f) }
    private fun zoomAt(factor: Float, x: Float, y: Float) {
        val old = scale; scale = (scale * factor).coerceIn(.02f, 4f)
        panX = x - (x - panX) * scale / old; panY = y - (y - panY) * scale / old; viewportChanged()
    }
    private fun viewportChanged() { invalidate(); listener?.onViewportChanged(scale) }
    private fun bounds(node: MindNode) = RectF(node.x - node.width / 2, node.y - node.height / 2, node.x + node.width / 2, node.y + node.height / 2)
    private fun badge(node: MindNode): RectF { val b = bounds(node); return RectF(b.right + dp(3f), node.y - dp(12f), b.right + dp(27f), node.y + dp(12f)) }
    private fun contentBounds(): RectF {
        val result = RectF()
        visible.forEachIndexed { index, node -> val b = bounds(node); if (node.children.isNotEmpty()) b.union(badge(node)); if (index == 0) result.set(b) else result.union(b) }
        result.inset(-dp(16f), -dp(16f)); return result
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(0xfff5f6f1.toInt())
        paint.color = 0xffdce3db.toInt(); paint.style = Paint.Style.FILL
        val grid = dp(24f) * max(scale, .6f)
        var x = ((panX % grid) + grid) % grid
        while (x < width) { var y = ((panY % grid) + grid) % grid; while (y < height) { canvas.drawCircle(x, y, dp(.8f), paint); y += grid }; x += grid }
        canvas.save(); canvas.translate(panX, panY); canvas.scale(scale, scale); drawMap(canvas); canvas.restore()
        drawMiniMap(canvas)
    }
    private fun drawMap(canvas: Canvas) {
        for (node in visible) if (!node.isCollapsed) for (child in node.children) drawConnection(canvas, node, child)
        for (node in visible) {
            val area = bounds(node)
            if (node.children.isNotEmpty()) area.union(badge(node))
            area.inset(-dp(6f), -dp(6f))
            @Suppress("DEPRECATION")
            if (!canvas.quickReject(area, Canvas.EdgeType.AA)) drawNode(canvas, node)
        }
    }
    private fun drawConnection(canvas: Canvas, parent: MindNode, child: MindNode) {
        val a = bounds(parent); val b = bounds(child)
        val area = RectF(a); area.union(b); area.inset(-dp(3f), -dp(3f))
        @Suppress("DEPRECATION")
        if (canvas.quickReject(area, Canvas.EdgeType.AA)) return
        val horizontal = abs(child.x - parent.x) > abs(child.y - parent.y)
        val sx = if (horizontal) if (child.x > parent.x) a.right else a.left else parent.x
        val sy = if (!horizontal) if (child.y > parent.y) a.bottom else a.top else parent.y
        val ex = if (horizontal) if (child.x > parent.x) b.left else b.right else child.x
        val ey = if (!horizontal) if (child.y > parent.y) b.top else b.bottom else child.y
        path.reset(); path.moveTo(sx, sy)
        if (document?.lineStyle == LineStyle.STRAIGHT) path.lineTo(ex, ey)
        else if (horizontal) path.cubicTo((sx + ex) / 2, sy, (sx + ex) / 2, ey, ex, ey)
        else path.cubicTo(sx, (sy + ey) / 2, ex, (sy + ey) / 2, ex, ey)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = dp(2f); paint.color = colors[child.id] ?: branchColors[0]; paint.alpha = 150
        canvas.drawPath(path, paint); paint.alpha = 255; paint.style = Paint.Style.FILL
    }
    private fun drawNode(canvas: Canvas, node: MindNode) {
        val b = bounds(node); val color = colors[node.id] ?: branchColors[0]
        val root = node.level == 0
        paint.style = Paint.Style.FILL; paint.color = if (root) if (node.color == 0) 0xff244c43.toInt() else node.color else Color.WHITE
        canvas.drawRoundRect(b, dp(12f), dp(12f), paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = dp(1.5f); paint.color = color
        canvas.drawRoundRect(b, dp(12f), dp(12f), paint)
        if (!exporting && (node.id == selectedId || searchIds.contains(node.id))) {
            val outline = RectF(b); outline.inset(-dp(4f), -dp(4f))
            paint.color = if (node.id == selectedId) 0xff246d5b.toInt() else 0xffdd9c2e.toInt(); paint.strokeWidth = dp(2f)
            canvas.drawRoundRect(outline, dp(16f), dp(16f), paint)
        }
        paint.style = Paint.Style.FILL
        texts[node.id]?.let { layout -> canvas.save(); canvas.translate(node.x - layout.width / 2f, b.top + dp(13f)); layout.draw(canvas); canvas.restore() }
        if (node.note.isNotBlank()) {
            paint.textSize = dp(10f); paint.textAlign = Paint.Align.CENTER; paint.color = if (root) 0xffc9e1d8.toInt() else 0xff7c8e86.toInt()
            canvas.drawText("备注", node.x, b.bottom - dp(7f), paint)
        }
        if (node.children.isNotEmpty()) {
            val badge = badge(node); paint.color = color; canvas.drawOval(badge, paint)
            paint.color = Color.WHITE; paint.textAlign = Paint.Align.CENTER; paint.textSize = dp(11f); paint.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText(if (node.isCollapsed) node.children.size.toString() else "−", badge.centerX(), badge.centerY() - (paint.ascent() + paint.descent()) / 2, paint)
            paint.typeface = Typeface.DEFAULT
        }
    }
    private fun drawMiniMap(canvas: Canvas) {
        if (visible.size < 5 || width < dp(280f) || height < dp(260f)) return
        val frame = RectF(width - dp(124f), height - dp(90f), width - dp(12f), height - dp(12f))
        paint.style = Paint.Style.FILL; paint.color = 0xeeffffff.toInt(); canvas.drawRoundRect(frame, dp(8f), dp(8f), paint)
        val content = contentBounds(); val factor = min((frame.width() - dp(12f)) / content.width(), (frame.height() - dp(12f)) / content.height())
        val ox = frame.centerX() - content.centerX() * factor; val oy = frame.centerY() - content.centerY() * factor
        canvas.save(); canvas.clipRect(frame)
        for (node in visible) { paint.color = colors[node.id] ?: branchColors[0]; canvas.drawCircle(ox + node.x * factor, oy + node.y * factor, dp(1.5f), paint) }
        val viewport = RectF(ox - panX / scale * factor, oy - panY / scale * factor, ox + (width - panX) / scale * factor, oy + (height - panY) / scale * factor)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = dp(1f); paint.color = 0xff244c43.toInt(); canvas.drawRect(viewport, paint); paint.style = Paint.Style.FILL; canvas.restore()
    }
    private fun hit(x: Float, y: Float): MindNode? {
        val wx = (x - panX) / scale; val wy = (y - panY) / scale
        return visible.asReversed().firstOrNull { bounds(it).contains(wx, wy) || (it.children.isNotEmpty() && badge(it).contains(wx, wy)) }
    }
    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            if (multiTouch) return true
            hit(e.x, e.y)?.let { node ->
                selectedId = node.id; listener?.onSelect(node)
                if (node.children.isNotEmpty() && badge(node).contains((e.x - panX) / scale, (e.y - panY) / scale)) listener?.onToggle(node)
                performClick(); invalidate()
            }
            return true
        }
        override fun onDoubleTap(e: MotionEvent): Boolean { if (!multiTouch) hit(e.x, e.y)?.let { selectedId = it.id; listener?.onSelect(it); listener?.onEdit(it) }; return true }
        override fun onLongPress(e: MotionEvent) {
            if (!multiTouch) hit(e.x, e.y)?.let { dragNode = it; selectedId = it.id; listener?.onSelect(it); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); invalidate() }
        }
        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
            if (!multiTouch && dragNode == null) { panX -= distanceX; panY -= distanceY; viewportChanged() }
            return true
        }
    })
    private val scales = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean { zoomAt(detector.scaleFactor, detector.focusX, detector.focusY); return true }
    })
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { requestFocus(); multiTouch = false; lastX = event.x; lastY = event.y; parent?.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_POINTER_DOWN -> { finishDrag(); multiTouch = true }
        }
        scales.onTouchEvent(event)
        if (!multiTouch) {
            if (event.actionMasked == MotionEvent.ACTION_MOVE && dragNode != null) {
                val dx = (event.x - lastX) / scale; val dy = (event.y - lastY) / scale
                if (abs(dx) + abs(dy) > 0) {
                    val node = dragNode!!
                    if (!dragStarted) { listener?.onDragStart(node); dragStarted = true }
                    translateBranch(node, dx, dy); invalidate()
                }
            } else gestures.onTouchEvent(event)
        }
        lastX = event.x; lastY = event.y
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) { finishDrag(); parent?.requestDisallowInterceptTouchEvent(false) }
        return true
    }
    private fun translateBranch(node: MindNode, dx: Float, dy: Float) { node.x += dx; node.y += dy; node.children.forEach { translateBranch(it, dx, dy) } }
    private fun finishDrag() { if (dragStarted) dragNode?.let { listener?.onDragEnd(it) }; dragStarted = false; dragNode = null }
    override fun performClick(): Boolean { super.performClick(); return true }
    fun exportBitmap(): Bitmap {
        val b = contentBounds()
        val factor = min(2f / density, min(4096f / max(b.width(), b.height()), sqrt(12000000f / (b.width() * b.height()))))
        val bitmap = Bitmap.createBitmap(max(1, ceil(b.width() * factor).toInt()), max(1, ceil(b.height() * factor).toInt()), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap); canvas.drawColor(0xfff5f6f1.toInt()); canvas.scale(factor, factor); canvas.translate(-b.left, -b.top)
        exporting = true
        try { drawMap(canvas) } finally { exporting = false }
        return bitmap
    }
}
