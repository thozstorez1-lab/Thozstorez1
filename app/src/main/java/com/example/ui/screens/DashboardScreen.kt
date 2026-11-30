package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.PublicSettings
import com.example.model.PurchaseRecord
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.WalletTransaction
import com.example.model.formatRupiah
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatMiniCard
import com.example.ui.components.StatusBadge
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun DashboardScreen(
    userProfileState: UiState<UserProfile>,
    purchasesState: UiState<List<PurchaseRecord>>,
    transactionsState: UiState<List<WalletTransaction>>,
    publicSettings: PublicSettings,
    isAdmin: Boolean,
    lastKipayUrl: Pair<String, String>?,
    onTopUpKipay: (Long, String) -> Unit,
    onRequestWithdraw: (Long, String, String, String) -> Unit,
    onClearKipayDialog: () -> Unit,
    onNavigateToPanel: () -> Unit,
    onNavigateToMarketplace: () -> Unit,
    onSignOut: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showTopUpDialog by remember { mutableStateOf(false) }
    var showWithdrawDialog by remember { mutableStateOf(false) }
    var historyTab by remember { mutableIntStateOf(0) }

    val profile = (userProfileState as? UiState.Success)?.data ?: UserProfile()
    val purchases = (purchasesState as? UiState.Success)?.data.orEmpty()
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Greeting & Sign Out
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = profile.displayName.take(1).uppercase().ifBlank { "P" },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = profile.displayName.ifBlank { "Pengguna" },
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isAdmin) {
                                    Spacer(Modifier.width(8.dp))
                                    StatusBadge("ADMIN", MaterialTheme.colorScheme.secondary)
                                }
                            }
                            Text(
                                text = profile.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Keluar akun",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Hero Balance Card ("Saldo Anda")
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.extraLarge)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF0A2540),
                                    Color(0xFF0D3B4C),
                                    Color(0xFF082E2D)
                                )
                            )
                        )
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                            MaterialTheme.shapes.extraLarge
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Saldo Anda",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                            StatusBadge("KIPAY READY", MaterialTheme.colorScheme.secondary)
                        }

                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = formatRupiah(profile.balance),
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            modifier = Modifier.testTag("balance_value_text")
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Total Belanja: ${formatRupiah(profile.totalSpent)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF94A3B8)
                        )

                        Spacer(Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickWalletAction(
                                icon = Icons.Default.AddCard,
                                label = "Top Up",
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f).testTag("btn_topup_kipay"),
                                onClick = { showTopUpDialog = true }
                            )
                            QuickWalletAction(
                                icon = Icons.Default.Payments,
                                label = "Tarik",
                                accent = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f).testTag("btn_withdraw"),
                                onClick = { showWithdrawDialog = true }
                            )
                            QuickWalletAction(
                                icon = Icons.Default.Dns,
                                label = "Panel",
                                accent = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f).testTag("btn_quick_panel"),
                                onClick = onNavigateToPanel
                            )
                            QuickWalletAction(
                                icon = Icons.Default.Sell,
                                label = "Produk",
                                accent = Color(0xFF38BDF8),
                                modifier = Modifier.weight(1f).testTag("btn_quick_market"),
                                onClick = onNavigateToMarketplace
                            )
                        }
                    }
                }
            }

            // Stats Row
            item {
                val activePanels = purchases.count { it.itemType == "PANEL" && it.status == "ACTIVE" }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatMiniCard(
                        title = "Data Pembelian",
                        value = "${purchases.size}",
                        icon = Icons.Default.ShoppingBag,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    StatMiniCard(
                        title = "Panel Aktif",
                        value = "$activePanels",
                        icon = Icons.Default.Dns,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    StatMiniCard(
                        title = "Kipay / Tarik",
                        value = "${transactions.size}",
                        icon = Icons.Default.ReceiptLong,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Tab switcher: Data Pembelian vs Riwayat Saldo
            item {
                TabRow(
                    selectedTabIndex = historyTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.clip(MaterialTheme.shapes.medium)
                ) {
                    Tab(
                        selected = historyTab == 0,
                        onClick = { historyTab = 0 },
                        text = { Text("Data Pembelian (${purchases.size})") }
                    )
                    Tab(
                        selected = historyTab == 1,
                        onClick = { historyTab = 1 },
                        text = { Text("Top Up & Tarik (${transactions.size})") }
                    )
                }
            }

            if (historyTab == 0) {
                item {
                    SectionHeader(
                        title = "Data Pembelian Anda",
                        subtitle = "Klik salin untuk kredensial panel atau unduh produk ZIP"
                    )
                }
                if (purchases.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.ShoppingBag,
                            title = "Belum ada pembelian",
                            message = "Buat akun Panel Pterodactyl atau beli script Bot WA/Telegram untuk melihat data pembelian Anda di sini."
                        )
                    }
                } else {
                    items(purchases, key = { it.id }) { item ->
                        PurchaseItemCard(
                            purchase = item,
                            onCopy = { label, text ->
                                clipboard.setText(AnnotatedString(text))
                                onNotify("$label disalin ke clipboard")
                            },
                            onOpenUrl = { url ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }.onFailure {
                                    onNotify("Tidak dapat membuka URL: $url")
                                }
                            }
                        )
                    }
                }
            } else {
                item {
                    SectionHeader(
                        title = "Riwayat Kipay & Tarik Saldo",
                        subtitle = "Status deposit QRIS Kipay dan penarikan dana"
                    )
                }
                if (transactions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.ReceiptLong,
                            title = "Belum ada transaksi saldo",
                            message = "Gunakan tombol Top Up (Kipay) atau Tarik Saldo di atas untuk mulai bertransaksi."
                        )
                    }
                } else {
                    items(transactions, key = { it.id }) { tx ->
                        TransactionCard(
                            tx = tx,
                            onOpenPayment = { url ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }.onFailure { onNotify("Link pembayaran: $url") }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showTopUpDialog) {
        TopUpKipayDialog(
            onDismiss = { showTopUpDialog = false },
            onSubmit = { amount, method ->
                showTopUpDialog = false
                onTopUpKipay(amount, method)
            }
        )
    }

    if (showWithdrawDialog) {
        WithdrawDialog(
            currentBalance = profile.balance,
            minWithdraw = publicSettings.minWithdraw,
            onDismiss = { showWithdrawDialog = false },
            onSubmit = { amount, method, target, name ->
                showWithdrawDialog = false
                onRequestWithdraw(amount, method, target, name)
            }
        )
    }

    if (lastKipayUrl != null) {
        val (ref, payUrl) = lastKipayUrl
        AlertDialog(
            onDismissRequest = onClearKipayDialog,
            title = { Text("Tagihan Kipay Dibuat") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Referensi: $ref", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "Buka halaman pembayaran Kipay di bawah ini untuk menyelesaikan pembayaran.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = payUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(payUrl)))
                    }
                    onClearKipayDialog()
                }) {
                    Text("Bayar Sekarang")
                }
            },
            dismissButton = {
                TextButton(onClick = onClearKipayDialog) { Text("Tutup") }
            }
        )
    }
}

@Composable
private fun QuickWalletAction(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1
        )
    }
}

@Composable
private fun PurchaseItemCard(
    purchase: PurchaseRecord,
    onCopy: (String, String) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val statusColor = when (purchase.status) {
        "ACTIVE", "PAID" -> MaterialTheme.colorScheme.secondary
        "PENDING" -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }
    val dateStr = remember(purchase.createdAt) {
        purchase.createdAt?.toDate()?.let {
            SimpleDateFormat("dd MMM HH:mm", Locale("in", "ID")).format(it)
        } ?: "Baru saja"
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(purchase.itemName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "$dateStr • ${formatRupiah(purchase.amount)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                StatusBadge(purchase.status, statusColor)
            }

            if (purchase.itemType == "PANEL" && purchase.panelUsername.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (purchase.panelDomain.isNotBlank()) {
                            Text("Domain: ${purchase.panelDomain}", style = MaterialTheme.typography.labelSmall)
                        }
                        Text("User: ${purchase.panelUsername}", style = MaterialTheme.typography.labelMedium)
                        if (purchase.panelPassword.isNotBlank()) {
                            Text("Pass: ${purchase.panelPassword}", style = MaterialTheme.typography.labelMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val info = "Domain: ${purchase.panelDomain}\nUser: ${purchase.panelUsername}\nPass: ${purchase.panelPassword}"
                                    onCopy("Kredensial panel", info)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Salin Login", style = MaterialTheme.typography.labelSmall)
                            }
                            if (purchase.panelDomain.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { onOpenUrl(purchase.panelDomain) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Buka Panel", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            if (purchase.itemType == "PRODUCT" && purchase.downloadUrl.isNotBlank()) {
                OutlinedButton(
                    onClick = { onOpenUrl(purchase.downloadUrl) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Unduh / Buka File Produk")
                }
            }
        }
    }
}

@Composable
private fun TransactionCard(
    tx: WalletTransaction,
    onOpenPayment: (String) -> Unit
) {
    val isTopUp = tx.txType == "TOPUP_KIPAY"
    val statusColor = when (tx.status) {
        "PAID" -> MaterialTheme.colorScheme.secondary
        "PENDING" -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isTopUp) "Top Up Kipay (${tx.method})" else "Tarik Saldo (${tx.method})",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "${if (isTopUp) "+" else "-"}${formatRupiah(tx.amount)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isTopUp) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.Bold
                    )
                }
                StatusBadge(tx.status, statusColor)
            }
            Text(
                text = if (isTopUp) "Ref: ${tx.referenceId}" else "Tujuan: ${tx.accountTarget} (${tx.accountName})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isTopUp && tx.paymentUrl.isNotBlank() && tx.status == "PENDING") {
                OutlinedButton(onClick = { onOpenPayment(tx.paymentUrl) }) {
                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Lanjutkan Pembayaran Kipay")
                }
            }
        }
    }
}

@Composable
private fun TopUpKipayDialog(
    onDismiss: () -> Unit,
    onSubmit: (Long, String) -> Unit
) {
    var amountText by remember { mutableStateOf("25000") }
    var selectedMethod by remember { mutableStateOf("QRIS_KIPAY") }
    val presets = listOf(10000L, 25000L, 50000L, 100000L)
    val methods = listOf("QRIS_KIPAY", "DANA", "OVO", "BCA_VA")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Top Up Saldo via Kipay") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pilih nominal cepat atau ketik jumlah:", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = amountText == preset.toString(),
                            onClick = { amountText = preset.toString() },
                            label = { Text("${preset / 1000}rb", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("topup_amount_input")
                )
                Text("Metode Pembayaran Kipay:", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    methods.forEach { m ->
                        FilterChip(
                            selected = selectedMethod == m,
                            onClick = { selectedMethod = m },
                            label = { Text(m.replace("_KIPAY", ""), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(amountText.toLongOrNull() ?: 0L, selectedMethod) },
                modifier = Modifier.testTag("confirm_topup_button")
            ) {
                Text("Buat Tagihan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun WithdrawDialog(
    currentBalance: Long,
    minWithdraw: Long,
    onDismiss: () -> Unit,
    onSubmit: (Long, String, String, String) -> Unit
) {
    var amountText by remember { mutableStateOf(minWithdraw.toString()) }
    var method by remember { mutableStateOf("DANA") }
    var accountTarget by remember { mutableStateOf("") }
    var accountName by remember { mutableStateOf("") }
    val methods = listOf("DANA", "GOPAY", "OVO", "BCA", "BRI")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tarik Saldo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Saldo tersedia: ${formatRupiah(currentBalance)} (Min. ${formatRupiah(minWithdraw)})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    methods.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Nominal Penarikan (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("withdraw_amount_input")
                )
                OutlinedTextField(
                    value = accountTarget,
                    onValueChange = { accountTarget = it },
                    label = { Text("Nomor Rekening / E-Wallet") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("withdraw_target_input")
                )
                OutlinedTextField(
                    value = accountName,
                    onValueChange = { accountName = it },
                    label = { Text("Atas Nama") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("withdraw_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        amountText.toLongOrNull() ?: 0L,
                        method,
                        accountTarget,
                        accountName
                    )
                },
                modifier = Modifier.testTag("confirm_withdraw_button")
            ) {
                Text("Ajukan Tarik")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
