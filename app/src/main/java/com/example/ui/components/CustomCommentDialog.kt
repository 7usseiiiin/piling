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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.domain.model.CustomCommentType
import com.example.domain.model.NoteType
import com.example.domain.model.PilingMath
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.StatusBadRed

private val CUSTOM_SYMBOL_PRESETS = listOf("★", "◆", "▲", "●", "M", "R", "!", "✓")
private val CUSTOM_COLOR_PALETTE =
  listOf(
    "#0EA5E9",
    "#8B5CF6",
    "#EC4899",
    "#10B981",
    "#F59E0B",
    "#EF4444",
    "#14B8A6",
    "#6366F1",
    "#84CC16",
    "#334155",
  )

@Composable
fun AddCustomCommentDialog(
  initialName: String = "",
  initialSymbol: String = "★",
  initialColorHex: String = CUSTOM_COLOR_PALETTE.first(),
  isEdit: Boolean = false,
  onConfirm: (name: String, symbol: String, colorHex: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var name by remember(initialName) { mutableStateOf(initialName) }
  var symbol by remember(initialSymbol) { mutableStateOf(initialSymbol.ifBlank { "★" }) }
  var colorHex by remember(initialColorHex) { mutableStateOf(initialColorHex.ifBlank { CUSTOM_COLOR_PALETTE.first() }) }
  val selectedColor = remember(colorHex) { PilingMath.parseComposeColor(colorHex, Color(0xFF0EA5E9)) }
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (isEdit) strings["Edit comment"] else strings["Add new comment"],
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
      )
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text(strings["Comment name"]) },
          placeholder = { Text(strings["Example: concrete pouring or redrilling"]) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("custom_comment_name_input"),
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(44.dp).clip(CircleShape).background(selectedColor),
          ) {
            Text(
              text = symbol.trim().ifEmpty { "★" },
              color = Color.White,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.ExtraBold,
            )
          }
          OutlinedTextField(
            value = symbol,
            onValueChange = { if (it.length <= 2) symbol = it },
            label = { Text(strings["Short symbol"]) },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("custom_comment_symbol_input"),
          )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = strings["Choose a quick symbol:"],
            style = MaterialTheme.typography.labelMedium,
            color = ext.mutedText,
          )
          CUSTOM_SYMBOL_PRESETS.chunked(4).forEach { rowSymbols ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
              rowSymbols.forEach { preset ->
                val active = symbol == preset
                Surface(
                  onClick = { symbol = preset },
                  shape = RoundedCornerShape(10.dp),
                  color =
                    if (active) selectedColor.copy(alpha = 0.16f)
                    else MaterialTheme.colorScheme.background,
                  border =
                    BorderStroke(
                      width = if (active) 1.5.dp else 1.dp,
                      color = if (active) selectedColor else ext.lineBorder,
                    ),
                  modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = preset,
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = strings["Circle and comment color:"],
            style = MaterialTheme.typography.labelMedium,
            color = ext.mutedText,
          )
          CUSTOM_COLOR_PALETTE.chunked(5).forEach { rowColors ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              rowColors.forEach { hex ->
                val c = PilingMath.parseComposeColor(hex, Color(0xFF0EA5E9))
                val isSel = hex.equals(colorHex, ignoreCase = true)
                val cleanHex = hex.removePrefix("#")
                Surface(
                  onClick = { colorHex = hex },
                  shape = CircleShape,
                  color = c,
                  border =
                    BorderStroke(
                      width = if (isSel) 3.dp else 1.dp,
                      color = if (isSel) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.6f),
                    ),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("custom_color_$cleanHex"),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    if (isSel) {
                      Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = strings["Selected"],
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val trimmedName = name.trim()
          if (trimmedName.isNotEmpty()) {
            onConfirm(trimmedName, symbol.trim().ifEmpty { "★" }, colorHex)
          }
        },
        enabled = name.trim().isNotEmpty(),
        modifier = Modifier.heightIn(min = 48.dp).testTag("custom_comment_save_button"),
      ) {
        Text(if (isEdit) strings["Save changes"] else strings["Add comment"])
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(strings["Cancel"])
      }
    },
  )
}

@Composable
fun EditBuiltInCommentTitleDialog(
  type: NoteType,
  currentTitle: String,
  onConfirm: (String) -> Unit,
  onResetDefault: () -> Unit,
  onDismiss: () -> Unit,
) {
  var titleText by remember(type, currentTitle) { mutableStateOf(currentTitle) }
  val strings = LocalAppStrings.current
  val defaultTitle = type.displayName(language = strings.language)
  val isModified = titleText.trim() != defaultTitle

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(type.color))
        Text(
          text = strings["Edit comment name"],
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.ExtraBold,
        )
      }
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = strings.format("Default name: %1\$s", defaultTitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = titleText,
          onValueChange = { titleText = it },
          label = { Text(strings["New comment title"]) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("builtin_comment_title_input"),
        )
        if (currentTitle != defaultTitle || isModified) {
          TextButton(
            onClick = onResetDefault,
            modifier = Modifier.heightIn(min = 40.dp).testTag("builtin_comment_reset_button"),
          ) {
            Text(strings.format("Restore default name (%1\$s)", defaultTitle))
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val trimmed = titleText.trim()
          if (trimmed.isNotEmpty()) {
            onConfirm(trimmed)
          }
        },
        enabled = titleText.trim().isNotEmpty(),
        modifier = Modifier.heightIn(min = 48.dp).testTag("builtin_comment_save_button"),
      ) {
        Text(strings["Save name"])
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(strings["Cancel"])
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomCommentsManagerSheet(
  customTypes: List<CustomCommentType>,
  noteTypeTitles: Map<String, String> = emptyMap(),
  onAddNew: () -> Unit,
  onEditCustom: (CustomCommentType) -> Unit = {},
  onEditBuiltInTitle: (NoteType, String) -> Unit = { _, _ -> },
  onResetBuiltInTitles: () -> Unit = {},
  onDelete: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  var editingBuiltIn by remember { mutableStateOf<NoteType?>(null) }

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
        icon = Icons.Default.Edit,
        title = strings["Manage comments"],
        subtitle =
          strings["Rename existing comments or add new ones for the point editor, pen mode, filters, dashboard, and reports."],
      )

      Button(
        onClick = onAddNew,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("manager_add_custom_button"),
      ) {
        Icon(Icons.Default.Add, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text(strings["Add new comment"])
      }

      Spacer(Modifier.height(14.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
      ) {
        Text(
          text = strings.format("Current comment titles (%1\$d)", NoteType.selectable.size),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.ExtraBold,
        )
        if (noteTypeTitles.isNotEmpty()) {
          TextButton(
            onClick = onResetBuiltInTitles,
            modifier = Modifier.heightIn(min = 36.dp).testTag("reset_all_builtin_titles_button"),
          ) {
            Text(strings["Restore defaults"])
          }
        }
      }

      NoteType.selectable.forEach { t ->
        val defaultTitle = t.displayName(language = strings.language)
        val storedTitle = noteTypeTitles[t.key]?.trim().orEmpty()
        val isRenamed =
          storedTitle.isNotEmpty() && storedTitle != t.arabicName && storedTitle != t.englishName
        val currentTitle = if (isRenamed) t.displayName(noteTypeTitles, strings.language) else defaultTitle
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.background,
          border = BorderStroke(1.dp, if (isRenamed) t.color.copy(alpha = 0.55f) else ext.lineBorder),
          modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          ) {
            Box(
              modifier = Modifier.size(16.dp).clip(CircleShape).background(t.color),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = currentTitle,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text =
                  if (isRenamed) strings.format("Default: %1\$s", defaultTitle)
                  else strings["Built-in comment"],
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(
              onClick = { editingBuiltIn = t },
              modifier = Modifier.size(48.dp).testTag("edit_builtin_title_${t.key}"),
            ) {
              Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = strings.format("Edit name %1\$s", currentTitle),
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }

      Spacer(Modifier.height(10.dp))

      Text(
        text = strings.format("Custom comments (%1\$d)", customTypes.size),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.padding(bottom = 6.dp),
      )

      if (customTypes.isEmpty()) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.background,
          border = BorderStroke(1.dp, ext.lineBorder),
          modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        ) {
          Text(
            text =
              strings["No custom comments yet. Tap \"Add new comment\" to create the first one."],
            style = MaterialTheme.typography.bodyMedium,
            color = ext.mutedText,
            modifier = Modifier.padding(16.dp),
          )
        }
      } else {
        customTypes.forEach { ct ->
          val dotColor = PilingMath.parseComposeColor(ct.colorHex, Color(0xFF0EA5E9))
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
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(28.dp).clip(CircleShape).background(dotColor),
              ) {
                Text(
                  text = ct.symbol.ifBlank { "★" },
                  color = Color.White,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.ExtraBold,
                )
              }
              Spacer(Modifier.width(10.dp))
              Text(
                text = ct.name,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              IconButton(
                onClick = { onEditCustom(ct) },
                modifier = Modifier.size(48.dp).testTag("edit_custom_${ct.id}"),
              ) {
                Icon(
                  imageVector = Icons.Default.Edit,
                  contentDescription = strings.format("Edit %1\$s", ct.name),
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
              IconButton(
                onClick = { onDelete(ct.id) },
                modifier = Modifier.size(48.dp).testTag("delete_custom_${ct.id}"),
              ) {
                Icon(
                  imageVector = Icons.Default.Delete,
                  contentDescription = strings.format("Delete %1\$s", ct.name),
                  tint = StatusBadRed,
                )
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

  editingBuiltIn?.let { type ->
    val storedTitle = noteTypeTitles[type.key]?.trim().orEmpty()
    val usesDefaultTitle =
      storedTitle.isEmpty() || storedTitle == type.arabicName || storedTitle == type.englishName
    val currentTitle =
      if (usesDefaultTitle) type.displayName(language = strings.language)
      else type.displayName(noteTypeTitles, strings.language)
    EditBuiltInCommentTitleDialog(
      type = type,
      currentTitle = currentTitle,
      onConfirm = { newTitle ->
        onEditBuiltInTitle(type, newTitle)
        editingBuiltIn = null
      },
      onResetDefault = {
        onEditBuiltInTitle(type, type.arabicName)
        editingBuiltIn = null
      },
      onDismiss = { editingBuiltIn = null },
    )
  }
}
