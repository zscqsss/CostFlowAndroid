package com.example.costflow.data

import com.example.costflow.data.local.Account
import com.example.costflow.data.local.Category
import com.example.costflow.data.local.CategoryBudget
import com.example.costflow.data.local.CostFlowDatabase
import com.example.costflow.data.local.LoanRecord
import com.example.costflow.data.local.LoanType
import com.example.costflow.data.local.Person
import com.example.costflow.data.local.Transaction
import com.example.costflow.data.local.TxType
import com.example.costflow.util.CsvCodec
import com.example.costflow.util.CsvDateFormatter
import com.example.costflow.util.formatAmountMinor
import com.example.costflow.util.toEpochMillis
import com.example.costflow.util.toLocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToLong

/** 列表/统计用的展示模型，把外键拼成可直接渲染的字段 */
data class TxDisplay(
    val id: Long,
    val amountMinor: Long,
    val type: String,
    val date: Long,
    val createdAt: Long,
    val note: String,
    val payee: String,
    val categoryId: Long?,
    val categoryLabel: String,
    val categoryIcon: String,
    val categoryColor: String,
    val rootName: String,
    val accountId: Long?,
    val accountName: String
) {
    val isExpense: Boolean get() = type == TxType.EXPENSE

    /** 对应 iOS 首页搜索的匹配范围 */
    fun matches(keyword: String): Boolean {
        if (keyword.isBlank()) return true
        return type.contains(keyword, ignoreCase = true) ||
            categoryLabel.contains(keyword, ignoreCase = true) ||
            rootName.contains(keyword, ignoreCase = true) ||
            note.contains(keyword, ignoreCase = true) ||
            payee.contains(keyword, ignoreCase = true) ||
            formatAmountMinor(amountMinor).contains(keyword) ||
            (amountMinor / 100).toString().contains(keyword)
    }
}

data class AccountDisplay(
    val id: Long,
    val name: String,
    val icon: String,
    val color: String,
    val balanceMinor: Long,
    val count: Int
)

/**
 * 按人聚合的借还汇总。净额 = 借出 - 收回 - 借入 + 偿还，
 * 正数表示对方欠我，负数表示我欠对方。
 */
data class PersonSummary(
    val person: Person,
    val lendMinor: Long,
    val collectMinor: Long,
    val borrowMinor: Long,
    val repayMinor: Long,
    val count: Int
) {
    val receivableMinor: Long get() = lendMinor - collectMinor
    val payableMinor: Long get() = borrowMinor - repayMinor
    val netMinor: Long get() = receivableMinor - payableMinor
}

class CostFlowRepository(private val db: CostFlowDatabase) {

    private val dao = db.dao()

    val categories: Flow<List<Category>> = dao.observeCategories()
    val accounts: Flow<List<Account>> = dao.observeAccounts()

    val transactions: Flow<List<TxDisplay>> = combine(
        dao.observeTransactions(),
        dao.observeCategories(),
        dao.observeAccounts()
    ) { txns, cats, accounts ->
        val catById = cats.associateBy { it.id }
        val accById = accounts.associateBy { it.id }
        txns.map { t ->
            val cat = t.categoryId?.let { catById[it] }
            val parent = cat?.parentId?.let { catById[it] }
            TxDisplay(
                id = t.id,
                amountMinor = t.amountMinor,
                type = t.type,
                date = t.date,
                createdAt = t.createdAt,
                note = t.note,
                payee = t.payee,
                categoryId = t.categoryId,
                categoryLabel = when {
                    cat == null -> "未分类"
                    parent != null -> "${parent.name}·${cat.name}"
                    else -> cat.name
                },
                categoryIcon = cat?.icon ?: "ellipsis.circle.fill",
                categoryColor = cat?.color ?: "#B0BEC5",
                rootName = parent?.name ?: cat?.name ?: "未分类",
                accountId = t.accountId,
                accountName = t.accountId?.let { accById[it]?.name } ?: ""
            )
        }
    }

    /** 账户余额 = 该账户收入 - 支出，对应 iOS Account.balance */
    val accountDisplays: Flow<List<AccountDisplay>> = combine(
        dao.observeTransactions(),
        dao.observeAccounts()
    ) { txns, accounts ->
        accounts.map { a ->
            val related = txns.filter { it.accountId == a.id }
            val balance = related.sumOf { t ->
                if (t.type == TxType.INCOME) t.amountMinor else -t.amountMinor
            }
            AccountDisplay(
                id = a.id,
                name = a.name,
                icon = a.icon,
                color = a.color,
                balanceMinor = balance,
                count = related.size
            )
        }
    }

    suspend fun findCategoryByName(name: String): Category? =
        dao.allCategoriesOnce().firstOrNull { it.name == name }

    suspend fun findAccountByName(name: String): Account? =
        dao.allAccountsOnce().firstOrNull { it.name == name }

    suspend fun insert(t: Transaction) = dao.insertTransaction(t)

    suspend fun update(t: Transaction) = dao.updateTransaction(t)

    suspend fun delete(id: Long) {
        dao.transactionById(id)?.let { dao.deleteTransaction(it) }
    }

    suspend fun allTransactions(): List<Transaction> = dao.allTransactionsOnce()

    suspend fun allCategories(): List<Category> = dao.allCategoriesOnce()

    suspend fun allAccounts(): List<Account> = dao.allAccountsOnce()

    /** 与 iOS 版 SettingsView.buildCSV() 完全同构的导出行 */
    suspend fun exportCsvRows(): List<List<String>> {
        val txns = dao.allTransactionsOnce()
        val cats = dao.allCategoriesOnce().associateBy { it.id }
        val accs = dao.allAccountsOnce().associateBy { it.id }
        return txns.map { t ->
            listOf(
                CsvDateFormatter.format(t.date.toLocalDateTime()),
                t.type,
                formatAmountMinor(t.amountMinor),
                t.categoryId?.let { cats[it]?.name } ?: "未分类",
                t.accountId?.let { accs[it]?.name } ?: "",
                t.payee,
                t.note
            )
        }
    }

    /** 从 CSV 恢复（追加导入，不覆盖），兼容 iOS 原版导出格式 */
    suspend fun importCsv(text: String): Int = importBillRows(CsvCodec.parse(text))

    /** 账单 sheet 与 CSV 共用的追加导入逻辑；自动跳过表头 */
    suspend fun importBillRows(rows: List<List<String>>): Int {
        if (rows.isEmpty()) return 0
        val body = if (rows.first().firstOrNull()?.contains("日期") == true) rows.drop(1) else rows
        val cats = dao.allCategoriesOnce()
        val accs = dao.allAccountsOnce()
        var count = 0
        for (r in body) {
            if (r.size < 7) continue
            val date = runCatching {
                LocalDateTime.parse(r[0], CsvDateFormatter).toEpochMillis()
            }.getOrNull() ?: continue
            val amount = r[2].toDoubleOrNull() ?: continue
            if (amount <= 0.0) continue
            val cat = cats.firstOrNull { it.name == r[3] && !it.isRoot }
                ?: cats.firstOrNull { it.name == r[3] }
            val acc = accs.firstOrNull { it.name == r[4] }
            dao.insertTransaction(
                Transaction(
                    amountMinor = (amount * 100.0).roundToLong(),
                    type = if (r[1] == TxType.INCOME) TxType.INCOME else TxType.EXPENSE,
                    date = date,
                    note = r[6],
                    payee = r[5],
                    categoryId = cat?.id,
                    accountId = acc?.id
                )
            )
            count++
        }
        return count
    }

    // ---- v2 借还往来 ----

    val persons: Flow<List<Person>> = dao.observePersons()
    val loanRecords: Flow<List<LoanRecord>> = dao.observeLoanRecords()

    val personSummaries: Flow<List<PersonSummary>> = combine(
        dao.observePersons(),
        dao.observeLoanRecords()
    ) { people, records ->
        val byPerson = records.groupBy { it.personId }
        people.map { p ->
            val list = byPerson[p.id].orEmpty()
            fun sum(type: String) = list.filter { it.type == type }.sumOf { it.amountMinor }
            PersonSummary(
                person = p,
                lendMinor = sum(LoanType.LEND),
                collectMinor = sum(LoanType.COLLECT),
                borrowMinor = sum(LoanType.BORROW),
                repayMinor = sum(LoanType.REPAY),
                count = list.size
            )
        }
    }

    suspend fun allPersons(): List<Person> = dao.allPersonsOnce()

    suspend fun allLoanRecords(): List<LoanRecord> = dao.allLoanRecordsOnce()

    /** name 唯一，重名返回 false */
    suspend fun savePerson(item: Person): Boolean {
        val duplicate = dao.allPersonsOnce().any { it.name == item.name && it.id != item.id }
        if (duplicate) return false
        if (item.id == 0L) dao.insertPerson(item) else dao.updatePerson(item)
        return true
    }

    suspend fun personUsage(id: Long): Int = dao.loanRecordCountForPerson(id)

    suspend fun deletePerson(item: Person) = dao.deletePerson(item)

    suspend fun reorderPersons(ordered: List<Person>) {
        ordered.forEachIndexed { i, p -> dao.updatePersonOrder(p.id, i + 1) }
    }

    suspend fun saveLoanRecord(item: LoanRecord) {
        if (item.id == 0L) dao.insertLoanRecord(item) else dao.updateLoanRecord(item)
    }

    suspend fun deleteLoanRecord(id: Long) {
        dao.loanRecordById(id)?.let { dao.deleteLoanRecord(it) }
    }

    /** 借还往来 sheet 导出行：日期,借款人,类型,金额,备注,约定还款日 */
    suspend fun exportLoanRows(): List<List<String>> {
        val people = dao.allPersonsOnce().associateBy { it.id }
        return dao.allLoanRecordsOnce().map { r ->
            listOf(
                CsvDateFormatter.format(r.date.toLocalDateTime()),
                people[r.personId]?.name ?: "",
                r.type,
                formatAmountMinor(r.amountMinor),
                r.note,
                r.dueDate
            )
        }
    }

    /** 借还往来 sheet 追加导入；借款人按名字匹配，不存在则自动创建 */
    suspend fun importLoanRows(rows: List<List<String>>): Int {
        if (rows.isEmpty()) return 0
        val body = if (rows.first().firstOrNull()?.contains("日期") == true) rows.drop(1) else rows
        var people = dao.allPersonsOnce().toMutableList()
        var count = 0
        for (r in body) {
            if (r.size < 4) continue
            val date = runCatching {
                LocalDateTime.parse(r[0], CsvDateFormatter).toEpochMillis()
            }.getOrNull() ?: continue
            val type = r[2]
            if (type !in LoanType.all) continue
            val amount = r[3].toDoubleOrNull() ?: continue
            if (amount <= 0.0) continue
            val name = r[1].trim()
            if (name.isEmpty()) continue
            var person = people.firstOrNull { it.name == name }
            if (person == null) {
                val id = dao.insertPerson(Person(name = name, sortOrder = people.size + 1))
                person = Person(id = id, name = name, sortOrder = people.size + 1)
                people.add(person)
            }
            val due = r.getOrNull(5).orEmpty().trim()
            val validDue = if (due.isNotEmpty() && runCatching { LocalDate.parse(due) }.isSuccess) due else ""
            dao.insertLoanRecord(
                LoanRecord(
                    personId = person.id,
                    type = type,
                    amountMinor = (amount * 100.0).roundToLong(),
                    date = date,
                    note = r.getOrNull(4).orEmpty(),
                    dueDate = validDue
                )
            )
            count++
        }
        return count
    }

    // ---- M6 分类管理 ----

    suspend fun saveCategory(item: Category): Long =
        if (item.id == 0L) dao.insertCategory(item)
        else {
            dao.updateCategory(item)
            item.id
        }

    /** 返回 (受影响账单数, 子分类数)，对应 iOS 删除分类时的提示 */
    suspend fun categoryUsage(id: Long): Pair<Int, Int> =
        dao.transactionCountForCategory(id) to dao.childCategoryCount(id)

    suspend fun deleteCategory(item: Category) = dao.deleteCategory(item)

    suspend fun reorderCategories(ordered: List<Category>) {
        ordered.forEachIndexed { i, c -> dao.updateCategoryOrder(c.id, i + 1) }
    }

    // ---- M6 账户管理（name 唯一，重名返回 false）----

    suspend fun saveAccount(item: Account): Boolean {
        val duplicate = dao.allAccountsOnce().any { it.name == item.name && it.id != item.id }
        if (duplicate) return false
        if (item.id == 0L) dao.insertAccount(item) else dao.updateAccount(item)
        return true
    }

    suspend fun accountUsage(id: Long): Int = dao.transactionCountForAccount(id)

    suspend fun deleteAccount(item: Account) = dao.deleteAccount(item)

    suspend fun reorderAccounts(ordered: List<Account>) {
        ordered.forEachIndexed { i, a -> dao.updateAccountOrder(a.id, i + 1) }
    }

    // ---- M6 预算 ----

    fun budgetsFor(year: Int, month: Int): Flow<List<CategoryBudget>> =
        dao.observeBudgetsFor(year, month)

    suspend fun allBudgets(): List<CategoryBudget> = dao.allBudgetsOnce()

    suspend fun setBudget(year: Int, month: Int, categoryId: Long?, amountMinor: Long) {
        dao.upsertBudget(
            CategoryBudget(
                year = year,
                month = month,
                amountMinor = amountMinor,
                categoryId = categoryId,
                budgetKey = CategoryBudget.key(year, month, categoryId)
            )
        )
    }

    suspend fun removeBudget(year: Int, month: Int, categoryId: Long?) =
        dao.deleteBudgetByKey(CategoryBudget.key(year, month, categoryId))

    /** 复制上月预算到本月；年度总预算(month=0)不参与复制 */
    suspend fun copyBudgetsFromPreviousMonth(year: Int, month: Int): Int {
        val prevMonth = if (month == 1) 12 else month - 1
        val prevYear = if (month == 1) year - 1 else year
        val source = dao.allBudgetsOnce().filter {
            it.year == prevYear && it.month == prevMonth
        }
        source.forEach { b ->
            dao.upsertBudget(
                b.copy(
                    id = 0,
                    year = year,
                    month = month,
                    budgetKey = CategoryBudget.key(year, month, b.categoryId)
                )
            )
        }
        return source.size
    }
}
