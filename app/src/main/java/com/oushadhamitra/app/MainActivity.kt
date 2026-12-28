package com.oushadhamitra.app

import android.content.*
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.*
import androidx.activity.compose.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.*
import androidx.navigation.compose.*
import com.oushadhamitra.app.audio.AudioScreen
import com.oushadhamitra.app.core.*
import com.oushadhamitra.app.data.*
import com.oushadhamitra.app.presentation.*
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import kotlinx.coroutines.flow.first

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var unlocked by mutableStateOf(false)

    override fun onStop() {
        unlocked = false
        super.onStop()
    }

    private val vm: Model by viewModels()
    private var request by mutableStateOf<Intent?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        request = intent
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (savedInstanceState == null) request = intent
        setContent {
            val initial by
                produceState<androidx.datastore.preferences.core.Preferences?>(null) {
                    preferences.data.collect { value = it }
                }
            val p = initial ?: return@setContent
            if (p["lock"] == "yes" && !unlocked && android.os.Build.VERSION.SDK_INT >= 30) {
                Theme(p["theme"]) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(
                            Modifier.systemBarsPadding().padding(28.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Title("Oushadha Mitra")
                            Act("Unlock", true) { unlock { unlocked = true } }
                            Act(stringResource(R.string.action_33)) {
                                stopService(
                                    Intent(
                                        this@MainActivity,
                                        com.oushadhamitra.app.alarm.Ring::class.java,
                                    )
                                )
                            }
                        }
                    }
                }
                return@setContent
            }
            val cfg =
                android.content.res.Configuration(resources.configuration).apply {
                    setLocale(Locale.forLanguageTag(p["language"].ifBlank { "en" }))
                }
            val ctx = remember(cfg) {
                val translated = createConfigurationContext(cfg).resources
                object : ContextWrapper(this@MainActivity) {
                    override fun getResources() = translated
                }
            }
            CompositionLocalProvider(LocalContext provides ctx, LocalConfiguration provides cfg) {
                Theme(p["theme"]) {
                    val nav = rememberNavController()
                    val tabs = listOf("Home", "Medicines", "Schedule", "History", "Settings")
                    val labels =
                        listOf(
                                R.string.home,
                                R.string.medicines,
                                R.string.schedule,
                                R.string.history,
                                R.string.settings,
                            )
                            .map { stringResource(it) }
                    val screen =
                        nav.currentBackStackEntryAsState().value?.destination?.route ?: "Splash"
                    val go: (String) -> Unit = { dest ->
                        nav.navigate(dest) {
                            launchSingleTop = true
                            if (dest in tabs) popUpTo(nav.graph.id) { inclusive = false }
                        }
                    }
                    LaunchedEffect(request) {
                        val pref = preferences.data.first()
                        val uri = request?.data
                        if (uri?.host == "alarm" && uri.pathSegments.size == 2) {
                            vm.event = uri.pathSegments.first()
                            go("Alarm")
                            val action = uri.lastPathSegment
                            val id = vm.event
                            val record = vm.dao.getReminderOccurrence(id)
                            if (
                                record?.status == "TRIGGERED" &&
                                    action in listOf("TAKEN", "SNOOZED")
                            )
                                vm.confirm(
                                    record.label +
                                        " • " +
                                        stamp(record.due) +
                                        "\n" +
                                        if (action == "TAKEN") "Record as taken?"
                                        else "Snooze 5 minutes?"
                                ) {
                                    vm.runJob({ go("Home") }) { vm.repo.action(id, action!!) }
                                }
                        } else if (screen == "Splash")
                            go(if (pref["ready"] == "yes") "Home" else "Language")
                    }
                    Scaffold(
                        bottomBar = {
                            if (screen in tabs)
                                NavigationBar {
                                    tabs.forEachIndexed { i, t ->
                                        NavigationBarItem(
                                            screen == t,
                                            { go(t) },
                                            icon = {
                                                Text(
                                                    listOf("⌂", "✚", "◷", "↺", "⚙")[i],
                                                    fontSize = 23.sp,
                                                )
                                            },
                                            label = { Text(labels[i], fontSize = 11.sp) },
                                        )
                                    }
                                }
                        }
                    ) { padding ->
                        NavHost(nav, "Splash") {
                            (tabs +
                                    listOf(
                                        "Splash",
                                        "Language",
                                        "Welcome",
                                        "Permissions",
                                        "Patient",
                                        "Diagnostics",
                                        "Add medicine",
                                        "Edit medicine",
                                        "Import PDF",
                                        "Verify",
                                        "Configure",
                                        "Preview",
                                        "Stock",
                                        "Prescription",
                                        "Highlights",
                                        "Record",
                                        "Voices",
                                        "Calendar",
                                        "Reports",
                                        "Missed",
                                        "Alarm",
                                    ))
                                .forEach {
                                    composable(it) { entry ->
                                        val screen = entry.destination.route!!
                                        Column(
                                            Modifier.padding(padding)
                                                .fillMaxSize()
                                                .verticalScroll(rememberScrollState())
                                                .imePadding()
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(14.dp),
                                        ) {
                                            if (
                                                screen !in tabs &&
                                                    screen != "Splash" &&
                                                    p["ready"] == "yes"
                                            )
                                                TextButton({
                                                    if (!nav.popBackStack()) go("Home")
                                                }) {
                                                    Text(
                                                        stringResource(R.string.action_60),
                                                        fontSize = 18.sp,
                                                    )
                                                }
                                            Title(
                                                if (screen in tabs) labels[tabs.indexOf(screen)]
                                                else if (screen == "Splash") "Oushadha Mitra"
                                                else routeTitle(screen)
                                            )
                                            if (vm.busy)
                                                LinearProgressIndicator(Modifier.fillMaxWidth())
                                            key(screen) {
                                                when (screen) {
                                                    "Splash" -> CircularProgressIndicator()
                                                    "Language",
                                                    "Welcome",
                                                    "Permissions",
                                                    "Patient",
                                                    "Settings",
                                                    "Diagnostics" ->
                                                        Settings(screen, vm, go, this@MainActivity)
                                                    "Add medicine",
                                                    "Edit medicine",
                                                    "Import PDF",
                                                    "Verify",
                                                    "Configure",
                                                    "Preview",
                                                    "Medicines",
                                                    "Stock" -> Editor(screen, vm, go)
                                                    "Prescription",
                                                    "Highlights" ->
                                                        Viewer(vm, screen == "Highlights", go)
                                                    "Record",
                                                    "Voices" ->
                                                        AudioScreen(vm, screen == "Record", go)
                                                    else -> Timeline(screen, vm, go)
                                                }
                                            }
                                        }
                                    }
                                }
                        }
                    }
                    if (vm.message != "")
                        AlertDialog(
                            { vm.message = "" },
                            text = { Text(vm.message) },
                            confirmButton = { TextButton({ vm.message = "" }) { Text("OK") } },
                        )
                    vm.confirmation?.let { (message, action) ->
                        AlertDialog(
                            { vm.confirmation = null },
                            text = { Text(message) },
                            confirmButton = {
                                TextButton({
                                    vm.confirmation = null
                                    action()
                                }) {
                                    Text(stringResource(R.string.action_58))
                                }
                            },
                            dismissButton = {
                                TextButton({ vm.confirmation = null }) {
                                    Text(stringResource(R.string.action_59))
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun routeTitle(s: String) =
    when (s) {
        "Welcome" -> stringResource(R.string.action_0)
        "Language" -> stringResource(R.string.action_1)
        "Permissions" -> stringResource(R.string.action_2)
        "Patient" -> stringResource(R.string.action_3)
        "Patients" -> stringResource(R.string.action_4)
        "Diagnostics" -> stringResource(R.string.action_5)
        "Add medicine" -> stringResource(R.string.action_6)
        "Edit medicine" -> stringResource(R.string.action_7)
        "Import PDF" -> stringResource(R.string.action_8)
        "Verify" -> stringResource(R.string.action_9)
        "Configure" -> stringResource(R.string.action_10)
        "Preview" -> stringResource(R.string.action_11)
        "Stock" -> stringResource(R.string.action_12)
        "Prescription" -> stringResource(R.string.action_13)
        "Highlights" -> stringResource(R.string.action_14)
        "Record" -> stringResource(R.string.action_15)
        "Voices" -> stringResource(R.string.action_16)
        "Calendar" -> stringResource(R.string.action_17)
        "Reports" -> stringResource(R.string.action_18)
        "Missed" -> stringResource(R.string.action_19)
        else -> s
    }
