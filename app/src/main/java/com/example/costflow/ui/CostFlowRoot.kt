package com.example.costflow.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.costflow.ui.accounts.AccountsScreen
import com.example.costflow.ui.charts.ChartsScreen
import com.example.costflow.ui.components.UiTokens
import com.example.costflow.ui.home.HomeScreen
import com.example.costflow.ui.settings.SettingsScreen
import com.example.costflow.ui.theme.BrandBlue
import com.example.costflow.ui.theme.CardBackground

private data class TabSpec(val label: String, val icon: ImageVector)

private val tabs = listOf(
    TabSpec("首页", Icons.AutoMirrored.Filled.ListAlt),
    TabSpec("图表", Icons.Filled.PieChart),
    TabSpec("账户", Icons.Filled.CreditCard),
    TabSpec("设置", Icons.Filled.Settings)
)

@Composable
fun CostFlowRoot() {
    var selected by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = UiTokens.PageBackground,
        bottomBar = {
            NavigationBar(
                containerColor = CardBackground,
                tonalElevation = 0.dp
            ) {
                tabs.forEachIndexed { index, tab ->
                    val active = selected == index
                    NavigationBarItem(
                        selected = active,
                        onClick = { selected = index },
                        icon = {
                            Box(
                                Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(if (active) UiTokens.BrandSoft else Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (active) BrandBlue else UiTokens.SecondaryText,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        },
                        label = {
                            Text(
                                tab.label,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                style = androidx.compose.material3.MaterialTheme.typography.labelMedium
                            )
                        },
                        alwaysShowLabel = true,
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = Color.Transparent,
                            selectedIconColor = BrandBlue,
                            unselectedIconColor = UiTokens.SecondaryText,
                            selectedTextColor = BrandBlue,
                            unselectedTextColor = UiTokens.SecondaryText
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).background(UiTokens.PageBackground)) {
            when (selected) {
                0 -> HomeScreen()
                1 -> ChartsScreen()
                2 -> AccountsScreen()
                3 -> SettingsScreen()
            }
        }
    }
}
