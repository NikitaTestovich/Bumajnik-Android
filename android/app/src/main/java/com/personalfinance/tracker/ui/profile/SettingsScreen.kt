package com.personalfinance.tracker.ui.profile

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.personalfinance.tracker.BuildConfig
import com.personalfinance.tracker.R
import com.personalfinance.tracker.domain.model.UserProfile
import com.personalfinance.tracker.ui.common.FinanceIcon
import com.personalfinance.tracker.ui.theme.FinanceCard

@Composable
internal fun SettingsScreen(
    profile: UserProfile,
    onOpenSection: (ProfileSection) -> Unit,
    onOpenFamily: () -> Unit,
    onOpenGoal: () -> Unit,
) {
    val language = stringResource(
        if (profile.languageTag == "ru") R.string.profile_language_ru else R.string.profile_language_en,
    )
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                stringResource(R.string.navigation_more),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
            )
            FinanceCard(Modifier.fillMaxWidth()) {
                SettingsRow(
                    R.string.profile_title, R.drawable.ic_finance_profile, "open_PROFILE",
                    "${profile.name} · $language · ${profile.baseCurrency}",
                ) { onOpenSection(ProfileSection.PROFILE) }
                SettingsDivider()
                SettingsRow(R.string.profile_categories, R.drawable.ic_finance_filter, "open_CATEGORIES") {
                    onOpenSection(ProfileSection.CATEGORIES)
                }
            }
            SettingsGroup(R.string.settings_protection_and_data) {
                SettingsRow(
                    R.string.security_title, R.drawable.ic_finance_shield, "open_SECURITY",
                    stringResource(R.string.settings_security_summary),
                ) { onOpenSection(ProfileSection.SECURITY) }
                SettingsDivider()
                SettingsRow(
                    R.string.backup_title, R.drawable.ic_finance_backup, "open_BACKUP",
                    stringResource(R.string.settings_backup_summary),
                ) { onOpenSection(ProfileSection.BACKUP) }
            }
            SettingsGroup(R.string.settings_finances) {
                SettingsRow(
                    R.string.family_open, R.drawable.ic_finance_report, "open_family",
                    stringResource(R.string.settings_family_summary), onClick = onOpenFamily,
                )
                SettingsDivider()
                SettingsRow(R.string.goal_open, R.drawable.ic_finance_goal, "open_goal", onClick = onOpenGoal)
            }
            SettingsGroup(R.string.settings_application) {
                SettingsRow(
                    R.string.updates_title, R.drawable.ic_finance_refresh, "open_UPDATES",
                    stringResource(R.string.updates_current, BuildConfig.VERSION_NAME),
                ) { onOpenSection(ProfileSection.UPDATES) }
            }
        }
    }
}

@Composable
private fun SettingsGroup(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(title),
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleSmall,
        )
        FinanceCard(Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(Modifier.padding(start = 56.dp, end = 14.dp))
}

@Composable
private fun SettingsRow(
    @StringRes label: Int,
    @DrawableRes icon: Int,
    tag: String,
    summary: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag(tag)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
            summary?.let {
                Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        FinanceIcon(R.drawable.ic_finance_next, Modifier.size(20.dp))
    }
}
