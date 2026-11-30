package com.gamescheck.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.runtime.collectAsState
import com.gamescheck.app.data.Store
import com.gamescheck.app.data.Tasks
import com.gamescheck.app.data.TrackedApp
import com.gamescheck.app.notify.Notifier
import com.gamescheck.app.notify.ReminderScheduler
import com.gamescheck.app.notify.Work
import com.gamescheck.app.update.UpdateChecker
import com.gamescheck.app.update.UpdateUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        Notifier.ensureChannel(this)
        Work.ensure(this)
        setContent {
            GamesCheckTheme {
                AppRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        runCatching {
            Tasks.refreshAll(this)
            ReminderScheduler.schedule(this)
        }
    }
}

@Composable
private fun AppRoot() {
    val ctx = LocalContext.current
    val state by Store.state.collectAsState()
    val updateInfo by UpdateUi.available.collectAsState()
    var tab by rememberSaveable { mutableStateOf(0) }
    var addOpen by remember { mutableStateOf(false) }
    var showGroups by remember { mutableStateOf(false) }
    var groupMenu by remember { mutableStateOf<String?>(null) }
    var menuApp by remember { mutableStateOf<TrackedApp?>(null) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                ctx, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        withContext(Dispatchers.IO) {
            val info = UpdateChecker.check(ctx.applicationContext, false)
            if (info != null) UpdateUi.available.value = info
        }
    }

    if (showGroups) {
        GroupManagementScreen(state = state, onBack = { showGroups = false })
    } else {
        Scaffold(
            floatingActionButton = {
                if (tab == 0) {
                    FloatingActionButton(
                        onClick = { addOpen = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "添加游戏")
                    }
                }
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        icon = { Icon(Icons.Default.Check, contentDescription = null) },
                        label = { Text("今日") }
                    )
                    NavigationBarItem(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        icon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                        label = { Text("历史") }
                    )
                    NavigationBarItem(
                        selected = tab == 2,
                        onClick = { tab = 2 },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text("设置") }
                    )
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (tab) {
                    0 -> TodayScreen(
                        state = state,
                        onLongPress = { menuApp = it },
                        onLongPressGroup = { groupMenu = it },
                        onAdd = { addOpen = true },
                        onOpenSettings = { tab = 2 }
                    )

                    1 -> HistoryScreen(state)

                    else -> SettingsScreen(
                        state = state,
                        onAdd = { addOpen = true },
                        onManageGroups = { showGroups = true }
                    )
                }
            }
        }
    }

    if (addOpen) {
        AddGamesDialog(onDismiss = { addOpen = false })
    }

    menuApp?.let { app ->
        AppMenuDialog(
            app = app,
            onDismiss = { menuApp = null },
            onManageGroups = {
                menuApp = null
                showGroups = true
            }
        )
    }

    groupMenu?.let { group ->
        GroupMenuDialog(
            group = group,
            onDismiss = { groupMenu = null },
            onManageGroups = {
                groupMenu = null
                showGroups = true
            }
        )
    }

    updateInfo?.let { info ->
        UpdateDialog(info = info, onDismiss = { UpdateUi.available.value = null })
    }
}
