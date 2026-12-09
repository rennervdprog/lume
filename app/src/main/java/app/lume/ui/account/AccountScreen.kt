package app.lume.ui.account

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lume.R
import app.lume.data.auth.AccountState
import app.lume.data.local.LocaleHelper
import app.lume.imaging.ShareHelper
import app.lume.ui.components.SectionTitle
import app.lume.ui.components.ShowMessageAsSnackbar
import app.lume.ui.components.SupportingText
import app.lume.ui.components.VerticalGap
import app.lume.ui.library.findActivity
import app.lume.ui.theme.LumeSpacing
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(
    viewModel: AccountViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDeleteDialog by remember { mutableStateOf(false) }
    // Nome do idioma do aparelho, para o subtítulo da opção "Idioma do
    // sistema" — computado, não é string fixa: muda sozinho conforme o
    // aparelho (ex.: "Português (Brasil)", "English").
    val systemName = remember { systemLanguageName() }

    /** Troca o idioma: persiste ANTES do recreate, senão o
     * `attachBaseContext` lê o valor antigo. O recreate vai pela main
     * thread: a continuação da coroutine pode retomar fora dela (no
     * harness de teste o Dispatchers.Main é interceptado) e o
     * `Activity.recreate()` exige a main thread. O app reabre na
     * Biblioteca (a aba selecionada não sobrevive ao recreate). */
    fun changeLanguage(tag: String) {
        scope.launch {
            viewModel.setLanguage(tag)
            val activity = findActivity(context)
            activity?.runOnUiThread { activity.recreate() }
        }
    }

    ShowMessageAsSnackbar(
        message = state.message,
        snackbarHostState = snackbarHostState,
        onConsume = { viewModel.consumeMessage() }
    )

    val sharePresetsTitle = stringResource(R.string.account_share_presets_title)

    LaunchedEffect(state.exportPayload) {
        val payload = state.exportPayload
        if (payload != null) {
            ShareHelper.shareText(context, sharePresetsTitle, payload)
            viewModel.consumeExportPayload()
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.account_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back)
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LumeSpacing.md, vertical = LumeSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm)
        ) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(LumeSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
                ) {
                    when (val account = state.accountState) {
                        is AccountState.Guest -> {
                            Text(
                                text = stringResource(R.string.account_guest_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            SupportingText(
                                text = stringResource(R.string.account_guest_body)
                            )
                            Text(
                                text = stringResource(
                                    R.string.account_guest_id,
                                    shortId(account.userId)
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is AccountState.SignedIn -> {
                            Text(
                                text = account.displayName
                                    ?: stringResource(R.string.account_created_fallback),
                                style = MaterialTheme.typography.titleMedium
                            )
                            SupportingText(
                                text = account.email
                                    ?: stringResource(R.string.account_no_email)
                            )
                        }
                    }
                    Text(
                        // Texto idêntico ao original: "%1$d presets criados · %2$d rascunhos
                        // neste aparelho" (o singular "1 presets criados" é erro de gramática
                        // do original, preservado de propósito — a correção fica para um
                        // passo futuro, não nesta extração).
                        text = stringResource(
                            R.string.account_stats,
                            state.userPresetCount,
                            state.draftCount
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            SectionTitle(stringResource(R.string.account_language_title))
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(vertical = LumeSpacing.xxs)
                ) {
                    LanguageRow(
                        testTag = "language_system",
                        title = stringResource(R.string.account_language_system),
                        subtitle = systemName,
                        selected = language == LocaleHelper.SYSTEM,
                        onClick = { changeLanguage(LocaleHelper.SYSTEM) }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    LanguageRow(
                        testTag = "language_pt_br",
                        title = stringResource(R.string.account_language_pt_br),
                        subtitle = null,
                        selected = language == LocaleHelper.PORTUGUESE,
                        onClick = { changeLanguage(LocaleHelper.PORTUGUESE) }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    LanguageRow(
                        testTag = "language_en",
                        title = stringResource(R.string.account_language_english),
                        subtitle = null,
                        selected = language == LocaleHelper.ENGLISH,
                        onClick = { changeLanguage(LocaleHelper.ENGLISH) }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    LanguageRow(
                        testTag = "language_ja",
                        title = stringResource(R.string.account_language_japanese),
                        subtitle = null,
                        selected = language == LocaleHelper.JAPANESE,
                        onClick = { changeLanguage(LocaleHelper.JAPANESE) }
                    )
                }
            }
            SupportingText(
                text = stringResource(R.string.account_language_note)
            )

            SectionTitle(stringResource(R.string.account_sign_in_title))
            SupportingText(
                text = stringResource(R.string.account_sign_in_body)
            )
            Button(
                onClick = { viewModel.signInWithGoogle() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.account_sign_in_google))
            }
            OutlinedButton(
                onClick = { viewModel.emailAuthNotAvailable() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.account_sign_in_email))
            }
            if (state.accountState is AccountState.SignedIn) {
                TextButton(
                    onClick = { viewModel.signOut() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.account_sign_out))
                }
            }

            VerticalGap()
            SectionTitle(stringResource(R.string.account_your_data))
            OutlinedButton(
                onClick = { viewModel.prepareExport() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.account_export_presets))
            }
            TextButton(
                onClick = { showDeleteDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.account_delete_account),
                    color = MaterialTheme.colorScheme.error
                )
            }
            SupportingText(
                text = stringResource(R.string.account_delete_warning)
            )
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.account_delete_dialog_title)) },
            text = {
                Text(
                    stringResource(R.string.account_delete_dialog_body)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteAccount()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.common_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.common_back))
                }
            }
        )
    }
}

private fun shortId(userId: String): String {
    return if (userId.length > 8) userId.take(8) else userId.ifBlank { "—" }
}

/** Uma opção do seletor de idioma: rádio M3 + nome da língua. */
@Composable
private fun LanguageRow(
    testTag: String,
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(
                horizontal = LumeSpacing.md,
                vertical = LumeSpacing.xs
            )
    ) {
        RadioButton(
            selected = selected,
            onClick = null
        )
        Column(
            modifier = Modifier.padding(start = LumeSpacing.sm)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Nome do idioma do aparelho no próprio idioma ("Português (Brasil)"). */
private fun systemLanguageName(): String {
    val locale = LocaleHelper.systemLocale()
    return locale.getDisplayName(locale)
        .replaceFirstChar { it.uppercaseChar() }
}
