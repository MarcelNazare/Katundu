package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.domain.model.MoneyFormat
import com.example.ui.theme.LocalSemanticColors
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private tailrec fun Context?.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

@Suppress("DiscouragedApi")
private fun resolveWebClientId(context: Context): String? {
  val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
  if (resId == 0) return null
  return try {
    context.getString(resId).takeIf { it.isNotBlank() }
  } catch (_: Exception) {
    null
  }
}

fun firebaseAuthOrNull(context: Context): FirebaseAuth? {
  val appContext = context.applicationContext
  if (FirebaseApp.getApps(appContext).isEmpty()) return null
  return runCatching { Firebase.auth }.getOrNull()
}

fun attemptSilentGoogleSignIn(
  context: Context,
  credentialManager: CredentialManager,
  scope: CoroutineScope,
  onSuccess: () -> Unit,
  onFinishedWithoutSignIn: () -> Unit = {},
) {
  val auth =
    firebaseAuthOrNull(context) ?: run {
      onFinishedWithoutSignIn()
      return
    }
  if (auth.currentUser != null) {
    onSuccess()
    return
  }
  val activity = context.findActivity() ?: run {
    onFinishedWithoutSignIn()
    return
  }
  val clientId =
    resolveWebClientId(context)
      ?: run {
        onFinishedWithoutSignIn()
        return
      }
  val googleIdOption =
    GetGoogleIdOption.Builder()
      .setFilterByAuthorizedAccounts(true)
      .setServerClientId(clientId)
      .setAutoSelectEnabled(true)
      .build()
  val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
  scope.launch {
    try {
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        onSuccess()
      } else {
        onFinishedWithoutSignIn()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      onFinishedWithoutSignIn()
    }
  }
}

fun launchInteractiveGoogleSignIn(
  context: Context,
  credentialManager: CredentialManager,
  scope: CoroutineScope,
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit,
  onAuthCancelled: () -> Unit,
) {
  val activity =
    context.findActivity() ?: run {
      onAuthError("Unable to launch Google Sign-In without an Activity context")
      return
    }
  val auth =
    firebaseAuthOrNull(context) ?: run {
      onAuthError("Cloud sync is unavailable in this build because Firebase is not configured.")
      return
    }
  val clientId =
    resolveWebClientId(context)
      ?: run {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
      }
  val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
  val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
  scope.launch {
    try {
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        onAuthSuccess()
      } else {
        onAuthError("Unexpected credential type returned")
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
      onAuthCancelled()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e("Auth", "Google Sign-In failed", e)
      onAuthError(e.localizedMessage ?: "Sign in failed")
    }
  }
}

fun performGoogleSignOut(
  credentialManager: CredentialManager,
  scope: CoroutineScope,
  onBeforeSignOut: suspend () -> Unit = {},
  onSignOutComplete: () -> Unit = {},
) {
  scope.launch {
    withContext(NonCancellable) {
      try {
        onBeforeSignOut()
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
      } catch (e: Exception) {
        Log.w("Auth", "Failed to clear credential state: ${e.message}")
      } finally {
        runCatching { Firebase.auth.signOut() }
        onSignOutComplete()
      }
    }
  }
}

@Composable
fun CloudSyncCard(
  signedInEmail: String?,
  cloudSyncEnabled: Boolean,
  isSyncing: Boolean,
  lastSyncedAtMillis: Long,
  onSyncNow: () -> Unit,
  onToggleCloudSync: (Boolean) -> Unit,
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit,
  onSignOutComplete: suspend () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  var isSigningIn by remember { mutableStateOf(false) }

  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val isSignedIn = !signedInEmail.isNullOrBlank()

  ShadcnCard(modifier = modifier.testTag("cloud_sync_card")) {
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
          Icon(
            imageVector = if (isSignedIn) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
            contentDescription = null,
            tint = if (isSignedIn) semantic.inStock else scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
          Column {
            Text("Optional Cloud Sync", style = MaterialTheme.typography.titleMedium)
            Text(
              text =
                if (isSignedIn) "Connected as $signedInEmail"
                else "Local-first storage active. Sign in with Google to back up & sync Finance records.",
              style = MaterialTheme.typography.bodySmall,
              color = scheme.onSurfaceVariant,
            )
          }
        }
        ShadcnBadge(
          text = if (isSignedIn) "Connected" else "Local Only",
          variant = if (isSignedIn) ShadcnBadgeVariant.SUCCESS else ShadcnBadgeVariant.SECONDARY,
        )
      }

      if (!isSignedIn) {
        ShadcnPrimaryButton(
          onClick = {
            isSigningIn = true
            launchInteractiveGoogleSignIn(
              context = context,
              credentialManager = credentialManager,
              scope = scope,
              onAuthSuccess = {
                isSigningIn = false
                onAuthSuccess()
              },
              onAuthError = { msg ->
                isSigningIn = false
                onAuthError(msg)
              },
              onAuthCancelled = {
                isSigningIn = false
              },
            )
          },
          enabled = !isSigningIn,
          modifier = Modifier.fillMaxWidth().testTag("google_sign_in_button"),
        ) {
          if (isSigningIn) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = scheme.onPrimary,
            )
            Spacer(Modifier.width(8.dp))
            Text("Signing in...")
          } else {
            Text("Sign in with Google")
          }
        }
      } else {
        HorizontalDivider(color = semantic.cardBorder)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Auto-sync Finance Ledger", style = MaterialTheme.typography.titleSmall)
            Text(
              text =
                if (lastSyncedAtMillis > 0L) "Last synced: ${MoneyFormat.formatTimestamp(lastSyncedAtMillis)}"
                else "Not synced yet",
              style = MaterialTheme.typography.bodySmall,
              color = scheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = cloudSyncEnabled,
            onCheckedChange = onToggleCloudSync,
            modifier = Modifier.testTag("cloud_sync_switch"),
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ShadcnPrimaryButton(
            onClick = onSyncNow,
            enabled = !isSyncing,
            modifier = Modifier.weight(1f).testTag("sync_now_button"),
          ) {
            if (isSyncing) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = scheme.onPrimary,
              )
              Spacer(Modifier.width(6.dp))
              Text("Syncing...")
            } else {
              Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Sync Now")
            }
          }
          ShadcnOutlineButton(
            onClick = {
              performGoogleSignOut(
                credentialManager = credentialManager,
                scope = scope,
                onBeforeSignOut = onSignOutComplete,
              )
            },
            modifier = Modifier.weight(1f).testTag("google_sign_out_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Sign Out")
          }
        }
      }
    }
  }
}

@Composable
fun CompactCloudStatusPill(
  signedIn: Boolean,
  isSyncing: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val semantic = LocalSemanticColors.current
  val scheme = MaterialTheme.colorScheme
  Surface(
    onClick = onClick,
    modifier = modifier,
    shape = RoundedCornerShape(6.dp),
    color = if (signedIn) semantic.inStockContainer else semantic.mutedSurface,
    border = BorderStroke(1.dp, if (signedIn) semantic.inStockBorder else semantic.cardBorder),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector =
          when {
            isSyncing -> Icons.Rounded.Sync
            signedIn -> Icons.Rounded.CloudDone
            else -> Icons.Rounded.CloudOff
          },
        contentDescription = "Cloud Sync Status",
        tint = if (signedIn) semantic.inStock else scheme.onSurfaceVariant,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text =
          when {
            isSyncing -> "Syncing"
            signedIn -> "Cloud On"
            else -> "Local"
          },
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = if (signedIn) semantic.inStock else scheme.onSurfaceVariant,
      )
    }
  }
}
