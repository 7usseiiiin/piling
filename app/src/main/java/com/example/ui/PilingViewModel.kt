package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.export.PdfReportGenerator
import com.example.data.export.PhoneStorageManager
import com.example.data.export.SlopeSpreadsheetCodec
import com.example.data.local.PilingDatabase
import com.example.data.local.PilingRepository
import com.example.data.local.PreferencesStore
import com.example.data.local.ReportSnapshotEntity
import com.example.data.local.SavedFileEntity
import com.example.data.local.UndoSnapshot
import com.example.domain.model.AppSettings
import com.example.domain.model.BlockDashboardMetrics
import com.example.domain.model.CenterSlopeActual
import com.example.domain.model.CustomCommentType
import com.example.domain.model.DistMoveNote
import com.example.domain.model.DistanceLimit
import com.example.domain.model.LineDistMeasurement
import com.example.domain.model.NoteType
import com.example.domain.model.PileNotes
import com.example.domain.model.PilingConstants
import com.example.domain.model.PilingMath
import com.example.domain.model.PointCoord
import com.example.domain.model.ReportAppearanceConfig
import com.example.domain.model.ReportMode
import com.example.domain.model.SiteDirections
import com.example.domain.model.SlopeRowData
import com.example.ui.theme.stringsFor
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UiEvent {
  data class Toast(val message: String, val isError: Boolean = false, val canUndo: Boolean = false) :
    UiEvent
  data class OpenWhatsApp(val text: String) : UiEvent
  data class ShareText(val text: String) : UiEvent
  data class CopyText(val text: String) : UiEvent
}

@Immutable
data class PilingUiState(
  val settings: AppSettings = AppSettings(),
  val rowCommentCounts: List<Int> = listOf(0, 0, 0, 0),
  val currentRowCells: Map<PointCoord, PileNotes> = emptyMap(),
  val currentRowActualSlopes: Map<Int, CenterSlopeActual> = emptyMap(),
  val blockCommentCounts: Map<String, Int> = emptyMap(),
  val currentSlopeRow: SlopeRowData? = null,
  val importedBlocksCount: Int = 0,
  val totalCommentCellsCount: Int = 0,
  val usedBlocksCount: Int = 0,
  val savedFiles: List<SavedFileEntity> = emptyList(),
  val savedReports: List<ReportSnapshotEntity> = emptyList(),
  val totalReportsCount: Int = 0,
  val completedProjectsTodayCount: Int = 0,
  val dashboardMetrics: BlockDashboardMetrics = BlockDashboardMetrics(),
  val activeFilter: NoteType? = null,
  val activeCustomFilterId: String? = null,
  val penMode: Boolean = false,
  val penType: NoteType = NoteType.AUGER,
  val penCustomId: String? = null,
  val multiSelectMode: Boolean = false,
  val selectedPoints: Set<PointCoord> = emptySet(),
  val canUndo: Boolean = false,
  val isSettingsLoaded: Boolean = false,
  val hasExplicitStorageGrant: Boolean = false,
  val storageFolderLabel: String = "Downloads/PilingNotes",
)

@OptIn(ExperimentalCoroutinesApi::class)
class PilingViewModel(application: Application) : AndroidViewModel(application) {
  private val db = PilingDatabase.getInstance(application)
  private val prefs = PreferencesStore(application)
  private val repository = PilingRepository(db.pilingDao(), prefs)
  private val storage = PhoneStorageManager(application)
  private val pdfGenerator = PdfReportGenerator(application)

  private val activeFilterFlow = MutableStateFlow<NoteType?>(null)
  private val activeCustomFilterFlow = MutableStateFlow<String?>(null)
  private val penModeFlow = MutableStateFlow(false)
  private val penTypeFlow = MutableStateFlow(NoteType.AUGER)
  private val penCustomIdFlow = MutableStateFlow<String?>(null)
  private val multiSelectFlow = MutableStateFlow(false)
  private val selectedPointsFlow = MutableStateFlow<Set<PointCoord>>(emptySet())
  private val undoStack = ArrayDeque<UndoSnapshot>()
  private val canUndoFlow = MutableStateFlow(false)
  private val storagePermTickFlow = MutableStateFlow(0)
  private var autoBackupJob: Job? = null
  private var previewJob: Job? = null

  private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
  val events = _events.asSharedFlow()

  private val _scrollToLineEvents = MutableSharedFlow<Int>(extraBufferCapacity = 4)
  val scrollToLineEvents = _scrollToLineEvents.asSharedFlow()

  private val _previewBitmaps = MutableStateFlow<List<Bitmap>>(emptyList())
  val previewBitmaps: StateFlow<List<Bitmap>> = _previewBitmaps

  private val _isBusyPreview = MutableStateFlow(false)
  val isBusyPreview: StateFlow<Boolean> = _isBusyPreview

  private val _isBusyExport = MutableStateFlow(false)
  val isBusyExport: StateFlow<Boolean> = _isBusyExport

  private val activeBlockFlow =
    repository.settingsFlow.map { it.activeBlock }.distinctUntilChanged()

  private val blockStatsBundleFlow =
    activeBlockFlow
      .flatMapLatest { blk -> repository.observeBlockCells(blk) }
      .mapLatest { blockCells ->
        val counts = listOf(
          0,
          blockCells[1]?.values?.count { !it.isCompletelyEmpty() } ?: 0,
          blockCells[2]?.values?.count { !it.isCompletelyEmpty() } ?: 0,
          blockCells[3]?.values?.count { !it.isCompletelyEmpty() } ?: 0,
        )
        BlockStatsBundle(
          blockCells = blockCells,
          rowCounts = counts,
        )
      }
      .flowOn(Dispatchers.Default)

  private val blockActualsFlow =
    activeBlockFlow.flatMapLatest { blk -> repository.observeBlockActualSlopes(blk) }

  private fun startOfTodayMillis(): Long =
    java.util.Calendar.getInstance().apply {
      set(java.util.Calendar.HOUR_OF_DAY, 0)
      set(java.util.Calendar.MINUTE, 0)
      set(java.util.Calendar.SECOND, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis

  private val reportStatsFlow =
    combine(
      repository.savedFilesFlow,
      repository.reportSnapshotsFlow,
      repository.totalReportsCountFlow,
      repository.observeCompletedProjectsTodayCount(startOfTodayMillis()),
    ) { savedFiles, savedReports, totalReports, completedToday ->
      ReportDashboardBundle(
        savedFiles = savedFiles,
        savedReports = savedReports,
        totalReports = totalReports,
        completedToday = completedToday,
      )
    }

  private val storageStatsFlow =
    combine(
      repository.importedBlocksCountFlow,
      repository.totalCommentCellsFlow,
      repository.usedBlocksCountFlow,
      repository.blockCommentCountsFlow,
      reportStatsFlow,
    ) { arr ->
      val reportBundle = arr[4] as ReportDashboardBundle
      @Suppress("UNCHECKED_CAST")
      Quad(
        importedBlocks = arr[0] as Int,
        totalComments = arr[1] as Int,
        usedBlocks = arr[2] as Int,
        blockCounts = arr[3] as Map<String, Int>,
        savedFiles = reportBundle.savedFiles,
        savedReports = reportBundle.savedReports,
        totalReportsCount = reportBundle.totalReports,
        completedProjectsTodayCount = reportBundle.completedToday,
      )
    }

  private val interactionFlow =
    combine(
      activeFilterFlow,
      activeCustomFilterFlow,
      penModeFlow,
      penTypeFlow,
      penCustomIdFlow,
      multiSelectFlow,
      selectedPointsFlow,
      canUndoFlow,
    ) { arr ->
      InteractionState(
        filter = arr[0] as NoteType?,
        customFilterId = arr[1] as String?,
        pen = arr[2] as Boolean,
        penType = arr[3] as NoteType,
        penCustomId = arr[4] as String?,
        multi = arr[5] as Boolean,
        selected = @Suppress("UNCHECKED_CAST") (arr[6] as Set<PointCoord>),
        canUndo = arr[7] as Boolean,
      )
    }

  val uiState: StateFlow<PilingUiState> =
    combine(
        repository.settingsFlow,
        blockStatsBundleFlow,
        blockActualsFlow,
        repository.mergedSlopesFlow,
        storageStatsFlow,
        interactionFlow,
        storagePermTickFlow,
      ) { arr ->
        val settings = arr[0] as AppSettings
        val blockBundle = arr[1] as BlockStatsBundle
        val blockCells = blockBundle.blockCells
        @Suppress("UNCHECKED_CAST")
        val blockActuals = arr[2] as Map<Int, Map<Int, CenterSlopeActual>>
        @Suppress("UNCHECKED_CAST")
        val mergedSlopes = arr[3] as Map<String, Map<Int, SlopeRowData>>
        val stats = arr[4] as Quad
        val inter = arr[5] as InteractionState
        val visibleRowCounts =
          (0..PilingConstants.ROWS).map { row ->
            blockCells[row]?.entries?.count { (coord, notes) ->
              settings.isLineVisible(coord.line) && !notes.isCompletelyEmpty()
            } ?: 0
          }

        PilingUiState(
          settings = settings,
          rowCommentCounts = visibleRowCounts,
          currentRowCells = blockCells[settings.activeRow].orEmpty(),
          currentRowActualSlopes = blockActuals[settings.activeRow].orEmpty(),
          blockCommentCounts = stats.blockCounts,
          currentSlopeRow = mergedSlopes[settings.activeBlock]?.get(settings.activeRow),
          importedBlocksCount = stats.importedBlocks,
          totalCommentCellsCount = stats.totalComments,
          usedBlocksCount = stats.usedBlocks,
          savedFiles = stats.savedFiles,
          savedReports = stats.savedReports,
          totalReportsCount = stats.totalReportsCount,
          completedProjectsTodayCount = stats.completedProjectsTodayCount,
          dashboardMetrics =
            PilingMath.computeBlockDashboardMetrics(
              blockCells,
              settings.centerByRow,
              settings.visibleExteriorLines,
            ),
          activeFilter = inter.filter,
          activeCustomFilterId = inter.customFilterId,
          penMode = inter.pen,
          penType = inter.penType,
          penCustomId = inter.penCustomId,
          multiSelectMode = inter.multi,
          selectedPoints = inter.selected,
          canUndo = inter.canUndo,
          isSettingsLoaded = true,
          hasExplicitStorageGrant = storage.hasExplicitStorageGrant(settings.storageTreeUri),
          storageFolderLabel =
            storage.getFolderDisplayName(settings.storageTreeUri, language = settings.language),
        )
      }
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PilingUiState())

  private data class BlockStatsBundle(
    val blockCells: Map<Int, Map<PointCoord, PileNotes>>,
    val rowCounts: List<Int>,
  )

  private data class ReportDashboardBundle(
    val savedFiles: List<SavedFileEntity>,
    val savedReports: List<ReportSnapshotEntity>,
    val totalReports: Int,
    val completedToday: Int,
  )

  private data class Quad(
    val importedBlocks: Int,
    val totalComments: Int,
    val usedBlocks: Int,
    val blockCounts: Map<String, Int>,
    val savedFiles: List<SavedFileEntity>,
    val savedReports: List<ReportSnapshotEntity>,
    val totalReportsCount: Int,
    val completedProjectsTodayCount: Int,
  )

  private data class InteractionState(
    val filter: NoteType?,
    val customFilterId: String?,
    val pen: Boolean,
    val penType: NoteType,
    val penCustomId: String?,
    val multi: Boolean,
    val selected: Set<PointCoord>,
    val canUndo: Boolean,
  )

  private suspend fun emitToast(
    source: String,
    vararg args: Any?,
    isError: Boolean = false,
    canUndo: Boolean = false,
  ) {
    val strings = stringsFor(uiState.value.settings.language)
    _events.emit(UiEvent.Toast(strings.format(source, *args), isError, canUndo))
  }

  private fun reportModeLabel(mode: ReportMode, language: String): String = mode.label(language)

  private fun scopeLabel(row: Int, language: String): String =
    stringsFor(language).format("Row %d", row)

  private fun localizedSiteSummary(directions: SiteDirections, linePrefix: String, language: String): String {
    val line1 = if (language == "en") directions.dirLabelEn(directions.normalizedLine1Dir) else directions.line1LabelAr()
    val pile1 = if (language == "en") directions.dirLabelEn(directions.normalizedPile1Dir) else directions.pile1LabelAr()
    return "${linePrefix}1 $line1 · P1 $pile1"
  }

  private fun resolveReportTitle(config: ReportAppearanceConfig): String =
    config.reportTitle.trim().ifEmpty { PdfReportGenerator.REPORT_BRAND_TITLE }

  private suspend fun pushUndoSnapshot() {
    val snap = repository.captureSnapshot()
    undoStack.addLast(snap)
    if (undoStack.size > 10) undoStack.removeFirst()
    canUndoFlow.value = undoStack.isNotEmpty()
  }

  fun undo() {
    viewModelScope.launch {
      val snap = undoStack.removeLastOrNull() ?: return@launch
      canUndoFlow.value = undoStack.isNotEmpty()
      repository.restoreSnapshot(snap)
      scheduleAutoPhoneBackup()
      emitToast("Undone")
    }
  }

  private fun scheduleAutoPhoneBackup(immediate: Boolean = false) {
    autoBackupJob?.cancel()
    autoBackupJob =
      viewModelScope.launch {
        if (!immediate) delay(1200)
        performAutoPhoneBackupNow(showToast = false)
      }
  }

  fun performAutoPhoneBackupNow(showToast: Boolean = false) {
    viewModelScope.launch {
      val s = uiState.value
      if (!s.settings.autoPhoneStorage) return@launch
      runCatching {
        val json =
          withContext(Dispatchers.IO) {
            repository.exportFullBackupJson(
              activeBlock = s.settings.activeBlock,
              activeRow = s.settings.activeRow,
              limits = s.settings.distanceLimits,
              exteriorLimits = s.settings.exteriorDistanceLimits,
              linePrefix = s.settings.linePrefix,
              reportAppearance = s.settings.reportAppearance,
              customCommentTypes = s.settings.customCommentTypes,
              noteTypeTitles = s.settings.noteTypeTitles,
              siteDirections = s.settings.siteDirections,
              centerByRow = s.settings.centerByRow,
              language = s.settings.language,
              hiddenReportNoteKeys = s.settings.hiddenReportNoteKeys,
              hiddenReportCustomIds = s.settings.hiddenReportCustomIds,
              autoMoveComments = s.settings.autoMoveComments,
              autoAdjustOnSave = s.settings.autoAdjustOnSave,
              slopeArrowFlip = s.settings.slopeArrowFlip,
              visibleRows = s.settings.visibleRows,
              visibleExteriorLines = s.settings.visibleExteriorLines,
              tJointLines = s.settings.tJointLines,
            )
          }
        val bytes = json.toByteArray(Charsets.UTF_8)
        val timeFmt = SimpleDateFormat("dd/MM HH:mm", Locale.US).format(Date())
        val stored =
          withContext(Dispatchers.IO) {
            storage.saveAutoBackupToPhone(
              bytes = bytes,
              block = s.settings.activeBlock,
              row = s.settings.activeRow,
              treeUriString = s.settings.storageTreeUri,
              formattedTime = timeFmt,
              language = s.settings.language,
            )
          }
        repository.replaceAutoBackupRecord(stored.fileEntity)
        repository.setLastAutoSaveAt(System.currentTimeMillis())
        stored
      }.onSuccess { stored ->
        if (showToast) {
          when {
            stored.savedToTreeFolder -> {
              val current = uiState.value.settings
              emitToast(
                "Automatic backup saved to: %s",
                storage.getFolderDisplayName(current.storageTreeUri, language = current.language),
              )
            }
            stored.savedToDownloads -> emitToast("Automatic backup saved to Downloads/PilingNotes")
            else -> emitToast("Automatic backup saved in app storage")
          }
        }
      }
    }
  }

  fun onFolderPermissionGranted(treeUri: Uri?) {
    viewModelScope.launch {
      if (treeUri == null) {
        repository.setStoragePromptDismissed(true)
        return@launch
      }
      runCatching {
        getApplication<Application>()
          .contentResolver
          .takePersistableUriPermission(
            treeUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
          )
      }
      repository.setStorageTreeUri(treeUri.toString())
      repository.setAutoPhoneStorage(true)
      repository.setStoragePromptDismissed(true)
      storagePermTickFlow.value += 1
      performAutoPhoneBackupNow(showToast = true)
    }
  }

  fun onLegacyStoragePermissionResult(granted: Boolean) {
    viewModelScope.launch {
      repository.setStoragePromptDismissed(true)
      repository.setAutoPhoneStorage(true)
      storagePermTickFlow.value += 1
      if (granted) {
        performAutoPhoneBackupNow(showToast = true)
      } else {
        performAutoPhoneBackupNow(showToast = false)
        emitToast("Saving will continue in app storage; you can grant permission from the menu later.")
      }
    }
  }

  fun dismissStoragePrompt(useDownloadsFallback: Boolean) {
    viewModelScope.launch {
      repository.setStoragePromptDismissed(true)
      if (useDownloadsFallback) {
        repository.setAutoPhoneStorage(true)
        performAutoPhoneBackupNow(showToast = true)
      }
    }
  }

  fun setAutoPhoneStorage(enabled: Boolean) {
    viewModelScope.launch {
      repository.setAutoPhoneStorage(enabled)
      if (enabled) {
        performAutoPhoneBackupNow(showToast = true)
      } else {
        emitToast("Automatic phone backup disabled")
      }
    }
  }

  fun selectBlock(block: String) {
    viewModelScope.launch {
      selectedPointsFlow.value = emptySet()
      repository.setActiveBlock(block)
    }
  }

  fun selectRow(row: Int) {
    viewModelScope.launch {
      selectedPointsFlow.value = emptySet()
      repository.setActiveRow(row)
    }
  }

  fun setRowVisible(row: Int, visible: Boolean) {
    viewModelScope.launch {
      val s = uiState.value.settings
      val next = if (visible) s.visibleRows + row else s.visibleRows - row
      if (next.isEmpty()) {
        emitToast("At least one row must remain visible", isError = true)
        return@launch
      }
      repository.setVisibleRows(next)
      if (s.activeRow !in next) {
        selectedPointsFlow.value = emptySet()
        repository.setActiveRow(next.min())
      }
    }
  }

  fun setAllRowsVisible(visible: Boolean) {
    viewModelScope.launch {
      val next =
        if (visible) setOf(1, 2, 3)
        else setOf(1)
      repository.setVisibleRows(next)
      if (uiState.value.settings.activeRow !in next) {
        selectedPointsFlow.value = emptySet()
        repository.setActiveRow(next.first())
      }
    }
  }

  fun setExteriorLineVisible(line: Int, visible: Boolean) {
    if (!PilingConstants.isExteriorLine(line)) return
    val current = uiState.value.settings.visibleExteriorLines
    updateVisibleExteriorLines(if (visible) current + line else current - line)
  }

  fun setAllExteriorLinesVisible(visible: Boolean) {
    updateVisibleExteriorLines(
      if (visible) PilingConstants.ALL_EXTERIOR_LINES else emptySet()
    )
  }

  private fun updateVisibleExteriorLines(lines: Set<Int>) {
    viewModelScope.launch {
      repository.setVisibleExteriorLines(lines)
      selectedPointsFlow.value =
        selectedPointsFlow.value.filterNot { coord ->
          PilingConstants.isExteriorLine(coord.line) && coord.line !in lines
        }.toSet()
      scheduleAutoPhoneBackup()
    }
  }

  fun setTJointLine(line: Int, selected: Boolean) {
    if (line !in 1..PilingConstants.LINES) return
    val current = uiState.value.settings.tJointLines
    updateTJointLines(if (selected) current + line else current - line)
  }

  fun setAllTJointLines(selected: Boolean) {
    updateTJointLines(if (selected) (1..PilingConstants.LINES).toSet() else emptySet())
  }

  private fun updateTJointLines(lines: Set<Int>) {
    viewModelScope.launch {
      repository.setTJointLines(lines)
      scheduleAutoPhoneBackup()
    }
  }

  fun setLinePrefix(rawPrefix: String) {
    val clean = PilingMath.normalizeLinePrefix(rawPrefix)
    viewModelScope.launch {
      repository.setLinePrefix(clean)
      scheduleAutoPhoneBackup()
      emitToast("Row prefix changed to %s", clean)
    }
  }

  fun setReportAppearance(config: ReportAppearanceConfig) {
    viewModelScope.launch {
      repository.setReportAppearance(config)
      scheduleAutoPhoneBackup()
      emitToast("Colors and titles saved and applied")
    }
  }

  fun setSiteDirections(directions: SiteDirections) {
    val normalized =
      SiteDirections(
        line1Dir = directions.normalizedLine1Dir,
        pile1Dir = directions.normalizedPile1Dir,
      )
    viewModelScope.launch {
      repository.setSiteDirections(normalized)
      scheduleAutoPhoneBackup()
      val settings = uiState.value.settings
      emitToast(
        "Site directions updated (%s)",
        localizedSiteSummary(normalized, settings.linePrefix, settings.language),
      )
    }
  }

  fun setFilter(type: NoteType?) {
    activeCustomFilterFlow.value = null
    activeFilterFlow.value = type
  }

  fun setCustomFilter(customId: String?) {
    activeFilterFlow.value = null
    activeCustomFilterFlow.value = customId
  }

  fun addCustomCommentType(name: String, symbol: String, colorHex: String) {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return
    val cleanSymbol = symbol.trim().ifEmpty { "★" }.take(2)
    val cleanColor = PilingMath.normalizeHexColor(colorHex, "#0EA5E9")
    viewModelScope.launch {
      val current = uiState.value.settings.customCommentTypes
      val newId = "custom_${UUID.randomUUID()}"
      val updated =
        current +
          CustomCommentType(
            id = newId,
            name = cleanName,
            symbol = cleanSymbol,
            colorHex = cleanColor,
          )
      repository.setCustomCommentTypes(updated)
      scheduleAutoPhoneBackup()
      emitToast("Comment added: %s", cleanName)
    }
  }

  fun updateCustomCommentType(id: String, name: String, symbol: String, colorHex: String) {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return
    val cleanSymbol = symbol.trim().ifEmpty { "★" }.take(2)
    val cleanColor = PilingMath.normalizeHexColor(colorHex, "#0EA5E9")
    viewModelScope.launch {
      val updated =
        uiState.value.settings.customCommentTypes.map { ct ->
          if (ct.id == id) {
            ct.copy(name = cleanName, symbol = cleanSymbol, colorHex = cleanColor)
          } else ct
        }
      repository.setCustomCommentTypes(updated)
      scheduleAutoPhoneBackup()
      emitToast("Comment updated: %s", cleanName)
    }
  }

  fun deleteCustomCommentType(id: String) {
    viewModelScope.launch {
      val updated = uiState.value.settings.customCommentTypes.filterNot { it.id == id }
      if (activeCustomFilterFlow.value == id) activeCustomFilterFlow.value = null
      if (penCustomIdFlow.value == id) penCustomIdFlow.value = null
      repository.setCustomCommentTypes(updated)
      scheduleAutoPhoneBackup()
      emitToast("Custom comment deleted")
    }
  }

  fun updateBuiltInNoteTitle(type: NoteType, newTitle: String) {
    val clean = newTitle.trim()
    val isDefault = clean.isEmpty() || clean == type.arabicName || clean == type.englishName
    viewModelScope.launch {
      val updated = uiState.value.settings.noteTypeTitles.toMutableMap()
      if (isDefault) {
        updated.remove(type.key)
      } else {
        updated[type.key] = clean
      }
      repository.setNoteTypeTitles(updated)
      scheduleAutoPhoneBackup()
      if (isDefault) {
        emitToast("Default name restored")
      } else {
        emitToast("Name changed to: %s", clean)
      }
    }
  }

  fun resetBuiltInNoteTitles() {
    viewModelScope.launch {
      repository.setNoteTypeTitles(emptyMap())
      scheduleAutoPhoneBackup()
      emitToast("All default comment names restored")
    }
  }

  fun jumpToLastEdited() {
    viewModelScope.launch {
      val s = uiState.value.settings
      val targetLine = s.lastEditedLine
      if (targetLine !in 1..PilingConstants.LINES) return@launch
      if (!s.isLineVisible(targetLine)) {
        emitToast("Line %s is currently hidden", "${s.linePrefix}$targetLine", isError = true)
        return@launch
      }
      val targetBlock = s.lastEditedBlock.ifBlank { s.activeBlock }
      val targetRow = s.lastEditedRow.takeIf { it in 1..PilingConstants.ROWS } ?: s.activeRow
      selectedPointsFlow.value = emptySet()
      if (targetBlock != s.activeBlock) {
        repository.setActiveBlock(targetBlock)
      }
      if (targetRow != s.activeRow) {
        repository.setActiveRow(targetRow)
      }
      _scrollToLineEvents.emit(targetLine)
    }
  }

  fun togglePenMode() {
    val next = !penModeFlow.value
    penModeFlow.value = next
    if (next) {
      multiSelectFlow.value = false
      selectedPointsFlow.value = emptySet()
    }
  }

  fun closePenMode() {
    penModeFlow.value = false
  }

  fun selectPenType(type: NoteType) {
    penCustomIdFlow.value = null
    penTypeFlow.value = type
  }

  fun selectPenCustom(customId: String) {
    penCustomIdFlow.value = customId
  }

  fun toggleMultiSelectMode() {
    val next = !multiSelectFlow.value
    multiSelectFlow.value = next
    selectedPointsFlow.value = emptySet()
    if (next) penModeFlow.value = false
  }

  fun togglePointSelection(coord: PointCoord) {
    val cur = selectedPointsFlow.value.toMutableSet()
    if (!cur.add(coord)) cur.remove(coord)
    selectedPointsFlow.value = cur
  }

  fun toggleLineSelection(line: Int) {
    if (!uiState.value.settings.isLineVisible(line)) return
    val cols = PilingConstants.colsForLine(line)
    val coords = (1..cols).map { PointCoord(line, it) }
    val cur = selectedPointsFlow.value.toMutableSet()
    if (coords.all { it in cur }) cur.removeAll(coords.toSet()) else cur.addAll(coords)
    selectedPointsFlow.value = cur
  }

  fun toggleColSelection(col: Int) {
    val coords =
      (1..PilingConstants.LINES)
        .filter { uiState.value.settings.isLineVisible(it) && col <= PilingConstants.colsForLine(it) }
        .map { PointCoord(it, col) }
    if (coords.isEmpty()) return
    val cur = selectedPointsFlow.value.toMutableSet()
    if (coords.all { it in cur }) cur.removeAll(coords.toSet()) else cur.addAll(coords)
    selectedPointsFlow.value = cur
  }

  fun selectAllPoints() {
    val visibleLines =
      (1..PilingConstants.LINES).filter { uiState.value.settings.isLineVisible(it) }
    val all = buildSet {
      for (line in visibleLines) {
        for (col in 1..PilingConstants.colsForLine(line)) add(PointCoord(line, col))
      }
    }
    selectedPointsFlow.value = all
  }

  fun clearSelectedPoints() {
    selectedPointsFlow.value = emptySet()
  }

  fun toggleFieldMode() {
    viewModelScope.launch {
      val next = !uiState.value.settings.fieldMode
      repository.setFieldMode(next)
      if (next) emitToast("Field mode enabled") else emitToast("Normal mode restored")
    }
  }

  fun setThemeMode(mode: String) {
    viewModelScope.launch { repository.setThemeMode(mode) }
  }

  /** col = -1 -> default (P6/P7), 0 -> no center, N -> explicit pile. */
  fun setCenterColForRow(row: Int, col: Int) {
    viewModelScope.launch {
      val s = uiState.value
      val next = s.settings.centerByRow.toMutableMap()
      if (col < 0) next.remove(row) else next[row] = col.coerceIn(0, PilingConstants.MAX_COLS)
      repository.setCenterByRow(next)
      when {
        col < 0 -> emitToast("Row %1\$d: default center (P6/P7)", row)
        col == 0 -> emitToast("Row %1\$d: center disabled — all piles are regular", row)
        else -> emitToast("Row %1\$d: center P%2\$d", row, col)
      }
    }
  }

  fun setLanguage(language: String) {
    viewModelScope.launch { repository.setLanguage(language) }
  }

  fun setReportNoteIncluded(typeKey: String, included: Boolean) {
    viewModelScope.launch {
      val s = uiState.value
      val next = s.settings.hiddenReportNoteKeys.toMutableSet()
      if (included) next.remove(typeKey) else next.add(typeKey)
      repository.setHiddenReportNoteKeys(next)
    }
  }

  fun setReportCustomIncluded(customId: String, included: Boolean) {
    viewModelScope.launch {
      val s = uiState.value
      val next = s.settings.hiddenReportCustomIds.toMutableSet()
      if (included) next.remove(customId) else next.add(customId)
      repository.setHiddenReportCustomIds(next)
    }
  }

  fun setAutoMoveComments(enabled: Boolean) {
    viewModelScope.launch { repository.setAutoMoveComments(enabled) }
  }

  fun setAutoAdjustOnSave(enabled: Boolean) {
    viewModelScope.launch { repository.setAutoAdjustOnSave(enabled) }
  }

  fun toggleSlopeArrowFlip() {
    viewModelScope.launch {
      val next = !uiState.value.settings.slopeArrowFlip
      repository.setSlopeArrowFlip(next)
      if (next) emitToast("Slope arrow direction reversed") else emitToast("Slope arrow direction restored")
    }
  }

  fun penToggleDot(coord: PointCoord) {
    viewModelScope.launch {
      val s = uiState.value
      val existing = s.currentRowCells[coord] ?: PileNotes()
      pushUndoSnapshot()
      val customId = s.penCustomId
      val customType = customId?.let { cid -> s.settings.customCommentTypes.firstOrNull { it.id == cid } }
      val updated: PileNotes
      if (customType != null) {
        updated =
          if (existing.hasCustomType(customType.id)) existing.withoutCustomType(customType.id)
          else existing.withCustomType(customType.id, "")
      } else {
        val type = s.penType
        updated =
          if (existing.hasType(type)) existing.withoutType(type) else existing.withDefaultType(type)
      }
      repository.saveCell(s.settings.activeBlock, s.settings.activeRow, coord.line, coord.col, updated)
      repository.setLastEditedLocation(s.settings.activeBlock, s.settings.activeRow, coord.line)
      scheduleAutoPhoneBackup()
    }
  }

  fun saveSinglePoint(
    coord: PointCoord,
    notes: PileNotes,
    centerActual: CenterSlopeActual?,
    silent: Boolean = false,
  ) {
    viewModelScope.launch {
      val s = uiState.value
      pushUndoSnapshot()
      repository.saveCell(s.settings.activeBlock, s.settings.activeRow, coord.line, coord.col, notes)
      if (s.settings.isCenterPile(coord.line, coord.col) && centerActual != null) {
        repository.saveActualSlope(s.settings.activeBlock, s.settings.activeRow, coord.line, centerActual)
      }
      repository.setLastEditedLocation(s.settings.activeBlock, s.settings.activeRow, coord.line)
      scheduleAutoPhoneBackup()
      if (!silent) {
        emitToast("Saved", canUndo = true)
      }
    }
  }

  fun clearSinglePoint(coord: PointCoord) {
    viewModelScope.launch {
      val s = uiState.value
      val existing = s.currentRowCells[coord] ?: PileNotes()
      pushUndoSnapshot()
      repository.saveCell(
        s.settings.activeBlock,
        s.settings.activeRow,
        coord.line,
        coord.col,
        existing.clearAllComments(),
      )
      if (s.settings.isCenterPile(coord.line, coord.col)) {
        repository.saveActualSlope(
          s.settings.activeBlock,
          s.settings.activeRow,
          coord.line,
          CenterSlopeActual(),
        )
      }
      repository.setLastEditedLocation(s.settings.activeBlock, s.settings.activeRow, coord.line)
      scheduleAutoPhoneBackup()
      emitToast("Point cleared", canUndo = true)
    }
  }

  fun applyBulkEdit(templateNotes: PileNotes, removeSelectedTypes: Boolean) {
    viewModelScope.launch {
      val s = uiState.value
      val selected = s.selectedPoints
      val types = templateNotes.activeNoteTypes()
      val customIds = templateNotes.customNotes.keys
      if (selected.isEmpty() || (types.isEmpty() && customIds.isEmpty())) {
        emitToast("Select a note first", isError = true)
        return@launch
      }
      pushUndoSnapshot()
      val updates = mutableMapOf<PointCoord, PileNotes>()
      selected.forEach { coord ->
        var current = s.currentRowCells[coord] ?: PileNotes()
        types.forEach { t ->
          current =
            if (removeSelectedTypes) {
              current.withoutType(t)
            } else {
              mergeNoteType(current, t, templateNotes)
            }
        }
        customIds.forEach { cid ->
          current =
            if (removeSelectedTypes) {
              current.withoutCustomType(cid)
            } else {
              current.withCustomType(cid, templateNotes.customNotes[cid].orEmpty())
            }
        }
        updates[coord] = current
      }
      repository.saveCellsBatch(s.settings.activeBlock, s.settings.activeRow, updates)
      val lastLine = selected.maxOf { it.line }
      repository.setLastEditedLocation(s.settings.activeBlock, s.settings.activeRow, lastLine)
      selectedPointsFlow.value = emptySet()
      scheduleAutoPhoneBackup()
      if (removeSelectedTypes) {
        emitToast("Removed from %d points", selected.size, canUndo = true)
      } else {
        emitToast("Applied to %d points", selected.size, canUndo = true)
      }
    }
  }

  private fun mergeNoteType(target: PileNotes, type: NoteType, source: PileNotes): PileNotes =
    when (type) {
      NoteType.AUGER -> target.copy(auger = source.auger, dth = null, sign = null)
      NoteType.DTH -> target.copy(dth = source.dth, auger = null, sign = null)
      NoteType.SIGN -> if (target.auger != null || target.dth != null) target else target.copy(sign = source.sign)
      NoteType.LEVEL -> target.copy(level = source.level)
      NoteType.ALIGNMENT -> target.copy(alignment = source.alignment)
      NoteType.DIST -> target.copy(dist = source.dist)
      NoteType.READY -> target.copy(ready = source.ready)
      NoteType.HANDOVER -> target.copy(handover = source.handover)
    }

  fun saveLineDistances(line: Int, gapInputs: Map<Int, String>, showToast: Boolean = true) {
    viewModelScope.launch {
      val s = uiState.value
      val limits = s.settings.limitsForLine(line)
      val colsCount = PilingConstants.colsForLine(line)
      val midCol = s.settings.centerColFor(line)
      val hasLimits =
        (1 until colsCount).any { g ->
          val lim = limits[g]
          lim != null && (PilingMath.parseNum(lim.min) != null || PilingMath.parseNum(lim.max) != null)
        }
      val parsedList =
        (1 until colsCount).map { c -> PilingMath.parseNum(gapInputs[c]) }
      val autoAdjust = s.settings.autoAdjustOnSave
      val moves =
        if (autoAdjust && hasLimits && parsedList.any { it != null }) {
          PilingMath.solvePartialLineMoves(parsedList, limits, colsCount = colsCount, midCol = midCol)
        } else null

      pushUndoSnapshot()
      val updates = mutableMapOf<PointCoord, PileNotes>()
      var insertedCount = 0
      for (c in 1..colsCount) {
        val coord = PointCoord(line, c)
        var current = s.currentRowCells[coord] ?: PileNotes()
        if (c < colsCount) {
          val v = gapInputs[c].orEmpty().trim()
          current =
            if (v.isNotEmpty()) {
              current.copy(lineDist = LineDistMeasurement(to = c + 1, v = v))
            } else if (current.lineDist?.to == c + 1) {
              current.copy(lineDist = null)
            } else {
              current
            }
        }
        val touchedByEnteredGap =
          (c > 1 && parsedList[c - 2] != null) ||
            (c < colsCount && parsedList[c - 1] != null)
        if (autoAdjust && hasLimits && moves != null && touchedByEnteredGap) {
          if (current.dist?.auto == true) {
            current = current.copy(dist = null)
          }
          val mm = moves[c]
          val cm = mm / 10.0
          if (s.settings.autoMoveComments && abs(cm) >= 0.05 && current.dist == null) {
            val dir = PilingMath.moveDirectionCode(mm, s.settings.siteDirections)
            current =
              current.copy(
                dist =
                  DistMoveNote(
                    v = PilingMath.formatMoveCm(abs(cm)),
                    unit = "cm",
                    dir = dir,
                    auto = true,
                  )
              )
            insertedCount++
          }
        } else if (current.dist?.auto == true && parsedList.all { it == null }) {
          current = current.copy(dist = null)
        }
        updates[coord] = current
      }
      repository.saveCellsBatch(s.settings.activeBlock, s.settings.activeRow, updates)
      repository.setLastEditedLocation(s.settings.activeBlock, s.settings.activeRow, line)
      scheduleAutoPhoneBackup()
      if (showToast) {
        val lineCode = PilingMath.formatLineCode(line, s.settings.linePrefix)
        if (insertedCount > 0) {
          emitToast("Saved %1\$s and added %2\$d automatic movement comments", lineCode, insertedCount)
        } else {
          emitToast("Saved %s", lineCode)
        }
      }
    }
  }

  fun autoAdjustLine(line: Int, gapInputs: Map<Int, String>) {
    viewModelScope.launch {
      val s = uiState.value
      val limits = s.settings.limitsForLine(line)
      val colsCount = PilingConstants.colsForLine(line)
      val midCol = s.settings.centerColFor(line)

      val vals = ArrayList<Double?>(colsCount - 1)
      var filledCount = 0
      for (c in 1 until colsCount) {
        val vStr = gapInputs[c].orEmpty().trim()
        if (vStr.isEmpty()) {
          vals.add(null)
        } else {
          val numVal = PilingMath.parseNum(vStr)
          if (numVal == null) {
            emitToast("Invalid value in P%1\$d → P%2\$d", c, c + 1, isError = true)
            return@launch
          }
          vals.add(numVal)
          filledCount++
        }
      }
      if (filledCount == 0) {
        emitToast("Enter at least one distance first", isError = true)
        return@launch
      }

      val hasLimits =
        (1 until colsCount).any { g ->
          val lim = limits[g]
          lim != null && (PilingMath.parseNum(lim.min) != null || PilingMath.parseNum(lim.max) != null)
        }
      if (!hasLimits) {
        emitToast("Set minimum and maximum limits first from ⚙ Limits", isError = true)
        return@launch
      }

      val moves = PilingMath.solvePartialLineMoves(vals, limits, colsCount = colsCount, midCol = midCol)
      if (moves == null) {
        emitToast(
          "Could not reach the limits within the allowed movement range (±30 cm). Check the measurements and limits.",
          isError = true,
        )
        return@launch
      }

      pushUndoSnapshot()
      val updates = mutableMapOf<PointCoord, PileNotes>()
      var insertedCount = 0
      for (c in 1..colsCount) {
        val coord = PointCoord(line, c)
        var current = s.currentRowCells[coord] ?: PileNotes()
        if (c < colsCount) {
          val vStr = gapInputs[c].orEmpty().trim()
          current =
            if (vStr.isNotEmpty()) {
              current.copy(lineDist = LineDistMeasurement(to = c + 1, v = vStr))
            } else if (current.lineDist?.to == c + 1) {
              current.copy(lineDist = null)
            } else {
              current
            }
        }
        val touchedByEnteredGap =
          (c > 1 && vals[c - 2] != null) || (c < colsCount && vals[c - 1] != null)
        if (touchedByEnteredGap) {
          if (current.dist?.auto == true) {
            current = current.copy(dist = null)
          }
          val mm = moves[c]
          val cm = mm / 10.0
          if (s.settings.autoMoveComments && abs(cm) >= 0.05 && current.dist == null) {
            val dir = PilingMath.moveDirectionCode(mm, s.settings.siteDirections)
            current =
              current.copy(
                dist =
                  DistMoveNote(
                    v = PilingMath.formatMoveCm(abs(cm)),
                    unit = "cm",
                    dir = dir,
                    auto = true,
                  )
              )
            insertedCount++
          }
        }
        updates[coord] = current
      }

      repository.saveCellsBatch(s.settings.activeBlock, s.settings.activeRow, updates)
      repository.setLastEditedLocation(s.settings.activeBlock, s.settings.activeRow, line)
      scheduleAutoPhoneBackup()
      if (insertedCount == 0) {
        emitToast("✓ All entered distances are within limits; no movement is needed")
      } else {
        emitToast(
          "Inserted %1\$d movement comments. Open each pile to adjust the amount or direction.",
          insertedCount,
          canUndo = true,
        )
      }
    }
  }

  fun saveDistanceLimits(
    rawLimits: Map<Int, DistanceLimit>,
    rawExteriorLimits: Map<Int, DistanceLimit>,
  ) {
    viewModelScope.launch {
      var swapped = 0
      suspend fun cleanScope(
        raw: Map<Int, DistanceLimit>,
        maxGap: Int,
        scopeSource: String,
      ): Map<Int, DistanceLimit>? {
        val clean = mutableMapOf<Int, DistanceLimit>()
        for (g in 1..maxGap) {
          val lim = raw[g] ?: continue
          var m1 = lim.min.trim()
          var m2 = lim.max.trim()
          val a = PilingMath.parseNum(m1)
          val b = PilingMath.parseNum(m2)
          if ((m1.isNotEmpty() && a == null) || (m2.isNotEmpty() && b == null)) {
            val scopeName = stringsFor(uiState.value.settings.language)[scopeSource]
            emitToast("Invalid value in %s P%d", scopeName, g, isError = true)
            return null
          }
          if (a != null && b != null && a > b) {
            val tmp = m1
            m1 = m2
            m2 = tmp
            swapped++
          }
          if (m1.isNotEmpty() || m2.isNotEmpty()) {
            clean[g] = DistanceLimit(min = m1, max = m2)
          }
        }
        return clean
      }

      val cleanStandard = cleanScope(rawLimits, PilingConstants.COLS - 1, "Other rows") ?: return@launch
      val cleanExterior = cleanScope(rawExteriorLimits, PilingConstants.EXTERIOR_COLS - 1, "Exterior") ?: return@launch
      repository.setDistanceLimits(cleanStandard)
      repository.setExteriorDistanceLimits(cleanExterior)
      scheduleAutoPhoneBackup()
      if (swapped > 0) {
        emitToast("Saved (reordered %d pairs)", swapped)
      } else {
        emitToast("Distance limits for other rows and Exterior saved")
      }
    }
  }

  fun wipeCurrentRow() {
    viewModelScope.launch {
      val s = uiState.value
      pushUndoSnapshot()
      repository.wipeRow(s.settings.activeBlock, s.settings.activeRow)
      selectedPointsFlow.value = emptySet()
      scheduleAutoPhoneBackup()
      emitToast("Cleared data for Row %d", s.settings.activeRow, canUndo = true)
    }
  }

  fun refreshReportPreview(mode: ReportMode) {
    previewJob?.cancel()
    previewJob =
      viewModelScope.launch {
        _isBusyPreview.value = true
        try {
          val s = uiState.value
          val bitmaps =
            withContext(Dispatchers.Default) {
              val pdfBytes =
                pdfGenerator.generatePdfBytes(
                  mode = mode,
                  block = s.settings.activeBlock,
                  row = s.settings.activeRow,
                  rowCells = s.currentRowCells,
                  rowActualSlopes = s.currentRowActualSlopes,
                  fixedSlopeRow = s.currentSlopeRow,
                  limits = s.settings.distanceLimits,
                  exteriorLimits = s.settings.exteriorDistanceLimits,
                  linePrefix = s.settings.linePrefix,
                  appearance = s.settings.reportAppearance,
                  customCommentTypes = s.settings.customCommentTypes,
                  noteTypeTitles = s.settings.noteTypeTitles,
                  siteDirections = s.settings.siteDirections,
                  centerByRow = s.settings.centerByRow,
                  hiddenReportNoteKeys = s.settings.hiddenReportNoteKeys,
                  hiddenReportCustomIds = s.settings.hiddenReportCustomIds,
                  visibleExteriorLines = s.settings.visibleExteriorLines,
                  tJointLines = s.settings.tJointLines,
                  language = s.settings.language,
                ) ?: return@withContext emptyList()
              renderPdfToBitmaps(pdfBytes)
            }
          _previewBitmaps.value = bitmaps
        } catch (ce: CancellationException) {
          throw ce
        } catch (_: Exception) {
          _previewBitmaps.value = emptyList()
        } finally {
          if (isActive) _isBusyPreview.value = false
        }
      }
  }

  private fun renderPdfToBitmaps(pdfBytes: ByteArray): List<Bitmap> {
    val tmp = File(getApplication<Application>().cacheDir, "preview_${UUID.randomUUID()}.pdf")
    FileOutputStream(tmp).use { it.write(pdfBytes) }
    val pfd = ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY)
    val renderer = PdfRenderer(pfd)
    val list = mutableListOf<Bitmap>()
    try {
      for (i in 0 until renderer.pageCount) {
        val page = renderer.openPage(i)
        val bmp = Bitmap.createBitmap((page.width * 3) / 2, (page.height * 3) / 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        page.close()
        list.add(bmp)
      }
    } catch (e: Throwable) {
      list.forEach { if (!it.isRecycled) it.recycle() }
      throw e
    } finally {
      renderer.close()
      pfd.close()
      tmp.delete()
    }
    return list
  }

  fun exportReportPdf(mode: ReportMode, shareAfter: Boolean) {
    viewModelScope.launch {
      _isBusyExport.value = true
      try {
        val s = uiState.value
        val bytes =
          withContext(Dispatchers.Default) {
            pdfGenerator.generatePdfBytes(
              mode = mode,
              block = s.settings.activeBlock,
              row = s.settings.activeRow,
              rowCells = s.currentRowCells,
              rowActualSlopes = s.currentRowActualSlopes,
              fixedSlopeRow = s.currentSlopeRow,
              limits = s.settings.distanceLimits,
              exteriorLimits = s.settings.exteriorDistanceLimits,
              linePrefix = s.settings.linePrefix,
              appearance = s.settings.reportAppearance,
              customCommentTypes = s.settings.customCommentTypes,
              noteTypeTitles = s.settings.noteTypeTitles,
              siteDirections = s.settings.siteDirections,
              centerByRow = s.settings.centerByRow,
              hiddenReportNoteKeys = s.settings.hiddenReportNoteKeys,
              hiddenReportCustomIds = s.settings.hiddenReportCustomIds,
              visibleExteriorLines = s.settings.visibleExteriorLines,
              tJointLines = s.settings.tJointLines,
              language = s.settings.language,
            )
          }
        if (bytes == null) {
          emitToast("No notes in Row %d", s.settings.activeRow)
          return@launch
        }
        val prefix =
          when (mode) {
            ReportMode.LIST -> "Piling_"
            ReportMode.MATRIX -> "Piling_Matrix_"
            ReportMode.DISTANCES -> "Piling_Distances_"
            ReportMode.CIRCLES -> "Piling_Circles_"
            ReportMode.SUMMARY -> "Piling_Summary_"
            ReportMode.ISSUES -> "Piling_Issues_"
          }
        val scopeTag = "R${s.settings.activeRow}"
        val fileName = "${prefix}${s.settings.activeBlock}_${scopeTag}_${PilingMath.todayFormatted()}.pdf"
        val titleLanguage = uiState.value.settings.language
        val title =
          stringsFor(titleLanguage).format(
            "%s (%s - %s)",
            reportModeLabel(mode, titleLanguage),
            s.settings.activeBlock,
            scopeLabel(s.settings.activeRow, titleLanguage),
          )
        val stored =
          withContext(Dispatchers.IO) {
            storage.saveBytesToPhoneStorage(
              bytes = bytes,
              fileName = fileName,
              mimeType = "application/pdf",
              title = title,
              fileType = "PDF",
              block = s.settings.activeBlock,
              row = s.settings.activeRow,
              treeUriString = s.settings.storageTreeUri,
            )
          }
        repository.recordSavedFile(stored.fileEntity)
        val resolvedTitle = resolveReportTitle(s.settings.reportAppearance)
        val reportSummary =
          PilingMath.buildTextReport(
            block = s.settings.activeBlock,
            row = s.settings.activeRow,
            rowCells = s.currentRowCells,
            rowActualSlopes = s.currentRowActualSlopes,
            fixedSlopeRow = s.currentSlopeRow,
            linePrefix = s.settings.linePrefix,
            reportTitle = resolvedTitle,
            customCommentTypes = s.settings.customCommentTypes,
            noteTypeTitles = s.settings.noteTypeTitles,
            siteDirections = s.settings.siteDirections,
            visibleExteriorLines = s.settings.visibleExteriorLines,
            tJointLines = s.settings.tJointLines,
            language = s.settings.language,
          )
        val noteCount =
          s.currentRowCells.entries.count { (coord, notes) ->
            s.settings.isLineVisible(coord.line) && notes.hasAnyComment()
          }
        repository.saveReportSnapshot(
          ReportSnapshotEntity(
            reportTitle = resolvedTitle,
            block = s.settings.activeBlock,
            row = s.settings.activeRow,
            scopeLabel = scopeLabel(s.settings.activeRow, uiState.value.settings.language),
            modeKey = mode.key,
            reportText = reportSummary,
            noteCount = noteCount,
            createdAt = System.currentTimeMillis(),
          )
        )
        if (shareAfter) {
          storage.shareFileUri(stored.shareUri, "application/pdf", title)
        } else {
          if (stored.savedToDownloads) {
            emitToast("PDF saved to Downloads/PilingNotes")
          } else {
            emitToast("PDF saved in app storage")
          }
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (_: Exception) {
        emitToast("Could not create PDF file", isError = true)
      } finally {
        _isBusyExport.value = false
      }
    }
  }

  fun exportReportImage(mode: ReportMode, shareAfter: Boolean) {
    viewModelScope.launch {
      _isBusyExport.value = true
      try {
        val s = uiState.value
        val bytes =
          withContext(Dispatchers.Default) {
            pdfGenerator.generateHighResPngBytes(
              mode = mode,
              block = s.settings.activeBlock,
              row = s.settings.activeRow,
              rowCells = s.currentRowCells,
              rowActualSlopes = s.currentRowActualSlopes,
              fixedSlopeRow = s.currentSlopeRow,
              limits = s.settings.distanceLimits,
              exteriorLimits = s.settings.exteriorDistanceLimits,
              linePrefix = s.settings.linePrefix,
              appearance = s.settings.reportAppearance,
              customCommentTypes = s.settings.customCommentTypes,
              noteTypeTitles = s.settings.noteTypeTitles,
              siteDirections = s.settings.siteDirections,
              centerByRow = s.settings.centerByRow,
              hiddenReportNoteKeys = s.settings.hiddenReportNoteKeys,
              hiddenReportCustomIds = s.settings.hiddenReportCustomIds,
              visibleExteriorLines = s.settings.visibleExteriorLines,
              tJointLines = s.settings.tJointLines,
              language = s.settings.language,
            )
          }
        if (bytes == null) {
          emitToast("No notes in Row %d", s.settings.activeRow)
          return@launch
        }
        val prefix =
          when (mode) {
            ReportMode.LIST -> "Piling_HD_"
            ReportMode.MATRIX -> "Piling_Matrix_HD_"
            ReportMode.DISTANCES -> "Piling_Distances_HD_"
            ReportMode.CIRCLES -> "Piling_Circles_HD_"
            ReportMode.SUMMARY -> "Piling_Summary_HD_"
            ReportMode.ISSUES -> "Piling_Issues_HD_"
          }
        val scopeTag = "R${s.settings.activeRow}"
        val fileName =
          "${prefix}${s.settings.activeBlock}_${scopeTag}_${PilingMath.todayFormatted()}.png"
        val titleLanguage = uiState.value.settings.language
        val title =
          stringsFor(titleLanguage).format(
            "HD image · %s (%s - %s)",
            reportModeLabel(mode, titleLanguage),
            s.settings.activeBlock,
            scopeLabel(s.settings.activeRow, titleLanguage),
          )
        val stored =
          withContext(Dispatchers.IO) {
            storage.saveBytesToPhoneStorage(
              bytes = bytes,
              fileName = fileName,
              mimeType = "image/png",
              title = title,
              fileType = "IMAGE",
              block = s.settings.activeBlock,
              row = s.settings.activeRow,
              treeUriString = s.settings.storageTreeUri,
            )
          }
        repository.recordSavedFile(stored.fileEntity)
        if (shareAfter) {
          storage.shareFileUri(stored.shareUri, "image/png", title)
        } else {
          if (stored.savedToDownloads) {
            emitToast("High-resolution image saved to Pictures/PilingNotes")
          } else {
            emitToast("High-resolution image saved in app storage")
          }
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (_: Exception) {
        emitToast("Could not create high-resolution image", isError = true)
      } finally {
        _isBusyExport.value = false
      }
    }
  }

  fun saveReportSnapshotToRoom(
    mode: ReportMode,
    reportText: String,
    showToast: Boolean = true,
  ) {
    viewModelScope.launch {
      val s = uiState.value
      val noteCount =
        s.currentRowCells.entries.count { (coord, notes) ->
          s.settings.isLineVisible(coord.line) && notes.hasAnyComment()
        }
      val resolvedScopeLabel = scopeLabel(s.settings.activeRow, s.settings.language)
      val resolvedTitle = resolveReportTitle(s.settings.reportAppearance)
      repository.saveReportSnapshot(
        ReportSnapshotEntity(
          reportTitle = resolvedTitle,
          block = s.settings.activeBlock,
          row = s.settings.activeRow,
          scopeLabel = resolvedScopeLabel,
          modeKey = mode.key,
          reportText = reportText,
          noteCount = noteCount,
          createdAt = System.currentTimeMillis(),
        )
      )
      if (showToast) {
        emitToast("Report %s saved to the database", resolvedTitle)
      }
    }
  }

  fun deleteReportSnapshot(id: Long) {
    viewModelScope.launch {
      repository.deleteReportSnapshot(id)
      emitToast("Saved report deleted")
    }
  }

  fun savePdfToCustomUri(mode: ReportMode, uri: Uri) {
    viewModelScope.launch {
      val s = uiState.value
      val bytes =
        withContext(Dispatchers.Default) {
          pdfGenerator.generatePdfBytes(
            mode = mode,
            block = s.settings.activeBlock,
            row = s.settings.activeRow,
            rowCells = s.currentRowCells,
            rowActualSlopes = s.currentRowActualSlopes,
            fixedSlopeRow = s.currentSlopeRow,
            limits = s.settings.distanceLimits,
            exteriorLimits = s.settings.exteriorDistanceLimits,
            linePrefix = s.settings.linePrefix,
            appearance = s.settings.reportAppearance,
            customCommentTypes = s.settings.customCommentTypes,
            noteTypeTitles = s.settings.noteTypeTitles,
            siteDirections = s.settings.siteDirections,
            centerByRow = s.settings.centerByRow,
            hiddenReportNoteKeys = s.settings.hiddenReportNoteKeys,
            hiddenReportCustomIds = s.settings.hiddenReportCustomIds,
            visibleExteriorLines = s.settings.visibleExteriorLines,
            tJointLines = s.settings.tJointLines,
            language = s.settings.language,
          )
        }
      if (bytes == null) {
        emitToast("No notes in Row %d", s.settings.activeRow)
        return@launch
      }
      runCatching {
        withContext(Dispatchers.IO) { storage.writeBytesToSafUri(uri, bytes) }
      }.onSuccess {
        val resolvedTitle = resolveReportTitle(s.settings.reportAppearance)
        val reportSummary =
          PilingMath.buildTextReport(
            block = s.settings.activeBlock,
            row = s.settings.activeRow,
            rowCells = s.currentRowCells,
            rowActualSlopes = s.currentRowActualSlopes,
            fixedSlopeRow = s.currentSlopeRow,
            linePrefix = s.settings.linePrefix,
            reportTitle = resolvedTitle,
            customCommentTypes = s.settings.customCommentTypes,
            noteTypeTitles = s.settings.noteTypeTitles,
            siteDirections = s.settings.siteDirections,
            visibleExteriorLines = s.settings.visibleExteriorLines,
            tJointLines = s.settings.tJointLines,
            language = s.settings.language,
          )
        val noteCount =
          s.currentRowCells.entries.count { (coord, notes) ->
            s.settings.isLineVisible(coord.line) && notes.hasAnyComment()
          }
        repository.saveReportSnapshot(
          ReportSnapshotEntity(
            reportTitle = resolvedTitle,
            block = s.settings.activeBlock,
            row = s.settings.activeRow,
            scopeLabel = scopeLabel(s.settings.activeRow, uiState.value.settings.language),
            modeKey = mode.key,
            reportText = reportSummary,
            noteCount = noteCount,
            createdAt = System.currentTimeMillis(),
          )
        )
        emitToast("PDF saved to the selected phone location")
      }.onFailure {
        emitToast("Could not save file", isError = true)
      }
    }
  }

  fun exportBackupToPhone(customUri: Uri? = null) {
    viewModelScope.launch {
      try {
        val s = uiState.value
        val json =
          withContext(Dispatchers.IO) {
            repository.exportFullBackupJson(
              activeBlock = s.settings.activeBlock,
              activeRow = s.settings.activeRow,
              limits = s.settings.distanceLimits,
              exteriorLimits = s.settings.exteriorDistanceLimits,
              linePrefix = s.settings.linePrefix,
              reportAppearance = s.settings.reportAppearance,
              customCommentTypes = s.settings.customCommentTypes,
              noteTypeTitles = s.settings.noteTypeTitles,
              siteDirections = s.settings.siteDirections,
              centerByRow = s.settings.centerByRow,
              language = s.settings.language,
              hiddenReportNoteKeys = s.settings.hiddenReportNoteKeys,
              hiddenReportCustomIds = s.settings.hiddenReportCustomIds,
              autoMoveComments = s.settings.autoMoveComments,
              autoAdjustOnSave = s.settings.autoAdjustOnSave,
              slopeArrowFlip = s.settings.slopeArrowFlip,
              visibleRows = s.settings.visibleRows,
              visibleExteriorLines = s.settings.visibleExteriorLines,
              tJointLines = s.settings.tJointLines,
            )
          }
        val bytes = json.toByteArray(Charsets.UTF_8)
        val fileName = "Piling_Backup_${PilingMath.todayFormatted()}.json"
        if (customUri != null) {
          withContext(Dispatchers.IO) { storage.writeBytesToSafUri(customUri, bytes) }
          emitToast("Backup saved to phone")
        } else {
          val titleLanguage = uiState.value.settings.language
          val stored =
            withContext(Dispatchers.IO) {
              storage.saveBytesToPhoneStorage(
                bytes = bytes,
                fileName = fileName,
                mimeType = "application/json",
                title =
                  stringsFor(titleLanguage).format(
                    "Full backup (%s)",
                    PilingMath.todayFormatted(),
                  ),
                fileType = "BACKUP",
                block = s.settings.activeBlock,
                row = s.settings.activeRow,
                treeUriString = s.settings.storageTreeUri,
              )
            }
          repository.recordSavedFile(stored.fileEntity)
          if (stored.savedToDownloads) {
            emitToast("Backup saved to Downloads/PilingNotes")
          } else {
            emitToast("Backup saved to phone")
          }
        }
      } catch (_: Exception) {
        emitToast("Could not export backup", isError = true)
      }
    }
  }

  fun importBackupFromUri(uri: Uri) {
    viewModelScope.launch {
      try {
        val text =
          withContext(Dispatchers.IO) { storage.readBytesFromUri(uri).toString(Charsets.UTF_8) }
        withContext(Dispatchers.IO) { repository.importFullBackupJson(text) }
        selectedPointsFlow.value = emptySet()
        scheduleAutoPhoneBackup()
        emitToast("Backup restored successfully")
      } catch (_: Exception) {
        emitToast("Invalid backup file", isError = true)
      }
    }
  }

  fun restoreSavedBackup(file: SavedFileEntity) {
    viewModelScope.launch {
      try {
        val f = File(file.localPath)
        val text =
          withContext(Dispatchers.IO) {
            if (f.exists()) f.readText(Charsets.UTF_8)
            else storage.readBytesFromUri(Uri.parse(file.contentUri)).toString(Charsets.UTF_8)
          }
        withContext(Dispatchers.IO) { repository.importFullBackupJson(text) }
        selectedPointsFlow.value = emptySet()
        scheduleAutoPhoneBackup()
        emitToast("Saved backup restored successfully")
      } catch (_: Exception) {
        emitToast("Could not restore this backup", isError = true)
      }
    }
  }

  fun importSlopeFromUri(uri: Uri, fileName: String) {
    viewModelScope.launch {
      try {
        val s = uiState.value
        val bytes = withContext(Dispatchers.IO) { storage.readBytesFromUri(uri) }
        val res =
          withContext(Dispatchers.Default) {
            SlopeSpreadsheetCodec.importFromStream(
              bytes = bytes,
              fileName = fileName,
              defaultBlock = s.settings.activeBlock,
              defaultRow = s.settings.activeRow,
            )
          }
        repository.upsertImportedSlopes(res.entities)
        scheduleAutoPhoneBackup()
        emitToast("Imported %1\$d blocks · %2\$d rows", res.blocksCount, res.rowsCount)
      } catch (_: Exception) {
        emitToast("Could not read the slope Excel / CSV file", isError = true)
      }
    }
  }

  fun exportSlopeTemplate() {
    viewModelScope.launch {
      try {
        val s = uiState.value
        val bytes =
          withContext(Dispatchers.Default) {
            SlopeSpreadsheetCodec.createTemplateXlsxBytes(language = s.settings.language)
          }
        val stored =
          withContext(Dispatchers.IO) {
            storage.saveBytesToPhoneStorage(
              bytes = bytes,
              fileName = "Slope_Template.xlsx",
              mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
              title = stringsFor(s.settings.language)["Slope spreadsheet template (Excel)"],
              fileType = "TEMPLATE",
              block = s.settings.activeBlock,
              row = s.settings.activeRow,
              treeUriString = s.settings.storageTreeUri,
            )
          }
        repository.recordSavedFile(stored.fileEntity)
        emitToast("Excel template saved to Downloads/PilingNotes")
      } catch (_: Exception) {
        emitToast("Could not create Excel template", isError = true)
      }
    }
  }

  fun clearImportedSlopes() {
    viewModelScope.launch {
      repository.clearImportedSlopes()
      scheduleAutoPhoneBackup()
      emitToast("Imported slopes deleted and defaults restored")
    }
  }

  fun openSavedFile(file: SavedFileEntity) {
    val mime =
      when (file.fileType) {
        "PDF" -> "application/pdf"
        "IMAGE" -> "image/png"
        "BACKUP", "AUTO_BACKUP" -> "application/json"
        else -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
      }
    storage.openStoredFile(file, mime)
  }

  fun shareSavedFile(file: SavedFileEntity) {
    val mime =
      when (file.fileType) {
        "PDF" -> "application/pdf"
        "IMAGE" -> "image/png"
        "BACKUP", "AUTO_BACKUP" -> "application/json"
        else -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
      }
    storage.shareStoredFile(file, mime)
  }

  fun deleteSavedFile(file: SavedFileEntity) {
    viewModelScope.launch {
      storage.deleteInternalFile(file.localPath)
      repository.deleteSavedFileRecord(file.id)
      emitToast("Record deleted")
    }
  }

  fun sendWhatsAppText(text: String) {
    runCatching {
      val encoded = URLEncoder.encode(text, "UTF-8")
      val intent =
        Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=$encoded")).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      getApplication<Application>().startActivity(intent)
    }.onFailure {
      sharePlainText(text)
    }
  }

  fun sharePlainText(text: String) {
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
      }
    val chooser =
      Intent.createChooser(intent, stringsFor(uiState.value.settings.language)["Share piling report"]).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    getApplication<Application>().startActivity(chooser)
  }
}
