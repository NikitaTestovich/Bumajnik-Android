package com.personalfinance.tracker.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.personalfinance.tracker.R
import com.personalfinance.tracker.domain.model.Category
import com.personalfinance.tracker.domain.model.UserProfile
import com.personalfinance.tracker.ui.categories.CategoryIcon
import com.personalfinance.tracker.ui.common.FinanceIcon
import com.personalfinance.tracker.ui.theme.AppTheme
import com.personalfinance.tracker.ui.theme.AppThemeRegistry
import com.personalfinance.tracker.ui.theme.FinanceButton as Button
import com.personalfinance.tracker.ui.theme.FinanceCard as Card
import com.personalfinance.tracker.ui.theme.ThemePicker
import com.personalfinance.tracker.ui.theme.themeColorScheme
import kotlinx.coroutines.launch

private val supportedCurrencies = linkedMapOf(
    "BYN" to R.string.currency_byn_name,
    "RUB" to R.string.currency_rub_name,
    "USD" to R.string.currency_usd_name,
    "EUR" to R.string.currency_eur_name,
)
enum class ProfileSection { ALL, PROFILE, THEMES, SECURITY, BACKUP, CATEGORIES, UPDATES }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProfileScreen(
    profile: UserProfile,
    categories: List<Category>,
    onSave: (name: String, languageTag: String, baseCurrency: String) -> Unit,
    onAddCategory: suspend (name: String, languageTag: String, iconKey: String) -> Boolean,
    onEditCategory: suspend (id: String, name: String, iconKey: String) -> Boolean,
    onArchiveCategory: suspend (id: String) -> Boolean,
    onOpenFamily: () -> Unit,
    onOpenGoal: () -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    selectedTheme: AppTheme = AppThemeRegistry.default,
    onSelectTheme: (Int) -> Unit = {},
    backupBusy: Boolean = false,
    backupStatus: String? = null,
    section: ProfileSection = ProfileSection.ALL,
    onOpenSection: (ProfileSection) -> Unit = {},
    onBack: () -> Unit = {},
    onExportFullBackup: () -> Unit = {},
    onRestoreFullBackup: () -> Unit = {},
) {
    var name by rememberSaveable(profile.name) { mutableStateOf(profile.name) }
    var language by rememberSaveable(profile.languageTag) { mutableStateOf(profile.languageTag) }
    var currency by rememberSaveable(profile.baseCurrency) { mutableStateOf(profile.baseCurrency) }
    var validateName by rememberSaveable { mutableStateOf(false) }
    var discardDialogOpen by rememberSaveable { mutableStateOf(false) }
    var nameFocused by remember { mutableStateOf(false) }
    val nameFocusRequester = remember { FocusRequester() }
    val nameBringIntoView = remember { BringIntoViewRequester() }
    val nameRequired = stringResource(R.string.profile_name_required)
    val showNameError = validateName && name.isBlank()
    val hasDraft = name != profile.name || language != profile.languageTag || currency != profile.baseCurrency
    val requestBack = { if (hasDraft) discardDialogOpen = true else onBack() }
    BackHandler(enabled = section == ProfileSection.PROFILE && hasDraft, onBack = requestBack)

    var editorOpen by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var removingCategory by remember { mutableStateOf<Category?>(null) }
    val scope = rememberCoroutineScope()

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (section == ProfileSection.PROFILE) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = requestBack, modifier = Modifier.testTag("profile_back")) {
                        FinanceIcon(
                            R.drawable.ic_finance_next,
                            Modifier.rotate(180f),
                            contentDescription = stringResource(R.string.family_back),
                        )
                    }
                    ProfileHeading(R.string.profile_title)
                }
            } else if (section != ProfileSection.ALL) {
                TextButton(onClick = onBack, modifier = Modifier.testTag("profile_section_back")) {
                    Text(stringResource(R.string.family_back))
                }
            }
            if (section == ProfileSection.ALL || section == ProfileSection.PROFILE) {
                if (section == ProfileSection.ALL) ProfileHeading(R.string.profile_title)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth().testTag("profile_name")
                        .bringIntoViewRequester(nameBringIntoView)
                        .focusRequester(nameFocusRequester)
                        .onFocusChanged {
                            if (nameFocused && !it.isFocused) validateName = true
                            nameFocused = it.isFocused
                        }
                        .semantics { if (showNameError) error(nameRequired) },
                    label = { Text(stringResource(R.string.profile_name)) },
                    supportingText = if (showNameError) ({ Text(nameRequired) }) else null,
                    isError = showNameError,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = profileFieldColors(),
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.profile_language), style = MaterialTheme.typography.titleSmall)
                    ProfileLanguageChoices(language, onSelect = { language = it })
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BaseCurrencyField(currency, onSelect = { currency = it })
                    Text(
                        stringResource(R.string.profile_currency_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = {
                        if (name.isBlank()) {
                            validateName = true
                            nameFocusRequester.requestFocus()
                            scope.launch { nameBringIntoView.bringIntoView() }
                        } else {
                            name = name.trim()
                            onSave(name, language, currency)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("profile_save_changes"),
                ) {
                    Text("✓", Modifier.padding(end = 8.dp).clearAndSetSemantics {})
                    Text(stringResource(R.string.profile_save_changes))
                }
                if (section == ProfileSection.PROFILE) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text(
                        stringResource(R.string.profile_appearance),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                    )
                    ProfileThemeRow(selectedTheme, onClick = { onOpenSection(ProfileSection.THEMES) })
                } else {
                    Button(onClick = onOpenFamily, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.family_open))
                    }
                    Button(onClick = onOpenGoal, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.goal_open))
                    }
                }
            }
            if (section == ProfileSection.ALL || section == ProfileSection.THEMES) {
                ThemePicker(selectedTheme, onSelectTheme)
            }
            if (section == ProfileSection.ALL || section == ProfileSection.SECURITY) {
                Text(stringResource(R.string.security_title), style = MaterialTheme.typography.titleLarge)
                com.personalfinance.tracker.ui.security.SecuritySettings()
            }
            if (section == ProfileSection.ALL || section == ProfileSection.BACKUP) {
            Text(stringResource(R.string.backup_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.full_backup_unencrypted))
            Button(onClick = onExportFullBackup, enabled = !backupBusy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.full_backup_export))
            }
            Button(onClick = onRestoreFullBackup, enabled = !backupBusy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.full_backup_restore))
            }
            Text(stringResource(R.string.backup_description))
            Button(onClick = onExportBackup, enabled = !backupBusy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.backup_export))
            }
            Button(onClick = onRestoreBackup, enabled = !backupBusy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.backup_restore))
            }
            if (backupBusy) Text(stringResource(R.string.backup_working))
            backupStatus?.let { Text(it) }
            }

            if (section == ProfileSection.ALL || section == ProfileSection.CATEGORIES) {
            Text(stringResource(R.string.profile_categories), style = MaterialTheme.typography.titleLarge)
            categories.filterNot { it.isArchived }.forEach { category ->
                val label = if (language == "ru") category.nameRu ?: category.nameEn.orEmpty()
                else category.nameEn ?: category.nameRu.orEmpty()
                Card(modifier = Modifier.fillMaxWidth().testTag("category_row_${category.id}"),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CategoryIcon(category.iconKey)
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        style = if (category.isCustom) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                    )
                    }
                    Row {
                        TextButton(onClick = { editingCategory = category; editorOpen = true }, modifier = Modifier.testTag("category_edit_${category.id}")) { Text(stringResource(R.string.category_edit)) }
                        TextButton(onClick = { removingCategory = category }, modifier = Modifier.testTag("category_delete_${category.id}")) { Text(stringResource(R.string.category_delete)) }
                    }
                }
            }
            Button(
                onClick = { editingCategory = null; editorOpen = true },
                modifier = Modifier.fillMaxWidth().testTag("category_add"),
            ) {
                Text(stringResource(R.string.profile_add_category))
            }
            }
        }
    }
    if (discardDialogOpen) {
        AlertDialog(
            onDismissRequest = { discardDialogOpen = false },
            title = { Text(stringResource(R.string.profile_unsaved_title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        discardDialogOpen = false
                        name = profile.name
                        language = profile.languageTag
                        currency = profile.baseCurrency
                        validateName = false
                        onBack()
                    },
                    modifier = Modifier.testTag("profile_discard"),
                ) { Text(stringResource(R.string.profile_discard)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { discardDialogOpen = false },
                    modifier = Modifier.testTag("profile_keep_editing"),
                ) { Text(stringResource(R.string.profile_keep_editing)) }
            },
        )
    }
    if (editorOpen) CategoryEditor(editingCategory, language, { editorOpen = false }) { name, icon ->
        editingCategory?.let { onEditCategory(it.id, name, icon) } ?: onAddCategory(name, language, icon)
    }
    removingCategory?.let { category ->
        AlertDialog(onDismissRequest = { removingCategory = null }, title = { Text(stringResource(R.string.category_delete)) },
            text = { Text(stringResource(R.string.category_delete_message)) },
            confirmButton = { TextButton(modifier = Modifier.testTag("category_delete_confirm"), onClick = { scope.launch { onArchiveCategory(category.id); removingCategory = null } }) { Text(stringResource(R.string.category_delete)) } },
            dismissButton = { TextButton(onClick = { removingCategory = null }) { Text(stringResource(R.string.operation_cancel)) } })
    }
}

@Composable
private fun ProfileHeading(title: Int) {
    Text(
        stringResource(title),
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineMedium,
    )
}

@Composable
private fun ProfileLanguageChoices(language: String, onSelect: (String) -> Unit) {
    Surface(shape = MaterialTheme.shapes.medium) {
        Row(
            Modifier.fillMaxWidth().selectableGroup().padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProfileLanguageChoice(
                R.string.profile_language_ru,
                language == "ru",
                { onSelect("ru") },
                Modifier.weight(1f).testTag("profile_language_ru"),
            )
            ProfileLanguageChoice(
                R.string.profile_language_en,
                language == "en",
                { onSelect("en") },
                Modifier.weight(1f).testTag("profile_language_en"),
            )
        }
    }
}

@Composable
private fun ProfileLanguageChoice(label: Int, selected: Boolean, onSelect: () -> Unit, modifier: Modifier) {
    Surface(
        modifier = modifier.heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected, role = Role.RadioButton, onClick = onSelect),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected) Text("✓", Modifier.clearAndSetSemantics {})
            Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun profileFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    errorContainerColor = MaterialTheme.colorScheme.surface,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BaseCurrencyField(currency: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val name = supportedCurrencies[currency]?.let { stringResource(it) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = if (name == null) currency else stringResource(R.string.profile_currency_option, currency, name),
            onValueChange = {},
            readOnly = true,
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .testTag("profile_currency_picker"),
            label = { Text(stringResource(R.string.profile_currency)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = MaterialTheme.shapes.medium,
            colors = profileFieldColors(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            supportedCurrencies.forEach { (code, resource) ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.profile_currency_option, code, stringResource(resource))) },
                    onClick = { onSelect(code); expanded = false },
                    modifier = Modifier.testTag("profile_currency_$code").semantics { selected = code == currency },
                    trailingIcon = { if (code == currency) Text("✓") },
                )
            }
        }
    }
}

@Composable
private fun ProfileThemeRow(theme: AppTheme, onClick: () -> Unit) {
    val colors = themeColorScheme(theme)
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 76.dp).testTag("open_THEMES")
                .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.size(38.dp)) {
                Box(Modifier.size(28.dp).align(Alignment.TopStart).background(colors.primary, CircleShape))
                Box(Modifier.size(20.dp).align(Alignment.BottomEnd).background(colors.secondary, CircleShape))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.profile_theme),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(stringResource(theme.nameRes), style = MaterialTheme.typography.titleMedium)
            }
            FinanceIcon(R.drawable.ic_finance_next, Modifier.size(20.dp))
        }
    }
    Text(
        stringResource(R.string.profile_theme_immediate),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}
