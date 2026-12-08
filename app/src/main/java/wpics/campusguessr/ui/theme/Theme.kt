// David Peterson + Thanh Ho
package wpics.campusguessr.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = WpiCrimson,
    secondary = WpiGray,
    background = DarkBackground
)

private val LightColorScheme = lightColorScheme(
    primary = WpiCrimson,
    secondary = WpiGray,
    background = LightBackground
)

@Composable
fun CampusGuessrTheme(
    isDarkTheme: Boolean,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (isDarkTheme) DarkColorScheme else LightColorScheme,
        content = content
    )
}