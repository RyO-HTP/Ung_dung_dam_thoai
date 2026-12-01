/**
 * Khung bố cục chung của app Đàm Thoại theo kiểu iOS:
 * - Điện thoại: thanh tab dưới cùng gồm Kênh · Thành viên · Cài đặt.
 * - Tablet / màn hình gập: thanh điều hướng dọc bên trái với cùng ba mục.
 * Thanh tab chỉ hiện ở ba màn chính; các màn con (Hồ sơ, Quản lý sự kiện…) toàn màn hình.
 */
package com.example.damthoai.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.damthoai.resources.Res
import com.example.damthoai.resources.ic_radio
import com.example.damthoai.resources.ic_sliders
import com.example.damthoai.resources.ic_users
import com.example.damthoai.ui.components.IosType
import com.example.damthoai.ui.theme.Pal
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private data class Tab(val route: String, val label: String, val icon: DrawableResource)

private val tabs = listOf(
    Tab(AppRoute.ChannelList.route, "Kênh", Res.drawable.ic_radio),
    Tab(AppRoute.EventMembers.route, "Thành viên", Res.drawable.ic_users),
    Tab(AppRoute.Settings.route, "Cài đặt", Res.drawable.ic_sliders),
)

@Composable
fun AdaptiveAppLayout(
    /** true khi chiều rộng màn hình < 600dp (điện thoại dọc). */
    isCompact: Boolean,
    startDestination: String = AppRoute.Onboarding.route,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: startDestination
    val showTabs = tabs.any { it.route == currentRoute }
    val onTab: (String) -> Unit = { route -> navController.switchTab(currentRoute, route) }

    if (isCompact) {
        Column(modifier.fillMaxSize().background(Pal.groupedBg)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AppNavHost(navController = navController, modifier = Modifier.fillMaxSize(), startDestination = startDestination)
            }
            if (showTabs) IosTabBar(currentRoute, onTab)
        }
    } else {
        Row(modifier.fillMaxSize().background(Pal.groupedBg)) {
            if (showTabs) {
                SideTabRail(currentRoute, onTab)
                Box(Modifier.width(0.5.dp).fillMaxHeight().background(Pal.separator))
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                AppNavHost(navController = navController, modifier = Modifier.fillMaxSize(), startDestination = startDestination)
            }
        }
    }
}

private fun NavHostController.switchTab(currentRoute: String, route: String) {
    if (currentRoute == route) return
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun IosTabBar(currentRoute: String, onTab: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Pal.bar)
            .navigationBarsPadding()
    ) {
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(Pal.separator))
        Row(Modifier.fillMaxWidth().height(50.dp), verticalAlignment = Alignment.CenterVertically) {
            tabs.forEach { tab ->
                TabItem(tab, selected = tab.route == currentRoute, onClick = { onTab(tab.route) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SideTabRail(currentRoute: String, onTab: (String) -> Unit) {
    Column(
        Modifier
            .width(88.dp)
            .fillMaxHeight()
            .background(Pal.bar)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        tabs.forEach { tab ->
            TabItem(tab, selected = tab.route == currentRoute, onClick = { onTab(tab.route) }, modifier = Modifier.height(64.dp))
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun TabItem(tab: Tab, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = if (selected) Pal.tint else Pal.secondaryLabel
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
    ) {
        Icon(painterResource(tab.icon), contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(2.dp))
        Text(tab.label, style = IosType.Tab, color = color)
    }
}
