package org.fireking.xmind;

import org.fireking.xmind.editor.*;
import org.fireking.xmind.storage.DocumentCodec;
import org.fireking.xmind.layout.LayoutEngine;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public class EditorTest {
    @Test public void editingTextAndNotesIsAtomicAndUndoable() {
        MindMapEditor editor = new MindMapEditor(MindDocument.welcome());
        String original = editor.getSelected().getContent();
        assertTrue(editor.edit(editor.getSelected(), "新标题", "新备注"));
        editor.undo(); assertEquals(original, editor.getSelected().getContent()); assertEquals("", editor.getSelected().getNote());
        editor.redo(); assertEquals("新标题", editor.getSelected().getContent()); assertEquals("新备注", editor.getSelected().getNote());
        assertFalse(editor.edit(editor.getSelected(), "新标题", "新备注"));
    }
    @Test public void invalidTextDoesNotCreateHistoryOrMutateTree() {
        MindMapEditor editor = new MindMapEditor(MindDocument.welcome());
        assertThrows(IllegalArgumentException.class, () -> editor.add(false, "  "));
        assertThrows(IllegalArgumentException.class, () -> editor.edit(editor.getSelected(), "", ""));
        assertThrows(IllegalArgumentException.class, () -> editor.edit(editor.getSelected(), "主题", "x".repeat(5001)));
        assertFalse(editor.canUndo());
    }
    @Test public void markdownPreservesLiteralEntitiesAndEscapes() {
        DocumentCodec codec = new DocumentCodec();
        MindDocument doc = new MindDocument(new MindNode("&lt; &amp; <tag> \\*x* [a]"));
        assertEquals(doc.root.getContent(), codec.fromMarkdown(codec.toMarkdown(doc)).root.getContent());
    }
    @Test public void editingTransactionsRestoreSelectionAndTree() {
        MindMapEditor editor = new MindMapEditor(new MindDocument(new MindNode("中心")));
        String rootId = editor.getSelectedId();
        MindNode child = editor.add(false, "子主题");
        String childId = child.getId();
        editor.add(true, "同级主题");
        assertEquals(3, MindMapEditor.count(editor.getDocument().root));
        assertTrue(editor.undo()); assertEquals(childId, editor.getSelectedId());
        assertTrue(editor.undo()); assertEquals(rootId, editor.getSelectedId());
        assertEquals(1, MindMapEditor.count(editor.getDocument().root));
        assertTrue(editor.redo()); assertEquals(childId, editor.getSelectedId());
        editor.add(false, "新分支"); assertFalse(editor.canRedo());
    }
    @Test public void rootCannotBeDeletedOrReparented() {
        MindMapEditor editor = new MindMapEditor(MindDocument.welcome());
        assertFalse(editor.deleteSelected());
        assertFalse(editor.reparent(editor.getDocument().root.getChildren().get(0)));
        assertFalse(editor.canUndo());
    }
    @Test public void pasteClonesEveryIdAndUndoRemovesEntireBranch() {
        MindMapEditor editor = new MindMapEditor(MindDocument.welcome());
        MindNode source = editor.getDocument().root.getChildren().get(0); editor.select(source.getId());
        editor.copySelected(); editor.select(editor.getDocument().root.getId());
        int before = MindMapEditor.count(editor.getDocument().root);
        MindNode pasted = editor.paste();
        assertEquals(before + MindMapEditor.count(source), MindMapEditor.count(editor.getDocument().root));
        assertNotEquals(source.getId(), pasted.getId()); assertNotEquals(source.getChildren().get(0).getId(), pasted.getChildren().get(0).getId());
        pasted.setContent("独立副本"); assertNotEquals(source.getContent(), pasted.getContent());
        editor.undo(); assertEquals(before, MindMapEditor.count(editor.getDocument().root));
    }
    @Test public void reparentRejectsCyclesAndUpdatesDescendantLevels() {
        MindMapEditor editor = new MindMapEditor(MindDocument.welcome());
        MindNode source = editor.getDocument().root.getChildren().get(0), descendant = source.getChildren().get(0);
        editor.select(source.getId()); assertFalse(editor.reparent(descendant)); assertFalse(editor.canUndo());
        MindNode target = editor.getDocument().root.getChildren().get(1);
        assertTrue(editor.reparent(target)); assertEquals(2, source.getLevel()); assertEquals(3, descendant.getLevel());
        editor.undo(); assertEquals(3, editor.getDocument().root.getChildren().size());
    }
    @Test public void orderingIsUndoable() {
        MindMapEditor editor = new MindMapEditor(MindDocument.welcome());
        String first = editor.getDocument().root.getChildren().get(0).getId(); editor.select(first);
        assertFalse(editor.reorder(-1)); assertTrue(editor.reorder(1));
        assertEquals(first, editor.getDocument().root.getChildren().get(1).getId());
        editor.undo(); assertEquals(first, editor.getDocument().root.getChildren().get(0).getId());
    }
    @Test public void searchFindsHiddenNotesAndRevealExpandsAncestors() {
        MindMapEditor editor = new MindMapEditor(MindDocument.welcome());
        MindNode parent = editor.getDocument().root.getChildren().get(0), node = parent.getChildren().get(0);
        parent.setCollapsed(true); node.setNote("Release PLAN");
        assertEquals(node, editor.search("plan").get(0));
        editor.reveal(node); assertFalse(parent.isCollapsed()); assertEquals(node, editor.getSelected());
    }
    @Test public void nodeLimitIsCheckedBeforeCreatingUndoState() {
        MindNode root = new MindNode("中心"); for (int i = 1; i < MindMapEditor.MAX_NODES; i++) root.addChild(new MindNode("主题"));
        MindMapEditor editor = new MindMapEditor(new MindDocument(root));
        assertThrows(IllegalArgumentException.class, () -> editor.add(false, "超限")); assertFalse(editor.canUndo());
    }
    @Test public void historyHasBoundedCapacity() {
        MindMapEditor editor = new MindMapEditor(new MindDocument(new MindNode("中心")));
        for (int i = 0; i < 60; i++) { editor.select(editor.getDocument().root.getId()); editor.add(false, "主题" + i); }
        int count = 0; while (editor.undo()) count++;
        assertEquals(50, count);
    }
    @Test public void jsonRoundTripPreservesFullDocument() {
        MindDocument document = MindDocument.welcome(); document.layout = LayoutType.VERTICAL_UP; document.lineStyle = LineStyle.STRAIGHT;
        MindNode node = document.root.getChildren().get(0); node.setNote("多行\n备注 <>&"); node.setColor(0xff7788bb); node.setCollapsed(true); node.setX(-45.5f); node.setY(34f);
        DocumentCodec codec = new DocumentCodec(); String original = codec.toJson(document); MindDocument restored = codec.fromJson(original);
        assertEquals(original, codec.toJson(restored));
    }
    @Test public void jsonRejectsDuplicateIdsAndUnknownVersions() {
        MindDocument doc = MindDocument.welcome(); DocumentCodec codec = new DocumentCodec();
        String json = codec.toJson(doc);
        assertThrows(IllegalArgumentException.class, () -> codec.fromJson(json.replace("\"version\":1", "\"version\":42")));
        doc.root.getChildren().get(0).setId(doc.root.getId());
        assertThrows(IllegalArgumentException.class, () -> codec.fromJson(codec.toJson(doc)));
        assertThrows(IllegalArgumentException.class, () -> codec.fromJson("{broken"));
    }
    @Test public void jsonRejectsDeepTreesAndUnsafeCoordinates() {
        MindNode root = new MindNode("中心"), node = root;
        for (int i = 0; i < 65; i++) { MindNode child = new MindNode("子主题"); node.addChild(child); node = child; }
        DocumentCodec codec = new DocumentCodec();
        assertThrows(IllegalArgumentException.class, () -> codec.fromJson(codec.toJson(new MindDocument(root))));
        MindDocument doc = MindDocument.welcome(); doc.root.setX(10000001f);
        assertThrows(IllegalArgumentException.class, () -> codec.fromJson(codec.toJson(doc)));
    }
    @Test public void markdownRoundTripPreservesHierarchyAndLiteralFormatting() {
        MindDocument doc = MindDocument.welcome(); doc.root.setContent("标题 [测试] *文字* \\ <tag>");
        DocumentCodec codec = new DocumentCodec(); String markdown = codec.toMarkdown(doc);
        MindDocument restored = codec.fromMarkdown(markdown);
        assertEquals(doc.root.getContent(), restored.root.getContent());
        assertEquals(markdown, codec.toMarkdown(restored));
        assertEquals(MindMapEditor.count(doc.root), MindMapEditor.count(restored.root));
    }
    @Test public void markdownRejectsBrokenIndentationAndEmptyTitles() {
        DocumentCodec codec = new DocumentCodec();
        assertThrows(IllegalArgumentException.class, () -> codec.fromMarkdown("# 中心\n    - 跳级"));
        assertThrows(IllegalArgumentException.class, () -> codec.fromMarkdown("# 中心\n - 错误缩进"));
        assertThrows(IllegalArgumentException.class, () -> codec.fromMarkdown("# \n"));
        assertThrows(IllegalArgumentException.class, () -> codec.fromMarkdown("普通文本"));
    }
    @Test public void layoutsAvoidOverlappingVisibleNodeRectangles() {
        for (LayoutType type : LayoutType.values()) {
            MindDocument doc = MindDocument.welcome(); List<MindNode> nodes = new MindMapEditor(doc).allNodes();
            Random random = new Random(42);
            for (MindNode node : nodes) node.setSize(100 + random.nextInt(150), 40 + random.nextInt(80));
            new LayoutEngine(60, 26).layout(doc.root, type, 0, 0);
            for (int a = 0; a < nodes.size(); a++) for (int b = a + 1; b < nodes.size(); b++) {
                MindNode one = nodes.get(a), two = nodes.get(b);
                assertTrue(type + ": " + one.getContent() + " overlaps " + two.getContent(),
                    Math.abs(one.getX() - two.getX()) >= (one.getWidth() + two.getWidth()) / 2 ||
                    Math.abs(one.getY() - two.getY()) >= (one.getHeight() + two.getHeight()) / 2);
            }
        }
    }
    @Test public void layoutsRespectCollapsedBranchesAndRemainDeterministic() {
        MindDocument doc = MindDocument.welcome(); MindNode branch = doc.root.getChildren().get(0), hidden = branch.getChildren().get(0);
        branch.setCollapsed(true); hidden.setX(1234); hidden.setY(5678);
        LayoutEngine engine = new LayoutEngine(60, 26); engine.layout(doc.root, LayoutType.BALANCED_HORIZONTAL, 0, 0);
        assertEquals(1234, hidden.getX(), .001f); assertEquals(5678, hidden.getY(), .001f);
        float x = branch.getX(), y = branch.getY(); engine.layout(doc.root, LayoutType.BALANCED_HORIZONTAL, 0, 0);
        assertEquals(x, branch.getX(), .001f); assertEquals(y, branch.getY(), .001f);
    }
    @Test public void radialDirectionsMirrorEachOther() {
        MindDocument a = MindDocument.welcome(), b = a.copy();
        LayoutEngine engine = new LayoutEngine(60, 26);
        engine.layout(a.root, LayoutType.RADIAL_CLOCKWISE, 0, 0); engine.layout(b.root, LayoutType.RADIAL_ANTICLOCKWISE, 0, 0);
        for (int i = 0; i < a.root.getChildren().size(); i++) {
            MindNode one = a.root.getChildren().get(i), two = b.root.getChildren().get(i);
            assertEquals(-one.getX(), two.getX(), .01f); assertEquals(one.getY(), two.getY(), .01f);
        }
    }
    @Test public void unevenDeepTreesRemainSeparatedInEveryLayout() {
        for (LayoutType type : LayoutType.values()) {
            MindNode root = new MindNode("中心"); List<MindNode> nodes = new ArrayList<>(); nodes.add(root);
            Random random = new Random(123);
            for (int i = 0; i < 120; i++) {
                MindNode node = new MindNode("主题 " + i);
                nodes.get(random.nextInt(nodes.size())).addChild(node); nodes.add(node);
            }
            for (MindNode node : nodes) node.setSize(80 + random.nextInt(220), 35 + random.nextInt(170));
            new LayoutEngine(60, 26).layout(root, type, 0, 0);
            for (int a = 0; a < nodes.size(); a++) for (int b = a + 1; b < nodes.size(); b++) {
                MindNode one = nodes.get(a), two = nodes.get(b);
                assertTrue(type + " overlapping random tree nodes",
                    Math.abs(one.getX() - two.getX()) >= (one.getWidth() + two.getWidth()) / 2 ||
                    Math.abs(one.getY() - two.getY()) >= (one.getHeight() + two.getHeight()) / 2);
            }
        }
    }
}
