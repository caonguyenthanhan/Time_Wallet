package com.timewallet.mvp.ui.i18n

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.core.os.ConfigurationCompat
import com.timewallet.mvp.domain.i18n.AppLanguage
import com.timewallet.mvp.domain.i18n.AppLocale
import java.util.Locale

/**
 * Reactive UI locale provided across the Compose hierarchy (`MainActivity` & `WallyFloatingService`).
 * Changing [AppLanguage] in Settings recomposes all screens immediately without restarting the Activity.
 */
val LocalAppLocale = staticCompositionLocalOf { AppLocale.VI }

@Composable
@ReadOnlyComposable
fun tr(vi: String, en: String): String = LocalAppLocale.current.tr(vi, en)

fun systemAppLocale(): AppLocale {
    val sysLocale = runCatching {
        ConfigurationCompat.getLocales(Resources.getSystem().configuration)[0]
    }.getOrNull() ?: Locale.getDefault()
    return AppLocale.fromSystemLocale(sysLocale)
}

fun AppLanguage.resolveFromSystem(): AppLocale = resolve(
    runCatching {
        ConfigurationCompat.getLocales(Resources.getSystem().configuration)[0]
    }.getOrNull() ?: Locale.getDefault()
)

fun Context.localizedFor(locale: AppLocale): Context {
    val config = Configuration(resources.configuration)
    config.setLocale(locale.javaLocale)
    return createConfigurationContext(config)
}
