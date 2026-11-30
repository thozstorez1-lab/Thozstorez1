package com.example.ui.screens

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.FileSubmission
import com.example.model.ProductCategory
import com.example.model.ProductItem
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.formatRupiah
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge

@Composable
fun MarketplaceScreen(
    userProfile: UserProfile,
    productsState: UiState<List<ProductItem>>,
    submissionsState: UiState<List<FileSubmission>>,
    isBusy: Boolean,
    onBuyProduct: (ProductItem) -> Unit,
    onSubmitFile: (ContentResolver, Uri?, String, ProductCategory, Long, String, String) -> Unit,
) {
    val context = LocalContext.current
    var subTab by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf<ProductCategory?>(null) }
    var productToBuy by remember { mutableStateOf<ProductItem?>(null) }

    // Upload form state
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedFileLabel by remember { mutableStateOf("Belum ada file dipilih (.zip / .js / .html)") }
    var uploadTitle by remember { mutableStateOf("") }
    var uploadCategory by remember { mutableStateOf(ProductCategory.BOT_WA) }
    var uploadPrice by remember { mutableStateOf("15000") }
    var uploadDesc by remember { mutableStateOf("") }
    var uploadUrl by remember { mutableStateOf("") }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            var name = "file-terpilih.zip"
            var sizeKb = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nIdx >= 0) name = c.getString(nIdx) ?: name
                    if (sIdx >= 0) sizeKb = c.getLong(sIdx) / 1024L
                }
            }
            pickedFileLabel = "$name (${sizeKb} KB)"
        }
    }

    val allProducts = (productsState as? UiState.Success)?.data.orEmpty().filter { it.active }
    val filteredProducts = if (selectedCategory == null) allProducts
    else allProducts.filter { it.category == selectedCategory?.name }

    val mySubmissions = (submissionsState as? UiState.Success)?.data.orEmpty()
        .filter { it.userId == userProfile.userId }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionHeader(
                    title = "Produk Bot & Jual File",
                    subtitle = "Beli ZIP Bot WA/Telegram atau ajukan file Anda ke Admin Telegram"
                )
            }

            item {
                TabRow(
                    selectedTabIndex = subTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.clip(MaterialTheme.shapes.medium)
                ) {
                    Tab(
                        selected = subTab == 0,
                        onClick = { subTab = 0 },
                        text = { Text("Katalog Produk (${allProducts.size})") }
                    )
                    Tab(
                        selected = subTab == 1,
                        onClick = { subTab = 1 },
                        text = { Text("Jual File (${mySubmissions.size})") }
                    )
                }
            }

            if (subTab == 0) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("Semua") }
                        )
                        ProductCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                }

                if (filteredProducts.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.SmartToy,
                            title = "Belum ada produk aktif",
                            message = "Admin dapat menambahkan ZIP Bot WA/Telegram di tab Admin, atau user dapat mengajukan file di tab Jual File."
                        )
                    }
                } else {
                    items(filteredProducts, key = { it.id }) { prod ->
                        ProductMarketplaceCard(
                            product = prod,
                            onBuyClick = { productToBuy = prod }
                        )
                    }
                }
            } else {
                // Jual File Form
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
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                    MaterialTheme.shapes.large
                                )
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.CloudUpload,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Ajukan Jual File ZIP / Script", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                "File & detail produk akan dikirim ke ID Telegram Admin untuk ditinjau. Setelah disetujui Admin, produk otomatis masuk ke Marketplace.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedButton(
                                onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier.fillMaxWidth().testTag("pick_zip_file_button")
                            ) {
                                Icon(Icons.Default.AttachFile, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(pickedFileLabel, maxLines = 1)
                            }

                            OutlinedTextField(
                                value = uploadTitle,
                                onValueChange = { uploadTitle = it },
                                label = { Text("Nama Produk (misal: Bot WA Auto Order)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("sell_title_input")
                            )

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ProductCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = uploadCategory == cat,
                                        onClick = { uploadCategory = cat },
                                        label = { Text(cat.label) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = uploadPrice,
                                onValueChange = { uploadPrice = it.filter(Char::isDigit) },
                                label = { Text("Harga Jual (Rp)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("sell_price_input")
                            )

                            OutlinedTextField(
                                value = uploadDesc,
                                onValueChange = { uploadDesc = it },
                                label = { Text("Deskripsi Fitur Script / Bot") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth().testTag("sell_desc_input")
                            )

                            OutlinedTextField(
                                value = uploadUrl,
                                onValueChange = { uploadUrl = it },
                                label = { Text("Link File Cadangan / GitHub / Drive (Opsional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = {
                                    onSubmitFile(
                                        context.contentResolver,
                                        pickedUri,
                                        uploadTitle,
                                        uploadCategory,
                                        uploadPrice.toLongOrNull() ?: 0L,
                                        uploadDesc,
                                        uploadUrl
                                    )
                                    uploadTitle = ""
                                    uploadDesc = ""
                                    uploadUrl = ""
                                    pickedUri = null
                                    pickedFileLabel = "Belum ada file dipilih (.zip / .js / .html)"
                                },
                                enabled = !isBusy && uploadTitle.isNotBlank() && uploadDesc.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("submit_sell_file_button")
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Kirim ke Telegram Admin")
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Status Pengajuan Anda",
                        subtitle = "Menunggu persetujuan Admin sebelum tampil di katalog"
                    )
                }

                if (mySubmissions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.FolderZip,
                            title = "Belum ada file diajukan",
                            message = "Unggah file ZIP Bot WhatsApp, Bot Telegram, atau script HTML Anda di atas."
                        )
                    }
                } else {
                    items(mySubmissions, key = { it.id }) { sub ->
                        SubmissionStatusCard(sub)
                    }
                }
            }
        }
    }

    if (productToBuy != null) {
        val p = productToBuy!!
        val enough = userProfile.balance >= p.price
        AlertDialog(
            onDismissRequest = { productToBuy = null },
            title = { Text("Konfirmasi Pembelian") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(p.title, style = MaterialTheme.typography.titleMedium)
                    Text("File: ${p.fileName}", style = MaterialTheme.typography.labelMedium)
                    Text("Harga: ${formatRupiah(p.price)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text("Saldo Anda: ${formatRupiah(userProfile.balance)}", style = MaterialTheme.typography.bodySmall)
                    if (!enough) {
                        Text(
                            "Saldo Anda tidak mencukupi. Silakan Top Up via Kipay terlebih dahulu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        productToBuy = null
                        onBuyProduct(p)
                    },
                    enabled = enough && !isBusy
                ) {
                    Text("Beli & Bayar")
                }
            },
            dismissButton = {
                TextButton(onClick = { productToBuy = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun ProductMarketplaceCard(
    product: ProductItem,
    onBuyClick: () -> Unit
) {
    val category = ProductCategory.fromRaw(product.category)
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.large)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(category.label, MaterialTheme.colorScheme.primary)
                Text(
                    text = "Terjual ${product.soldCount}x",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(product.title, style = MaterialTheme.typography.titleMedium)
            Text(
                product.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = formatRupiah(product.price),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${product.fileName} • Oleh ${product.sellerName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onBuyClick,
                    modifier = Modifier.testTag("buy_product_${product.id}")
                ) {
                    Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Beli")
                }
            }
        }
    }
}

@Composable
private fun SubmissionStatusCard(sub: FileSubmission) {
    val color = when (sub.status) {
        "APPROVED" -> MaterialTheme.colorScheme.secondary
        "REJECTED" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.tertiary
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
                Text(sub.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                StatusBadge(sub.status, color)
            }
            Text(
                "${sub.fileName} • ${formatRupiah(sub.price)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            if (sub.telegramSent) {
                Text(
                    "Terkirim ke Telegram Admin",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            if (sub.adminNote.isNotBlank()) {
                Text(
                    "Catatan Admin: ${sub.adminNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
