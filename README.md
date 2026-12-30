# Mind Studio · Android 离线思维导图

一个使用 Kotlin / Java 和原生 Canvas 实现的离线思维导图编辑器。应用不需要账号或网络权限，文档保存在本机应用目录。

## 已实现

- **主题编辑**：新增子主题、同级主题，重命名、多行文本、备注、颜色，删除整条分支。
- **结构调整**：复制/粘贴分支，选择新的父主题，调整同级顺序；禁止把主题移动到自己的后代中。
- **撤销/重做**：文字、结构、颜色、折叠、布局和拖动操作均可撤销。最多保留 50 次操作，并按文档大小限制历史内存。
- **画布交互**：单击选中、双击编辑、长按拖动整个分支，空白区域平移、双指缩放、缩放按钮、适应画布、缩略导航图。
- **布局**：左右导图、向右逻辑图、向下/向上组织图、树形图、上下导图、顺/逆时针放射图；基于文本尺寸和子树范围安排间距。
- **折叠与搜索**：单分支折叠、全部展开、折叠到一级；搜索主题和备注，定位结果时展开其祖先。
- **文档管理**：新建、多文档列表、自动保存、恢复上次文档、删除导图。后台原子写入；切换文档前先保存，失败时保留当前内容并提示。
- **导入导出**：JSON 完整备份/恢复，Markdown 大纲导入/导出，PNG 导出当前展开的完整导图（不局限于屏幕视口）。使用 Android 系统文件选择器，不申请广泛存储权限。
- **键盘操作**：Tab 添加子主题，Enter 添加同级主题，F2 编辑，Delete 删除；Ctrl+Z / Ctrl+Shift+Z / Ctrl+Y 撤销重做，Ctrl+C / Ctrl+V 复制粘贴分支，Ctrl+F 搜索，Ctrl+S 保存。

## 使用

底部工具栏可横向滑动。“样式/备注”包含备注、颜色、复制、粘贴、修改父主题和排序。“文件”管理文档及导入导出，“更多”提供整体布局和折叠操作。

长按移动分支只改变坐标；修改父子关系使用“样式/备注 → 移动到其他主题”。重新整理布局会覆盖手动坐标，此操作可撤销。

删除主题可以撤销；删除整张文档需要确认且不可撤销。应用卸载会移除本机文档，请用 JSON 导出重要内容。

## 文件格式与范围

**JSON** 是本项目的版本化格式，`format` 为 `xmind-offline`，`version` 为 `1`。包含文档 ID、布局、连线样式，以及节点的 ID、文本、备注、颜色、坐标、折叠状态和子节点。导入时会生成新的文档 ID，避免覆盖已有导图。

**Markdown** 使用一个一级标题表示中心主题，以每层两个空格缩进的无序列表表示子主题：

```markdown
# 项目计划

- 目标
  - 第一阶段
  - 第二阶段
- 待办
```

Markdown 仅交换主题大纲；多行主题会转为单行，不包含备注、颜色、坐标或折叠状态。需要无损往返时使用 JSON。

**PNG** 包含当前展开的节点和连线，不包含选中框、搜索高亮或工具栏。最长边不超过 4096 像素，像素总量不超过约 1200 万；大导图会缩小输出。

当前限制：每张导图最多 2000 个主题、64 层；主题最多 200 字、备注最多 5000 字，所有主题与备注总计最多 40 万字；导入文件最多 4 MB。

当前版本不支持 XMind 官方 `.xmind` 文件、自由关联线、附件、云同步或多人协作。

## 代码结构

```text
app/src/main/java/org/fireking/xmind/
├── MainActivity.kt            # 编辑界面、对话框、文件选择器、快捷键
├── MindMapView.kt             # 文本测量、Canvas 绘制、手势、缩略图、PNG 渲染
├── MindNode.java              # 节点数据模型
├── editor/
│   ├── MindDocument.java      # 文档模型及初始示例
│   ├── MindMapEditor.java     # 纯 Java 编辑命令、树操作、历史、搜索
│   └── EditorViewModel.kt     # 跨配置变化状态、后台 IO、自动保存
├── layout/
│   ├── LayoutEngine.java     # 统一的尺寸感知布局引擎
│   ├── LayoutStrategy.java   # 布局策略接口
│   └── *LayoutStrategy.java  # 各布局的入口适配
├── storage/
│   ├── DocumentCodec.java    # JSON / Markdown 转换与导入校验
│   └── DocumentRepository.kt # 本机多文档及 AtomicFile 保存
└── model/MindNodeBuilder.java
```

数据流：界面命令 → 编辑器历史快照与节点修改 → 布局/绘制 → 后台自动保存。手势、文件 IO 和树操作分别处理，布局算法可独立进行 JVM 测试。

## 构建与测试

- JDK 17
- Android SDK Platform 34（最低运行 API 24）
- Gradle 8.9、Android Gradle Plugin 8.7.3、Kotlin 1.9.24
- 使用 Android Studio 打开项目，或配置 `ANDROID_HOME` 后执行：

```sh
sh gradlew testDebugUnitTest assembleDebug
sh gradlew connectedDebugAndroidTest
```

`EditorTest` 覆盖历史恢复、分支操作、容量限制、搜索、导入校验、格式往返、布局重叠和放射方向。

`EditorInstrumentedTest` 在 Android 设备上通过实际界面验证创建/编辑、撤销重做、折叠后搜索、保存内容、PNG 渲染和 Activity 重建；它会创建并删除自己的验收文档。

生成的 APK：`app/build/outputs/apk/debug/app-debug.apk`。
