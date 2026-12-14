package com.personalfinance.tracker

import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.personalfinance.tracker.data.preferences.HomeLayoutStore
import com.personalfinance.tracker.domain.model.FinanceTransaction
import com.personalfinance.tracker.domain.model.TransactionType
import com.personalfinance.tracker.domain.money.Money
import com.personalfinance.tracker.ui.home.*
import com.personalfinance.tracker.ui.onboarding.WelcomeViewModel
import com.personalfinance.tracker.ui.profile.ProfileScreen
import com.personalfinance.tracker.ui.profile.ProfileSection
import com.personalfinance.tracker.ui.profile.SettingsScreen
import com.personalfinance.tracker.ui.theme.AppThemeRegistry
import com.personalfinance.tracker.ui.theme.FinanceTheme
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** Separate monthly and lifetime balances with a known latest income on a disposable emulator. */
class JournalJourneyTest {
    @get:Rule val ui = createComposeRule()

    @Test fun monthlyIncomeAndLatestEntryInRussianAndEnglish() {
        assumeTrue(Build.HARDWARE in listOf("ranchu", "goldfish"))
        val inst = InstrumentationRegistry.getInstrumentation()
        val app = inst.targetContext.applicationContext as FinanceApplication
        val repo = app.container.financeRepository
        val store = HomeLayoutStore(app)
        val original = store.layout.value
        val today = LocalDate.now()
        val owner = "Demo"
        val screen = mutableIntStateOf(0)
        val language = mutableIntStateOf(0)
        val localized = listOf("ru", "en").map { tag ->
            app.createConfigurationContext(Configuration(app.resources.configuration).apply {
                setLocale(Locale.forLanguageTag(tag))
            })
        }
        fun capture(name: String) {
            if (InstrumentationRegistry.getArguments().getString("journalScreens") != "true") return
            app.filesDir.resolve("$name.png").outputStream().use {
                check(ui.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        }
        try {
            store.save(HomeBlock.entries.map { HomeBlockSetting(it, it != HomeBlock.EXPENSES) })
            val profile = runBlocking {
                app.container.database.clearAllTables()
                WelcomeViewModel(repo, "ru").completeOnboarding(owner, "BYN")
                val food = repo.observeCategories().first().first().id
                suspend fun entry(value: Long, date: LocalDate, note: String = "") {
                    val type = if (value > 0) TransactionType.INCOME else TransactionType.EXPENSE
                    repo.saveTransaction(FinanceTransaction(UUID.randomUUID().toString(), owner, type, date,
                        Money(kotlin.math.abs(value), "BYN"), food.takeIf { value < 0 }, note))
                }
                entry(528045, today.withDayOfMonth(1).minusDays(1))
                entry(462770, today.withDayOfMonth(1))
                entry(-185890, today.withDayOfMonth(1))
                entry(34000, today, "Freelance")
                checkNotNull(repo.observeProfile().first())
            }
            ui.setContent {
                val context = localized[language.intValue]
                val theme = AppThemeRegistry.resolve(11)
                CompositionLocalProvider(
                    LocalContext provides context,
                    LocalConfiguration provides context.resources.configuration,
                ) {
                    FinanceTheme(theme) {
                        key(language.intValue, screen.intValue) {
                            val current = profile.copy(languageTag = if (language.intValue == 0) "ru" else "en")
                            when (screen.intValue) {
                                0 -> HomeScreen({}, {}, {}, {})
                                1 -> SettingsScreen(current, { screen.intValue = 2 }, {}, {})
                                else -> ProfileScreen(current, emptyList(), { _, _, _ -> }, { _, _, _ -> true },
                                    { _, _, _ -> true }, { true }, {}, {}, {}, {}, theme, {}, section = ProfileSection.PROFILE)
                            }
                        }
                    }
                }
            }
            listOf("ru", "en").forEachIndexed { index, tag ->
                ui.runOnIdle { language.intValue = index; screen.intValue = 0 }
                ui.waitUntil(15000) { ui.onAllNodesWithTag("latest_plus").fetchSemanticsNodes().isNotEmpty() }
                val comma = if (tag == "ru") "," else "."
                ui.onNodeWithTag("home_month_balance").assertTextContains("108${comma}80", substring = true)
                ui.onNodeWithTag("home_total_balance").assertTextContains("389${comma}25", substring = true)
                ui.onNodeWithTag("latest_amount").assertTextContains("+340${comma}00", substring = true)
                ui.onNodeWithTag("home_spending").assertIsDisplayed()
                capture("home-$tag")
                ui.onNodeWithTag("latest_plus").performScrollTo().assertIsDisplayed()
                ui.runOnIdle { screen.intValue = 1 }
                ui.onNodeWithText(BuildConfig.VERSION_NAME, substring = true).assertExists()
                capture("settings-$tag")
                ui.runOnIdle { screen.intValue = 2 }
                ui.onNodeWithTag("profile_currency_picker").assertIsDisplayed()
                capture("profile-$tag")
            }
        } finally {
            store.save(original)
            store.close()
            app.container.database.clearAllTables()
        }
    }
}
