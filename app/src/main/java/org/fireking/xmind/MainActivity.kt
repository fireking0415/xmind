package org.fireking.xmind

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.button.MaterialButton
import org.fireking.xmind.editor.*
import org.fireking.xmind.storage.DocumentCodec
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity(), MindMapView.EditorListener {
    private lateinit var model: EditorViewModel
    private val editor get() = model.editor
    private lateinit var map: MindMapView
    private lateinit var undoButton: Button
    private lateinit var redoButton: Button
    private lateinit var siblingButton: Button
    private lateinit var foldButton: Button
    private lateinit var deleteButton: Button
    private lateinit var layoutButton: Button
    private var searchResults = emptyList<MindNode>()
    private var searchIndex = -1
    private var pendingViewport: FloatArray? = null
    private var pendingSelection: String? = null
    private val codec = DocumentCodec()
    private val layouts = linkedMapOf(
        LayoutType.BALANCED_HORIZONTAL to "左右导图", LayoutType.HORIZONTAL to "向右逻辑图",
        LayoutType.VERTICAL_DOWN to "向下组织图", LayoutType.VERTICAL_UP to "向上组织图",
        LayoutType.TREE to "树形图", LayoutType.BALANCED_VERTICAL to "上下导图",
        LayoutType.RADIAL_CLOCKWISE to "顺时针放射图", LayoutType.RADIAL_ANTICLOCKWISE to "逆时针放射图"
    )
    private val importFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) importDocument(uri) }
    private val exportFile = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) result.data?.data?.let { writeExport(it) }
        else { model.pendingExport = null; model.pendingExportType = null }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        model = ViewModelProvider(this)[EditorViewModel::class.java]
        map = findViewById(R.id.mindMapView); map.listener = this
        pendingViewport = savedInstanceState?.getFloatArray("viewport")
        pendingSelection = savedInstanceState?.getString("selection")
        if (model.pendingExportType == null) model.pendingExportType = savedInstanceState?.getString("exportType")
        val container = findViewById<View>(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(container) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom); insets
        }
        setupActions(); setupSearch()
        model.opened.observe(this) {
            pendingSelection?.let { id -> editor.select(id) }; pendingSelection = null
            val needsLayout = editor.allNodes().all { it.x == 0f && it.y == 0f }
            map.bind(editor.document, editor.selectedId, needsLayout)
            val viewport = pendingViewport; pendingViewport = null
            map.post { if (viewport != null) map.restoreViewport(viewport) else map.fitContent() }
            findViewById<EditText>(R.id.searchInput).setText("")
            updateControls(); model.scheduleSave()
        }
        model.saveStatus.observe(this) { findViewById<TextView>(R.id.saveStatus).text = it }
        model.busy.observe(this) { busy ->
            findViewById<View>(R.id.topActions).isEnabled = !busy
            setChildrenEnabled(findViewById(R.id.topActions), !busy)
            setChildrenEnabled(findViewById(R.id.nodeActions), !busy)
            findViewById<View>(R.id.documentsButton).isEnabled = !busy
            findViewById<View>(R.id.moreButton).isEnabled = !busy
            map.isEnabled = !busy
            if (!busy) updateControls()
        }
        model.error.observe(this) { message -> if (message != null) { model.error.value = null; AlertDialog.Builder(this).setTitle("操作未完成").setMessage(message).setPositiveButton("知道了", null).show() } }
    }
    private fun setChildrenEnabled(group: android.view.ViewGroup, enabled: Boolean) { for (i in 0 until group.childCount) group.getChildAt(i).isEnabled = enabled }
    private fun action(container: LinearLayout, title: String, description: String = title, block: () -> Unit): Button {
        val button = MaterialButton(this, null, androidx.appcompat.R.attr.borderlessButtonStyle)
        button.text = title; button.textSize = 13f; button.minWidth = dp(54); button.minimumWidth = dp(54)
        button.contentDescription = description; button.setPadding(dp(10), 0, dp(10), 0)
        container.addView(button, LinearLayout.LayoutParams(-2, dp(48)))
        button.setOnClickListener { guarded(block) }; return button
    }
    private fun setupActions() {
        val top = findViewById<LinearLayout>(R.id.topActions)
        undoButton = action(top, "撤销") { if (editor.undo()) update(false) }
        redoButton = action(top, "重做") { if (editor.redo()) update(false) }
        layoutButton = action(top, "布局") { chooseLayout() }
        action(top, "适应画布") { map.fitContent() }
        action(top, "搜索") { toggleSearch(true) }
        val bottom = findViewById<LinearLayout>(R.id.nodeActions)
        action(bottom, "＋子主题", "添加子主题") { editTextDialog("添加子主题", "", 200) { editor.add(false, it); update(true, true) } }
        siblingButton = action(bottom, "＋同级", "添加同级主题") { editTextDialog("添加同级主题", "", 200) { editor.add(true, it); update(true, true) } }
        action(bottom, "编辑") { editNode(editor.selected) }
        foldButton = action(bottom, "折叠") { onToggle(editor.selected) }
        action(bottom, "样式/备注") { nodeDetails() }
        deleteButton = action(bottom, "删除") { deleteNode() }
        findViewById<View>(R.id.documentsButton).setOnClickListener { documentMenu(it) }
        findViewById<View>(R.id.moreButton).setOnClickListener { moreMenu(it) }
        findViewById<View>(R.id.zoomIn).setOnClickListener { map.zoomBy(1.25f) }
        findViewById<View>(R.id.zoomOut).setOnClickListener { map.zoomBy(.8f) }
        findViewById<View>(R.id.documentTitle).setOnClickListener { editNode(editor.document.root) }
        findViewById<View>(R.id.saveStatus).setOnClickListener { model.retrySave() }
    }
    private fun update(relayout: Boolean, focus: Boolean = false) {
        editor.changed(); map.bind(editor.document, editor.selectedId, relayout)
        if (focus) map.focusNode(editor.selected)
        updateControls(); refreshSearch(false); model.scheduleSave()
    }
    private fun updateControls() {
        if (!::undoButton.isInitialized) return
        val selected = editor.selected
        undoButton.isEnabled = editor.canUndo(); redoButton.isEnabled = editor.canRedo()
        siblingButton.isEnabled = selected !== editor.document.root; deleteButton.isEnabled = siblingButton.isEnabled
        foldButton.isEnabled = selected.children.isNotEmpty(); foldButton.text = if (selected.isCollapsed) "展开" else "折叠"
        layoutButton.text = layouts[editor.document.layout]
        findViewById<TextView>(R.id.documentTitle).text = editor.document.root.content
        findViewById<TextView>(R.id.selectionLabel).text = "${MindMapEditor.count(editor.document.root)} 个主题 · ${selected.content.replace('\n', ' ')}"
    }
    private fun guarded(block: () -> Unit) { try { block() } catch (problem: IllegalArgumentException) { toast(problem.message ?: "操作失败") } }
    private fun chooseLayout() {
        val types = layouts.keys.toList()
        AlertDialog.Builder(this).setTitle("布局方式").setSingleChoiceItems(layouts.values.toTypedArray(), types.indexOf(editor.document.layout)) { dialog, index ->
            editor.checkpoint(); editor.document.layout = types[index]; update(true); map.fitContent(); dialog.dismiss()
        }.setNegativeButton("取消", null).show()
    }
    private fun editNode(node: MindNode) {
        if (model.busy.value == true) return
        editor.select(node.id); map.selectNode(node); updateControls()
        editTextDialog("编辑主题", node.content, 200) { value -> if (editor.edit(node, value, node.note)) update(true) }
    }
    private fun editTextDialog(title: String, value: String, max: Int, required: Boolean = true, onSave: (String) -> Unit) {
        val input = EditText(this).apply {
            setText(value); setSelection(text.length); minLines = if (max > 200) 4 else 2; maxLines = 8
            filters = arrayOf(InputFilter.LengthFilter(max)); setPadding(dp(20), dp(16), dp(20), dp(16))
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            hint = if (max > 200) "补充说明、想法或待办…" else "输入主题文字"
        }
        val dialog = AlertDialog.Builder(this).setTitle(title).setView(input).setPositiveButton("保存", null).setNegativeButton("取消", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val content = input.text.toString().trim()
                if (required && content.isBlank()) input.error = "请输入主题文字"
                else { guarded { onSave(content) }; dialog.dismiss() }
            }
            input.requestFocus(); dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        }
        dialog.show()
    }
    private fun deleteNode() {
        val node = editor.selected
        if (node === editor.document.root) return
        AlertDialog.Builder(this).setTitle("删除这个分支？").setMessage("将删除“${node.content}”及其子主题，共 ${MindMapEditor.count(node)} 个主题。删除后可以撤销。")
            .setPositiveButton("删除") { _, _ -> editor.deleteSelected(); update(true) }.setNegativeButton("取消", null).show()
    }
    override fun onSelect(node: MindNode) { editor.select(node.id); updateControls() }
    override fun onEdit(node: MindNode) = editNode(node)
    override fun onToggle(node: MindNode) {
        if (node.children.isEmpty()) return
        editor.checkpoint(); node.isCollapsed = !node.isCollapsed; update(true)
    }
    override fun onDragStart(node: MindNode) { editor.select(node.id); editor.checkpoint() }
    override fun onDragEnd(node: MindNode) { update(false) }
    override fun onViewportChanged(scale: Float) { findViewById<TextView>(R.id.zoomLabel).text = "${(scale * 100).toInt()}%" }
    private fun nodeDetails() {
        val options = arrayOf("编辑备注", "主题颜色", "复制分支", "粘贴为子主题", "移动到其他主题", "向前排序", "向后排序")
        AlertDialog.Builder(this).setTitle(editor.selected.content).setItems(options) { _, which -> guarded {
            when (which) {
                0 -> { val node = editor.selected; editTextDialog("备注", node.note, 5000, false) { if (editor.edit(node, node.content, it)) update(true) } }
                1 -> chooseColor()
                2 -> { editor.copySelected(); toast("已复制整个分支") }
                3 -> { if (editor.canPaste()) { editor.paste(); update(true, true) } else toast("请先复制一个分支") }
                4 -> chooseParent()
                5 -> if (editor.reorder(-1)) update(true)
                6 -> if (editor.reorder(1)) update(true)
            }
        } }.setNegativeButton("取消", null).show()
    }
    private fun chooseColor() {
        val colors = intArrayOf(0, 0xff3a8b7b.toInt(), 0xffd18c4e.toInt(), 0xff7788bb.toInt(), 0xffb87587.toInt(), 0xff7e9b55.toInt(), 0xff599ab2.toInt())
        AlertDialog.Builder(this).setTitle("主题颜色").setItems(arrayOf("跟随分支", "松绿", "暖橙", "雾蓝", "玫瑰", "橄榄", "湖蓝")) { _, index ->
            if (editor.selected.color != colors[index]) { editor.checkpoint(); editor.selected.color = colors[index]; update(false) }
        }.show()
    }
    private fun chooseParent() {
        val selected = editor.selected
        if (selected === editor.document.root) { toast("中心主题不能移动到其他主题下"); return }
        val candidates = editor.allNodes().filter { !editor.contains(selected, it) && it !== editor.parentOf(selected) }
        val labels = candidates.map { "${"  ".repeat(it.level.coerceAtMost(8))}${it.content.replace('\n', ' ')}" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("选择新的父主题").setItems(labels) { _, index -> guarded { if (editor.reparent(candidates[index])) update(true, true) } }.setNegativeButton("取消", null).show()
    }
    private fun popup(anchor: View, labels: List<String>, action: (Int) -> Unit) {
        PopupMenu(this, anchor).apply { labels.forEachIndexed { index, label -> menu.add(0, index, index, label) }; setOnMenuItemClickListener { action(it.itemId); true }; show() }
    }
    private fun documentMenu(anchor: View) = popup(anchor, listOf("新建导图", "我的导图", "导入 JSON / Markdown", "导出…", "立即保存", "删除当前导图")) { which ->
        when (which) {
            0 -> editTextDialog("新建导图", "", 200) { model.newDocument(MindDocument(MindNode(it))) }
            1 -> showDocuments()
            2 -> importFile.launch(arrayOf("application/json", "text/*", "application/octet-stream"))
            3 -> chooseExport()
            4 -> model.retrySave()
            5 -> deleteDocument()
        }
    }
    private fun moreMenu(anchor: View) = popup(anchor, listOf("重新整理布局", "全部展开", "折叠到一级", "切换直线 / 曲线", "使用帮助")) { which ->
        when (which) {
            0 -> { editor.checkpoint(); update(true); map.fitContent() }
            1, 2 -> {
                editor.checkpoint(); editor.allNodes().forEach { it.isCollapsed = which == 2 && it.level > 0 && it.children.isNotEmpty() }
                editor.select(editor.document.root.id); update(true); map.fitContent()
            }
            3 -> { editor.checkpoint(); editor.document.lineStyle = if (editor.document.lineStyle == LineStyle.BEZIER) LineStyle.STRAIGHT else LineStyle.BEZIER; update(false) }
            4 -> AlertDialog.Builder(this).setTitle("使用帮助").setMessage("单击主题选中，双击编辑文字。长按后拖动可移动整个分支；拖动空白处平移，双指缩放。主题右侧的圆点用于折叠或展开。\n\n底部工具栏可横向滑动；“样式/备注”包含复制、粘贴、调整父主题和顺序。\n\n所有更改自动保存在本机，可在“文件 → 我的导图”切换。JSON 保留全部内容和样式；Markdown 交换主题大纲；PNG 导出当前展开的导图。\n\n键盘：Tab 添加子主题、Enter 添加同级、F2 编辑、Delete 删除、Ctrl+Z 撤销、Ctrl+Y 重做、Ctrl+F 搜索、Ctrl+S 保存。\n\n本版本不支持 .xmind 专有文件，也不包含云同步。").setPositiveButton("知道了", null).show()
        }
    }
    private fun showDocuments() {
        model.list { entries ->
            if (isFinishing || isDestroyed) return@list
            val date = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
            AlertDialog.Builder(this).setTitle("我的导图 · ${entries.size}")
                .setItems(entries.map { "${it.title}\n${date.format(Date(it.updatedAt))}${if (it.id == editor.document.id) " · 当前" else ""}" }.toTypedArray()) { _, index -> if (entries[index].id != editor.document.id) model.open(entries[index].id) }
                .setNegativeButton("关闭", null).show()
        }
    }
    private fun deleteDocument() {
        AlertDialog.Builder(this).setTitle("删除整张导图？").setMessage("将从本机删除“${editor.document.root.content}”。此操作不能撤销，请先导出需要保留的内容。")
            .setPositiveButton("删除导图") { _, _ -> model.deleteCurrent() }.setNegativeButton("取消", null).show()
    }
    private fun setupSearch() {
        findViewById<EditText>(R.id.searchInput).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { refreshSearch(false) }
            override fun afterTextChanged(s: Editable?) {}
        })
        findViewById<View>(R.id.searchNext).setOnClickListener { navigateSearch() }
        findViewById<EditText>(R.id.searchInput).setOnEditorActionListener { _, _, _ -> navigateSearch(); true }
        findViewById<View>(R.id.searchClose).setOnClickListener { toggleSearch(false) }
    }
    private fun toggleSearch(show: Boolean) {
        findViewById<View>(R.id.searchPanel).visibility = if (show) View.VISIBLE else View.GONE
        val input = findViewById<EditText>(R.id.searchInput)
        if (show) { input.requestFocus(); (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(input, InputMethodManager.SHOW_IMPLICIT) }
        else { input.setText(""); (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(input.windowToken, 0); map.requestFocus() }
    }
    private fun refreshSearch(keepIndex: Boolean) {
        val input = findViewById<EditText>(R.id.searchInput)
        searchResults = editor.search(input.text.toString())
        if (!keepIndex) searchIndex = -1
        map.setSearchResults(searchResults.map { it.id }.toSet())
        findViewById<TextView>(R.id.searchCount).text = if (input.text.isBlank()) "" else "${if (searchIndex < 0) 0 else searchIndex + 1}/${searchResults.size}"
        findViewById<View>(R.id.searchNext).isEnabled = searchResults.isNotEmpty()
    }
    private fun navigateSearch() {
        if (searchResults.isEmpty()) return
        searchIndex = (searchIndex + 1) % searchResults.size
        val node = searchResults[searchIndex]
        var parent = editor.parentOf(node); var collapsed = false
        while (parent != null) { if (parent.isCollapsed) collapsed = true; parent = editor.parentOf(parent) }
        if (collapsed) editor.checkpoint()
        editor.reveal(node); map.bind(editor.document, editor.selectedId, collapsed); map.focusNode(node); updateControls(); refreshSearch(true)
        if (collapsed) { editor.changed(); model.scheduleSave() }
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(map.windowToken, 0)
    }
    private fun importDocument(uri: Uri) {
        model.busy.value = true
        model.io({
            val content = contentResolver.openInputStream(uri)?.use { stream ->
                val output = ByteArrayOutputStream(); val buffer = ByteArray(8192)
                while (true) { val read = stream.read(buffer); if (read < 0) break; if (output.size() + read > DocumentCodec.MAX_BYTES) throw IllegalArgumentException("导入文件不能超过 4 MB"); output.write(buffer, 0, read) }
                output.toString("UTF-8").removePrefix("\uFEFF")
            } ?: throw IllegalArgumentException("无法读取所选文件")
            val document = if (content.trimStart().startsWith("{")) codec.fromJson(content) else codec.fromMarkdown(content)
            document.id = UUID.randomUUID().toString(); document.updatedAt = System.currentTimeMillis(); document
        }, { document -> model.newDocument(document); toast("已作为新导图导入") }, { model.busy.value = false; model.error.value = "导入失败：${it.message.orEmpty()}" })
    }
    private fun chooseExport() {
        AlertDialog.Builder(this).setTitle("导出导图").setItems(arrayOf("JSON · 完整备份，可重新导入", "Markdown · 主题大纲", "PNG · 当前展开的导图")) { _, index ->
            val type = listOf("json", "md", "png")[index]
            val snapshot = editor.document.copy()
            model.pendingExport = snapshot; model.pendingExportType = type
            val title = editor.document.root.content.replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), "_").take(60)
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(when (type) { "json" -> "application/json"; "md" -> "text/markdown"; else -> "image/png" })
                .putExtra(Intent.EXTRA_TITLE, "$title.$type")
            model.io({
                val file = android.util.AtomicFile(java.io.File(cacheDir, "pending-export.json"))
                val stream = file.startWrite()
                try { stream.write(codec.toJson(snapshot).toByteArray(Charsets.UTF_8)); file.finishWrite(stream) }
                catch (error: Exception) { file.failWrite(stream); throw error }
            }, { if (!isDestroyed) exportFile.launch(intent) })
        }.setNegativeButton("取消", null).show()
    }
    private fun writeExport(uri: Uri) {
        val type = model.pendingExportType ?: run { toast("导出请求已失效，请重新导出"); return }
        val document = model.pendingExport
        if (document == null) {
            model.io({ android.util.AtomicFile(java.io.File(cacheDir, "pending-export.json")).openRead().use { codec.fromJson(it.readBytes().toString(Charsets.UTF_8)) } },
                { restored -> finishExport(uri, restored, type) }, { model.error.value = "导出快照未能恢复，请重新导出：${it.message.orEmpty()}" })
        } else finishExport(uri, document, type)
    }
    private fun finishExport(uri: Uri, document: MindDocument, type: String) {
        // Render on the UI thread from the snapshot; encoding and file writes run on IO.
        val bitmap: Bitmap? = if (type == "png") try {
            val renderer = MindMapView(this); renderer.bind(document, null); renderer.exportBitmap()
        } catch (error: OutOfMemoryError) { toast("图片过大，请折叠部分分支后重试"); return } else null
        model.pendingExport = null; model.pendingExportType = null
        model.io({
            try {
                contentResolver.openOutputStream(uri, "wt")?.use { stream ->
                    when (type) {
                        "png" -> check(bitmap!!.compress(Bitmap.CompressFormat.PNG, 100, stream)) { "图片编码失败" }
                        "json" -> stream.write(codec.toJson(document).toByteArray(Charsets.UTF_8))
                        else -> stream.write(codec.toMarkdown(document).toByteArray(Charsets.UTF_8))
                    }
                } ?: throw IllegalArgumentException("无法写入所选位置")
            } finally { bitmap?.recycle() }
        }, { toast("导出完成") }, { model.error.value = "导出失败：${it.message.orEmpty()}" })
    }
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (::model.isInitialized && event.action == KeyEvent.ACTION_DOWN && currentFocus !is EditText && model.busy.value == false && handleEditorKey(event.keyCode, event)) return true
        return super.dispatchKeyEvent(event)
    }
    private fun handleEditorKey(keyCode: Int, event: KeyEvent): Boolean {
        if (event.isCtrlPressed) {
            when (keyCode) {
                KeyEvent.KEYCODE_Z -> { if (event.isShiftPressed) { if (editor.redo()) update(false) } else if (editor.undo()) update(false) }
                KeyEvent.KEYCODE_Y -> if (editor.redo()) update(false)
                KeyEvent.KEYCODE_S -> model.retrySave()
                KeyEvent.KEYCODE_F -> toggleSearch(true)
                KeyEvent.KEYCODE_C -> { editor.copySelected(); toast("已复制分支") }
                KeyEvent.KEYCODE_V -> guarded { if (editor.paste() != null) update(true, true) }
                else -> return false
            }
            return true
        }
        when (keyCode) {
            KeyEvent.KEYCODE_TAB -> editTextDialog("添加子主题", "", 200) { editor.add(false, it); update(true, true) }
            KeyEvent.KEYCODE_ENTER -> if (editor.selected !== editor.document.root) editTextDialog("添加同级主题", "", 200) { editor.add(true, it); update(true, true) }
            KeyEvent.KEYCODE_F2 -> editNode(editor.selected)
            KeyEvent.KEYCODE_FORWARD_DEL, KeyEvent.KEYCODE_DEL -> deleteNode()
            else -> return false
        }
        return true
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putFloatArray("viewport", map.getViewport()); outState.putString("selection", editor.selectedId)
        // Export snapshots live in the private cache, never in Android's size-limited Bundle.
        outState.putString("exportType", model.pendingExportType)
        super.onSaveInstanceState(outState)
    }
    override fun onStop() { super.onStop(); model.flush() }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun toast(message: String) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show() }
}
