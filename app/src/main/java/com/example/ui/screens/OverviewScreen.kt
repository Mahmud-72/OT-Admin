package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SecurityUpdateWarning
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AdminConstants
import com.example.core.CsvAndBackupHelper
import com.example.model.MetricsSnapshot
import com.example.model.SparkQuotaState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.HeroGradientCard
import com.example.ui.components.LiveBadge
import com.example.ui.components.OpsCard
import com.example.ui.components.RolePill
import com.example.ui.components.StatusPill
import com.example.ui.components.WarningBanner
import com.example.ui.components.lStr
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme
import com.example.ui.viewmodel.AdminUiState
import java.util.Locale

private enum class TrendMetric(@androidx.annotation.StringRes val labelRes: Int) {
  INSTALLS(R.string.overview_metric_installs),
  DAU(R.string.overview_metric_dau),
  MAU(R.string.overview_metric_mau),
  UNINSTALLS(R.string.overview_metric_uninstalls),
  CRASH_FREE(R.string.overview_metric_crash_free),
}

private enum class TrendRange(val label: String, val days: Int) {
  D7("7D", 7),
  D30("30D", 30),
  D90("90D", 90),
}

@Composable
fun OverviewScreen(
  state: AdminUiState,
  quota: SparkQuotaState,
  cacheTtlMin: Int,
  safeModeEnabled: Boolean,
  onRefresh: () -> Unit,
  onToggleSafeMode: () -> Unit,
  onJumpBroadcast: () -> Unit,
  onJumpSnapshots: () -> Unit,
  onOpenBackupPack: () -> Unit,
  onRunHealthPing: () -> Unit,
  onOpenTeamRoles: () -> Unit = {},
) {
  var selectedMetric by remember { mutableStateOf(TrendMetric.INSTALLS) }
  var selectedRange by remember { mutableStateOf(TrendRange.D30) }

  val caps = state.roleCapabilities
  val canWriteAny = caps.canEditVersionGate || caps.canWriteAnyControls ||
    caps.canWriteAnyLinksOrPresets || caps.canPublishNotices ||
    caps.canEditBroadcastDrafts || caps.canEditMetrics

  val filteredSnapshots = remember(state.snapshots, selectedRange) {
    state.snapshots.sortedBy { it.date }.takeLast(selectedRange.days)
  }
  val latestSnap = state.snapshots.maxByOrNull { it.date }
  val crashFree = latestSnap?.crashFreePercent ?: 0.0

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Executive Gradient Hero Card
    HeroGradientCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            lStr(R.string.overview_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            "${AdminConstants.TARGET_APP_NAME} · ${lStr(R.string.overview_hero_subtitle)}",
            style = MaterialTheme.typography.labelMedium,
            color = OpsTheme.colors.inkMuted,
          )
        }
        LiveBadge()
      }
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        RolePill(role = caps.role, modifier = Modifier.testTag("overview_role_pill"))
        StatusPill(
          text = lStr(R.string.badge_target_version, AdminConstants.CURRENT_VERSION_NAME, AdminConstants.CURRENT_VERSION_CODE),
          containerColor = OpsTheme.colors.infoContainer,
          contentColor = OpsTheme.colors.info,
          icon = Icons.Rounded.SystemUpdate,
          modifier = Modifier.testTag("target_version_badge"),
        )
        if (caps.canManageTeam && state.pendingRequestsCount > 0) {
          StatusPill(
            text = lStr(R.string.overview_pending_badge_compact, state.pendingRequestsCount),
            containerColor = OpsTheme.colors.warningContainer,
            contentColor = OpsTheme.colors.warning,
            icon = Icons.Rounded.Group,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("overview_pending_team_pill")
              .clickable { onOpenTeamRoles() },
          )
        }
      }
    }

    // Dynamic Risk Alerts
    AnimatedVisibility(visible = state.versionDraft.forceUpdate || state.versionDraft.minVersionCode > AdminConstants.CURRENT_VERSION_CODE) {
      val alertForce = lStr(R.string.overview_alert_force)
      val alertMinAbove = lStr(
        R.string.overview_alert_min_above,
        state.versionDraft.minVersionCode,
        AdminConstants.CURRENT_VERSION_NAME,
        AdminConstants.CURRENT_VERSION_CODE,
      )
      WarningBanner(
        isCritical = true,
        message = buildString {
          if (state.versionDraft.forceUpdate) append(alertForce)
          if (state.versionDraft.minVersionCode > AdminConstants.CURRENT_VERSION_CODE) {
            append(alertMinAbove)
          }
        },
      )
    }
    AnimatedVisibility(visible = quota.maxRatio >= 0.7f) {
      WarningBanner(
        isCritical = quota.maxRatio >= 0.9f,
        message = lStr(R.string.overview_quota_warning, (quota.maxRatio * 100).toInt()),
      )
    }

    // Executive KPI Bento Grid (2x2)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      KpiCard(
        modifier = Modifier.weight(1f),
        icon = Icons.Rounded.Group,
        title = lStr(R.string.overview_kpi_users),
        value = state.cloudUsersCount?.toString() ?: "—",
        subtitle = lStr(R.string.overview_kpi_users_sub, CsvAndBackupHelper.formatRelativeAge(state.usersCountFetchedAtMs)),
        accent = OpsTheme.colors.healthy,
      )
      KpiCard(
        modifier = Modifier.weight(1f),
        icon = Icons.Rounded.SystemUpdate,
        title = lStr(R.string.overview_kpi_versions),
        value = "${state.versionBaseline.minVersionCode} / ${state.versionBaseline.latestVersionCode}",
        subtitle = lStr(R.string.overview_kpi_versions_sub, AdminConstants.CURRENT_VERSION_CODE),
        accent = OpsTheme.colors.info,
      )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      KpiCard(
        modifier = Modifier.weight(1f),
        icon = Icons.Rounded.SecurityUpdateWarning,
        title = lStr(R.string.overview_kpi_force),
        value = lStr(if (state.versionBaseline.forceUpdate) R.string.overview_kpi_force_on else R.string.overview_kpi_force_off),
        subtitle = lStr(if (state.versionBaseline.forceUpdate) R.string.overview_kpi_force_on_sub else R.string.overview_kpi_force_off_sub),
        accent = if (state.versionBaseline.forceUpdate) OpsTheme.colors.critical else OpsTheme.colors.healthy,
      )
      val slaColor = when {
        latestSnap == null -> OpsTheme.colors.inkMuted
        crashFree >= 99.5 -> OpsTheme.colors.healthy
        crashFree >= 99.0 -> OpsTheme.colors.warning
        else -> OpsTheme.colors.critical
      }
      KpiCard(
        modifier = Modifier.weight(1f),
        icon = Icons.Rounded.HealthAndSafety,
        title = lStr(R.string.overview_kpi_crash_free),
        value = if (latestSnap != null) "${"%.2f".format(Locale.US, crashFree)}%" else "—",
        subtitle = if (latestSnap != null) lStr(R.string.overview_kpi_stickiness, "%.1f".format(Locale.US, latestSnap.stickinessPercent)) else lStr(R.string.overview_kpi_log_snapshot),
        accent = slaColor,
      )
    }

    // Spark Quota Meter + Read-Saver Card
    OpsCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.DataUsage, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
          Text(lStr(R.string.overview_spark_title), style = MaterialTheme.typography.titleMedium)
        }
        StatusPill(
          text = lStr(R.string.badge_ttl, cacheTtlMin),
          containerColor = OpsTheme.colors.well,
          contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      QuotaBarRow(lStr(R.string.overview_quota_reads), quota.reads, AdminConstants.SPARK_DAILY_READ_LIMIT, quota.readRatio)
      QuotaBarRow(lStr(R.string.overview_quota_writes), quota.writes, AdminConstants.SPARK_DAILY_WRITE_LIMIT, quota.writeRatio)
      QuotaBarRow(lStr(R.string.overview_quota_deletes), quota.deletes, AdminConstants.SPARK_DAILY_DELETE_LIMIT, quota.deleteRatio)

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          lStr(R.string.overview_cache_meta, CsvAndBackupHelper.formatRelativeAge(state.versionFetchedAtMs), quota.utcDate),
          style = MaterialTheme.typography.labelSmall,
          color = OpsTheme.colors.inkMuted,
        )
        OutlinedButton(
          onClick = onRefresh,
          enabled = !state.isRefreshing,
          modifier = Modifier.testTag("overview_refresh_button"),
        ) {
          Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(lStr(if (state.isRefreshing) R.string.action_syncing else R.string.action_refresh))
        }
      }
    }

    // Quick Actions Strip (filtered by role capabilities)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (canWriteAny) {
        QuickActionButton(
          icon = Icons.Rounded.Lock,
          label = lStr(if (safeModeEnabled) R.string.overview_quick_safe_on else R.string.overview_quick_write_mode),
          highlighted = safeModeEnabled,
          onClick = onToggleSafeMode,
        )
      }
      QuickActionButton(icon = Icons.Rounded.Speed, label = lStr(R.string.overview_quick_ping), onClick = onRunHealthPing)
      if (caps.canManageBackupPack) {
        QuickActionButton(icon = Icons.Rounded.Download, label = lStr(R.string.overview_quick_backup), onClick = onOpenBackupPack)
      }
      if (caps.canViewBroadcastTab) {
        QuickActionButton(icon = Icons.Rounded.Campaign, label = lStr(R.string.overview_quick_fcm), onClick = onJumpBroadcast)
      }
    }

    if (!state.diagnosticsMessage.isNullOrBlank()) {
      StatusPill(
        text = state.diagnosticsMessage,
        containerColor = OpsTheme.colors.infoContainer,
        contentColor = OpsTheme.colors.info,
        icon = Icons.Rounded.CloudDone,
      )
    }

    // Play Console Trend Chart Card
    OpsCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.AutoMirrored.Rounded.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
          Text(lStr(R.string.overview_trends_title), style = MaterialTheme.typography.titleMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          TrendRange.entries.forEach { range ->
            val isSelected = selectedRange == range
            FilterChip(
              selected = isSelected,
              onClick = { selectedRange = range },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              ),
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = isSelected,
                borderColor = OpsTheme.colors.borderStrong,
                selectedBorderColor = MaterialTheme.colorScheme.primary,
              ),
              label = { Text(range.label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
            )
          }
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TrendMetric.entries.forEach { metric ->
          val isSelected = selectedMetric == metric
          FilterChip(
            selected = isSelected,
            onClick = { selectedMetric = metric },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primary,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            ),
            border = FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = isSelected,
              borderColor = OpsTheme.colors.borderStrong,
              selectedBorderColor = MaterialTheme.colorScheme.primary,
            ),
            label = { Text(lStr(metric.labelRes), fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
          )
        }
      }

      if (filteredSnapshots.isEmpty()) {
        EmptyStatePanel(
          icon = Icons.AutoMirrored.Rounded.TrendingUp,
          title = lStr(R.string.overview_empty_snapshots_title),
          subtitle = lStr(R.string.overview_empty_snapshots_sub),
          actionLabel = if (caps.canEditMetrics) lStr(R.string.overview_empty_snapshots_action) else null,
          onAction = if (caps.canEditMetrics) onJumpSnapshots else null,
        )
      } else {
        MetricLineChart(
          snapshots = filteredSnapshots,
          metric = selectedMetric,
          lineColor = when (selectedMetric) {
            TrendMetric.UNINSTALLS -> OpsTheme.colors.critical
            TrendMetric.CRASH_FREE -> OpsTheme.colors.info
            else -> MaterialTheme.colorScheme.primary
          },
          gridColor = OpsTheme.colors.border,
          markerColor = OpsTheme.colors.warning,
        )
        val markers = filteredSnapshots.filter { it.releaseMarker.isNotBlank() }
        if (markers.isNotEmpty()) {
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            markers.forEach { snap ->
              StatusPill(
                text = lStr(R.string.overview_pin_prefix, snap.releaseMarker, snap.date),
                containerColor = OpsTheme.colors.warningContainer,
                contentColor = OpsTheme.colors.warning,
              )
            }
          }
        }
      }

      Surface(
        shape = MaterialTheme.shapes.small,
        color = OpsTheme.colors.well,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(10.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(Icons.Rounded.Shield, contentDescription = null, tint = OpsTheme.colors.healthy, modifier = Modifier.size(16.dp))
          Text(
            lStr(R.string.overview_privacy_footer),
            style = MaterialTheme.typography.bodySmall,
            color = OpsTheme.colors.inkMuted,
          )
        }
      }
    }
    Spacer(Modifier.height(12.dp))
  }
}

@Composable
private fun KpiCard(
  modifier: Modifier = Modifier,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  value: String,
  subtitle: String,
  accent: Color,
) {
  OpsCard(modifier = modifier) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(title, style = MaterialTheme.typography.labelLarge, color = OpsTheme.colors.inkMuted, modifier = Modifier.weight(1f))
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = if (OpsTheme.colors.isDark) 0.18f else 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = if (OpsTheme.colors.isDark) 0.32f else 0.20f)),
      ) {
        Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.padding(7.dp).size(16.dp))
      }
    }
    Text(
      text = value,
      style = MaterialTheme.typography.headlineMedium,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
      text = subtitle,
      style = MaterialTheme.typography.labelSmall,
      color = OpsTheme.colors.inkMuted,
    )
  }
}

@Composable
private fun QuotaBarRow(label: String, used: Long, limit: Long, ratio: Float) {
  val barColor = when {
    ratio >= 0.9f -> OpsTheme.colors.critical
    ratio >= 0.7f -> OpsTheme.colors.warning
    else -> MaterialTheme.colorScheme.primary
  }
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
      Text(
        "$used / $limit (${(ratio * 100).toInt()}%)",
        fontFamily = JetBrainsMonoFontFamily,
        style = MaterialTheme.typography.labelSmall,
        color = OpsTheme.colors.inkMuted,
      )
    }
    LinearProgressIndicator(
      progress = { ratio },
      color = barColor,
      trackColor = OpsTheme.colors.well,
      modifier = Modifier
        .fillMaxWidth()
        .height(7.dp)
        .clip(RoundedCornerShape(999.dp)),
    )
  }
}

@Composable
private fun QuickActionButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  highlighted: Boolean = false,
  onClick: () -> Unit,
) {
  if (highlighted) {
    Button(onClick = onClick, modifier = Modifier.height(48.dp)) {
      Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text(label)
    }
  } else {
    OutlinedButton(
      onClick = onClick,
      border = BorderStroke(1.dp, OpsTheme.colors.border),
      modifier = Modifier.height(48.dp),
    ) {
      Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text(label)
    }
  }
}

@Composable
private fun MetricLineChart(
  snapshots: List<MetricsSnapshot>,
  metric: TrendMetric,
  lineColor: Color,
  gridColor: Color,
  markerColor: Color,
) {
  val values = snapshots.map {
    when (metric) {
      TrendMetric.INSTALLS -> it.totalInstalls.toDouble()
      TrendMetric.DAU -> it.dau.toDouble()
      TrendMetric.MAU -> it.mau.toDouble()
      TrendMetric.UNINSTALLS -> it.uninstalls.toDouble()
      TrendMetric.CRASH_FREE -> it.crashFreePercent
    }
  }
  val minVal = if (metric == TrendMetric.CRASH_FREE) (values.minOrNull() ?: 95.0).coerceAtMost(98.0) else 0.0
  val maxVal = (values.maxOrNull() ?: 1.0).coerceAtLeast(minVal + 1.0)

  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(170.dp),
    ) {
      val ringBgColor = MaterialTheme.colorScheme.surface
      Canvas(modifier = Modifier.matchParentSize()) {
        val w = size.width
        val h = size.height
        val padY = 16f
        val plotH = (h - padY * 2f).coerceAtLeast(10f)
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

        // Subtle dashed horizontal grid lines
        repeat(4) { i ->
          val gy = padY + (plotH * i / 3f)
          drawLine(
            color = gridColor,
            start = Offset(0f, gy),
            end = Offset(w, gy),
            strokeWidth = 1.5f,
            pathEffect = dashEffect,
          )
        }

        val points = values.mapIndexed { idx, v ->
          val x = if (values.size == 1) w / 2f else (idx.toFloat() / (values.size - 1)) * w
          val norm = ((v - minVal) / (maxVal - minVal)).toFloat().coerceIn(0f, 1f)
          val y = padY + plotH * (1f - norm)
          Offset(x, y)
        }

        if (points.size >= 2) {
          val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
          }
          val areaPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, h)
            lineTo(points.first().x, h)
            close()
          }
          drawPath(
            path = areaPath,
            brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f), Color.Transparent)),
          )
          drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
        }

        points.forEachIndexed { idx, pt ->
          if (snapshots[idx].releaseMarker.isNotBlank()) {
            drawLine(markerColor.copy(alpha = 0.7f), Offset(pt.x, 0f), Offset(pt.x, h), strokeWidth = 2f, pathEffect = dashEffect)
            drawCircle(color = ringBgColor, radius = 10f, center = Offset(pt.x, 12f))
            drawCircle(color = markerColor, radius = 6.5f, center = Offset(pt.x, 12f))
          }
          drawCircle(color = ringBgColor, radius = 9.5f, center = pt)
          drawCircle(color = lineColor, radius = 6f, center = pt)
        }
      }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(snapshots.first().date, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
      Text(
        lStr(R.string.overview_max_prefix, if (metric == TrendMetric.CRASH_FREE) "%.2f%%".format(Locale.US, maxVal) else maxVal.toInt().toString()),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
      )
      Text(snapshots.last().date, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
    }
  }
}
