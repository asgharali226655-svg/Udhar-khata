package com.example.util

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object LocaleHelper {
    fun wrapContext(base: Context, languageCode: String): Context {
        val locale = if (languageCode == "ur") {
            Locale("ur", "PK")
        } else {
            Locale.ENGLISH
        }
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
