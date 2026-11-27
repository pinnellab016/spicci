package it.pinnella.spicci.ui.components

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/**
 * Runs [content] with an Italian configuration. The app speaks Italian only, but Material
 * components such as the date picker take their texts and date formats from the phone's
 * language: this keeps them Italian on a phone set to another language.
 */
@Composable
fun WithItalianLocale(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val italianConfiguration = remember(configuration) {
        Configuration(configuration).apply { setLocale(Locale.ITALIAN) }
    }
    val italianContext = remember(context, italianConfiguration) {
        context.createConfigurationContext(italianConfiguration)
    }
    CompositionLocalProvider(
        LocalConfiguration provides italianConfiguration,
        LocalContext provides italianContext,
        content = content,
    )
}
