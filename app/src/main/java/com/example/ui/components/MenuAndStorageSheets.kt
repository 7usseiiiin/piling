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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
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
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.AccentTeal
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
      Text("فلتر الملاحظات", style = MaterialTheme.typography.titleLarge)
      Text(
        "اعرض نوعًا واحدًا وأخفِ باقي النقاط.",
        style = MaterialTheme.typography.bodySmall,
        color = ext.mutedText,
        modifier = Modifier.padding(bottom = 10.dp),
      )

      FilterOptionRow(
        title = "عرض الكل",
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
          title = t.displayName(noteTypeTitles),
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
        Text(
          text = "الكومنتات المخصصة",
          style = MaterialTheme.typography.labelMedium,
          color = ext.mutedText,
          modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
        )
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
        Text("إغلاق")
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
    color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background,
    border =
      BorderStroke(
        width = if (selected) 2.dp else 1.dp,
        color = if (selected) MaterialTheme.colorScheme.onSurface else ext.lineBorder,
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
            .background(if (selected) AccentTeal else ext.lineBorder)
            .padding(horizontal = 9.dp, vertical = 2.dp),
      ) {
        Text(
          text = count.toString(),
          style = MaterialTheme.typography.labelMedium,
          color = if (selected) Color(0xFF10222B) else ext.mutedText,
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
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ext = LocalPilingColors.current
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
      Text("القائمة والإعدادات", style = MaterialTheme.typography.titleLarge)
      Spacer(Modifier.height(8.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
      ) {
        Text(
          "اللغة",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f),
        )
        LanguageChip(
          label = "العربية",
          selected = language != "en",
          onClick = { onSetLanguage("ar") },
          modifier = Modifier.testTag("menu_language_ar"),
        )
        LanguageChip(
          label = "English",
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
                  if (autoPhoneStorage) "الحفظ التلقائي على الهاتف مفعّل"
                  else "الحفظ في قاعدة البيانات الداخلية فقط",
                style = MaterialTheme.typography.labelLarge,
                color = StatusOkGreen,
              )
              val lastStr =
                if (lastAutoSaveAt > 0L) " · آخر حفظ: ${timeSdf.format(Date(lastAutoSaveAt))}"
                else ""
              Text(
                text = "$totalCommentCellsCount ملاحظة · $usedBlocksCount بلوك$lastStr",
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

      MenuGroupHeader("التخزين على الهاتف والنسخ الاحتياطي")
      MenuItemRow(
        icon = Icons.Default.FolderOpen,
        title =
          if (hasExplicitStorageGrant) "صلاحية التخزين ممنوحة"
          else "السماح باستخدام التخزين على الهاتف",
        subtitle =
          if (hasExplicitStorageGrant) "المجلد المسموح: $storageFolderLabel (اضغط للتغيير)"
          else "اضغط لاختيار مجلد على الهاتف ومنح صلاحية الحفظ التلقائي فيه",
        onClick = {
          onDismiss()
          onRequestStoragePermission()
        },
        modifier = Modifier.testTag("menu_storage_permission"),
      )
      MenuItemRow(
        icon = Icons.Default.Folder,
        title = "الملفات المحفوظة على الهاتف ($savedFilesCount)",
        subtitle = "استعراض ومشاركة ملفات PDF والنسخ الاحتياطية المحفوظة",
        onClick = {
          onDismiss()
          onOpenSavedFiles()
        },
        modifier = Modifier.testTag("menu_saved_files"),
      )
      MenuItemRow(
        icon = Icons.Default.Backup,
        title = "حفظ نسخة احتياطية على الهاتف",
        subtitle = "حفظ JSON كامل في مجلد Downloads/PilingNotes",
        onClick = {
          onDismiss()
          onExportBackupToPhone()
        },
        modifier = Modifier.testTag("menu_backup_phone"),
      )
      MenuItemRow(
        icon = Icons.Default.FolderOpen,
        title = "حفظ النسخة الاحتياطية في مجلد مخصص...",
        subtitle = "اختيار مجلد الحفظ يدويًا من مدير ملفات الهاتف",
        onClick = {
          onDismiss()
          onExportBackupViaSaf()
        },
      )
      MenuItemRow(
        icon = Icons.Default.Restore,
        title = if (armRestore) "اضغط للتأكيد، سيستبدل البيانات الحالية" else "استعادة نسخة احتياطية (JSON)",
        subtitle = "متوافق مع ملفات النسخة الاحتياطية على الهاتف أو الويب",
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

      MenuGroupHeader("العرض والمظهر")
      MenuItemRow(
        icon = Icons.Default.Palette,
        title = "تخصيص الألوان والعناوين",
        subtitle = "تغيير لون P6 وألوان التقارير والخط وتعديل العناوين",
        onClick = {
          onDismiss()
          onOpenAppearance()
        },
        modifier = Modifier.testTag("menu_appearance_item"),
      )
      MenuGroupHeader("البيانات والتقارير")
      MenuItemRow(
        icon = Icons.Default.MyLocation,
        title = "إعداد السنتر",
        subtitle = "افتراضي / بدون سنتر / تعيين أي بايل — للصفوف 1–3",
        onClick = {
          onDismiss()
          onOpenCenterSettings()
        },
        modifier = Modifier.testTag("menu_center_settings"),
      )
      MenuItemRow(
        icon = Icons.Default.Straighten,
        title = "إعدادات المسافات والضبط التلقائي",
        subtitle = "الضبط التلقائي عند الحفظ وكومنتات التحريك",
        onClick = {
          onDismiss()
          onOpenDistanceSettings()
        },
        modifier = Modifier.testTag("menu_distance_settings"),
      )
      MenuItemRow(
        icon = Icons.Default.Checklist,
        title = "محتوى التقارير",
        subtitle = "تحديد الكومنتات التي تُستخرج في التقارير",
        onClick = {
          onDismiss()
          onOpenReportContent()
        },
        modifier = Modifier.testTag("menu_report_content"),
      )
      MenuGroupHeader("اتجاه الميل")
      MenuItemRow(
        icon = Icons.Default.SwapHoriz,
        title = if (slopeArrowFlip) "اتجاه سهم الميل: معكوس" else "اتجاه سهم الميل: افتراضي",
        subtitle = "اضغط لتبديل اتجاه الأسهم في عمود الميل",
        onClick = onToggleSlopeArrowFlip,
        modifier = Modifier.testTag("menu_slope_flip"),
      )
      MenuItemRow(
        icon = Icons.Default.WbSunny,
        title = "الوضع الميداني",
        subtitle =
          if (fieldMode) "مفعّل — تباين عالٍ ونقاط أكبر للشمس المباشرة"
          else "تباين عالٍ ونقاط أكبر للاستخدام في الموقع",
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
        listOf("system" to "تلقائي", "light" to "فاتح", "dark" to "داكن").forEach { (key, label) ->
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
        title = "وضع القلم",
        subtitle = if (penMode) "مفعّل — نقرة واحدة لتطبيق النوع" else "تفعيل الإدخال السريع بنقرة واحدة",
        isDanger = penMode,
        onClick = {
          onTogglePenMode()
          onDismiss()
        },
      )
      MenuItemRow(
        icon = Icons.Default.CheckBox,
        title = "التحديد المتعدد",
        subtitle =
          if (multiSelectMode) "مفعّل — حدد عدة نقاط أو خطوط للتعديل الجماعي"
          else "تحديد مجموعة نقاط أو خطوط كاملة دفعة واحدة",
        isDanger = multiSelectMode,
        onClick = {
          onToggleMultiSelect()
          onDismiss()
        },
      )

      MenuGroupHeader("الميل (Slope)")
      MenuItemRow(
        icon = Icons.Default.UploadFile,
        title = "رفع ملف Excel / CSV للميل",
        subtitle =
          "ملف .xlsx أو .csv فيه زاوية الميل لكل خط" +
            if (importedBlocksCount > 0) " · مستورد: $importedBlocksCount بلوك" else "",
        onClick = {
          onDismiss()
          onImportSlope()
        },
      )
      MenuItemRow(
        icon = Icons.Default.Download,
        title = "تنزيل نموذج Excel (.xlsx)",
        subtitle = "الأعمدة: Block, Row, Line, Slope, Direction",
        onClick = {
          onDismiss()
          onExportSlopeTemplate()
        },
      )
      if (importedBlocksCount > 0) {
        MenuItemRow(
          icon = Icons.Default.Delete,
          title = if (armClearSlope) "اضغط مرة أخرى للتأكيد" else "حذف الميل المستورد",
          subtitle = "الرجوع لبيانات B85 الافتراضية",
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

      MenuGroupHeader("أدوات الخطوط والكومنتات")
      MenuItemRow(
        icon = Icons.Default.AddComment,
        title = "تعديل أسماء الكومنتات وإضافة جديد ($customCommentsCount)",
        subtitle = "تعديل عناوين الكومنتات الحالية وإضافة كومنتات مخصصة بألوان ورموز",
        onClick = {
          onDismiss()
          onOpenCustomComments()
        },
        modifier = Modifier.testTag("menu_custom_comments_item"),
      )
      MenuItemRow(
        icon = Icons.Default.Explore,
        title = "تحديد اتجاهات الموقع (${siteDirections.normalizedLine1Dir}/${siteDirections.normalizedPile1Dir})",
        subtitle = siteDirections.fullSummaryAr(linePrefix),
        onClick = {
          onDismiss()
          onOpenSiteDirections()
        },
        modifier = Modifier.testTag("menu_site_directions_item"),
      )
      MenuItemRow(
        icon = Icons.Default.Edit,
        title = "تغيير حرف الصف ($linePrefix)",
        subtitle = "الترقيم الحالي: ${linePrefix}1 – ${linePrefix}${PilingConstants.LINES} (متاح لجميع الحروف)",
        onClick = {
          onDismiss()
          onOpenLinePrefixPicker()
        },
        modifier = Modifier.testTag("menu_line_prefix_item"),
      )
      MenuItemRow(
        icon = Icons.Default.Straighten,
        title = "مسافات الخط",
        subtitle = "إدخال المسافة بين كل بايلين وحساب أقل تحريك",
        onClick = {
          onDismiss()
          onOpenLineDistances()
        },
      )
      MenuItemRow(
        icon = Icons.Default.Settings,
        title = "حدود المسافات — باقي الصفوف (4–54)",
        subtitle = "الحد الأدنى والأقصى بالمتر لصفوف 11 بايل",
        onClick = {
          onDismiss()
          onOpenLimits()
        },
        modifier = Modifier.testTag("menu_standard_limits_item"),
      )
      MenuItemRow(
        icon = Icons.Default.Straighten,
        title = "حدود مسافات Exterior (1–3)",
        subtitle = "نافذة مخصصة ومستقلة لصفوف Exterior (12 بايل · السنتر P7)",
        onClick = {
          onDismiss()
          onOpenExteriorLimits()
        },
        modifier = Modifier.testTag("menu_exterior_limits_item"),
      )

      MenuGroupHeader("Row $activeRow")
      MenuItemRow(
        icon = Icons.Default.Delete,
        title = if (armWipe) "اضغط مرة أخرى للتأكيد" else "مسح جميع كومنتات Row $activeRow",
        subtitle = "يمكن التراجع مباشرة بعد المسح",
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

      Spacer(Modifier.height(6.dp))
      OutlinedButton(
        onClick = onDismiss,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
      ) {
        Text("إغلاق")
      }
    }
  }
}

@Composable
private fun MenuGroupHeader(title: String) {
  val ext = LocalPilingColors.current
  Text(
    text = title,
    style = MaterialTheme.typography.labelMedium,
    color = ext.mutedText,
    modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
  )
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
      Text("الملفات المحفوظة على الهاتف", style = MaterialTheme.typography.titleLarge)
      Text(
        "سجل ملفات PDF والنسخ الاحتياطية ونماذج Excel المحفوظة في مجلد Downloads/PilingNotes وذاكرة التطبيق.",
        style = MaterialTheme.typography.bodySmall,
        color = ext.mutedText,
        modifier = Modifier.padding(bottom = 12.dp),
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
              "لا توجد ملفات مصدّرة بعد",
              style = MaterialTheme.typography.titleSmall,
            )
            Text(
              "احفظ أي تقرير PDF أو نسخة احتياطية JSON لتظهر هنا للوصول السريع دون إنترنت.",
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
                  Icon(Icons.Default.Restore, contentDescription = "استعادة النسخة", tint = StatusOkGreen)
                }
              } else {
                IconButton(onClick = { onOpenFile(f) }, modifier = Modifier.size(48.dp)) {
                  Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "فتح")
                }
              }
              IconButton(onClick = { onShareFile(f) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Share, contentDescription = "مشاركة")
              }
              IconButton(onClick = { onDeleteFile(f) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = StatusBadRed)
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
        Text("إغلاق")
      }
    }
  }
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
      if (selected) AccentTeal.copy(alpha = if (ext.isDark) 0.3f else 0.18f)
      else MaterialTheme.colorScheme.background,
    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) AccentTeal else ext.lineBorder),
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
