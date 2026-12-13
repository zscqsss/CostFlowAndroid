package com.example.costflow.ui.settings

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.costflow.data.CostFlowRepository
import com.example.costflow.data.local.DatabaseProvider
import com.example.costflow.ui.components.CardGroup
import com.example.costflow.ui.components.GroupLabel
import com.example.costflow.ui.components.SoftDivider
import com.example.costflow.ui.components.UiTokens
import com.example.costflow.ui.components.pressFeedback
import com.example.costflow.ui.components.pressable
import com.example.costflow.ui.theme.BrandBlue
import com.example.costflow.util.XlsxCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SettingsPage { CATEGORY, ACCOUNT, BUDGET }

private data class SettingItem(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit
)

/** 对应 iOS SettingsView；备份改为单个 xlsx 双 sheet，并补上原版缺失的「从备份恢复」 */
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val repo = remember { CostFlowRepository(DatabaseProvider.get()) }
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf<SettingsPage?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(XlsxCodec.MIME)
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val bills = repo.exportCsvRows()
                    val loans = repo.exportLoanRows()
                    val bytes = XlsxCodec.build(bills, loans)
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("无法写入文件")
                    bills.size to loans.size
                }
            }
            result.onSuccess { (b, l) ->
                Toast.makeText(context, "已备份 $b 笔账单、$l 笔往来", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "导出失败：${it.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("读取文件失败")
                    if (XlsxCodec.isXlsx(bytes)) {
                        val sheets = XlsxCodec.parse(bytes)
                        repo.importBillRows(sheets.bills) to repo.importLoanRows(sheets.loans)
                    } else {
                        repo.importCsv(bytes.toString(Charsets.UTF_8)) to 0
                    }
                }
            }
            result.onSuccess { (b, l) ->
                Toast.makeText(context, "已恢复 $b 笔账单、$l 笔往来（追加导入）", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "恢复失败：${it.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 系统返回键 / MIUI 全面屏边缘手势 → 先回设置主页，而不是直接退出 App
    BackHandler(enabled = page != null) { page = null }

    when (page) {
        SettingsPage.CATEGORY -> CategoryManageScreen(repo) { page = null }
        SettingsPage.ACCOUNT -> AccountManageScreen(repo) { page = null }
        SettingsPage.BUDGET -> BudgetScreen(repo) { page = null }
        null -> Column(
            Modifier
                .fillMaxSize()
                .background(UiTokens.PageBackground)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                "设置",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 4.dp)
            )

            SettingGroup(
                "管理",
                listOf(
                    SettingItem(Icons.Filled.Category, "分类管理", "二级分类树、排序、图标与颜色") {
                        page = SettingsPage.CATEGORY
                    },
                    SettingItem(Icons.Filled.AccountBalanceWallet, "账户管理", "账户增删改、排序与余额") {
                        page = SettingsPage.ACCOUNT
                    },
                    SettingItem(Icons.Filled.Savings, "预算管理", "年度/月度/分类预算与复制上月") {
                        page = SettingsPage.BUDGET
                    }
                )
            )

            SettingGroup(
                "数据",
                listOf(
                    SettingItem(Icons.Filled.Upload, "导出备份", "单个 xlsx：账单 + 借还往来两个 sheet") {
                        exportLauncher.launch("CostFlow备份.xlsx")
                    },
                    SettingItem(Icons.Filled.Download, "从备份恢复", "兼容备份 xlsx 与 iOS 原版 CSV，追加导入不覆盖") {
                        importLauncher.launch(arrayOf("*/*"))
                    }
                )
            )

            SettingGroup(
                "关于",
                listOf(
                    SettingItem(Icons.Filled.Info, "版本", "1.2.0 · 数据仅存本机") {}
                )
            )
            Spacer(Modifier.size(24.dp))
        }
    }
}

@Composable
private fun SettingGroup(title: String, items: List<SettingItem>) {
    GroupLabel(title, Modifier.padding(horizontal = UiTokens.PagePadding))
    CardGroup(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = UiTokens.PagePadding)
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) SoftDivider()
            SettingRow(item)
        }
    }
}

@Composable
private fun SettingRow(item: SettingItem) {
    val feedback = pressFeedback()
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(feedback, item.onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(UiTokens.BrandSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(item.icon, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                item.subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = UiTokens.SecondaryText
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = UiTokens.SecondaryText,
            modifier = Modifier.size(20.dp)
        )
    }
}
