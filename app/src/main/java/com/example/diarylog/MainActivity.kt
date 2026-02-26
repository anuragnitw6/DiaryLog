package com.example.diarylog
import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.absoluteValue
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.NavController

// --- NAVIGATION CONFIG ---
sealed class Screen(val route: String, val icon: ImageVector, val label: String) {
    object Timeline : Screen("list", Icons.Rounded.List, "Chronicle")
    object Calendar : Screen("calendar", Icons.Rounded.DateRange, "Calendar")
    object Stats : Screen("stats", Icons.Rounded.Analytics, "Insights")
    object Settings : Screen("settings", Icons.Rounded.Settings, "Settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContent {
            MainScreen()
        }
    }
}

@Composable
fun MainScreen() {
    val navController = rememberNavController()
    val vm: DiaryViewModel = viewModel()

    // Global App State
    var isDarkMode by remember { mutableStateOf(false) }
    var passcodeEnabled by remember { mutableStateOf(false) }
    var savedPasscode by remember { mutableStateOf("1234") }
    var isUnlocked by remember { mutableStateOf(false) }

    val colorScheme = if (isDarkMode) darkColorScheme(
        primary = Color(0xFF0A84FF),
        background = Color(0xFF000000),
        surface = Color(0xFF1C1C1E),
        onSurface = Color.White,
        onSurfaceVariant = Color.Gray
    ) else lightColorScheme(
        primary = Color(0xFF007AFF),
        background = Color(0xFFF2F2F7),
        surface = Color.White,
        onSurfaceVariant = Color(0xFF8E8E93)
    )

    MaterialTheme(colorScheme = colorScheme) {
        if (passcodeEnabled && !isUnlocked) {
            PasscodeScreen(
                correctPin = savedPasscode,
                onUnlocked = { isUnlocked = true }
            )
        } else {
            Scaffold(
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                        tonalElevation = 0.dp
                    ) {
                        val navBackStackEntry by navController.currentBackStackEntryAsState()
                        val currentRoute = navBackStackEntry?.destination?.route
                        val items = listOf(Screen.Timeline, Screen.Calendar, Screen.Stats, Screen.Settings)

                        items.forEach { screen ->
                            NavigationBarItem(
                                icon = { Icon(screen.icon, contentDescription = screen.label) },
                                label = { Text(screen.label, fontSize = 10.sp) },
                                selected = currentRoute == screen.route,
                                onClick = {
                                    navController.navigate(screen.route) {
                                        popUpTo(navController.graph.startDestinationId)
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }
                    }
                },
                floatingActionButton = {
                    FloatingActionButton(
                        onClick = { navController.navigate("add") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        shape = CircleShape
                    ) { Icon(Icons.Default.Add, "Add Entry") }
                }
            ) { padding ->
                NavHost(navController, Screen.Timeline.route, Modifier.padding(padding)) {
                    composable(Screen.Timeline.route) { TimelineScreen(vm, navController) }
                    composable(Screen.Calendar.route) { CalendarScreen(vm, navController) }
                    composable(Screen.Stats.route) { StatsScreen(vm) }
                    composable(Screen.Settings.route) {
                        SettingsScreen(
                            vm = vm,
                            isDarkMode = isDarkMode,
                            onThemeChange = { isDarkMode = it },
                            passcodeEnabled = passcodeEnabled,
                            onPasscodeToggle = { passcodeEnabled = it },
                            currentPasscode = savedPasscode,
                            onPasscodeChange = { savedPasscode = it }
                        )
                    }
                    composable("add") { AddEntryScreen(vm) { navController.popBackStack() } }
                    // --- ADD THIS NEW BLOCK BELOW ---
                    composable(
                        route = "imagePreview/{imageUri}",
                        arguments = listOf(navArgument("imageUri") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val uri = backStackEntry.arguments?.getString("imageUri") ?: ""
                        FullScreenImageScreen(uri) { navController.popBackStack() }
                    }
                    composable("addEntry?entryId={entryId}") { backStackEntry ->
                        val entryId = backStackEntry.arguments?.getString("entryId")?.toIntOrNull()
                        AddEntryScreen(vm, entryId = entryId) { navController.popBackStack() }
                    }
                }
            }
        }
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TimelineScreen(vm: DiaryViewModel, navController: NavController) {
    var searchText by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }

    val categories = listOf("All", "Personal", "Work", "Idea", "Family", "Health")
    val entries by vm.allEntries.collectAsState(initial = emptyList())

    val filteredEntries = entries.filter { entry ->
        val matchesSearch = entry.title.contains(searchText, ignoreCase = true) ||
                entry.content.contains(searchText, ignoreCase = true)
        val matchesCategory = if (selectedFilter == "All") true else entry.category == selectedFilter
        matchesSearch && matchesCategory
    }

    Scaffold(
        topBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.background).padding(top = 16.dp)) {
                Text(
                    "Chronicle",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // Search Bar (Compact iOS Style)
            item {
                TextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = { Text("Search", color = Color.Gray) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = Color.Gray, modifier = Modifier.size(20.dp)) },
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp).fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.LightGray.copy(alpha = 0.2f),
                        unfocusedContainerColor = Color.LightGray.copy(alpha = 0.2f),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    )
                )
            }

            // Filter Chips
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    categories.forEach { cat ->
                        Surface(
                            onClick = { selectedFilter = cat },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selectedFilter == cat) MaterialTheme.colorScheme.primary else Color.LightGray.copy(alpha = 0.2f),
                            contentColor = if (selectedFilter == cat) Color.White else MaterialTheme.colorScheme.onSurface
                        ) {
                            Text(cat, Modifier.padding(horizontal = 14.dp, vertical = 6.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            // --- FIND THIS IN YOUR TimelineScreen ---
            items(
                items = filteredEntries,
                key = { it.id } // Adding a key is critical for list stability
            ) { entry ->
                // Remove the Box! Just wrap in a simple padding.
                Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                    DiaryCard(entry, vm, navController)
                }
            }
            // The List of Logs
//            items(filteredEntries) { entry ->
//                Box(Modifier.padding(horizontal = 24.dp)) {
//                    DiaryCard(entry, vm, navController)
//                }
//            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(vm: DiaryViewModel, navController: NavController) {
    val entries by vm.allEntries.collectAsState(initial = emptyList())
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DatePicker(state = datePickerState, showModeToggle = false, modifier = Modifier.scale(0.9f))
        val selectedMillis = datePickerState.selectedDateMillis ?: System.currentTimeMillis()
        val filtered = entries.filter { isSameDay(it.date, selectedMillis) }

        LazyColumn(Modifier.padding(horizontal = 20.dp)) {
            if (filtered.isEmpty()) {
                item { Text("Nothing logged for this day.", Modifier.fillMaxWidth().padding(top = 20.dp), textAlign = TextAlign.Center, color = Color.Gray) }
            }
            items(filtered) { entry ->
                // Pass navController here too!
                DiaryCard(entry, vm, navController)
            }
        }
    }
}
@Composable
fun StatsScreen(vm: DiaryViewModel) {
    val entries by vm.allEntries.collectAsState(initial = emptyList())
    val moodCounts = entries.groupingBy { it.mood }.eachCount()

    Column(Modifier.fillMaxSize().padding(24.dp).background(MaterialTheme.colorScheme.background)) {
        Text("Mood Insights", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(20.dp))

        if (entries.isEmpty()) {
            EmptyStateView("Not enough data to show trends.")
        } else {
            moodCounts.forEach { (mood, count) ->
                val progress = count.toFloat() / entries.size
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                    Text(mood, fontSize = 24.sp)
                    Spacer(Modifier.width(12.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.weight(1f).height(10.dp).clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("${(progress * 100).toInt()}%", modifier = Modifier.padding(start = 12.dp), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    vm: DiaryViewModel,
    isDarkMode: Boolean,
    onThemeChange: (Boolean) -> Unit,
    passcodeEnabled: Boolean,
    onPasscodeToggle: (Boolean) -> Unit,
    currentPasscode: String,
    onPasscodeChange: (String) -> Unit
) {
    val entries by vm.allEntries.collectAsState(initial = emptyList())
    val context = LocalContext.current
    var showPinDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(20.dp))

        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column {
                SettingsToggleItem(Icons.Rounded.Palette, "Dark Mode", "Night owl theme", isDarkMode) { onThemeChange(it) }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                SettingsToggleItem(Icons.Rounded.Lock, "Passcode Lock", "Secure your logs", passcodeEnabled) { onPasscodeToggle(it) }

                if (passcodeEnabled) {
                    SettingsClickableItem(Icons.Rounded.Key, "Change PIN", "Current: $currentPasscode") { showPinDialog = true }
                }

                HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                SettingsClickableItem(Icons.Rounded.CloudDownload, "Backup Data", "Export to CSV") {
                    shareBackup(context, exportToCsv(entries))
                }
            }
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set 4-Digit PIN") },
            text = {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 4) pinInput = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text("Enter PIN") }
                )
            },
            confirmButton = {
                Button(onClick = { if (pinInput.length == 4) { onPasscodeChange(pinInput); showPinDialog = false } }) { Text("Save") }
            }
        )
    }
}

// --- KEY COMPONENTS ---

@Composable
fun PasscodeScreen(correctPin: String, onUnlocked: () -> Unit) {
    var input by remember { mutableStateOf("") }
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Passcode Required", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(4) { index ->
                Box(Modifier.size(16.dp).clip(CircleShape).background(if (index < input.length) MaterialTheme.colorScheme.primary else Color.LightGray))
            }
        }
        val numbers = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")
        Column {
            numbers.chunked(3).forEach { row ->
                Row {
                    row.forEach { num ->
                        TextButton(
                            onClick = {
                                if (num == "⌫") { if (input.isNotEmpty()) input = input.dropLast(1) }
                                else if (num.isNotEmpty() && input.length < 4) { input += num }

                                if (input.length == 4) {
                                    if (input == correctPin) onUnlocked()
                                    else {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        input = ""
                                    }
                                }
                            },
                            modifier = Modifier.size(80.dp)
                        ) { Text(num, fontSize = 24.sp, color = MaterialTheme.colorScheme.onBackground) }
                    }
                }
            }
        }
    }
}
@Composable
fun DiaryCard(entry: DiaryEntry, vm: DiaryViewModel, navController: NavController) {
    var showDelete by remember { mutableStateOf(false) }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            confirmButton = { TextButton(onClick = { vm.deleteEntry(entry); showDelete = false }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel") } },
            title = { Text("Delete Entry?") }
        )
    }

    // FIX: Only ONE root Column per card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { navController.navigate("addEntry?entryId=${entry.id}") }
    ) {
        Row(
            modifier = Modifier.padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(entry.mood, fontSize = 24.sp)
            Spacer(Modifier.width(12.dp))

            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
//                    Text(entry.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    // 1. THE TITLE (The Fix is here)
                    Text(
                        text = entry.title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1, // Keep it to one line
                        overflow = TextOverflow.Ellipsis, // Add "..." if too long
                        modifier = Modifier.weight(1f, fill = false) // ALLOWS Badge to stay visible
                    )
                    if (!entry.location.isNullOrEmpty()) {
                        Text(" • ${entry.location}", fontSize = 11.sp, color = Color.Gray)
                    }
                    Spacer(Modifier.width(8.dp))
                    // Category Badge
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = entry.category,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(entry.content, color = Color.Gray, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            // Media Icons
            if (!entry.audioPath.isNullOrEmpty()) {
                Icon(Icons.Rounded.Mic, null, Modifier.size(16.dp), tint = Color.Gray)
                Spacer(Modifier.width(8.dp))
            }

            // Image Thumbnail (Small iOS style)
            if (!entry.imagePath.isNullOrEmpty()) {
                coil.compose.AsyncImage(
                    model = entry.imagePath,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(8.dp))
            }

            IconButton(onClick = { showDelete = true }) {
                Icon(Icons.Default.Delete, null, tint = Color.LightGray, modifier = Modifier.size(18.dp))
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.3f))
    }
}
//@Composable
//fun DiaryCard(entry: DiaryEntry, vm: DiaryViewModel, navController: NavController) {
//    var showDelete by remember { mutableStateOf(false) }
//
//    if (showDelete) {
//        AlertDialog(
//            onDismissRequest = { showDelete = false },
//            confirmButton = { TextButton(onClick = { vm.deleteEntry(entry); showDelete = false }) { Text("Delete") } },
//            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel") } },
//            title = { Text("Delete Entry?") }
//        )
//    }
//    Column(
//        modifier = Modifier
//            .fillMaxWidth()
//            .clickable {
//                // Navigate to AddEntryScreen but pass the ID to "Edit" mode
//                navController.navigate("addEntry?entryId=${entry.id}")
//            }
//            .padding(vertical = 12.dp)
//    ) {
//        Row(verticalAlignment = Alignment.CenterVertically) {
//            Text(entry.mood, fontSize = 22.sp)
//            Spacer(Modifier.width(12.dp))
//
//            Column(Modifier.weight(1f)) {
//                Row(verticalAlignment = Alignment.CenterVertically) {
//                    Text(entry.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
//                    if (!entry.location.isNullOrEmpty()) {
//                        Text(" • ${entry.location}", fontSize = 11.sp, color = Color.Gray)
//                    }
//                }
//
//                // Indicators for Media (Voice/Image)
//                Row(verticalAlignment = Alignment.CenterVertically) {
//                    if (!entry.audioPath.isNullOrEmpty()) {
//                        Icon(Icons.Rounded.Mic, null, Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
//                        Spacer(Modifier.width(4.dp))
//                    }
//                    if (!entry.imagePath.isNullOrEmpty()) {
//                        Icon(Icons.Rounded.Image, null, Modifier.size(12.dp), tint = MaterialTheme.colorScheme.secondary)
//                        Spacer(Modifier.width(4.dp))
//                    }
//                    Text(entry.content, color = Color.Gray, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
//                }
//            }
//
//            IconButton(onClick = { showDelete = true }) {
//                Icon(Icons.Default.Delete, null, tint = Color.LightGray.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
//            }
//        }
//        HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.3f), modifier = Modifier.padding(top = 8.dp))
//    }
//    Column {
//        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
//            Text(entry.mood, fontSize = 24.sp)
//            Spacer(Modifier.width(12.dp))
//
//            Column(Modifier.weight(1f)) {
//                Row(verticalAlignment = Alignment.CenterVertically) {
//                    Text(entry.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
//                    Spacer(Modifier.width(8.dp))
//                    // NEW: CATEGORY BADGE
//                    Surface(
//                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
//                        shape = RoundedCornerShape(4.dp)
//                    ) {
//                        Text(
//                            text = entry.category,
//                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
//                            fontSize = 10.sp,
//                            color = MaterialTheme.colorScheme.primary,
//                            fontWeight = FontWeight.Bold
//                        )
//                    }
//                }
//                Text(entry.content, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, maxLines = 1)
//            }
//
//            // Audio Playback
//            if (!entry.audioPath.isNullOrEmpty()) {
//                IconButton(onClick = {
//                    try {
//                        android.media.MediaPlayer().apply {
//                            setDataSource(entry.audioPath)
//                            prepare()
//                            start()
//                            setOnCompletionListener { release() }
//                        }
//                    } catch (e: Exception) { e.printStackTrace() }
//                }) {
//                    Icon(Icons.Rounded.PlayCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
//                }
//            }
//
//            // Image Thumbnail
//            if (!entry.imagePath.isNullOrEmpty()) {
//                coil.compose.AsyncImage(
//                    model = entry.imagePath,
//                    contentDescription = null,
//                    modifier = Modifier.size(60.dp).padding(start = 8.dp).clip(RoundedCornerShape(12.dp))
//                        .clickable {
//                            val encodedUri = java.net.URLEncoder.encode(entry.imagePath, "UTF-8")
//                            navController.navigate("imagePreview/$encodedUri")
//                        },
//                    contentScale = ContentScale.Crop
//                )
//            }
//
//            IconButton(onClick = { showDelete = true }) {
//                Icon(Icons.Default.Delete, null, tint = Color.LightGray, modifier = Modifier.size(18.dp))
//            }
//        }
//        HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.3f))
//    }
//}
// Helper object for Writing Prompts
object PromptProvider {
    private val prompts = listOf(
        "What made you smile today?",
        "What is one thing you learned in the last 24 hours?",
        "If today was a movie, what would the title be?",
        "What are you most grateful for right now?",
        "Describe a challenge you faced today.",
        "What was the best meal you had today?",
        "What is a goal you want to accomplish tomorrow?",
        "Who inspired you today and why?"
    )
    fun getRandomPrompt(): String = prompts.random()
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEntryScreen(vm: DiaryViewModel, entryId: Int? = null, onSave: () -> Unit) {
    // --- 1. STATE MANAGEMENT ---
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var selectedMood by remember { mutableStateOf("🙂") }
    var selectedCategory by remember { mutableStateOf("Personal") }
    var locationName by remember { mutableStateOf<String?>(null) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var audioPath by remember { mutableStateOf<String?>(null) }

    val moods = listOf("😊", "🙂", "😐", "😢", "🔥")
    val categories = listOf("Personal", "Work", "Idea", "Family", "Health")
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var isRecording by remember { mutableStateOf(false) }
    val recorder = remember { AndroidAudioRecorder(context) }

    // --- 2. DATA LOADING LOGIC (EDIT MODE) ---
    LaunchedEffect(entryId) {
        if (entryId != null) {
            vm.getEntryById(entryId)?.let { entry ->
                title = entry.title
                content = entry.content
                selectedMood = entry.mood
                selectedCategory = entry.category
                locationName = entry.location
                audioPath = entry.audioPath
                if (!entry.imagePath.isNullOrEmpty()) {
                    selectedImageUri = Uri.parse(entry.imagePath)
                }
            }
        }
    }

    // --- 3. LAUNCHERS ---
    val speechRecognizerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            val spokenText = data?.get(0) ?: ""
            content = if (content.isBlank()) spokenText else "$content\n$spokenText"
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.any { it }) {
            android.widget.Toast.makeText(context, "Granted! Tap again.", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            uri?.let {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                selectedImageUri = it
            }
        }
    )

    // --- 4. UI LAYOUT ---
    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
            .padding(24.dp).verticalScroll(rememberScrollState())
    ) {
        // Header
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (entryId == null) "New Memory" else "Edit Memory", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val newPrompt = PromptProvider.getRandomPrompt()
                    content = if (content.isBlank()) newPrompt else "$content\n\nPrompt: $newPrompt"
                },
                modifier = Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape)
            ) { Icon(Icons.Rounded.AutoAwesome, "Prompt", tint = MaterialTheme.colorScheme.primary) }
        }

        // Mood & Category
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            moods.forEach { mood ->
                FilterChip(selected = selectedMood == mood, onClick = { selectedMood = mood }, label = { Text(mood) }, shape = CircleShape)
            }
        }

        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { cat ->
                SuggestionChip(
                    onClick = { selectedCategory = cat },
                    label = { Text(cat, fontSize = 12.sp) },
                    border = if (selectedCategory == cat) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                    colors = SuggestionChipDefaults.suggestionChipColors(containerColor = if (selectedCategory == cat) MaterialTheme.colorScheme.primary.copy(0.1f) else Color.Transparent)
                )
            }
        }

        // Location
        AssistChip(
            onClick = {
                val hasPermission = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                if (!hasPermission) {
                    locationPermissionLauncher.launch(arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.ACCESS_FINE_LOCATION))
                } else {
                    try {
                        val locationManager = context.getSystemService(android.content.Context.LOCATION_SERVICE) as android.location.LocationManager
                        val loc = locationManager.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)
                        val geocoder = android.location.Geocoder(context, java.util.Locale.getDefault())
                        val addresses = loc?.let { geocoder.getFromLocation(it.latitude, it.longitude, 1) }
                        locationName = addresses?.firstOrNull()?.locality ?: "Unknown City"
                    } catch (e: Exception) { locationName = "Location Unavailable" }
                }
            },
            label = { Text(locationName ?: "Add Location") },
            leadingIcon = { Icon(Icons.Rounded.LocationOn, null, modifier = Modifier.size(18.dp)) },
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))

        Spacer(Modifier.height(16.dp))

        // Media Row
        Row(Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.AddAPhoto, null)
                Spacer(Modifier.width(4.dp)); Text("Photo")
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    audioPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                    if (!isRecording) {
                        val file = java.io.File(context.cacheDir, "record_${System.currentTimeMillis()}.mp3")
                        recorder.start(file)
                        audioPath = file.absolutePath
                        isRecording = true
                        val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        }
                        speechRecognizerLauncher.launch(intent)
                    } else {
                        recorder.stop()
                        isRecording = false
                    }
                },
                shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = if (isRecording) Color.Red else MaterialTheme.colorScheme.secondary)
            ) {
                Icon(if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic, null)
                Spacer(Modifier.width(4.dp)); Text(if (isRecording) "Stop" else "Voice")
            }
        }

        // Previews
        if (selectedImageUri != null || audioPath != null) {
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                selectedImageUri?.let { uri ->
                    Box(contentAlignment = Alignment.TopEnd) {
                        coil.compose.AsyncImage(model = uri, contentDescription = null, modifier = Modifier.size(60.dp).clip(RoundedCornerShape(8.dp)).background(Color.LightGray), contentScale = ContentScale.Crop)
                        IconButton(onClick = { selectedImageUri = null }, modifier = Modifier.size(20.dp).offset(4.dp, (-4).dp)) { Icon(Icons.Default.Cancel, null, tint = Color.Red, modifier = Modifier.size(16.dp)) }
                    }
                }
                if (audioPath != null) {
                    Spacer(Modifier.width(12.dp))
                    AssistChip(onClick = { audioPath = null }, label = { Text("Audio Attached") }, leadingIcon = { Icon(Icons.Rounded.Audiotrack, null, Modifier.size(18.dp)) })
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Thoughts...") }, modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp), shape = RoundedCornerShape(12.dp))

        // --- 5. DYNAMIC SAVE/UPDATE BUTTON ---
        Button(
            onClick = {
                if (title.isNotBlank()) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (entryId != null) {
                        // UPDATE EXISTING
                        val updatedEntry = DiaryEntry(
                            id = entryId, // Pass the existing ID to replace it
                            title = title,
                            content = content,
                            category = selectedCategory,
                            mood = selectedMood,
                            date = System.currentTimeMillis(),
                            imagePath = selectedImageUri?.toString(),
                            audioPath = audioPath,
                            location = locationName
                        )
                        vm.updateEntry(updatedEntry)
                    } else {
                        // CREATE NEW
                        vm.addEntry(title, content, selectedCategory, selectedMood, selectedImageUri?.toString(), audioPath, locationName)
                    }
                    onSave()
                }
            },
            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp).height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(if (entryId == null) "Save to Chronicle" else "Update Memory", fontWeight = FontWeight.Bold)
        }
    }
}
//fun AddEntryScreen(vm: DiaryViewModel, entryId: Int? = null, onSave: () -> Unit) {
//    val existingEntry = remember(entryId) {
//        if (entryId != null) vm.getEntryById(entryId) else null
//    }
//    // --- 1. STATE MANAGEMENT ---
//    var title by remember { mutableStateOf("") }
//    var content by remember { mutableStateOf("") }
//    var selectedMood by remember { mutableStateOf("🙂") }
//    var selectedCategory by remember { mutableStateOf("Personal") }
//    var locationName by remember { mutableStateOf<String?>(null) }
//
//    val moods = listOf("😊", "🙂", "😐", "😢", "🔥")
//    val categories = listOf("Personal", "Work", "Idea", "Family", "Health")
//
//    val haptic = LocalHapticFeedback.current
//    val context = LocalContext.current
//
//    // Media States
//    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
//    var audioFile by remember { mutableStateOf<java.io.File?>(null) }
//    var isRecording by remember { mutableStateOf(false) }
//
//    val recorder = remember { AndroidAudioRecorder(context) }
//
//    // --- 2. PERMISSION & ACTIVITY LAUNCHERS ---
//
//    // Speech to Text Launcher
//    val speechRecognizerLauncher = rememberLauncherForActivityResult(
//        ActivityResultContracts.StartActivityForResult()
//    ) { result ->
//        if (result.resultCode == Activity.RESULT_OK) {
//            val data = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
//            val spokenText = data?.get(0) ?: ""
//            content = if (content.isBlank()) spokenText else "$content\n$spokenText"
//        }
//    }
//
//    // Audio Recording Permission Launcher (Fixed typo here)
//    val audioPermissionLauncher = rememberLauncherForActivityResult(
//        ActivityResultContracts.RequestPermission()
//    ) { isGranted ->
//        if (!isGranted) {
//            android.widget.Toast.makeText(context, "Microphone permission required", android.widget.Toast.LENGTH_SHORT).show()
//        }
//    }
//
//    // Location Permission Launcher (Multiple)
//    val locationPermissionLauncher = rememberLauncherForActivityResult(
//        contract = ActivityResultContracts.RequestMultiplePermissions()
//    ) { permissions ->
//        val granted = permissions.values.any { it }
//        if (granted) {
//            android.widget.Toast.makeText(context, "Location Granted! Tap again to fetch.", android.widget.Toast.LENGTH_SHORT).show()
//        }
//    }
//
//    // Photo Picker Launcher
//    val photoPickerLauncher = rememberLauncherForActivityResult(
//        contract = ActivityResultContracts.PickVisualMedia(),
//        onResult = { uri ->
//            uri?.let {
//                try {
//                    context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
//                    selectedImageUri = it
//                } catch (e: Exception) { e.printStackTrace() }
//            }
//        }
//    )
//
//    // --- 3. UI LAYOUT ---
//    Column(
//        modifier = Modifier
//            .fillMaxSize()
//            .background(MaterialTheme.colorScheme.surface)
//            .padding(24.dp)
//            .verticalScroll(rememberScrollState())
//    ) {
//        // Header & Writing Prompt
//        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
//            Text("New Memory", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
//            IconButton(
//                onClick = {
//                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
//                    val newPrompt = PromptProvider.getRandomPrompt()
//                    content = if (content.isBlank()) newPrompt else "$content\n\nPrompt: $newPrompt"
//                },
//                modifier = Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape)
//            ) { Icon(Icons.Rounded.AutoAwesome, "Prompt", tint = MaterialTheme.colorScheme.primary) }
//        }
//
//        // Mood Selection
//        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
//            moods.forEach { mood ->
//                FilterChip(selected = selectedMood == mood, onClick = { selectedMood = mood }, label = { Text(mood) }, shape = CircleShape)
//            }
//        }
//
//        // Category Selection
//        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
//            categories.forEach { cat ->
//                SuggestionChip(
//                    onClick = { selectedCategory = cat },
//                    label = { Text(cat, fontSize = 12.sp) },
//                    border = if (selectedCategory == cat) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
//                    colors = SuggestionChipDefaults.suggestionChipColors(
//                        containerColor = if (selectedCategory == cat) MaterialTheme.colorScheme.primary.copy(0.1f) else Color.Transparent
//                    )
//                )
//            }
//        }
//
//        // Location Chip
//        AssistChip(
//            onClick = {
//                val hasPermission = androidx.core.content.ContextCompat.checkSelfPermission(
//                    context, android.Manifest.permission.ACCESS_COARSE_LOCATION
//                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
//
//                if (!hasPermission) {
//                    locationPermissionLauncher.launch(
//                        arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.ACCESS_FINE_LOCATION)
//                    )
//                } else {
//                    try {
//                        val locationManager = context.getSystemService(android.content.Context.LOCATION_SERVICE) as android.location.LocationManager
//                        val loc = locationManager.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)
//                        if (loc != null) {
//                            val geocoder = android.location.Geocoder(context, java.util.Locale.getDefault())
//                            val addresses = geocoder.getFromLocation(loc.latitude, loc.longitude, 1)
//                            locationName = addresses?.firstOrNull()?.locality ?: "Unknown City"
//                        } else {
//                            locationName = "Searching for GPS..."
//                        }
//                    } catch (e: Exception) {
//                        locationName = "Location Unavailable"
//                    }
//                }
//            },
//            label = { Text(locationName ?: "Add Location") },
//            leadingIcon = { Icon(Icons.Rounded.LocationOn, null, modifier = Modifier.size(18.dp)) },
//            shape = RoundedCornerShape(12.dp)
//        )
//
//        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
//
//        Spacer(Modifier.height(16.dp))
//
//        // Photo & Voice Buttons
//        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
//            OutlinedButton(
//                onClick = { photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
//                shape = RoundedCornerShape(12.dp),
//                modifier = Modifier.weight(1f)
//            ) {
//                Icon(Icons.Rounded.AddAPhoto, null)
//                Spacer(Modifier.width(4.dp))
//                Text("Photo")
//            }
//
//            Spacer(Modifier.width(8.dp))
//
//            Button(
//                onClick = {
//                    audioPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
//                    if (!isRecording) {
//                        val file = java.io.File(context.cacheDir, "record_${System.currentTimeMillis()}.mp3")
//                        recorder.start(file)
//                        audioFile = file
//                        isRecording = true
//
//                        val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
//                            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
//                            putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Speaking...")
//                        }
//                        speechRecognizerLauncher.launch(intent)
//                    } else {
//                        recorder.stop()
//                        isRecording = false
//                    }
//                },
//                shape = RoundedCornerShape(12.dp),
//                modifier = Modifier.weight(1f),
//                colors = ButtonDefaults.buttonColors(containerColor = if (isRecording) Color.Red else MaterialTheme.colorScheme.secondary)
//            ) {
//                Icon(if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic, null)
//                Spacer(Modifier.width(4.dp))
//                Text(if (isRecording) "Stop" else "Voice")
//            }
//        }
//
//        // Media Previews
//        if (selectedImageUri != null || audioFile != null) {
//            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
//                selectedImageUri?.let { uri ->
//                    Box(contentAlignment = Alignment.TopEnd) {
//                        coil.compose.AsyncImage(model = uri, contentDescription = null, modifier = Modifier.size(60.dp).clip(RoundedCornerShape(8.dp)).background(Color.LightGray), contentScale = ContentScale.Crop)
//                        IconButton(onClick = { selectedImageUri = null }, modifier = Modifier.size(20.dp).offset(4.dp, (-4).dp)) {
//                            Icon(Icons.Default.Cancel, null, tint = Color.Red, modifier = Modifier.size(16.dp))
//                        }
//                    }
//                }
//                if (audioFile != null) {
//                    Spacer(Modifier.width(12.dp))
//                    AssistChip(onClick = { audioFile = null }, label = { Text("Audio Attached") }, leadingIcon = { Icon(Icons.Rounded.Audiotrack, null, Modifier.size(18.dp)) })
//                }
//            }
//        }
//
//        Spacer(Modifier.height(16.dp))
//
//        OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Thoughts...") }, modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp), shape = RoundedCornerShape(12.dp))
//
//        // Final Save Button
//        Button(
//            onClick = {
//                if (title.isNotBlank()) {
//                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
//                    // Ensure your ViewModel.addEntry matches these 7 parameters!
//                    vm.addEntry(
//                        title = title,
//                        content = content,
//                        category = selectedCategory,
//                        mood = selectedMood,
//                        imageUri = selectedImageUri?.toString(),
//                        audioUri = audioFile?.absolutePath,
//                        location = locationName
//                    )
//                    onSave()
//                }
//            },
//            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp).height(56.dp),
//            shape = RoundedCornerShape(16.dp)
//        ) { Text("Save to Chronicle", fontWeight = FontWeight.Bold) }
//    }
//}
// --- HELPERS ---

@Composable
fun SettingsToggleItem(icon: ImageVector, title: String, sub: String, state: Boolean, onToggle: (Boolean) -> Unit) {
    Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = state, onCheckedChange = onToggle)
    }
}

@Composable
fun SettingsClickableItem(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent) {
        Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = Color.LightGray)
        }
    }
}

@Composable
fun EmptyStateView(msg: String) {
    Box(Modifier.fillMaxSize().padding(40.dp), contentAlignment = Alignment.Center) {
        Text(msg, textAlign = TextAlign.Center, color = Color.Gray, style = MaterialTheme.typography.bodyMedium)
    }
}

fun lerp(start: Float, stop: Float, fraction: Float): Float = (1 - fraction) * start + fraction * stop
fun isSameDay(t1: Long, t2: Long): Boolean {
    val f = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
    return f.format(Date(t1)) == f.format(Date(t2))
}
fun exportToCsv(entries: List<DiaryEntry>): String {
    val builder = StringBuilder("Date,Mood,Title,Content\n")
    entries.forEach {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(it.date))
        val cleanContent = it.content.replace(",", ";").replace("\n", " ")
        builder.append("$date,${it.mood},${it.title},$cleanContent\n")
    }
    return builder.toString()
}
fun shareBackup(context: android.content.Context, data: String) {
    val sendIntent = android.content.Intent().apply {
        action = android.content.Intent.ACTION_SEND
        putExtra(android.content.Intent.EXTRA_TEXT, data)
        type = "text/plain"
    }
    context.startActivity(android.content.Intent.createChooser(sendIntent, "Export Diary"))
}
@Composable
fun FullScreenImageScreen(imageUri: String, onBack: () -> Unit) {
    // Decode the URI back to its original form
    val decodedUri = java.net.URLDecoder.decode(imageUri, "UTF-8")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        coil.compose.AsyncImage(
            model = decodedUri,
            contentDescription = "Full Screen Preview",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit
        )

        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 40.dp, start = 20.dp)
                .background(Color.Black.copy(alpha = 0.5f), CircleShape)
        ) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
        }
    }
}