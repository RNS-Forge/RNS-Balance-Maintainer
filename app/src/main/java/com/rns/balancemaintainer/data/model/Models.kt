package com.rns.balancemaintainer.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AppAccount(
    val email: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("password_hash") val passwordHash: String,
    @SerialName("is_verified") val isVerified: Boolean = true,
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class MasterAccount(
    val id: Long = 0,
    @SerialName("owner_email") val ownerEmail: String,
    val name: String,
    val phone: String? = null,
    @SerialName("bank_account") val bankAccount: String? = null,
    @SerialName("bank_name") val bankName: String? = null,
    @SerialName("upi_id") val upiId: String? = null,
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class MasterAccountInsert(
    @SerialName("owner_email") val ownerEmail: String,
    val name: String,
    val phone: String? = null,
    @SerialName("bank_account") val bankAccount: String? = null,
    @SerialName("bank_name") val bankName: String? = null,
    @SerialName("upi_id") val upiId: String? = null,
    @SerialName("created_at") val createdAt: Long
)

@Serializable
data class MasterAccountUpdate(
    val name: String,
    val phone: String? = null,
    @SerialName("bank_account") val bankAccount: String? = null,
    @SerialName("bank_name") val bankName: String? = null,
    @SerialName("upi_id") val upiId: String? = null
)

@Serializable
data class SourcePerson(
    val id: Long = 0,
    @SerialName("owner_email") val ownerEmail: String,
    @SerialName("master_id") val masterId: Long? = null,
    val name: String,
    val phone: String? = null,
    @SerialName("bank_name") val bankName: String? = null,
    @SerialName("account_number") val accountNumber: String? = null,
    @SerialName("ifsc_or_routing") val ifscOrRouting: String? = null,
    @SerialName("upi_id") val upiId: String? = null,
    val notes: String? = null,
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class SourcePersonInsert(
    @SerialName("owner_email") val ownerEmail: String,
    @SerialName("master_id") val masterId: Long? = null,
    val name: String,
    val phone: String? = null,
    @SerialName("bank_name") val bankName: String? = null,
    @SerialName("account_number") val accountNumber: String? = null,
    @SerialName("ifsc_or_routing") val ifscOrRouting: String? = null,
    @SerialName("upi_id") val upiId: String? = null,
    val notes: String? = null,
    @SerialName("created_at") val createdAt: Long
)

@Serializable
data class SourcePersonUpdate(
    val name: String,
    val phone: String? = null,
    @SerialName("bank_name") val bankName: String? = null,
    @SerialName("account_number") val accountNumber: String? = null,
    @SerialName("ifsc_or_routing") val ifscOrRouting: String? = null,
    @SerialName("upi_id") val upiId: String? = null,
    val notes: String? = null
)

@Serializable
data class TargetPerson(
    val id: Long = 0,
    @SerialName("owner_email") val ownerEmail: String,
    val name: String,
    @SerialName("bank_name") val bankName: String,
    @SerialName("account_number") val accountNumber: String? = null,
    @SerialName("ifsc_or_routing") val ifscOrRouting: String? = null,
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class TargetPersonInsert(
    @SerialName("owner_email") val ownerEmail: String,
    val name: String,
    @SerialName("bank_name") val bankName: String,
    @SerialName("account_number") val accountNumber: String? = null,
    @SerialName("ifsc_or_routing") val ifscOrRouting: String? = null,
    @SerialName("created_at") val createdAt: Long
)

@Serializable
data class BalanceTransaction(
    val id: Long = 0,
    @SerialName("owner_email") val ownerEmail: String,
    @SerialName("master_id") val masterId: Long? = null,
    @SerialName("source_person_id") val sourcePersonId: Long,
    @SerialName("target_person_id") val targetPersonId: Long? = null,
    @SerialName("bank_name") val bankName: String? = null,
    val type: String, // "RECEIVED" or "SENT"
    val amount: Double,
    val note: String? = null,
    @SerialName("txn_ref") val txnRef: String? = null,
    @SerialName("upi_txn_id") val upiTxnId: String? = null,
    @SerialName("approval_ref") val approvalRef: String? = null,
    @SerialName("payment_status") val paymentStatus: String = "MANUAL",
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class BalanceTransactionInsert(
    @SerialName("owner_email") val ownerEmail: String,
    @SerialName("master_id") val masterId: Long? = null,
    @SerialName("source_person_id") val sourcePersonId: Long,
    @SerialName("target_person_id") val targetPersonId: Long? = null,
    @SerialName("bank_name") val bankName: String? = null,
    val type: String,
    val amount: Double,
    val note: String? = null,
    @SerialName("txn_ref") val txnRef: String? = null,
    @SerialName("upi_txn_id") val upiTxnId: String? = null,
    @SerialName("approval_ref") val approvalRef: String? = null,
    @SerialName("payment_status") val paymentStatus: String,
    @SerialName("created_at") val createdAt: Long
)

@Serializable
data class BalanceTransactionPaymentUpdate(
    @SerialName("payment_status") val paymentStatus: String,
    @SerialName("upi_txn_id") val upiTxnId: String? = null,
    @SerialName("approval_ref") val approvalRef: String? = null
)

@Serializable
data class BalanceTransactionUpdate(
    @SerialName("source_person_id") val sourcePersonId: Long,
    @SerialName("target_person_id") val targetPersonId: Long? = null,
    @SerialName("bank_name") val bankName: String? = null,
    val type: String,
    val amount: Double,
    val note: String? = null
)

@Serializable
data class StockBalance(
    val id: Long = 0,
    @SerialName("owner_email") val ownerEmail: String,
    @SerialName("person_name") val personName: String,
    @SerialName("account_number") val accountNumber: String,
    @SerialName("bank_name") val bankName: String,
    val amount: Double,
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis(),
    @SerialName("updated_at") val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class StockBalanceInsert(
    @SerialName("owner_email") val ownerEmail: String,
    @SerialName("person_name") val personName: String,
    @SerialName("account_number") val accountNumber: String,
    @SerialName("bank_name") val bankName: String,
    val amount: Double,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long
)

@Serializable
data class StockBalanceUpdate(
    @SerialName("person_name") val personName: String,
    @SerialName("account_number") val accountNumber: String,
    @SerialName("bank_name") val bankName: String,
    val amount: Double,
    @SerialName("updated_at") val updatedAt: Long
)

@Serializable
data class StockInvestment(
    val id: Long = 0,
    @SerialName("owner_email") val ownerEmail: String,
    @SerialName("master_id") val masterId: Long? = null,
    @SerialName("stock_balance_id") val stockBalanceId: Long? = null,
    @SerialName("invested_for_name") val investedForName: String? = null,
    @SerialName("is_self_amount") val isSelfAmount: Boolean = false,
    @SerialName("source_person_id") val sourcePersonId: Long? = null,
    @SerialName("source_bank_name") val sourceBankName: String? = null,
    @SerialName("investment_type") val investmentType: String = "Stock",
    @SerialName("investment_title") val investmentTitle: String,
    @SerialName("invested_amount") val investedAmount: Double,
    val note: String? = null,
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class StockInvestmentInsert(
    @SerialName("owner_email") val ownerEmail: String,
    @SerialName("master_id") val masterId: Long? = null,
    @SerialName("stock_balance_id") val stockBalanceId: Long? = null,
    @SerialName("invested_for_name") val investedForName: String,
    @SerialName("is_self_amount") val isSelfAmount: Boolean,
    @SerialName("source_person_id") val sourcePersonId: Long? = null,
    @SerialName("source_bank_name") val sourceBankName: String? = null,
    @SerialName("investment_type") val investmentType: String,
    @SerialName("investment_title") val investmentTitle: String,
    @SerialName("invested_amount") val investedAmount: Double,
    val note: String? = null,
    @SerialName("created_at") val createdAt: Long
)

@Serializable
data class StockInvestmentUpdate(
    @SerialName("invested_for_name") val investedForName: String,
    @SerialName("source_bank_name") val sourceBankName: String? = null,
    @SerialName("investment_type") val investmentType: String,
    @SerialName("investment_title") val investmentTitle: String,
    @SerialName("invested_amount") val investedAmount: Double,
    val note: String? = null
)

data class SourcePersonSummary(
    val person: SourcePerson,
    val totalReceived: Double,
    val totalSent: Double,
    val currentBalance: Double
)
