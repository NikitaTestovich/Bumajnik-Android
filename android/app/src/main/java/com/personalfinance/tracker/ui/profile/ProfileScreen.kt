package com.personalfinance.tracker.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.personalfinance.tracker.ui.theme.FinanceButton as Button
import com.personalfinance.tracker.ui.theme.FinanceCard as Card
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.personalfinance.tracker.ui.common.FinanceIcon
import com.personalfinance.tracker.ui.theme.FinanceOutlinedButton
import com.personalfinance.tracker.ui.theme.themeColorScheme
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.personalfinance.tracker.ui.categories.CategoryIcon
import com.personalfinance.tracker.R
import com.personalfinance.tracker.domain.model.Category
import com.personalfinance.tracker.domain.model.UserProfile

private val supportedCurrencies = linkedMapOf(
    "BYN" to R.string.currency_byn_name,
    "RUB" to R.string.currency_rub_name,
    "USD" to R.string.currency_usd_name,
    "EUR" to R.string.currency_eur_name,
)
enum class ProfileSection { ALL, PROFILE, THEMES, SECURITY, BACKUP, CATEGORIES, UPDATES }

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
    selectedTheme: com.personalfinance.tracker.ui.theme.AppTheme = com.personalfinance.tracker.ui.theme.AppThemeRegistry.default,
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
    var editorOpen by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var removingCategory by remember { mutableStateOf<Category?>(null) }
    val scope = rememberCoroutineScope()

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (section != ProfileSection.ALL) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.family_back)) }
            }
            if (section == ProfileSection.ALL || section == ProfileSection.PROFILE) {
            Text(stringResource(R.string.profile_title), style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profile_name)) },
                singleLine = true,
            )
            Text(stringResource(R.string.profile_language), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = language == "ru", onClick = { language = "ru" }, label = { Text("Русский") })
                FilterChip(selected = language == "en", onClick = { language = "en" }, label = { Text("English") })
            }
            BaseCurrencyField(currency, onSelect = { currency = it })
            Text(stringResource(R.string.profile_currency_hint), style = MaterialTheme.typography.bodySmall)
            Button(
                onClick = { onSave(name, language, currency) },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.profile_save))
            }
            if (section == ProfileSection.PROFILE) {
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
            if (section == ProfileSection.ALL || section == ProfileSection.THEMES) com.personalfinance.tracker.ui.theme.ThemePicker(selectedTheme, onSelectTheme)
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
private fun ProfileThemeRow(theme: com.personalfinance.tracker.ui.theme.AppTheme, onClick: () -> Unit) {
    val colors = themeColorScheme(theme)
    FinanceOutlinedButton(onClick, Modifier.fillMaxWidth().testTag("open_THEMES")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.themes_title), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(theme.nameRes), style = MaterialTheme.typography.bodySmall)
            }
            listOf(colors.primary, colors.secondary, colors.background).forEach { Box(Modifier.size(12.dp).background(it)) }
            FinanceIcon(R.drawable.ic_finance_next, Modifier.size(20.dp))
        }
    }
    Text(stringResource(R.string.profile_theme_immediate), style = MaterialTheme.typography.bodySmall)
}
