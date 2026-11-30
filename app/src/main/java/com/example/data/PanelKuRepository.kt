package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AdminIntegrationSecrets
import com.example.model.FileSubmission
import com.example.model.ProductItem
import com.example.model.PublicSettings
import com.example.model.PurchaseRecord
import com.example.model.UserProfile
import com.example.model.WalletTransaction
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class PanelKuRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    private fun unwrapAndLogError(error: Throwable, uid: String, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    suspend fun ensureUserProfile(uid: String, displayName: String, email: String): Result<Unit> {
        val docPath = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Mismatch UID" }
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { email.substringBefore("@").ifBlank { "Pengguna" } }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email.take(120),
                    "balance" to 0L,
                    "totalSpent" to 0L,
                    "totalEarned" to 0L,
                    "telegramUsername" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun checkIsAdminDoc(uid: String): Boolean {
        return try {
            val snap = db.collection("admins").document(uid).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun ensureDefaultAdminData(): Result<Unit> {
        return try {
            val publicRef = db.collection("app_settings").document("public_config")
            if (!publicRef.get().await().exists()) {
                val defaults = PublicSettings()
                publicRef.set(publicSettingsToMap(defaults)).await()
            }
            val secretRef = db.collection("admin_secrets").document("integrations")
            if (!secretRef.get().await().exists()) {
                val defaults = AdminIntegrationSecrets()
                secretRef.set(adminSecretsToMap(defaults)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "app_settings/public_config")
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: UserProfile(id = uid, userId = uid)
                }
                .catch { error ->
                    unwrapAndLogError(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observePublicSettings(uid: String): Flow<PublicSettings> = flow {
        val path = "app_settings/public_config"
        emitAll(
            db.collection("app_settings").document("public_config")
                .snapshots()
                .map { snap ->
                    snap.toObject(PublicSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: PublicSettings()
                }
                .catch { error ->
                    unwrapAndLogError(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeAdminSecrets(uid: String): Flow<AdminIntegrationSecrets> = flow {
        val path = "admin_secrets/integrations"
        emitAll(
            db.collection("admin_secrets").document("integrations")
                .snapshots()
                .map { snap ->
                    snap.toObject(AdminIntegrationSecrets::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AdminIntegrationSecrets()
                }
                .catch { error ->
                    unwrapAndLogError(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeActiveProducts(uid: String): Flow<List<ProductItem>> = flow {
        val path = "products"
        emitAll(
            db.collection("products")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProductItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    unwrapAndLogError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAllProductsAdmin(uid: String): Flow<List<ProductItem>> = flow {
        val path = "products"
        emitAll(
            db.collection("products")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProductItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    unwrapAndLogError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeUserPurchases(uid: String): Flow<List<PurchaseRecord>> = flow {
        val path = "purchases"
        emitAll(
            db.collection("purchases")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PurchaseRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    unwrapAndLogError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAllPurchasesAdmin(uid: String): Flow<List<PurchaseRecord>> = flow {
        val path = "purchases"
        emitAll(
            db.collection("purchases")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PurchaseRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    unwrapAndLogError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeUserSubmissions(uid: String): Flow<List<FileSubmission>> = flow {
        val path = "submissions"
        emitAll(
            db.collection("submissions")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FileSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    unwrapAndLogError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAllSubmissionsAdmin(uid: String): Flow<List<FileSubmission>> = flow {
        val path = "submissions"
        emitAll(
            db.collection("submissions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FileSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    unwrapAndLogError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeUserTransactions(uid: String): Flow<List<WalletTransaction>> = flow {
        val path = "transactions"
        emitAll(
            db.collection("transactions")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    unwrapAndLogError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAllTransactionsAdmin(uid: String): Flow<List<WalletTransaction>> = flow {
        val path = "transactions"
        emitAll(
            db.collection("transactions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    unwrapAndLogError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    // --- MUTATIONS ---

    suspend fun updatePublicAndSecretSettings(
        publicSettings: PublicSettings,
        secrets: AdminIntegrationSecrets
    ): Result<Unit> {
        return try {
            requireUserId()
            val batch = db.batch()
            val publicRef = db.collection("app_settings").document("public_config")
            val secretRef = db.collection("admin_secrets").document("integrations")
            batch.set(publicRef, publicSettingsToMap(publicSettings))
            batch.set(secretRef, adminSecretsToMap(secrets))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "app_settings/public_config")
            Result.failure(e)
        }
    }

    suspend fun spendBalanceAndRecordPurchase(
        purchase: PurchaseRecord,
        productIdToIncrement: String? = null
    ): Result<String> {
        val uid = requireUserId()
        val purchaseRef = db.collection("purchases").document()
        return try {
            db.runTransaction { tx ->
                val userRef = db.collection("users").document(uid)
                val userSnap = tx.get(userRef)
                val currentBalance = userSnap.getLong("balance") ?: 0L
                val currentSpent = userSnap.getLong("totalSpent") ?: 0L
                require(currentBalance >= purchase.amount) {
                    "Saldo Anda tidak mencukupi. Butuh ${purchase.amount}, saldo saat ini $currentBalance."
                }
                var currentSold = 0L
                val prodRef = productIdToIncrement?.let { db.collection("products").document(it) }
                if (prodRef != null) {
                    val prodSnap = tx.get(prodRef)
                    currentSold = prodSnap.getLong("soldCount") ?: 0L
                }

                if (purchase.amount > 0L) {
                    tx.update(
                        userRef,
                        mapOf(
                            "balance" to (currentBalance - purchase.amount),
                            "totalSpent" to (currentSpent + purchase.amount),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val payload = mapOf(
                    "userId" to uid,
                    "itemType" to purchase.itemType,
                    "itemName" to purchase.itemName.take(120),
                    "tierOrCategory" to purchase.tierOrCategory.take(64),
                    "amount" to purchase.amount,
                    "status" to purchase.status,
                    "panelDomain" to purchase.panelDomain.take(200),
                    "panelUsername" to purchase.panelUsername.take(80),
                    "panelPassword" to purchase.panelPassword.take(80),
                    "serverId" to purchase.serverId.take(64),
                    "downloadUrl" to purchase.downloadUrl.take(500),
                    "telegramReported" to purchase.telegramReported,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                tx.set(purchaseRef, payload)

                if (prodRef != null) {
                    tx.update(
                        prodRef,
                        mapOf(
                            "soldCount" to (currentSold + 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(purchaseRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, purchaseRef.path)
            Result.failure(e)
        }
    }

    suspend fun createSubmission(submission: FileSubmission): Result<String> {
        val docRef = db.collection("submissions").document()
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "userId" to uid,
                "sellerName" to submission.sellerName.trim().ifBlank { "Seller" }.take(80),
                "title" to submission.title.trim().take(100),
                "category" to submission.category,
                "description" to submission.description.trim().take(600),
                "price" to submission.price.coerceAtLeast(0L),
                "fileName" to submission.fileName.trim().take(150),
                "fileSizeBytes" to submission.fileSizeBytes.coerceAtLeast(0L),
                "downloadUrl" to submission.downloadUrl.trim().take(500),
                "telegramSent" to submission.telegramSent,
                "status" to "PENDING",
                "adminNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun approveSubmissionAndPublish(submission: FileSubmission, adminNote: String): Result<Unit> {
        return try {
            requireUserId()
            val batch = db.batch()
            val subRef = db.collection("submissions").document(submission.id)
            batch.update(
                subRef,
                mapOf(
                    "status" to "APPROVED",
                    "adminNote" to adminNote.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val prodRef = db.collection("products").document()
            batch.set(
                prodRef,
                mapOf(
                    "sellerId" to submission.userId,
                    "sellerName" to submission.sellerName.take(80),
                    "title" to submission.title.take(100),
                    "category" to submission.category,
                    "description" to submission.description.take(600),
                    "price" to submission.price,
                    "fileName" to submission.fileName.take(150),
                    "downloadUrl" to submission.downloadUrl.take(500),
                    "active" to true,
                    "soldCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "submissions/${submission.id}")
            Result.failure(e)
        }
    }

    suspend fun rejectSubmission(submissionId: String, adminNote: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("submissions").document(submissionId)
                .update(
                    mapOf(
                        "status" to "REJECTED",
                        "adminNote" to adminNote.ifBlank { "Ditolak oleh admin" }.take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "submissions/$submissionId")
            Result.failure(e)
        }
    }

    suspend fun saveAdminProduct(product: ProductItem): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (product.id.isBlank()) {
                val docRef = db.collection("products").document()
                docRef.set(
                    mapOf(
                        "sellerId" to uid,
                        "sellerName" to product.sellerName.ifBlank { "Admin Official" }.take(80),
                        "title" to product.title.trim().take(100),
                        "category" to product.category,
                        "description" to product.description.trim().take(600),
                        "price" to product.price.coerceAtLeast(0L),
                        "fileName" to product.fileName.trim().ifBlank { "bot-package.zip" }.take(150),
                        "downloadUrl" to product.downloadUrl.trim().take(500),
                        "active" to product.active,
                        "soldCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                db.collection("products").document(product.id)
                    .update(
                        mapOf(
                            "title" to product.title.trim().take(100),
                            "category" to product.category,
                            "description" to product.description.trim().take(600),
                            "price" to product.price.coerceAtLeast(0L),
                            "fileName" to product.fileName.trim().take(150),
                            "downloadUrl" to product.downloadUrl.trim().take(500),
                            "active" to product.active,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "products/${product.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "products/$productId")
            Result.failure(e)
        }
    }

    suspend fun createTopUpTransaction(
        amount: Long,
        method: String,
        accountName: String,
        paymentUrl: String,
        referenceId: String
    ): Result<String> {
        val docRef = db.collection("transactions").document()
        return try {
            val uid = requireUserId()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "txType" to "TOPUP_KIPAY",
                    "amount" to amount,
                    "method" to method.take(40),
                    "accountTarget" to "KIPAY",
                    "accountName" to accountName.take(100),
                    "paymentUrl" to paymentUrl.take(500),
                    "referenceId" to referenceId.take(100),
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun requestWithdraw(
        amount: Long,
        method: String,
        accountTarget: String,
        accountName: String
    ): Result<String> {
        val uid = requireUserId()
        val txRef = db.collection("transactions").document()
        return try {
            db.runTransaction { tx ->
                val userRef = db.collection("users").document(uid)
                val userSnap = tx.get(userRef)
                val currentBalance = userSnap.getLong("balance") ?: 0L
                val currentSpent = userSnap.getLong("totalSpent") ?: 0L
                require(currentBalance >= amount) { "Saldo tidak mencukupi untuk penarikan." }

                tx.update(
                    userRef,
                    mapOf(
                        "balance" to (currentBalance - amount),
                        "totalSpent" to currentSpent,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "txType" to "WITHDRAW",
                        "amount" to amount,
                        "method" to method.take(40),
                        "accountTarget" to accountTarget.trim().take(100),
                        "accountName" to accountName.trim().take(100),
                        "paymentUrl" to "",
                        "referenceId" to "WD-${System.currentTimeMillis()}",
                        "status" to "PENDING",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(txRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, txRef.path)
            Result.failure(e)
        }
    }

    suspend fun adminConfirmTopUp(txItem: WalletTransaction): Result<Unit> {
        return try {
            requireUserId()
            db.runTransaction { tx ->
                val txRef = db.collection("transactions").document(txItem.id)
                val txSnap = tx.get(txRef)
                val currentStatus = txSnap.getString("status") ?: "PENDING"
                require(currentStatus == "PENDING") { "Transaksi sudah diproses ($currentStatus)." }

                val userRef = db.collection("users").document(txItem.userId)
                val userSnap = tx.get(userRef)
                val currentBalance = userSnap.getLong("balance") ?: 0L

                tx.update(
                    txRef,
                    mapOf(
                        "status" to "PAID",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    userRef,
                    mapOf(
                        "balance" to (currentBalance + txItem.amount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "transactions/${txItem.id}")
            Result.failure(e)
        }
    }

    suspend fun adminMarkWithdrawPaid(txId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("transactions").document(txId)
                .update(
                    mapOf(
                        "status" to "PAID",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "transactions/$txId")
            Result.failure(e)
        }
    }

    suspend fun adminTopUpOwnOrUserBalance(targetUid: String, addAmount: Long): Result<Unit> {
        return try {
            requireUserId()
            require(addAmount > 0L) { "Nominal harus > 0" }
            db.runTransaction { tx ->
                val userRef = db.collection("users").document(targetUid)
                val snap = tx.get(userRef)
                val current = snap.getLong("balance") ?: 0L
                tx.update(
                    userRef,
                    mapOf(
                        "balance" to (current + addAmount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
            Result.failure(e)
        }
    }

    private fun publicSettingsToMap(s: PublicSettings): Map<String, Any> = mapOf(
        "storeName" to s.storeName.ifBlank { "PanelKu Hub" }.take(60),
        "panelDomain" to s.panelDomain.take(200),
        "adminTelegramUsername" to s.adminTelegramUsername.take(64),
        "minWithdraw" to s.minWithdraw.coerceAtLeast(0L),
        "price1gb" to s.price1gb.coerceAtLeast(0L),
        "price2gb" to s.price2gb.coerceAtLeast(0L),
        "price3gb" to s.price3gb.coerceAtLeast(0L),
        "price4gb" to s.price4gb.coerceAtLeast(0L),
        "price5gb" to s.price5gb.coerceAtLeast(0L),
        "price6gb" to s.price6gb.coerceAtLeast(0L),
        "price7gb" to s.price7gb.coerceAtLeast(0L),
        "price8gb" to s.price8gb.coerceAtLeast(0L),
        "price9gb" to s.price9gb.coerceAtLeast(0L),
        "price10gb" to s.price10gb.coerceAtLeast(0L),
        "priceUnli" to s.priceUnli.coerceAtLeast(0L),
        "priceAdp" to s.priceAdp.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun adminSecretsToMap(s: AdminIntegrationSecrets): Map<String, Any> = mapOf(
        "panelDomain" to s.panelDomain.take(200),
        "pltaKey" to s.pltaKey.take(250),
        "pltcKey" to s.pltcKey.take(250),
        "nestId" to s.nestId.coerceAtLeast(0L),
        "eggId" to s.eggId.coerceAtLeast(0L),
        "locationId" to s.locationId.coerceAtLeast(0L),
        "telegramBotToken" to s.telegramBotToken.take(200),
        "telegramAdminChatId" to s.telegramAdminChatId.take(64),
        "autoReportTelegram" to s.autoReportTelegram,
        "kipayBaseUrl" to s.kipayBaseUrl.take(200),
        "kipayMerchantCode" to s.kipayMerchantCode.take(120),
        "kipayApiKey" to s.kipayApiKey.take(250),
        "githubToken" to s.githubToken.take(250),
        "githubOwner" to s.githubOwner.take(100),
        "githubRepo" to s.githubRepo.take(100),
        "githubBranch" to s.githubBranch.ifBlank { "main" }.take(64),
        "githubFilePath" to s.githubFilePath.ifBlank { "index.html" }.take(150),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}
