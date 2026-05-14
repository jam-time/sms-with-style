package com.jamtime.smswithstyle

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Telephony
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.jamtime.smswithstyle.ui.ConversationListScreen
import com.jamtime.smswithstyle.ui.ThreadScreen
import com.jamtime.smswithstyle.ui.theme.SmsWithStyleTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SmsWithStyleTheme {
                Scaffold { padding ->
                    AppContent(Modifier.padding(padding))
                }
            }
        }
    }
}

@Composable
private fun AppContent(modifier: Modifier = Modifier) {
    val nav = rememberNavController()
    var hasPerms by remember { mutableStateOf(false) }
    var isDefault by remember { mutableStateOf(false) }

    val ctx = androidx.compose.ui.platform.LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        hasPerms = result.values.all { it }
    }
    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        isDefault = Telephony.Sms.getDefaultSmsPackage(ctx) == ctx.packageName
    }

    LaunchedEffect(Unit) {
        hasPerms = REQUIRED_PERMS.all {
            ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED
        }
        isDefault = Telephony.Sms.getDefaultSmsPackage(ctx) == ctx.packageName
        if (!hasPerms) permLauncher.launch(REQUIRED_PERMS)
    }

    if (!hasPerms || !isDefault) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("SMS with Style needs permission to read & send messages, and to be the default SMS app.")
            if (!hasPerms) {
                Button(onClick = { permLauncher.launch(REQUIRED_PERMS) }) {
                    Text("Grant permissions")
                }
            } else if (!isDefault) {
                Button(onClick = {
                    val intent = if (Build.VERSION.SDK_INT >= 29) {
                        val rm = ctx.getSystemService(RoleManager::class.java)
                        rm.createRequestRoleIntent(RoleManager.ROLE_SMS)
                    } else {
                        @Suppress("DEPRECATION")
                        Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).putExtra(
                            Telephony.Sms.Intents.EXTRA_PACKAGE_NAME,
                            ctx.packageName,
                        )
                    }
                    roleLauncher.launch(intent)
                }) {
                    Text("Set as default SMS app")
                }
            }
        }
        return
    }

    NavHost(
        navController = nav,
        startDestination = "list",
        modifier = modifier,
    ) {
        composable("list") {
            ConversationListScreen(onOpenThread = { id -> nav.navigate("thread/$id") })
        }
        composable("thread/{id}") { entry ->
            val id = entry.arguments?.getString("id")?.toLongOrNull() ?: return@composable
            ThreadScreen(threadId = id, onBack = { nav.popBackStack() })
        }
    }
}

private val REQUIRED_PERMS = buildList {
    add(Manifest.permission.READ_SMS)
    add(Manifest.permission.SEND_SMS)
    add(Manifest.permission.RECEIVE_SMS)
    add(Manifest.permission.READ_CONTACTS)
    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
}.toTypedArray()
