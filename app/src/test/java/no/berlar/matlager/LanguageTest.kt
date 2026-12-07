package no.berlar.matlager

import java.util.Locale
import no.berlar.matlager.data.*
import no.berlar.matlager.language.*
import org.junit.Assert.*
import org.junit.Test

class LanguageTest {
    @Test fun allMessagesHaveMatchingArgumentsAndRenderInEveryLanguage() {
        val original = Language.current
        try {
            val pending = Words.SYNC_PROGRESS.notice(1, 3)
            for (language in Language.entries) {
                Language.current = language
                for (word in Words.entries) {
                    val template = word.template(language)
                    assertTrue(word.name, template.isNotBlank())
                    val count = Regex("%s").findAll(word.nb).count()
                    assertEquals(word.name, count, Regex("%s").findAll(template).count())
                    word(*Array(count) { "100% milk" })
                }
                assertEquals(Words.SYNC_PROGRESS(1, 3), pending.render())
                assertTrue(Words.DELETE_PROMPT().contains(Words.DELETE_WORD()))
                assertTrue(Words.AUTHOR_AND_TIME("100% %s", "12.12.2029").contains("100% %s"))
            }
        } finally { Language.current = original }
    }

    @Test fun languageChoiceAndLegacyFormats() {
        assertEquals(Language.SV, Language.resolve("system", Locale.forLanguageTag("sv-SE")))
        assertEquals(Language.NB, Language.resolve("system", Locale.GERMANY))
        assertEquals(Language.DA, Language.resolve("da", Locale.US))
        val original = Language.current
        try {
            val json = """{"status":1,"product":{"product_name_nb":"Melk","product_name_en":"Milk","product_name_sv":"Mjölk","product_name_da":"Mælk"}}"""
            for ((lang, name) in Language.entries.zip(listOf("Melk","Milk","Mjölk","Mælk"))) {
                Language.current = lang
                assertEquals(name, ProductLookup.readName(json))
                assertEquals(DateKind.BEST_BEFORE, DateKind.parse("Best før"))
                assertEquals("Best før", DateKind.BEST_BEFORE.label)
                assertEquals("12.12.2029", DateEntry.format(requireNotNull(DateEntry.parse("121229"))))
            }
        } finally { Language.current = original }
    }
}
