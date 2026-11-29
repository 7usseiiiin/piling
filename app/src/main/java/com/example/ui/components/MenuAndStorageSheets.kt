package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SavedFileEntity
import com.example.domain.model.CustomCommentType
import com.example.domain.model.NoteType
import com.example.domain.model.PileNotes
import com.example.domain.model.PilingConstants
import com.example.domain.model.PilingMath
import com.example.domain.model.PointCoord
import com.example.domain.model.SiteDirections
import com.example.domain.model.UserRole
import com.example.ui.auth.roleAccent
import com.example.ui.auth.roleIcon
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.StatusBadRed
import com.example.ui.theme.StatusOkGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterSheet(
  activeFilter: NoteType?,
  activeCustomFilterId: String? = null,
  customCommentTypes: List<CustomCommentType> = emptyList(),
  noteTypeTitles: Map<String, String> = emptyMap(),
  rowCells: Map<PointCoord, PileNotes>,
  totalRowCount: Int,
  onSelectFilter: (NoteType?) -> Unit,
  onSelectCustomFilter: (String) -> Unit = {},
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 16.dp)
    ) {
      SheetHeader(
        icon = Icons.Default.FilterAlt,
        title = strings["Notes filter"],
        subtitle = strings["Show one note type and hide the other points."],
      )

      FilterOptionRow(
        title = strings["Show all"],
        count = totalRowCount,
        dotColor = null,
        selected = activeFilter == null && activeCustomFilterId == null,
        onClick = {
          onSelectFilter(null)
          onDismiss()
        },
      )

      NoteType.selectable.forEach { t ->
        val cnt = rowCells.values.count { it.hasType(t) }
        FilterOptionRow(
          title = localizedNoteName(t, noteTypeTitles, strings.language),
          count = cnt,
          dotColor = t.color,
          selected = activeCustomFilterId == null && activeFilter == t,
          onClick = {
            onSelectFilter(t)
            onDismiss()
          },
        )
      }

      if (customCommentTypes.isNotEmpty()) {
        SheetSectionLabel(text = strings["Custom comments"], modifier = Modifier.padding(top = 6.dp))
        customCommentTypes.forEach { ct ->
          val cnt = rowCells.values.count { it.hasCustomType(ct.id) }
          FilterOptionRow(
            title = ct.name,
            count = cnt,
            dotColor = PilingMath.parseComposeColor(ct.colorHex, Color(0xFF0EA5E9)),
            selected = activeCustomFilterId == ct.id,
            onClick = {
              onSelectCustomFilter(ct.id)
              onDismiss()
            },
          )
        }
      }

      Spacer(Modifier.height(6.dp))
      OutlinedButton(
        onClick = onDismiss,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
      ) {
        Text(strings["Close"])
      }
    }
  }
}

@Composable
private fun FilterOptionRow(
  title: String,
  count: Int,
  dotColor: Color?,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val ext = LocalPilingColors.current
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color =
      if (selected) MaterialTheme.colorScheme.primary.copy(alpha = if (ext.isDark) 0.14f else 0.06f)
      else MaterialTheme.colorScheme.background,
    border =
      BorderStroke(
        width = if (selected) 1.5.dp else 1.dp,
        color = if (selected) MaterialTheme.colorScheme.primary else ext.lineBorder,
      ),
    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).heightIn(min = 48.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      if (dotColor != null) {
        Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(dotColor))
        Spacer(Modifier.width(10.dp))
      }
      Text(text = title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.clip(CircleShape)
            .background(
              if (selected) MaterialTheme.colorScheme.primary else ext.lineBorder
            )
            .padding(horizontal = 9.dp, vertical = 2.dp),
      ) {
        Text(
          text = count.toString(),
          style = MaterialTheme.typography.labelMedium,
          color =
            if (selected) MaterialTheme.colorScheme.onPrimary else ext.mutedText,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuSheet(
  activeRow: Int,
  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  siteDirections: SiteDirections = SiteDirections(),
  customCommentsCount: Int = 0,
  fieldMode: Boolean,
  themeMode: String,
  penMode: Boolean,
  multiSelectMode: Boolean,
  importedBlocksCount: Int,
  totalCommentCellsCount: Int,
  usedBlocksCount: Int,
  savedFilesCount: Int,
  autoPhoneStorage: Boolean,
  hasExplicitStorageGrant: Boolean,
  storageFolderLabel: String,
  lastAutoSaveAt: Long,
  onToggleAutoPhoneStorage: (Boolean) -> Unit,
  onRequestStoragePermission: () -> Unit,
  onToggleFieldMode: () -> Unit,
  onChangeThemeMode: (String) -> Unit,
  onTogglePenMode: () -> Unit,
  onToggleMultiSelect: () -> Unit,
  onImportSlope: () -> Unit,
  onExportSlopeTemplate: () -> Unit,
  onClearImportedSlope: () -> Unit,
  onOpenLinePrefixPicker: () -> Unit = {},
  onOpenSiteDirections: () -> Unit = {},
  onOpenCustomComments: () -> Unit = {},
  onOpenAppearance: () -> Unit = {},
  language: String = "ar",
  onSetLanguage: (String) -> Unit = {},
  onOpenCenterSettings: () -> Unit = {},
  onOpenDistanceSettings: () -> Unit = {},
  onOpenReportContent: () -> Unit = {},
  visibleRows: Set<Int> = setOf(1, 2, 3),
  onOpenVisibleRows: () -> Unit = {},
  visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
  onOpenExteriorLines: () -> Unit = {},
  tJointLines: Set<Int> = emptySet(),
  onOpenTJointLines: () -> Unit = {},
  slopeArrowFlip: Boolean = false,
  onToggleSlopeArrowFlip: () -> Unit = {},
  onOpenLineDistances: () -> Unit,
  onOpenLimits: () -> Unit,
  onOpenExteriorLimits: () -> Unit = onOpenLimits,
  onExportBackupToPhone: () -> Unit,
  onExportBackupViaSaf: () -> Unit,
  onRestoreBackup: () -> Unit,
  onOpenSavedFiles: () -> Unit,
  onWipeCurrentRow: () -> Unit,
  sessionName: String = "",
  sessionRole: UserRole = UserRole.ENGINEER,
  canWipeRows: Boolean = true,
  canManageReportSettings: Boolean = true,
  canManageProjectSettings: Boolean = true,
  onLogout: () -> Unit = {},
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  val timeSdf = remember { SimpleDateFormat("dd/MM HH:mm", Locale.US) }
  var armClearSlope by remember { mutableStateOf(false) }
  var armRestore by remember { mutableStateOf(false) }
  var armWipe by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 16.dp)
    ) {
      SheetHeader(
        icon = Icons.Default.Settings,
        title = strings["Menu and settings"],
        subtitle = strings["Storage, display, data, and comment tools in one place."],
      )
      if (sessionName.isNotBlank()) {
        val roleAccentColor = roleAccent(sessionRole, ext.isDark)
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = roleAccentColor.copy(alpha = if (ext.isDark) 0.16f else 0.07f),
          border = BorderStroke(1.dp, roleAccentColor.copy(alpha = 0.30f)),
          modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(38.dp)
                  .clip(CircleShape)
                  .background(roleAccentColor.copy(alpha = 0.18f)),
            ) {
              Icon(
                imageVector = roleIcon(sessionRole),
                contentDescription = null,
                tint = roleAccentColor,
                modifier = Modifier.size(20.dp),
              )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = sessionName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = strings.format("Signed in as %1\$s", strings[sessionRole.englishLabel]),
                style = MaterialTheme.typography.labelSmall,
                color = ext.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Surface(
              onClick = {
                onDismiss()
                onLogout()
              },
              shape = CircleShape,
              color = StatusBadRed.copy(alpha = 0.10f),
              border = BorderStroke(1.dp, StatusBadRed.copy(alpha = 0.30f)),
              modifier = Modifier.heightIn(min = 36.dp).testTag("menu_sign_out"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Logout,
                  contentDescription = null,
                  tint = StatusBadRed,
                  modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                  text = strings["Sign out"],
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = StatusBadRed,
                )
              }
            }
          }
        }
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
      ) {
        Text(
          strings["Language"],
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f),
        )
        LanguageChip(
          label = strings["العربية"],
          selected = language != "en",
          onClick = { onSetLanguage("ar") },
          modifier = Modifier.testTag("menu_language_ar"),
        )
        LanguageChip(
          label = strings["English"],
          selected = language == "en",
          onClick = { onSetLanguage("en") },
          modifier = Modifier.testTag("menu_language_en"),
        )
      }

      // Local Phone Storage Status Card
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = StatusOkGreen.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, StatusOkGreen.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(
              imageVector = Icons.Default.Save,
              contentDescription = null,
              tint = StatusOkGreen,
              modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text =
                  if (autoPhoneStorage) strings["Automatic phone saving is enabled"]
                  else strings["Saved only in the internal database"],
                style = MaterialTheme.typography.labelLarge,
                color = StatusOkGreen,
              )
              val lastStr =
                if (lastAutoSaveAt > 0L)
                  strings.format(" · Last saved: %s", timeSdf.format(Date(lastAutoSaveAt)))
                else ""
              Text(
                text = strings.format("%1\$d notes · %2\$d blocks%3\$s", totalCommentCellsCount, usedBlocksCount, lastStr),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Switch(
              checked = autoPhoneStorage,
              onCheckedChange = onToggleAutoPhoneStorage,
              modifier = Modifier.testTag("menu_auto_storage_switch"),
            )
          }
        }
      }

      MenuGroupHeader(strings["Phone storage and backups"])
      MenuItemRow(
        icon = Icons.Default.FolderOpen,
        title =
          if (hasExplicitStorageGrant) strings["Storage permission granted"]
          else strings["Allow phone storage access"],
        subtitle =
          if (hasExplicitStorageGrant)
            strings.format("Allowed folder: %s (tap to change)", storageFolderLabel)
          else strings["Tap to choose a phone folder and allow automatic saving there"],
        onClick = {
          onDismiss()
          onRequestStoragePermission()
        },
        modifier = Modifier.testTag("menu_storage_permission"),
      )
      MenuItemRow(
        icon = Icons.Default.Folder,
        title = strings.format("Files saved on phone (%d)", savedFilesCount),
        subtitle = strings["Browse and share saved PDF files and backups"],
        onClick = {
          onDismiss()
          onOpenSavedFiles()
        },
        modifier = Modifier.testTag("menu_saved_files"),
      )
      MenuItemRow(
        icon = Icons.Default.Backup,
        title = strings["Save a backup to phone"],
        subtitle = strings["Save a complete JSON backup in Downloads/PilingNotes"],
        onClick = {
          onDismiss()
          onExportBackupToPhone()
        },
        modifier = Modifier.testTag("menu_backup_phone"),
      )
      MenuItemRow(
        icon = Icons.Default.FolderOpen,
        title = strings["Save backup to a custom folder..."],
        subtitle = strings["Choose a save folder manually from the phone file manager"],
        onClick = {
          onDismiss()
          onExportBackupViaSaf()
        },
      )
      if (canManageProjectSettings) {
        MenuItemRow(
          icon = Icons.Default.Restore,
          title =
            if (armRestore) strings["Tap to confirm; current data will be replaced"]
            else strings["Restore a backup (JSON)"],
          subtitle = strings["Compatible with phone or web backup files"],
          isDanger = true,
          isArmed = armRestore,
          onClick = {
            if (!armRestore) {
              armRestore = true
            } else {
              armRestore = false
              onDismiss()
              onRestoreBackup()
            }
          },
        )
      }

      if (canManageReportSettings) {
        MenuGroupHeader(strings["Display and appearance"])
        MenuItemRow(
          icon = Icons.Default.Palette,
          title = strings["Customize colors and titles"],
          subtitle = strings["Change P6 color, report colors, font, and titles"],
          onClick = {
            onDismiss()
            onOpenAppearance()
          },
          modifier = Modifier.testTag("menu_appearance_item"),
        )
      }
      if (canManageReportSettings || canManageProjectSettings) {
        MenuGroupHeader(strings["Data and reports"])
        if (canManageProjectSettings) {
          MenuItemRow(
            icon = Icons.Default.MyLocation,
            title = strings["Center settings"],
            subtitle = strings["Default / no center / assign any pile — for rows 1–3"],
            onClick = {
              onDismiss()
              onOpenCenterSettings()
            },
            modifier = Modifier.testTag("menu_center_settings"),
          )
          MenuItemRow(
            icon = Icons.Default.Straighten,
            title = strings["Distance and automatic adjustment settings"],
            subtitle = strings["Automatic adjustment on save and movement comments"],
            onClick = {
              onDismiss()
              onOpenDistanceSettings()
            },
            modifier = Modifier.testTag("menu_distance_settings"),
          )
        }
        if (canManageReportSettings) {
          MenuItemRow(
            icon = Icons.Default.Checklist,
            title = strings["Report content"],
            subtitle = strings["Choose which comments are included in reports"],
            onClick = {
              onDismiss()
              onOpenReportContent()
            },
            modifier = Modifier.testTag("menu_report_content"),
          )
        }
        if (canManageProjectSettings) {
          MenuItemRow(
            icon = Icons.Default.Visibility,
            title = strings["Visible rows (1–3)"],
            subtitle = visibleRows.sorted().joinToString(" · ") { strings.format("Row %d", it) },
            onClick = {
              onDismiss()
              onOpenVisibleRows()
            },
            modifier = Modifier.testTag("menu_visible_rows"),
          )
          MenuItemRow(
            icon = Icons.Default.Visibility,
            title = strings["Visible lines (1–3)"],
            subtitle =
              visibleExteriorLines.sorted().joinToString(" · ") { "$linePrefix$it" }
                .ifEmpty { strings["Exterior lines hidden"] },
            onClick = {
              onDismiss()
              onOpenExteriorLines()
            },
            modifier = Modifier.testTag("menu_visible_exterior_lines"),
          )
          MenuItemRow(
            icon = Icons.Default.Straighten,
            title = strings["T-Jointing lines (1–54)"],
            subtitle =
              tJointLines.sorted().joinToString(" · ") { "$linePrefix$it" }
                .ifEmpty { strings["Not selected"] },
            onClick = {
              onDismiss()
              onOpenTJointLines()
            },
            modifier = Modifier.testTag("menu_t_joint_lines"),
          )
        }
      }
      MenuGroupHeader(strings["Slope direction"])
      MenuItemRow(
        icon = Icons.Default.SwapHoriz,
        title =
          if (slopeArrowFlip) strings["Slope arrow direction: reversed"]
          else strings["Slope arrow direction: default"],
        subtitle = strings["Tap to reverse the arrows in the slope column"],
        onClick = onToggleSlopeArrowFlip,
        modifier = Modifier.testTag("menu_slope_flip"),
      )
      MenuItemRow(
        icon = Icons.Default.WbSunny,
        title = strings["Field mode"],
        subtitle =
          if (fieldMode) strings["Enabled — high contrast and larger points for direct sunlight"]
          else strings["High contrast and larger points for on-site use"],
        isDanger = fieldMode,
        onClick = {
          onToggleFieldMode()
          onDismiss()
        },
      )

      // Theme selector row
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
      ) {
        listOf(
          "system" to strings["Automatic"],
          "light" to strings["Light"],
          "dark" to strings["Dark"],
        ).forEach { (key, label) ->
          SegmentChoiceButton(
            label = label,
            selected = themeMode == key,
            onClick = { onChangeThemeMode(key) },
            modifier = Modifier.weight(1f),
          )
        }
      }

      MenuItemRow(
        icon = Icons.Default.Edit,
        title = strings["Pen mode"],
        subtitle =
          if (penMode) strings["Enabled — one tap applies the selected type"]
          else strings["Enable fast input with a single tap"],
        isDanger = penMode,
        onClick = {
          onTogglePenMode()
          onDismiss()
        },
      )
      MenuItemRow(
        icon = Icons.Default.CheckBox,
        title = strings["Multi-select"],
        subtitle =
          if (multiSelectMode) strings["Enabled — select multiple points or lines for bulk editing"]
          else strings["Select a group of points or entire lines at once"],
        isDanger = multiSelectMode,
        onClick = {
          onToggleMultiSelect()
          onDismiss()
        },
      )

      MenuGroupHeader(strings["Slope (Excel / CSV)"])
      if (canManageProjectSettings) {
        MenuItemRow(
          icon = Icons.Default.UploadFile,
          title = strings["Upload a slope Excel / CSV file"],
          subtitle =
            strings.format(
              "An .xlsx or .csv file containing the slope angle for each line%s",
              if (importedBlocksCount > 0)
                strings.format(" · Imported: %d blocks", importedBlocksCount)
              else "",
            ),
          onClick = {
            onDismiss()
            onImportSlope()
          },
        )
      }
      MenuItemRow(
        icon = Icons.Default.Download,
        title = strings["Download an Excel template (.xlsx)"],
        subtitle = strings["Columns: Block, Row, Line, Slope, Direction"],
        onClick = {
          onDismiss()
          onExportSlopeTemplate()
        },
      )
      if (importedBlocksCount > 0 && canManageProjectSettings) {
        MenuItemRow(
          icon = Icons.Default.Delete,
          title = if (armClearSlope) strings["Tap again to confirm"] else strings["Delete imported slopes"],
          subtitle = strings["Return to the default B85 data"],
          isDanger = true,
          isArmed = armClearSlope,
          onClick = {
            if (!armClearSlope) {
              armClearSlope = true
            } else {
              armClearSlope = false
              onClearImportedSlope()
              onDismiss()
            }
          },
        )
      }

      MenuGroupHeader(strings["Line and comment tools"])
      MenuItemRow(
        icon = Icons.Default.AddComment,
        title = strings.format("Edit comment names and add new (%d)", customCommentsCount),
        subtitle = strings["Edit current comment titles and add custom comments with colors and symbols"],
        onClick = {
          onDismiss()
          onOpenCustomComments()
        },
        modifier = Modifier.testTag("menu_custom_comments_item"),
      )
      MenuItemRow(
        icon = Icons.Default.Explore,
        title =
          strings.format(
            "Set site directions (%s/%s)",
            siteDirections.normalizedLine1Dir,
            siteDirections.normalizedPile1Dir,
          ),
        subtitle = localizedSiteSummary(siteDirections, linePrefix, strings.language),
        onClick = {
          onDismiss()
          onOpenSiteDirections()
        },
        modifier = Modifier.testTag("menu_site_directions_item"),
      )
      MenuItemRow(
        icon = Icons.Default.Edit,
        title = strings.format("Change row prefix (%s)", linePrefix),
        subtitle =
          strings.format(
            "Current numbering: %1\$s1 – %1\$s%2\$d (available for all letters)",
            linePrefix,
            PilingConstants.LINES,
          ),
        onClick = {
          onDismiss()
          onOpenLinePrefixPicker()
        },
        modifier = Modifier.testTag("menu_line_prefix_item"),
      )
      MenuItemRow(
        icon = Icons.Default.Straighten,
        title = strings["Line distances"],
        subtitle = strings["Enter the distance between each pair of piles and calculate the minimum movement"],
        onClick = {
          onDismiss()
          onOpenLineDistances()
        },
      )
      MenuItemRow(
        icon = Icons.Default.Settings,
        title = strings["Distance limits — other rows (4–54)"],
        subtitle = strings["Minimum and maximum in meters for 11-pile rows"],
        onClick = {
          onDismiss()
          onOpenLimits()
        },
        modifier = Modifier.testTag("menu_standard_limits_item"),
      )
      MenuItemRow(
        icon = Icons.Default.Straighten,
        title = strings["Exterior distance limits (1–3)"],
        subtitle = strings["Dedicated independent window for Exterior rows (12 piles · center P7)"],
        onClick = {
          onDismiss()
          onOpenExteriorLimits()
        },
        modifier = Modifier.testTag("menu_exterior_limits_item"),
      )

      if (canWipeRows) {
        MenuGroupHeader(strings.format("Row %d", activeRow))
        MenuItemRow(
          icon = Icons.Default.Delete,
          title =
            if (armWipe) strings["Tap again to confirm"]
            else strings.format("Clear all comments in Row %d", activeRow),
          subtitle = strings["You can undo immediately after clearing"],
          isDanger = true,
          isArmed = armWipe,
          onClick = {
            if (!armWipe) {
              armWipe = true
            } else {
              armWipe = false
              onWipeCurrentRow()
              onDismiss()
            }
          },
        )
      }

      Spacer(Modifier.height(6.dp))
      OutlinedButton(
        onClick = onDismiss,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
      ) {
        Text(strings["Close"])
      }
    }
  }
}

@Composable
private fun MenuGroupHeader(title: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp),
  ) {
    Box(
      modifier =
        Modifier.width(3.dp)
          .height(14.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.primary)
    )
    Text(
      text = title,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.ExtraBold,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
private fun MenuItemRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  isDanger: Boolean = false,
  isArmed: Boolean = false,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  val bg =
    when {
      isArmed -> StatusBadRed
      else -> MaterialTheme.colorScheme.background
    }
  val border =
    when {
      isDanger -> StatusBadRed.copy(alpha = 0.55f)
      else -> ext.lineBorder
    }
  val titleColor =
    when {
      isArmed -> Color.White
      isDanger -> StatusBadRed
      else -> MaterialTheme.colorScheme.onSurface
    }
  val subColor = if (isArmed) Color.White.copy(alpha = 0.9f) else ext.mutedText

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = bg,
    border = BorderStroke(1.dp, border),
    modifier = modifier.fillMaxWidth().padding(bottom = 6.dp).heightIn(min = 52.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, ext.lineBorder, RoundedCornerShape(10.dp)),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (isDanger && !isArmed) StatusBadRed else MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.size(19.dp),
        )
      }
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge,
          color = titleColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = subColor,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedFilesSheet(
  files: List<SavedFileEntity>,
  onOpenFile: (SavedFileEntity) -> Unit,
  onShareFile: (SavedFileEntity) -> Unit,
  onRestoreBackup: (SavedFileEntity) -> Unit,
  onDeleteFile: (SavedFileEntity) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 16.dp)
    ) {
      SheetHeader(
        icon = Icons.Default.FolderOpen,
        title = strings["Files saved on phone"],
        subtitle =
          strings[
            "A record of PDF files, backups, and Excel templates in Downloads/PilingNotes and app storage."
          ],
      )

      if (files.isEmpty()) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.background,
          border = BorderStroke(1.dp, ext.lineBorder),
          modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Folder,
              contentDescription = null,
              tint = ext.mutedText,
              modifier = Modifier.size(36.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
              strings["No files exported yet"],
              style = MaterialTheme.typography.titleSmall,
            )
            Text(
              strings[
                "Save any PDF report or JSON backup and it will appear here for quick offline access."
              ],
              style = MaterialTheme.typography.bodySmall,
              color = ext.mutedText,
            )
          }
        }
      } else {
        files.forEach { f ->
          val icon =
            when (f.fileType) {
              "PDF" -> Icons.Default.Description
              "IMAGE" -> Icons.Default.Image
              "BACKUP", "AUTO_BACKUP" -> Icons.Default.Backup
              else -> Icons.Default.TableChart
            }
          val kb = (f.sizeBytes / 1024.0).let { String.format(Locale.US, "%.1f KB", maxOf(it, 0.1)) }
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.lineBorder),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
              Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = f.title,
                  style = MaterialTheme.typography.labelLarge,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${f.fileName} · $kb · ${sdf.format(Date(f.createdAt))}",
                  style = MaterialTheme.typography.bodySmall,
                  color = ext.mutedText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (f.fileType == "BACKUP" || f.fileType == "AUTO_BACKUP") {
                IconButton(onClick = { onRestoreBackup(f) }, modifier = Modifier.size(48.dp)) {
                  Icon(Icons.Default.Restore, contentDescription = strings["Restore backup"], tint = StatusOkGreen)
                }
              } else {
                IconButton(onClick = { onOpenFile(f) }, modifier = Modifier.size(48.dp)) {
                  Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = strings["Open"])
                }
              }
              IconButton(onClick = { onShareFile(f) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Share, contentDescription = strings["Share"])
              }
              IconButton(onClick = { onDeleteFile(f) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Delete, contentDescription = strings["Delete"], tint = StatusBadRed)
              }
            }
          }
        }
      }

      Spacer(Modifier.height(6.dp))
      OutlinedButton(
        onClick = onDismiss,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
      ) {
        Text(strings["Close"])
      }
    }
  }
}

private fun localizedNoteName(
  type: NoteType,
  customTitles: Map<String, String>,
  language: String,
): String = type.displayName(customTitles, language)

private fun localizedSiteSummary(
  directions: SiteDirections,
  linePrefix: String,
  language: String,
): String {
  val line1 = if (language == "en") directions.dirLabelEn(directions.normalizedLine1Dir) else directions.line1LabelAr()
  val lineEnd = if (language == "en") directions.dirLabelEn(directions.lineEndDir) else directions.lineEndLabelAr()
  val pile1 = if (language == "en") directions.dirLabelEn(directions.normalizedPile1Dir) else directions.pile1LabelAr()
  val pileEnd = if (language == "en") directions.dirLabelEn(directions.pileEndDir) else directions.pileEndLabelAr()
  return "${linePrefix}1 $line1 / ${linePrefix}${PilingConstants.LINES} $lineEnd · P1 $pile1 / P11–12 $pileEnd"
}

@Composable
private fun LanguageChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color =
      if (selected) AccentIndigo.copy(alpha = if (ext.isDark) 0.3f else 0.18f)
      else MaterialTheme.colorScheme.background,
    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) AccentIndigo else ext.lineBorder),
    modifier = modifier.height(34.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 14.dp),
    ) {
      Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
      )
    }
  }
}
