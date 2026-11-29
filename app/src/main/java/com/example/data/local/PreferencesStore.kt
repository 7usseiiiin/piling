package com.example.data.local

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppSettings
import com.example.domain.model.CustomCommentType
import com.example.domain.model.DistanceLimit
import com.example.domain.model.PilingConstants
import com.example.domain.model.PilingMath
import com.example.domain.model.ReportAppearanceConfig
import com.example.domain.model.SiteDirections
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.pilingPrefsDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "piling_prefs")

class PreferencesStore(private val context: Context) {
  private object Keys {
    val ACTIVE_BLOCK = stringPreferencesKey("active_block")
    val ACTIVE_ROW = intPreferencesKey("active_row")
    val FIELD_MODE = booleanPreferencesKey("field_mode")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val LIMITS_JSON = stringPreferencesKey("distance_limits_json")
    val EXTERIOR_LIMITS_JSON = stringPreferencesKey("exterior_distance_limits_json")
    val AUTO_PHONE_STORAGE = booleanPreferencesKey("auto_phone_storage")
    val STORAGE_TREE_URI = stringPreferencesKey("storage_tree_uri")
    val STORAGE_PROMPT_DISMISSED = booleanPreferencesKey("storage_prompt_dismissed")
    val LAST_AUTO_SAVE_AT = longPreferencesKey("last_auto_save_at")
    val LINE_PREFIX = stringPreferencesKey("line_prefix")
    val REPORT_APPEARANCE_JSON = stringPreferencesKey("report_appearance_json")
    val CUSTOM_COMMENTS_JSON = stringPreferencesKey("custom_comments_json")
    val NOTE_TYPE_TITLES_JSON = stringPreferencesKey("note_type_titles_json")
    val SITE_DIRECTIONS_JSON = stringPreferencesKey("site_directions_json")
    val LAST_EDITED_BLOCK = stringPreferencesKey("last_edited_block")
    val LAST_EDITED_ROW = intPreferencesKey("last_edited_row")
    val LAST_EDITED_LINE = intPreferencesKey("last_edited_line")
    val CENTER_BY_ROW_JSON = stringPreferencesKey("center_by_row_json")
    val LANGUAGE = stringPreferencesKey("language")
    val HIDDEN_REPORT_NOTES_JSON = stringPreferencesKey("hidden_report_notes_json")
    val HIDDEN_REPORT_CUSTOMS_JSON = stringPreferencesKey("hidden_report_customs_json")
    val AUTO_MOVE_COMMENTS = booleanPreferencesKey("auto_move_comments")
    val AUTO_ADJUST_ON_SAVE = booleanPreferencesKey("auto_adjust_on_save")
    val SLOPE_ARROW_FLIP = booleanPreferencesKey("slope_arrow_flip")
    val VISIBLE_ROWS_JSON = stringPreferencesKey("visible_rows_json")
    val VISIBLE_EXTERIOR_LINES_JSON = stringPreferencesKey("visible_exterior_lines_json")
    val T_JOINT_LINES_JSON = stringPreferencesKey("t_joint_lines_json")
    val INCLUDE_EXTERIOR_LINES = booleanPreferencesKey("include_exterior_lines")
  }

  val settingsFlow: Flow<AppSettings> =
    context.pilingPrefsDataStore.data
      .catch { error ->
        if (error is IOException || error is CorruptionException) emit(emptyPreferences())
        else throw error
      }
      .map { prefs ->
      val storedVisibleRows =
        PilingSerializer.decodeStringSet(prefs[Keys.VISIBLE_ROWS_JSON])
          .mapNotNull { it.toIntOrNull() }
          .filter { it in 1..3 }
          .toSet()
          .ifEmpty { setOf(1, 2, 3) }
      val storedActiveRow =
        (prefs[Keys.ACTIVE_ROW] ?: 1).coerceIn(1, 3).let {
          if (it in storedVisibleRows) it else storedVisibleRows.min()
        }
      val storedVisibleExteriorLines =
        if (prefs[Keys.VISIBLE_EXTERIOR_LINES_JSON] != null) {
          PilingSerializer.decodeStringSet(prefs[Keys.VISIBLE_EXTERIOR_LINES_JSON])
            .mapNotNull { it.toIntOrNull() }
            .filter { PilingConstants.isExteriorLine(it) }
            .toSet()
        } else if (prefs[Keys.INCLUDE_EXTERIOR_LINES] == false) {
          emptySet()
        } else {
          PilingConstants.ALL_EXTERIOR_LINES
        }
      AppSettings(
        activeBlock = prefs[Keys.ACTIVE_BLOCK] ?: "B1",
        activeRow = storedActiveRow,
        fieldMode = prefs[Keys.FIELD_MODE] ?: false,
        themeMode = prefs[Keys.THEME_MODE] ?: "system",
        distanceLimits = PilingSerializer.decodeLimits(prefs[Keys.LIMITS_JSON]),
        exteriorDistanceLimits = PilingSerializer.decodeLimits(prefs[Keys.EXTERIOR_LIMITS_JSON]),
        autoPhoneStorage = prefs[Keys.AUTO_PHONE_STORAGE] ?: false,
        storageTreeUri = prefs[Keys.STORAGE_TREE_URI] ?: "",
        storagePromptDismissed = prefs[Keys.STORAGE_PROMPT_DISMISSED] ?: false,
        lastAutoSaveAt = prefs[Keys.LAST_AUTO_SAVE_AT] ?: 0L,
        linePrefix = PilingMath.normalizeLinePrefix(prefs[Keys.LINE_PREFIX]),
        reportAppearance = PilingSerializer.decodeAppearance(prefs[Keys.REPORT_APPEARANCE_JSON]),
        customCommentTypes = PilingSerializer.decodeCustomCommentTypes(prefs[Keys.CUSTOM_COMMENTS_JSON]),
        noteTypeTitles = PilingSerializer.decodeNoteTypeTitles(prefs[Keys.NOTE_TYPE_TITLES_JSON]),
        siteDirections = PilingSerializer.decodeSiteDirections(prefs[Keys.SITE_DIRECTIONS_JSON]),
        lastEditedBlock = prefs[Keys.LAST_EDITED_BLOCK] ?: "",
        lastEditedRow = prefs[Keys.LAST_EDITED_ROW] ?: 0,
        lastEditedLine = prefs[Keys.LAST_EDITED_LINE] ?: 0,
        centerByRow = PilingSerializer.decodeCenterByRow(prefs[Keys.CENTER_BY_ROW_JSON]),
        language = prefs[Keys.LANGUAGE] ?: "ar",
        hiddenReportNoteKeys =
          PilingSerializer.decodeStringSet(prefs[Keys.HIDDEN_REPORT_NOTES_JSON]),
        hiddenReportCustomIds =
          PilingSerializer.decodeStringSet(prefs[Keys.HIDDEN_REPORT_CUSTOMS_JSON]),
        autoMoveComments = prefs[Keys.AUTO_MOVE_COMMENTS] ?: true,
        autoAdjustOnSave = prefs[Keys.AUTO_ADJUST_ON_SAVE] ?: true,
        slopeArrowFlip = prefs[Keys.SLOPE_ARROW_FLIP] ?: false,
        visibleRows = storedVisibleRows,
        visibleExteriorLines = storedVisibleExteriorLines,
        tJointLines =
          PilingSerializer.decodeStringSet(prefs[Keys.T_JOINT_LINES_JSON])
            .mapNotNull { it.toIntOrNull() }
            .filter { it in 1..PilingConstants.LINES }
            .toSet(),
      )
    }

  suspend fun setActiveBlock(block: String) {
    val safe = block.trim().ifBlank { "B1" }
    context.pilingPrefsDataStore.edit { it[Keys.ACTIVE_BLOCK] = safe }
  }

  suspend fun setActiveRow(row: Int) {
    context.pilingPrefsDataStore.edit { it[Keys.ACTIVE_ROW] = row.coerceIn(1, 3) }
  }

  suspend fun setFieldMode(enabled: Boolean) {
    context.pilingPrefsDataStore.edit { it[Keys.FIELD_MODE] = enabled }
  }

  suspend fun setThemeMode(mode: String) {
    val safe = if (mode == "light" || mode == "dark") mode else "system"
    context.pilingPrefsDataStore.edit { it[Keys.THEME_MODE] = safe }
  }

  suspend fun setDistanceLimits(limits: Map<Int, DistanceLimit>) {
    context.pilingPrefsDataStore.edit {
      it[Keys.LIMITS_JSON] = PilingSerializer.encodeLimits(limits)
    }
  }

  suspend fun setExteriorDistanceLimits(limits: Map<Int, DistanceLimit>) {
    context.pilingPrefsDataStore.edit {
      it[Keys.EXTERIOR_LIMITS_JSON] = PilingSerializer.encodeLimits(limits)
    }
  }

  suspend fun setAutoPhoneStorage(enabled: Boolean) {
    context.pilingPrefsDataStore.edit { it[Keys.AUTO_PHONE_STORAGE] = enabled }
  }

  suspend fun setStorageTreeUri(uri: String) {
    context.pilingPrefsDataStore.edit { it[Keys.STORAGE_TREE_URI] = uri }
  }

  suspend fun setStoragePromptDismissed(dismissed: Boolean) {
    context.pilingPrefsDataStore.edit { it[Keys.STORAGE_PROMPT_DISMISSED] = dismissed }
  }

  suspend fun setLastAutoSaveAt(timestamp: Long) {
    context.pilingPrefsDataStore.edit { it[Keys.LAST_AUTO_SAVE_AT] = timestamp }
  }

  suspend fun setLinePrefix(prefix: String) {
    context.pilingPrefsDataStore.edit {
      it[Keys.LINE_PREFIX] = PilingMath.normalizeLinePrefix(prefix)
    }
  }

  suspend fun setReportAppearance(config: ReportAppearanceConfig) {
    context.pilingPrefsDataStore.edit {
      it[Keys.REPORT_APPEARANCE_JSON] = PilingSerializer.encodeAppearance(config)
    }
  }

  suspend fun setCustomCommentTypes(types: List<CustomCommentType>) {
    context.pilingPrefsDataStore.edit {
      it[Keys.CUSTOM_COMMENTS_JSON] = PilingSerializer.encodeCustomCommentTypes(types)
    }
  }

  suspend fun setNoteTypeTitles(titles: Map<String, String>) {
    context.pilingPrefsDataStore.edit {
      it[Keys.NOTE_TYPE_TITLES_JSON] = PilingSerializer.encodeNoteTypeTitles(titles)
    }
  }

  suspend fun setSiteDirections(directions: SiteDirections) {
    context.pilingPrefsDataStore.edit {
      it[Keys.SITE_DIRECTIONS_JSON] = PilingSerializer.encodeSiteDirections(directions)
    }
  }

  suspend fun setLastEditedLocation(block: String, row: Int, line: Int) {
    context.pilingPrefsDataStore.edit {
      it[Keys.LAST_EDITED_BLOCK] = block
      it[Keys.LAST_EDITED_ROW] = row
      it[Keys.LAST_EDITED_LINE] = line
    }
  }

  suspend fun setCenterByRow(map: Map<Int, Int>) {
    context.pilingPrefsDataStore.edit {
      it[Keys.CENTER_BY_ROW_JSON] = PilingSerializer.encodeCenterByRow(map)
    }
  }

  suspend fun setLanguage(language: String) {
    context.pilingPrefsDataStore.edit {
      it[Keys.LANGUAGE] = if (language == "en") "en" else "ar"
    }
  }

  suspend fun setHiddenReportNoteKeys(keys: Set<String>) {
    context.pilingPrefsDataStore.edit {
      it[Keys.HIDDEN_REPORT_NOTES_JSON] = PilingSerializer.encodeStringSet(keys)
    }
  }

  suspend fun setHiddenReportCustomIds(ids: Set<String>) {
    context.pilingPrefsDataStore.edit {
      it[Keys.HIDDEN_REPORT_CUSTOMS_JSON] = PilingSerializer.encodeStringSet(ids)
    }
  }

  suspend fun setAutoMoveComments(enabled: Boolean) {
    context.pilingPrefsDataStore.edit { it[Keys.AUTO_MOVE_COMMENTS] = enabled }
  }

  suspend fun setAutoAdjustOnSave(enabled: Boolean) {
    context.pilingPrefsDataStore.edit { it[Keys.AUTO_ADJUST_ON_SAVE] = enabled }
  }

  suspend fun setSlopeArrowFlip(enabled: Boolean) {
    context.pilingPrefsDataStore.edit { it[Keys.SLOPE_ARROW_FLIP] = enabled }
  }

  suspend fun setVisibleRows(rows: Set<Int>) {
    context.pilingPrefsDataStore.edit {
      it[Keys.VISIBLE_ROWS_JSON] = PilingSerializer.encodeStringSet(rows.map { r -> r.toString() }.toSet())
    }
  }

  suspend fun setVisibleExteriorLines(lines: Set<Int>) {
    val safeLines = lines.filter { PilingConstants.isExteriorLine(it) }.toSet()
    context.pilingPrefsDataStore.edit {
      it[Keys.VISIBLE_EXTERIOR_LINES_JSON] =
        PilingSerializer.encodeStringSet(safeLines.map { line -> line.toString() }.toSet())
    }
  }

  suspend fun setTJointLines(lines: Set<Int>) {
    val safeLines = lines.filter { it in 1..PilingConstants.LINES }.toSet()
    context.pilingPrefsDataStore.edit {
      it[Keys.T_JOINT_LINES_JSON] =
        PilingSerializer.encodeStringSet(safeLines.map { line -> line.toString() }.toSet())
    }
  }
}
