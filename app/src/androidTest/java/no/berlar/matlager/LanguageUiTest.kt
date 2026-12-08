package no.berlar.matlager

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import no.berlar.matlager.language.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class LanguageUiTest {
    @get:Rule val screen = createAndroidComposeRule<MainActivity>()
    private fun waitFor(label: String) {
        screen.waitUntil(15000) { screen.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun switchLanguageFromSettingsAndKeepItAcrossRecreation() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val original = AppLanguage.choice(app)
        try {
            waitFor("Legg til vare")
            screen.onNodeWithContentDescription("Innstillinger").performClick()
            var previous = "Norsk bokmål"
            for ((lang, title, add) in listOf(
                Triple(Language.EN, "Settings", "Add item"),
                Triple(Language.SV, "Inställningar", "Lägg till vara"),
                Triple(Language.DA, "Indstillinger", "Tilføj vare"),
                Triple(Language.NB, "Innstillinger", "Legg til vare")
            )) {
                waitFor(previous)
                screen.onNodeWithText(previous).performClick()
                screen.onNodeWithText(lang.nativeName).performClick()
                waitFor(title)
                screen.activityRule.scenario.recreate()
                waitFor(title)
                assertEquals(lang.tag, AppLanguage.choice(app))
                assertEquals(lang.tag, screen.activity.resources.configuration.locales[0].language)
                val policy = app.assets.open(AppLanguage.privacyFile()).bufferedReader().use { it.readText() }
                for (term in listOf("Open Food Facts", "Google ML Kit", "EMQX", "Mosquitto",
                    "no.berlar.matlager.app", "github.com/Berlartwitch/matlager-android/issues/new")) {
                    assertTrue("Missing $term in $lang", policy.contains(term))
                }
                screen.onNodeWithText(Words.POLICY()).performClick()
                screen.onNodeWithText(Words.ONLINE_POLICY()).assertExists()
                screen.onNodeWithText(Words.HIDE_PRIVACY_INFORMATION()).performClick()
                screen.onNodeWithContentDescription(Words.BACK()).performClick()
                waitFor(add)
                screen.onNodeWithContentDescription(title).performClick()
                previous = lang.nativeName
            }
        } finally { AppLanguage.select(app, original) }
    }
}
