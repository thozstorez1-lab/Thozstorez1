package com.example.data

import com.example.model.PanelTier
import com.example.model.ProductCategory
import com.example.model.ProductItem
import com.example.model.PublicSettings
import com.example.model.formatRupiah

object HtmlDashboardGenerator {

    fun generateStorefrontHtml(
        settings: PublicSettings,
        products: List<ProductItem>,
        totalPurchasesCount: Int,
        telegramAdminUsername: String
    ): String {
        val tierRows = PanelTier.entries.joinToString("\n") { tier ->
            val specs = if (tier.ramGb == 0) {
                if (tier.rootAdmin) "Full Root Admin Panel • Unlimited RAM/CPU" else "Unlimited RAM • Unlimited Disk • Unlimited CPU"
            } else {
                "${tier.ramGb} GB RAM • ${tier.diskMb / 1024} GB Disk • ${tier.cpuPercent}% CPU"
            }
            """
            <div class="card">
              <div class="badge">${escapeHtml(tier.label)}</div>
              <h3>Panel Pterodactyl ${escapeHtml(tier.label)}</h3>
              <p class="specs">$specs</p>
              <div class="price">${escapeHtml(formatRupiah(settings.priceForTier(tier)))}</div>
            </div>
            """.trimIndent()
        }

        val productCards = if (products.isEmpty()) {
            """<p class="muted">Belum ada produk ZIP aktif saat ini.</p>"""
        } else {
            products.joinToString("\n") { prod ->
                val catLabel = ProductCategory.fromRaw(prod.category).label
                """
                <div class="card">
                  <div class="badge emerald">${escapeHtml(catLabel)}</div>
                  <h3>${escapeHtml(prod.title)}</h3>
                  <p class="specs">${escapeHtml(prod.description)}</p>
                  <p class="meta">File: <code>${escapeHtml(prod.fileName)}</code> • Terjual ${prod.soldCount}x</p>
                  <div class="price">${escapeHtml(formatRupiah(prod.price))}</div>
                </div>
                """.trimIndent()
            }
        }

        val cleanTele = telegramAdminUsername.trimStart('@').ifBlank { "admin" }

        return """
<!DOCTYPE html>
<html lang="id">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>${escapeHtml(settings.storeName)} — Cloud Panel & Bot Marketplace</title>
  <style>
    :root { --bg: #070d18; --card: #0e1726; --border: #243550; --cyan: #00e5ff; --emerald: #10b981; --text: #f1f5f9; --muted: #94a3b8; }
    * { box-sizing: border-box; margin: 0; padding: 0; }
    body { font-family: 'Segoe UI', system-ui, sans-serif; background: var(--bg); color: var(--text); line-height: 1.6; padding: 24px; }
    .container { max-width: 1100px; margin: 0 auto; }
    header { background: linear-gradient(135deg, #0d1b2a, #092738); border: 1px solid var(--border); border-radius: 20px; padding: 32px; margin-bottom: 28px; }
    h1 { font-size: 2rem; color: var(--cyan); margin-bottom: 8px; }
    .subtitle { color: var(--muted); margin-bottom: 18px; }
    .stats { display: flex; gap: 16px; flex-wrap: wrap; }
    .pill { background: rgba(0,229,255,0.1); border: 1px solid rgba(0,229,255,0.3); padding: 6px 14px; border-radius: 999px; font-size: 0.9rem; color: var(--cyan); }
    h2 { font-size: 1.35rem; margin: 28px 0 14px; color: #fff; }
    .grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(230px, 1fr)); gap: 16px; }
    .card { background: var(--card); border: 1px solid var(--border); border-radius: 16px; padding: 18px; display: flex; flex-direction: column; gap: 8px; }
    .badge { display: inline-block; width: fit-content; font-size: 0.75rem; font-weight: 700; padding: 3px 10px; border-radius: 8px; background: rgba(0,229,255,0.15); color: var(--cyan); }
    .badge.emerald { background: rgba(16,185,129,0.15); color: var(--emerald); }
    .specs, .meta { font-size: 0.85rem; color: var(--muted); }
    .price { margin-top: auto; font-size: 1.15rem; font-weight: 700; color: var(--emerald); }
    .cta { display: inline-block; margin-top: 16px; background: var(--cyan); color: #070d18; padding: 10px 20px; border-radius: 12px; font-weight: 700; text-decoration: none; }
    footer { margin-top: 40px; text-align: center; color: var(--muted); font-size: 0.85rem; }
  </style>
</head>
<body>
  <div class="container">
    <header>
      <h1>${escapeHtml(settings.storeName)}</h1>
      <p class="subtitle">Pterodactyl Panel 1GB–10GB, Unlimited, Admin Panel & Marketplace Bot WA/Telegram • Pembayaran Kipay QRIS</p>
      <div class="stats">
        <span class="pill">Total Transaksi: $totalPurchasesCount+</span>
        <span class="pill">Gateway: Kipay QRIS</span>
        <span class="pill">Laporan Real-Time: Telegram Bot</span>
      </div>
      <a class="cta" href="https://t.me/$cleanTele" target="_blank">Hubungi Admin Telegram (@${escapeHtml(cleanTele)})</a>
    </header>

    <h2>Daftar Harga Panel Pterodactyl</h2>
    <div class="grid">
      $tierRows
    </div>

    <h2>Produk Bot WA, Telegram & Script ZIP</h2>
    <div class="grid">
      $productCards
    </div>

    <footer>Dihasilkan otomatis oleh ${escapeHtml(settings.storeName)} &bull; Synced to GitHub</footer>
  </div>
</body>
</html>
        """.trimIndent()
    }

    fun generateTelegramBotBackendScript(
        panelDomain: String,
        adminChatId: String
    ): String {
        val cleanDomain = panelDomain.ifBlank { "https://panel.domainanda.com" }
        val cleanChat = adminChatId.ifBlank { "YOUR_ADMIN_CHAT_ID" }
        return """
// server-telegram-bot.js — Backend Node.js Penghubung Telegram Laporan & Approval
// Install: npm install node-telegram-bot-api axios express
const TelegramBot = require('node-telegram-bot-api');
const express = require('express');
const axios = require('axios');

const BOT_TOKEN = process.env.TELEGRAM_BOT_TOKEN || 'MASUKKAN_TOKEN_BOT';
const ADMIN_CHAT_ID = process.env.ADMIN_CHAT_ID || '$cleanChat';
const PANEL_DOMAIN = '$cleanDomain';
const PORT = process.env.PORT || 3000;

const bot = new TelegramBot(BOT_TOKEN, { polling: true });
const app = express();
app.use(express.json());

bot.onText(/\/start/, (msg) => {
  bot.sendMessage(msg.chat.id, '🤖 Server Bot Laporan Panel & Marketplace Aktif!\nChat ID Anda: ' + msg.chat.id);
});

// Webhook endpoint untuk menerima laporan pembelian atau callback Kipay
app.post('/webhook/report', async (req, res) => {
  const { title, buyer, amount, status, detail } = req.body;
  const text = [
    '📦 <b>LAPORAN TRANSAKSI BARU</b>',
    '• Layanan: ' + (title || '-'),
    '• User: ' + (buyer || '-'),
    '• Nominal: Rp ' + Number(amount || 0).toLocaleString('id-ID'),
    '• Status: <b>' + (status || 'PAID') + '</b>',
    '• Detail: ' + (detail || '-'),
    '• Panel: ' + PANEL_DOMAIN
  ].join('\n');

  await bot.sendMessage(ADMIN_CHAT_ID, text, { parse_mode: 'HTML' });
  res.json({ ok: true });
});

app.listen(PORT, () => console.log('Telegram Backend running on port', PORT));
        """.trimIndent()
    }

    private fun escapeHtml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
