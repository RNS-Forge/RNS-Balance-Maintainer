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
data class SourcePerson(
    val id: Long = 0,
    @SerialName("owner_email") val ownerEmail: String,
    val name: String,
    val phone: String? = null,
    val notes: String? = null,
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis()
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
data class BalanceTransaction(
    val id: Long = 0,
    @SerialName("owner_email") val ownerEmail: String,
    @SerialName("source_person_id") val sourcePersonId: Long,
    @SerialName("target_person_id") val targetPersonId: Long? = null,
    val type: String, // "RECEIVED" or "SENT"
    val amount: Double,
    val note: String? = null,
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis()
)

data class SourcePersonSummary(
    val person: SourcePerson,
    val totalReceived: Double,
    val totalSent: Double,
    val currentBalance: Double
)
