package com.mandarinpirate.pinetimegear.ui.screens.scan.components

import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import com.mandarinpirate.pinetimegear.ui.screens.scan.BottomNavRoutes

@Composable
fun BottomNavBar(
    currentDestination: NavDestination?,
    selectNewDestination: (BottomNavRoutes) -> Unit
) {
    NavigationBar(windowInsets = NavigationBarDefaults.windowInsets) {
        BottomNavRoutes.entries.forEach { destination ->
            NavigationBarItem(
                selected = currentDestination?.hasRoute(destination.routeClass) == true,
                onClick = { selectNewDestination(destination) },
                icon = {
                    Icon(
                        imageVector = ImageVector.vectorResource(destination.icon),
                        contentDescription = ""
                    )
                },
                label = { Text(stringResource(destination.label)) }
            )
        }
    }
}
