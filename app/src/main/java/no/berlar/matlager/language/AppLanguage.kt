package no.berlar.matlager.language

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object AppLanguage {
    private fun prefs(context: Context) = context.getSharedPreferences("language", Context.MODE_PRIVATE)
    fun choice(context: Context) = prefs(context).getString("choice", "nb") ?: "nb"

    fun select(context: Context, choice: String) {
        require(choice == "system" || Language.entries.any { it.tag == choice })
        prefs(context).edit().putString("choice", choice).apply()
        refresh(context.applicationContext)
    }

    fun refresh(context: Context) {
        Language.current = Language.resolve(choice(context), context.resources.configuration.locales[0])
    }

    fun wrap(base: Context): Context {
        refresh(base)
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(Language.current.tag))
        return base.createConfigurationContext(config)
    }

    fun privacyFile(language: Language = Language.current) =
        if (language == Language.NB) "privacy.txt" else "privacy-" + language.tag + ".txt"
}
