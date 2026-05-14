package com.jamtime.smswithstyle

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.provider.Telephony
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.jamtime.smswithstyle.ui.ConversationListScreen
import com.jamtime.smswithstyle.ui.ThreadScreen
import com.jamtime.smswithstyle.ui.theme.SmsWithStyleTheme

class MainActivity : ComponentActivity() {

    /**
     * Bumped on every onResume. AppContent keys a LaunchedEffect off this so it
     * re-reads default-SMS / permission status after the user returns from the
     * role chooser, the system Settings app, or anywhere else. We do this
     * directly on the Activity instead of via LocalLifecycleOwner because the
     * latter is deprecated in Compose 1.7 and reliably no-ops without an
     * explicit lifecycle-runtime-compose dependency.
     */
    private val resumeTick = mutableIntStateOf(0)

    override fun onResume() {
        super.onResume()
        resumeTick.intValue += 1
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SmsWithStyleTheme {
                Scaffold { padding ->
                    AppContent(
                        modifier = Modifier.padding(padding),
                        resumeTick = resumeTick.intValue,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppContent(modifier: Modifier, resumeTick: Int) {
    val ctx = LocalContext.current
    var isDefault by remember { mutableStateOf(isDefaultSmsApp(ctx)) }
    var hasOtherPerms by remember { mutableStateOf(hasContactAndNotifPerms(ctx)) }

    LaunchedEffect(resumeTick) {
        isDefault = isDefaultSmsApp(ctx)
        hasOtherPerms = hasContactAndNotifPerms(ctx)
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { hasOtherPerms = hasContactAndNotifPerms(ctx) }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        isDefault = isDefaultSmsApp(ctx)
        hasOtherPerms = hasContactAndNotifPerms(ctx)
    }

    if (isDefault && hasOtherPerms) {
        AppNav(modifier)
        return
    }

    Onboarding(
        modifier = modifier,
        isDefault = isDefault,
        hasOtherPerms = hasOtherPerms,
        currentDefaultPkg = run {
            val telephony = Telephony.Sms.getDefaultSmsPackage(ctx) ?: "(none)"
            val role = if (Build.VERSION.SDK_INT >= 29) {
                val held = ctx.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_SMS)
                if (held == true) "held" else "not-held"
            } else "n/a"
            "telephony=$telephony, role=$role"
        },
        ourPkg = ctx.packageName,
        onMakeDefault = { roleLauncher.launch(buildRoleIntent(ctx)) },
        onRequestPerms = { permLauncher.launch(OTHER_PERMS) },
        onOpenSettings = { openAppSettings(ctx) },
        onRecheck = {
            isDefault = isDefaultSmsApp(ctx)
            hasOtherPerms = hasContactAndNotifPerms(ctx)
        },
    )
}

@Composable
private fun Onboarding(
    modifier: Modifier,
    isDefault: Boolean,
    hasOtherPerms: Boolean,
    currentDefaultPkg: String,
    ourPkg: String,
    onMakeDefault: () -> Unit,
    onRequestPerms: () -> Unit,
    onOpenSettings: () -> Unit,
    onRecheck: () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "Two things to set up before we can show your messages:" +
                " make this the default SMS app, and grant Contacts +" +
                " notification access. Order matters — Android only" +
                " unlocks SMS access for the default SMS app.",
        )
        if (!isDefault) {
            Button(modifier = Modifier.fillMaxWidth(), onClick = onMakeDefault) {
                Text("1. Make this the default SMS app")
            }
        } else {
            Text("✓ Default SMS app")
        }
        if (!hasOtherPerms) {
            Button(modifier = Modifier.fillMaxWidth(), onClick = onRequestPerms) {
                Text("2. Grant Contacts & notifications")
            }
        } else {
            Text("✓ Contacts & notifications granted")
        }
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = onRecheck) {
            Text("Re-check status")
        }
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = onOpenSettings) {
            Text("Open app settings (fallback)")
        }
        Text(
            text = "Diagnostic — system default: $currentDefaultPkg\n" +
                "this app's package: $ourPkg",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun AppNav(modifier: Modifier) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "list", modifier = modifier) {
        composable("list") {
            ConversationListScreen(onOpenThread = { id -> nav.navigate("thread/$id") })
        }
        composable("thread/{id}") { entry ->
            val id = entry.arguments?.getString("id")?.toLongOrNull() ?: return@composable
            ThreadScreen(threadId = id, onBack = { nav.popBackStack() })
        }
    }
}

private fun isDefaultSmsApp(ctx: Context): Boolean {
    if (Build.VERSION.SDK_INT >= 29) {
        val rm = ctx.getSystemService(RoleManager::class.java)
        if (rm != null) return rm.isRoleHeld(RoleManager.ROLE_SMS)
    }
    return Telephony.Sms.getDefaultSmsPackage(ctx) == ctx.packageName
}

private fun hasContactAndNotifPerms(ctx: Context): Boolean =
    OTHER_PERMS.all {
        ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED
    }

private fun buildRoleIntent(ctx: Context): Intent =
    if (Build.VERSION.SDK_INT >= 29) {
        val rm = ctx.getSystemService(RoleManager::class.java)
        rm.createRequestRoleIntent(RoleManager.ROLE_SMS)
    } else {
        @Suppress("DEPRECATION")
        Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).putExtra(
            Telephony.Sms.Intents.EXTRA_PACKAGE_NAME,
            ctx.packageName,
        )
    }

private fun openAppSettings(ctx: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", ctx.packageName, null)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    ctx.startActivity(intent)
}

private val OTHER_PERMS: Array<String> = buildList {
    add(Manifest.permission.READ_CONTACTS)
    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
}.toTypedArray()
