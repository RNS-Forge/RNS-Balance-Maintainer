package com.rns.balancemaintainer.ui.payment

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.Locale
import java.util.UUID

object SuperMoneyPaymentHelper {
    const val SUPERMONEY_PACKAGE = "money.super.payments"

    data class UpiPaymentResult(
        val status: String, // CLIENT_SUCCESS_UNVERIFIED, SUBMITTED, FAILED, CANCELLED
        val upiTxnId: String? = null,
        val approvalRef: String? = null,
        val txnRef: String? = null,
        val rawStatus: String? = null
    )

    fun generateTxnRef(): String {
        val shortUuid = UUID.randomUUID().toString().replace("-", "").take(8).uppercase(Locale.US)
        return "RNS${System.currentTimeMillis()}$shortUuid"
    }

    fun isValidUpiId(upiId: String): Boolean {
        val trimmed = upiId.trim()
        val atIndex = trimmed.indexOf('@')
        return atIndex > 0 && atIndex < trimmed.length - 1 && !trimmed.contains(' ')
    }

    fun buildPaymentUri(
        payeeUpiId: String,
        payeeName: String,
        amount: Double,
        txnRef: String,
        note: String?
    ): Uri {
        val formattedAmount = String.format(Locale.US, "%.2f", amount)
        return Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", payeeUpiId.trim())
            .appendQueryParameter("pn", payeeName.trim().ifEmpty { "Recipient" })
            .appendQueryParameter("tr", txnRef)
            .appendQueryParameter("am", formattedAmount)
            .appendQueryParameter("cu", "INR")
            .appendQueryParameter("tn", note?.trim()?.takeIf { it.isNotEmpty() } ?: "RNS Balance Transfer")
            .build()
    }

    fun isSuperMoneyInstalled(context: Context, uri: Uri = Uri.parse("upi://pay")): Boolean {
        val checkIntent = Intent(Intent.ACTION_VIEW, uri).setPackage(SUPERMONEY_PACKAGE)
        return checkIntent.resolveActivity(context.packageManager) != null
    }

    fun buildPaymentIntent(
        context: Context,
        payeeUpiId: String,
        payeeName: String,
        amount: Double,
        txnRef: String,
        note: String?
    ): Intent? {
        val uri = buildPaymentUri(payeeUpiId, payeeName, amount, txnRef, note)
        val superMoneyIntent = Intent(Intent.ACTION_VIEW, uri).setPackage(SUPERMONEY_PACKAGE)
        if (superMoneyIntent.resolveActivity(context.packageManager) != null) {
            return superMoneyIntent
        }
        val genericIntent = Intent(Intent.ACTION_VIEW, uri)
        return if (genericIntent.resolveActivity(context.packageManager) != null) {
            Intent.createChooser(genericIntent, "Pay with UPI (SuperMoney / UPI App)")
        } else {
            null
        }
    }

    /**
     * Parses the client-side UPI Intent response string (or extras fallback).
     * Note: Per NPCI & security best practices, a client-side ActivityResult is NOT authoritative
     * settlement proof; we record CLIENT_SUCCESS_UNVERIFIED until reconciled.
     */
    fun parseActivityResult(resultCode: Int, data: Intent?, expectedTxnRef: String): UpiPaymentResult {
        val response = data?.getStringExtra("response")
        val params: Map<String, String> = if (!response.isNullOrBlank()) {
            response.split("&").mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) null
                else pair.substring(0, idx).lowercase(Locale.US) to Uri.decode(pair.substring(idx + 1))
            }.toMap()
        } else {
            val extrasMap = mutableMapOf<String, String>()
            data?.extras?.keySet()?.forEach { key ->
                val value = data.extras?.get(key)?.toString()
                if (!value.isNullOrBlank()) {
                    extrasMap[key.lowercase(Locale.US)] = value
                }
            }
            extrasMap
        }

        if (params.isEmpty()) {
            return if (resultCode == Activity.RESULT_CANCELED) {
                UpiPaymentResult(status = "CANCELLED", txnRef = expectedTxnRef, rawStatus = "CANCELLED")
            } else {
                UpiPaymentResult(status = "FAILED", txnRef = expectedTxnRef, rawStatus = "NO_RESPONSE")
            }
        }

        val rawStatus = params["status"]?.uppercase(Locale.US)
            ?: if (resultCode == Activity.RESULT_CANCELED) "CANCELLED" else "FAILURE"
        val upiTxnId = params["txnid"]?.takeIf { it.isNotBlank() }
        val approvalRef = params["approvalrefno"]?.takeIf { it.isNotBlank() }
        val txnRef = params["txnref"]?.takeIf { it.isNotBlank() } ?: expectedTxnRef

        val mappedStatus = when (rawStatus) {
            "SUCCESS" -> "CLIENT_SUCCESS_UNVERIFIED"
            "SUBMITTED", "PENDING" -> "SUBMITTED"
            "CANCELLED", "CANCELED" -> "CANCELLED"
            else -> "FAILED"
        }

        return UpiPaymentResult(
            status = mappedStatus,
            upiTxnId = upiTxnId,
            approvalRef = approvalRef,
            txnRef = txnRef,
            rawStatus = rawStatus
        )
    }
}
