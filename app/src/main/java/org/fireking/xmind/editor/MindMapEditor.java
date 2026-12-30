package org.fireking.xmind.editor;

import org.fireking.xmind.MindNode;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/** Pure document operations. Each user command is one undo transaction. */
public class MindMapEditor {
    public static final int MAX_NODES = 2000, MAX_DEPTH = 64;
    public static final int MAX_TEXT_CHARS = 400000;
    private MindDocument document;
    private String selectedId;
    private MindNode clipboard;
    private final Deque<Snapshot> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private static class Snapshot {
        final MindDocument document; final String selectedId;
        Snapshot(MindDocument document, String selectedId) { this.document = document.copy(); this.selectedId = selectedId; }
    }
    public MindMapEditor(MindDocument document) { open(document); }
    public void open(MindDocument document) {
        this.document = document; selectedId = document.root.getId(); undo.clear(); redo.clear();
        normalize(document.root, 0);
    }
    public MindDocument getDocument() { return document; }
    public MindNode getSelected() { return find(selectedId); }
    public String getSelectedId() { return selectedId; }
    public void select(String id) { if (find(id) != null) selectedId = id; }
    public boolean canUndo() { return !undo.isEmpty(); }
    public boolean canRedo() { return !redo.isEmpty(); }
    public boolean canPaste() { return clipboard != null; }
    public void checkpoint() {
        undo.addLast(new Snapshot(document, selectedId));
        if (undo.size() > 50) undo.removeFirst();
        long budget = 0;
        for (Snapshot state : undo) budget += textSize(state.document.root) * 2L + count(state.document.root) * 512L;
        while (budget > 16 * 1024 * 1024 && undo.size() > 1) {
            MindNode removed = undo.removeFirst().document.root;
            budget -= textSize(removed) * 2L + count(removed) * 512L;
        }
        redo.clear();
    }
    public void changed() { normalize(document.root, 0); document.updatedAt = System.currentTimeMillis(); }
    public boolean undo() {
        if (undo.isEmpty()) return false;
        redo.addLast(new Snapshot(document, selectedId)); restore(undo.removeLast()); return true;
    }
    public boolean redo() {
        if (redo.isEmpty()) return false;
        undo.addLast(new Snapshot(document, selectedId)); restore(redo.removeLast()); return true;
    }
    private void restore(Snapshot state) { document = state.document; selectedId = state.selectedId; changed(); }
    public MindNode find(String id) { return find(document.root, id); }
    private MindNode find(MindNode node, String id) {
        if (node.getId().equals(id)) return node;
        for (MindNode child : node.getChildren()) { MindNode found = find(child, id); if (found != null) return found; }
        return null;
    }
    public MindNode parentOf(MindNode node) { return parentOf(document.root, node); }
    private MindNode parentOf(MindNode parent, MindNode target) {
        for (MindNode child : parent.getChildren()) {
            if (child == target) return parent;
            MindNode found = parentOf(child, target); if (found != null) return found;
        }
        return null;
    }
    public MindNode add(boolean sibling, String text) {
        text = validTitle(text);
        ensureTextCapacity(text.length());
        MindNode selected = getSelected();
        MindNode parent = sibling ? parentOf(selected) : selected;
        if (parent == null) throw new IllegalArgumentException("中心主题没有同级主题");
        ensureCapacity(parent, 1, 0);
        checkpoint();
        MindNode child = new MindNode(text.trim());
        int position = sibling ? parent.getChildren().indexOf(selected) + 1 : parent.getChildren().size();
        parent.getChildren().add(position, child); parent.setCollapsed(false);
        selectedId = child.getId(); changed(); return child;
    }
    public boolean deleteSelected() {
        MindNode node = getSelected(), parent = parentOf(node);
        if (parent == null) return false;
        checkpoint(); parent.getChildren().remove(node); selectedId = parent.getId(); changed(); return true;
    }
    public void copySelected() { clipboard = getSelected().copy(true); }
    public MindNode paste() {
        if (clipboard == null) return null;
        MindNode parent = getSelected(); ensureCapacity(parent, count(clipboard), depth(clipboard));
        ensureTextCapacity(textSize(clipboard));
        checkpoint(); MindNode child = clipboard.copy(true); parent.addChild(child); parent.setCollapsed(false);
        selectedId = child.getId(); changed(); return child;
    }
    public boolean reparent(MindNode target) {
        MindNode selected = getSelected(), previous = parentOf(selected);
        if (previous == null || target == previous || contains(selected, target)) return false;
        if (target.getLevel() + depth(selected) + 1 > MAX_DEPTH) throw new IllegalArgumentException("主题层级过深");
        checkpoint(); previous.getChildren().remove(selected); target.addChild(selected); target.setCollapsed(false); changed(); return true;
    }
    public boolean reorder(int delta) {
        MindNode selected = getSelected(), parent = parentOf(selected);
        if (parent == null) return false;
        int index = parent.getChildren().indexOf(selected), next = index + delta;
        if (next < 0 || next >= parent.getChildren().size()) return false;
        checkpoint(); parent.getChildren().remove(index); parent.getChildren().add(next, selected); changed(); return true;
    }
    public boolean contains(MindNode node, MindNode target) {
        if (node == target) return true;
        for (MindNode child : node.getChildren()) if (contains(child, target)) return true;
        return false;
    }
    public List<MindNode> allNodes() { List<MindNode> result = new ArrayList<>(); collect(document.root, result); return result; }
    private void collect(MindNode node, List<MindNode> result) { result.add(node); for (MindNode child : node.getChildren()) collect(child, result); }
    public List<MindNode> search(String query) {
        List<MindNode> result = new ArrayList<>(); String key = query.trim().toLowerCase(Locale.ROOT);
        if (key.isEmpty()) return result;
        for (MindNode node : allNodes()) if ((node.getContent() + "\n" + node.getNote()).toLowerCase(Locale.ROOT).contains(key)) result.add(node);
        return result;
    }
    public void reveal(MindNode node) { MindNode parent = parentOf(node); while (parent != null) { parent.setCollapsed(false); parent = parentOf(parent); } select(node.getId()); }
    public static int count(MindNode node) { int result = 1; for (MindNode child : node.getChildren()) result += count(child); return result; }
    public static int depth(MindNode node) { int result = 0; for (MindNode child : node.getChildren()) result = Math.max(result, depth(child) + 1); return result; }
    public static int textSize(MindNode node) { int size = node.getContent().length() + node.getNote().length(); for (MindNode child : node.getChildren()) size += textSize(child); return size; }
    private String validTitle(String text) { if (text == null || text.trim().isEmpty() || text.trim().length() > 200) throw new IllegalArgumentException("主题文字应为 1–200 字"); return text.trim(); }
    private void ensureTextCapacity(int added) { if (textSize(document.root) + added > MAX_TEXT_CHARS) throw new IllegalArgumentException("整张导图的文字和备注不能超过 40 万字"); }
    public boolean edit(MindNode node, String text, String note) {
        text = validTitle(text);
        if (note == null || note.length() > 5000) throw new IllegalArgumentException("备注不能超过 5000 字");
        if (node.getContent().equals(text) && node.getNote().equals(note)) return false;
        ensureTextCapacity(text.length() + note.length() - node.getContent().length() - node.getNote().length());
        checkpoint(); node.setContent(text); node.setNote(note); changed(); return true;
    }
    private void ensureCapacity(MindNode parent, int count, int depth) {
        if (count(document.root) + count > MAX_NODES) throw new IllegalArgumentException("每张导图最多支持 2000 个主题");
        if (parent.getLevel() + depth + 1 > MAX_DEPTH) throw new IllegalArgumentException("主题层级过深");
    }
    private void normalize(MindNode node, int level) { node.setLevel(level); for (MindNode child : node.getChildren()) normalize(child, level + 1); }
}
