

# 🌳 Android Mind Map / Android 思维导图

<div align="center">

[![Platform](https://img.shields.io/badge/platform-Android-green.svg)](https://developer.android.com)
[![Language](https://img.shields.io/badge/language-Kotlin-blue.svg)](https://kotlinlang.org)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)

[English](#english) | [中文](#中文)

</div>

---

## 🌟 English

### 📱 Introduction
An Android mind map application that supports multiple layout styles and interactive operations. Built with design patterns for better maintainability and extensibility.

### 🏗️ Architecture & Design Patterns
- **Strategy Pattern**: Different layout algorithms implementation
- **Factory Pattern**: Layout strategy creation
- **Builder Pattern**: Mind map node construction
- **Observer Pattern**: Node event handling
- **MVC Pattern**: Basic project architecture

### 📂 Project Structure
```
app/src/main/java/org/fireking/xmind/
├── layout/                 # Layout strategies
│   ├── LayoutStrategy.java        # Layout strategy interface
│   ├── LayoutFactory.java         # Layout factory
│   ├── HorizontalLayoutStrategy.java      # Horizontal layout implementation
│   ├── VerticalLayoutStrategy.java        # Vertical layout implementation
│   ├── RadialLayoutStrategy.java          # Radial layout implementation
│   ├── TreeLayoutStrategy.java            # Tree layout implementation
│   └── BalancedLayoutStrategy.java        # Balanced layout implementation
├── model/                  # Data models
│   └── MindNodeBuilder.java       # Node builder
├── MindMapView.java        # Custom view for mind map
├── MindNode.java           # Node data structure
├── LayoutType.java         # Layout type enum
├── LineStyle.java          # Line style enum
└── MainActivity.kt         # Main activity
```

### ✨ Features
- 📋 **Multiple Layout Styles**:
  - 🔄 Horizontal Layout
  - ↕️ Vertical Layout (Up/Down)
  - 🌟 Radial Layout (Clockwise/Anticlockwise)
  - 🌲 Tree Layout
  - ⚖️ Balanced Layout
- 🎨 **Visual Effects**:
  - 🎯 Node Selection
  - 🌈 Gradient Colors
  - 💫 Smooth Animations
- 🔧 **Interactive Operations**:
  - 👆 Node Click
  - ✋ Node Drag
  - 🔍 Zoom & Pan
- 〽️ **Connection Styles**:
  - 📏 Straight Lines
  - 💫 Bezier Curves

### 📝 Usage Example
```kotlin
// 1. Add MindMapView to your layout
<org.fireking.xmind.MindMapView
    android:id="@+id/mindMapView"
    android:layout_width="match_parent"
    android:layout_height="match_parent" />

// 2. Create mind map in your activity
class MainActivity : AppCompatActivity(), MindMapView.NodeEventListener {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        mindMapView = findViewById(R.id.mindMapView)
        mindMapView.addNodeEventListener(this)
        
        // Create root node using builder pattern
        val rootNode = MindNodeBuilder("Android Development")
            .setPosition(screenWidth / 2, screenHeight / 2)
            .setLevel(0)
            .build()
            
        mindMapView.setRootNode(rootNode)
    }
    
    override fun onNodeClick(node: MindNode) {
        // Handle node click
    }
    
    override fun onNodeDrag(node: MindNode, dx: Float, dy: Float) {
        // Handle node drag
    }
}
```

### ⚠️ Notes
- 💻 Recommended for larger screens
- 🚀 Consider performance with many nodes
- 🔧 Adjust spacing parameters as needed

### 📅 Roadmap
- [ ] 📝 Node editing
- [ ] 💾 Data persistence
- [ ] 📤 Import/Export
- [ ] 🎨 Theme customization
- [ ] ➕ More layout algorithms

---

## 🌟 中文

### 📱 简介
一个支持多种布局样式和交互操作的 Android 思维导图应用。采用设计模式构建，具有良好的可维护性和扩展性。

### 🏗️ 架构与设计模式
- **策略模式**: 实现不同的布局算法
- **工厂模式**: 创建布局策略
- **建造者模式**: 构建思维导图节点
- **观察者模式**: 处理节点事件
- **MVC模式**: 基本项目架构

### 📂 项目结构
```
app/src/main/java/org/fireking/xmind/
├── layout/                 # 布局策略
│   ├── LayoutStrategy.java        # 布局策略接口
│   ├── LayoutFactory.java         # 布局工厂
│   ├── HorizontalLayoutStrategy.java      # 水平布局实现
│   ├── VerticalLayoutStrategy.java        # 垂直布局实现
│   ├── RadialLayoutStrategy.java          # 辐射布局实现
│   ├── TreeLayoutStrategy.java            # 树形布局实现
│   └── BalancedLayoutStrategy.java        # 均衡布局实现
├── model/                  # 数据模型
│   └── MindNodeBuilder.java       # 节点构建器
├── MindMapView.java        # 自定义视图
├── MindNode.java           # 节点数据结构
├── LayoutType.java         # 布局类型枚举
├── LineStyle.java          # 连线样式枚举
└── MainActivity.kt         # 主活动
```

### ✨ 功能特点
- 📋 **多种布局样式**:
  - 🔄 水平布局
  - ↕️ 垂直布局（向上/向下）
  - 🌟 辐射布局（顺时针/逆时针）
  - 🌲 树形布局
  - ⚖️ 均衡布局
- 🎨 **视觉效果**:
  - 🎯 节点选中
  - 🌈 渐变色彩
  - 💫 平滑动画
- 🔧 **交互操作**:
  - 👆 节点点击
  - ✋ 节点拖拽
  - 🔍 缩放平移
- 〽️ **连接样式**:
  - 📏 直线连接
  - 💫 贝塞尔曲线

### ⚠️ 注意事项
- 💻 建议在较大屏幕设备上使用
- 🚀 节点数量过多时注意性能影响
- 🔧 可以通过调整间距参数优化显示效果

### 📅 后续规划
- [ ] 📝 支持节点编辑
- [ ] 💾 数据持久化
- [ ] 📤 导入导出功能
- [ ] 🎨 主题定制
- [ ] ➕ 更多布局算法

---

<div align="center">

**Made with ❤️ by [FireKing]**

</div>
