package no.berlar.matlager

import android.Manifest
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso
import androidx.test.espresso.action.ViewActions
import androidx.test.espresso.matcher.ViewMatchers
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.runBlocking
import no.berlar.matlager.data.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RegistrationUiTest {
    @get:Rule val permission = GrantPermissionRule.grant(Manifest.permission.CAMERA)
    @get:Rule val screen = createAndroidComposeRule<MainActivity>()
    private val repo get() = (screen.activity.application as MatlagerApplication).repository

    @Before fun prepare() {
        clear()
        runBlocking { repo.quickLocation("Testområde", "Hylle 1") }
        screen.waitUntil(15_000) { screen.onAllNodesWithText("Legg til vare").fetchSemanticsNodes().isNotEmpty() }
    }
    @After fun finish() { clear() }
    private fun clear() = runBlocking {
        repo.write {
            repo.dao.saveProfile(Profile(name="Telefon test"))
            repo.dao.clearUndo(); repo.dao.clearBatches(); repo.dao.clearSeen()
            repo.dao.clearProducts(); repo.dao.clearLocations(); repo.dao.clearAreas()
            repo.dao.setSettings(AppSettings())
        }
    }
    private fun hideKeyboard() = screen.runOnIdle {
        val window = screen.activity.window
        WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.ime())
    }

    private fun chooseShelf() {
        hideKeyboard()
        screen.onNodeWithText("Velg …").performScrollTo().performClick()
        screen.onNodeWithText("Testområde / Hylle 1").performClick()
    }
    private fun save() {
        hideKeyboard()
        screen.onNodeWithText("Lagre på lager").performScrollTo().assertIsEnabled().performClick()
    }
    private fun waitForDetails() {
        try {
            screen.waitUntil(10_000) { screen.onAllNodesWithText("stk på lager", substring = true).fetchSemanticsNodes().isNotEmpty() }
        } catch (error: ComposeTimeoutException) {
            throw AssertionError("Inventory: ${runBlocking { repo.dao.snapshot() }}\n${screen.onRoot().printToString()}", error)
        }
    }
    private fun screenshot(name: String) {
        screen.waitForIdle()
        ParcelFileDescriptor.AutoCloseInputStream(InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("screencap -p /sdcard/$name.png")).use { it.readBytes() }
    }

    @Test fun unknownBarcodeOffersLocalEntryAndRemembersChoice() {
        val app = screen.activity.application
        val previous = LookupChoice.read(app)
        try {
            LookupChoice.ASK.save(app)
            screen.onNodeWithText("Legg til vare").performClick()
            screen.onNodeWithText("Strekkoden på pakken").performScrollTo().performTextInput("12345670")
            hideKeyboard()
            screen.onNodeWithText("Fortsett").performScrollTo().performClick()
            screen.onNodeWithText("Tillat navnesøk").assertExists()
            screen.onNodeWithText("Skriv navn selv").performScrollTo().performClick()
            screen.waitForIdle()
            assertEquals(LookupChoice.LOCAL, LookupChoice.read(app))
            screen.activityRule.scenario.recreate()
            screen.onNodeWithText("Produktnavn").assertExists()
            screen.onNodeWithText("Tillat navnesøk").assertDoesNotExist()
            screen.onNodeWithText("Produktnavn").performTextInput("Lokal test")
            screen.onNodeWithText("Produktnavn").assertTextContains("Lokal test")
        } finally { previous.save(app) }
    }

    @Test fun scannerShortcutSavesWithoutBarcodeOrDateAndReusesProduct() {
        screen.onNodeWithText("Legg til vare").performClick()
        screen.onNodeWithText("Hold strekkoden foran kameraet").assertExists()
        screen.onNodeWithText("Legg til uten strekkode").assertIsDisplayed()
        screenshot("matlager-scanner")
        screen.onNodeWithText("Legg til uten strekkode").performClick()
        screen.onNodeWithText("Produktnavn").performTextInput("Ris uten kode")
        chooseShelf()
        screen.onNodeWithText("Dato (valgfritt)").performScrollTo()
        screen.onNodeWithText("Kalender").assertExists()
        screenshot("matlager-add")
        screen.onNodeWithText("Lagt til av").performScrollTo().performTextInput("Testperson")
        save()
        waitForDetails()
        screen.onNodeWithText("Uten dato").assertExists()
        screen.onNodeWithText("Lagt til av Testperson",substring=true).assertExists()
        val first = runBlocking { repo.dao.snapshot() }
        assertNull(first.products.single().barcode); assertNull(first.batches.single().dateEpochDay)
        screen.onNodeWithText("Legg til", substring = false).performClick()
        screen.onNodeWithText("Produktnavn").assertTextContains("Ris uten kode")
        screen.onNodeWithText("Dato (valgfritt)").performScrollTo().performTextInput("15.06.2027")
        save()
        waitForDetails()
        val after = runBlocking { repo.dao.snapshot() }
        assertEquals(1, after.products.size); assertEquals(2L, after.total(first.products.single().id))
        assertTrue(after.batches.any { it.dateEpochDay == LocalDate.of(2027, 6, 15).toEpochDay() })
    }

    @Test fun typedDateIsValidatedCalendarCanConfirmItAndDateCanBeRemoved() {
        screen.onNodeWithText("Legg til uten strekkode").performScrollTo().performClick()
        screen.onNodeWithText("Produktnavn").performTextInput("Sukker")
        chooseShelf()
        screen.onNodeWithText("Dato (valgfritt)").performScrollTo().performTextInput("310227")
        save()
        screen.waitForIdle()
        assertTrue(runBlocking { repo.dao.products().isEmpty() })
        screen.onNodeWithText("Dato (valgfritt)").performScrollTo().performTextReplacement("121229")
        screen.onNodeWithText("Skriv dato som", substring = true).assertDoesNotExist()
        screen.onNodeWithText("Dato (valgfritt)").assertIsNotFocused()
        screen.onNodeWithText("Kalender").performScrollTo().performClick()
        Espresso.onView(ViewMatchers.withId(android.R.id.button1)).perform(ViewActions.click())
        screen.onNodeWithText("Dato (valgfritt)").assertTextContains("12.12.29")
        screenshot("matlager-date")
        save()
        waitForDetails()
        assertEquals(LocalDate.of(2029, 12, 12).toEpochDay(), runBlocking { repo.dao.batches().single().dateEpochDay })
        screen.onNodeWithText("Endre / flytt").performScrollTo().performClick()
        screen.onNodeWithContentDescription("Fjern dato").performScrollTo().performClick()
        screen.onNodeWithText("Lagre", substring = false).performClick()
        screen.waitUntil(10_000) {
            runBlocking { repo.dao.batches().single().dateEpochDay == null } &&
                screen.onAllNodesWithText("Uten dato").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
