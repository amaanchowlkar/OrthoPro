package com.apps.orthopro

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.text.SimpleDateFormat
import java.util.*

// ==========================================
// DATA MODELS ("Condition Bundles")
// ==========================================
data class ConditionBundle(
    val id: String,
    val title: String,
    val region: String,
    val type: String,
    val subtitle: String,
    val overview: String,
    val symptoms: List<String>,
    val redFlags: String,
    val treatmentOptions: List<String>,
    val videoUrl: String = ""
)

// Mock Data Repository (Simulating Firebase Content)
object ContentRepo {
    val allBundles = listOf(
        ConditionBundle("1", "ACL Tear Explained", "Knee", "Basics", "Pop sound? Swelling?",
            "The Anterior Cruciate Ligament (ACL) is one of the key ligaments that help stabilize your knee joint. A tear often happens during sports.",
            listOf("Loud 'pop' sensation", "Severe pain", "Rapid swelling", "Loss of range of motion"),
            "Numbness in the foot or inability to move toes (Nerve damage risk).",
            listOf("RICE Protocol", "Physical Therapy", "Reconstructive Surgery"),
            videoUrl = "https://youtube.com/playlist?list=PLJVIPiFvv1mY5egV7qX8PHh-kEeL6y1wP&si=kbRgB0NJUxkRBrZz"
        ),

        ConditionBundle("2", "Meniscus 101", "Knee", "Basics", "Locking or clicking?",
            "The meniscus is a piece of cartilage that acts as a shock absorber between your shinbone and thighbone.",
            listOf("Clicking sound", "Knee locking", "Pain when twisting"),
            "Knee is stuck in a bent position (Bucket handle tear).",
            listOf("Rest & Ice", "Arthroscopic Trimming", "Meniscus Repair"),
            videoUrl = "https://youtube.com/playlist?list=PLCrsu31MvmJfbjsXRMdkmrBiGfMCv1mir&si=Tik-9JnhcMFC6lUL"

        ),

        ConditionBundle("3", "Knee Replacement?", "Knee", "Treatment", "Is it time for surgery?",
            "Total knee replacement is a surgical procedure to replace the weight-bearing surfaces of the knee joint to relieve pain and disability.",
            listOf("Severe pain while walking", "Bow-leg deformity", "Chronic inflammation"),
            "Signs of infection (fever, redness) post-surgery.",
            listOf("Cortisone Injections", "Weight Loss", "Total Knee Arthroplasty"),
            videoUrl = "https://www.youtube.com/playlist?list=PL2V6X0_x_W2Xk7JqF0QyK5xN9_c0S4GZ"
        ),

        ConditionBundle("4", "Sciatica SOS", "Back", "Basics", "Shooting leg pain?",
            "Sciatica refers to pain that radiates along the path of the sciatic nerve, which branches from your lower back through your hips and buttocks and down each leg.",
            listOf("Lower back pain", "Burning sensation down leg", "Weakness in leg"),
            "Loss of bladder/bowel control (Cauda Equina Syndrome) - Go to ER.",
            listOf("Stretching", "NSAIDs", "Epidural Steroid Injection"),
            videoUrl = "https://www.youtube.com/playlist?list=PL2V6X0_x_W2Xk7JqF0QyK5xN9_c0S4GZ"
        ),

        ConditionBundle("5", "Rotator Cuff Rehab", "Shoulder", "Video", "Dr. Smith's Protocol",
            "Video playlist for recovering from rotator cuff tendinitis.",
            listOf("Pain lifting arm", "Weakness", "Night pain"),
            "Sudden inability to lift arm (Massive tear).",
            listOf("Pendulum Exercises", "Wall Crawls", "Band Strengthening"),
            videoUrl = "https://www.youtube.com/playlist?list=PL2V6X0_x_W2Xk7JqF0QyK5xN9_c0S4GZ"
        ),

        ConditionBundle("6", "Ankle Sprain Guide", "Ankle", "Basics", "Rolled your ankle?",
            "An inversion injury where the ligaments on the outside of the ankle stretch or tear.",
            listOf("Swelling", "Bruising", "Instability"),
            "Inability to walk 4 steps (Ottawa Rule for X-ray).",
            listOf("Ankle Brace", "Balance Training", "Proprioception exercises"),
            videoUrl = "https://www.youtube.com/playlist?list=PL2V6X0_x_W2Xk7JqF0QyK5xN9_c0S4GZ"
        )
    )
}

// ==========================================
// MAIN ACTIVITY
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OrthoProApp()
        }
    }
}

// ==========================================
// APP NAVIGATION & THEME
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrthoProApp() {
    val navController = rememberNavController()
    val auth = FirebaseAuth.getInstance()

    // Determine start screen
    val startDestination = if (auth.currentUser != null) "home" else "login"

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF00668C), // Ortho Blue
            onPrimary = Color.White,
            secondary = Color(0xFF71C9CE),
            tertiary = Color(0xFFE3FDFD),
            background = Color(0xFFF8F9FA),
            surface = Color.White
        )
    ) {
        NavHost(navController = navController, startDestination = startDestination) {
            composable("login") { LoginScreen(navController) }
            composable("register") { RegisterScreen(navController) }
            composable("home") { HomeScreen(navController) }
            composable("profile") { ProfileScreen(navController) }
            composable("detail/{bundleId}") { backStackEntry ->
                val bundleId = backStackEntry.arguments?.getString("bundleId")
                val bundle = ContentRepo.allBundles.find { it.id == bundleId }
                if (bundle != null) {
                    BundleDetailScreen(navController, bundle)
                } else {
                    Text("Error: Bundle not found") // Simple error handling
                }
            }
        }
    }
}

// ==========================================
// AUTH SCREENS (LOGIN / REGISTER)
// ==========================================

@Composable
fun LoginScreen(navController: NavController) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Logo Placeholder
        Icon(Icons.Default.HealthAndSafety, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(80.dp))
        Spacer(modifier = Modifier.height(16.dp))
        Text("OrthoPro", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text("Patient Education OS", color = Color.Gray)

        Spacer(modifier = Modifier.height(32.dp))

        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password") }, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation())

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                if(email.isNotEmpty() && password.isNotEmpty()) {
                    isLoading = true
                    auth.signInWithEmailAndPassword(email, password)
                        .addOnSuccessListener {
                            isLoading = false
                            navController.navigate("home") { popUpTo("login") { inclusive = true } }
                        }
                        .addOnFailureListener {
                            isLoading = false
                            Toast.makeText(context, "Error: ${it.message}", Toast.LENGTH_SHORT).show()
                        }
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            enabled = !isLoading
        ) {
            if(isLoading) CircularProgressIndicator(color = Color.White) else Text("Log In")
        }

        TextButton(onClick = { navController.navigate("register") }) {
            Text("New User? Create Account")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(navController: NavController) {
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var dob by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()
    val firestore = FirebaseFirestore.getInstance()
    val storage = FirebaseStorage.getInstance()

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { imageUri = it }
    val datePickerState = rememberDatePickerState()

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        // Format the date for storage and display
                        dob = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(it))
                    }
                    showDatePicker = false
                }) { Text("OK") }
            }
        ) { DatePicker(state = datePickerState) }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Create Account", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(24.dp))

        // Profile Image Upload
        Box(
            modifier = Modifier.size(100.dp).clip(CircleShape).background(Color.LightGray).clickable { launcher.launch("image/*") },
            contentAlignment = Alignment.Center
        ) {
            if (imageUri != null) AsyncImage(model = imageUri, contentDescription = "Profile Photo", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Icon(Icons.Default.CameraAlt, "Upload", tint = Color.White)
        }

        Spacer(modifier = Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = firstName, onValueChange = { firstName = it }, label = { Text("First Name") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = lastName, onValueChange = { lastName = it }, label = { Text("Last Name") }, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email ID") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))

        // DOB Field (Clickable)
        OutlinedTextField(
            value = dob,
            onValueChange = { },
            label = { Text("Date of Birth") },
            modifier = Modifier.fillMaxWidth().clickable { showDatePicker = true },
            enabled = false,
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledBorderColor = MaterialTheme.colorScheme.outline,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            trailingIcon = { Icon(Icons.Default.CalendarToday, "Calendar") }
        )
        // Overlay to capture click for DOB since TextField is disabled
        Box(
            modifier = Modifier
                .height(60.dp)
                .fillMaxWidth()
                .offset(y = (-60).dp)
                .clickable { showDatePicker = true }
        )

        OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password") }, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation())
        OutlinedTextField(value = confirmPassword, onValueChange = { confirmPassword = it }, label = { Text("Confirm Password") }, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation())

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = {
                if (password == confirmPassword && email.isNotEmpty() && firstName.isNotEmpty()) {
                    isLoading = true
                    auth.createUserWithEmailAndPassword(email, password).addOnSuccessListener { res ->
                        val uid = res.user!!.uid
                        val saveUser = { url: String ->
                            val user = hashMapOf(
                                "firstName" to firstName, "lastName" to lastName,
                                "email" to email, "phone" to phone, "dob" to dob,
                                "photoUrl" to url, "uid" to uid
                            )
                            firestore.collection("users").document(uid).set(user).addOnSuccessListener {
                                navController.navigate("home") { popUpTo("login") { inclusive = true } }
                            }
                        }
                        if (imageUri != null) {
                            val ref = storage.reference.child("profile/$uid.jpg")
                            ref.putFile(imageUri!!).addOnSuccessListener { ref.downloadUrl.addOnSuccessListener { saveUser(it.toString()) } }
                        } else saveUser("")
                    }.addOnFailureListener {
                        isLoading = false; Toast.makeText(context, it.message, Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "Passwords must match and fields cannot be empty.", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            enabled = !isLoading
        ) {
            if(isLoading) CircularProgressIndicator(color = Color.White) else Text("Register")
        }
    }
}

// ==========================================
// PHASE 2: ORTHO NAVIGATOR HOME SCREEN
// ==========================================

@Composable
fun HomeScreen(navController: NavController) {
    // State
    var selectedRegion by remember { mutableStateOf("All") }
    var showPersonalization by remember { mutableStateOf(true) } // Set true for first time only
    var userName by remember { mutableStateOf("Patient") }
    var userPhoto by remember { mutableStateOf("") }

    val auth = FirebaseAuth.getInstance()
    val firestore = FirebaseFirestore.getInstance()

    // Fetch User Data
    LaunchedEffect(Unit) {
        val uid = auth.currentUser?.uid
        if (uid != null) {
            firestore.collection("users").document(uid).get()
                .addOnSuccessListener {
                    userName = it.getString("firstName") ?: "Patient"
                    userPhoto = it.getString("photoUrl") ?: ""
                    // In a real app, you would check a flag here:
                    // showPersonalization = it.getBoolean("hasPersonalized") != true
                }
        }
    }

    // Smart Onboarding Dialog
    if (showPersonalization) {
        PersonalizationDialog(
            onDismiss = { showPersonalization = false },
            onRegionSelected = { region ->
                selectedRegion = region
                showPersonalization = false
                // In a real app, update Firestore with: firestore.collection("users").document(uid).update("hasPersonalized", true, "preferredRegion", region)
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                userName = userName,
                userPhoto = userPhoto,
                onProfileClick = { navController.navigate("profile") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            // 1. Body Map Section
            Text(
                text = "Where does it hurt?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp)
            )

            // Displays interactive body regions
            BodyMapSelector(selectedRegion) { newRegion -> selectedRegion = newRegion }
            Spacer(modifier = Modifier.height(16.dp))

            // 2. Dynamic Feed based on Selection
            val filteredContent = if (selectedRegion == "All") ContentRepo.allBundles else ContentRepo.allBundles.filter { it.region == selectedRegion }

            if (filteredContent.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text("No content found for $selectedRegion. Try 'All'.", color = Color.Gray)
                }
            } else {
                // Lane 1: Start Here (Basics)
                val basics = filteredContent.filter { it.type == "Basics" }
                if (basics.isNotEmpty()) {
                    ContentLane(title = "Start Here (Basics)", items = basics, navController)
                }

                // Lane 2: Treatment Options
                val treatments = filteredContent.filter { it.type == "Treatment" }
                if (treatments.isNotEmpty()) {
                    ContentLane(title = "Treatment Options", items = treatments, navController)
                }

                // Lane 3: Doctor Playlists
                val videos = filteredContent.filter { it.type == "Video" }
                if (videos.isNotEmpty()) {
                    ContentLane(title = "Watch Doctor Playlists", items = videos, navController)
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

// --- Helper Composable: Top Bar ---
@Composable
fun TopAppBar(userName: String, userPhoto: String, onProfileClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text("ORTHO NAVIGATOR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, letterSpacing = 2.sp)
            Text("Welcome, $userName", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        // Profile Icon (Deep Link to Profile)
        if (userPhoto.isNotEmpty()) {
            AsyncImage(
                model = userPhoto, contentDescription = "Profile",
                modifier = Modifier.size(40.dp).clip(CircleShape).border(1.dp, Color.LightGray, CircleShape).clickable { onProfileClick() },
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(Icons.Default.AccountCircle, "Profile", modifier = Modifier.size(40.dp).clickable { onProfileClick() }, tint = Color.Gray)
        }
    }
}

// --- Helper Composable: Body Map Selector ---
@Composable
fun BodyMapSelector(selected: String, onSelect: (String) -> Unit) {
    // A simplified visual representation of body regions using chips/buttons for reliability
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 12.dp, horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val regions = listOf("All", "Neck", "Shoulder", "Back", "Hip", "Knee", "Ankle")
        regions.forEach { region ->
            FilterChip(
                selected = (region == selected),
                onClick = { onSelect(region) },
                label = { Text(region) },
                leadingIcon = if (selected == region) {
                    { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                } else null
            )
        }
    }

    // Visual "Silhouette" Hybrid (Abstract Representation for visual appeal)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .padding(horizontal = 16.dp)
            .background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        //
        Icon(
            imageVector = Icons.Default.Person, // Simple body icon
            contentDescription = null,
            modifier = Modifier.size(140.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
        )

        // Hotspots (Simulated positioning)
        Hotspot(Modifier.align(Alignment.BottomCenter).offset(y = (-40).dp), "Knee", selected == "Knee") { onSelect("Knee") }
        Hotspot(Modifier.align(Alignment.TopStart).offset(x = 80.dp, y = 50.dp), "Shoulder", selected == "Shoulder") { onSelect("Shoulder") }
        Hotspot(Modifier.align(Alignment.Center).offset(y = (-10).dp), "Back", selected == "Back") { onSelect("Back") }
    }
}

@Composable
fun Hotspot(modifier: Modifier, label: String, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = CircleShape,
        color = if (isSelected) Color.Red else MaterialTheme.colorScheme.primary,
        shadowElevation = 4.dp
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// --- Helper Composable: Content Lanes ---
@Composable
fun ContentLane(title: String, items: List<ConditionBundle>, navController: NavController) {
    Column(modifier = Modifier.padding(top = 24.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(items) { item ->
                ContentCard(item) {
                    navController.navigate("detail/${item.id}")
                }
            }
        }
    }
}

@Composable
fun ContentCard(item: ConditionBundle, onClick: () -> Unit) {
    Card(
        modifier = Modifier.width(200.dp).height(160.dp).clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            // Micro-tile Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(
                    when(item.type) {
                        "Basics" -> Color(0xFF4CAF50) // Green
                        "Treatment" -> Color(0xFF2196F3) // Blue
                        else -> Color(0xFFF44336) // Red (Video/Urgent)
                    }
                ))
                Spacer(modifier = Modifier.width(8.dp))
                Text(item.region.uppercase(), fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.weight(1f))
            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2)
            Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = Color.Gray, maxLines = 2, lineHeight = 14.sp)
            Spacer(modifier = Modifier.height(8.dp))

            if (item.type == "Video") {
                Icon(Icons.Outlined.PlayCircle, null, tint = Color.Red)
            }
        }
    }
}

// ==========================================
// PERSONALIZATION DIALOG
// ==========================================
@Composable
fun PersonalizationDialog(onDismiss: () -> Unit, onRegionSelected: (String) -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Quick Check-in", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Help us tailor your feed.", color = Color.Gray)
                Spacer(modifier = Modifier.height(24.dp))

                Text("Where is your main pain?", fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(16.dp))

                val regions = listOf("Knee", "Back", "Shoulder", "Ankle")
                regions.chunked(2).forEach { rowRegions ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        rowRegions.forEach { region ->
                            OutlinedButton(
                                onClick = { onRegionSelected(region) },
                                modifier = Modifier.weight(1f)
                            ) { Text(region) }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

// ==========================================
// BUNDLE DETAIL SCREEN (Final Version)
// ==========================================
@Composable
fun BundleDetailScreen(navController: NavController, bundle: ConditionBundle) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    Scaffold(
        bottomBar = {
            // SCALABLE APPOINTMENT BOOKING
            Surface(
                shadowElevation = 16.dp,
                color = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        Toast.makeText(context, "Opening Appointment Scheduler...", Toast.LENGTH_SHORT).show()
                        // Future: navController.navigate("booking_screen")
                    },
                    modifier = Modifier.padding(16.dp).height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Default.CalendarMonth, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Book Appointment")
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).verticalScroll(rememberScrollState())) {
            // Header Image / Title Area
            Box(Modifier.fillMaxWidth().height(220.dp).background(MaterialTheme.colorScheme.secondary)) {
                // Overlay
                Column(Modifier.align(Alignment.BottomStart).padding(24.dp)) {
                    Box(Modifier.background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Text(bundle.region.uppercase(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(bundle.title, color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = { navController.popBackStack() }, modifier = Modifier.padding(16.dp).align(Alignment.TopStart)) {
                    Icon(Icons.Default.ArrowBack, "Back", tint = Color.White)
                }
            }

            // DOCTOR PLAYLIST INTEGRATION
            if (bundle.videoUrl.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)), // YouTube Red tint
                    modifier = Modifier.fillMaxWidth().padding(16.dp).clickable {
                        try {
                            // Opens the YouTube URL in the browser/YouTube App
                            uriHandler.openUri(bundle.videoUrl)
                        } catch (e: Exception) {
                            Toast.makeText(context, "Cannot open video link.", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.PlayCircle, null, tint = Color.Red, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text("Watch Doctor's Explainer", fontWeight = FontWeight.Bold, color = Color.Black)
                            Text("Tap to open playlist on YouTube", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Overview
            Column(Modifier.padding(horizontal = 24.dp)) {
                if(bundle.type != "Video") {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Overview", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    //
                    Text(bundle.overview, style = MaterialTheme.typography.bodyLarge, color = Color.DarkGray, modifier = Modifier.padding(top = 8.dp))
                }

                Spacer(modifier = Modifier.height(24.dp))

                // SAFETY: Red Flags Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF0F0)),
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, Color(0xFFFFCDD2))
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Outlined.Warning, "Warning", tint = Color.Red)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text("When to worry (Red Flags)", fontWeight = FontWeight.Bold, color = Color.Red)
                            Text(bundle.redFlags, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Symptoms
                SectionHeader("Common Symptoms")
                bundle.symptoms.forEach { BulletPoint(it) }

                Spacer(modifier = Modifier.height(24.dp))

                // Treatment
                SectionHeader("Treatment Options")
                bundle.treatmentOptions.forEach { BulletPoint(it) }

                // Padding for the bottom button
                Spacer(modifier = Modifier.height(100.dp))
            }
        }
    }
}

@Composable
fun SectionHeader(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
fun BulletPoint(text: String) {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Text("•", modifier = Modifier.padding(end = 8.dp), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(text)
    }
}

// ==========================================
// PROFILE SCREEN
// ==========================================
@Composable
fun ProfileScreen(navController: NavController) {
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    var userData by remember { mutableStateOf<Map<String, Any>?>(null) }

    LaunchedEffect(Unit) {
        val uid = auth.currentUser?.uid
        if (uid != null) db.collection("users").document(uid).get().addOnSuccessListener { userData = it.data }
    }

    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "Back") }
            Text("Profile", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            IconButton(onClick = { auth.signOut(); navController.navigate("login") { popUpTo(0) } }) { Icon(Icons.Default.ExitToApp, "Logout", tint = Color.Red) }
        }
        Spacer(modifier = Modifier.height(32.dp))

        if (userData != null) {
            val photoUrl = userData!!["photoUrl"] as? String
            val phone = userData!!["phone"] as? String ?: "N/A"
            val dob = userData!!["dob"] as? String ?: "N/A"

            if (!photoUrl.isNullOrEmpty()) {
                AsyncImage(model = photoUrl, contentDescription = "Profile", modifier = Modifier.size(120.dp).clip(CircleShape).border(2.dp, MaterialTheme.colorScheme.primary, CircleShape), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Default.AccountCircle, null, modifier = Modifier.size(120.dp), tint = Color.Gray)
            }
            Spacer(modifier = Modifier.height(24.dp))
            ProfileInfoRow("Name", "${userData!!["firstName"]} ${userData!!["lastName"]}")
            ProfileInfoRow("Email", "${userData!!["email"]}")
            ProfileInfoRow("Phone", phone)
            ProfileInfoRow("Date of Birth", dob)
        } else {
            CircularProgressIndicator()
        }
    }
}

@Composable
fun ProfileInfoRow(label: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(label, color = Color.Gray, fontSize = 12.sp)
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.Medium)
        Divider(color = Color.LightGray.copy(alpha = 0.3f))
    }
}