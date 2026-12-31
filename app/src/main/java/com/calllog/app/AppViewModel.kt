package com.calllog.app

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.calllog.app.data.CallEntry
import com.calllog.app.data.PasswordStore
import com.calllog.app.data.buildCsv
import com.calllog.app.data.canReadCalls
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.calllog.app.data.CallFilter
import com.calllog.app.data.CallSort
import com.calllog.app.data.Stats
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

sealed interface Screen {
    data object Home : Screen
    data class Details(val call: CallEntry) : Screen
    data object Settings : Screen
    data object ChangePassword : Screen
    data object Export : Screen
    data object Statistics : Screen
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = (app as CallLogApp).calls
    private val passwords = PasswordStore(app)
    private val listLock = Mutex()

    var hasPassword by mutableStateOf(passwords.isSet)
        private set
    var unlocked by mutableStateOf(false)
        private set
    var canReadCalls by mutableStateOf(app.canReadCalls())
        private set
    var screen by mutableStateOf<Screen>(Screen.Home)
        private set

    var calls by mutableStateOf(emptyList<CallEntry>())
        private set
    var endReached by mutableStateOf(false)
        private set
    var filter by mutableStateOf(CallFilter.ALL)
        private set
    var sort by mutableStateOf(CallSort.NEWEST)
        private set
    var filteredCount by mutableStateOf(0)
        private set

    init {
        viewModelScope.launch { repository.version.drop(1).collect { reload() } }
    }

    fun open(target: Screen) {
        screen = target
    }

    fun lock() {
        unlocked = false
        screen = Screen.Home
        calls = emptyList()
        endReached = false
        filter = CallFilter.ALL
        sort = CallSort.NEWEST
    }

    /** Called when the app comes to the front and after a permission answer. */
    fun checkAccess() {
        canReadCalls = getApplication<Application>().canReadCalls()
        if (canReadCalls) CallSyncJob.schedule(getApplication())
        refresh()
    }

    suspend fun createPassword(password: String): Boolean {
        // Never replaces an existing password: that needs the current one.
        if (passwords.isSet || !withContext(Dispatchers.Default) { passwords.set(password) }) return false
        hasPassword = true
        unlocked = true
        refresh()
        return true
    }

    suspend fun unlock(password: String): Boolean {
        if (!withContext(Dispatchers.Default) { passwords.matches(password) }) return false
        unlocked = true
        refresh()
        return true
    }

    enum class ChangeResult { CHANGED, WRONG_PASSWORD, NOT_SAVED }

    suspend fun changePassword(current: String, new: String): ChangeResult = withContext(Dispatchers.Default) {
        when {
            !passwords.matches(current) -> ChangeResult.WRONG_PASSWORD
            passwords.set(new) -> ChangeResult.CHANGED
            else -> ChangeResult.NOT_SAVED
        }
    }

    /** Writes the stored calls in [start, endExclusive) to [uri] as CSV, and returns how many. */
    suspend fun writeCsv(uri: Uri, start: Long, endExclusive: Long): Int = withContext(Dispatchers.IO) {
        val calls = repository.between(start, endExclusive)
        val text = buildCsv(calls, ZoneId.systemDefault())
        val resolver = getApplication<Application>().contentResolver
        (resolver.openOutputStream(uri) ?: throw IOException("Couldn’t open the file."))
            .use { it.write(text.toByteArray()) }
        calls.size
    }

    fun changeFilter(value: CallFilter) {
        if (value != filter) { filter = value; reloadFromTop() }
    }

    fun changeSort(value: CallSort) {
        if (value != sort) { sort = value; reloadFromTop() }
    }

    /** Statistics for the stored calls over the inclusive day range [from]..[to]. */
    suspend fun statistics(from: LocalDate, to: LocalDate): Stats = withContext(Dispatchers.IO) {
        val zone = ZoneId.systemDefault()
        val start = from.atStartOfDay(zone).toInstant().toEpochMilli()
        val endExclusive = to.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        repository.statistics(start, endExclusive, from, to, zone)
    }

    private fun reloadFromTop() {
        viewModelScope.launch { reload(fromTop = true) }
    }

    fun loadMore() {
        viewModelScope.launch {
            listLock.withLock {
                if (!unlocked || endReached) return@withLock
                val offset = calls.size
                val page = withContext(Dispatchers.IO) { repository.page(filter, sort, offset, PAGE_SIZE) }
                if (!unlocked || calls.size != offset) return@withLock
                calls = calls + page
                endReached = page.size < PAGE_SIZE
            }
        }
    }

    private fun refresh() {
        if (!unlocked || !canReadCalls) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.sync() }
            reload()
        }
    }

    /** Re-reads the current filter and sort from the top, keeping the number of rows already shown. */
    private suspend fun reload(fromTop: Boolean = false) = listLock.withLock {
        if (!unlocked) return@withLock
        val limit = if (fromTop) PAGE_SIZE else maxOf(PAGE_SIZE, calls.size)
        val f = filter; val srt = sort
        val fresh = withContext(Dispatchers.IO) { repository.page(f, srt, 0, limit) }
        val total = withContext(Dispatchers.IO) { repository.count(f) }
        if (!unlocked || f != filter || srt != sort) return@withLock
        calls = fresh
        endReached = fresh.size >= total
        filteredCount = total
    }

    companion object {
        const val PAGE_SIZE = 20
    }
}
