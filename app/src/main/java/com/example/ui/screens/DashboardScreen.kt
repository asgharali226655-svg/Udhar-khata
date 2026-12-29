package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.CustomerSummary
import com.example.data.model.DashboardSummary
import com.example.ui.components.CustomerRowCard
import com.example.ui.components.EmptyLedgerIllustrationState
import com.example.ui.components.LanguageToggleChip
import com.example.ui.theme.SmartKhataThemeExtras
import com.example.util.BalanceCalculator

@Composable
fun DashboardScreen(
    ctx: Context,
    shopName: String,
    language: AppLanguage,
    dashboard: DashboardSummary,
    topPending: List<CustomerSummary>,
    onToggleLanguage: () -> Unit,
    onAddCustomer: () -> Unit,
    onQuickUdhaar: () -> Unit,
    onQuickJama: () -> Unit,
    onViewAllCustomers: () -> Unit,
    onOpenCustomer: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = SmartKhataThemeExtras.semantic
    val effectiveShop = shopName.ifBlank { ctx.getString(R.string.default_shop_name) }
    val currency = ctx.getString(R.string.currency_prefix)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // Hero Blue Header Block
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(semantic.heroStart, semantic.heroEnd)
                            )
                        )
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = size.width * 0.38f,
                                center = Offset(size.width * 0.92f, size.height * 0.12f)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.05f),
                                radius = size.width * 0.25f,
                                center = Offset(size.width * 0.06f, size.height * 0.88f)
                            )
                        }
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    // Top bar row: shop name + language pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Storefront,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ctx.getString(R.string.app_name),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.8f),
                                    maxLines = 1
                                )
                                Text(
                                    text = effectiveShop,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        LanguageToggleChip(
                            currentLanguage = language,
                            onClick = onToggleLanguage,
                            isOnDarkBackground = true
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // Net balance hero readout
                    val netLabel = when {
                        dashboard.netBalancePaisa > 0L -> ctx.getString(R.string.net_receivable)
                        dashboard.netBalancePaisa < 0L -> ctx.getString(R.string.net_payable)
                        else -> ctx.getString(R.string.all_accounts_settled)
                    }
                    Text(
                        text = netLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.86f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = BalanceCalculator.formatPkr(
                            kotlin.math.abs(dashboard.netBalancePaisa),
                            ctx.getString(R.string.currency_code)
                        ),
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.testTag("dashboard_net_balance")
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Two-column inside-hero breakdown: Total Udhaar & Total Jama
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroMetricTile(
                            label = ctx.getString(R.string.stat_total_udhaar),
                            value = BalanceCalculator.formatPkr(dashboard.totalUdhaarPaisa, currency),
                            icon = Icons.Rounded.ArrowUpward,
                            iconTint = Color(0xFFFFB4AB),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_total_udhaar")
                        )
                        HeroMetricTile(
                            label = ctx.getString(R.string.stat_total_jama),
                            value = BalanceCalculator.formatPkr(dashboard.totalJamaPaisa, currency),
                            icon = Icons.Rounded.ArrowDownward,
                            iconTint = Color(0xFF6CE9A6),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_total_jama")
                        )
                    }
                }
            }

            // Secondary KPI Row: Total Customers, To Collect, Advance
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CompactStatCard(
                        label = ctx.getString(R.string.stat_total_customers),
                        value = dashboard.totalCustomers.toString(),
                        valueColor = MaterialTheme.colorScheme.primary,
                        icon = Icons.Rounded.Group,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_total_customers")
                    )
                    CompactStatCard(
                        label = ctx.getString(R.string.stat_to_collect),
                        value = BalanceCalculator.formatPkr(dashboard.totalReceivablePaisa, currency),
                        valueColor = semantic.udhaar,
                        icon = Icons.Rounded.ArrowUpward,
                        modifier = Modifier.weight(1f)
                    )
                    CompactStatCard(
                        label = ctx.getString(R.string.stat_advance),
                        value = BalanceCalculator.formatPkr(dashboard.totalAdvancePaisa, currency),
                        valueColor = semantic.jama,
                        icon = Icons.Rounded.ArrowDownward,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Large Easy-to-Use Quick Actions
            item {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = ctx.getString(R.string.quick_actions),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        label = ctx.getString(R.string.action_add_customer),
                        icon = Icons.Rounded.PersonAdd,
                        bgColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                        onClick = onAddCustomer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_add_customer")
                    )
                    QuickActionTile(
                        label = ctx.getString(R.string.action_record_udhaar),
                        icon = Icons.Rounded.ArrowUpward,
                        bgColor = semantic.udhaarContainer,
                        contentColor = semantic.udhaar,
                        onClick = onQuickUdhaar,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_record_udhaar")
                    )
                    QuickActionTile(
                        label = ctx.getString(R.string.action_record_jama),
                        icon = Icons.Rounded.ArrowDownward,
                        bgColor = semantic.jamaContainer,
                        contentColor = semantic.jama,
                        onClick = onQuickJama,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_record_jama")
                    )
                }
            }

            // Pending balances or warm empty state
            if (dashboard.totalCustomers == 0) {
                item {
                    Spacer(modifier = Modifier.height(18.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder)
                    ) {
                        EmptyLedgerIllustrationState(
                            title = ctx.getString(R.string.empty_dashboard_title),
                            subtitle = ctx.getString(R.string.empty_dashboard_subtitle),
                            actionLabel = ctx.getString(R.string.add_first_customer),
                            onAction = onAddCustomer,
                            imageContentDescription = ctx.getString(R.string.cd_empty_ledger)
                        )
                    }
                }
            } else if (topPending.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(22.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = ctx.getString(R.string.top_pending_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        TextButton(
                            onClick = onViewAllCustomers,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                text = ctx.getString(R.string.view_all),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
                items(topPending, key = { it.customer.id }) { summary ->
                    val entriesText = when (summary.transactionCount) {
                        0 -> ctx.getString(R.string.no_entries_yet)
                        1 -> ctx.getString(R.string.entries_count_single)
                        else -> ctx.getString(R.string.entries_count_plural, summary.transactionCount)
                    }
                    CustomerRowCard(
                        summary = summary,
                        currencyPrefix = currency,
                        entriesText = entriesText,
                        statusGetText = ctx.getString(R.string.status_you_will_get),
                        statusGiveText = ctx.getString(R.string.status_you_will_give),
                        statusSettledText = ctx.getString(R.string.status_settled),
                        onClick = { onOpenCustomer(summary.customer.id) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                    )
                }
            } else {
                item {
                    Spacer(modifier = Modifier.height(22.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = semantic.jamaContainer,
                        border = BorderStroke(1.dp, semantic.jamaBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = ctx.getString(R.string.all_accounts_settled),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = semantic.jama
                            )
                            TextButton(
                                onClick = onViewAllCustomers,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(
                                    text = ctx.getString(R.string.view_all),
                                    color = semantic.jama
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactStatCard(
    label: String,
    value: String,
    valueColor: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val semantic = SmartKhataThemeExtras.semantic
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = valueColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    bgColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(92.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = bgColor
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(contentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
