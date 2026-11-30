package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ProductCategory(val label: String) {
    BOT_WA("Bot WhatsApp"),
    BOT_TELEGRAM("Bot Telegram"),
    SCRIPT_HTML("Script & HTML"),
    LAINNYA("Lainnya");

    companion object {
        fun fromRaw(raw: String?): ProductCategory =
            entries.firstOrNull { it.name == raw } ?: LAINNYA
    }
}

enum class PanelTier(
    val code: String,
    val label: String,
    val ramGb: Int,
    val ramMb: Int,
    val diskMb: Int,
    val cpuPercent: Int,
    val rootAdmin: Boolean = false
) {
    GB_1("1gb", "1 GB", 1, 1024, 2048, 50),
    GB_2("2gb", "2 GB", 2, 2048, 4096, 75),
    GB_3("3gb", "3 GB", 3, 3072, 6144, 100),
    GB_4("4gb", "4 GB", 4, 4096, 8192, 125),
    GB_5("5gb", "5 GB", 5, 5120, 10240, 150),
    GB_6("6gb", "6 GB", 6, 6144, 12288, 175),
    GB_7("7gb", "7 GB", 7, 7168, 14336, 200),
    GB_8("8gb", "8 GB", 8, 8192, 16384, 225),
    GB_9("9gb", "9 GB", 9, 9216, 18432, 250),
    GB_10("10gb", "10 GB", 10, 10240, 20480, 300),
    UNLI("unli", "UNLI", 0, 0, 0, 0),
    ADP("adp", "ADP (Admin)", 0, 0, 0, 0, rootAdmin = true);

    companion object {
        fun fromCode(code: String): PanelTier =
            entries.firstOrNull { it.code == code } ?: GB_1
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val balance: Long = 0L,
    val totalSpent: Long = 0L,
    val totalEarned: Long = 0L,
    val telegramUsername: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PublicSettings(
    @DocumentId val id: String = "",
    val storeName: String = "PanelKu Hub",
    val panelDomain: String = "",
    val adminTelegramUsername: String = "@admin",
    val minWithdraw: Long = 10000L,
    val price1gb: Long = 2000L,
    val price2gb: Long = 4000L,
    val price3gb: Long = 6000L,
    val price4gb: Long = 8000L,
    val price5gb: Long = 10000L,
    val price6gb: Long = 12000L,
    val price7gb: Long = 14000L,
    val price8gb: Long = 16000L,
    val price9gb: Long = 18000L,
    val price10gb: Long = 20000L,
    val priceUnli: Long = 25000L,
    val priceAdp: Long = 35000L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun priceForTier(tier: PanelTier): Long = when (tier) {
        PanelTier.GB_1 -> price1gb
        PanelTier.GB_2 -> price2gb
        PanelTier.GB_3 -> price3gb
        PanelTier.GB_4 -> price4gb
        PanelTier.GB_5 -> price5gb
        PanelTier.GB_6 -> price6gb
        PanelTier.GB_7 -> price7gb
        PanelTier.GB_8 -> price8gb
        PanelTier.GB_9 -> price9gb
        PanelTier.GB_10 -> price10gb
        PanelTier.UNLI -> priceUnli
        PanelTier.ADP -> priceAdp
    }
}

@Keep
@IgnoreExtraProperties
data class AdminIntegrationSecrets(
    @DocumentId val id: String = "",
    val panelDomain: String = "",
    val pltaKey: String = "",
    val pltcKey: String = "",
    val nestId: Long = 1L,
    val eggId: Long = 15L,
    val locationId: Long = 1L,
    val telegramBotToken: String = "",
    val telegramAdminChatId: String = "",
    val autoReportTelegram: Boolean = true,
    val kipayBaseUrl: String = "https://api.kipay.id",
    val kipayMerchantCode: String = "",
    val kipayApiKey: String = "",
    val githubToken: String = "",
    val githubOwner: String = "",
    val githubRepo: String = "",
    val githubBranch: String = "main",
    val githubFilePath: String = "index.html",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ProductItem(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val title: String = "",
    val category: String = ProductCategory.BOT_WA.name,
    val description: String = "",
    val price: Long = 0L,
    val fileName: String = "",
    val downloadUrl: String = "",
    val active: Boolean = true,
    val soldCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FileSubmission(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sellerName: String = "",
    val title: String = "",
    val category: String = ProductCategory.BOT_WA.name,
    val description: String = "",
    val price: Long = 0L,
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val downloadUrl: String = "",
    val telegramSent: Boolean = false,
    val status: String = "PENDING",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PurchaseRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemType: String = "PANEL",
    val itemName: String = "",
    val tierOrCategory: String = "",
    val amount: Long = 0L,
    val status: String = "ACTIVE",
    val panelDomain: String = "",
    val panelUsername: String = "",
    val panelPassword: String = "",
    val serverId: String = "",
    val downloadUrl: String = "",
    val telegramReported: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val txType: String = "TOPUP_KIPAY",
    val amount: Long = 0L,
    val method: String = "QRIS_KIPAY",
    val accountTarget: String = "",
    val accountName: String = "",
    val paymentUrl: String = "",
    val referenceId: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class AutomationIdea(
    val title: String,
    val tag: String,
    val summary: String,
    val steps: List<String>,
)

fun formatRupiah(amount: Long): String {
    val locale = Locale("in", "ID")
    val formatter = NumberFormat.getNumberInstance(locale)
    return "Rp ${formatter.format(amount)}"
}
