package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.CenterSlopeActual
import com.example.domain.model.CustomCommentType
import com.example.domain.model.NoteType
import com.example.domain.model.PileNotes
import com.example.domain.model.PilingConstants
import com.example.domain.model.PilingMath
import com.example.domain.model.PointCoord
import com.example.domain.model.SiteDirections
import com.example.domain.model.SlopeRowData
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.HandoverGreen
import com.example.ui.theme.LineCommentTintDark
import com.example.ui.theme.LineCommentTintLight
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.OppOrangeBg
import com.example.ui.theme.SlopeNorthBg
import com.example.ui.theme.SlopeNorthBorder
import com.example.ui.theme.SlopeSouthBg
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentIndigoDark
import com.example.ui.theme.StatusOkBg
import com.example.ui.theme.StatusOkGreen
import com.example.ui.theme.DthOrange
import java.util.Locale

@Immutable
private data class DotSlice(
  val color: Color,
  val symbol: String,
)

internal fun gridItemIndexForLine(
  targetLine: Int,
  visibleLines: List<Int>,
  hasInfoBanner: Boolean,
): Int? {
  val lineIndex = visibleLines.indexOf(targetLine)
  if (lineIndex < 0) return null
  return (if (hasInfoBanner) 1 else 0) + 2 + lineIndex
}

@Composable
fun PilingGridBoard(
  rowCells: Map<PointCoord, PileNotes>,
  rowActualSlopes: Map<Int, CenterSlopeActual>,
  slopeRow: SlopeRowData?,
  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  siteDirections: SiteDirections = SiteDirections(),
  centerForLine: (Int) -> Int = { PilingConstants.centerColForLine(it) },
  slopeArrowFlip: Boolean = false,
  p6ColorHex: String = "#0284C7",
  customCommentTypes: List<CustomCommentType> = emptyList(),
  lastEditedLine: Int? = null,
  visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
  tJointLines: Set<Int> = emptySet(),
  activeFilter: NoteType?,
  activeCustomFilterId: String? = null,
  multiSelectMode: Boolean,
  selectedPoints: Set<PointCoord>,
  penMode: Boolean,
  onDotClick: (PointCoord) -> Unit,
  onLineLabelClick: (Int) -> Unit,
  modifier: Modifier = Modifier,
  listState: LazyListState = rememberLazyListState(),
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  val tJointAccent = if (ext.isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
  val p6Color = remember(p6ColorHex) { PilingMath.parseComposeColor(p6ColorHex, AccentIndigo) }
  val customStyleMap =
    remember(customCommentTypes) {
      customCommentTypes.associate { ct ->
        ct.id to (PilingMath.parseComposeColor(ct.colorHex, Color(0xFF0EA5E9)) to ct.symbol.ifBlank { "★" })
      }
    }
  val visibleLines =
    remember(visibleExteriorLines) {
      (1..PilingConstants.LINES).filter { line ->
        !PilingConstants.isExteriorLine(line) || line in visibleExteriorLines
      }
    }
  val firstVisibleExterior = visibleLines.firstOrNull { PilingConstants.isExteriorLine(it) }
  val hasActuals =
    rowActualSlopes.any { (line, actual) ->
      line in visibleLines && (actual.v.isNotBlank() || actual.rel.isNotBlank())
    }
  val hasNotes =
    rowCells.any { (coord, notes) -> coord.line in visibleLines && notes.hasAnyComment() }

  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    LazyColumn(
      state = listState,
      contentPadding =
        PaddingValues(
          start = 6.dp,
          end = 6.dp,
          top = 8.dp,
          bottom = if (penMode || multiSelectMode) 150.dp else 20.dp,
        ),
      modifier = modifier.fillMaxSize().testTag("piling_grid_list"),
    ) {
    if (hasActuals || (!hasNotes && slopeRow == null)) {
      item(key = "info_banner") {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, ext.lineBorder),
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
          Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          ) {
            if (hasActuals) {
              ActualBadge(CenterSlopeActual(v = "", rel = "same"), prefixOnly = true)
              Spacer(Modifier.width(4.dp))
              Text(strings["Actual matching"], style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
              Spacer(Modifier.width(12.dp))
              ActualBadge(CenterSlopeActual(v = "", rel = "opp"), prefixOnly = true)
              Spacer(Modifier.width(4.dp))
              Text(strings["Actual reversed"], style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
            } else {
              Text(
                text = strings["Tap any pile to edit, or a line number for distances"],
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText,
              )
            }
          }
        }
      }
    }

    item(key = "grid_top_border") {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .widthIn(max = 760.dp)
            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
              width = if (ext.isFieldMode) 2.dp else 1.dp,
              color = ext.lineBorder,
              shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
            )
            .height(2.dp)
      )
    }

    item(key = "pile_axis_header") {
      GridPileAxisHeader(
        linePrefix = linePrefix,
        siteDirections = siteDirections,
        p6Color = p6Color,
        visibleExteriorLines = visibleExteriorLines,
      )
    }

    items(
      items = visibleLines,
      key = { it },
      contentType = { "piling_line" },
    ) { line ->
      val isExterior = PilingConstants.isExteriorLine(line)
      val lineCols = PilingConstants.colsForLine(line)
      val lineCenter = centerForLine(line)
      val isFive = line % 5 == 0
      val isLastEdited = lastEditedLine == line
      val isTJoint = line in tJointLines
      val isGroupAlt = ((line - 1) / 5) % 2 == 1
      val lastEditedAccent = MaterialTheme.colorScheme.primary
      val lastEditedPillBg = MaterialTheme.colorScheme.primary
      val lastEditedOnPill = MaterialTheme.colorScheme.onPrimary

      var filledCount = 0
      for (col in 1..lineCols) {
        val notes = rowCells[PointCoord(line, col)]
        if (notes != null && notes.hasAnyComment()) filledCount++
      }
      val lineHasComments = filledCount > 0
      val rowBg =
        when {
          isLastEdited -> lastEditedAccent.copy(alpha = if (ext.isDark) 0.16f else 0.08f)
          lineHasComments -> if (ext.isDark) LineCommentTintDark else LineCommentTintLight
          isExterior -> p6Color.copy(alpha = if (ext.isDark) 0.08f else 0.045f)
          isGroupAlt -> if (ext.isDark) Color.White.copy(alpha = 0.03f) else Color(0xFFF3F6F8)
          else -> MaterialTheme.colorScheme.surface
        }
      val hasBracketDistances =
        PilingMath.hasCenterBracketDistances(line, rowCells, centerCol = lineCenter)

      val slopeVal = slopeRow?.values?.getOrNull(line - 1)
      val slopeDir = slopeRow?.directions?.getOrNull(line - 1) ?: 'N'
      val actual = rowActualSlopes[line]

      Column(
          modifier =
            Modifier.fillMaxWidth()
              .then(
                if (isLastEdited) Modifier.padding(horizontal = 3.dp, vertical = 3.dp)
                else Modifier
              )
              .clip(if (isLastEdited) RoundedCornerShape(10.dp) else RoundedCornerShape(0.dp))
              .background(rowBg)
              .border(
                width = when {
                  isLastEdited -> 1.6.dp
                  isTJoint -> 1.2.dp
                  else -> 0.5.dp
                },
                color =
                  when {
                    isLastEdited -> lastEditedAccent
                    isTJoint -> tJointAccent.copy(alpha = 0.65f)
                    else -> ext.lineBorder.copy(alpha = 0.35f)
                  },
                shape = if (isLastEdited) RoundedCornerShape(10.dp) else RoundedCornerShape(0.dp),
              )
        ) {
          if (line == firstVisibleExterior) {
            val labels = visibleExteriorLines.sorted().joinToString("/") { "$linePrefix$it" }
            GridSectionStrip(
              text =
                strings.format("Exterior · %1\$s · 12 piles", labels) +
                  if (centerForLine(line) > 0) strings.format(" · Center P%1\$d", centerForLine(line)) else "",
              endHint = "",
              accent = p6Color,
              tag = "exterior_section_banner",
            )
          } else if (line == PilingConstants.EXTERIOR_LINES_MAX + 1) {
            GridSectionStrip(
              text =
                strings.format(
                  "Other rows · %1\$s4–%2\$s%3\$d · 11 piles",
                  linePrefix,
                  linePrefix,
                  PilingConstants.LINES,
                ) +
                  if (centerForLine(PilingConstants.EXTERIOR_LINES_MAX + 1) > 0)
                    strings.format(" · Center P%1\$d", centerForLine(PilingConstants.EXTERIOR_LINES_MAX + 1))
                  else "",
              endHint = "",
              accent = ext.mutedText,
              tag = "standard_section_banner",
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .then(
                  if (isLastEdited) {
                    Modifier.drawBehind {
                      drawRect(
                        color = lastEditedAccent,
                        topLeft = Offset.Zero,
                        size = Size(4.dp.toPx(), size.height),
                      )
                    }
                  } else Modifier
                )
                .padding(end = 6.dp, start = if (isLastEdited) 8.dp else 6.dp),
          ) {
            // Line header C{l} + Exterior pill + Last-edited badge + Fixed Slope badge + progress bar
            Column(
              modifier =
                Modifier.width(56.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .clickable { onLineLabelClick(line) }
                  .padding(vertical = 4.dp, horizontal = 2.dp)
                  .testTag("line_header_$line"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Text(
                  text = "$linePrefix$line",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = if (isFive || isLastEdited || isExterior) FontWeight.ExtraBold else FontWeight.Bold,
                  maxLines = 1,
                  color =
                    when {
                      isLastEdited -> lastEditedAccent
                      isTJoint -> tJointAccent
                      isExterior -> p6Color
                      isFive || ext.isFieldMode -> MaterialTheme.colorScheme.onSurface
                      else -> ext.mutedText
                    },
                )
                if (isExterior) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                      Modifier.clip(RoundedCornerShape(4.dp))
                        .background(p6Color.copy(alpha = if (ext.isDark) 0.25f else 0.16f))
                        .padding(horizontal = 3.dp, vertical = 0.5.dp),
                  ) {
                    Text(
                      text = strings["EXT"],
                      fontSize = 7.sp,
                      lineHeight = 9.sp,
                      fontWeight = FontWeight.ExtraBold,
                      color = p6Color,
                      maxLines = 1,
                      softWrap = false,
                    )
                  }
                }
              }
              if (isTJoint) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.align(Alignment.CenterHorizontally)
                      .padding(top = 2.dp)
                      .clip(RoundedCornerShape(4.dp))
                      .background(tJointAccent.copy(alpha = if (ext.isDark) 0.24f else 0.14f))
                      .border(0.7.dp, tJointAccent.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                      .testTag("t_joint_badge_$line")
                      .padding(horizontal = 4.dp, vertical = 0.5.dp),
                ) {
                  Text(
                    text = "TJ",
                    fontSize = 7.sp,
                    lineHeight = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = tJointAccent,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
              }
              if (isLastEdited) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(3.dp),
                  modifier =
                    Modifier.padding(top = 2.dp)
                      .clip(CircleShape)
                      .background(lastEditedPillBg)
                      .border(0.8.dp, lastEditedOnPill.copy(alpha = 0.65f), CircleShape)
                      .testTag("last_edited_badge_$line")
                      .padding(horizontal = 5.dp, vertical = 1.5.dp),
                ) {
                  Box(
                    modifier =
                      Modifier.size(4.5.dp)
                        .clip(CircleShape)
                        .background(lastEditedOnPill)
                  )
                  Text(
                    text = strings["Last edited"],
                    fontSize = 7.5.sp,
                    lineHeight = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = lastEditedOnPill,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
              }
              if (slopeVal != null) {
                Box(modifier = Modifier.padding(top = 1.dp)) {
                  SlopeBadge(
                    value = slopeVal,
                    isSouth = slopeDir == 'S',
                    siteDirections = siteDirections,
                    flipped = slopeArrowFlip,
                  )
                }
              }
              // Line completion progress bar
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(top = 3.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ext.lineBorder)
              ) {
                if (filledCount > 0) {
                  Box(
                    modifier =
                      Modifier.fillMaxWidth(filledCount / lineCols.toFloat())
                        .height(3.dp)
                        .background(if (isExterior) p6Color else AccentIndigo)
                  )
                }
              }
            }

            // Pile Dots aligned over 12 slots (P1..P12 for Exterior lines 1..3, P1..P11 + spacer for lines 4..54)
            val lineHasActual = actual != null && (actual.v.isNotBlank() || actual.rel.isNotBlank())
            val cellHeight =
              when {
                ext.isFieldMode && lineHasActual -> 56.dp
                lineHasActual -> 52.dp
                ext.isFieldMode -> 48.dp
                else -> 44.dp
              }
            BoxWithConstraints(modifier = Modifier.weight(1f)) {
              val slotW = maxWidth / PilingConstants.MAX_COLS
              val dotDiameter =
                (slotW - 3.dp).coerceIn(
                  minimumValue = 19.dp,
                  maximumValue = if (ext.isFieldMode) 31.dp else 26.dp,
                )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
              ) {
                for (col in 1..PilingConstants.MAX_COLS) {
                  if (col > lineCols) {
                    Box(modifier = Modifier.weight(1f).height(cellHeight))
                    continue
                  }
                  val coord = PointCoord(line, col)
                  val notes = rowCells[coord]
                  val isImplicitHandover =
                    PilingMath.isImplicitHandoverPile(
                      line = line,
                      col = col,
                      cells = rowCells,
                      lineHasBracketDistances = hasBracketDistances,
                      centerCol = lineCenter,
                    )
                  val dirArrow = computePileDirectionalArrows(notes, siteDirections)
                  val slices =
                    if (notes == null) {
                      emptyList()
                    } else {
                      buildList {
                        notes.activeNoteTypes().forEach { add(DotSlice(it.color, it.symbol)) }
                        notes.customNotes.keys.forEach { cid ->
                          val st = customStyleMap[cid] ?: (Color(0xFF0EA5E9) to "★")
                          add(DotSlice(st.first, st.second))
                        }
                      }
                    }
                  val matchesBuiltIn =
                    activeFilter == null ||
                      notes?.hasType(activeFilter) == true ||
                      (activeFilter == NoteType.HANDOVER && isImplicitHandover)
                  val isDim =
                    !matchesBuiltIn ||
                      (activeCustomFilterId != null && notes?.hasCustomType(activeCustomFilterId) != true)
                  val isPicked = coord in selectedPoints
                  val isCenter = lineCenter > 0 && col == lineCenter
                  val notesDescription =
                    when {
                      slices.isEmpty() -> " · ${strings["no notes"]}"
                      slices.size == 1 -> strings.format(" · %1\$d note", slices.size)
                      else -> strings.format(" · %1\$d notes", slices.size)
                    }

                  Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                      Modifier.weight(1f)
                        .height(cellHeight)
                        .then(
                          if (isCenter) {
                            Modifier.background(p6Color.copy(alpha = if (ext.isDark) 0.14f else 0.10f))
                          } else Modifier
                        )
                        .clickable { onDotClick(coord) }
                        .semantics(mergeDescendants = true) {
                          contentDescription =
                            strings.format(
                              "Pile P%1\$d · line %2\$d%3\$s%4\$s",
                              col,
                              line,
                              if (isCenter) " · ${strings["Center"]}" else "",
                              notesDescription,
                            )
                        }
                        .testTag("dot_${line}_$col"),
                  ) {
                    if (isCenter) {
                      Box(
                        modifier =
                          Modifier.align(Alignment.CenterStart)
                            .width(if (ext.isFieldMode) 2.5.dp else 1.5.dp)
                            .height(cellHeight)
                            .background(p6Color.copy(alpha = 0.65f))
                      )
                    }

                    Column(
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.Center,
                    ) {
                      PileDotVisual(
                        line = line,
                        col = col,
                        slices = slices,
                        dirArrow = dirArrow,
                        isImplicitHandover = isImplicitHandover,
                        isDim = isDim,
                        isPicked = isPicked,
                        isFieldMode = ext.isFieldMode,
                        dotSize = dotDiameter,
                        emptyBorder = ext.dotEmptyBorder,
                        inkColor = MaterialTheme.colorScheme.onSurface,
                        bgColor = MaterialTheme.colorScheme.background,
                      )
                      if (isCenter && lineHasActual) {
                        Spacer(Modifier.height(1.dp))
                        ActualBadge(actual = checkNotNull(actual), prefixOnly = false)
                      }
                    }
                  }
                }
              }
            }
          }

        HorizontalDivider(
          color =
            when {
              line == PilingConstants.EXTERIOR_LINES_MAX -> p6Color.copy(alpha = 0.55f)
              isFive -> ext.lineBorder
              else -> ext.lineBorder.copy(alpha = 0.45f)
            },
          thickness =
            if (line == PilingConstants.EXTERIOR_LINES_MAX || isFive) 1.5.dp else 0.7.dp,
        )
      }
    }
  }
}
}

private fun computePileDirectionalArrows(
  notes: PileNotes?,
  siteDirections: SiteDirections,
): String {
  if (notes == null) return ""
  val arrows = LinkedHashSet<String>()
  notes.dist?.let { d -> arrows.add(siteDirections.northSouthArrow(d.dir)) }
  notes.alignment?.let { raw ->
    val parsed = PilingMath.parseAlignmentNote(raw)
    if (parsed.dir == "W" || parsed.dir == "E") {
      arrows.add(siteDirections.eastWestArrow(parsed.dir))
    }
  }
  notes.dth?.let { dth ->
    if (dth.mode == "shift") {
      dth.dirs.keys.forEach { dk -> arrows.add(siteDirections.arrowFor(dk)) }
    }
  }
  return arrows.take(2).joinToString("")
}

@Composable
private fun GridPileAxisHeader(
  linePrefix: String,
  siteDirections: SiteDirections,
  p6Color: Color,
  visibleExteriorLines: Set<Int>,
) {
  val ext = LocalPilingColors.current
  val firstVisibleExterior = visibleExteriorLines.filter(PilingConstants::isExteriorLine).minOrNull()
  val hasVisibleExterior = firstVisibleExterior != null
  val firstLine = firstVisibleExterior ?: (PilingConstants.EXTERIOR_LINES_MAX + 1)
  val maxCols = if (hasVisibleExterior) PilingConstants.MAX_COLS else PilingConstants.COLS
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .widthIn(max = 760.dp)
        .background(MaterialTheme.colorScheme.surface)
        .border(0.5.dp, ext.lineBorder.copy(alpha = 0.6f))
        .testTag("grid_pile_axis_header"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier =
        Modifier.fillMaxWidth()
          .background(p6Color.copy(alpha = if (ext.isDark) 0.14f else 0.08f))
          .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
      Text(
        text = "${linePrefix}$firstLine – ${linePrefix}${PilingConstants.LINES}",
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        color = p6Color,
        maxLines = 1,
      )
      Text(
        text = "P1 – P$maxCols",
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
      Box(modifier = Modifier.width(56.dp), contentAlignment = Alignment.CenterStart) {
        Text(
          text = "← P →",
          fontSize = 9.5.sp,
          fontWeight = FontWeight.ExtraBold,
          color = ext.mutedText,
          maxLines = 1,
        )
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f),
      ) {
        for (col in 1..maxCols) {
          val label =
            when (col) {
              1 -> "←P1"
              PilingConstants.MID -> "P6★"
              PilingConstants.EXTERIOR_MID -> if (hasVisibleExterior) "P7★" else "P7"
              maxCols -> "P$maxCols→"
              else -> "P$col"
            }
          val isCenterCol =
            col == PilingConstants.MID || (hasVisibleExterior && col == PilingConstants.EXTERIOR_MID)
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.weight(1f),
          ) {
            Text(
              text = label,
              fontSize = 8.5.sp,
              fontWeight = if (isCenterCol || col == 1 || col == maxCols) FontWeight.ExtraBold else FontWeight.Bold,
              color = if (isCenterCol) p6Color else MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              softWrap = false,
            )
          }
        }
      }
    }
    HorizontalDivider(color = ext.lineBorder, thickness = 1.dp)
  }
}

@Composable
private fun GridSectionStrip(
  text: String,
  endHint: String,
  accent: Color,
  tag: String,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier =
      Modifier.fillMaxWidth()
        .background(accent.copy(alpha = 0.10f))
        .padding(horizontal = 10.dp, vertical = 4.dp)
        .testTag(tag),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.ExtraBold,
      color = accent,
      maxLines = 1,
      overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    Text(
      text = endHint,
      fontSize = 9.5.sp,
      fontWeight = FontWeight.Bold,
      color = accent,
      maxLines = 1,
      softWrap = false,
    )
  }
}

@Composable
private fun PileDotVisual(
  line: Int,
  col: Int,
  slices: List<DotSlice>,
  dirArrow: String,
  isImplicitHandover: Boolean,
  isDim: Boolean,
  isPicked: Boolean,
  isFieldMode: Boolean,
  dotSize: Dp,
  emptyBorder: Color,
  inkColor: Color,
  bgColor: Color,
) {
  val alpha = if (isDim) 0.18f else 1f

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(dotSize + 5.dp)
        .alpha(alpha)
        .then(
          if (isPicked) {
            Modifier.border(2.dp, inkColor, CircleShape)
              .padding(2.dp)
              .border(2.dp, AccentIndigo, CircleShape)
          } else Modifier
        ),
  ) {
    when {
      slices.isEmpty() && isImplicitHandover -> {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(dotSize - 1.dp)
              .clip(CircleShape)
              .background(HandoverGreen.copy(alpha = 0.16f))
              .border(width = 1.5.dp, color = HandoverGreen, shape = CircleShape)
              .testTag("implicit_handover_${line}_$col"),
        ) {
          Text(
            text = "✓",
            color = HandoverGreen,
            fontSize = if (isFieldMode) 11.5.sp else 10.sp,
            fontWeight = FontWeight.ExtraBold,
          )
        }
      }
      slices.isEmpty() -> {
        Box(
          modifier =
            Modifier.size(dotSize - 2.dp)
              .border(
                width = if (isFieldMode) 2.2.dp else 1.6.dp,
                color = emptyBorder,
                shape = CircleShape,
              )
        )
      }
      slices.size == 1 -> {
        val single = slices.first()
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(dotSize)
              .clip(CircleShape)
              .background(single.color)
              .then(
                if (isFieldMode) Modifier.border(1.6.dp, Color.Black, CircleShape) else Modifier
              ),
        ) {
          Text(
            text = single.symbol,
            color = Color.White,
            fontSize = if (isFieldMode) 12.sp else 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
          )
        }
      }
      else -> {
        Canvas(modifier = Modifier.size(dotSize)) {
          val sweep = 360f / slices.size
          slices.forEachIndexed { idx, s ->
            drawArc(
              color = s.color,
              startAngle = -90f + idx * sweep,
              sweepAngle = sweep,
              useCenter = true,
            )
          }
          if (isFieldMode) {
            drawCircle(
              color = Color.Black,
              radius = size.minDimension / 2f,
              style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8.dp.toPx()),
            )
          }
        }
        Text(
          text = slices.size.toString(),
          color = Color.White,
          fontSize = if (isFieldMode) 12.sp else 10.5.sp,
          fontWeight = FontWeight.ExtraBold,
        )
      }
    }

    if (dirArrow.isNotEmpty()) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.align(Alignment.TopEnd)
            .clip(CircleShape)
            .background(DeepSlate)
            .border(0.8.dp, Color.White, CircleShape)
            .padding(horizontal = 3.dp, vertical = 0.5.dp)
            .testTag("pile_arrow_${line}_$col"),
      ) {
        Text(
          text = dirArrow,
          color = Color.White,
          fontSize = if (dirArrow.length > 1) 7.sp else 8.5.sp,
          lineHeight = 9.sp,
          fontWeight = FontWeight.ExtraBold,
          maxLines = 1,
          softWrap = false,
        )
      }
    }

    if (slices.size > 1) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .size(14.dp)
            .clip(CircleShape)
            .background(inkColor),
      ) {
        Text(
          text = slices.size.toString(),
          color = bgColor,
          fontSize = 9.sp,
          fontWeight = FontWeight.ExtraBold,
        )
      }
    }
  }
}

@Composable
private fun SlopeBadge(
  value: Double,
  isSouth: Boolean,
  siteDirections: SiteDirections = SiteDirections(),
  flipped: Boolean = false,
) {
  val baseArrow = siteDirections.northSouthArrow(if (isSouth) "S" else "N")
  val arrow = if (flipped) (if (baseArrow == "←") "→" else "←") else baseArrow
  Box(
    modifier =
      Modifier.clip(RoundedCornerShape(3.dp))
        .background(if (isSouth) SlopeSouthBg else SlopeNorthBg)
        .border(
          0.7.dp,
          if (isSouth) SlopeSouthBg else SlopeNorthBorder,
          RoundedCornerShape(3.dp),
        )
        .padding(horizontal = 3.dp, vertical = 0.5.dp),
  ) {
    Text(
      text = arrow + String.format(Locale.US, "%.2f", value),
      fontSize = 8.sp,
      fontWeight = FontWeight.Bold,
      color = if (isSouth) Color.White else DeepSlate,
    )
  }
}

@Composable
private fun ActualBadge(actual: CenterSlopeActual, prefixOnly: Boolean) {
  val isOpp = actual.rel == "opp"
  val bg = if (isOpp) OppOrangeBg else StatusOkBg
  val fg = if (isOpp) DthOrange else HandoverGreen
  val sym = if (isOpp) "⇄" else "="
  val txt = if (prefixOnly) sym else "$sym${actual.v}"
  Box(
    modifier =
      Modifier.clip(RoundedCornerShape(3.dp))
        .background(bg)
        .border(0.7.dp, fg, RoundedCornerShape(3.dp))
        .padding(horizontal = 3.dp, vertical = 0.5.dp),
  ) {
    Text(
      text = txt,
      fontSize = 8.sp,
      fontWeight = FontWeight.Bold,
      color = fg,
    )
  }
}

@Composable
fun PenModeStickyStrip(
  visible: Boolean,
  selectedType: NoteType,
  selectedCustomId: String? = null,
  customCommentTypes: List<CustomCommentType> = emptyList(),
  noteTypeTitles: Map<String, String> = emptyMap(),
  onSelectType: (NoteType) -> Unit,
  onSelectCustom: (String) -> Unit = {},
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  val activeLabel =
    selectedCustomId?.let { cid -> customCommentTypes.firstOrNull { it.id == cid }?.name }
      ?: selectedType.displayName(noteTypeTitles, strings.language)
  AnimatedVisibility(visible = visible, modifier = modifier) {
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shadowElevation = 10.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .border(width = 2.dp, color = AccentIndigo)
            .padding(horizontal = 10.dp, vertical = 8.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        ) {
          Text(
            text = strings["Pen mode — tap a pile to apply:"],
            style = MaterialTheme.typography.bodySmall,
            color = ext.mutedText,
          )
          Spacer(Modifier.width(4.dp))
          Text(
            text = activeLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
          Surface(
            onClick = onClose,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.lineBorder),
            modifier = Modifier.heightIn(min = 36.dp),
          ) {
            Text(
              text = strings["Close"],
              style = MaterialTheme.typography.labelMedium,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            )
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        ) {
          NoteType.selectable.forEach { t ->
            val isSel = selectedCustomId == null && t == selectedType
            Surface(
              onClick = { onSelectType(t) },
              shape = CircleShape,
              color =
                if (isSel) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.background,
              border =
                BorderStroke(
                  1.5.dp,
                  if (isSel) MaterialTheme.colorScheme.onSurface else ext.lineBorder,
                ),
              modifier = Modifier.heightIn(min = 38.dp).testTag("pen_chip_${t.key}"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(11.dp)
                      .clip(CircleShape)
                      .background(t.color)
                      .then(
                        if (isSel) Modifier.border(1.5.dp, AccentIndigo, CircleShape)
                        else Modifier
                      )
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = t.displayName(noteTypeTitles, strings.language),
                  style = MaterialTheme.typography.labelMedium,
                  color =
                    if (isSel) MaterialTheme.colorScheme.background
                    else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }

          customCommentTypes.forEach { ct ->
            val isSel = selectedCustomId == ct.id
            val ctColor = PilingMath.parseComposeColor(ct.colorHex, Color(0xFF0EA5E9))
            Surface(
              onClick = { onSelectCustom(ct.id) },
              shape = CircleShape,
              color =
                if (isSel) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.background,
              border =
                BorderStroke(
                  1.5.dp,
                  if (isSel) MaterialTheme.colorScheme.onSurface else ext.lineBorder,
                ),
              modifier = Modifier.heightIn(min = 38.dp).testTag("pen_custom_chip_${ct.id}"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(11.dp)
                      .clip(CircleShape)
                      .background(ctColor)
                      .then(
                        if (isSel) Modifier.border(1.5.dp, AccentIndigo, CircleShape)
                        else Modifier
                      )
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = ct.name,
                  style = MaterialTheme.typography.labelMedium,
                  color =
                    if (isSel) MaterialTheme.colorScheme.background
                    else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun MultiSelectStickyBar(
  visible: Boolean,
  selectedCount: Int,
  onApply: () -> Unit,
  onSelectAll: () -> Unit,
  onClearSelection: () -> Unit,
  onExit: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  AnimatedVisibility(visible = visible, modifier = modifier) {
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shadowElevation = 10.dp,
      border = BorderStroke(1.dp, ext.lineBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
      ) {
        Text(
          text = strings.format("Selected: %1\$d", selectedCount),
          style = MaterialTheme.typography.labelLarge,
          modifier = Modifier.weight(1f),
        )
        Button(
          onClick = onApply,
          enabled = selectedCount > 0,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier = Modifier.heightIn(min = 44.dp),
        ) {
          Text(strings["Apply"], style = MaterialTheme.typography.labelMedium)
        }
        OutlinedButton(
          onClick = onSelectAll,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
          modifier = Modifier.heightIn(min = 44.dp),
        ) {
          Text(strings["All"], style = MaterialTheme.typography.labelMedium)
        }
        OutlinedButton(
          onClick = if (selectedCount > 0) onClearSelection else onExit,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
          modifier = Modifier.heightIn(min = 44.dp),
        ) {
          Text(
            if (selectedCount > 0) strings["Clear"] else strings["Exit"],
            style = MaterialTheme.typography.labelMedium,
          )
        }
      }
    }
  }
}
