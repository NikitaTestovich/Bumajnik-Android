package com.personalfinance.tracker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.personalfinance.tracker.domain.model.Category
import com.personalfinance.tracker.domain.model.UserProfile
import com.personalfinance.tracker.ui.profile.ProfileScreen
import com.personalfinance.tracker.ui.profile.ProfileSection
import com.personalfinance.tracker.ui.profile.SettingsScreen
import com.personalfinance.tracker.ui.theme.AppTheme
import com.personalfinance.tracker.ui.theme.AppThemeRegistry
import com.personalfinance.tracker.ui.theme.FinanceTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileSectionsTest {
    @get:Rule val ui = createComposeRule()

    private val profile = UserProfile("Demo", "en", "USD", true)
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun selectingCategoriesShowsOnlyThatPageAndBackReturnsToSettings() {
        var section by mutableStateOf<ProfileSection?>(null)
        ui.setContent {
            FinanceTheme {
                val current = section
                if (current == null) {
                    SettingsScreen(profile, { section = it }, {}, {})
                } else {
                    ProfilePage(current, onBack = { section = null })
                }
            }
        }

        ui.onNodeWithTag("category_row_groceries").assertDoesNotExist()
        ui.onNodeWithTag("open_CATEGORIES").performScrollTo().performClick()
        ui.onNodeWithTag("category_row_groceries").assertExists()
        ui.onNodeWithTag("open_THEMES").assertDoesNotExist()
        ui.onNodeWithTag("profile_section_back").performClick()
        ui.onNodeWithTag("open_CATEGORIES").assertExists()
    }

    @Test fun settingsKeepProfileAndCategoriesFirstAndShowTheInstalledVersion() {
        var opened by mutableStateOf<ProfileSection?>(null)
        ui.setContent {
            FinanceTheme { SettingsScreen(profile, { opened = it }, {}, {}) }
        }

        val profileRow = ui.onNodeWithTag("open_PROFILE").assertIsDisplayed()
        val categoriesRow = ui.onNodeWithTag("open_CATEGORIES").assertIsDisplayed()
        assertTrue(profileRow.fetchSemanticsNode().boundsInRoot.top < categoriesRow.fetchSemanticsNode().boundsInRoot.top)
        listOf(R.string.settings_protection_and_data, R.string.settings_finances, R.string.settings_application).forEach {
            ui.onNodeWithText(context.getString(it)).performScrollTo().assertIsDisplayed()
                .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        }
        val installed = context.getString(R.string.updates_current, BuildConfig.VERSION_NAME)
        ui.onNodeWithTag("open_UPDATES").performScrollTo().assert(hasText(installed)).performClick()
        ui.runOnIdle { assertEquals(ProfileSection.UPDATES, opened) }
    }

    @Test fun blankNameShowsInlineErrorFocusesNameAndDoesNotSave() {
        var saved: Triple<String, String, String>? = null
        ui.setContent {
            FinanceTheme {
                ProfilePage(ProfileSection.PROFILE, onSave = { name, language, currency ->
                    saved = Triple(name, language, currency)
                })
            }
        }

        val name = ui.onNodeWithTag("profile_name")
        val save = ui.onNodeWithTag("profile_save_changes")
        val error = ui.onNodeWithText(context.getString(R.string.profile_name_required))
        name.performTextReplacement("   ")
        save.performScrollTo().performClick()
        error.performScrollTo().assertIsDisplayed()
        name.assertIsFocused()
        ui.runOnIdle { assertNull(saved) }

        name.performTextReplacement("  New name  ")
        error.assertDoesNotExist()
        save.performScrollTo().performClick()
        ui.runOnIdle { assertEquals(Triple("New name", "en", "USD"), saved) }
    }

    @Test fun draftSurvivesThemeNavigationAndRestorationUntilExplicitlyDiscarded() {
        val restoration = StateRestorationTester(ui)
        val newTheme = AppThemeRegistry.available.last { it != AppThemeRegistry.default }
        var theme by mutableStateOf(AppThemeRegistry.default)
        var saves = 0
        restoration.setContent {
            FinanceTheme(theme) {
                val nav = rememberNavController()
                NavHost(nav, startDestination = "settings") {
                    composable("settings") {
                        SettingsScreen(profile, { nav.navigate("profile") }, {}, {})
                    }
                    composable("profile") {
                        ProfilePage(
                            ProfileSection.PROFILE,
                            selectedTheme = theme,
                            onSave = { _, _, _ -> saves++ },
                            onOpenThemes = { nav.navigate("themes") },
                            onBack = { nav.popBackStack() },
                        )
                    }
                    composable("themes") {
                        ProfilePage(
                            ProfileSection.THEMES,
                            selectedTheme = theme,
                            onSelectTheme = { theme = AppThemeRegistry.resolve(it) },
                            onBack = { nav.popBackStack() },
                        )
                    }
                }
            }
        }

        ui.onNodeWithTag("open_PROFILE").performClick()
        val name = ui.onNodeWithTag("profile_name")
        val russian = ui.onNodeWithTag("profile_language_ru")
        val english = ui.onNodeWithTag("profile_language_en")
        name.performTextReplacement("Uncommitted name")
        val radioButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        english.assert(radioButton).assertHasClickAction().assertIsSelected()
        russian.performScrollTo().assert(radioButton).performClick().assertIsSelected()
        english.assertIsNotSelected()
        ui.onNodeWithTag("profile_currency_picker").performScrollTo().performClick()
        ui.onNodeWithTag("profile_currency_EUR").performClick()

        ui.onNodeWithTag("open_THEMES").performScrollTo().performClick()
        AppThemeRegistry.available.forEach { ui.onNodeWithTag("theme_${it.id}").assertExists() }
        val chosenTheme = ui.onNodeWithTag("theme_${newTheme.id}")
        chosenTheme.performScrollTo().performClick().assertIsSelected()
        restoration.emulateSavedInstanceStateRestore()
        chosenTheme.performScrollTo().assertIsSelected()
        pressBack()
        name.performScrollTo().assertTextContains("Uncommitted name")
        russian.assertIsSelected()
        ui.onNodeWithTag("profile_currency_picker").assert(hasText("EUR", substring = true))
        ui.runOnIdle { assertEquals(0, saves) }

        pressBack()
        ui.onNodeWithTag("profile_keep_editing").performClick()
        name.assertTextContains("Uncommitted name")
        ui.onNodeWithTag("profile_back").performScrollTo().performClick()
        ui.onNodeWithTag("profile_discard").performClick()
        ui.onNodeWithTag("open_PROFILE").performClick()
        name.assertTextContains(profile.name)
        english.assertIsSelected()
        ui.onNodeWithTag("profile_currency_picker").assert(hasText("USD", substring = true))
        ui.runOnIdle {
            assertEquals(0, saves)
            assertEquals(newTheme, theme)
        }
    }

    @Composable
    private fun ProfilePage(
        section: ProfileSection,
        selectedTheme: AppTheme = AppThemeRegistry.default,
        onSelectTheme: (Int) -> Unit = {},
        onSave: (String, String, String) -> Unit = { _, _, _ -> },
        onOpenThemes: () -> Unit = {},
        onBack: () -> Unit = {},
    ) {
        ProfileScreen(
            profile = profile,
            categories = listOf(Category("groceries", "Продукты", "Groceries", false, iconKey = "groceries")),
            onSave = onSave,
            onAddCategory = { _, _, _ -> true },
            onEditCategory = { _, _, _ -> true },
            onArchiveCategory = { true },
            onOpenFamily = {},
            onOpenGoal = {},
            onExportBackup = {},
            onRestoreBackup = {},
            selectedTheme = selectedTheme,
            onSelectTheme = onSelectTheme,
            section = section,
            onOpenSection = { if (it == ProfileSection.THEMES) onOpenThemes() },
            onBack = onBack,
        )
    }
}
