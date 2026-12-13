package app.lume.ui.paywall

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lume.R
import app.lume.core.ProPolicy
import app.lume.data.photos.SamplePhotos
import app.lume.ui.editor.SolarizeIcons
import app.lume.ui.components.ShowMessageAsSnackbar
import app.lume.ui.theme.LumeSpacing
import app.lume.ui.theme.SolarizeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallScreen(
    viewModel: PaywallViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    // Plano selecionado guardado como Boolean (Anual por padrão):
    // rememberSaveable em enum exige Saver explícito.
    var yearlySelected by rememberSaveable { mutableStateOf(true) }
    var showAllFeatures by rememberSaveable { mutableStateOf(false) }
    var showTestOptions by rememberSaveable { mutableStateOf(false) }

    ShowMessageAsSnackbar(
        message = state.message,
        snackbarHostState = snackbarHostState,
        onConsume = { viewModel.consumeMessage() }
    )

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.paywall_title)) },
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
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LumeSpacing.md)
                    .padding(top = LumeSpacing.sm, bottom = LumeSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
            ) {
                Button(
                    onClick = { viewModel.onSubscribeClicked() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("paywall_cta")
                ) {
                    Text(stringResource(R.string.paywall_subscribe))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { viewModel.onRestoreClicked() }) {
                        Text(stringResource(R.string.paywall_restore_purchases))
                    }
                    TextButton(onClick = onBack) {
                        Text(stringResource(R.string.paywall_continue_free))
                    }
                }
                Text(
                    text = stringResource(R.string.paywall_free_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("paywall_list")
                .padding(innerPadding)
                .padding(horizontal = LumeSpacing.md),
            verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm)
        ) {
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm)
                ) {
                    Image(
                        painter = painterResource(id = SamplePhotos.portrait),
                        contentDescription = stringResource(R.string.paywall_sample_photo_desc),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Text(
                        text = stringResource(R.string.paywall_headline),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = stringResource(R.string.paywall_subheadline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (state.isPro) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.paywall_pro_active_test),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(LumeSpacing.md)
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)) {
                    PlanRow(
                        title = stringResource(R.string.paywall_plan_yearly),
                        price = stringResource(R.string.paywall_price_yearly_monthly),
                        detail = stringResource(R.string.paywall_price_yearly_total),
                        badge = stringResource(R.string.paywall_yearly_badge),
                        selected = yearlySelected,
                        onClick = { yearlySelected = true },
                        modifier = Modifier.testTag("paywall_plan_yearly")
                    )
                    PlanRow(
                        title = stringResource(R.string.paywall_plan_monthly),
                        price = stringResource(R.string.paywall_price_monthly),
                        detail = stringResource(R.string.paywall_monthly_detail),
                        badge = null,
                        selected = !yearlySelected,
                        onClick = { yearlySelected = false },
                        modifier = Modifier.testTag("paywall_plan_monthly")
                    )
                    // O único selo "preços em definição" da tela
                    // (0.15.9): o do cartão e o do rodapé morreram.
                    Text(
                        text = stringResource(R.string.paywall_prices_pending),
                        style = MaterialTheme.typography.labelSmall,
                        // Texto pequeno sobre escuro: laranja claro.
                        color = SolarizeColors.accentInk,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = LumeSpacing.xs)
                            .testTag("paywall_price_badge")
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)) {
                    ProFeatureRow(
                        icon = SolarizeIcons.Adjust,
                        title = stringResource(R.string.paywall_feature_adjust_pro_title),
                        description = stringResource(R.string.paywall_feature_adjust_pro_desc)
                    )
                    ProFeatureRow(
                        icon = SolarizeIcons.Blur,
                        title = stringResource(R.string.paywall_feature_blur_skin_title),
                        description = stringResource(R.string.paywall_feature_blur_skin_desc)
                    )
                    ProFeatureRow(
                        icon = SolarizeIcons.Filter,
                        title = stringResource(R.string.paywall_feature_effects_title),
                        description = stringResource(R.string.paywall_feature_effects_desc)
                    )
                    ProFeatureRow(
                        icon = SolarizeIcons.Blend,
                        title = stringResource(R.string.paywall_feature_blend_title),
                        description = stringResource(R.string.paywall_feature_blend_desc)
                    )
                }
            }

            item {
                TextButton(
                    onClick = { showAllFeatures = !showAllFeatures },
                    modifier = Modifier.testTag("paywall_show_all")
                ) {
                    Text(
                        text = if (showAllFeatures) {
                            stringResource(R.string.paywall_hide_all_features)
                        } else {
                            stringResource(R.string.paywall_show_all_features)
                        }
                    )
                    Icon(
                        imageVector = if (showAllFeatures) {
                            Icons.Filled.ExpandLess
                        } else {
                            Icons.Filled.ExpandMore
                        },
                        contentDescription = null
                    )
                }
            }
            if (showAllFeatures) {
                item {
                    PaywallTableHeader()
                    HorizontalDivider()
                }
                items(items = state.rows, key = { it.label }) { row ->
                    PaywallTableRow(row = row)
                    HorizontalDivider()
                }
            }

            item {
                TextButton(
                    onClick = { showTestOptions = !showTestOptions },
                    modifier = Modifier.testTag("paywall_test_options")
                ) {
                    Text(stringResource(R.string.paywall_test_options))
                    Icon(
                        imageVector = if (showTestOptions) {
                            Icons.Filled.ExpandLess
                        } else {
                            Icons.Filled.ExpandMore
                        },
                        contentDescription = null
                    )
                }
            }
            if (showTestOptions) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(LumeSpacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.sm)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.paywall_simulate_pro),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(R.string.paywall_simulate_pro_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.isPro,
                                onCheckedChange = { viewModel.setDebugPro(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanRow(
    title: String,
    price: String,
    detail: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(LumeSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.sm)
        ) {
            // Rádio preenchido quando selecionado.
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            Color.Transparent
                        }
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (selected) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (badge != null) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = price,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun ProFeatureRow(icon: ImageVector, title: String, description: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = LumeSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(LumeSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PaywallTableHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.paywall_table_header_feature),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = stringResource(R.string.paywall_table_header_free),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.End,
            modifier = Modifier.width(88.dp)
        )
        Text(
            text = stringResource(R.string.paywall_table_header_pro),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.End,
            modifier = Modifier.width(88.dp)
        )
    }
}

@Composable
private fun PaywallTableRow(row: ProPolicy.PaywallRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = LumeSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = row.label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = row.freeText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(88.dp)
        )
        Text(
            text = row.proText,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.End,
            modifier = Modifier.width(88.dp)
        )
    }
}
