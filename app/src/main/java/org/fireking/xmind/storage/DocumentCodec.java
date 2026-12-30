package org.fireking.xmind.storage;

import com.google.gson.*;
import org.fireking.xmind.*;
import org.fireking.xmind.editor.*;
import java.util.*;

/** Versioned interchange format. Import validates before changing the active document. */
public final class DocumentCodec {
    public static final int MAX_BYTES = 4 * 1024 * 1024;
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    public String toJson(MindDocument document) {
        JsonObject object = new JsonObject();
        object.addProperty("format", "xmind-offline"); object.addProperty("version", MindDocument.VERSION);
        object.addProperty("id", document.id); object.addProperty("layout", document.layout.name());
        object.addProperty("lineStyle", document.lineStyle.name()); object.addProperty("updatedAt", document.updatedAt);
        object.addProperty("density", document.density);
        object.add("root", writeNode(document.root)); return GSON.toJson(object);
    }
    private JsonObject writeNode(MindNode node) {
        JsonObject object = new JsonObject();
        object.addProperty("id", node.getId()); object.addProperty("text", node.getContent());
        object.addProperty("note", node.getNote()); object.addProperty("color", node.getColor());
        object.addProperty("collapsed", node.isCollapsed()); object.addProperty("x", node.getX()); object.addProperty("y", node.getY());
        JsonArray children = new JsonArray(); for (MindNode child : node.getChildren()) children.add(writeNode(child));
        object.add("children", children); return object;
    }
    public MindDocument fromJson(String text) {
        if (text.length() > MAX_BYTES) throw new IllegalArgumentException("文件超过 4 MB");
        try {
            JsonObject object = JsonParser.parseString(text).getAsJsonObject();
            if (!"xmind-offline".equals(object.get("format").getAsString()) || object.get("version").getAsInt() != MindDocument.VERSION)
                throw new IllegalArgumentException("不支持的文件格式或版本");
            MindDocument document = new MindDocument(readNode(object.getAsJsonObject("root"), 0, new HashSet<>()));
            if (MindMapEditor.textSize(document.root) > MindMapEditor.MAX_TEXT_CHARS) throw new IllegalArgumentException("导图文字总量超过 40 万字");
            document.id = UUID.fromString(object.get("id").getAsString()).toString();
            document.layout = LayoutType.valueOf(object.get("layout").getAsString());
            document.lineStyle = LineStyle.valueOf(object.get("lineStyle").getAsString());
            document.density = object.has("density") ? object.get("density").getAsFloat() : 0;
            if (!Float.isFinite(document.density) || document.density < 0 || document.density > 10) throw new IllegalArgumentException("画布密度无效");
            document.updatedAt = object.has("updatedAt") ? object.get("updatedAt").getAsLong() : System.currentTimeMillis();
            return document;
        } catch (StackOverflowError error) { throw new IllegalArgumentException("文件嵌套层级过深"); }
        catch (RuntimeException error) {
            String message = error.getMessage() == null ? "文件结构不正确" : error.getMessage();
            throw new IllegalArgumentException("无法读取导图：" + message.substring(0, Math.min(message.length(), 200)), error);
        }
    }
    private MindNode readNode(JsonObject object, int depth, Set<String> ids) {
        if (depth > MindMapEditor.MAX_DEPTH) throw new IllegalArgumentException("主题层级超过 64 层");
        String id = UUID.fromString(object.get("id").getAsString()).toString();
        if (!ids.add(id)) throw new IllegalArgumentException("主题 ID 重复");
        if (ids.size() > MindMapEditor.MAX_NODES) throw new IllegalArgumentException("主题数量超过 2000 个");
        String text = object.get("text").getAsString().trim();
        if (text.isEmpty() || text.length() > 200) throw new IllegalArgumentException("主题文字应为 1–200 字");
        MindNode node = new MindNode(text); node.setId(id); node.setLevel(depth);
        String note = object.has("note") ? object.get("note").getAsString() : "";
        if (note.length() > 5000) throw new IllegalArgumentException("备注超过 5000 字");
        node.setNote(note); node.setColor(object.has("color") ? object.get("color").getAsInt() : 0);
        node.setCollapsed(object.has("collapsed") && object.get("collapsed").getAsBoolean());
        float x = object.has("x") ? object.get("x").getAsFloat() : 0, y = object.has("y") ? object.get("y").getAsFloat() : 0;
        if (!Float.isFinite(x) || !Float.isFinite(y) || Math.abs(x) > 10000000 || Math.abs(y) > 10000000) throw new IllegalArgumentException("主题坐标无效");
        node.setX(x); node.setY(y);
        for (JsonElement child : object.getAsJsonArray("children")) node.addChild(readNode(child.getAsJsonObject(), depth + 1, ids));
        return node;
    }
    public String toMarkdown(MindDocument document) {
        StringBuilder result = new StringBuilder("# ").append(escape(document.root.getContent())).append("\n\n");
        for (MindNode child : document.root.getChildren()) appendMarkdown(child, 0, result);
        return result.toString();
    }
    private String escape(String text) { return text.replace("&", "&amp;").replace("\\", "\\\\").replace("\n", " ").replace("\r", " ").replace("*", "\\*").replace("_", "\\_").replace("[", "\\[").replace("]", "\\]").replace("<", "&lt;").replace(">", "&gt;"); }
    private String unescape(String text) { return text.replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&").replaceAll("\\\\([\\\\*_\\[\\]])", "$1"); }
    private void appendMarkdown(MindNode node, int depth, StringBuilder result) {
        for (int i = 0; i < depth; i++) result.append("  ");
        result.append("- ").append(escape(node.getContent())).append('\n');
        for (MindNode child : node.getChildren()) appendMarkdown(child, depth + 1, result);
    }
    /** Markdown outline: one # title, two spaces per nested bullet; notes/styles use JSON. */
    public MindDocument fromMarkdown(String text) {
        if (text.length() > MAX_BYTES) throw new IllegalArgumentException("文件超过 4 MB");
        MindNode root = null; List<MindNode> stack = new ArrayList<>(); int count = 0;
        for (String raw : text.replace("\r", "").split("\n")) {
            if (raw.trim().isEmpty()) continue;
            if (root == null) {
                if (!raw.startsWith("# ")) throw new IllegalArgumentException("Markdown 首行应为 # 中心主题");
                root = new MindNode(validTitle(unescape(raw.substring(2)))); stack.add(root); count++; continue;
            }
            int spaces = 0; while (spaces < raw.length() && raw.charAt(spaces) == ' ') spaces++;
            String line = raw.substring(spaces);
            if (spaces % 2 != 0 || !(line.startsWith("- ") || line.startsWith("* ") || line.startsWith("+ ")))
                throw new IllegalArgumentException("请使用两空格缩进的 Markdown 列表");
            int depth = spaces / 2 + 1;
            if (depth > MindMapEditor.MAX_DEPTH || depth > stack.size()) throw new IllegalArgumentException("列表层级不连续或过深");
            if (++count > MindMapEditor.MAX_NODES) throw new IllegalArgumentException("主题数量超过 2000 个");
            MindNode node = new MindNode(validTitle(unescape(line.substring(2)))); node.setLevel(depth);
            stack.get(depth - 1).addChild(node);
            while (stack.size() > depth) stack.remove(stack.size() - 1);
            stack.add(node);
        }
        if (root == null) throw new IllegalArgumentException("文件为空");
        return new MindDocument(root);
    }
    private String validTitle(String title) { String value = title.trim(); if (value.isEmpty() || value.length() > 200) throw new IllegalArgumentException("主题文字应为 1–200 字"); return value; }
}
