package org.fireking.xmind

import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.fireking.xmind.model.MindNodeBuilder

class MainActivity : AppCompatActivity(), MindMapView.NodeEventListener {
    
    private lateinit var mindMapView: MindMapView
    private lateinit var btnLineStyle: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        mindMapView = findViewById(R.id.mindMapView)
        mindMapView.addNodeEventListener(this)
        btnLineStyle = findViewById(R.id.btnLineStyle)
        
        // 初始化布局按钮点击事件
        setupLayoutButtons()
        
        // 创建示例数据
        createDemoMindMap()
        
        // 确保初始状态是曲线
        mindMapView.setLineStyle(LineStyle.BEZIER)
    }

    private fun setupLayoutButtons() {
        // 布局按钮映射
        val layoutButtons = mapOf(
            R.id.btnHorizontal to LayoutType.HORIZONTAL,
            R.id.btnVerticalDown to LayoutType.VERTICAL_DOWN,
            R.id.btnVerticalUp to LayoutType.VERTICAL_UP,
            R.id.btnRadialClockwise to LayoutType.RADIAL_CLOCKWISE,
            R.id.btnRadialAnticlockwise to LayoutType.RADIAL_ANTICLOCKWISE,
            R.id.btnTree to LayoutType.TREE,
            R.id.btnBalancedHorizontal to LayoutType.BALANCED_HORIZONTAL,
            R.id.btnBalancedVertical to LayoutType.BALANCED_VERTICAL
        )

        // 设置布局按钮点击事件
        layoutButtons.forEach { (buttonId, layoutType) ->
            findViewById<Button>(buttonId).setOnClickListener {
                mindMapView.switchLayout(layoutType)
            }
        }

        // 设置连线样式切换按钮
        btnLineStyle.setOnClickListener {
            val newStyle = if (mindMapView.getLineStyle() == LineStyle.BEZIER) {
                LineStyle.STRAIGHT
            } else {
                LineStyle.BEZIER
            }
            mindMapView.setLineStyle(newStyle)
            btnLineStyle.text = if (newStyle == LineStyle.BEZIER) {
                "当前：曲线"
            } else {
                "当前：直线"
            }
        }
    }

    private fun createDemoMindMap() {
        // 获取屏幕尺寸
        val displayMetrics = resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels.toFloat()
        val screenHeight = displayMetrics.heightPixels.toFloat()
        
        // 创建根节点
        val rootNode = MindNodeBuilder("Android开发")
            .setPosition(screenWidth / 2, screenHeight / 2)
            .setLevel(0)
            .build()

        // === 左侧分支：UI开发 ===
        val uiDev = MindNodeBuilder("UI开发")
            .setPosition(screenWidth / 3, screenHeight / 3)
            .setLevel(1)
            .build()
        
        val views = MindNodeBuilder("View体系")
            .setPosition(screenWidth * 0.2f, screenHeight * 0.25f)
            .setLevel(2)
            .build()
        
        val layout = MindNodeBuilder("布局优化")
            .setPosition(screenWidth * 0.3f, screenHeight * 0.25f)
            .setLevel(2)
            .build()
        
        val animation = MindNodeBuilder("动画效果")
            .setPosition(screenWidth * 0.4f, screenHeight * 0.25f)
            .setLevel(2)
            .build()

        // View体系的子节点
        val customView = MindNodeBuilder("自定义View")
            .setPosition(screenWidth * 0.15f, screenHeight * 0.15f)
            .setLevel(3)
            .build()
        
        val viewGroup = MindNodeBuilder("ViewGroup")
            .setPosition(screenWidth * 0.25f, screenHeight * 0.15f)
            .setLevel(3)
            .build()

        // === 右侧分支：架构设计 ===
        val architecture = MindNodeBuilder("架构设计")
            .setPosition(screenWidth * 2 / 3, screenHeight / 3)
            .setLevel(1)
            .build()
        
        val mvvm = MindNodeBuilder("MVVM")
            .setPosition(screenWidth * 0.6f, screenHeight * 0.25f)
            .setLevel(2)
            .build()
        
        val lifecycle = MindNodeBuilder("生命周期")
            .setPosition(screenWidth * 0.7f, screenHeight * 0.25f)
            .setLevel(2)
            .build()
        
        val navigation = MindNodeBuilder("页面导航")
            .setPosition(screenWidth * 0.8f, screenHeight * 0.25f)
            .setLevel(2)
            .build()

        // MVVM的子节点
        val viewModel = MindNodeBuilder("ViewModel")
            .setPosition(screenWidth * 0.55f, screenHeight * 0.15f)
            .setLevel(3)
            .build()
        
        val liveData = MindNodeBuilder("LiveData")
            .setPosition(screenWidth * 0.65f, screenHeight * 0.15f)
            .setLevel(3)
            .build()

        // 生命周期的子节点
        val activity = MindNodeBuilder("Activity")
            .setPosition(screenWidth * 0.75f, screenHeight * 0.15f)
            .setLevel(3)
            .build()
        
        val fragment = MindNodeBuilder("Fragment")
            .setPosition(screenWidth * 0.85f, screenHeight * 0.15f)
            .setLevel(3)
            .build()

        // === 构建节点树 ===
        // 添加一级节点到根节点
        rootNode.apply {
            addChild(uiDev)
            addChild(architecture)
        }

        // 添加UI开发的子节点
        uiDev.apply {
            addChild(views)
            addChild(layout)
            addChild(animation)
        }

        // 添加View体系的子节点
        views.apply {
            addChild(customView)
            addChild(viewGroup)
        }

        // 添加技术实现的子节点
        architecture.apply {
            addChild(mvvm)
            addChild(lifecycle)
            addChild(navigation)
        }

        // 添加MVVM的子节点
        mvvm.apply {
            addChild(viewModel)
            addChild(liveData)
        }

        // 添加生命周期的子节点
        lifecycle.apply {
            addChild(activity)
            addChild(fragment)
        }

        // 设置根节点到视图
        mindMapView.setRootNode(rootNode)
    }

    override fun onNodeClick(node: MindNode) {
        Toast.makeText(this, "点击了: ${node.content}", Toast.LENGTH_SHORT).show()
    }

    override fun onNodeDrag(node: MindNode, dx: Float, dy: Float) {
        // 可以在这里处理节点拖动事件
    }
}