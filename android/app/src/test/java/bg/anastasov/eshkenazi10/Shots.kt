package bg.anastasov.eshkenazi10

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the main screens to PNG files in CI so they can be checked before a release. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class Shots {
    @get:Rule val rule = createComposeRule()

    @Before
    fun seed() {
        Store.offline = true
        Store.init(ApplicationProvider.getApplicationContext())
        val key = monthKey()
        Store.months.clear()
        Store.months[shiftMonth(key, -1)] = Month(BASE.map { if (it.id == "power") it.copy(price = "37") else if (it.id == "liftpower") it.copy(price = "14") else it }, (1..7).associateWith { "2026-11-14" })
        Store.months[key] = Month(BASE.map { if (it.id == "power") it.copy(price = "41,20") else it }, mapOf(1 to "2026-12-02", 3 to "2026-12-05", 6 to "2026-12-08"), "2026-12-10T08:00:00Z")
        Store.loaded = true
        Store.status = "Актуално"
        Store.vaultRaw = org.json.JSONObject().put("ct", "x")
        Store.vault = Vault(
            contacts = listOf(
                Contact("c1", "lift", "Асансьорен сервиз „Лифт“", "0888 123 456", "Аварии 24/7"),
                Contact("c2", "clean", "Мария – почистване", "0899 555 111")
            ),
            docs = listOf(
                Doc("d1", "party", "Партида ток – общи части", "3100123456"),
                Doc("d2", "cam", "Камери – DVR", "admin / Tajna123", "Приложение XMEye")
            ),
            reminders = listOf(
                Reminder("r1", "Профилактика на газовите котли", addMonths(today(), 0).let { java.time.LocalDate.now().plusDays(3).toString() }, 12),
                Reminder("r2", "Почистване на септичната яма", java.time.LocalDate.now().plusMonths(3).toString(), 6, "Фирма „Чисто“")
            )
        )
    }

    @Composable
    private fun Themed(dark: Boolean = false, content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalPal provides if (dark) DarkPal else LightPal) { Box(Modifier.fillMaxSize()) { content() } }
    }

    private fun shot(name: String) = rule.onRoot().captureRoboImage("build/shots/$name.png")

    @Test fun main() { rule.setContent { App(false) }; rule.mainClock.advanceTimeBy(1500); shot("1-main") }
    @Test @Config(qualifiers = "+night") fun mainDark() { rule.setContent { App(false) }; rule.mainClock.advanceTimeBy(1500); shot("2-main-dark") }
    @Test fun vault() { Store.token = "x"; rule.setContent { Themed { VaultScreen({}, {}) } }; rule.mainClock.advanceTimeBy(1000); shot("3-vault-contacts") }
    @Test fun docs() { Store.token = "x"; rule.setContent { Themed { VaultScreen({}, {}) } }; rule.onNodeWithText("Документи").performClick(); rule.mainClock.advanceTimeBy(1000); shot("3b-vault-docs") }
    @Test fun reminders() { Store.token = "x"; rule.setContent { Themed(true) { VaultScreen({}, {}) } }; rule.onNodeWithText("Напомняния").performClick(); rule.mainClock.advanceTimeBy(1000); shot("3c-vault-reminders-dark") }
    @Test fun lock() { Store.vault = null; rule.setContent { Themed(true) { VaultScreen({}, {}) } }; rule.mainClock.advanceTimeBy(800); shot("4-vault-locked-dark") }
    @Test fun edit() { rule.setContent { Themed { EditScreen(monthKey(), {}, {}, {}) } }; rule.mainClock.advanceTimeBy(800); shot("5-edit-bills") }
    @Test fun settings() { rule.setContent { Themed { SettingsScreen({}, {}) } }; rule.mainClock.advanceTimeBy(800); shot("6-settings") }
}
