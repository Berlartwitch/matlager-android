package no.berlar.matlager.data

import android.content.Context

/** This device's consent never travels in a backup or a shared inventory. */
enum class LookupChoice {
    ASK, LOCAL, ONLINE;

    fun save(context: Context) {
        prefs(context).edit().putString("lookup", name).apply()
    }

    companion object {
        private fun prefs(context: Context) = context.getSharedPreferences("privacy", Context.MODE_PRIVATE)

        fun read(context: Context): LookupChoice {
            val value = prefs(context).getString("lookup", null)
            return entries.firstOrNull { it.name == value } ?: ASK
        }
    }
}
