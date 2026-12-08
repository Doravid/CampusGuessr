// David Peterson + Thanh Ho
package wpics.campusguessr.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.History
import androidx.compose.ui.graphics.vector.ImageVector

// Enum for 5 required destinations + icons

object Destinations {
    const val DASHBOARD = "Dashboard"
    const val CONTEXT_LOGIC = "Context"
    const val PRIVACY = "Privacy"
    const val SETTINGS = "Settings"
    const val HISTORY = "History"
}

sealed class AppDestination (
    val destination: String,
    val icon: ImageVector
) {
    object Dashboard : AppDestination(Destinations.DASHBOARD, Icons.Default.Dashboard)
    object ContextLogic : AppDestination(Destinations.CONTEXT_LOGIC, Icons.Default.AccountTree)
    object Privacy : AppDestination(Destinations.PRIVACY, Icons.Default.Shield)
    object Settings : AppDestination(Destinations.SETTINGS, Icons.Default.Settings)
    object History : AppDestination(Destinations.HISTORY, Icons.Default.History)
}