package com.rns.balancemaintainer.data.repository

import com.rns.balancemaintainer.data.model.AppAccount
import com.rns.balancemaintainer.data.model.BalanceTransaction
import com.rns.balancemaintainer.data.model.SourcePerson
import com.rns.balancemaintainer.data.model.TargetPerson
import com.rns.balancemaintainer.data.remote.SupabaseClientProvider
import io.github.jan.tennert.supabase.postgrest.postgrest
import io.github.jan.tennert.supabase.postgrest.query.Order
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RnsRepository @Inject constructor(
    private val supabaseProvider: SupabaseClientProvider
) {
    private val postgrest get() = supabaseProvider.client.postgrest

    private fun hashPassword(password: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(password.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    suspend fun login(email: String, password: String): Result<AppAccount> = runCatching {
        val cleanEmail = email.trim().lowercase()
        val accounts = postgrest["app_accounts"]
            .select { filter { eq("email", cleanEmail) } }
            .decodeList<AppAccount>()
        val account = accounts.firstOrNull()
            ?: throw IllegalArgumentException("Account not found. Please register first.")
        if (account.passwordHash != hashPassword(password)) {
            throw IllegalArgumentException("Invalid password.")
        }
        account
    }

    suspend fun register(email: String, displayName: String, password: String): Result<AppAccount> = runCatching {
        val cleanEmail = email.trim().lowercase()
        val newAccount = AppAccount(
            email = cleanEmail,
            displayName = displayName.trim(),
            passwordHash = hashPassword(password),
            isVerified = true,
            createdAt = System.currentTimeMillis()
        )
        postgrest["app_accounts"].insert(newAccount)
        newAccount
    }

    suspend fun getSourcePersons(ownerEmail: String): Result<List<SourcePerson>> = runCatching {
        postgrest["rns_source_persons"]
            .select {
                filter { eq("owner_email", ownerEmail) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<SourcePerson>()
    }

    suspend fun addSourcePerson(person: SourcePerson): Result<Unit> = runCatching {
        postgrest["rns_source_persons"].insert(
            mapOf(
                "owner_email" to person.ownerEmail,
                "name" to person.name,
                "phone" to person.phone,
                "notes" to person.notes,
                "created_at" to person.createdAt
            )
        )
    }

    suspend fun getTargetPersons(ownerEmail: String): Result<List<TargetPerson>> = runCatching {
        postgrest["rns_target_persons"]
            .select {
                filter { eq("owner_email", ownerEmail) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<TargetPerson>()
    }

    suspend fun addTargetPerson(target: TargetPerson): Result<Unit> = runCatching {
        postgrest["rns_target_persons"].insert(
            mapOf(
                "owner_email" to target.ownerEmail,
                "name" to target.name,
                "bank_name" to target.bankName,
                "account_number" to target.accountNumber,
                "ifsc_or_routing" to target.ifscOrRouting,
                "created_at" to target.createdAt
            )
        )
    }

    suspend fun getTransactions(ownerEmail: String): Result<List<BalanceTransaction>> = runCatching {
        postgrest["rns_transactions"]
            .select {
                filter { eq("owner_email", ownerEmail) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<BalanceTransaction>()
    }

    suspend fun addTransaction(tx: BalanceTransaction): Result<Unit> = runCatching {
        postgrest["rns_transactions"].insert(
            mapOf(
                "owner_email" to tx.ownerEmail,
                "source_person_id" to tx.sourcePersonId,
                "target_person_id" to tx.targetPersonId,
                "type" to tx.type,
                "amount" to tx.amount,
                "note" to tx.note,
                "created_at" to tx.createdAt
            )
        )
    }
}
