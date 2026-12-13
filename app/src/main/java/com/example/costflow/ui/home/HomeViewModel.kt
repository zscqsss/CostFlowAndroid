package com.example.costflow.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.costflow.data.CostFlowRepository
import com.example.costflow.data.TxDisplay
import com.example.costflow.data.local.Account
import com.example.costflow.data.local.Category
import com.example.costflow.data.local.DatabaseProvider
import com.example.costflow.data.local.Transaction
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val transactions: List<TxDisplay> = emptyList(),
    val categories: List<Category> = emptyList(),
    val accounts: List<Account> = emptyList()
)

class HomeViewModel : ViewModel() {

    private val repo = CostFlowRepository(DatabaseProvider.get())

    val uiState: StateFlow<HomeUiState> = combine(
        repo.transactions,
        repo.categories,
        repo.accounts
    ) { txns, cats, accounts -> HomeUiState(txns, cats, accounts) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /** 对应 iOS @AppStorage("lastAccountName") */
    val lastAccountName: String get() = DatabaseProvider.lastAccountName()

    fun save(t: Transaction, isNew: Boolean) = viewModelScope.launch {
        if (isNew) repo.insert(t) else repo.update(t)
        t.accountId?.let { id ->
            repo.allAccounts().firstOrNull { it.id == id }?.let {
                DatabaseProvider.setLastAccountName(it.name)
            }
        }
    }

    fun delete(id: Long) = viewModelScope.launch { repo.delete(id) }
}
