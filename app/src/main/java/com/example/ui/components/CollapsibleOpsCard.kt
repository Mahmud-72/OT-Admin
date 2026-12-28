package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.OpsTheme

/**
 * Reusable read-only summary card that keeps saved configurations safely folded
 * until the user taps the right-side Edit / Chevron toggle to expand the editor inline.
 */
@Composable
fun CollapsibleOpsCard(
  title: String,
  icon: ImageVector,
  expanded: Boolean,
  onToggleExpand: () -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  statusText: String? = null,
  statusContainerColor: Color = OpsTheme.colors.well,
  statusContentColor: Color = OpsTheme.colors.inkMuted,
  isModified: Boolean = false,
  canExpand: Boolean = true,
  accentColor: Color = MaterialTheme.colorScheme.primary,
  headerTag: String? = null,
  toggleTag: String? = null,
  borderOverride: Color? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val rotation by animateFloatAsState(
    targetValue = if (expanded && canExpand) 180f else 0f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "collapsible_chevron",
  )

  val resolvedBorder = when {
    borderOverride != null -> borderOverride
    isModified -> OpsTheme.colors.warning.copy(alpha = 0.55f)
    expanded && canExpand -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    else -> null
  }

  val iconBg = if (canExpand) {
    accentColor.copy(alpha = if (OpsTheme.colors.isDark) 0.18f else 0.11f)
  } else {
    OpsTheme.colors.well
  }
  val iconTint = if (canExpand) accentColor else OpsTheme.colors.inkMuted

  OpsCard(
    modifier = modifier,
    borderColor = resolvedBorder,
  ) {
    val headerModifier = Modifier
      .fillMaxWidth()
      .let { if (headerTag != null) it.testTag(headerTag) else it }
      .let { if (canExpand) it.clickable { onToggleExpand() } else it }

    Row(
      modifier = headerModifier,
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(11.dp),
        color = iconBg,
        border = BorderStroke(
          1.dp,
          if (canExpand) accentColor.copy(alpha = if (OpsTheme.colors.isDark) 0.30f else 0.18f)
          else OpsTheme.colors.border,
        ),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = iconTint,
          modifier = Modifier.padding(8.dp).size(18.dp),
        )
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          when {
            isModified -> StatusPill(
              text = lStr(R.string.status_modified),
              containerColor = OpsTheme.colors.warningContainer,
              contentColor = OpsTheme.colors.warning,
            )
            !statusText.isNullOrBlank() -> StatusPill(
              text = statusText,
              containerColor = statusContainerColor,
              contentColor = statusContentColor,
            )
          }
        }
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = OpsTheme.colors.inkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (canExpand) {
        IconButton(
          onClick = onToggleExpand,
          modifier = if (toggleTag != null) Modifier.testTag(toggleTag) else Modifier,
        ) {
          Icon(
            imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowDown,
            contentDescription = lStr(if (expanded) R.string.cd_collapse_card else R.string.cd_expand_edit_card, title),
            tint = if (expanded) MaterialTheme.colorScheme.primary else OpsTheme.colors.inkMuted,
            modifier = Modifier.rotate(rotation),
          )
        }
      } else {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = OpsTheme.colors.well,
          border = BorderStroke(1.dp, OpsTheme.colors.border),
        ) {
          Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = lStr(R.string.role_read_only_badge),
            tint = OpsTheme.colors.inkMuted,
            modifier = Modifier.padding(8.dp).size(16.dp),
          )
        }
      }
    }

    AnimatedVisibility(
      visible = expanded && canExpand,
      enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(160)),
      exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(tween(120)),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        HorizontalDivider(color = OpsTheme.colors.border)
        content()
      }
    }
  }
}

/**
 * Compact header pill button with an explicit Edit icon hint for cards where
 * users prefer tapping a clearly labeled read-only Edit action.
 */
@Composable
fun ReadOnlyValueRow(
  label: String,
  value: String,
  emptyFallback: String = lStr(R.string.status_not_set),
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = OpsTheme.colors.inkMuted,
    )
    Text(
      text = value.ifBlank { emptyFallback },
      style = MaterialTheme.typography.bodySmall,
      fontWeight = FontWeight.Medium,
      color = if (value.isBlank()) OpsTheme.colors.inkMuted else MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
