package com.example.nimmaguru

import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.*
import coil.compose.AsyncImage
import com.google.ai.client.generativeai.GenerativeModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.launch
import java.time.LocalDate
import android.widget.Toast

val BrownPrimary = Color(0xFF6D4C41)
val BrownSecondary = Color(0xFFA1887F)
val CreamBackground = Color(0xFFF5ECE6)
val StarColor = Color(0xFFFFA000)

data class Guru(
    val name: String = "",
    val skill: String = "",
    val time: String = "",
    val location: String = "",
    val village: String = "",
    val language: String = "",
    val sessionTitle: String = "",
    val sessionDate: String = "",
    val sessionTime: String = "",
    val sessionVenue: String = "",
    val phone: String = "",
    val profileImageUrl: String = "",
    val rating: Double = 0.0,
    val ratingCount: Int = 0,
    val documentId: String = "",
    val thanksCount: Int = 0
)

fun t(en: String, kn: String, isKannada: Boolean): String {
    return if (isKannada) kn else en
}

fun parseDate(date: String): LocalDate? {
    return try {
        LocalDate.parse(date)
    } catch (e: Exception) {
        null
    }
}

fun getGeminiApiKey(context: Context): String {
    return try {
        val appInfo = context.packageManager.getApplicationInfo(
            context.packageName,
            PackageManager.GET_META_DATA
        )
        appInfo.metaData?.getString("com.google.ai.api_key") ?: ""
    } catch (e: Exception) {
        ""
    }
}

fun localSkillFallback(input: String): String {
    val text = input.lowercase()

    return when {
        text.contains("math") || text.contains("algebra") || text.contains("ಗಣಿತ") -> "Maths"
        text.contains("science") || text.contains("experiment") || text.contains("ವಿಜ್ಞಾನ") -> "Science"
        text.contains("english") || text.contains("grammar") -> "English"
        text.contains("computer") || text.contains("coding") || text.contains("programming") -> "Computer"
        text.contains("kannada") || text.contains("ಕನ್ನಡ") -> "Kannada"
        else -> input
    }
}

suspend fun getRecommendedSkill(context: Context, userInput: String): String {
    return try {
        val apiKey = getGeminiApiKey(context)

        if (apiKey.isBlank()) {
            return localSkillFallback(userInput)
        }

        val model = GenerativeModel(
            modelName = "gemini-1.5-flash",
            apiKey = apiKey
        )

        val prompt = """
            Extract only one learning skill/subject from this student request.
            Return only one word or short subject name.

            Examples:
            I need help in algebra -> Maths
            I want to learn experiments -> Science
            I need grammar help -> English
            I want coding class -> Computer

            Student request: $userInput
            Skill:
        """.trimIndent()

        val response = model.generateContent(prompt)
        response.text?.trim()?.replace("\n", "") ?: localSkillFallback(userInput)

    } catch (e: Exception) {
        localSkillFallback(userInput)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = BrownPrimary,
                    secondary = BrownSecondary,
                    background = CreamBackground,
                    surface = Color.White
                )
            ) {
                NimmaGuruApp()
            }
        }
    }
}

@Composable
fun NimmaGuruApp() {
    val navController = rememberNavController()
    var isKannada by remember { mutableStateOf(false) }

    NavHost(navController = navController, startDestination = "welcome") {
        composable("welcome") {
            WelcomeScreen(navController, isKannada) { isKannada = it }
        }

        composable("login") {
            LoginScreen(navController, isKannada) { isKannada = it }
        }

        composable("register") {
            RegisterScreen(navController, isKannada)
        }

        composable("student_home") {
            StudentHomeScreen(navController, isKannada) { isKannada = it }
        }

        composable("guru_home") {
            GuruFormScreen(navController, isKannada)
        }

        composable("list") {
            GuruListScreen(navController, isKannada)
        }

        composable("calendar") {
            CalendarScreen(navController, isKannada)
        }

        composable("fame") {
            WallOfFameScreen(navController, isKannada)
        }

        composable("thanks/{docId}") { backStackEntry ->
            val docId = backStackEntry.arguments?.getString("docId") ?: ""
            ThankYouNotesScreen(navController, docId, isKannada)
        }
        composable("guru_dashboard") {
            GuruDashboardScreen(navController, isKannada)
        }
    }
}

@Composable
fun LanguageToggle(
    isKannada: Boolean,
    onLanguageChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (isKannada) "ಭಾಷೆ: ಕನ್ನಡ" else "Language: English")
        Switch(
            checked = isKannada,
            onCheckedChange = onLanguageChange
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WelcomeScreen(
    navController: NavHostController,
    isKannada: Boolean,
    onLanguageChange: (Boolean) -> Unit
) {
    Scaffold(
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = { Text(t("Nimma Guru", "ನಿಮ್ಮ ಗುರು", isKannada)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BrownPrimary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            LanguageToggle(isKannada, onLanguageChange)

            Spacer(Modifier.height(40.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.95f)),
                elevation = CardDefaults.cardElevation(8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "🙏",
                        style = MaterialTheme.typography.displayMedium
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = t(
                            "Welcome to Nimma Guru",
                            "ನಿಮ್ಮ ಗುರುಕ್ಕೆ ಸ್ವಾಗತ",
                            isKannada
                        ),
                        style = MaterialTheme.typography.headlineMedium
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = t(
                            "Connect with local gurus and learn skills near you.",
                            "ನಿಮ್ಮ ಹತ್ತಿರದ ಸ್ಥಳೀಯ ಗುರುಗಳನ್ನು ಸಂಪರ್ಕಿಸಿ ಕಲಿಯಿರಿ.",
                            isKannada
                        ),
                        style = MaterialTheme.typography.bodyLarge
                    )

                    Spacer(Modifier.height(28.dp))

                    Button(
                        onClick = { navController.navigate("login") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = BrownPrimary)
                    ) {
                        Text(t("Get Started", "ಪ್ರಾರಂಭಿಸಿ", isKannada))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    navController: NavHostController,
    isKannada: Boolean,
    onLanguageChange: (Boolean) -> Unit
) {
    val auth = FirebaseAuth.getInstance()

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf("Student") }

    Scaffold(
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = { Text(t("Login", "ಲಾಗಿನ್", isKannada)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BrownPrimary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            LanguageToggle(isKannada, onLanguageChange)

            Spacer(Modifier.height(24.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(t("Email", "ಇಮೇಲ್", isKannada)) },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(t("Password", "ಪಾಸ್‌ವರ್ಡ್", isKannada)) },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            Text(t("Select Role", "ಪಾತ್ರ ಆಯ್ಕೆಮಾಡಿ", isKannada))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { selectedRole = "Student" }
                ) {
                    RadioButton(
                        selected = selectedRole == "Student",
                        onClick = { selectedRole = "Student" }
                    )
                    Text(t("Student", "ವಿದ್ಯಾರ್ಥಿ", isKannada))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { selectedRole = "Guru" }
                ) {
                    RadioButton(
                        selected = selectedRole == "Guru",
                        onClick = { selectedRole = "Guru" }
                    )
                    Text(t("Guru", "ಗುರು", isKannada))
                }
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    auth.signInWithEmailAndPassword(email, password)
                        .addOnSuccessListener {
                            if (selectedRole == "Student") {
                                navController.navigate("student_home") {
                                    popUpTo("login") { inclusive = true }
                                }
                            } else {
                                navController.navigate("guru_dashboard") {
                                    popUpTo("login") { inclusive = true }
                                }
                            }
                        }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = BrownPrimary)
            ) {
                Text(t("Login", "ಲಾಗಿನ್", isKannada))
            }

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = { navController.navigate("register") },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = BrownSecondary)
            ) {
                Text(t("Register", "ನೋಂದಣಿ", isKannada))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(navController: NavHostController, isKannada: Boolean) {
    val auth = FirebaseAuth.getInstance()
    val context = LocalContext.current


    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Scaffold(
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = { Text(t("Register", "ನೋಂದಣಿ", isKannada)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BrownPrimary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(t("Email", "ಇಮೇಲ್", isKannada)) },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(t("Password", "ಪಾಸ್‌ವರ್ಡ್", isKannada)) },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    auth.createUserWithEmailAndPassword(email, password)
                        .addOnSuccessListener {

                            Toast.makeText(
                                context,
                                "Registration Success",
                                Toast.LENGTH_LONG
                            ).show()

                            navController.navigate("login")
                        }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = BrownPrimary)
            ) {
                Text(t("Register", "ನೋಂದಣಿ", isKannada))
            }
        }
    }
}

@Composable
fun StudentHomeScreen(
    navController: NavHostController,
    isKannada: Boolean,
    onLanguageChange: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .padding(20.dp),
        verticalArrangement = Arrangement.Center
    ) {

        LanguageToggle(isKannada, onLanguageChange)

        Spacer(Modifier.height(30.dp))

        Text(
            text = t("Student Dashboard", "ವಿದ್ಯಾರ್ಥಿ ಡ್ಯಾಶ್‌ಬೋರ್ಡ್", isKannada),
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = t(
                "Choose what you want to do today.",
                "ಇಂದು ನೀವು ಏನು ಮಾಡಲು ಬಯಸುತ್ತೀರಿ ಆಯ್ಕೆಮಾಡಿ.",
                isKannada
            ),
            style = MaterialTheme.typography.bodyLarge
        )

        Spacer(Modifier.height(24.dp))

        HomeCard(
            title = t("Find a Guru", "ಗುರು ಹುಡುಕಿ", isKannada),
            subtitle = t("Search by subject or skill", "ವಿಷಯ ಅಥವಾ ಕೌಶಲ್ಯದಿಂದ ಹುಡುಕಿ", isKannada),
            emoji = "👨‍🏫",
            onClick = { navController.navigate("list") }
        )

        Spacer(Modifier.height(14.dp))

        HomeCard(
            title = t("Class Calendar", "ತರಗತಿ ವೇಳಾಪಟ್ಟಿ", isKannada),
            subtitle = t("View upcoming classes", "ಮುಂಬರುವ ತರಗತಿಗಳನ್ನು ನೋಡಿ", isKannada),
            emoji = "📅",
            onClick = { navController.navigate("calendar") }
        )

        Spacer(Modifier.height(14.dp))

        HomeCard(
            title = t("Wall of Fame", "ಪ್ರಶಸ್ತಿ ಫಲಕ", isKannada),
            subtitle = t("Top appreciated gurus", "ಅತ್ಯುತ್ತಮ ಗುರುಗಳು", isKannada),
            emoji = "🏆",
            onClick = { navController.navigate("fame") }
        )
    }
}

@Composable
fun HomeCard(
    title: String,
    subtitle: String,
    emoji: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.95f)),
        elevation = CardDefaults.cardElevation(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = emoji,
                style = MaterialTheme.typography.headlineLarge
            )

            Spacer(Modifier.width(16.dp))

            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuruFormScreen(navController: NavHostController, isKannada: Boolean) {
    val db = FirebaseFirestore.getInstance()

    var name by remember { mutableStateOf("") }
    var skill by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var village by remember { mutableStateOf("") }
    var language by remember { mutableStateOf("") }
    var sessionTitle by remember { mutableStateOf("") }
    var sessionDate by remember { mutableStateOf("") }
    var sessionTime by remember { mutableStateOf("") }
    var sessionVenue by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }

    Scaffold(
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = { Text(t("Guru Profile", "ಗುರು ಪ್ರೊಫೈಲ್", isKannada)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BrownPrimary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            OutlinedTextField(name, { name = it }, label = { Text(t("Name", "ಹೆಸರು", isKannada)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(skill, { skill = it }, label = { Text(t("Skill", "ಕೌಶಲ್ಯ", isKannada)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(time, { time = it }, label = { Text(t("Free Time", "ಖಾಲಿ ಸಮಯ", isKannada)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(location, { location = it }, label = { Text(t("Location", "ಸ್ಥಳ", isKannada)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(village, { village = it }, label = { Text(t("Village", "ಗ್ರಾಮ", isKannada)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(language, { language = it }, label = { Text(t("Language", "ಭಾಷೆ", isKannada)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(sessionTitle, { sessionTitle = it }, label = { Text(t("Session Title", "ತರಗತಿ ಶೀರ್ಷಿಕೆ", isKannada)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(sessionDate, { sessionDate = it }, label = { Text(t("Date (yyyy-mm-dd)", "ದಿನಾಂಕ (yyyy-mm-dd)", isKannada)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(sessionTime, { sessionTime = it }, label = { Text(t("Session Time", "ತರಗತಿ ಸಮಯ", isKannada)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(sessionVenue, { sessionVenue = it }, label = { Text(t("Venue", "ಸ್ಥಳ", isKannada)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(phone, { phone = it }, label = { Text(t("Phone", "ದೂರವಾಣಿ", isKannada)) }, modifier = Modifier.fillMaxWidth())

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    val data = hashMapOf(
                        "name" to name,
                        "skill" to skill,
                        "time" to time,
                        "location" to location,
                        "village" to village,
                        "language" to language,
                        "sessionTitle" to sessionTitle,
                        "sessionDate" to sessionDate,
                        "sessionTime" to sessionTime,
                        "sessionVenue" to sessionVenue,
                        "phone" to phone,
                        "profileImageUrl" to "",
                        "rating" to 0.0,
                        "ratingCount" to 0,
                        "thanksCount" to 0
                    )

                    db.collection("gurus").add(data)
                    navController.navigate("student_home")
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = BrownPrimary)
            ) {
                Text(t("Save Guru Profile", "ಗುರು ಪ್ರೊಫೈಲ್ ಉಳಿಸಿ", isKannada))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuruListScreen(navController: NavHostController, isKannada: Boolean) {
    var searchText by remember { mutableStateOf("") }
    var aiSkill by remember { mutableStateOf("") }
    var aiMessage by remember { mutableStateOf("") }
    var isLoadingAi by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val db = FirebaseFirestore.getInstance()
    val guruList = remember { mutableStateListOf<Guru>() }

    LaunchedEffect(Unit) {
        db.collection("gurus").get().addOnSuccessListener { result ->
            guruList.clear()

            for (doc in result) {
                guruList.add(
                    Guru(
                        name = doc.getString("name") ?: "",
                        skill = doc.getString("skill") ?: "",
                        time = doc.getString("time") ?: "",
                        location = doc.getString("location") ?: "",
                        village = doc.getString("village") ?: "",
                        language = doc.getString("language") ?: "",
                        sessionTitle = doc.getString("sessionTitle") ?: "",
                        sessionDate = doc.getString("sessionDate") ?: "",
                        sessionTime = doc.getString("sessionTime") ?: "",
                        sessionVenue = doc.getString("sessionVenue") ?: "",
                        phone = doc.getString("phone") ?: "",
                        profileImageUrl = doc.getString("profileImageUrl") ?: "",
                        rating = (doc.get("rating") as? Number)?.toDouble() ?: 0.0,
                        ratingCount = (doc.get("ratingCount") as? Number)?.toInt() ?: 0,
                        documentId = doc.id,
                        thanksCount = (doc.get("thanksCount") as? Number)?.toInt() ?: 0
                    )
                )
            }
        }
    }

    Scaffold(
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = { Text(t("Find Gurus", "ಗುರುಗಳನ್ನು ಹುಡುಕಿ", isKannada)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BrownPrimary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
        ) {

            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.95f)),
                elevation = CardDefaults.cardElevation(6.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = t("AI Skill Recommendation", "AI ಕೌಶಲ್ಯ ಸಲಹೆ", isKannada),
                        style = MaterialTheme.typography.titleLarge
                    )

                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = searchText,
                        onValueChange = {
                            searchText = it
                            aiSkill = ""
                            aiMessage = ""
                        },
                        label = {
                            Text(
                                t(
                                    "Example: I need help in algebra",
                                    "ಉದಾಹರಣೆ: ನನಗೆ ಗಣಿತ ಸಹಾಯ ಬೇಕು",
                                    isKannada
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))

                    Button(
                        onClick = {
                            if (searchText.isBlank()) {
                                aiMessage = t(
                                    "Please enter your learning need",
                                    "ದಯವಿಟ್ಟು ನಿಮ್ಮ ಕಲಿಕೆಯ ಅವಶ್ಯಕತೆ ನಮೂದಿಸಿ",
                                    isKannada
                                )
                            } else {
                                scope.launch {
                                    isLoadingAi = true
                                    aiMessage = ""
                                    aiSkill = getRecommendedSkill(context, searchText)
                                    isLoadingAi = false
                                    aiMessage =
                                        t("AI Suggested Skill", "AI ಸೂಚಿಸಿದ ಕೌಶಲ್ಯ", isKannada) + ": $aiSkill"
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = BrownPrimary)
                    ) {
                        Text(
                            if (isLoadingAi)
                                t("AI Checking...", "AI ಪರಿಶೀಲಿಸುತ್ತಿದೆ...", isKannada)
                            else
                                t("Recommend Skill", "ಕೌಶಲ್ಯ ಸಲಹೆ", isKannada)
                        )
                    }

                    if (aiMessage.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(aiMessage, color = BrownPrimary)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            val finalSearch = if (aiSkill.isNotBlank()) aiSkill else searchText

            val filtered = guruList.filter { guru ->
                guru.skill.contains(finalSearch, ignoreCase = true) ||
                        guru.sessionTitle.contains(finalSearch, ignoreCase = true)
            }

            LazyColumn {
                items(filtered) { guru ->
                    var selectedRating by remember(guru.documentId) { mutableStateOf(0) }
                    var ratingMessage by remember(guru.documentId) { mutableStateOf("") }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.95f)),
                        elevation = CardDefaults.cardElevation(6.dp)
                    ) {
                        Column(Modifier.padding(16.dp)) {

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (guru.profileImageUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = guru.profileImageUrl,
                                        contentDescription = guru.name,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(BrownPrimary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = guru.name.take(1).uppercase(),
                                            color = Color.White,
                                            style = MaterialTheme.typography.headlineMedium
                                        )
                                    }
                                }

                                Spacer(Modifier.width(14.dp))

                                Column {
                                    Text(
                                        text = guru.name,
                                        style = MaterialTheme.typography.titleLarge
                                    )

                                    Text(
                                        text = "⭐ ${String.format("%.1f", guru.rating)} (${guru.ratingCount})",
                                        color = StarColor,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }

                            Spacer(Modifier.height(6.dp))

                            Text("📘 ${t("Skill", "ಕೌಶಲ್ಯ", isKannada)}: ${guru.skill}")
                            Text("🕒 ${t("Free Time", "ಖಾಲಿ ಸಮಯ", isKannada)}: ${guru.time}")
                            Text("📍 ${t("Location", "ಸ್ಥಳ", isKannada)}: ${guru.location}")
                            Text("🏘️ ${t("Village", "ಗ್ರಾಮ", isKannada)}: ${guru.village}")
                            Text("🌐 ${t("Language", "ಭಾಷೆ", isKannada)}: ${guru.language}")

                            Spacer(Modifier.height(8.dp))

                            Text("🎓 ${t("Class", "ತರಗತಿ", isKannada)}: ${guru.sessionTitle}")
                            Text("📅 ${t("Date", "ದಿನಾಂಕ", isKannada)}: ${guru.sessionDate}")
                            Text("⏰ ${t("Session Time", "ತರಗತಿ ಸಮಯ", isKannada)}: ${guru.sessionTime}")
                            Text("🏫 ${t("Venue", "ಸ್ಥಳ", isKannada)}: ${guru.sessionVenue}")
                            Text("📞 ${t("Phone", "ದೂರವಾಣಿ", isKannada)}: ${guru.phone}")
                            Text("🤎 ${t("Thanks", "ಧನ್ಯವಾದಗಳು", isKannada)}: ${guru.thanksCount}")

                            Spacer(Modifier.height(10.dp))

                            Button(
                                onClick = {
                                    navController.navigate("thanks/${guru.documentId}")
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BrownPrimary)
                            ) {
                                Text(t("Say Thanks", "ಧನ್ಯವಾದ ಹೇಳಿ", isKannada))
                            }

                            Spacer(Modifier.height(12.dp))

                            Text(t("Rate this Guru", "ಈ ಗುರುಗೆ ರೇಟಿಂಗ್ ನೀಡಿ", isKannada))

                            Row {
                                for (i in 1..5) {
                                    Text(
                                        text = if (i <= selectedRating) "⭐" else "☆",
                                        modifier = Modifier
                                            .clickable { selectedRating = i }
                                            .padding(4.dp),
                                        fontSize = 26.sp
                                    )
                                }
                            }

                            Spacer(Modifier.height(6.dp))

                            Button(
                                onClick = {
                                    if (selectedRating > 0) {
                                        val ref = FirebaseFirestore.getInstance()
                                            .collection("gurus")
                                            .document(guru.documentId)

                                        ref.get().addOnSuccessListener { doc ->
                                            val currentRating =
                                                (doc.get("rating") as? Number)?.toDouble() ?: 0.0

                                            val currentCount =
                                                (doc.get("ratingCount") as? Number)?.toInt() ?: 0

                                            val newCount = currentCount + 1
                                            val newRating =
                                                ((currentRating * currentCount) + selectedRating) / newCount

                                            ref.update(
                                                mapOf(
                                                    "rating" to newRating,
                                                    "ratingCount" to newCount
                                                )
                                            ).addOnSuccessListener {
                                                ratingMessage = t(
                                                    "Rating submitted successfully",
                                                    "ರೇಟಿಂಗ್ ಯಶಸ್ವಿಯಾಗಿ ಸಲ್ಲಿಸಲಾಗಿದೆ",
                                                    isKannada
                                                )
                                                selectedRating = 0
                                            }
                                        }
                                    } else {
                                        ratingMessage = t(
                                            "Please select rating",
                                            "ದಯವಿಟ್ಟು ರೇಟಿಂಗ್ ಆಯ್ಕೆಮಾಡಿ",
                                            isKannada
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StarColor)
                            ) {
                                Text(t("Submit Rating", "ರೇಟಿಂಗ್ ಸಲ್ಲಿಸಿ", isKannada))
                            }

                            if (ratingMessage.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = ratingMessage,
                                    color = BrownPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(navController: NavHostController, isKannada: Boolean) {
    val db = FirebaseFirestore.getInstance()
    val guruSessions = remember { mutableStateListOf<Guru>() }

    LaunchedEffect(Unit) {
        db.collection("gurus").get().addOnSuccessListener { result ->
            guruSessions.clear()

            for (doc in result) {
                val sessionTitle = doc.getString("sessionTitle") ?: ""

                if (sessionTitle.isNotEmpty()) {
                    guruSessions.add(
                        Guru(
                            name = doc.getString("name") ?: "",
                            phone = doc.getString("phone") ?: "",
                            skill = doc.getString("skill") ?: "",
                            village = doc.getString("village") ?: "",
                            sessionTitle = sessionTitle,
                            sessionDate = doc.getString("sessionDate") ?: "",
                            sessionTime = doc.getString("sessionTime") ?: "",
                            sessionVenue = doc.getString("sessionVenue") ?: ""
                        )
                    )
                }
            }
        }
    }

    val sortedSessions = guruSessions.sortedBy {
        parseDate(it.sessionDate) ?: LocalDate.MAX
    }

    Scaffold(
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = { Text(t("Class Calendar", "ತರಗತಿ ವೇಳಾಪಟ್ಟಿ", isKannada)) },
                navigationIcon = {
                    TextButton(onClick = { navController.popBackStack() }) {
                        Text("←", color = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BrownPrimary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
        ) {
            Text(
                text = t("Upcoming Classes", "ಮುಂಬರುವ ತರಗತಿಗಳು", isKannada),
                style = MaterialTheme.typography.headlineSmall
            )

            Spacer(Modifier.height(12.dp))

            if (sortedSessions.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(t("No Sessions Available", "ಯಾವುದೇ ತರಗತಿಗಳು ಲಭ್ಯವಿಲ್ಲ", isKannada))
                }
            } else {
                LazyColumn {
                    items(sortedSessions) { guru ->

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.95f)),
                            elevation = CardDefaults.cardElevation(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = BrownPrimary
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = guru.sessionDate.substringAfterLast("-"),
                                            color = Color.White,
                                            style = MaterialTheme.typography.headlineSmall
                                        )
                                        Text(
                                            text = "DATE",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }

                                Spacer(Modifier.width(14.dp))

                                Column {
                                    Text(
                                        text = "📘 ${guru.sessionTitle}",
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text("${t("By", "ಮೂಲಕ", isKannada)}: ${guru.name}")
                                    Text("📅 ${guru.sessionDate}")
                                    Text("⏰ ${guru.sessionTime}")
                                    Text("🏫 ${guru.sessionVenue}")
                                    Text("🏘️ ${guru.village}")
                                    Text("📞 ${guru.phone}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallOfFameScreen(navController: NavHostController, isKannada: Boolean) {
    val db = FirebaseFirestore.getInstance()
    val topGurus = remember { mutableStateListOf<Guru>() }

    LaunchedEffect(Unit) {
        db.collection("gurus")
            .orderBy("thanksCount", Query.Direction.DESCENDING)
            .limit(10)
            .get()
            .addOnSuccessListener { result ->

                topGurus.clear()

                for (doc in result) {
                    topGurus.add(
                        Guru(
                            name = doc.getString("name") ?: "",
                            skill = doc.getString("skill") ?: "",
                            thanksCount = (doc.get("thanksCount") as? Number)?.toInt() ?: 0
                        )
                    )
                }
            }
    }

    Scaffold(
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = { Text(t("Wall of Fame 🏆", "ಪ್ರಶಸ್ತಿ ಫಲಕ 🏆", isKannada)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BrownPrimary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->

        if (topGurus.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(t("No Data Yet", "ಇನ್ನೂ ಡೇಟಾ ಇಲ್ಲ", isKannada))
            }
        } else {
            LazyColumn(modifier = Modifier.padding(padding)) {
                items(topGurus) { guru ->

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.95f)),
                        elevation = CardDefaults.cardElevation(4.dp)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("🏆 ${guru.name}")
                            Text("${t("Skill", "ಕೌಶಲ್ಯ", isKannada)}: ${guru.skill}")
                            Text("${t("Thanks", "ಧನ್ಯವಾದಗಳು", isKannada)}: ${guru.thanksCount}")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThankYouNotesScreen(
    navController: NavHostController,
    docId: String,
    isKannada: Boolean
) {
    val db = FirebaseFirestore.getInstance()
    var note by remember { mutableStateOf("") }

    Scaffold(
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = { Text(t("Thank You Note", "ಧನ್ಯವಾದ ಸೂಚನೆ", isKannada)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BrownPrimary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(t("Your message", "ನಿಮ್ಮ ಸಂದೇಶ", isKannada)) },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    val data = hashMapOf(
                        "guruId" to docId,
                        "note" to note
                    )

                    db.collection("thankYouNotes").add(data)

                    val ref = db.collection("gurus").document(docId)

                    ref.get().addOnSuccessListener { doc ->
                        val count = (doc.get("thanksCount") as? Number)?.toInt() ?: 0
                        ref.update("thanksCount", count + 1)
                    }

                    navController.popBackStack()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = BrownPrimary)
            ) {
                Text(t("Submit", "ಸಲ್ಲಿಸಿ", isKannada))
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuruDashboardScreen(
    navController: NavHostController,
    isKannada: Boolean
) {

    val db = FirebaseFirestore.getInstance()

    val guruList = remember {
        mutableStateListOf<Guru>()
    }

    val commentsMap = remember {
        mutableStateMapOf<String, MutableList<String>>()
    }

    LaunchedEffect(Unit) {

        db.collection("gurus")
            .get()
            .addOnSuccessListener { result ->

                guruList.clear()

                for (doc in result) {

                    guruList.add(
                        Guru(
                            name = doc.getString("name") ?: "",
                            skill = doc.getString("skill") ?: "",
                            time = doc.getString("time") ?: "",
                            location = doc.getString("location") ?: "",
                            village = doc.getString("village") ?: "",
                            language = doc.getString("language") ?: "",
                            sessionTitle = doc.getString("sessionTitle") ?: "",
                            sessionDate = doc.getString("sessionDate") ?: "",
                            sessionTime = doc.getString("sessionTime") ?: "",
                            sessionVenue = doc.getString("sessionVenue") ?: "",
                            phone = doc.getString("phone") ?: "",
                            profileImageUrl = doc.getString("profileImageUrl") ?: "",
                            rating = (doc.get("rating") as? Number)?.toDouble() ?: 0.0,
                            ratingCount = (doc.get("ratingCount") as? Number)?.toInt() ?: 0,
                            documentId = doc.id,
                            thanksCount = (doc.get("thanksCount") as? Number)?.toInt() ?: 0
                        )
                    )
                }
            }

        db.collection("thankYouNotes")
            .get()
            .addOnSuccessListener { result ->

                commentsMap.clear()

                for (doc in result) {

                    val guruId = doc.getString("guruId") ?: ""
                    val note = doc.getString("note") ?: ""

                    if (guruId.isNotBlank() && note.isNotBlank()) {

                        if (!commentsMap.containsKey(guruId)) {
                            commentsMap[guruId] = mutableListOf()
                        }

                        commentsMap[guruId]?.add(note)
                    }
                }
            }
    }

    Scaffold(
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        t(
                            "Guru Dashboard",
                            "ಗುರು ಡ್ಯಾಶ್‌ಬೋರ್ಡ್",
                            isKannada
                        )
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BrownPrimary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
        ) {

            // TOP BUTTONS
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Button(
                    onClick = {
                        navController.navigate("fame")
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrownPrimary
                    )
                ) {
                    Text(
                        t(
                            "Wall of Fame 🏆",
                            "ಪ್ರಶಸ್ತಿ ಫಲಕ 🏆",
                            isKannada
                        )
                    )
                }

                Button(
                    onClick = {
                        navController.navigate("guru_home")
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrownSecondary
                    )
                ) {
                    Text(
                        t(
                            "Edit Profile ✏️",
                            "ಪ್ರೊಫೈಲ್ ತಿದ್ದು ✏️",
                            isKannada
                        )
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            LazyColumn {

                items(guruList) { g ->

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White
                        )
                    ) {

                        Column(
                            modifier = Modifier.padding(20.dp)
                        ) {

                            Text(
                                text = "👨‍🏫 ${g.name}",
                                style = MaterialTheme.typography.headlineSmall
                            )

                            Spacer(Modifier.height(10.dp))

                            Text("📘 ${g.skill}")
                            Text("🕒 ${g.time}")
                            Text("📍 ${g.location}")
                            Text("🏘️ ${g.village}")
                            Text("🌐 ${g.language}")

                            Spacer(Modifier.height(10.dp))

                            Text("🎓 ${g.sessionTitle}")
                            Text("📅 ${g.sessionDate}")
                            Text("⏰ ${g.sessionTime}")
                            Text("🏫 ${g.sessionVenue}")

                            Spacer(Modifier.height(10.dp))

                            Text("📞 ${g.phone}")

                            Spacer(Modifier.height(12.dp))

                            Text(
                                text = "⭐ ${String.format("%.1f", g.rating)} (${g.ratingCount})",
                                color = StarColor,
                                style = MaterialTheme.typography.titleMedium
                            )

                            Spacer(Modifier.height(8.dp))

                            Text(
                                text = "🤎 ${
                                    t(
                                        "Total Thanks",
                                        "ಒಟ್ಟು ಧನ್ಯವಾದಗಳು",
                                        isKannada
                                    )
                                }: ${g.thanksCount}",
                                style = MaterialTheme.typography.titleMedium
                            )

                            Spacer(Modifier.height(20.dp))

                            Text(
                                text = t(
                                    "Student Comments 💌",
                                    "ವಿದ್ಯಾರ್ಥಿ ಕಾಮೆಂಟ್‌ಗಳು 💌",
                                    isKannada
                                ),
                                style = MaterialTheme.typography.titleMedium
                            )

                            Spacer(Modifier.height(10.dp))

                            val guruComments = commentsMap[g.documentId]

                            if (guruComments.isNullOrEmpty()) {

                                Text(
                                    t(
                                        "No comments yet",
                                        "ಇನ್ನೂ ಕಾಮೆಂಟ್‌ಗಳಿಲ್ಲ",
                                        isKannada
                                    )
                                )

                            } else {

                                guruComments.forEach { note ->

                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = CreamBackground
                                        )
                                    ) {

                                        Text(
                                            text = "💌 $note",
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}