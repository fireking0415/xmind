package org.fireking.xmind.editor

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import org.fireking.xmind.storage.DocumentRepository
import java.util.concurrent.Executors

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    val editor = MindMapEditor(MindDocument.welcome())
    val opened = MutableLiveData<Int>()
    val busy = MutableLiveData(true)
    val saveStatus = MutableLiveData("正在打开…")
    val error = MutableLiveData<String?>()
    private val repository = DocumentRepository(application)
    private val preferences = application.getSharedPreferences("editor", 0)
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var loaded = false
    private var generation = 0
    private var pending = false
    @Volatile private var cleared = false
    private val saveTask = Runnable { flush() }
    var pendingExport: MindDocument? = null
    var pendingExportType: String? = null

    init {
        io({
            val id = preferences.getString("lastDocument", null)
            if (id != null) repository.load(id) else repository.list().firstOrNull()?.let { repository.load(it.id) }
        }, { document ->
            if (document != null) editor.open(document)
            loaded = true; busy.value = false; opened.value = 1
        }, {
            loaded = true; busy.value = false; opened.value = 1
            error.value = "上次的文件未能打开，原文件已保留。${it.message.orEmpty()}"
        })
    }
    fun scheduleSave() {
        if (!loaded) return
        generation++; pending = true; saveStatus.value = "正在保存…"
        main.removeCallbacks(saveTask); main.postDelayed(saveTask, 450)
    }
    fun flush() {
        main.removeCallbacks(saveTask)
        if (!loaded || !pending) return
        pending = false
        val snapshot = editor.document.copy(); val version = generation
        io({ repository.save(snapshot); preferences.edit().putString("lastDocument", snapshot.id).commit() }, {
            if (snapshot.id == editor.document.id && version == generation) saveStatus.value = "已保存到本机"
        }, {
            if (snapshot.id == editor.document.id) { pending = true; saveStatus.value = "保存失败 · 请重试" }
            error.value = "保存失败，导图仍在内存中：${it.message.orEmpty()}"
        })
    }
    fun retrySave() { pending = true; flush() }
    fun open(id: String) {
        navigate { repository.load(id) }
    }
    fun replace(document: MindDocument) {
        editor.open(document); generation++; pending = false; busy.value = false
        opened.value = (opened.value ?: 0) + 1
    }
    private fun navigate(destination: () -> MindDocument) {
        main.removeCallbacks(saveTask)
        val current = editor.document.copy()
        generation++; pending = false; busy.value = true
        io({ repository.save(current); destination() }, { replace(it) }, {
            pending = true; busy.value = false; saveStatus.value = "保存失败 · 请重试"
            error.value = "未切换文档，当前内容已保留：${it.message.orEmpty()}"
        })
    }
    fun newDocument(document: MindDocument) { navigate { document } }
    fun deleteCurrent() {
        main.removeCallbacks(saveTask)
        val id = editor.document.id
        generation++; pending = false; busy.value = true
        io({ repository.delete(id); MindDocument(org.fireking.xmind.MindNode("未命名导图")) }, { replace(it) }, {
            busy.value = false; error.value = "删除失败：${it.message.orEmpty()}"
        })
    }
    fun list(callback: (List<DocumentRepository.Entry>) -> Unit) { flush(); io({ repository.list() }, callback) }
    fun <T> io(work: () -> T, complete: (T) -> Unit, failed: (Exception) -> Unit = { error.value = it.message ?: "操作失败" }) {
        if (cleared) return
        executor.execute {
            try { val result = work(); main.post { if (!cleared) complete(result) } }
            catch (problem: Exception) { main.post { if (!cleared) failed(problem) } }
        }
    }
    override fun onCleared() { cleared = true; main.removeCallbacks(saveTask); executor.shutdown() }
}
