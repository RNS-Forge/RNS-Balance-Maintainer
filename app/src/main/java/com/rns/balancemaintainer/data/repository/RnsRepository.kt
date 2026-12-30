package com.rns.balancemaintainer.data.repository

import com.rns.balancemaintainer.data.model.*
import com.rns.balancemaintainer.data.remote.SupabaseClientProvider
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RnsRepository @Inject constructor(
    private val supabaseProvider: SupabaseClientProvider
) {
    private val postgrest get() = supabaseProvider.client.postgrest

    private fun hashPassword(email: String, password: String): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest("$email::$password".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    suspend fun login(email: String, password: String): Result<AppAccount> = runCatching {
        val cleanEmail = email.trim().lowercase()
        val accounts = postgrest["app_accounts"]
            .select { filter { eq("email", cleanEmail) } }
            .decodeList<AppAccount>()
        val account = accounts.firstOrNull()
            ?: throw IllegalArgumentException("Account not found. Please register first.")
        if (account.passwordHash != hashPassword(cleanEmail, password)) {
            throw IllegalArgumentException("Invalid password.")
        }
        account
    }

    suspend fun register(email: String, displayName: String, password: String): Result<AppAccount> = runCatching {
        val cleanEmail = email.trim().lowercase()
        val existing = postgrest["app_accounts"]
            .select { filter { eq("email", cleanEmail) } }
            .decodeList<AppAccount>()
        if (existing.isNotEmpty()) {
            throw IllegalArgumentException("An account with this email already exists. Please Sign In instead.")
        }
        val newAccount = AppAccount(
            email = cleanEmail,
            displayName = displayName.trim(),
            passwordHash = hashPassword(cleanEmail, password),
            isVerified = true,
            createdAt = System.currentTimeMillis()
        )
        postgrest["app_accounts"].insert(newAccount)
        newAccount
    }

    suspend fun getMasters(ownerEmail: String): Result<List<MasterAccount>> = runCatching {
        postgrest["rns_masters"]
            .select {
                filter { eq("owner_email", ownerEmail) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<MasterAccount>()
    }

    suspend fun addMaster(master: MasterAccountInsert): Result<Unit> = runCatching {
        postgrest["rns_masters"].insert(master)
    }

    suspend fun updateMaster(id: Long, update: MasterAccountUpdate): Result<Unit> = runCatching {
        postgrest["rns_masters"].update(update) {
            filter { eq("id", id) }
        }
    }

    suspend fun deleteMaster(id: Long): Result<Unit> = runCatching {
        postgrest["rns_masters"].delete {
            filter { eq("id", id) }
        }
    }

    suspend fun getSourcePersons(ownerEmail: String): Result<List<SourcePerson>> = runCatching {
        postgrest["rns_source_persons"]
            .select {
                filter { eq("owner_email", ownerEmail) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<SourcePerson>()
    }

    suspend fun addSourcePerson(person: SourcePersonInsert): Result<Unit> = runCatching {
        postgrest["rns_source_persons"].insert(person)
    }

    suspend fun updateSourcePerson(id: Long, update: SourcePersonUpdate): Result<Unit> = runCatching {
        postgrest["rns_source_persons"].update(update) {
            filter { eq("id", id) }
        }
    }

    suspend fun deleteSourcePerson(id: Long): Result<Unit> = runCatching {
        postgrest["rns_source_persons"].delete {
            filter { eq("id", id) }
        }
    }

    suspend fun getTargetPersons(ownerEmail: String): Result<List<TargetPerson>> = runCatching {
        postgrest["rns_target_persons"]
            .select {
                filter { eq("owner_email", ownerEmail) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<TargetPerson>()
    }

    suspend fun addTargetPerson(target: TargetPersonInsert): Result<Unit> = runCatching {
        postgrest["rns_target_persons"].insert(target)
    }

    suspend fun getTransactions(ownerEmail: String): Result<List<BalanceTransaction>> = runCatching {
        postgrest["rns_transactions"]
            .select {
                filter { eq("owner_email", ownerEmail) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<BalanceTransaction>()
    }

    suspend fun addTransaction(tx: BalanceTransactionInsert): Result<Unit> = runCatching {
        postgrest["rns_transactions"].insert(tx)
    }

    suspend fun updateTransactionPaymentByRef(
        txnRef: String,
        update: BalanceTransactionPaymentUpdate
    ): Result<Unit> = runCatching {
        postgrest["rns_transactions"].update(update) {
            filter { eq("txn_ref", txnRef) }
        }
    }

    suspend fun updateTransaction(id: Long, update: BalanceTransactionUpdate): Result<Unit> = runCatching {
        postgrest["rns_transactions"].update(update) {
            filter { eq("id", id) }
        }
    }

    suspend fun deleteTransaction(id: Long): Result<Unit> = runCatching {
        postgrest["rns_transactions"].delete {
            filter { eq("id", id) }
        }
    }

    suspend fun getStockBalances(ownerEmail: String): Result<List<StockBalance>> = runCatching {
        postgrest["rns_stock_balances"]
            .select {
                filter { eq("owner_email", ownerEmail) }
                order("updated_at", Order.DESCENDING)
            }
            .decodeList<StockBalance>()
    }

    suspend fun addStockBalance(stock: StockBalanceInsert): Result<Unit> = runCatching {
        postgrest["rns_stock_balances"].insert(stock)
    }

    suspend fun updateStockBalance(id: Long, update: StockBalanceUpdate): Result<Unit> = runCatching {
        postgrest["rns_stock_balances"].update(update) {
            filter { eq("id", id) }
        }
    }

    suspend fun deleteStockBalance(id: Long): Result<Unit> = runCatching {
        postgrest["rns_stock_balances"].delete {
            filter { eq("id", id) }
        }
    }

    suspend fun getStockInvestments(ownerEmail: String): Result<List<StockInvestment>> = runCatching {
        postgrest["rns_stock_investments"]
            .select {
                filter { eq("owner_email", ownerEmail) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<StockInvestment>()
    }

    suspend fun addStockInvestment(investment: StockInvestmentInsert): Result<Unit> = runCatching {
        postgrest["rns_stock_investments"].insert(investment)
    }

    suspend fun updateStockInvestment(id: Long, update: StockInvestmentUpdate): Result<Unit> = runCatching {
        postgrest["rns_stock_investments"].update(update) {
            filter { eq("id", id) }
        }
    }

    suspend fun deleteStockInvestment(id: Long): Result<Unit> = runCatching {
        postgrest["rns_stock_investments"].delete {
            filter { eq("id", id) }
        }
    }

    suspend fun updateProfileName(email: String, newDisplayName: String): Result<Unit> = runCatching {
        val cleanEmail = email.trim().lowercase()
        val cleanName = newDisplayName.trim()
        postgrest["app_accounts"].update(mapOf("display_name" to cleanName)) {
            filter { eq("email", cleanEmail) }
        }
    }

    suspend fun clearAllUserData(ownerEmail: String): Result<Unit> = runCatching {
        postgrest["rns_stock_investments"].delete { filter { eq("owner_email", ownerEmail) } }
        postgrest["rns_transactions"].delete { filter { eq("owner_email", ownerEmail) } }
        postgrest["rns_stock_balances"].delete { filter { eq("owner_email", ownerEmail) } }
        postgrest["rns_target_persons"].delete { filter { eq("owner_email", ownerEmail) } }
        postgrest["rns_source_persons"].delete { filter { eq("owner_email", ownerEmail) } }
        postgrest["rns_masters"].delete { filter { eq("owner_email", ownerEmail) } }
    }
}
