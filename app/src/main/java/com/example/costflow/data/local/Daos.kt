package com.example.costflow.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CostFlowDao {

    @Query("SELECT * FROM transactions ORDER BY date DESC")
    fun observeTransactions(): Flow<List<Transaction>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    fun observeCategories(): Flow<List<Category>>

    @Query("SELECT * FROM accounts ORDER BY sortOrder ASC, id ASC")
    fun observeAccounts(): Flow<List<Account>>

    @Query("SELECT * FROM category_budgets")
    fun observeBudgets(): Flow<List<CategoryBudget>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun transactionById(id: Long): Transaction?

    @Query("SELECT * FROM transactions ORDER BY date DESC")
    suspend fun allTransactionsOnce(): List<Transaction>

    @Query("SELECT * FROM categories")
    suspend fun allCategoriesOnce(): List<Category>

    @Query("SELECT * FROM accounts")
    suspend fun allAccountsOnce(): List<Account>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun categoryCount(): Int

    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun accountCount(): Int

    @Insert
    suspend fun insertTransaction(item: Transaction): Long

    @Update
    suspend fun updateTransaction(item: Transaction)

    @Delete
    suspend fun deleteTransaction(item: Transaction)

    @Insert
    suspend fun insertCategory(item: Category): Long

    @Update
    suspend fun updateCategory(item: Category)

    @Delete
    suspend fun deleteCategory(item: Category)

    @Insert
    suspend fun insertAccount(item: Account): Long

    @Update
    suspend fun updateAccount(item: Account)

    @Delete
    suspend fun deleteAccount(item: Account)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(item: CategoryBudget)

    // ---- M4/M6 新增：影响范围统计与管理页所需查询 ----

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun categoryById(id: Long): Category?

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun accountById(id: Long): Account?

    @Query("SELECT COUNT(*) FROM categories WHERE parentId = :id")
    suspend fun childCategoryCount(id: Long): Int

    /** 删除父分类时，账单可能挂在父级本身或任一级子分类上 */
    @Query(
        "SELECT COUNT(*) FROM transactions WHERE categoryId = :id " +
            "OR categoryId IN (SELECT id FROM categories WHERE parentId = :id)"
    )
    suspend fun transactionCountForCategory(id: Long): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE accountId = :id")
    suspend fun transactionCountForAccount(id: Long): Int

    @Query("SELECT * FROM category_budgets WHERE year = :year AND month = :month")
    fun observeBudgetsFor(year: Int, month: Int): Flow<List<CategoryBudget>>

    @Query("SELECT * FROM category_budgets")
    suspend fun allBudgetsOnce(): List<CategoryBudget>

    @Query("DELETE FROM category_budgets WHERE budgetKey = :key")
    suspend fun deleteBudgetByKey(key: String)

    @Query("UPDATE categories SET sortOrder = :order WHERE id = :id")
    suspend fun updateCategoryOrder(id: Long, order: Int)

    @Query("UPDATE accounts SET sortOrder = :order WHERE id = :id")
    suspend fun updateAccountOrder(id: Long, order: Int)

    // ---- v2 借还往来 ----

    @Query("SELECT * FROM persons ORDER BY sortOrder ASC, id ASC")
    fun observePersons(): Flow<List<Person>>

    @Query("SELECT * FROM loan_records ORDER BY date DESC, id DESC")
    fun observeLoanRecords(): Flow<List<LoanRecord>>

    @Query("SELECT * FROM persons ORDER BY sortOrder ASC, id ASC")
    suspend fun allPersonsOnce(): List<Person>

    @Query("SELECT * FROM loan_records ORDER BY date DESC, id DESC")
    suspend fun allLoanRecordsOnce(): List<LoanRecord>

    @Query("SELECT * FROM loan_records WHERE id = :id")
    suspend fun loanRecordById(id: Long): LoanRecord?

    @Query("SELECT * FROM persons WHERE id = :id")
    suspend fun personById(id: Long): Person?

    @Query("SELECT COUNT(*) FROM loan_records WHERE personId = :id")
    suspend fun loanRecordCountForPerson(id: Long): Int

    @Insert
    suspend fun insertPerson(item: Person): Long

    @Update
    suspend fun updatePerson(item: Person)

    @Delete
    suspend fun deletePerson(item: Person)

    @Query("UPDATE persons SET sortOrder = :order WHERE id = :id")
    suspend fun updatePersonOrder(id: Long, order: Int)

    @Insert
    suspend fun insertLoanRecord(item: LoanRecord): Long

    @Update
    suspend fun updateLoanRecord(item: LoanRecord)

    @Delete
    suspend fun deleteLoanRecord(item: LoanRecord)

    @Query("DELETE FROM loan_records")
    suspend fun clearLoanRecords()

    @Query("DELETE FROM persons")
    suspend fun clearPersons()
}
