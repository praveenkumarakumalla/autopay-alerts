package com.autopay.alerts

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.autopay.alerts.data.Txn
import com.autopay.alerts.data.TxnType
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Exports transactions as CSV (opens in Excel / Google Sheets) and opens the share sheet. */
object Exporter {
    private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    private fun esc(s: String?): String {
        val v = (s ?: "").replace("\r", " ").replace("\n", " ")
        return if (v.contains(',') || v.contains('"')) "\"" + v.replace("\"", "\"\"") + "\"" else v
    }

    fun shareCsv(ctx: Context, txns: List<Txn>, name: String = "AutoPayAlerts_transactions") {
        val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val f = File(dir, "$name.csv")
        f.bufferedWriter().use { w ->
            w.write("﻿") // BOM so Excel shows ₹ and Telugu correctly
            w.write("Date,Type,Amount,Bank,Account,Merchant / Person,Category,Mode,App,AutoPay,Balance After\n")
            txns.sortedByDescending { it.date }.forEach { t ->
                val d = Instant.ofEpochMilli(t.date).atZone(ZoneId.systemDefault()).format(fmt)
                w.write(
                    listOf(
                        d, if (t.type == TxnType.CREDIT) "Credit" else "Debit", "%.2f".format(t.amount), t.bank.name, t.account,
                        if (t.type == TxnType.CREDIT) (t.counterparty ?: t.merchant.name) else t.merchant.name,
                        t.merchant.category, t.mode, t.viaApp, if (t.isAutoPay) "Yes" else "", t.balance?.let { "%.2f".format(it) },
                    ).joinToString(",") { esc(it) } + "\n"
                )
            }
        }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "AutoPay Alerts – transactions")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, "Export transactions").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
