package com.personalfinance.tracker.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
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
    val language = if (profile.languageTag == "ru") "Русский" else "English"
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.navigation_more), style = MaterialTheme.typography.headlineMedium)
            FinanceCard(Modifier.fillMaxWidth()) {
                SettingsRow(R.string.profile_title, R.drawable.ic_finance_profile, "open_PROFILE",
                    "${profile.name} · $language · ${profile.baseCurrency}") { onOpenSection(ProfileSection.PROFILE) }
                HorizontalDivider()
                SettingsRow(R.string.profile_categories, R.drawable.ic_finance_filter, "open_CATEGORIES") { onOpenSection(ProfileSection.CATEGORIES) }
                HorizontalDivider()
                SettingsRow(R.string.security_title, R.drawable.ic_finance_shield, "open_SECURITY") { onOpenSection(ProfileSection.SECURITY) }
                HorizontalDivider()
                SettingsRow(R.string.backup_title, R.drawable.ic_finance_backup, "open_BACKUP") { onOpenSection(ProfileSection.BACKUP) }
            }
            FinanceCard(Modifier.fillMaxWidth()) {
                SettingsRow(R.string.family_open, R.drawable.ic_finance_report, "open_family", onClick = onOpenFamily)
                HorizontalDivider()
                SettingsRow(R.string.goal_open, R.drawable.ic_finance_goal, "open_goal", onClick = onOpenGoal)
                HorizontalDivider()
                SettingsRow(R.string.updates_title, R.drawable.ic_finance_refresh, "open_UPDATES") { onOpenSection(ProfileSection.UPDATES) }
            }
        }
    }
}

@Composable
private fun SettingsRow(label: Int, icon: Int, tag: String, summary: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(tag)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FinanceIcon(icon)
        Column(Modifier.weight(1f)) {
            Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
            summary?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
        }
        FinanceIcon(R.drawable.ic_finance_next, Modifier.size(20.dp))
    }
}
