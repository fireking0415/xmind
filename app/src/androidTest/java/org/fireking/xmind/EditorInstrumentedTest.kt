package org.fireking.xmind

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.ViewModelProvider
import org.fireking.xmind.editor.EditorViewModel
import org.fireking.xmind.storage.DocumentRepository
import org.fireking.xmind.storage.DocumentCodec
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import android.graphics.Bitmap
import java.io.File

@RunWith(AndroidJUnit4::class)
class EditorInstrumentedTest {
    @Test fun editingHistoryFoldingSearchAndPersistence() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitUntil(scenario) { it.busy.value == false }
            var originalDocumentId = ""
            scenario.onActivity { originalDocumentId = ViewModelProvider(it)[EditorViewModel::class.java].editor.document.id }
            onView(withId(R.id.documentsButton)).perform(click())
            onView(withText("新建导图")).perform(click())
            onView(isAssignableFrom(android.widget.EditText::class.java)).perform(replaceText("自动验收导图"), closeSoftKeyboard())
            onView(withText("保存")).perform(click())
            waitUntil(scenario) { it.editor.document.root.content == "自动验收导图" && it.saveStatus.value == "已保存到本机" }
            onView(withText("＋子主题")).perform(click())
            onView(isAssignableFrom(android.widget.EditText::class.java)).perform(replaceText("验收主题"), closeSoftKeyboard())
            onView(withText("保存")).perform(click())
            waitUntil(scenario) { it.editor.document.root.children.size == 1 }
            onView(withText("编辑")).perform(click())
            onView(isAssignableFrom(android.widget.EditText::class.java)).perform(replaceText("修改后的主题"), closeSoftKeyboard())
            onView(withText("保存")).perform(click())
            waitUntil(scenario) { it.editor.selected.content == "修改后的主题" }
            onView(withText("撤销")).perform(click())
            waitUntil(scenario) { it.editor.selected.content == "验收主题" }
            onView(withText("重做")).perform(click())
            waitUntil(scenario) { it.editor.selected.content == "修改后的主题" }
            onView(withText("＋子主题")).perform(click())
            onView(isAssignableFrom(android.widget.EditText::class.java)).perform(replaceText("隐藏的子主题"), closeSoftKeyboard())
            onView(withText("保存")).perform(click())
            onView(withId(R.id.moreButton)).perform(click())
            onView(withText("折叠到一级")).perform(click())
            waitUntil(scenario) { it.editor.document.root.children.first().isCollapsed }
            onView(withText("搜索")).perform(click())
            onView(withId(R.id.searchInput)).perform(replaceText("隐藏的子主题"), closeSoftKeyboard())
            onView(withId(R.id.searchNext)).perform(click())
            waitUntil(scenario) { it.editor.selected.content == "隐藏的子主题" && !it.editor.document.root.children.first().isCollapsed }
            onView(withId(R.id.searchClose)).perform(click())
            waitUntil(scenario) { it.saveStatus.value == "已保存到本机" }
            var documentId = ""
            var expected = ""
            scenario.onActivity { activity ->
                val model = ViewModelProvider(activity)[EditorViewModel::class.java]
                documentId = model.editor.document.id
                expected = DocumentCodec().toJson(model.editor.document)
                val image = activity.findViewById<MindMapView>(R.id.mindMapView).exportBitmap()
                assertTrue(image.width > 0 && image.height > 0)
                assertTrue(image.width <= 4096 && image.height <= 4096)
                File(activity.cacheDir, "acceptance.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
                image.recycle()
            }
            val repository = DocumentRepository(InstrumentationRegistry.getInstrumentation().targetContext)
            assertEquals(expected, DocumentCodec().toJson(repository.load(documentId)))
            scenario.recreate()
            waitUntil(scenario) { it.editor.document.id == documentId && it.editor.selected.content == "隐藏的子主题" }
            // Remove only the document created by this test.
            onView(withId(R.id.documentsButton)).perform(click())
            onView(withText("删除当前导图")).perform(click())
            onView(withText("删除导图")).perform(click())
            waitUntil(scenario) { it.editor.document.id != documentId }
            assertFalse(repository.list().any { it.id == documentId })
            var placeholderId = ""
            scenario.onActivity {
                val model = ViewModelProvider(it)[EditorViewModel::class.java]
                placeholderId = model.editor.document.id
                model.open(originalDocumentId)
            }
            waitUntil(scenario) { it.editor.document.id == originalDocumentId && it.busy.value == false }
            repository.delete(placeholderId)
        }
    }
    private fun waitUntil(scenario: ActivityScenario<MainActivity>, condition: (EditorViewModel) -> Boolean) {
        val end = System.currentTimeMillis() + 10000
        while (System.currentTimeMillis() < end) {
            var success = false
            scenario.onActivity { success = condition(ViewModelProvider(it)[EditorViewModel::class.java]) }
            if (success) return
            Thread.sleep(100)
        }
        fail("编辑器状态未在 10 秒内达到预期")
    }
}
