package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.PilingMath
import com.example.domain.model.ReportAppearanceConfig
import com.example.ui.theme.LocalPilingColors

private data class ColorOption(val hex: String, val label: String)

private val P6_PALETTE =
  listOf(
    ColorOption("#0284C7", "سماوي"),
    ColorOption("#0F766E", "تركواز"),
    ColorOption("#4338CA", "نيلي"),
    ColorOption("#14B8A6", "فيروزي"),
    ColorOption("#0B7A3B", "زمردي"),
    ColorOption("#7C4DFF", "بنفسجي"),
    ColorOption("#D6336C", "وردي"),
    ColorOption("#E0560B", "برتقالي"),
    ColorOption("#10222B", "كحلي"),
  )

private val REPORT_DARK_PALETTE =
  listOf(
    ColorOption("#10222B", "كحلي داكن"),
    ColorOption("#1E293B", "رمادي فولاذي"),
    ColorOption("#0F172A", "ليلي"),
    ColorOption("#1E3A8A", "أزرق ملكي"),
    ColorOption("#134E4A", "زمردي داكن"),
    ColorOption("#3B0764", "أرجواني داكن"),
    ColorOption("#7C2D12", "بني هندسي"),
    ColorOption("#334155", "أردوازي"),
  )

private val ACCENT_PALETTE =
  listOf(
    ColorOption("#0F766E", "تركواز"),
    ColorOption("#0284C7", "سماوي"),
    ColorOption("#1F9D55", "أخضر"),
    ColorOption("#E0560B", "برتقالي"),
    ColorOption("#7C4DFF", "بنفسجي"),
    ColorOption("#D6336C", "قرمزي"),
    ColorOption("#14B8A6", "فيروزي"),
    ColorOption("#10222B", "كحلي"),
  )

private val TEXT_PALETTE =
  listOf(
    ColorOption("#10222B", "أسود كحلي"),
    ColorOption("#0F172A", "أسود فحمي"),
    ColorOption("#1E293B", "رمادي داكن"),
    ColorOption("#1E3A8A", "أزرق داكن"),
    ColorOption("#065F46", "أخضر داكن"),
    ColorOption("#7C2D12", "بني داكن"),
    ColorOption("#4C1D95", "بنفسجي داكن"),
    ColorOption("#881337", "عنابي"),
  )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSettingsSheet(
  current: ReportAppearanceConfig,
  onSave: (ReportAppearanceConfig) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ext = LocalPilingColors.current

  var reportTitle by remember(current) { mutableStateOf(current.reportTitle) }
  var dashboardTitle by remember(current) { mutableStateOf(current.dashboardTitle) }
  var rowScreenTitle by remember(current) { mutableStateOf(current.rowScreenTitle) }
  var fixedSlopeLabel by remember(current) { mutableStateOf(current.fixedSlopeLabel) }
  var actualSlopeLabel by remember(current) { mutableStateOf(current.actualSlopeLabel) }

  var p6ColorHex by remember(current) { mutableStateOf(current.p6ColorHex) }
  var titleColorHex by remember(current) { mutableStateOf(current.titleColorHex) }
  var textColorHex by remember(current) { mutableStateOf(current.textColorHex) }
  var reportHeaderBgHex by remember(current) { mutableStateOf(current.reportHeaderBgHex) }
  var reportAccentHex by remember(current) { mutableStateOf(current.reportAccentHex) }
  var slopeHeaderHex by remember(current) { mutableStateOf(current.slopeHeaderHex) }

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
          .padding(bottom = 18.dp)
          .testTag("appearance_settings_sheet")
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Palette,
          contentDescription = null,
          tint = PilingMath.parseComposeColor(p6ColorHex, Color(0xFF0284C7)),
        )
        Text(
          text = "تخصيص الألوان والعناوين",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.ExtraBold,
        )
      }

      // Live Mini Preview Card
      val previewTitleColor = PilingMath.parseComposeColor(titleColorHex, Color(0xFF10222B))
      val previewTextColor = PilingMath.parseComposeColor(textColorHex, Color(0xFF10222B))
      val previewP6Color = PilingMath.parseComposeColor(p6ColorHex, Color(0xFF0284C7))
      val previewHeaderBg = PilingMath.parseComposeColor(reportHeaderBgHex, Color(0xFF10222B))
      val previewAccent = PilingMath.parseComposeColor(reportAccentHex, Color(0xFF0F766E))
      val previewSlopeHdr = PilingMath.parseComposeColor(slopeHeaderHex, Color(0xFF1E293B))

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, ext.lineBorder),
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(6.dp))
                  .background(previewHeaderBg)
                  .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
              Text(
                text = "B12 - R1",
                style = MaterialTheme.typography.labelSmall,
                color = contrastComposeText(previewHeaderBg),
                fontWeight = FontWeight.Bold,
              )
            }
            Text(
              text = reportTitle.ifBlank { "Mechanical pilling self 4" },
              style = MaterialTheme.typography.titleSmall,
              color = previewTitleColor,
              fontWeight = FontWeight.ExtraBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
          }
          Spacer(Modifier.height(6.dp))
          Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(previewAccent))
          Spacer(Modifier.height(8.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(previewHeaderBg)
                .padding(horizontal = 8.dp, vertical = 6.dp),
          ) {
            Text(
              text = "C1",
              style = MaterialTheme.typography.labelSmall,
              color = contrastComposeText(previewHeaderBg),
            )
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(4.dp))
                  .background(previewSlopeHdr)
                  .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
              Text(
                text = fixedSlopeLabel.ifBlank { "ثابت" },
                style = MaterialTheme.typography.labelSmall,
                color = contrastComposeText(previewSlopeHdr),
              )
            }
            Spacer(Modifier.weight(1f))
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(5.dp))
                  .background(previewP6Color)
                  .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
              Text(
                text = "P6",
                style = MaterialTheme.typography.labelSmall,
                color = contrastComposeText(previewP6Color),
                fontWeight = FontWeight.ExtraBold,
              )
            }
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(4.dp))
                  .background(previewP6Color.copy(alpha = 0.22f))
                  .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
              Text(
                text = actualSlopeLabel.ifBlank { "فعلي" },
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
              )
            }
          }
          Spacer(Modifier.height(6.dp))
          Text(
            text = "معاينة لون الخط والنصوص في التقرير · ${dashboardTitle.ifBlank { "لوحة التحكم" }}",
            style = MaterialTheme.typography.bodySmall,
            color = previewTextColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      // Section 1: Editable Titles
      Text(
        text = "تعديل العناوين",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.padding(bottom = 8.dp),
      )
      OutlinedTextField(
        value = reportTitle,
        onValueChange = { if (it.length <= 45) reportTitle = it },
        label = { Text("عنوان التقرير الرئيسي") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("appearance_report_title_input"),
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
      ) {
        OutlinedTextField(
          value = dashboardTitle,
          onValueChange = { if (it.length <= 28) dashboardTitle = it },
          label = { Text("عنوان لوحة التحكم") },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("appearance_dashboard_title_input"),
        )
        OutlinedTextField(
          value = rowScreenTitle,
          onValueChange = { if (it.length <= 28) rowScreenTitle = it },
          label = { Text("عنوان شاشة الصفوف") },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("appearance_row_title_input"),
        )
      }
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
      ) {
        OutlinedTextField(
          value = fixedSlopeLabel,
          onValueChange = { if (it.length <= 12) fixedSlopeLabel = it },
          label = { Text("عنوان الميل الثابت") },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("appearance_fixed_slope_label_input"),
        )
        OutlinedTextField(
          value = actualSlopeLabel,
          onValueChange = { if (it.length <= 12) actualSlopeLabel = it },
          label = { Text("عنوان الميل الفعلي") },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("appearance_actual_slope_label_input"),
        )
      }

      HorizontalDivider(color = ext.lineBorder, modifier = Modifier.padding(vertical = 6.dp))

      // Section 2: Colors
      Text(
        text = "ألوان P6 والتقارير والخط والعناوين",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
      )

      ColorPaletteRow(
        title = "لون السنتر (P6 / P7 Exterior) في التقارير والشبكة",
        selectedHex = p6ColorHex,
        options = P6_PALETTE,
        tagPrefix = "p6",
        onSelect = { p6ColorHex = it },
      )
      ColorPaletteRow(
        title = "لون ترويسة الجدول والأعمدة",
        selectedHex = reportHeaderBgHex,
        options = REPORT_DARK_PALETTE,
        tagPrefix = "header_bg",
        onSelect = { reportHeaderBgHex = it },
      )
      ColorPaletteRow(
        title = "لون الشريط الفاصل للتقارير",
        selectedHex = reportAccentHex,
        options = ACCENT_PALETTE,
        tagPrefix = "accent",
        onSelect = { reportAccentHex = it },
      )
      ColorPaletteRow(
        title = "لون عمود الميل الثابت",
        selectedHex = slopeHeaderHex,
        options = REPORT_DARK_PALETTE,
        tagPrefix = "slope",
        onSelect = { slopeHeaderHex = it },
      )
      ColorPaletteRow(
        title = "لون العناوين",
        selectedHex = titleColorHex,
        options = TEXT_PALETTE,
        tagPrefix = "title_color",
        onSelect = { titleColorHex = it },
      )
      ColorPaletteRow(
        title = "لون الخط والنصوص",
        selectedHex = textColorHex,
        options = TEXT_PALETTE,
        tagPrefix = "text_color",
        onSelect = { textColorHex = it },
      )

      Spacer(Modifier.height(10.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = {
            val def = ReportAppearanceConfig()
            reportTitle = def.reportTitle
            dashboardTitle = def.dashboardTitle
            rowScreenTitle = def.rowScreenTitle
            fixedSlopeLabel = def.fixedSlopeLabel
            actualSlopeLabel = def.actualSlopeLabel
            p6ColorHex = def.p6ColorHex
            titleColorHex = def.titleColorHex
            textColorHex = def.textColorHex
            reportHeaderBgHex = def.reportHeaderBgHex
            reportAccentHex = def.reportAccentHex
            slopeHeaderHex = def.slopeHeaderHex
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.heightIn(min = 48.dp).testTag("appearance_reset_button"),
        ) {
          Icon(Icons.Default.RestartAlt, contentDescription = null)
          Spacer(Modifier.width(4.dp))
          Text("الافتراضي")
        }

        Button(
          onClick = {
            val def = ReportAppearanceConfig()
            onSave(
              ReportAppearanceConfig(
                reportTitle = reportTitle.trim().ifEmpty { def.reportTitle },
                dashboardTitle = dashboardTitle.trim().ifEmpty { def.dashboardTitle },
                rowScreenTitle = rowScreenTitle.trim().ifEmpty { def.rowScreenTitle },
                fixedSlopeLabel = fixedSlopeLabel.trim().ifEmpty { def.fixedSlopeLabel },
                actualSlopeLabel = actualSlopeLabel.trim().ifEmpty { def.actualSlopeLabel },
                p6ColorHex = p6ColorHex,
                titleColorHex = titleColorHex,
                textColorHex = textColorHex,
                reportHeaderBgHex = reportHeaderBgHex,
                reportAccentHex = reportAccentHex,
                slopeHeaderHex = slopeHeaderHex,
              )
            )
            onDismiss()
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("appearance_save_button"),
        ) {
          Text("حفظ وتطبيق")
        }
      }
    }
  }
}

@Composable
private fun ColorPaletteRow(
  title: String,
  selectedHex: String,
  options: List<ColorOption>,
  tagPrefix: String,
  onSelect: (String) -> Unit,
) {
  val ext = LocalPilingColors.current
  Column(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = options.firstOrNull { it.hex.equals(selectedHex, ignoreCase = true) }?.label ?: selectedHex,
        style = MaterialTheme.typography.labelSmall,
        color = ext.mutedText,
      )
    }
    Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      options.chunked(5).forEach { rowOptions ->
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          rowOptions.forEach { opt ->
            val selected = opt.hex.equals(selectedHex, ignoreCase = true)
            val c = PilingMath.parseComposeColor(opt.hex, Color.Black)
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(44.dp)
                  .clip(CircleShape)
                  .background(c)
                  .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else ext.lineBorder,
                    shape = CircleShape,
                  )
                  .clickable { onSelect(opt.hex) }
                  .testTag("color_${tagPrefix}_${opt.hex.removePrefix("#")}"),
            ) {
              if (selected) {
                Icon(
                  imageVector = Icons.Default.Check,
                  contentDescription = opt.label,
                  tint = contrastComposeText(c),
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

private fun contrastComposeText(bg: Color): Color {
  val luma = 0.299f * bg.red + 0.587f * bg.green + 0.114f * bg.blue
  return if (luma > 0.66f) Color(0xFF10222B) else Color.White
}
