package com.example.costflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import com.example.costflow.data.local.DatabaseProvider
import com.example.costflow.ui.CostFlowRoot
import com.example.costflow.ui.theme.CostFlowTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DatabaseProvider.init(applicationContext)
        // 先写入预置分类/账户再渲染，避免首帧拿到空列表
        lifecycleScope.launch {
            runCatching { DatabaseProvider.seed() }
            setContent {
                CostFlowTheme {
                    CostFlowRoot()
                }
            }
        }
    }
}
