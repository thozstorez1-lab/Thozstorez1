package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.AdminIntegrationSecrets
import com.example.model.FileSubmission
import com.example.model.ProductCategory
import com.example.model.ProductItem
import com.example.model.PublicSettings
import com.example.model.WalletTransaction
import com.example.model.formatRupiah
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge

@Composable
fun AdminScreen(
    publicSettings: PublicSettings,
    secrets: AdminIntegrationSecrets,
    products: List<ProductItem>,
    submissions: List<FileSubmission>,
    transactions: List<WalletTransaction>,
    isBusy: Boolean,
    onSaveSettings: (PublicSettings, AdminIntegrationSecrets) -> Unit,
    onTestPterodactyl: (String, String, String) -> Unit,
    onTestTelegram: (String, String) -> Unit,
    onSaveProduct: (ProductItem) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onApproveSubmission: (FileSubmission) -> Unit,
    onRejectSubmission: (FileSubmission, String) -> Unit,
    onConfirmDeposit: (WalletTransaction) -> Unit,
    onMarkWithdrawPaid: (String) -> Unit,
    onQuickAddOwnBalance: (Long) -> Unit,
) {
    var adminTab by remember { mutableIntStateOf(0) }

    // Editable settings state synced from Firestore
    var storeName by remember { mutableStateOf(publicSettings.storeName) }
    var minWithdraw by remember { mutableStateOf(publicSettings.minWithdraw.toString()) }
    var adminTeleUser by remember { mutableStateOf(publicSettings.adminTelegramUsername) }

    var p1 by remember { mutableStateOf(publicSettings.price1gb.toString()) }
    var p2 by remember { mutableStateOf(publicSettings.price2gb.toString()) }
    var p3 by remember { mutableStateOf(publicSettings.price3gb.toString()) }
    var p4 by remember { mutableStateOf(publicSettings.price4gb.toString()) }
    var p5 by remember { mutableStateOf(publicSettings.price5gb.toString()) }
    var p6 by remember { mutableStateOf(publicSettings.price6gb.toString()) }
    var p7 by remember { mutableStateOf(publicSettings.price7gb.toString()) }
    var p8 by remember { mutableStateOf(publicSettings.price8gb.toString()) }
    var p9 by remember { mutableStateOf(publicSettings.price9gb.toString()) }
    var p10 by remember { mutableStateOf(publicSettings.price10gb.toString()) }
    var pUnli by remember { mutableStateOf(publicSettings.priceUnli.toString()) }
    var pAdp by remember { mutableStateOf(publicSettings.priceAdp.toString()) }

    var panelDomain by remember { mutableStateOf(secrets.panelDomain) }
    var pltaKey by remember { mutableStateOf(secrets.pltaKey) }
    var pltcKey by remember { mutableStateOf(secrets.pltcKey) }
    var nestId by remember { mutableStateOf(secrets.nestId.toString()) }
    var eggId by remember { mutableStateOf(secrets.eggId.toString()) }
    var locationId by remember { mutableStateOf(secrets.locationId.toString()) }

    var tgToken by remember { mutableStateOf(secrets.telegramBotToken) }
    var tgChatId by remember { mutableStateOf(secrets.telegramAdminChatId) }
    var autoReportTg by remember { mutableStateOf(secrets.autoReportTelegram) }

    var kipayBase by remember { mutableStateOf(secrets.kipayBaseUrl) }
    var kipayMerchant by remember { mutableStateOf(secrets.kipayMerchantCode) }
    var kipayKey by remember { mutableStateOf(secrets.kipayApiKey) }

    var ghToken by remember { mutableStateOf(secrets.githubToken) }
    var ghOwner by remember { mutableStateOf(secrets.githubOwner) }
    var ghRepo by remember { mutableStateOf(secrets.githubRepo) }
    var ghBranch by remember { mutableStateOf(secrets.githubBranch) }
    var ghPath by remember { mutableStateOf(secrets.githubFilePath) }

    LaunchedEffect(publicSettings) {
        storeName = publicSettings.storeName
        minWithdraw = publicSettings.minWithdraw.toString()
        adminTeleUser = publicSettings.adminTelegramUsername
        p1 = publicSettings.price1gb.toString()
        p2 = publicSettings.price2gb.toString()
        p3 = publicSettings.price3gb.toString()
        p4 = publicSettings.price4gb.toString()
        p5 = publicSettings.price5gb.toString()
        p6 = publicSettings.price6gb.toString()
        p7 = publicSettings.price7gb.toString()
        p8 = publicSettings.price8gb.toString()
        p9 = publicSettings.price9gb.toString()
        p10 = publicSettings.price10gb.toString()
        pUnli = publicSettings.priceUnli.toString()
        pAdp = publicSettings.priceAdp.toString()
    }

    LaunchedEffect(secrets) {
        panelDomain = secrets.panelDomain
        pltaKey = secrets.pltaKey
        pltcKey = secrets.pltcKey
        nestId = secrets.nestId.toString()
        eggId = secrets.eggId.toString()
        locationId = secrets.locationId.toString()
        tgToken = secrets.telegramBotToken
        tgChatId = secrets.telegramAdminChatId
        autoReportTg = secrets.autoReportTelegram
        kipayBase = secrets.kipayBaseUrl
        kipayMerchant = secrets.kipayMerchantCode
        kipayKey = secrets.kipayApiKey
        ghToken = secrets.githubToken
        ghOwner = secrets.githubOwner
        ghRepo = secrets.githubRepo
        ghBranch = secrets.githubBranch
        ghPath = secrets.githubFilePath
    }

    fun buildCurrentPublic() = PublicSettings(
        storeName = storeName,
        panelDomain = panelDomain,
        adminTelegramUsername = adminTeleUser,
        minWithdraw = minWithdraw.toLongOrNull() ?: 10000L,
        price1gb = p1.toLongOrNull() ?: 0L,
        price2gb = p2.toLongOrNull() ?: 0L,
        price3gb = p3.toLongOrNull() ?: 0L,
        price4gb = p4.toLongOrNull() ?: 0L,
        price5gb = p5.toLongOrNull() ?: 0L,
        price6gb = p6.toLongOrNull() ?: 0L,
        price7gb = p7.toLongOrNull() ?: 0L,
        price8gb = p8.toLongOrNull() ?: 0L,
        price9gb = p9.toLongOrNull() ?: 0L,
        price10gb = p10.toLongOrNull() ?: 0L,
        priceUnli = pUnli.toLongOrNull() ?: 0L,
        priceAdp = pAdp.toLongOrNull() ?: 0L,
    )

    fun buildCurrentSecrets() = AdminIntegrationSecrets(
        panelDomain = panelDomain,
        pltaKey = pltaKey,
        pltcKey = pltcKey,
        nestId = nestId.toLongOrNull() ?: 1L,
        eggId = eggId.toLongOrNull() ?: 15L,
        locationId = locationId.toLongOrNull() ?: 1L,
        telegramBotToken = tgToken,
        telegramAdminChatId = tgChatId,
        autoReportTelegram = autoReportTg,
        kipayBaseUrl = kipayBase,
        kipayMerchantCode = kipayMerchant,
        kipayApiKey = kipayKey,
        githubToken = ghToken,
        githubOwner = ghOwner,
        githubRepo = ghRepo,
        githubBranch = ghBranch,
        githubFilePath = ghPath
    )

    var showProductDialog by remember { mutableStateOf(false) }

    val pendingSubmissions = submissions.filter { it.status == "PENDING" }
    val pendingTransactions = transactions.filter { it.status == "PENDING" }
    val pendingCount = pendingSubmissions.size + pendingTransactions.size

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
        ) {
            ScrollableTabRow(
                selectedTabIndex = adminTab,
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(selected = adminTab == 0, onClick = { adminTab = 0 }, text = { Text("Harga & Panel") })
                Tab(selected = adminTab == 1, onClick = { adminTab = 1 }, text = { Text("API & GitHub") })
                Tab(selected = adminTab == 2, onClick = { adminTab = 2 }, text = { Text("Produk ZIP") })
                Tab(
                    selected = adminTab == 3,
                    onClick = { adminTab = 3 },
                    text = { Text(if (pendingCount > 0) "Approval ($pendingCount)" else "Approval") }
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (adminTab) {
                    0 -> {
                        item {
                            SectionHeader(
                                title = "Setting Harga Panel & Pterodactyl",
                                subtitle = "Atur harga 1GB–10GB, Unlimited, ADP serta Domain, PLTA, dan PLTC"
                            )
                        }
                        item {
                            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                                Column(
                                    modifier = Modifier
                                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.large)
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Konfigurasi Domain, PLTA & PLTC", style = MaterialTheme.typography.titleMedium)
                                    OutlinedTextField(value = panelDomain, onValueChange = { panelDomain = it }, label = { Text("Domain Panel (https://panel.domain.com)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(value = pltaKey, onValueChange = { pltaKey = it }, label = { Text("PLTA (Application API Key)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(value = pltcKey, onValueChange = { pltcKey = it }, label = { Text("PLTC (Client API Key)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        NumberField(nestId, { nestId = it }, "Nest ID", Modifier.weight(1f))
                                        NumberField(eggId, { eggId = it }, "Egg ID", Modifier.weight(1f))
                                        NumberField(locationId, { locationId = it }, "Loc ID", Modifier.weight(1f))
                                    }
                                    OutlinedButton(
                                        onClick = { onTestPterodactyl(panelDomain, pltaKey, pltcKey) },
                                        enabled = !isBusy,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.SettingsEthernet, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Tes Koneksi Pterodactyl")
                                    }
                                }
                            }
                        }

                        item {
                            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                                Column(
                                    modifier = Modifier
                                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.large)
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Harga Setiap GB, UNLI & ADP (Rp)", style = MaterialTheme.typography.titleMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        NumberField(p1, { p1 = it }, "1 GB", Modifier.weight(1f))
                                        NumberField(p2, { p2 = it }, "2 GB", Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        NumberField(p3, { p3 = it }, "3 GB", Modifier.weight(1f))
                                        NumberField(p4, { p4 = it }, "4 GB", Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        NumberField(p5, { p5 = it }, "5 GB", Modifier.weight(1f))
                                        NumberField(p6, { p6 = it }, "6 GB", Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        NumberField(p7, { p7 = it }, "7 GB", Modifier.weight(1f))
                                        NumberField(p8, { p8 = it }, "8 GB", Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        NumberField(p9, { p9 = it }, "9 GB", Modifier.weight(1f))
                                        NumberField(p10, { p10 = it }, "10 GB", Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        NumberField(pUnli, { pUnli = it }, "UNLI", Modifier.weight(1f))
                                        NumberField(pAdp, { pAdp = it }, "ADP (Admin)", Modifier.weight(1f))
                                    }
                                    OutlinedTextField(value = storeName, onValueChange = { storeName = it }, label = { Text("Nama Toko") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        NumberField(minWithdraw, { minWithdraw = it }, "Min Tarik (Rp)", Modifier.weight(1f))
                                        OutlinedTextField(value = adminTeleUser, onValueChange = { adminTeleUser = it }, label = { Text("@Telegram Admin") }, singleLine = true, modifier = Modifier.weight(1f))
                                    }
                                    Button(
                                        onClick = { onSaveSettings(buildCurrentPublic(), buildCurrentSecrets()) },
                                        enabled = !isBusy,
                                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_admin_pricing_button")
                                    ) {
                                        Icon(Icons.Default.Save, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Simpan Harga & Panel Settings")
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        item {
                            SectionHeader(
                                title = "Koneksi Telegram, Kipay & GitHub",
                                subtitle = "Konfigurasi token backend dan payment gateway"
                            )
                        }
                        item {
                            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                                Column(
                                    modifier = Modifier
                                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.large)
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Bot Telegram Admin", style = MaterialTheme.typography.titleMedium)
                                    OutlinedTextField(value = tgToken, onValueChange = { tgToken = it }, label = { Text("Telegram Bot Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(value = tgChatId, onValueChange = { tgChatId = it }, label = { Text("ID Telegram Admin (Chat ID)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Auto-laporan pembelian ke Telegram", style = MaterialTheme.typography.bodyMedium)
                                        Switch(checked = autoReportTg, onCheckedChange = { autoReportTg = it })
                                    }
                                    OutlinedButton(
                                        onClick = { onTestTelegram(tgToken, tgChatId) },
                                        enabled = !isBusy,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Tes Kirim Pesan Telegram")
                                    }
                                }
                            }
                        }
                        item {
                            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                                Column(
                                    modifier = Modifier
                                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.large)
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Kipay Payment Gateway", style = MaterialTheme.typography.titleMedium)
                                    OutlinedTextField(value = kipayBase, onValueChange = { kipayBase = it }, label = { Text("Kipay Base URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(value = kipayMerchant, onValueChange = { kipayMerchant = it }, label = { Text("Kipay Merchant Code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(value = kipayKey, onValueChange = { kipayKey = it }, label = { Text("Kipay API Key") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                        item {
                            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                                Column(
                                    modifier = Modifier
                                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.large)
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("GitHub HTML Upload", style = MaterialTheme.typography.titleMedium)
                                    OutlinedTextField(value = ghToken, onValueChange = { ghToken = it }, label = { Text("GitHub Personal Access Token (PAT)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(value = ghOwner, onValueChange = { ghOwner = it }, label = { Text("Owner / Username") }, singleLine = true, modifier = Modifier.weight(1f))
                                        OutlinedTextField(value = ghRepo, onValueChange = { ghRepo = it }, label = { Text("Nama Repo") }, singleLine = true, modifier = Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(value = ghBranch, onValueChange = { ghBranch = it }, label = { Text("Branch") }, singleLine = true, modifier = Modifier.weight(1f))
                                        OutlinedTextField(value = ghPath, onValueChange = { ghPath = it }, label = { Text("Path HTML") }, singleLine = true, modifier = Modifier.weight(1f))
                                    }
                                    Button(
                                        onClick = { onSaveSettings(buildCurrentPublic(), buildCurrentSecrets()) },
                                        enabled = !isBusy,
                                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_api_github_button")
                                    ) {
                                        Icon(Icons.Default.Save, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Simpan Semua Integrasi")
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        item {
                            SectionHeader(
                                title = "Kelola Produk ZIP Bot WA & Telegram",
                                subtitle = "Tambah atau hapus produk resmi toko",
                                trailing = {
                                    Button(onClick = { showProductDialog = true }, modifier = Modifier.testTag("add_admin_product_button")) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Tambah")
                                    }
                                }
                            )
                        }
                        if (products.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.Add,
                                    title = "Belum ada produk",
                                    message = "Tambahkan file ZIP Bot WhatsApp, Bot Telegram, atau script lainnya."
                                )
                            }
                        } else {
                            items(products, key = { it.id }) { prod ->
                                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(prod.title, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${ProductCategory.fromRaw(prod.category).label} • ${formatRupiah(prod.price)} • ${prod.fileName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(onClick = { onDeleteProduct(prod.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Hapus produk", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    3 -> {
                        item {
                            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Isi Saldo Admin Cepat", style = MaterialTheme.typography.titleSmall)
                                        Text("Tambah saldo ke akun Admin Anda", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Button(onClick = { onQuickAddOwnBalance(50000L) }, enabled = !isBusy) {
                                        Text("+Rp 50rb")
                                    }
                                }
                            }
                        }

                        item {
                            SectionHeader(
                                title = "Persetujuan File User (${pendingSubmissions.size})",
                                subtitle = "File yang masuk dari user akan tampil di katalog setelah Anda setujui"
                            )
                        }

                        if (pendingSubmissions.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.Check,
                                    title = "Tidak ada pengajuan tertunda",
                                    message = "Semua file ZIP yang diunggah user telah diproses."
                                )
                            }
                        } else {
                            items(pendingSubmissions, key = { it.id }) { sub ->
                                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(sub.title, style = MaterialTheme.typography.titleSmall)
                                            StatusBadge(sub.status, MaterialTheme.colorScheme.tertiary)
                                        }
                                        Text("Penjual: ${sub.sellerName} • ${formatRupiah(sub.price)}", style = MaterialTheme.typography.labelMedium)
                                        Text("File: ${sub.fileName} (${sub.fileSizeBytes / 1024} KB)", style = MaterialTheme.typography.labelSmall)
                                        Text(sub.description, style = MaterialTheme.typography.bodySmall)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onApproveSubmission(sub) },
                                                enabled = !isBusy,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Setujui")
                                            }
                                            OutlinedButton(
                                                onClick = { onRejectSubmission(sub, "Tidak memenuhi syarat admin") },
                                                enabled = !isBusy,
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Tolak")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            SectionHeader(
                                title = "Konfirmasi Top Up & Tarik Saldo (${pendingTransactions.size})",
                                subtitle = "Verifikasi tagihan Kipay atau selesaikan penarikan dana user"
                            )
                        }

                        items(pendingTransactions, key = { it.id }) { tx ->
                            val isTopUp = tx.txType == "TOPUP_KIPAY"
                            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${if (isTopUp) "Top Up Kipay" else "Tarik Saldo"} • ${formatRupiah(tx.amount)}",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            "${tx.accountName} • ${tx.method} (${tx.referenceId})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            if (isTopUp) onConfirmDeposit(tx)
                                            else onMarkWithdrawPaid(tx.id)
                                        },
                                        enabled = !isBusy
                                    ) {
                                        Text(if (isTopUp) "ACC Saldo" else "Tandai PAID")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProductDialog) {
        AddProductDialog(
            onDismiss = { showProductDialog = false },
            onSave = { prod ->
                showProductDialog = false
                onSaveProduct(prod)
            }
        )
    }
}

@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.filter(Char::isDigit)) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = modifier
    )
}

@Composable
private fun AddProductDialog(
    onDismiss: () -> Unit,
    onSave: (ProductItem) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ProductCategory.BOT_WA) }
    var price by remember { mutableStateOf("25000") }
    var fileName by remember { mutableStateOf("bot-wa-md.zip") }
    var downloadUrl by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Produk ZIP Resmi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul Produk") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProductCategory.entries.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) })
                    }
                }
                OutlinedTextField(value = price, onValueChange = { price = it.filter(Char::isDigit) }, label = { Text("Harga (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = fileName, onValueChange = { fileName = it }, label = { Text("Nama File ZIP") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = downloadUrl, onValueChange = { downloadUrl = it }, label = { Text("Link Download ZIP (GitHub/Drive)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Deskripsi") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        ProductItem(
                            title = title,
                            category = category.name,
                            price = price.toLongOrNull() ?: 0L,
                            fileName = fileName,
                            downloadUrl = downloadUrl,
                            description = description.ifBlank { "Script siap pakai" },
                            active = true
                        )
                    )
                },
                enabled = title.trim().length >= 2
            ) {
                Text("Simpan Produk")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
