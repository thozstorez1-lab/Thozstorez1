package com.example.ui

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ExternalIntegrationsService
import com.example.data.GitHubUploadResult
import com.example.data.HtmlDashboardGenerator
import com.example.data.PanelKuRepository
import com.example.model.AdminIntegrationSecrets
import com.example.model.AutomationIdea
import com.example.model.FileSubmission
import com.example.model.PanelTier
import com.example.model.ProductCategory
import com.example.model.ProductItem
import com.example.model.PublicSettings
import com.example.model.PurchaseRecord
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.WalletTransaction
import com.example.model.formatRupiah
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(
    private val repository: PanelKuRepository,
    private val integrations: ExternalIntegrationsService,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String,
    val isEmailVerified: Boolean,
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(
        isEmailVerified && userEmail.equals("thozstorez1@gmail.com", ignoreCase = true)
    )
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _lastGitHubResult = MutableStateFlow<GitHubUploadResult?>(null)
    val lastGitHubResult: StateFlow<GitHubUploadResult?> = _lastGitHubResult.asStateFlow()

    private val _lastKipayPaymentUrl = MutableStateFlow<Pair<String, String>?>(null)
    val lastKipayPaymentUrl: StateFlow<Pair<String, String>?> = _lastKipayPaymentUrl.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    val automationIdeas: List<AutomationIdea> = listOf(
        AutomationIdea(
            title = "Auto-Laporan Pembelian & Approval ke Telegram",
            tag = "Telegram Bot",
            summary = "Setiap transaksi panel Pterodactyl, ZIP bot, atau upload file user langsung mengirim struk rapi ke Chat ID Admin.",
            steps = listOf(
                "Buat bot baru via @BotFather dan salin Bot Token.",
                "Ambil Chat ID Anda via @userinfobot lalu simpan di Admin Settings.",
                "Jalankan script server-telegram-bot.js di VPS/Panel agar admin bisa balas /approve langsung."
            )
        ),
        AutomationIdea(
            title = "Landing Page HTML Live di GitHub Pages",
            tag = "GitHub HTML",
            summary = "Sinkronkan harga 1GB–10GB, Unli, ADP, dan katalog ZIP Bot WA/Telegram ke repo GitHub menjadi toko web aktif 24/7.",
            steps = listOf(
                "Buat repo GitHub publik (misal: panelku-store) dan aktifkan GitHub Pages (branch main).",
                "Buat Personal Access Token (PAT) dengan izin repo/contents.",
                "Tekan 'Upload HTML ke GitHub' di tab Hub kapan saja Anda mengubah harga."
            )
        ),
        AutomationIdea(
            title = "Bundling Bot WhatsApp + Panel 5GB + Kipay QRIS",
            tag = "Strategi Cuan",
            summary = "Jual paket bundling siap pakai: user beli Panel 5GB + ZIP Bot WA MD dalam satu transaksi dengan margin reseller lebih tinggi.",
            steps = listOf(
                "Atur harga Panel 1GB–10GB, Unli, dan ADP di Admin Settings.",
                "Tambahkan ZIP Bot WA & Bot Telegram di tab Produk Admin.",
                "Terima deposit QRIS instan melalui integrasi Kipay."
            )
        ),
        AutomationIdea(
            title = "Marketplace Komunitas User Upload File",
            tag = "Kurasi Aman",
            summary = "User dapat mengirim file ZIP script buatan mereka langsung ke Telegram Admin untuk dicek keamanannya sebelum tampil di katalog.",
            steps = listOf(
                "User memilih file ZIP lewat Android File Picker (tanpa izin penyimpanan berlebih).",
                "File & detail harga terkirim otomatis ke ID Telegram Admin.",
                "Admin memeriksa file lalu menekan Setujui di Dashboard Admin."
            )
        )
    )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, userDisplayName, userEmail)
            val adminByDoc = repository.checkIsAdminDoc(currentUserId)
            if (adminByDoc) {
                _isAdmin.value = true
            }
            if (_isAdmin.value) {
                repository.ensureDefaultAdminData()
            }
        }
    }

    private fun <T> wrapStream(
        flow: kotlinx.coroutines.flow.Flow<T>,
        fallbackMsg: String
    ): StateFlow<UiState<T>> = flow
        .map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: fallbackMsg))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val userProfileState: StateFlow<UiState<UserProfile>> =
        wrapStream(repository.observeUserProfile(currentUserId), "Gagal memuat profil & saldo")

    val publicSettingsState: StateFlow<UiState<PublicSettings>> =
        wrapStream(repository.observePublicSettings(currentUserId), "Gagal memuat pengaturan harga")

    val adminSecretsState: StateFlow<UiState<AdminIntegrationSecrets>> =
        wrapStream(
            if (_isAdmin.value) repository.observeAdminSecrets(currentUserId)
            else flowOf(AdminIntegrationSecrets()),
            "Gagal memuat konfigurasi rahasia admin"
        )

    val productsState: StateFlow<UiState<List<ProductItem>>> =
        wrapStream(
            if (_isAdmin.value) repository.observeAllProductsAdmin(currentUserId)
            else repository.observeActiveProducts(currentUserId),
            "Gagal memuat katalog produk"
        )

    val purchasesState: StateFlow<UiState<List<PurchaseRecord>>> =
        wrapStream(repository.observeUserPurchases(currentUserId), "Gagal memuat data pembelian")

    val submissionsState: StateFlow<UiState<List<FileSubmission>>> =
        wrapStream(
            if (_isAdmin.value) repository.observeAllSubmissionsAdmin(currentUserId)
            else repository.observeUserSubmissions(currentUserId),
            "Gagal memuat pengajuan file"
        )

    val transactionsState: StateFlow<UiState<List<WalletTransaction>>> =
        wrapStream(
            if (_isAdmin.value) repository.observeAllTransactionsAdmin(currentUserId)
            else repository.observeUserTransactions(currentUserId),
            "Gagal memuat riwayat transaksi"
        )

    val allPurchasesAdminState: StateFlow<UiState<List<PurchaseRecord>>> =
        wrapStream(
            if (_isAdmin.value) repository.observeAllPurchasesAdmin(currentUserId)
            else flowOf(emptyList()),
            "Gagal memuat laporan pembelian admin"
        )

    private fun currentSettings(): PublicSettings =
        (publicSettingsState.value as? UiState.Success)?.data ?: PublicSettings()

    private fun currentSecrets(): AdminIntegrationSecrets =
        (adminSecretsState.value as? UiState.Success)?.data ?: AdminIntegrationSecrets()

    private fun currentProfile(): UserProfile =
        (userProfileState.value as? UiState.Success)?.data ?: UserProfile(userId = currentUserId)

    // --- ACTIONS ---

    fun createPterodactylPanel(
        tier: PanelTier,
        panelUsername: String,
        panelEmail: String,
        serverName: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val settings = currentSettings()
                val secrets = currentSecrets()
                val price = settings.priceForTier(tier)
                val profile = currentProfile()

                if (profile.balance < price) {
                    _events.tryEmit("Saldo kurang! Butuh ${formatRupiah(price)}, saldo Anda ${formatRupiah(profile.balance)}.")
                    return@launch
                }

                val cleanUser = panelUsername.trim().lowercase().replace(Regex("[^a-z0-9_]"), "")
                if (cleanUser.length < 3) {
                    _events.tryEmit("Username panel minimal 3 huruf/angka.")
                    return@launch
                }

                if (!_isAdmin.value || secrets.panelDomain.isBlank() || secrets.pltaKey.isBlank()) {
                    if (!_isAdmin.value) {
                        // Non-admin creates a panel order record and deducts balance; backend/admin provisions via PLTA
                        val pendingPurchase = PurchaseRecord(
                            userId = currentUserId,
                            itemType = "PANEL",
                            itemName = "Panel Pterodactyl ${tier.label}",
                            tierOrCategory = tier.code,
                            amount = price,
                            status = "PENDING",
                            panelDomain = settings.panelDomain,
                            panelUsername = cleanUser,
                            panelPassword = "",
                            serverId = "",
                            telegramReported = false,
                        )
                        repository.spendBalanceAndRecordPurchase(pendingPurchase).fold(
                            onSuccess = {
                                _events.tryEmit("Order Panel ${tier.label} masuk antrean! Saldo terpotong ${formatRupiah(price)}.")
                            },
                            onFailure = { _events.tryEmit(it.message ?: "Gagal memproses order panel.") }
                        )
                    } else {
                        _events.tryEmit("Domain dan PLTA belum diisi di Admin Settings.")
                    }
                    return@launch
                }

                val pteroResult = integrations.createPterodactylPanel(
                    rawDomain = secrets.panelDomain,
                    pltaKey = secrets.pltaKey,
                    username = cleanUser,
                    email = panelEmail.ifBlank { userEmail },
                    serverName = serverName,
                    tier = tier,
                    nestId = secrets.nestId,
                    eggId = secrets.eggId,
                    locationId = secrets.locationId
                )

                pteroResult.fold(
                    onSuccess = { created ->
                        var telegramReported = false
                        if (secrets.autoReportTelegram && secrets.telegramBotToken.isNotBlank() && secrets.telegramAdminChatId.isNotBlank()) {
                            val msg = buildString {
                                append("🖥 <b>LAPORAN PEMBUATAN PANEL BARU</b>\n")
                                append("• Paket: <b>${tier.label}</b>\n")
                                append("• Harga: <b>${formatRupiah(price)}</b>\n")
                                append("• Pembeli: $userDisplayName ($userEmail)\n")
                                append("• Username Panel: <code>${created.username}</code>\n")
                                append("• Server ID: <code>${created.serverId}</code>\n")
                                append("• Domain: ${created.domain}")
                            }
                            telegramReported = integrations.sendTelegramMessage(
                                secrets.telegramBotToken,
                                secrets.telegramAdminChatId,
                                msg
                            ).isSuccess
                        }

                        val purchase = PurchaseRecord(
                            userId = currentUserId,
                            itemType = "PANEL",
                            itemName = "Panel Pterodactyl ${tier.label}",
                            tierOrCategory = tier.code,
                            amount = price,
                            status = "ACTIVE",
                            panelDomain = created.domain,
                            panelUsername = created.username,
                            panelPassword = created.password,
                            serverId = created.serverId,
                            telegramReported = telegramReported
                        )
                        repository.spendBalanceAndRecordPurchase(purchase).fold(
                            onSuccess = {
                                _events.tryEmit("Panel ${tier.label} berhasil dibuat! Saldo berkurang ${formatRupiah(price)}.")
                            },
                            onFailure = { err ->
                                _events.tryEmit("Panel dibuat di server, tetapi gagal simpan transaksi: ${err.message}")
                            }
                        )
                    },
                    onFailure = { err ->
                        _events.tryEmit("Gagal membuat panel di Pterodactyl: ${err.message}")
                    }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun buyProduct(product: ProductItem) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val profile = currentProfile()
                if (profile.balance < product.price) {
                    _events.tryEmit("Saldo kurang! Butuh ${formatRupiah(product.price)}, saldo Anda ${formatRupiah(profile.balance)}.")
                    return@launch
                }
                val secrets = currentSecrets()
                var reported = false
                if (_isAdmin.value && secrets.autoReportTelegram && secrets.telegramBotToken.isNotBlank() && secrets.telegramAdminChatId.isNotBlank()) {
                    val msg = buildString {
                        append("📦 <b>PEMBELIAN PRODUK DIGITAL</b>\n")
                        append("• Produk: <b>${product.title}</b>\n")
                        append("• Kategori: ${ProductCategory.fromRaw(product.category).label}\n")
                        append("• Harga: <b>${formatRupiah(product.price)}</b>\n")
                        append("• Pembeli: $userDisplayName ($userEmail)\n")
                        append("• File: <code>${product.fileName}</code>")
                    }
                    reported = integrations.sendTelegramMessage(
                        secrets.telegramBotToken,
                        secrets.telegramAdminChatId,
                        msg
                    ).isSuccess
                }

                val record = PurchaseRecord(
                    userId = currentUserId,
                    itemType = "PRODUCT",
                    itemName = product.title,
                    tierOrCategory = product.category,
                    amount = product.price,
                    status = "PAID",
                    downloadUrl = product.downloadUrl,
                    telegramReported = reported
                )
                repository.spendBalanceAndRecordPurchase(record, product.id).fold(
                    onSuccess = {
                        _events.tryEmit("Berhasil membeli ${product.title}! Cek Data Pembelian untuk link unduh.")
                    },
                    onFailure = { _events.tryEmit(it.message ?: "Gagal membeli produk.") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun submitUserFileForApproval(
        contentResolver: ContentResolver,
        fileUri: Uri?,
        title: String,
        category: ProductCategory,
        price: Long,
        description: String,
        downloadUrl: String,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                if (title.trim().length < 2) {
                    _events.tryEmit("Judul produk minimal 2 karakter.")
                    return@launch
                }
                if (description.trim().length < 5) {
                    _events.tryEmit("Deskripsi minimal 5 karakter.")
                    return@launch
                }

                var fileName = "script-bot.zip"
                var fileSize = 0L
                var fileBytes: ByteArray? = null

                if (fileUri != null) {
                    withContext(Dispatchers.IO) {
                        contentResolver.query(fileUri, null, null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                                if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                                if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx)
                            }
                        }
                        if (fileSize <= 20_000_000L) {
                            fileBytes = contentResolver.openInputStream(fileUri)?.use { it.readBytes() }
                            if (fileSize == 0L) fileSize = fileBytes?.size?.toLong() ?: 0L
                        }
                    }
                }

                val secrets = currentSecrets()
                var sentToTelegram = false
                if (_isAdmin.value && secrets.telegramBotToken.isNotBlank() && secrets.telegramAdminChatId.isNotBlank()) {
                    val caption = buildString {
                        append("📥 <b>PENGAJUAN PRODUK USER BARU</b>\n")
                        append("• Judul: <b>$title</b>\n")
                        append("• Kategori: ${category.label}\n")
                        append("• Harga Usulan: <b>${formatRupiah(price)}</b>\n")
                        append("• Penjual: $userDisplayName ($userEmail)\n")
                        append("• File: <code>$fileName</code>\n")
                        append("• Status: <b>Menunggu Persetujuan Admin</b>")
                    }
                    val bytes = fileBytes
                    sentToTelegram = if (bytes != null && bytes.isNotEmpty()) {
                        integrations.sendTelegramDocument(
                            botToken = secrets.telegramBotToken,
                            chatId = secrets.telegramAdminChatId,
                            fileName = fileName,
                            fileBytes = bytes,
                            mimeType = "application/zip",
                            captionHtml = caption
                        ).isSuccess
                    } else {
                        integrations.sendTelegramMessage(
                            botToken = secrets.telegramBotToken,
                            chatId = secrets.telegramAdminChatId,
                            htmlMessage = caption + if (downloadUrl.isNotBlank()) "\n• Link: $downloadUrl" else ""
                        ).isSuccess
                    }
                }

                val sub = FileSubmission(
                    userId = currentUserId,
                    sellerName = userDisplayName.ifBlank { userEmail.substringBefore("@") },
                    title = title,
                    category = category.name,
                    description = description,
                    price = price,
                    fileName = fileName,
                    fileSizeBytes = fileSize,
                    downloadUrl = downloadUrl,
                    telegramSent = sentToTelegram
                )
                repository.createSubmission(sub).fold(
                    onSuccess = {
                        val suffix = if (sentToTelegram) " & dikirim ke Telegram Admin!" else " (menunggu review Admin)."
                        _events.tryEmit("File '$fileName' berhasil diajukan$suffix")
                    },
                    onFailure = { _events.tryEmit(it.message ?: "Gagal mengirim pengajuan.") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun requestTopUpKipay(amount: Long, method: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                if (amount < 1000L) {
                    _events.tryEmit("Minimal top-up adalah Rp 1.000.")
                    return@launch
                }
                val secrets = currentSecrets()
                val orderId = "KP-${System.currentTimeMillis()}"
                var paymentUrl = ""
                var refId = orderId

                if (_isAdmin.value && secrets.kipayApiKey.isNotBlank() && secrets.kipayBaseUrl.isNotBlank()) {
                    val res = integrations.createKipayDeposit(
                        baseUrl = secrets.kipayBaseUrl,
                        merchantCode = secrets.kipayMerchantCode,
                        apiKey = secrets.kipayApiKey,
                        orderId = orderId,
                        amount = amount,
                        method = method,
                        customerName = userDisplayName.ifBlank { "Member" },
                        customerEmail = userEmail
                    )
                    res.onSuccess { kipay ->
                        refId = kipay.referenceId
                        paymentUrl = kipay.paymentUrl.ifBlank { kipay.qrString }
                        if (paymentUrl.isNotBlank()) {
                            _lastKipayPaymentUrl.value = refId to paymentUrl
                        }
                    }.onFailure { err ->
                        _events.tryEmit("Kipay API catatan: ${err.message}. Tagihan dicatat sebagai PENDING.")
                    }
                }

                repository.createTopUpTransaction(
                    amount = amount,
                    method = method,
                    accountName = userDisplayName.ifBlank { userEmail },
                    paymentUrl = paymentUrl,
                    referenceId = refId
                ).fold(
                    onSuccess = {
                        if (_isAdmin.value && secrets.autoReportTelegram && secrets.telegramBotToken.isNotBlank() && secrets.telegramAdminChatId.isNotBlank()) {
                            integrations.sendTelegramMessage(
                                secrets.telegramBotToken,
                                secrets.telegramAdminChatId,
                                "💳 <b>REQUEST TOP UP KIPAY</b>\n• User: $userDisplayName\n• Nominal: <b>${formatRupiah(amount)}</b>\n• Metode: $method\n• Ref: <code>$refId</code>"
                            )
                        }
                        _events.tryEmit("Tagihan Kipay $refId (${formatRupiah(amount)}) dibuat!")
                    },
                    onFailure = { _events.tryEmit(it.message ?: "Gagal membuat tagihan Kipay.") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun requestWithdraw(amount: Long, method: String, accountTarget: String, accountName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val settings = currentSettings()
                if (amount < settings.minWithdraw) {
                    _events.tryEmit("Minimal penarikan ${formatRupiah(settings.minWithdraw)}.")
                    return@launch
                }
                if (accountTarget.isBlank() || accountName.isBlank()) {
                    _events.tryEmit("Nomor rekening/e-wallet dan atas nama wajib diisi.")
                    return@launch
                }
                repository.requestWithdraw(amount, method, accountTarget, accountName).fold(
                    onSuccess = {
                        val secrets = currentSecrets()
                        if (_isAdmin.value && secrets.telegramBotToken.isNotBlank() && secrets.telegramAdminChatId.isNotBlank()) {
                            integrations.sendTelegramMessage(
                                secrets.telegramBotToken,
                                secrets.telegramAdminChatId,
                                "🏦 <b>PERMINTAAN TARIK SALDO</b>\n• User: $userDisplayName\n• Nominal: <b>${formatRupiah(amount)}</b>\n• Tujuan: $method - <code>$accountTarget</code> ($accountName)"
                            )
                        }
                        _events.tryEmit("Permintaan tarik saldo ${formatRupiah(amount)} dikirim!")
                    },
                    onFailure = { _events.tryEmit(it.message ?: "Gagal mengajukan penarikan.") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    // --- ADMIN & AUTOMATION ACTIONS ---

    fun saveAdminSettings(publicSettings: PublicSettings, secrets: AdminIntegrationSecrets) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.updatePublicAndSecretSettings(publicSettings, secrets).fold(
                    onSuccess = { _events.tryEmit("Semua pengaturan Admin & harga berhasil disimpan!") },
                    onFailure = { _events.tryEmit(it.message ?: "Gagal menyimpan pengaturan.") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun testPterodactylConnection(domain: String, plta: String, pltc: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                integrations.testPterodactylConnection(domain, plta, pltc).fold(
                    onSuccess = { _events.tryEmit("Koneksi Pterodactyl: $it") },
                    onFailure = { _events.tryEmit("Pterodactyl Error: ${it.message}") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun testTelegramConnection(botToken: String, chatId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val me = integrations.testTelegramBot(botToken)
                me.fold(
                    onSuccess = { info ->
                        if (chatId.isNotBlank()) {
                            integrations.sendTelegramMessage(
                                botToken,
                                chatId,
                                "✅ <b>Tes Koneksi PanelKu Hub Berhasil!</b>\n$info"
                            ).fold(
                                onSuccess = { _events.tryEmit("$info • Pesan tes terkirim ke Admin!") },
                                onFailure = { _events.tryEmit("$info • Gagal kirim ke Chat ID: ${it.message}") }
                            )
                        } else {
                            _events.tryEmit(info)
                        }
                    },
                    onFailure = { _events.tryEmit("Telegram Error: ${it.message}") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun generateHtmlPreview(): String {
        val settings = currentSettings()
        val products = (productsState.value as? UiState.Success)?.data.orEmpty().filter { it.active }
        val purchaseCount = (allPurchasesAdminState.value as? UiState.Success)?.data?.size
            ?: (purchasesState.value as? UiState.Success)?.data?.size ?: 0
        return HtmlDashboardGenerator.generateStorefrontHtml(
            settings = settings,
            products = products,
            totalPurchasesCount = purchaseCount,
            telegramAdminUsername = settings.adminTelegramUsername
        )
    }

    fun generateTelegramScript(): String {
        val secrets = currentSecrets()
        return HtmlDashboardGenerator.generateTelegramBotBackendScript(
            panelDomain = secrets.panelDomain,
            adminChatId = secrets.telegramAdminChatId
        )
    }

    fun uploadDashboardHtmlToGitHub(customCommitMsg: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val secrets = currentSecrets()
                val html = generateHtmlPreview()
                integrations.uploadHtmlToGitHub(
                    token = secrets.githubToken,
                    owner = secrets.githubOwner,
                    repo = secrets.githubRepo,
                    branch = secrets.githubBranch,
                    filePath = secrets.githubFilePath,
                    htmlContent = html,
                    commitMessage = customCommitMsg
                ).fold(
                    onSuccess = { res ->
                        _lastGitHubResult.value = res
                        if (secrets.telegramBotToken.isNotBlank() && secrets.telegramAdminChatId.isNotBlank()) {
                            integrations.sendTelegramMessage(
                                secrets.telegramBotToken,
                                secrets.telegramAdminChatId,
                                "🚀 <b>HTML Dashboard Diupload ke GitHub</b>\n• Commit: <code>${res.commitSha}</code>\n• URL: ${res.htmlUrl}\n• Pages: ${res.pagesUrl}"
                            )
                        }
                        _events.tryEmit("HTML berhasil diupload ke GitHub (${res.commitSha})!")
                    },
                    onFailure = { _events.tryEmit(it.message ?: "Gagal upload ke GitHub.") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun approveSubmission(sub: FileSubmission) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.approveSubmissionAndPublish(sub, "Disetujui Admin").fold(
                    onSuccess = {
                        val secrets = currentSecrets()
                        if (secrets.telegramBotToken.isNotBlank() && secrets.telegramAdminChatId.isNotBlank()) {
                            integrations.sendTelegramMessage(
                                secrets.telegramBotToken,
                                secrets.telegramAdminChatId,
                                "✅ <b>PRODUK DISETUJUI & MASUK MARKETPLACE</b>\n• Produk: <b>${sub.title}</b>\n• Penjual: ${sub.sellerName}\n• Harga: ${formatRupiah(sub.price)}"
                            )
                        }
                        _events.tryEmit("${sub.title} disetujui dan masuk Marketplace!")
                    },
                    onFailure = { _events.tryEmit(it.message ?: "Gagal menyetujui pengajuan.") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun rejectSubmission(sub: FileSubmission, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.rejectSubmission(sub.id, reason).fold(
                    onSuccess = { _events.tryEmit("Pengajuan ${sub.title} ditolak.") },
                    onFailure = { _events.tryEmit(it.message ?: "Gagal menolak pengajuan.") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveProductAdmin(product: ProductItem) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveAdminProduct(product).fold(
                    onSuccess = { _events.tryEmit("Produk ${product.title} disimpan!") },
                    onFailure = { _events.tryEmit(it.message ?: "Gagal menyimpan produk.") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteProductAdmin(productId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.deleteProduct(productId).fold(
                    onSuccess = { _events.tryEmit("Produk dihapus.") },
                    onFailure = { _events.tryEmit(it.message ?: "Gagal menghapus produk.") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun confirmKipayDeposit(tx: WalletTransaction) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.adminConfirmTopUp(tx).fold(
                    onSuccess = { _events.tryEmit("Top Up ${formatRupiah(tx.amount)} dikonfirmasi & saldo bertambah!") },
                    onFailure = { _events.tryEmit(it.message ?: "Gagal konfirmasi deposit.") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun markWithdrawPaid(txId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.adminMarkWithdrawPaid(txId).fold(
                    onSuccess = { _events.tryEmit("Status penarikan diperbarui menjadi PAID.") },
                    onFailure = { _events.tryEmit(it.message ?: "Gagal memperbarui penarikan.") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun adminQuickAddBalance(amount: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.adminTopUpOwnOrUserBalance(currentUserId, amount).fold(
                    onSuccess = { _events.tryEmit("Saldo ditambah ${formatRupiah(amount)}.") },
                    onFailure = { _events.tryEmit(it.message ?: "Gagal menambah saldo.") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun clearKipayPaymentDialog() {
        _lastKipayPaymentUrl.value = null
    }
}
