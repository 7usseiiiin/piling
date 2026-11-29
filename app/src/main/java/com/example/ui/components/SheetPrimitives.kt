package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalPilingColors

/**
 * Standard sheet title block: tinted icon badge + title + optional subtitle.
 * Every bottom sheet uses this so sheet headers read as one family.
 */
@Composable
fun SheetHeader(
  icon: ImageVector,
  title: String,
  subtitle: String? = null,
  accent: Color = MaterialTheme.colorScheme.primary,
  trailing: (@Composable () -> Unit)? = null,
) {
  val ext = LocalPilingColors.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(42.dp)
          .clip(RoundedCornerShape(13.dp))
          .background(accent.copy(alpha = if (ext.isDark) 0.24f else 0.12f)),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(21.dp),
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (subtitle != null) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = ext.mutedText,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    trailing?.invoke()
  }
}

/** Section divider inside a sheet: accent bar + label. */
@Composable
fun SheetSectionLabel(
  text: String,
  accent: Color = MaterialTheme.colorScheme.primary,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp),
  ) {
    Box(
      modifier =
        Modifier.width(3.dp)
          .height(14.dp)
          .clip(CircleShape)
          .background(accent)
    )
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.ExtraBold,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

/** Tinted informational card used for guidance notes inside sheets. */
@Composable
fun SheetInfoBanner(
  title: String,
  body: String,
  accent: Color = MaterialTheme.colorScheme.primary,
  icon: ImageVector? = null,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = accent.copy(alpha = if (ext.isDark) 0.16f else 0.07f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
    modifier = modifier.fillMaxWidth().padding(bottom = 12.dp),
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.padding(top = 1.dp).size(17.dp),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.ExtraBold,
          color = accent,
        )
        Text(
          text = body,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}