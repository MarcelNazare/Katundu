package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.remote.AppUpdateChecker
import com.example.data.remote.UpdateCheckResult
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.LocalSemanticColors
import kotlinx.coroutines.launch

@Composable
fun AppUpdateCard(
  onExportBackupFirst: () -> Unit,
  onNotify: (message: String, isError: Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current

  var isChecking by remember { mutableStateOf(false) }
  var checkResult by remember { mutableStateOf<UpdateCheckResult?>(null) }

  ShadcnCard(modifier = modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
          Text("App Updates & Version", style = MaterialTheme.typography.titleMedium)
        }
        ShadcnBadge(
          text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
          variant = ShadcnBadgeVariant.SECONDARY,
        )
      }

      Text(
        text = "Package: ${BuildConfig.APPLICATION_ID} · Build: ${BuildConfig.BUILD_TYPE}",
        style = LedgerNumberSmall,
        color = scheme.onSurfaceVariant,
      )

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ShadcnPrimaryButton(
          onClick = {
            if (!isChecking) {
              isChecking = true
              scope.launch {
                checkResult = AppUpdateChecker.checkForUpdates(BuildConfig.VERSION_NAME)
                isChecking = false
              }
            }
          },
          enabled = !isChecking,
          modifier = Modifier.weight(1f).testTag("check_updates_button"),
        ) {
          if (isChecking) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = scheme.onPrimary,
            )
            Spacer(Modifier.width(8.dp))
            Text("Checking…")
          } else {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Check for Updates")
          }
        }

        ShadcnOutlineButton(
          onClick = {
            runCatching {
              context.startActivity(AppUpdateChecker.openExternalUrlIntent(AppUpdateChecker.RELEASES_PAGE_URL))
            }.onFailure {
              onNotify("Could not open browser for releases", true)
            }
          },
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
          modifier = Modifier.testTag("open_releases_page_button"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open GitHub Releases", modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Releases")
        }
      }

      when (val result = checkResult) {
        is UpdateCheckResult.UpdateAvailable -> {
          val release = result.release
          val apk = release.apkAsset
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = semantic.inStockContainer,
            border = BorderStroke(1.dp, semantic.inStockBorder),
            modifier = Modifier.fillMaxWidth().testTag("update_available_banner"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  Icons.Rounded.NewReleases,
                  contentDescription = null,
                  tint = semantic.inStock,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Update Ready: ${release.releaseName}",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = semantic.inStock,
                )
              }

              if (release.releaseNotes.isNotBlank()) {
                Text(
                  text = release.releaseNotes,
                  style = MaterialTheme.typography.bodySmall,
                  color = scheme.onSurface,
                  maxLines = 4,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              if (apk != null) {
                val sizeLabel = AppUpdateChecker.formatApkSize(apk.sizeBytes)
                Text(
                  text = if (sizeLabel.isNotEmpty()) "APK: ${apk.name} ($sizeLabel)" else "APK: ${apk.name}",
                  style = LedgerNumberSmall,
                  color = scheme.onSurfaceVariant,
                )
              }

              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShadcnPrimaryButton(
                  onClick = {
                    val targetUrl = apk?.downloadUrl ?: release.htmlUrl
                    runCatching {
                      context.startActivity(AppUpdateChecker.openExternalUrlIntent(targetUrl))
                    }.onFailure {
                      onNotify("Could not open download link", true)
                    }
                  },
                  modifier = Modifier.weight(1f).testTag("download_update_apk_button"),
                ) {
                  Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text(if (apk != null) "Download Update APK" else "Open Release")
                }

                ShadcnOutlineButton(
                  onClick = onExportBackupFirst,
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                  modifier = Modifier.testTag("pre_update_backup_button"),
                ) {
                  Icon(Icons.Rounded.Backup, contentDescription = "Backup Data First", modifier = Modifier.size(15.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Backup")
                }
              }
            }
          }
        }

        is UpdateCheckResult.UpToDate -> {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = semantic.mutedSurface,
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = semantic.inStock, modifier = Modifier.size(16.dp))
              Text(
                text = "You're up to date (latest: ${result.latestTag}).",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurface,
              )
            }
          }
        }

        is UpdateCheckResult.Error -> {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = semantic.mutedSurface,
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = result.message,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
              )
              TextButton(
                onClick = {
                  runCatching {
                    context.startActivity(AppUpdateChecker.openExternalUrlIntent(AppUpdateChecker.RELEASES_PAGE_URL))
                  }
                },
              ) {
                Text("Open GitHub")
              }
            }
          }
        }

        null -> Unit
      }

      HorizontalDivider(color = semantic.cardBorder)
      Text(
        text =
          "Updating in place keeps your local data when signed with the same keystore. " +
            "If switching from a debug build to a release APK for the first time, export a JSON backup first.",
        style = MaterialTheme.typography.bodySmall,
        color = scheme.onSurfaceVariant,
      )
    }
  }
}
