package app.lume.ui.paywall

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lume.core.ProPolicy
import app.lume.ui.editor.SolarizeIcons
import app.lume.ui.components.ShowMessageAsSnackbar
import app.lume.ui.components.SupportingText
import app.lume.ui.theme.LumeSpacing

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
                title = { Text("Solarize Pro") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = "Voltar"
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
                    Text("Assinar o Pro")
                }
                Text(
                    text = "R$ 14,90 por mês ou R$ 89,90 por ano · preços em definição",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { viewModel.onRestoreClicked() }) {
                        Text("Restaurar compras")
                    }
                    TextButton(onClick = onBack) {
                        Text("Continuar grátis")
                    }
                }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LumeSpacing.sm)
                ) {
                    Icon(
                        imageVector = SolarizeIcons.ProSparkle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Grátis de verdade. Pro para quem vive de foto.",
                        style = MaterialTheme.typography.titleMedium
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
                            text = "Pro ativo nesta versão de testes (simulação).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(LumeSpacing.md)
                        )
                    }
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(LumeSpacing.sm),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PlanCard(
                        title = "Mensal",
                        price = "R$ 14,90/mês",
                        detail = "cancela quando quiser",
                        badge = null,
                        selected = !yearlySelected,
                        onClick = { yearlySelected = false },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("paywall_plan_monthly")
                    )
                    PlanCard(
                        title = "Anual",
                        price = "R$ 89,90/ano",
                        detail = "R$ 7,49 por mês",
                        badge = "economize 50%",
                        selected = yearlySelected,
                        onClick = { yearlySelected = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("paywall_plan_yearly")
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)) {
                    ProFeatureRow(
                        icon = SolarizeIcons.Adjust,
                        title = "Ajustar Pro",
                        description = "Níveis, balanço de cor, névoa, gama e giro de cor"
                    )
                    ProFeatureRow(
                        icon = SolarizeIcons.Blur,
                        title = "Desfoque e pele",
                        description = "Desfoque gaussiano e suavizar pele"
                    )
                    ProFeatureRow(
                        icon = SolarizeIcons.Filter,
                        title = "Efeitos artísticos",
                        description = "10 efeitos com intensidade"
                    )
                    ProFeatureRow(
                        icon = SolarizeIcons.Blend,
                        title = "Mistura",
                        description = "Dupla exposição com 8 modos"
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)) {
                    Text(
                        text = "Grátis continua grátis.",
                        style = MaterialTheme.typography.titleSmall
                    )
                    SupportingText(
                        text = "Sem anúncios e sem marca d'água em nenhum plano. " +
                            "A exportação em resolução total, seus presets e o " +
                            "histórico nunca são trancados — em nenhum plano."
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
                            "Esconder todos os recursos"
                        } else {
                            "Ver todos os recursos"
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
                    Text("Opções de teste")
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
                                    text = "Simular Pro (só testes)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Liga e desliga o Pro neste aparelho para " +
                                        "testar os dois planos. Não é uma compra.",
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
private fun PlanCard(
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
            1.dp,
            if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(LumeSpacing.md),
            verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall
            )
            if (badge != null) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = price,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "preço em definição",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.testTag("paywall_price_badge")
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
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
            text = "Recurso",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "Grátis",
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.End,
            modifier = Modifier.width(88.dp)
        )
        Text(
            text = "Pro",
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
