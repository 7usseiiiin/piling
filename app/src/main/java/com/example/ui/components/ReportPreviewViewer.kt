package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.CenterSlopeActual
import com.example.domain.model.PileNotes
import com.example.domain.model.ReportMode
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.AccentTeal
import kotlin.math.roundToInt

@Composable
internal fun ReportSummaryStrip(
  block: String,
  row: Int,
  rowCells: Map<PointCoordCompat, PileNotes> = emptyMap(),
  commentedPilesCount: Int,
  activeLinesCount: Int,
  distancesCount: Int,
  actualSlopesCount: Int,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  val pills =
    listOf(
      "النطاق" to "$block · Row $row",
      "بايلات معلّقة" to commentedPilesCount.toString(),
      "صفوف نشطة" to activeLinesCount.toString(),
      "مسافات" to distancesCount.toString(),
      "ميل فعلي" to actualSlopesCount.toString(),
    )

  Row(
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .testTag("report_summary_bar"),
  ) {
    pills.forEachIndexed { idx, (label, value) ->
      Surface(
        shape = RoundedCornerShape(12.dp),
        color =
          if (idx == 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
          else MaterialTheme.colorScheme.surface,
        border =
          BorderStroke(
            1.dp,
            if (idx == 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else ext.lineBorder,
          ),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color =
              if (idx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ext.mutedText,
          )
        }
      }
    }
  }
}

internal typealias PointCoordCompat = com.example.domain.model.PointCoord

internal fun computeRowReportStats(
  rowCells: Map<com.example.domain.model.PointCoord, PileNotes>,
  rowActualSlopes: Map<Int, CenterSlopeActual>,
): RowReportStats {
  val commentedPiles = rowCells.values.count { it.hasAnyComment() }
  val activeLines =
    (rowCells.filter { !it.value.isCompletelyEmpty() }.keys.map { it.line } +
      rowActualSlopes.filter { it.value.v.isNotBlank() || it.value.rel.isNotBlank() }.keys)
      .distinct()
      .size
  val distancesCount = rowCells.values.count { it.lineDist?.v?.isNotBlank() == true }
  val actualSlopesCount = rowActualSlopes.values.count { it.v.isNotBlank() || it.rel.isNotBlank() }
  return RowReportStats(
    commentedPiles = commentedPiles,
    activeLines = activeLines,
    distancesCount = distancesCount,
    actualSlopesCount = actualSlopesCount,
  )
}

internal data class RowReportStats(
  val commentedPiles: Int,
  val activeLines: Int,
  val distancesCount: Int,
  val actualSlopesCount: Int,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ZoomableA4Preview(
  bitmaps: List<Bitmap>,
  row: Int,
  block: String,
  mode: ReportMode,
  isBusyPreview: Boolean,
  onOpenFullscreen: (pageIndex: Int) -> Unit,
) {
  val ext = LocalPilingColors.current
  var selectedPage by remember(bitmaps, mode, row, block) { mutableIntStateOf(0) }
  var showAllPages by remember(bitmaps, mode) { mutableStateOf(false) }
  var scale by remember(bitmaps, selectedPage, showAllPages) { mutableFloatStateOf(1f) }
  var offsetX by remember(bitmaps, selectedPage, showAllPages) { mutableFloatStateOf(0f) }
  var offsetY by remember(bitmaps, selectedPage, showAllPages) { mutableFloatStateOf(0f) }
  var containerSize by remember { mutableStateOf(IntSize.Zero) }

  fun applyZoom(nextScale: Float) {
    val clamped = nextScale.coerceIn(1f, 4f)
    scale = clamped
    if (clamped <= 1.02f) {
      scale = 1f
      offsetX = 0f
      offsetY = 0f
    } else {
      val maxX = ((clamped - 1f) * containerSize.width) / 2f
      val maxY = ((clamped - 1f) * containerSize.height) / 2f
      offsetX = offsetX.coerceIn(-maxX, maxX)
      offsetY = offsetY.coerceIn(-maxY, maxY)
    }
  }

  val transformState =
    rememberTransformableState { zoomChange, panChange, _ ->
      val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
      scale = nextScale
      if (nextScale <= 1.02f) {
        scale = 1f
        offsetX = 0f
        offsetY = 0f
      } else {
        val maxX = ((nextScale - 1f) * containerSize.width) / 2f
        val maxY = ((nextScale - 1f) * containerSize.height) / 2f
        offsetX = (offsetX + panChange.x).coerceIn(-maxX, maxX)
        offsetY = (offsetY + panChange.y).coerceIn(-maxY, maxY)
      }
    }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(MaterialTheme.colorScheme.surface)
        .border(1.dp, ext.lineBorder, RoundedCornerShape(16.dp))
        .padding(12.dp)
        .testTag("report_preview_card")
  ) {
    when {
      isBusyPreview && bitmaps.isEmpty() -> {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
          modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
        ) {
          CircularProgressIndicator(modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
          Spacer(Modifier.height(10.dp))
          Text(
            text = "جارٍ تجهيز معاينة صفحات A4...",
            style = MaterialTheme.typography.bodyMedium,
            color = ext.mutedText,
          )
        }
      }

      bitmaps.isEmpty() -> {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
          modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 12.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.background)
                .border(1.dp, ext.lineBorder, CircleShape),
          ) {
            Icon(
              imageVector = Icons.Default.Description,
              contentDescription = null,
              tint = ext.mutedText,
            )
          }
          Spacer(Modifier.height(10.dp))
          Text(
            text = "لا توجد ملاحظات مسجلة في Row $row لإنشاء معاينة ${mode.label}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = ext.mutedText,
            textAlign = TextAlign.Center,
          )
          Text(
            text = "أضف ملاحظات أو مسافات من شبكة الحفر لتظهر صفحة A4 الجاهزة للطباعة هنا.",
            style = MaterialTheme.typography.bodySmall,
            color = ext.mutedText,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
          )
        }
      }

      else -> {
        val safePage = selectedPage.coerceIn(0, bitmaps.lastIndex)
        // Toolbar header
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text =
                if (showAllPages) "معاينة A4 · كل الصفحات (${bitmaps.size})"
                else "معاينة A4 · صفحة ${safePage + 1} من ${bitmaps.size}",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "$block · ${mode.label} · ${(scale * 100).roundToInt()}%",
              style = MaterialTheme.typography.labelSmall,
              color = ext.mutedText,
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Surface(
              onClick = { applyZoom(scale - 0.5f) },
              enabled = scale > 1.05f,
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.background,
              border = BorderStroke(1.dp, ext.lineBorder),
              modifier = Modifier.heightIn(min = 48.dp).testTag("preview_zoom_out_button"),
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                Icon(
                  imageVector = Icons.Default.ZoomOut,
                  contentDescription = "تصغير",
                  modifier = Modifier.size(18.dp),
                )
              }
            }

            if (scale > 1.05f) {
              Surface(
                onClick = { applyZoom(1f) },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, ext.lineBorder),
                modifier = Modifier.heightIn(min = 48.dp).testTag("preview_zoom_reset_button"),
              ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                  Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "إعادة ضبط التكبير",
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }

            Surface(
              onClick = { applyZoom(scale + 0.5f) },
              enabled = scale < 3.95f,
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.background,
              border = BorderStroke(1.dp, ext.lineBorder),
              modifier = Modifier.heightIn(min = 48.dp).testTag("preview_zoom_in_button"),
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                Icon(
                  imageVector = Icons.Default.ZoomIn,
                  contentDescription = "تكبير",
                  modifier = Modifier.size(18.dp),
                )
              }
            }

            Surface(
              onClick = { onOpenFullscreen(safePage) },
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
              modifier = Modifier.heightIn(min = 48.dp).testTag("report_fullscreen_button"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Fullscreen,
                  contentDescription = "ملء الشاشة",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                  text = "تكبير كامل",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }

        // Multi-page navigation chips
        if (bitmaps.size > 1) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
          ) {
            bitmaps.forEachIndexed { idx, _ ->
              val active = !showAllPages && safePage == idx
              Surface(
                onClick = {
                  showAllPages = false
                  selectedPage = idx
                },
                shape = RoundedCornerShape(10.dp),
                color =
                  if (active) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.background,
                border =
                  BorderStroke(
                    1.dp,
                    if (active) MaterialTheme.colorScheme.primary else ext.lineBorder,
                  ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("preview_page_chip_${idx + 1}"),
              ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                  Text(
                    text = "صفحة ${idx + 1}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color =
                      if (active) MaterialTheme.colorScheme.onPrimary
                      else MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
            Surface(
              onClick = { showAllPages = !showAllPages },
              shape = RoundedCornerShape(10.dp),
              color =
                if (showAllPages) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.background,
              border =
                BorderStroke(
                  1.dp,
                  if (showAllPages) MaterialTheme.colorScheme.primary else ext.lineBorder,
                ),
              modifier = Modifier.heightIn(min = 48.dp).testTag("preview_all_pages_chip"),
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                Text(
                  text = "كل الصفحات",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = if (showAllPages) FontWeight.Bold else FontWeight.Medium,
                  color =
                    if (showAllPages) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        // Interactive zoom/pan surface
        val pagesToRender = if (showAllPages) bitmaps else listOf(bitmaps[safePage])
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier =
            Modifier.fillMaxWidth()
              .clipToBounds()
              .onSizeChanged { containerSize = it }
              .transformable(
                state = transformState,
                canPan = { scale > 1.02f },
              )
              .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offsetX
                translationY = offsetY
              },
        ) {
          pagesToRender.forEachIndexed { renderIdx, bmp ->
            val pageNum = if (showAllPages) renderIdx else safePage
            Image(
              bitmap = bmp.asImageBitmap(),
              contentDescription = "معاينة صفحة التقرير ${pageNum + 1}",
              contentScale = ContentScale.FillWidth,
              modifier =
                Modifier.fillMaxWidth()
                  .aspectRatio(794f / 1123f)
                  .clip(RoundedCornerShape(8.dp))
                  .background(Color.White)
                  .border(1.dp, ext.lineBorder, RoundedCornerShape(8.dp))
                  .clickable { applyZoom(if (scale > 1.2f) 1f else 2f) },
            )
          }
        }

        Text(
          text = "اضغط على الورقة أو اسحب بإصبعين للتكبير والتحريك · أو افتح العرض الكامل",
          style = MaterialTheme.typography.labelSmall,
          color = ext.mutedText,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
      }
    }
  }
}

@Composable
internal fun FullscreenReportPreviewDialog(
  bitmaps: List<Bitmap>,
  initialPage: Int,
  block: String,
  row: Int,
  mode: ReportMode,
  isBusyExport: Boolean,
  onSavePdf: () -> Unit,
  onSaveImage: () -> Unit,
  onSharePdf: () -> Unit,
  onDismiss: () -> Unit,
) {
  if (bitmaps.isEmpty()) return
  var currentPage by remember(bitmaps, initialPage) {
    mutableIntStateOf(initialPage.coerceIn(0, bitmaps.lastIndex))
  }
  var scale by remember(currentPage, bitmaps) { mutableFloatStateOf(1f) }
  var offsetX by remember(currentPage, bitmaps) { mutableFloatStateOf(0f) }
  var offsetY by remember(currentPage, bitmaps) { mutableFloatStateOf(0f) }
  var canvasSize by remember { mutableStateOf(IntSize.Zero) }

  fun setZoom(next: Float) {
    val clamped = next.coerceIn(1f, 4.5f)
    scale = clamped
    if (clamped <= 1.02f) {
      scale = 1f
      offsetX = 0f
      offsetY = 0f
    } else {
      val maxX = ((clamped - 1f) * canvasSize.width) / 2f
      val maxY = ((clamped - 1f) * canvasSize.height) / 2f
      offsetX = offsetX.coerceIn(-maxX, maxX)
      offsetY = offsetY.coerceIn(-maxY, maxY)
    }
  }

  val transformState =
    rememberTransformableState { zoomChange, panChange, _ ->
      val next = (scale * zoomChange).coerceIn(1f, 4.5f)
      scale = next
      if (next <= 1.02f) {
        scale = 1f
        offsetX = 0f
        offsetY = 0f
      } else {
        val maxX = ((next - 1f) * canvasSize.width) / 2f
        val maxY = ((next - 1f) * canvasSize.height) / 2f
        offsetX = (offsetX + panChange.x).coerceIn(-maxX, maxX)
        offsetY = (offsetY + panChange.y).coerceIn(-maxY, maxY)
      }
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      color = Color(0xFF0B1419),
      contentColor = Color.White,
      modifier = Modifier.fillMaxSize().testTag("report_fullscreen_dialog"),
    ) {
      Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
      ) {
        // Top header bar
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().background(Color(0xFF13222B)).padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${mode.label} · $block - Row $row",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.ExtraBold,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "صفحة ${currentPage + 1} من ${bitmaps.size} · ${(scale * 100).roundToInt()}%",
              style = MaterialTheme.typography.labelSmall,
              color = AccentTeal,
            )
          }

          IconButton(
            onClick = { setZoom(1f) },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Refresh,
              contentDescription = "إعادة ضبط",
              tint = Color.White,
            )
          }

          IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(48.dp).testTag("fullscreen_close_button"),
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "إغلاق المعاينة",
              tint = Color.White,
            )
          }
        }

        // Interactive A4 paper viewport
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              .clipToBounds()
              .onSizeChanged { canvasSize = it }
              .transformable(state = transformState)
              .padding(10.dp),
        ) {
          Image(
            bitmap = bitmaps[currentPage].asImageBitmap(),
            contentDescription = "معاينة كاملة صفحة ${currentPage + 1}",
            contentScale = ContentScale.Fit,
            modifier =
              Modifier.fillMaxSize()
                .graphicsLayer {
                  scaleX = scale
                  scaleY = scale
                  translationX = offsetX
                  translationY = offsetY
                }
                .clickable { setZoom(if (scale > 1.2f) 1f else 2.2f) },
          )
        }

        // Bottom controls bar
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier =
            Modifier.fillMaxWidth()
              .background(Color(0xFF13222B))
              .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            if (bitmaps.size > 1) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                OutlinedButton(
                  onClick = { currentPage = (currentPage - 1).coerceAtLeast(0) },
                  enabled = currentPage > 0,
                  border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.heightIn(min = 48.dp),
                ) {
                  Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "السابق", tint = Color.White)
                  Text("السابق", color = Color.White)
                }
                OutlinedButton(
                  onClick = { currentPage = (currentPage + 1).coerceAtMost(bitmaps.lastIndex) },
                  enabled = currentPage < bitmaps.lastIndex,
                  border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.heightIn(min = 48.dp),
                ) {
                  Text("التالي", color = Color.White)
                  Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "التالي", tint = Color.White)
                }
              }
            } else {
              Spacer(Modifier.width(1.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              OutlinedButton(
                onClick = { setZoom(scale - 0.6f) },
                enabled = scale > 1.05f,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.heightIn(min = 48.dp),
              ) {
                Icon(Icons.Default.ZoomOut, contentDescription = "تصغير", tint = Color.White)
              }
              OutlinedButton(
                onClick = { setZoom(scale + 0.6f) },
                enabled = scale < 4.4f,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.heightIn(min = 48.dp),
              ) {
                Icon(Icons.Default.ZoomIn, contentDescription = "تكبير", tint = Color.White)
              }
            }
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Button(
              onClick = onSavePdf,
              enabled = !isBusyExport,
              colors = ButtonDefaults.buttonColors(containerColor = AccentTeal, contentColor = Color(0xFF10222B)),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
              Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("PDF", fontWeight = FontWeight.ExtraBold)
            }
            OutlinedButton(
              onClick = onSaveImage,
              enabled = !isBusyExport,
              border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
              Icon(Icons.Default.Image, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("صورة HD", color = Color.White)
            }
            OutlinedButton(
              onClick = onSharePdf,
              enabled = !isBusyExport,
              border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
              Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("مشاركة", color = Color.White)
            }
          }
        }
      }
    }
  }
}
