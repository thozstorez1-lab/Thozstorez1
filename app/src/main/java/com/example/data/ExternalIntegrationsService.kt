package com.example.data

import android.util.Base64
import com.example.model.PanelTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class PterodactylCreateResult(
    val serverId: String,
    val identifier: String,
    val username: String,
    val password: String,
    val domain: String,
)

data class GitHubUploadResult(
    val htmlUrl: String,
    val pagesUrl: String,
    val commitSha: String,
)

data class KipayPaymentResult(
    val referenceId: String,
    val paymentUrl: String,
    val qrString: String,
    val status: String,
)

class ExternalIntegrationsService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    // --- 1. TELEGRAM BOT API ---

    suspend fun testTelegramBot(botToken: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            require(botToken.isNotBlank()) { "Bot Token Telegram belum diisi." }
            val req = Request.Builder()
                .url("https://api.telegram.org/bot${botToken.trim()}/getMe")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                val json = JSONObject(bodyStr)
                if (resp.isSuccessful && json.optBoolean("ok")) {
                    val bot = json.getJSONObject("result")
                    Result.success("Terhubung ke @${bot.optString("username")} (${bot.optString("first_name")})")
                } else {
                    Result.failure(Exception(json.optString("description", "Gagal terhubung ke Telegram (${resp.code})")))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendTelegramMessage(
        botToken: String,
        chatId: String,
        htmlMessage: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (botToken.isBlank() || chatId.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Bot Token atau Admin Chat ID belum dikonfigurasi."))
            }
            val payload = JSONObject().apply {
                put("chat_id", chatId.trim())
                put("text", htmlMessage)
                put("parse_mode", "HTML")
                put("disable_web_page_preview", true)
            }
            val req = Request.Builder()
                .url("https://api.telegram.org/bot${botToken.trim()}/sendMessage")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                val json = JSONObject(bodyStr)
                if (resp.isSuccessful && json.optBoolean("ok")) {
                    Result.success("Laporan terkirim ke Telegram Admin")
                } else {
                    Result.failure(Exception(json.optString("description", "Telegram error ${resp.code}")))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendTelegramDocument(
        botToken: String,
        chatId: String,
        fileName: String,
        fileBytes: ByteArray,
        mimeType: String,
        captionHtml: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (botToken.isBlank() || chatId.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Bot Token atau Admin Chat ID belum diisi di Admin Settings."))
            }
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", chatId.trim())
                .addFormDataPart("caption", captionHtml.take(1000))
                .addFormDataPart("parse_mode", "HTML")
                .addFormDataPart(
                    "document",
                    fileName,
                    fileBytes.toRequestBody(mimeType.toMediaType())
                )
                .build()

            val req = Request.Builder()
                .url("https://api.telegram.org/bot${botToken.trim()}/sendDocument")
                .post(multipart)
                .build()

            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                val json = JSONObject(bodyStr)
                if (resp.isSuccessful && json.optBoolean("ok")) {
                    Result.success("File $fileName berhasil dikirim ke Telegram Admin")
                } else {
                    Result.failure(Exception(json.optString("description", "Upload Telegram gagal (${resp.code})")))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- 2. PTERODACTYL API (DOMAIN, PLTA, PLTC) ---

    suspend fun testPterodactylConnection(
        rawDomain: String,
        pltaKey: String,
        pltcKey: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val domain = normalizeDomain(rawDomain)
            require(domain.isNotBlank() && pltaKey.isNotBlank()) { "Domain dan PLTA wajib diisi." }
            val req = Request.Builder()
                .url("$domain/api/application/nodes")
                .addHeader("Authorization", "Bearer ${pltaKey.trim()}")
                .addHeader("Accept", "application/json")
                .get()
                .build()
            val appMsg = client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("PLTA Error ${resp.code}: ${bodyStr.take(150)}"))
                }
                val count = JSONObject(bodyStr).optJSONArray("data")?.length() ?: 0
                "PLTA OK ($count node aktif)"
            }

            if (pltcKey.isNotBlank()) {
                val clientReq = Request.Builder()
                    .url("$domain/api/client/account")
                    .addHeader("Authorization", "Bearer ${pltcKey.trim()}")
                    .addHeader("Accept", "application/json")
                    .get()
                    .build()
                client.newCall(clientReq).execute().use { cResp ->
                    val cStatus = if (cResp.isSuccessful) "PLTC OK" else "PLTC HTTP ${cResp.code}"
                    Result.success("$appMsg • $cStatus")
                }
            } else {
                Result.success(appMsg)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createPterodactylPanel(
        rawDomain: String,
        pltaKey: String,
        username: String,
        email: String,
        serverName: String,
        tier: PanelTier,
        nestId: Long,
        eggId: Long,
        locationId: Long,
    ): Result<PterodactylCreateResult> = withContext(Dispatchers.IO) {
        try {
            val domain = normalizeDomain(rawDomain)
            require(domain.isNotBlank() && pltaKey.isNotBlank()) {
                "Domain & PLTA Pterodactyl belum dikonfigurasi di Admin Settings."
            }
            val cleanUser = username.trim().lowercase().replace(Regex("[^a-z0-9_]"), "")
            require(cleanUser.length >= 3) { "Username panel minimal 3 karakter alfanumerik." }
            val generatedPassword = generateStrongPassword()

            // Step 1: Create Pterodactyl User
            val userPayload = JSONObject().apply {
                put("email", email.trim())
                put("username", cleanUser)
                put("first_name", cleanUser.replaceFirstChar { it.uppercase() })
                put("last_name", "PanelKu")
                put("password", generatedPassword)
                put("root_admin", tier.rootAdmin)
            }
            val createUserReq = Request.Builder()
                .url("$domain/api/application/users")
                .addHeader("Authorization", "Bearer ${pltaKey.trim()}")
                .addHeader("Accept", "application/json")
                .addHeader("Content-Type", "application/json")
                .post(userPayload.toString().toRequestBody(jsonMedia))
                .build()

            val pteroUserId: Long = client.newCall(createUserReq).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception("Gagal membuat user Pterodactyl (${resp.code}): ${bodyStr.take(200)}")
                    )
                }
                JSONObject(bodyStr).getJSONObject("attributes").getLong("id")
            }

            // Step 2: Create Pterodactyl Server
            val serverPayload = JSONObject().apply {
                put("name", serverName.ifBlank { "${cleanUser}-${tier.code}" })
                put("user", pteroUserId)
                put("egg", eggId)
                put("docker_image", "ghcr.io/parkervcp/yolks:nodejs_20")
                put("startup", "if [[ -d .git ]] && [[ {{AUTO_UPDATE}} == \"1\" ]]; then git pull; fi; if [[ ! -z \${NODE_PACKAGES} ]]; then /usr/local/bin/npm install \${NODE_PACKAGES}; fi; if [[ ! -z \${UNNODE_PACKAGES} ]]; then /usr/local/bin/npm uninstall \${UNNODE_PACKAGES}; fi; if [ -f /home/container/package.json ]; then /usr/local/bin/npm install; fi; /usr/local/bin/node /home/container/{{BOT_JS_FILE}}")
                put("environment", JSONObject().apply {
                    put("INST", "npm")
                    put("USER_UPLOAD", "0")
                    put("AUTO_UPDATE", "0")
                    put("BOT_JS_FILE", "index.js")
                })
                put("limits", JSONObject().apply {
                    put("memory", tier.ramMb)
                    put("swap", 0)
                    put("disk", tier.diskMb)
                    put("io", 500)
                    put("cpu", tier.cpuPercent)
                })
                put("feature_limits", JSONObject().apply {
                    put("databases", if (tier.ramGb >= 5 || tier.ramGb == 0) 2 else 1)
                    put("backups", 1)
                    put("allocations", 1)
                })
                put("deploy", JSONObject().apply {
                    put("locations", org.json.JSONArray().put(locationId))
                    put("dedicated_ip", false)
                    put("port_range", org.json.JSONArray())
                })
            }

            val createServerReq = Request.Builder()
                .url("$domain/api/application/servers")
                .addHeader("Authorization", "Bearer ${pltaKey.trim()}")
                .addHeader("Accept", "application/json")
                .addHeader("Content-Type", "application/json")
                .post(serverPayload.toString().toRequestBody(jsonMedia))
                .build()

            client.newCall(createServerReq).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception("User dibuat, tapi gagal membuat server (${resp.code}): ${bodyStr.take(200)}")
                    )
                }
                val attrs = JSONObject(bodyStr).getJSONObject("attributes")
                Result.success(
                    PterodactylCreateResult(
                        serverId = attrs.optLong("id").toString(),
                        identifier = attrs.optString("identifier"),
                        username = cleanUser,
                        password = generatedPassword,
                        domain = domain
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- 3. GITHUB CONTENTS API (UPLOAD HTML) ---

    suspend fun uploadHtmlToGitHub(
        token: String,
        owner: String,
        repo: String,
        branch: String,
        filePath: String,
        htmlContent: String,
        commitMessage: String
    ): Result<GitHubUploadResult> = withContext(Dispatchers.IO) {
        try {
            require(token.isNotBlank() && owner.isNotBlank() && repo.isNotBlank()) {
                "GitHub Token, Owner, dan Repo harus diisi di Admin Settings."
            }
            val cleanPath = filePath.trimStart('/').ifBlank { "index.html" }
            val cleanBranch = branch.ifBlank { "main" }
            val apiUrl = "https://api.github.com/repos/${owner.trim()}/${repo.trim()}/contents/$cleanPath"

            // Check existing SHA so update succeeds without conflict
            val getReq = Request.Builder()
                .url("$apiUrl?ref=$cleanBranch")
                .addHeader("Authorization", "Bearer ${token.trim()}")
                .addHeader("Accept", "application/vnd.github+json")
                .get()
                .build()

            val existingSha: String? = client.newCall(getReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    JSONObject(resp.body?.string().orEmpty()).optString("sha").takeIf { it.isNotBlank() }
                } else null
            }

            val encoded = Base64.encodeToString(htmlContent.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            val putBody = JSONObject().apply {
                put("message", commitMessage.ifBlank { "Update dashboard HTML via PanelKu Hub" })
                put("content", encoded)
                put("branch", cleanBranch)
                if (existingSha != null) put("sha", existingSha)
            }

            val putReq = Request.Builder()
                .url(apiUrl)
                .addHeader("Authorization", "Bearer ${token.trim()}")
                .addHeader("Accept", "application/vnd.github+json")
                .put(putBody.toString().toRequestBody(jsonMedia))
                .build()

            client.newCall(putReq).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = runCatching { JSONObject(bodyStr).optString("message") }.getOrNull()
                    return@withContext Result.failure(
                        Exception("GitHub Upload gagal (${resp.code}): ${msg ?: bodyStr.take(150)}")
                    )
                }
                val json = JSONObject(bodyStr)
                val contentObj = json.optJSONObject("content")
                val commitObj = json.optJSONObject("commit")
                val htmlUrl = contentObj?.optString("html_url")
                    ?: "https://github.com/${owner.trim()}/${repo.trim()}/blob/$cleanBranch/$cleanPath"
                val pagesUrl = "https://${owner.trim()}.github.io/${repo.trim()}/${if (cleanPath == "index.html") "" else cleanPath}"
                Result.success(
                    GitHubUploadResult(
                        htmlUrl = htmlUrl,
                        pagesUrl = pagesUrl,
                        commitSha = commitObj?.optString("sha")?.take(7) ?: "committed"
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- 4. KIPAY PAYMENT GATEWAY API ---

    suspend fun createKipayDeposit(
        baseUrl: String,
        merchantCode: String,
        apiKey: String,
        orderId: String,
        amount: Long,
        method: String,
        customerName: String,
        customerEmail: String,
    ): Result<KipayPaymentResult> = withContext(Dispatchers.IO) {
        try {
            val cleanBase = normalizeDomain(baseUrl)
            require(cleanBase.isNotBlank() && apiKey.isNotBlank()) {
                "Kipay Base URL dan API Key harus dikonfigurasi di Admin Settings."
            }
            val payload = JSONObject().apply {
                put("merchant_code", merchantCode.trim())
                put("order_id", orderId)
                put("amount", amount)
                put("payment_method", method)
                put("customer_name", customerName)
                put("customer_email", customerEmail)
            }
            val req = Request.Builder()
                .url("$cleanBase/api/v1/transaction/create")
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .addHeader("X-Api-Key", apiKey.trim())
                .addHeader("Accept", "application/json")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()

            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception("Kipay API (${resp.code}): ${bodyStr.take(150)}")
                    )
                }
                val json = JSONObject(bodyStr)
                val data = json.optJSONObject("data") ?: json
                Result.success(
                    KipayPaymentResult(
                        referenceId = data.optString("reference", data.optString("reference_id", orderId)),
                        paymentUrl = data.optString("checkout_url", data.optString("payment_url", "")),
                        qrString = data.optString("qr_string", data.optString("qr_url", "")),
                        status = data.optString("status", "PENDING").uppercase()
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun checkKipayStatus(
        baseUrl: String,
        merchantCode: String,
        apiKey: String,
        referenceId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanBase = normalizeDomain(baseUrl)
            require(cleanBase.isNotBlank() && apiKey.isNotBlank()) {
                "Kipay Base URL dan API Key belum diisi."
            }
            val req = Request.Builder()
                .url("$cleanBase/api/v1/transaction/status?merchant_code=${merchantCode.trim()}&reference=$referenceId")
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .addHeader("X-Api-Key", apiKey.trim())
                .addHeader("Accept", "application/json")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("Kipay Status (${resp.code}): ${bodyStr.take(150)}"))
                }
                val json = JSONObject(bodyStr)
                val data = json.optJSONObject("data") ?: json
                Result.success(data.optString("status", "PENDING").uppercase())
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun normalizeDomain(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    private fun generateStrongPassword(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789!@#"
        val rnd = SecureRandom()
        return (1..12).map { chars[rnd.nextInt(chars.length)] }.joinToString("")
    }
}
