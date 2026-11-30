package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.PanelTier
import com.example.model.PublicSettings
import com.example.model.UserProfile
import com.example.model.formatRupiah
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge

@Composable
fun PanelCreateScreen(
    userProfile: UserProfile,
    publicSettings: PublicSettings,
    isAdmin: Boolean,
    isPanelConfigured: Boolean,
    isBusy: Boolean,
    onCreatePanel: (PanelTier, String, String, String) -> Unit,
    onOpenAdminSettings: () -> Unit,
) {
    var selectedTier by remember { mutableStateOf(PanelTier.GB_2) }
    var username by remember { mutableStateOf("") }
    var email by remember(userProfile.email) { mutableStateOf(userProfile.email) }
    var serverName by remember { mutableStateOf("") }

    val selectedPrice = publicSettings.priceForTier(selectedTier)
    val sufficientBalance = userProfile.balance >= selectedPrice
    val remainingBalance = (userProfile.balance - selectedPrice).coerceAtLeast(0L)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SectionHeader(
                    title = "Buat Akun Panel Pterodactyl",
                    subtitle = "Pilih kapasitas 1GB–10GB, Unlimited, atau Admin Panel (ADP). Saldo otomatis berkurang."
                )
            }

            if (isAdmin && !isPanelConfigured) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Domain & PLTA Pterodactyl belum diisi",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    "Lengkapi Domain, PLTA, dan PLTC di Admin Settings untuk auto-create ke server Pterodactyl.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            TextButton(onClick = onOpenAdminSettings) {
                                Text("Atur")
                            }
                        }
                    }
                }
            }

            // Tier Grid (1GB - 10GB + UNLI + ADP)
            item {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val columns = if (maxWidth > 540.dp) 3 else 2
                    val tiers = PanelTier.entries
                    val rows = tiers.chunked(columns)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        rows.forEach { rowTiers ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowTiers.forEach { tier ->
                                    val price = publicSettings.priceForTier(tier)
                                    val isSelected = selectedTier == tier
                                    TierCard(
                                        tier = tier,
                                        price = price,
                                        selected = isSelected,
                                        onClick = { selectedTier = tier },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("tier_card_${tier.code}")
                                    )
                                }
                                repeat(columns - rowTiers.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Form Panel Credentials
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                MaterialTheme.shapes.large
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Detail Akun & Server", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' } },
                            label = { Text("Username Panel (huruf/angka)") },
                            placeholder = { Text("contoh: botstore01") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("panel_username_input")
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email Akun Panel") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("panel_email_input")
                        )
                        OutlinedTextField(
                            value = serverName,
                            onValueChange = { serverName = it },
                            label = { Text("Nama Server (Opsional)") },
                            placeholder = { Text("Bot WA Store Server") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("panel_servername_input")
                        )
                    }
                }
            }

            // Billing Summary & Submit
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (sufficientBalance) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.error.copy(alpha = 0.5f),
                                MaterialTheme.shapes.large
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Paket Dipilih", style = MaterialTheme.typography.bodyMedium)
                            Text("Panel ${selectedTier.label}", style = MaterialTheme.typography.titleSmall)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Harga Paket", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                formatRupiah(selectedPrice),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Saldo Anda Saat Ini", style = MaterialTheme.typography.bodyMedium)
                            Text(formatRupiah(userProfile.balance), style = MaterialTheme.typography.titleSmall)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Sisa Saldo Setelah Buat", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = if (sufficientBalance) formatRupiah(remainingBalance) else "Saldo Kurang",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (sufficientBalance) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        Button(
                            onClick = { onCreatePanel(selectedTier, username, email, serverName) },
                            enabled = !isBusy && sufficientBalance && username.length >= 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("create_panel_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Default.RocketLaunch, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Buat Panel ${selectedTier.label} • ${formatRupiah(selectedPrice)}")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TierCard(
    tier: PanelTier,
    price: Long,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val bgColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface
    val icon = when (tier) {
        PanelTier.ADP -> Icons.Default.AdminPanelSettings
        PanelTier.UNLI -> Icons.Default.AllInclusive
        else -> Icons.Default.Memory
    }

    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(bgColor)
            .border(if (selected) 2.dp else 1.dp, borderColor, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (tier == PanelTier.ADP) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            if (tier == PanelTier.UNLI || tier == PanelTier.ADP) {
                StatusBadge(
                    label = if (tier == PanelTier.ADP) "ADMIN" else "POPULER",
                    color = if (tier == PanelTier.ADP) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
                )
            }
        }
        Text(
            text = tier.label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = if (tier.ramGb == 0) {
                if (tier.rootAdmin) "Full Root Akses" else "RAM & Disk Unlimited"
            } else {
                "${tier.ramGb}GB RAM • ${tier.cpuPercent}% CPU"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = formatRupiah(price),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.Bold
        )
    }
}
