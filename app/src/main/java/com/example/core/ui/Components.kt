package com.example.core.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MonoBodyStyle
import com.example.ui.theme.PerisaiTokens

enum class PButtonVariant { PRIMARY, SECONDARY, TEXT, DANGER }

@Composable
fun PButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  variant: PButtonVariant = PButtonVariant.PRIMARY,
  icon: ImageVector? = null,
  enabled: Boolean = true,
  tag: String = "",
) {
  val m = if (tag.isNotEmpty()) modifier.testTag(tag).heightIn(min = 48.dp) else modifier.heightIn(min = 48.dp)
  val content: @Composable () -> Unit = {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
      if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
      }
      Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
  when (variant) {
    PButtonVariant.PRIMARY -> Button(
      onClick = onClick,
      enabled = enabled,
      shape = CircleShape,
      modifier = m,
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) { content() }
    PButtonVariant.SECONDARY -> OutlinedButton(
      onClick = onClick,
      enabled = enabled,
      shape = CircleShape,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = m,
      contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    ) { content() }
    PButtonVariant.TEXT -> TextButton(
      onClick = onClick,
      enabled = enabled,
      shape = CircleShape,
      modifier = m,
    ) { content() }
    PButtonVariant.DANGER -> Button(
      onClick = onClick,
      enabled = enabled,
      shape = CircleShape,
      colors = ButtonDefaults.buttonColors(
        containerColor = PerisaiTokens.colors.danger,
        contentColor = Color.White,
      ),
      modifier = m,
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) { content() }
  }
}

@Composable
fun PCard(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
  containerColor: Color = MaterialTheme.colorScheme.surface,
  content: @Composable ColumnScope.() -> Unit,
) {
  Surface(
    modifier = modifier.fillMaxWidth().let {
      if (onClick != null) it.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick) else it
    },
    shape = RoundedCornerShape(16.dp),
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
    tonalElevation = 0.dp,
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      content = content,
    )
  }
}

@Composable
fun PSectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  actionText: String? = null,
  onAction: (() -> Unit)? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
      if (subtitle != null) {
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
      }
    }
    if (actionText != null && onAction != null) {
      TextButton(onClick = onAction) {
        Text(actionText, style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}

@Composable
fun PInfoBox(
  text: String,
  modifier: Modifier = Modifier,
  icon: ImageVector = Icons.Outlined.Info,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    color = PerisaiTokens.colors.surface2,
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
      Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
  }
}

@Composable
fun PAlertBox(
  text: String,
  modifier: Modifier = Modifier,
  isDanger: Boolean = false,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
) {
  val stripeColor = if (isDanger) PerisaiTokens.colors.danger else PerisaiTokens.colors.warning
  val icon = if (isDanger) Icons.Outlined.ErrorOutline else Icons.Outlined.WarningAmber
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    color = stripeColor.copy(alpha = 0.11f),
    border = BorderStroke(1.dp, stripeColor.copy(alpha = 0.35f)),
  ) {
    Row(modifier = Modifier.fillMaxWidth()) {
      Box(
        modifier = Modifier
          .width(4.dp)
          .heightIn(min = 52.dp)
          .background(stripeColor)
      )
      Row(
        modifier = Modifier.weight(1f).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(icon, contentDescription = null, tint = stripeColor, modifier = Modifier.size(20.dp))
        Text(
          text = text,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
          TextButton(onClick = onAction) {
            Text(actionLabel, color = stripeColor, style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }
  }
}

@Composable
fun PCodeBox(
  content: String,
  label: String? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    color = PerisaiTokens.colors.surface2,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = label ?: "Output",
          style = MaterialTheme.typography.labelMedium,
          color = PerisaiTokens.colors.textMuted,
          modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { copyToClipboard(context, label ?: "Nollus", content) }) {
          Icon(
            Icons.Outlined.ContentCopy,
            contentDescription = "Salin",
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
      ) {
        Text(
          text = content,
          style = MonoBodyStyle,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

@Composable
fun PBadge(
  text: String,
  color: Color = MaterialTheme.colorScheme.primary,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(8.dp),
    color = color.copy(alpha = 0.14f),
    border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = color)
      }
      Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun PListItem(
  title: String,
  subtitle: String? = null,
  icon: ImageVector,
  iconTint: Color = MaterialTheme.colorScheme.primary,
  trailing: (@Composable () -> Unit)? = null,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 56.dp)
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier = Modifier
        .size(36.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(iconTint.copy(alpha = 0.12f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = PerisaiTokens.colors.textMuted,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (trailing != null) trailing()
  }
}

@Composable
fun PStatTile(
  label: String,
  value: String,
  accent: Color = MaterialTheme.colorScheme.primary,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(value, style = MaterialTheme.typography.titleLarge, color = accent, maxLines = 1)
      Text(label, style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
fun PEmptyState(
  icon: ImageVector,
  title: String,
  description: String,
  modifier: Modifier = Modifier,
  action: (@Composable () -> Unit)? = null,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier = Modifier
        .size(64.dp)
        .clip(CircleShape)
        .background(PerisaiTokens.colors.surface2),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = null, modifier = Modifier.size(30.dp), tint = MaterialTheme.colorScheme.primary)
    }
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    Text(description, style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
    if (action != null) {
      Spacer(Modifier.height(4.dp))
      action()
    }
  }
}

fun copyToClipboard(context: Context, label: String, text: String) {
  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
  cm.setPrimaryClip(ClipData.newPlainText(label, text))
  Toast.makeText(context, "Disalin ke papan klip", Toast.LENGTH_SHORT).show()
}
