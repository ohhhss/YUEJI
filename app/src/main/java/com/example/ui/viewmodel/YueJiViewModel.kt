package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.UserPreferences
import com.example.data.model.BackupFrequency
import com.example.data.model.BookFilterState
import com.example.data.model.BookRecord
import com.example.data.model.BookSortOption
import com.example.data.model.CoverOrientation
import com.example.data.model.CoverType
import com.example.data.model.DatabaseHealthInfo
import com.example.data.model.ImportMode
import com.example.data.model.ImportPreview
import com.example.data.model.LocalBackupSummary
import com.example.data.model.QuoteRecord
import com.example.data.model.ReadingInsights
import com.example.data.model.ReadingStatus
import com.example.data.model.ShelfLayoutMode
import com.example.data.model.StatusEvaluation
import com.example.data.model.ThemeMode
import com.example.data.model.TimeRangeFilter
import com.example.data.model.TimelineEventRecord
import com.example.data.repository.YueJiRepository
import com.example.data.screenshot.ScreenshotBookDraft
import com.example.ui.theme.CoverColorPalette
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class BookshelfUiState(
    val allBooksCount: Int = 0,
    val filteredBooks: List<BookRecord> = emptyList(),
    val availablePlatforms: List<String> = emptyList(),
    val availableTags: List<String> = emptyList(),
    val filter: BookFilterState = BookFilterState(),
    val layoutMode: ShelfLayoutMode = ShelfLayoutMode.GRID,
    val defaultCoverOrientation: CoverOrientation = CoverOrientation.VERTICAL,
    val isLoaded: Boolean = false
)

data class StudioUiState(
    val preferences: UserPreferences = UserPreferences(),
    val dbHealth: DatabaseHealthInfo = DatabaseHealthInfo(),
    val backupSummary: LocalBackupSummary = LocalBackupSummary(),
    val isBusy: Boolean = false,
    val pendingImportPreview: ImportPreview? = null,
    val isWeReadSyncing: Boolean = false,
    val weReadSyncStatusText: String? = null
)

data class ScreenshotImportUiState(
    val isRecognizing: Boolean = false,
    val draftVersion: Long = 0L,
    val draft: ScreenshotBookDraft? = null,
    val shouldOpenQuickAdd: Boolean = false
)

class YueJiViewModel(application: Application) : AndroidViewModel(application) {

    val repository: YueJiRepository = YueJiRepository.create(application)

    private val _filterState = MutableStateFlow(BookFilterState())
    private val _dbHealth = MutableStateFlow(DatabaseHealthInfo())
    private val _backupSummary = MutableStateFlow(LocalBackupSummary())
    private val _isStudioBusy = MutableStateFlow(false)
    private val _pendingImportPreview = MutableStateFlow<ImportPreview?>(null)
    private val _isWeReadSyncing = MutableStateFlow(false)
    private val _weReadSyncStatusText = MutableStateFlow<String?>(null)
    private val _screenshotImportState = MutableStateFlow(ScreenshotImportUiState())
    val screenshotImportState: StateFlow<ScreenshotImportUiState> = _screenshotImportState

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _shareFileEvents = MutableSharedFlow<File>(extraBufferCapacity = 2)
    val shareFileEvents: SharedFlow<File> = _shareFileEvents.asSharedFlow()

    val preferencesState: StateFlow<UserPreferences> = repository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences()
    )

    val bookshelfState: StateFlow<BookshelfUiState> = combine(
        repository.allBooksFlow,
        _filterState,
        repository.preferencesFlow
    ) { books, filter, prefs ->
        val filtered = repository.applyFilters(books, filter)
        val platforms = books.map { it.platform }.distinct().sorted()
        val tags = books.flatMap { it.tags }.distinct().sorted()
        BookshelfUiState(
            allBooksCount = books.size,
            filteredBooks = filtered,
            availablePlatforms = platforms,
            availableTags = tags,
            filter = filter,
            layoutMode = prefs.shelfLayoutMode,
            defaultCoverOrientation = prefs.defaultCoverOrientation,
            isLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BookshelfUiState()
    )

    val insightsState: StateFlow<ReadingInsights> = repository.allBooksFlow
        .map { books -> repository.computeInsights(books) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ReadingInsights()
        )

    private val _weReadSyncProgressFlow = combine(
        _isWeReadSyncing,
        _weReadSyncStatusText
    ) { syncing, statusText -> syncing to statusText }

    val studioState: StateFlow<StudioUiState> = combine(
        combine(
            repository.preferencesFlow,
            _dbHealth,
            _backupSummary,
            _isStudioBusy,
            _pendingImportPreview
        ) { prefs, health, summary, busy, importPreview ->
            StudioUiState(
                preferences = prefs,
                dbHealth = health,
                backupSummary = summary,
                isBusy = busy,
                pendingImportPreview = importPreview
            )
        },
        _weReadSyncProgressFlow
    ) { base, (syncing, statusText) ->
        base.copy(
            isWeReadSyncing = syncing,
            weReadSyncStatusText = statusText
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StudioUiState()
    )

    init {
        refreshSystemDiagnostics()
        viewModelScope.launch {
            runCatching {
                val ran = repository.runAutoBackupIfDue(force = false)
                if (ran) {
                    _backupSummary.value = repository.getLocalBackupSummary()
                }
            }
        }
    }

    fun observeBook(bookId: Long): Flow<BookRecord?> = repository.observeBook(bookId)

    fun resolveCoverFile(fileName: String?): File? = repository.coverStore.getCoverFile(fileName)

    fun refreshSystemDiagnostics() {
        viewModelScope.launch {
            _dbHealth.value = repository.checkDatabaseHealth()
            _backupSummary.value = repository.getLocalBackupSummary()
        }
    }

    // --- Search & Multi-Dimension Intersection Filters ---

    fun updateSearchQuery(query: String) {
        _filterState.update { it.copy(query = query) }
    }

    fun updateFilterState(newFilter: BookFilterState) {
        _filterState.value = newFilter
    }

    fun clearAllFilters() {
        _filterState.update {
            BookFilterState(sortOption = it.sortOption)
        }
    }

    fun removePlatformFilter(platform: String) {
        _filterState.update { it.copy(platforms = it.platforms - platform) }
    }

    fun removeStatusFilter(status: ReadingStatus) {
        _filterState.update { it.copy(statuses = it.statuses - status) }
    }

    fun removeEvaluationFilter(evaluation: StatusEvaluation) {
        _filterState.update { it.copy(evaluations = it.evaluations - evaluation) }
    }

    fun removeTagFilter(tag: String) {
        _filterState.update { it.copy(tags = it.tags - tag) }
    }

    fun clearRatingFilter() {
        _filterState.update { it.copy(minRating = null) }
    }

    fun clearTimeRangeFilter() {
        _filterState.update { it.copy(timeRange = TimeRangeFilter.ALL) }
    }

    fun updateSortOption(option: BookSortOption) {
        _filterState.update { it.copy(sortOption = option) }
    }

    fun toggleShelfLayoutMode() {
        viewModelScope.launch {
            val next = if (preferencesState.value.shelfLayoutMode == ShelfLayoutMode.GRID) {
                ShelfLayoutMode.LIST
            } else {
                ShelfLayoutMode.GRID
            }
            repository.setShelfLayoutMode(next)
        }
    }

    // --- Book, Timeline & Quote CRUD ---

    fun quickAddBook(
        title: String,
        author: String,
        platform: String,
        status: ReadingStatus,
        statusEvaluation: StatusEvaluation,
        stateNote: String,
        initialQuote: String,
        recordDate: Long,
        coverType: CoverType,
        coverColorKey: String,
        coverOrientation: CoverOrientation,
        pickedPhotoUri: Uri?,
        croppedCoverFile: File? = null,
        onSaved: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val importedFileName = try {
                if (coverType == CoverType.IMAGE) {
                    when {
                        pickedPhotoUri != null -> repository.importCoverPhoto(pickedPhotoUri)
                        croppedCoverFile != null -> repository.importCoverFromFile(croppedCoverFile)
                        else -> null
                    }
                } else null
            } finally {
                if (croppedCoverFile != null) {
                    runCatching { repository.cleanupTempScreenshotCover(croppedCoverFile) }
                }
            }

            val resolvedCoverType = if (importedFileName != null) CoverType.IMAGE else CoverType.SOLID
            val newBook = BookRecord(
                title = title,
                author = author,
                platform = platform,
                status = status,
                statusEvaluation = statusEvaluation,
                mood = statusEvaluation.toLegacyMood(),
                coverType = resolvedCoverType,
                coverColorKey = coverColorKey.ifBlank { CoverColorPalette.random().key },
                coverOrientation = coverOrientation,
                coverImageFileName = importedFileName
            )
            val id = repository.insertBookWithInitials(
                book = newBook,
                recordDate = recordDate,
                initialStateNote = stateNote,
                initialQuoteContent = initialQuote
            )
            _screenshotImportState.value = ScreenshotImportUiState()
            _snackbarEvents.tryEmit("已将《${title.trim()}》收入书架并记入时间线")
            onSaved(id)
            triggerLightAutoBackupAndRefresh()
        }
    }

    // --- Offline Screenshot Book Recognition ---

    fun recognizeScreenshot(uri: Uri, openQuickAddSheet: Boolean = false) {
        if (!uri.scheme.equals("content", ignoreCase = true)) {
            _snackbarEvents.tryEmit("暂不支持读取该图片来源，请通过系统相册或分享选择截图")
            return
        }
        val previousCrop = _screenshotImportState.value.draft?.croppedCoverFile
        _screenshotImportState.update { state ->
            state.copy(
                isRecognizing = true,
                shouldOpenQuickAdd = state.shouldOpenQuickAdd || openQuickAddSheet
            )
        }
        viewModelScope.launch {
            runCatching {
                repository.recognizeBookScreenshot(uri)
            }.onSuccess { draft ->
                if (previousCrop != null && previousCrop != draft.croppedCoverFile) {
                    runCatching { repository.cleanupTempScreenshotCover(previousCrop) }
                }
                _screenshotImportState.update { state ->
                    state.copy(
                        isRecognizing = false,
                        draftVersion = state.draftVersion + 1L,
                        draft = draft
                    )
                }
                if (draft.feedbackMessage.isNotBlank()) {
                    _snackbarEvents.tryEmit(draft.feedbackMessage)
                }
            }.onFailure { err ->
                _screenshotImportState.update { it.copy(isRecognizing = false) }
                _snackbarEvents.tryEmit("截图识别失败：${err.localizedMessage ?: "请重新选择截图"}")
            }
        }
    }

    fun consumeQuickAddOpenRequest() {
        _screenshotImportState.update { it.copy(shouldOpenQuickAdd = false) }
    }

    fun clearScreenshotImportState() {
        val tempCrop = _screenshotImportState.value.draft?.croppedCoverFile
        _screenshotImportState.value = ScreenshotImportUiState()
        if (tempCrop != null) {
            viewModelScope.launch {
                runCatching { repository.cleanupTempScreenshotCover(tempCrop) }
            }
        }
    }

    fun updateBook(updated: BookRecord, silent: Boolean = true) {
        viewModelScope.launch {
            repository.saveBook(updated)
            if (!silent) {
                _snackbarEvents.tryEmit("已保存修改")
            }
            triggerLightAutoBackupAndRefresh()
        }
    }

    fun recordStatusTransition(
        book: BookRecord,
        newStatus: ReadingStatus,
        newEvaluation: StatusEvaluation,
        noteForState: String,
        eventDate: Long
    ) {
        viewModelScope.launch {
            repository.transitionBookStatus(
                book = book,
                newStatus = newStatus,
                newEvaluation = newEvaluation,
                noteForState = noteForState,
                eventDate = eventDate
            )
            _snackbarEvents.tryEmit("已更新为「${newStatus.label} · ${newEvaluation.label}」并记入时间线")
            triggerLightAutoBackupAndRefresh()
        }
    }

    fun saveTimelineEvent(
        bookId: Long,
        existingEvent: TimelineEventRecord?,
        status: ReadingStatus,
        evaluation: StatusEvaluation,
        note: String,
        eventDate: Long
    ) {
        viewModelScope.launch {
            val target = existingEvent?.copy(
                status = status,
                evaluation = evaluation,
                note = note,
                eventDate = eventDate
            ) ?: TimelineEventRecord(
                bookId = bookId,
                status = status,
                evaluation = evaluation,
                note = note,
                eventDate = eventDate
            )
            repository.saveTimelineEvent(bookId, target)
            _snackbarEvents.tryEmit(if (existingEvent == null) "已补记一条时间线节点" else "已更新时间线节点")
            triggerLightAutoBackupAndRefresh()
        }
    }

    fun deleteTimelineEvent(bookId: Long, eventId: Long) {
        viewModelScope.launch {
            repository.deleteTimelineEvent(bookId, eventId)
            _snackbarEvents.tryEmit("已删除该时间线节点")
        }
    }

    fun updateBookCoverPhoto(book: BookRecord, photoUri: Uri) {
        viewModelScope.launch {
            val fileName = repository.importCoverPhoto(photoUri)
            if (fileName == null) {
                _snackbarEvents.tryEmit("图片读取失败，请重新选择")
                return@launch
            }
            val oldFile = book.coverImageFileName
            repository.saveBook(
                book.copy(
                    coverType = CoverType.IMAGE,
                    coverImageFileName = fileName
                )
            )
            if (oldFile != null && oldFile != fileName) {
                repository.removeCoverPhoto(oldFile)
            }
            _snackbarEvents.tryEmit("已更新本地封面图")
            refreshSystemDiagnostics()
        }
    }

    fun switchBookToSolidCover(
        book: BookRecord,
        colorKey: String,
        orientation: CoverOrientation
    ) {
        viewModelScope.launch {
            val oldFile = book.coverImageFileName
            repository.saveBook(
                book.copy(
                    coverType = CoverType.SOLID,
                    coverColorKey = colorKey,
                    coverOrientation = orientation,
                    coverImageFileName = null
                )
            )
            if (oldFile != null) {
                repository.removeCoverPhoto(oldFile)
            }
            refreshSystemDiagnostics()
        }
    }

    fun deleteBook(book: BookRecord, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteBook(book)
            _snackbarEvents.tryEmit("已移出《${book.title}》")
            onDeleted()
            refreshSystemDiagnostics()
        }
    }

    fun saveQuote(
        bookId: Long,
        existingQuote: QuoteRecord?,
        content: String,
        chapterRef: String,
        thought: String
    ) {
        if (content.isBlank()) return
        viewModelScope.launch {
            val target = existingQuote?.copy(
                content = content,
                chapterRef = chapterRef,
                thought = thought
            ) ?: QuoteRecord(
                bookId = bookId,
                content = content,
                chapterRef = chapterRef,
                thought = thought
            )
            repository.addOrUpdateQuote(bookId, target)
            _snackbarEvents.tryEmit(if (existingQuote == null) "已摘录一条金句" else "已更新金句")
            triggerLightAutoBackupAndRefresh()
        }
    }

    fun deleteQuote(bookId: Long, quoteId: Long) {
        viewModelScope.launch {
            repository.deleteQuote(bookId, quoteId)
            _snackbarEvents.tryEmit("已删除该条金句")
        }
    }

    // --- Studio Preferences & Three-Layer Local Anti-Loss ---

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setDefaultCoverOrientation(orientation: CoverOrientation) {
        viewModelScope.launch { repository.setDefaultCoverOrientation(orientation) }
    }

    fun setShelfLayoutMode(mode: ShelfLayoutMode) {
        viewModelScope.launch { repository.setShelfLayoutMode(mode) }
    }

    fun setBackupFrequency(frequency: BackupFrequency) {
        viewModelScope.launch {
            repository.setBackupFrequency(frequency)
            _snackbarEvents.tryEmit("已切换为：${frequency.label}")
        }
    }

    fun bindSafBackupFolder(uri: Uri, folderLabel: String) {
        viewModelScope.launch {
            repository.setSafBackupTree(uri.toString(), folderLabel)
            _snackbarEvents.tryEmit("已绑定自动备份目录：$folderLabel")
        }
    }

    fun clearSafBackupFolder() {
        viewModelScope.launch {
            repository.setSafBackupTree(null, null)
            _snackbarEvents.tryEmit("已取消外部目录绑定，继续保留内部安全备份")
        }
    }

    fun runManualBackupSnapshotNow() {
        viewModelScope.launch {
            _isStudioBusy.value = true
            runCatching {
                repository.runAutoBackupIfDue(force = true)
            }.onSuccess {
                refreshSystemDiagnostics()
                _snackbarEvents.tryEmit("已生成最新 JSON + ZIP 一致性快照备份")
            }.onFailure {
                _snackbarEvents.tryEmit("快照备份失败：${it.localizedMessage ?: "未知错误"}")
            }
            _isStudioBusy.value = false
        }
    }

    fun exportFullZipToUri(uri: Uri) {
        viewModelScope.launch {
            _isStudioBusy.value = true
            runCatching {
                repository.exportZipToUri(uri)
            }.onSuccess { count ->
                _snackbarEvents.tryEmit("已导出全量 ZIP 档案（共 $count 本书，含 JSON、时间线与 Markdown）")
            }.onFailure {
                _snackbarEvents.tryEmit("导出失败：${it.localizedMessage ?: "无法写入文件"}")
            }
            _isStudioBusy.value = false
        }
    }

    fun exportJsonToUri(uri: Uri) {
        viewModelScope.launch {
            _isStudioBusy.value = true
            runCatching {
                repository.exportJsonToUri(uri)
            }.onSuccess { count ->
                _snackbarEvents.tryEmit("已导出 JSON 数据（共 $count 本书）")
            }.onFailure {
                _snackbarEvents.tryEmit("导出失败：${it.localizedMessage ?: "无法写入文件"}")
            }
            _isStudioBusy.value = false
        }
    }

    fun prepareBackupForSystemShare() {
        viewModelScope.launch {
            _isStudioBusy.value = true
            runCatching {
                repository.createShareableBackupZip()
            }.onSuccess { file ->
                _shareFileEvents.tryEmit(file)
            }.onFailure {
                _snackbarEvents.tryEmit("准备分享包失败：${it.localizedMessage ?: "未知错误"}")
            }
            _isStudioBusy.value = false
        }
    }

    fun inspectImportUri(uri: Uri, displayName: String) {
        viewModelScope.launch {
            _isStudioBusy.value = true
            val result = repository.inspectImportFile(uri, displayName)
            result.onSuccess { preview ->
                _pendingImportPreview.value = preview
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "无法解析所选备份文件")
            }
            _isStudioBusy.value = false
        }
    }

    fun dismissImportPreview() {
        val preview = _pendingImportPreview.value
        _pendingImportPreview.value = null
        val tempPath = preview?.extractedCoverDirPath ?: return
        viewModelScope.launch {
            runCatching { repository.cleanupImportTempDir(tempPath) }
        }
    }

    fun confirmImport(mode: ImportMode) {
        val preview = _pendingImportPreview.value ?: return
        _pendingImportPreview.value = null
        viewModelScope.launch {
            _isStudioBusy.value = true
            runCatching {
                repository.executeImport(preview, mode)
            }.onSuccess { (books, quotes) ->
                refreshSystemDiagnostics()
                _snackbarEvents.tryEmit("导入完成：已处理 $books 本书、$quotes 条金句")
            }.onFailure { err ->
                _snackbarEvents.tryEmit("导入失败：${err.localizedMessage ?: "未知错误"}")
            }
            _isStudioBusy.value = false
        }
    }

    // --- WeRead Official API Gateway Sync ---

    fun saveWeReadApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            _snackbarEvents.tryEmit("请先粘贴微信读书 API Key")
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.saveWeReadApiKey(trimmed)
            }.onSuccess {
                _snackbarEvents.tryEmit("已通过本机密钥库加密保存微信读书 API Key")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "API Key 保存失败")
            }
        }
    }

    fun clearWeReadApiKey() {
        viewModelScope.launch {
            repository.clearWeReadApiKey()
            _snackbarEvents.tryEmit("已清除本机保存的微信读书 API Key")
        }
    }

    fun setWeReadSyncNotes(enabled: Boolean) {
        viewModelScope.launch { repository.setWeReadSyncNotes(enabled) }
    }

    fun setWeReadSyncCovers(enabled: Boolean) {
        viewModelScope.launch { repository.setWeReadSyncCovers(enabled) }
    }

    fun setWeReadIncludeSecretBooks(enabled: Boolean) {
        viewModelScope.launch { repository.setWeReadIncludeSecretBooks(enabled) }
    }

    fun syncFromWeRead() {
        if (_isWeReadSyncing.value) return
        viewModelScope.launch {
            _isWeReadSyncing.value = true
            _weReadSyncStatusText.value = "正在连接微信读书…"
            runCatching {
                repository.syncFromWeRead { progress ->
                    _weReadSyncStatusText.value = progress
                }
            }.onSuccess { result ->
                triggerLightAutoBackupAndRefresh()
                val msg = if (result.totalFetchedBooks == 0) {
                    "连接成功，当前书架暂无可同步的书目"
                } else {
                    buildString {
                        append("微信读书同步完成：共 ${result.totalFetchedBooks} 本书")
                        if (result.addedQuotes > 0) append("，新增 ${result.addedQuotes} 条金句/想法")
                        if (result.downloadedCovers > 0) append("，保存 ${result.downloadedCovers} 张封面")
                    }
                }
                _snackbarEvents.tryEmit(msg)
            }.onFailure { err ->
                _snackbarEvents.tryEmit("同步失败：${err.localizedMessage ?: "请检查网络连接或 API Key"}")
            }
            _weReadSyncStatusText.value = null
            _isWeReadSyncing.value = false
        }
    }

    private fun triggerLightAutoBackupAndRefresh() {
        viewModelScope.launch {
            runCatching { repository.runAutoBackupIfDue(force = false) }
            refreshSystemDiagnostics()
        }
    }
}
