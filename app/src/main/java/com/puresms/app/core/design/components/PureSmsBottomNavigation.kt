package com.puresms.app.core.design.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.puresms.app.core.design.theme.pureSmsColors
import com.puresms.app.core.design.theme.pureSmsSpacing

data class PureSmsNavigationItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun PureSmsBottomNavigation(
    items: List<PureSmsNavigationItem>,
    selectedRoute: String,
    onSelect: (String) -> Unit
) {
    val semantic = MaterialTheme.pureSmsColors
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        items.forEach { item ->
            val selected = selectedRoute == item.route
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(item.route) },
                icon = {
                    Icon(item.icon, contentDescription = item.label,
                        modifier = androidx.compose.ui.Modifier.size(MaterialTheme.pureSmsSpacing.iconMedium))
                },
                label = { Text(item.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = semantic.navigationSelected,
                    selectedTextColor = semantic.navigationSelected,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    unselectedIconColor = semantic.navigationUnselected,
                    unselectedTextColor = semantic.navigationUnselected
                )
            )
        }
    }
}
