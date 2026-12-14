package com.personalfinance.tracker.ui.operations

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personalfinance.tracker.FinanceApplication
import com.personalfinance.tracker.R
import com.personalfinance.tracker.domain.model.Category
import com.personalfinance.tracker.domain.model.IncomeComment
import com.personalfinance.tracker.domain.model.TransactionType
import com.personalfinance.tracker.ui.categories.CategoryIcon
import com.personalfinance.tracker.ui.common.DatePickerField
import com.personalfinance.tracker.ui.theme.FinanceButton as Button
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormScreen(
    transactionId: String?,
    type: TransactionType,
    onSaved: () -> Unit,
    onCancel: () -> Unit,
) {
    val application = LocalContext.current.applicationContext as FinanceApplication
    val repository = application.container.financeRepository
    val viewModel = remember(repository, transactionId, type) { TransactionFormViewModel(repository) }
    val profile by remember(repository) { repository.observeProfile() }.collectAsState(initial = null)
    val categories by remember(repository) { repository.observeCategories() }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var draft by remember(viewModel) { mutableStateOf<TransactionDraft?>(null) }
    var errorResult by remember(viewModel) { mutableStateOf<TransactionSaveResult?>(null) }
    var validationAttempt by remember(viewModel) { mutableIntStateOf(0) }
    var isSaving by remember(viewModel) { mutableStateOf(false) }
    val dateFocus = remember { FocusRequester() }
    val amountFocus = remember { FocusRequester() }
    val currencyFocus = remember { FocusRequester() }
    val commentFocus = remember { FocusRequester() }
    val categoryFocus = remember { FocusRequester() }

    BackHandler(enabled = isSaving) {}

    LaunchedEffect(viewModel, profile?.name, profile?.baseCurrency) {
        val currentProfile = profile ?: return@LaunchedEffect
        if (draft != null) return@LaunchedEffect
        draft = viewModel.load(transactionId, type, currentProfile.baseCurrency)
        if (draft == null) errorResult = TransactionSaveResult.NotFound
    }

    LaunchedEffect(validationAttempt, errorResult) {
        val invalidField = when (errorResult) {
            TransactionSaveResult.InvalidDate -> dateFocus
            TransactionSaveResult.InvalidAmount -> amountFocus
            TransactionSaveResult.InvalidCurrency -> currencyFocus
            TransactionSaveResult.InvalidComment -> commentFocus
            TransactionSaveResult.CategoryRequired -> categoryFocus
            else -> null
        }
        invalidField?.requestFocus()
    }

    fun clearError(result: TransactionSaveResult) {
        if (errorResult == result || errorResult == TransactionSaveResult.WriteFailed) errorResult = null
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(
                    if (transactionId == null) R.string.operation_new_title else R.string.operation_edit_title,
                ),
                style = MaterialTheme.typography.headlineMedium,
            )
            val current = draft
            if (current != null) {
                val dateError = if (errorResult == TransactionSaveResult.InvalidDate) stringResource(R.string.operation_error_date) else null
                val amountError = if (errorResult == TransactionSaveResult.InvalidAmount) stringResource(R.string.operation_error_amount) else null
                val currencyError = if (errorResult == TransactionSaveResult.InvalidCurrency) stringResource(R.string.operation_error_currency) else null
                val commentError = if (!IncomeComment.isValid(current.comment)) stringResource(R.string.operation_error_comment) else null

                DatePickerField(
                    value = current.dateText,
                    onValueChange = {
                        draft = draft?.copy(dateText = it)
                        clearError(TransactionSaveResult.InvalidDate)
                    },
                    modifier = Modifier.fillMaxWidth().focusRequester(dateFocus).testTag("transaction_date"),
                    label = stringResource(R.string.operation_date),
                    supportingText = stringResource(R.string.operation_date_format),
                    errorMessage = dateError,
                    enabled = !isSaving,
                )
                AmountField(
                    amount = current.amountText,
                    onAmountChanged = {
                        draft = draft?.copy(amountText = it)
                        clearError(TransactionSaveResult.InvalidAmount)
                    },
                    modifier = Modifier.fillMaxWidth().focusRequester(amountFocus).testTag("transaction_amount"),
                    enabled = !isSaving,
                    errorMessage = amountError,
                )
                OutlinedTextField(
                    value = current.currencyCode,
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth().focusRequester(currencyFocus).fieldError(currencyError),
                    label = { Text(stringResource(R.string.operation_currency)) },
                    readOnly = true,
                    singleLine = true,
                    enabled = !isSaving,
                    isError = currencyError != null,
                    supportingText = currencyError?.let { { ValidationMessage(it) } },
                )
                OutlinedTextField(
                    value = current.comment,
                    onValueChange = {
                        draft = draft?.copy(comment = it)
                        clearError(TransactionSaveResult.InvalidComment)
                    },
                    modifier = Modifier.fillMaxWidth().focusRequester(commentFocus).fieldError(commentError)
                        .testTag(if (current.type == TransactionType.INCOME) "income_comment" else "expense_comment"),
                    label = { Text(stringResource(R.string.operation_comment)) },
                    supportingText = {
                        if (commentError != null) ValidationMessage(commentError)
                        Text("${IncomeComment.length(current.comment)}/${IncomeComment.MAX_LENGTH}")
                    },
                    isError = commentError != null,
                    minLines = 2,
                    enabled = !isSaving,
                )
                if (current.type == TransactionType.EXPENSE) {
                    CategoryField(
                        categories = categories,
                        selectedId = current.categoryId,
                        editing = transactionId != null,
                        languageTag = profile?.languageTag ?: "en",
                        onCategorySelected = {
                            draft = draft?.copy(categoryId = it)
                            clearError(TransactionSaveResult.CategoryRequired)
                        },
                        enabled = !isSaving,
                        errorMessage = if (errorResult == TransactionSaveResult.CategoryRequired) {
                            stringResource(R.string.operation_error_category)
                        } else null,
                        focusRequester = categoryFocus,
                    )
                }
            }

            val formError = when (errorResult) {
                TransactionSaveResult.NotFound -> R.string.operation_error_not_found
                TransactionSaveResult.WriteFailed -> R.string.operation_error_save
                else -> null
            }
            if (formError != null) {
                ValidationMessage(stringResource(formError))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onCancel, enabled = !isSaving, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.operation_cancel))
                }
                Button(
                    onClick = {
                        val draftToSave = draft
                        if (draftToSave != null && !isSaving) {
                            isSaving = true
                            errorResult = null
                            scope.launch(Dispatchers.Main.immediate) {
                                val result = viewModel.save(
                                    transactionId = draftToSave.id,
                                    type = draftToSave.type,
                                    owner = draftToSave.owner.ifBlank { profile?.name.orEmpty() },
                                    dateText = draftToSave.dateText,
                                    amountText = draftToSave.amountText,
                                    currencyCode = draftToSave.currencyCode,
                                    categoryId = draftToSave.categoryId,
                                    comment = draftToSave.comment,
                                )
                                if (result == TransactionSaveResult.Saved) {
                                    onSaved()
                                } else {
                                    isSaving = false
                                    errorResult = result
                                    validationAttempt++
                                }
                            }
                        }
                    },
                    enabled = current != null && profile != null && !isSaving && errorResult != TransactionSaveResult.NotFound,
                    modifier = Modifier.weight(1f).testTag("transaction_save"),
                ) {
                    Text(stringResource(if (isSaving) R.string.operation_saving else R.string.operation_save))
                }
            }
        }
    }
}

@Composable
private fun AmountField(
    amount: String,
    onAmountChanged: (String) -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    errorMessage: String?,
) {
    var showCalculator by remember { mutableStateOf(false) }
    val calculatorIcon = remember {
        ImageVector.Builder("calculator", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                PathParser().parsePathString("M5,2 L19,2 L19,22 L5,22 Z M7,4 L7,10 L17,10 L17,4 Z M7,12 L9,12 L9,14 L7,14 Z M11,12 L13,12 L13,14 L11,14 Z M15,12 L17,12 L17,14 L15,14 Z M7,16 L9,16 L9,18 L7,18 Z M11,16 L13,16 L13,18 L11,18 Z M15,16 L17,16 L17,18 L15,18 Z").toNodes(),
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd,
            )
            .build()
    }
    OutlinedTextField(
        value = amount,
        onValueChange = onAmountChanged,
        modifier = modifier.fieldError(errorMessage),
        label = { Text(stringResource(R.string.operation_amount)) },
        trailingIcon = {
            IconButton(onClick = { showCalculator = true }, enabled = enabled) {
                Icon(calculatorIcon, contentDescription = stringResource(R.string.calculator_open))
            }
        },
        supportingText = errorMessage?.let { { ValidationMessage(it) } },
        isError = errorMessage != null,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
    )
    if (showCalculator) {
        AmountCalculatorDialog(
            initial = amount,
            onDismiss = { showCalculator = false },
            onApply = {
                onAmountChanged(it)
                showCalculator = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryField(
    categories: List<Category>,
    selectedId: String?,
    editing: Boolean,
    languageTag: String,
    onCategorySelected: (String) -> Unit,
    enabled: Boolean,
    errorMessage: String?,
    focusRequester: FocusRequester,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = categories.firstOrNull { it.id == selectedId }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selected?.categoryLabel(languageTag) ?: stringResource(R.string.operation_select_category),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            modifier = Modifier.focusRequester(focusRequester).menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth().testTag("expense_category").fieldError(errorMessage),
            label = { Text(stringResource(R.string.operation_category)) },
            leadingIcon = selected?.let { { CategoryIcon(it.iconKey) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            supportingText = errorMessage?.let { { ValidationMessage(it) } },
            isError = errorMessage != null,
            singleLine = true,
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.fillMaxWidth(),
        ) {
            categories.filter { !it.isArchived || (editing && it.id == selectedId) }.forEach { category ->
                DropdownMenuItem(
                    text = { Text(category.categoryLabel(languageTag)) },
                    leadingIcon = { CategoryIcon(category.iconKey) },
                    onClick = {
                        onCategorySelected(category.id)
                        expanded = false
                    },
                )
            }
        }
    }
    Text(stringResource(R.string.operation_category_profile_hint), style = MaterialTheme.typography.bodySmall)
    if (categories.none { !it.isArchived }) {
        Text(stringResource(R.string.category_none_active), color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun ValidationMessage(message: String) {
    Text(
        message,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error,
    )
}

private fun Modifier.fieldError(message: String?): Modifier =
    if (message == null) this else semantics { error(message) }

internal fun Category.categoryLabel(languageTag: String): String =
    if (languageTag == "ru") nameRu ?: nameEn.orEmpty() else nameEn ?: nameRu.orEmpty()
