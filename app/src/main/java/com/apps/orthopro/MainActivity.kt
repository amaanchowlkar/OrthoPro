// ==========================================
// ALL IMPORTS - PLACED AT THE BEGINNING
// ==========================================
package com.apps.orthopro

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.*
import coil.compose.AsyncImage
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*

// ==========================================
// DOMAIN LAYER - Models
// ==========================================
data class ConditionBundle(
    val id: String = "",
    val title: String = "",
    val region: String = "",
    val type: String = "",
    val subtitle: String = "",
    val overview: String = "",
    val symptoms: List<String> = emptyList(),
    val redFlags: String = "",
    val treatmentOptions: List<String> = emptyList(),
    val videoUrl: String = ""
)

data class UserProfile(
    val uid: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val phone: String = "",
    val dob: String = "",
    val photoUrl: String = "",
    val createdAt: Long = 0L
)

data class Doctor(
    val id: String = "",
    val name: String = "",
    val specialization: String = "",
    val experience: String = "",
    val rating: Double = 0.0,
    val photoUrl: String = ""
)

data class Appointment(
    val id: String = "",
    val doctorId: String = "",
    val patientId: String = "",
    val date: String = "",
    val timeSlot: String = "",
    val issue: String = "",
    val status: String = "pending",
    val createdAt: Long = 0L
)

// ==========================================
// DOMAIN LAYER - Repository Interfaces
// ==========================================
interface AuthRepository {
    suspend fun login(email: String, password: String): Result<String>
    suspend fun register(email: String, password: String, profile: UserProfile): Result<String>
    suspend fun logout()
    fun getCurrentUserId(): String?
}

interface UserRepository {
    suspend fun getUserProfile(uid: String): Result<UserProfile>
    suspend fun updateUserProfile(profile: UserProfile): Result<Unit>
}

interface AppointmentRepository {
    suspend fun bookAppointment(appointment: Appointment): Result<String>
    suspend fun getUserAppointments(userId: String): Result<List<Appointment>>
}

// ==========================================
// DATA LAYER - Repository Implementations
// ==========================================
class AuthRepositoryImpl(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : AuthRepository {

    override suspend fun login(email: String, password: String): Result<String> {
        return try {
            val result = auth.signInWithEmailAndPassword(email, password).await()
            Result.success(result.user?.uid ?: "")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun register(
        email: String,
        password: String,
        profile: UserProfile
    ): Result<String> {
        return try {
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val uid = result.user?.uid ?: throw Exception("User creation failed")

            val finalProfile = profile.copy(
                uid = uid,
                createdAt = System.currentTimeMillis()
            )

            firestore.collection("users")
                .document(uid)
                .set(finalProfile)
                .await()

            Result.success(uid)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun logout() {
        auth.signOut()
    }

    override fun getCurrentUserId(): String? = auth.currentUser?.uid
}

class UserRepositoryImpl(
    private val firestore: FirebaseFirestore
) : UserRepository {

    override suspend fun getUserProfile(uid: String): Result<UserProfile> {
        return try {
            val doc = firestore.collection("users").document(uid).get().await()
            val profile = doc.toObject(UserProfile::class.java)
                ?: throw Exception("Profile not found")
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateUserProfile(profile: UserProfile): Result<Unit> {
        return try {
            firestore.collection("users")
                .document(profile.uid)
                .set(profile)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

class AppointmentRepositoryImpl(
    private val firestore: FirebaseFirestore
) : AppointmentRepository {

    override suspend fun bookAppointment(appointment: Appointment): Result<String> {
        return try {
            val docRef = firestore.collection("appointments").document()
            val finalAppointment = appointment.copy(
                id = docRef.id,
                createdAt = System.currentTimeMillis()
            )
            docRef.set(finalAppointment).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getUserAppointments(userId: String): Result<List<Appointment>> {
        return try {
            val snapshot = firestore.collection("appointments")
                .whereEqualTo("patientId", userId)
                .get()
                .await()
            val appointments = snapshot.documents.mapNotNull {
                it.toObject(Appointment::class.java)
            }
            Result.success(appointments)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

// ==========================================
// DATA LAYER - Mock Data
// ==========================================
object MockData {
    val conditionBundles = listOf(
        ConditionBundle(
            "1", "ACL Tear Explained", "Knee", "Basics", "Pop sound? Swelling?",
            "The Anterior Cruciate Ligament (ACL) is one of the key ligaments that help stabilize your knee joint. A tear often happens during sports.",
            listOf("Loud 'pop' sensation", "Severe pain", "Rapid swelling", "Loss of range of motion"),
            "Numbness in the foot or inability to move toes (Nerve damage risk).",
            listOf("RICE Protocol", "Physical Therapy", "Reconstructive Surgery"),
            videoUrl = "https://youtube.com/playlist?list=PLJVIPiFvv1mY5egV7qX8PHh-kEeL6y1wP"
        ),
        ConditionBundle(
            "2", "Meniscus 101", "Knee", "Basics", "Locking or clicking?",
            "The meniscus is a piece of cartilage that acts as a shock absorber between your shinbone and thighbone.",
            listOf("Clicking sound", "Knee locking", "Pain when twisting"),
            "Knee is stuck in a bent position (Bucket handle tear).",
            listOf("Rest & Ice", "Arthroscopic Trimming", "Meniscus Repair"),
            videoUrl = "https://youtube.com/playlist?list=PLCrsu31MvmJfbjsXRMdkmrBiGfMCv1mir"
        ),
        ConditionBundle(
            "3", "Knee Replacement?", "Knee", "Treatment", "Is it time for surgery?",
            "Total knee replacement is a surgical procedure to replace the weight-bearing surfaces of the knee joint.",
            listOf("Severe pain while walking", "Bow-leg deformity", "Chronic inflammation"),
            "Signs of infection (fever, redness) post-surgery.",
            listOf("Cortisone Injections", "Weight Loss", "Total Knee Arthroplasty"),
            videoUrl = "https://youtube.com/playlist?list=PLuiycWESXmWLQZD8_ZmRlAEkZoX6uy5LB"
        ),
        ConditionBundle(
            "4", "Sciatica SOS", "Back", "Basics", "Shooting leg pain?",
            "Sciatica refers to pain that radiates along the path of the sciatic nerve.",
            listOf("Lower back pain", "Burning sensation down leg", "Weakness in leg"),
            "Loss of bladder/bowel control (Cauda Equina Syndrome) - Go to ER.",
            listOf("Stretching", "NSAIDs", "Epidural Steroid Injection"),
            videoUrl = "https://youtu.be/8YXglW9kvH4"
        ),
        ConditionBundle(
            "5", "Rotator Cuff Rehab", "Shoulder", "Video", "Dr. Smith's Protocol",
            "Video playlist for recovering from rotator cuff tendinitis.",
            listOf("Pain lifting arm", "Weakness", "Night pain"),
            "Sudden inability to lift arm (Massive tear).",
            listOf("Pendulum Exercises", "Wall Crawls", "Band Strengthening"),
            videoUrl = "https://youtu.be/70UxCj6AoPo"
        ),
        ConditionBundle(
            "6", "Ankle Sprain Guide", "Ankle", "Basics", "Rolled your ankle?",
            "An inversion injury where the ligaments on the outside of the ankle stretch or tear.",
            listOf("Swelling", "Bruising", "Instability"),
            "Inability to walk 4 steps (Ottawa Rule for X-ray).",
            listOf("Ankle Brace", "Balance Training", "Proprioception exercises"),
            videoUrl = "https://youtu.be/-XXkJIvRAtY"
        )
    )

    val doctors = listOf(
        Doctor("1", "Dr. Sarah Johnson", "Knee Specialist", "15 years", 4.8, ""),
        Doctor("2", "Dr. Michael Chen", "Spine & Back Expert", "12 years", 4.9, ""),
        Doctor("3", "Dr. Emily Rodriguez", "Sports Medicine", "10 years", 4.7, ""),
        Doctor("4", "Dr. David Kumar", "Joint Replacement", "18 years", 4.9, ""),
        Doctor("5", "Dr. Lisa Anderson", "Shoulder Specialist", "14 years", 4.6, "")
    )

    val timeSlots = listOf(
        "09:00 AM", "09:30 AM", "10:00 AM", "10:30 AM",
        "11:00 AM", "11:30 AM", "02:00 PM", "02:30 PM",
        "03:00 PM", "03:30 PM", "04:00 PM", "04:30 PM"
    )
}

// ==========================================
// PRESENTATION LAYER - UI States
// ==========================================
sealed class UiState<out T> {
    object Idle : UiState<Nothing>()
    object Loading : UiState<Nothing>()
    data class Success<T>(val data: T) : UiState<T>()
    data class Error(val message: String) : UiState<Nothing>()
}

data class AuthState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val isAuthenticated: Boolean = false
)

data class HomeState(
    val userName: String = "Patient",
    val userPhoto: String = "",
    val selectedRegion: String = "All",
    val filteredBundles: List<ConditionBundle> = emptyList(),
    val isLoading: Boolean = false
)

data class ProfileState(
    val profile: UserProfile? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

data class AppointmentState(
    val selectedDoctor: Doctor? = null,
    val selectedDate: String = "",
    val selectedTimeSlot: String = "",
    val issue: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val bookingSuccess: Boolean = false
)

// ==========================================
// PRESENTATION LAYER - ViewModels
// ==========================================
class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _authState = MutableStateFlow(AuthState())
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _authState.value = _authState.value.copy(isLoading = true, error = null)

            val result = authRepository.login(email.trim(), password)
            result.fold(
                onSuccess = {
                    _authState.value = AuthState(isAuthenticated = true)
                },
                onFailure = { e ->
                    _authState.value = AuthState(error = e.message ?: "Login failed")
                }
            )
        }
    }

    fun register(email: String, password: String, profile: UserProfile) {
        viewModelScope.launch {
            _authState.value = _authState.value.copy(isLoading = true, error = null)

            val result = authRepository.register(email.trim(), password, profile)
            result.fold(
                onSuccess = {
                    _authState.value = AuthState(isAuthenticated = true)
                },
                onFailure = { e ->
                    _authState.value = AuthState(error = e.message ?: "Registration failed")
                }
            )
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            _authState.value = AuthState()
        }
    }
}

class HomeViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _homeState = MutableStateFlow(HomeState())
    val homeState: StateFlow<HomeState> = _homeState.asStateFlow()

    init {
        loadUserProfile()
        updateFilteredBundles("All")
    }

    private fun loadUserProfile() {
        viewModelScope.launch {
            authRepository.getCurrentUserId()?.let { uid ->
                userRepository.getUserProfile(uid).fold(
                    onSuccess = { profile ->
                        _homeState.value = _homeState.value.copy(
                            userName = profile.firstName,
                            userPhoto = profile.photoUrl
                        )
                    },
                    onFailure = { }
                )
            }
        }
    }

    fun selectRegion(region: String) {
        _homeState.value = _homeState.value.copy(selectedRegion = region)
        updateFilteredBundles(region)
    }

    private fun updateFilteredBundles(region: String) {
        val filtered = if (region == "All") {
            MockData.conditionBundles
        } else {
            MockData.conditionBundles.filter { it.region == region }
        }
        _homeState.value = _homeState.value.copy(filteredBundles = filtered)
    }
}

class ProfileViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _profileState = MutableStateFlow(ProfileState())
    val profileState: StateFlow<ProfileState> = _profileState.asStateFlow()

    init {
        loadProfile()
    }

    private fun loadProfile() {
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoading = true)

            authRepository.getCurrentUserId()?.let { uid ->
                userRepository.getUserProfile(uid).fold(
                    onSuccess = { profile ->
                        _profileState.value = ProfileState(profile = profile, isLoading = false)
                    },
                    onFailure = { e ->
                        _profileState.value = ProfileState(
                            isLoading = false,
                            error = e.message
                        )
                    }
                )
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
        }
    }
}

class AppointmentViewModel(
    private val authRepository: AuthRepository,
    private val appointmentRepository: AppointmentRepository
) : ViewModel() {

    private val _appointmentState = MutableStateFlow(AppointmentState())
    val appointmentState: StateFlow<AppointmentState> = _appointmentState.asStateFlow()

    fun selectDoctor(doctor: Doctor) {
        _appointmentState.value = _appointmentState.value.copy(selectedDoctor = doctor)
    }

    fun selectDate(date: String) {
        _appointmentState.value = _appointmentState.value.copy(selectedDate = date)
    }

    fun selectTimeSlot(timeSlot: String) {
        _appointmentState.value = _appointmentState.value.copy(selectedTimeSlot = timeSlot)
    }

    fun updateIssue(issue: String) {
        _appointmentState.value = _appointmentState.value.copy(issue = issue)
    }

    fun bookAppointment() {
        viewModelScope.launch {
            val state = _appointmentState.value
            val doctor = state.selectedDoctor ?: return@launch
            val userId = authRepository.getCurrentUserId() ?: return@launch

            if (state.selectedDate.isEmpty() || state.selectedTimeSlot.isEmpty()) {
                _appointmentState.value = state.copy(error = "Please select date and time")
                return@launch
            }

            _appointmentState.value = state.copy(isLoading = true, error = null)

            val appointment = Appointment(
                doctorId = doctor.id,
                patientId = userId,
                date = state.selectedDate,
                timeSlot = state.selectedTimeSlot,
                issue = state.issue
            )

            appointmentRepository.bookAppointment(appointment).fold(
                onSuccess = {
                    _appointmentState.value = state.copy(
                        isLoading = false,
                        bookingSuccess = true
                    )
                },
                onFailure = { e ->
                    _appointmentState.value = state.copy(
                        isLoading = false,
                        error = e.message ?: "Booking failed"
                    )
                }
            )
        }
    }

    fun resetBooking() {
        _appointmentState.value = AppointmentState()
    }
}

// ==========================================
// VIEWMODEL FACTORIES
// ==========================================
class AuthViewModelFactory(
    private val authRepository: AuthRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return AuthViewModel(authRepository) as T
    }
}

class HomeViewModelFactory(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return HomeViewModel(authRepository, userRepository) as T
    }
}

class ProfileViewModelFactory(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return ProfileViewModel(authRepository, userRepository) as T
    }
}

class AppointmentViewModelFactory(
    private val authRepository: AuthRepository,
    private val appointmentRepository: AppointmentRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return AppointmentViewModel(authRepository, appointmentRepository) as T
    }
}

// ==========================================
// MAIN ACTIVITY
// ==========================================
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        FirebaseApp.initializeApp(this)

        setContent {
            OrthoProApp()
        }
    }
}

@Composable
fun OrthoProApp() {
    val navController = rememberNavController()
    val auth = FirebaseAuth.getInstance()
    val firestore = FirebaseFirestore.getInstance()

    val authRepo = remember { AuthRepositoryImpl(auth, firestore) }
    val userRepo = remember { UserRepositoryImpl(firestore) }
    val appointmentRepo = remember { AppointmentRepositoryImpl(firestore) }

    val startDestination = if (auth.currentUser != null) "home" else "login"

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF00668C),
            onPrimary = Color.White,
            secondary = Color(0xFF68CDD2),
            tertiary = Color(0xFFEFEFEF),
            background = Color(0xFFF8F9FA),
            surface = Color.White
        )
    ) {
        NavHost(navController = navController, startDestination = startDestination) {
            composable("login") {
                val viewModel: AuthViewModel = viewModel(
                    factory = AuthViewModelFactory(authRepo)
                )
                LoginScreen(navController, viewModel)
            }
            composable("register") {
                val viewModel: AuthViewModel = viewModel(
                    factory = AuthViewModelFactory(authRepo)
                )
                RegisterScreen(navController, viewModel)
            }
            composable("home") {
                val viewModel: HomeViewModel = viewModel(
                    factory = HomeViewModelFactory(authRepo, userRepo)
                )
                HomeScreen(navController, viewModel)
            }
            composable("profile") {
                val viewModel: ProfileViewModel = viewModel(
                    factory = ProfileViewModelFactory(authRepo, userRepo)
                )
                ProfileScreen(navController, viewModel)
            }
            composable("detail/{bundleId}") { backStackEntry ->
                val bundleId = backStackEntry.arguments?.getString("bundleId")
                val bundle = MockData.conditionBundles.find { it.id == bundleId }
                if (bundle != null) {
                    BundleDetailScreen(navController, bundle)
                }
            }
            composable("appointments") {
                val viewModel: AppointmentViewModel = viewModel(
                    factory = AppointmentViewModelFactory(authRepo, appointmentRepo)
                )
                AppointmentListScreen(navController, viewModel)
            }
            composable("book_appointment/{doctorId}") { backStackEntry ->
                val doctorId = backStackEntry.arguments?.getString("doctorId")
                val doctor = MockData.doctors.find { it.id == doctorId }
                val viewModel: AppointmentViewModel = viewModel(
                    factory = AppointmentViewModelFactory(authRepo, appointmentRepo)
                )
                if (doctor != null) {
                    LaunchedEffect(doctor) {
                        viewModel.selectDoctor(doctor)
                    }
                    BookAppointmentScreen(navController, viewModel)
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(navController: NavHostController, viewModel: ProfileViewModel) {

}

// ==========================================
// LOGIN SCREEN
// ==========================================
@Composable
fun LoginScreen(navController: NavController, viewModel: AuthViewModel) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val authState by viewModel.authState.collectAsState()

    LaunchedEffect(authState.isAuthenticated) {
        if (authState.isAuthenticated) {
            navController.navigate("home") {
                popUpTo("login") { inclusive = true }
            }
        }
    }

    LaunchedEffect(authState.error) {
        authState.error?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF00668C),
                        Color(0xFF68CDD2)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                shape = CircleShape,
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(8.dp)
            ) {
                Icon(
                    Icons.Default.HealthAndSafety,
                    contentDescription = null,
                    tint = Color(0xFF00668C),
                    modifier = Modifier
                        .padding(24.dp)
                        .size(64.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                "OrthoPro",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Text(
                "Your Orthopedic Companion",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 16.sp
            )

            Spacer(modifier = Modifier.height(48.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(8.dp)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        "Welcome Back",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF00668C)
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        leadingIcon = {
                            Icon(Icons.Default.Email, contentDescription = null)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        leadingIcon = {
                            Icon(Icons.Default.Lock, contentDescription = null)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (passwordVisible)
                            VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    if (passwordVisible) Icons.Default.Visibility
                                    else Icons.Default.VisibilityOff,
                                    contentDescription = null
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    Button(
                        onClick = {
                            if (email.isNotEmpty() && password.isNotEmpty()) {
                                viewModel.login(email, password)
                            } else {
                                Toast.makeText(
                                    context,
                                    "Please fill all fields",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        enabled = !authState.isLoading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF00668C)
                        )
                    ) {
                        if (authState.isLoading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        } else {
                            Text("Log In", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    TextButton(
                        onClick = { navController.navigate("register") },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("New User? Create Account", color = Color(0xFF00668C))
                    }
                }
            }
        }
    }
}

// ==========================================
// REGISTER SCREEN
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(navController: NavController, viewModel: AuthViewModel) {
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var dob by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val authState by viewModel.authState.collectAsState()

    val datePickerState = rememberDatePickerState()

    LaunchedEffect(authState.isAuthenticated) {
        if (authState.isAuthenticated) {
            navController.navigate("home") {
                popUpTo("login") { inclusive = true }
            }
        }
    }

    LaunchedEffect(authState.error) {
        authState.error?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
        }
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        dob = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(it))
                    }
                    showDatePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8F9FA))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF00668C),
                                Color(0xFF68CDD2)
                            )
                        )
                    )
                    .padding(24.dp)
            ) {
                IconButton(
                    onClick = { navController.popBackStack() },
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Create Account",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        "Join OrthoPro today",
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-32).dp)
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .align(Alignment.CenterHorizontally)
                            .clip(CircleShape)
                            .background(Color(0xFF00668C).copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = Color(0xFF00668C)
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = firstName,
                            onValueChange = { firstName = it },
                            label = { Text("First Name") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = lastName,
                            onValueChange = { lastName = it },
                            label = { Text("Last Name") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        leadingIcon = { Icon(Icons.Default.Email, null) },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone Number") },
                        leadingIcon = { Icon(Icons.Default.Phone, null) },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Box {
                        OutlinedTextField(
                            value = dob,
                            onValueChange = { },
                            label = { Text("Date of Birth") },
                            leadingIcon = { Icon(Icons.Default.CalendarToday, null) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = false,
                            colors = OutlinedTextFieldDefaults.colors(
                                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                                disabledBorderColor = MaterialTheme.colorScheme.outline,
                                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { showDatePicker = true }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        leadingIcon = { Icon(Icons.Default.Lock, null) },
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (passwordVisible)
                            VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    if (passwordVisible) Icons.Default.Visibility
                                    else Icons.Default.VisibilityOff,
                                    null
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = { Text("Confirm Password") },
                        leadingIcon = { Icon(Icons.Default.Lock, null) },
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (confirmPasswordVisible)
                            VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                Icon(
                                    if (confirmPasswordVisible) Icons.Default.Visibility
                                    else Icons.Default.VisibilityOff,
                                    null
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    Button(
                        onClick = {
                            when {
                                firstName.isEmpty() || lastName.isEmpty() ||
                                        email.isEmpty() || password.isEmpty() -> {
                                    Toast.makeText(
                                        context,
                                        "Please fill all required fields",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                password != confirmPassword -> {
                                    Toast.makeText(
                                        context,
                                        "Passwords do not match",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                else -> {
                                    val profile = UserProfile(
                                        firstName = firstName,
                                        lastName = lastName,
                                        email = email.trim(),
                                        phone = phone,
                                        dob = dob
                                    )
                                    viewModel.register(email, password, profile)
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        enabled = !authState.isLoading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF00668C)
                        )
                    ) {
                        if (authState.isLoading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Creating account...")
                        } else {
                            Text("Create Account", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    TextButton(
                        onClick = { navController.popBackStack() },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("Already have an account? Log In", color = Color(0xFF00668C))
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

// ==========================================
// HOME SCREEN
// ==========================================
@Composable
fun HomeScreen(navController: NavController, viewModel: HomeViewModel) {
    val homeState by viewModel.homeState.collectAsState()
    var showPersonalization by remember { mutableStateOf(true) }

    if (showPersonalization) {
        PersonalizationDialog(
            onDismiss = { showPersonalization = false },
            onRegionSelected = { region ->
                viewModel.selectRegion(region)
                showPersonalization = false
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                userName = homeState.userName,
                userPhoto = homeState.userPhoto,
                onProfileClick = { navController.navigate("profile") }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { navController.navigate("appointments") },
                containerColor = Color(0xFF00668C),
                contentColor = Color.White,
                icon = { Icon(Icons.Default.CalendarMonth, null) },
                text = { Text("Appointments") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "Where does it hurt?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
            )

            BodyMapSelector(homeState.selectedRegion) { region ->
                viewModel.selectRegion(region)
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (homeState.filteredBundles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.SearchOff,
                            null,
                            modifier = Modifier.size(64.dp),
                            tint = Color.Gray
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "No content found for ${homeState.selectedRegion}",
                            color = Color.Gray,
                            textAlign = TextAlign.Center
                        )
                        Text("Try selecting 'All' to see all content", color = Color.LightGray)
                    }
                }
            } else {
                val basics = homeState.filteredBundles.filter { it.type == "Basics" }
                if (basics.isNotEmpty()) {
                    ContentLane(
                        title = "Start Here (Basics)",
                        icon = Icons.Default.Info,
                        items = basics,
                        navController = navController
                    )
                }

                val treatments = homeState.filteredBundles.filter { it.type == "Treatment" }
                if (treatments.isNotEmpty()) {
                    ContentLane(
                        title = "Treatment Options",
                        icon = Icons.Default.MedicalServices,
                        items = treatments,
                        navController = navController
                    )
                }

                val videos = homeState.filteredBundles.filter { it.type == "Video" }
                if (videos.isNotEmpty()) {
                    ContentLane(
                        title = "Doctor Playlists",
                        icon = Icons.Default.PlayCircle,
                        items = videos,
                        navController = navController
                    )
                }
            }

            Spacer(modifier = Modifier.height(100.dp))
        }
    }
}

@Composable
fun TopAppBar(userName: String, userPhoto: String, onProfileClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    "ORTHO NAVIGATOR",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF00668C),
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Welcome, $userName",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            if (userPhoto.isNotEmpty()) {
                AsyncImage(
                    model = userPhoto,
                    contentDescription = "Profile",
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(2.dp, Color(0xFF00668C), CircleShape)
                        .clickable { onProfileClick() },
                    contentScale = ContentScale.Crop
                )
            } else {
                IconButton(onClick = onProfileClick) {
                    Icon(
                        Icons.Default.AccountCircle,
                        "Profile",
                        modifier = Modifier.size(40.dp),
                        tint = Color(0xFF00668C)
                    )
                }
            }
        }
    }
}
// ==========================================
// REMAINING UI COMPONENTS - Add to main file
// ==========================================

@Composable
fun BodyMapSelector(selected: String, onSelect: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val regions = listOf("All", "Neck", "Shoulder", "Back", "Hip", "Knee", "Ankle")
            items(regions) { region ->
                FilterChip(
                    selected = (region == selected),
                    onClick = { onSelect(region) },
                    label = { Text(region) },
                    leadingIcon = if (selected == region) {
                        { Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp)) }
                    } else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF00668C),
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(200.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD)),
            elevation = CardDefaults.cardElevation(2.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Hotspot(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = (-40).dp),
                    "Knee",
                    selected == "Knee"
                ) { onSelect("Knee") }

                Hotspot(
                    Modifier
                        .align(Alignment.TopStart)
                        .offset(x = 80.dp, y = 50.dp),
                    "Shoulder",
                    selected == "Shoulder"
                ) { onSelect("Shoulder") }

                Hotspot(
                    Modifier
                        .align(Alignment.Center)
                        .offset(y = (-10).dp),
                    "Back",
                    selected == "Back"
                ) { onSelect("Back") }

                Hotspot(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-80).dp, y = 50.dp),
                    "Shoulder",
                    selected == "Shoulder"
                ) { onSelect("Shoulder") }
            }
        }
    }
}

@Composable
fun Hotspot(modifier: Modifier, label: String, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        color = if (isSelected) Color(0xFFE53935) else Color(0xFF00668C),
        shadowElevation = if (isSelected) 8.dp else 4.dp
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                label,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ContentLane(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    items: List<ConditionBundle>,
    navController: NavController
) {
    Column(modifier = Modifier.padding(vertical = 16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = Color(0xFF00668C),
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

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
        modifier = Modifier
            .width(220.dp)
            .height(180.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .background(
                        when (item.type) {
                            "Basics" -> Brush.horizontalGradient(
                                colors = listOf(Color(0xFF4CAF50), Color(0xFF81C784))
                            )
                            "Treatment" -> Brush.horizontalGradient(
                                colors = listOf(Color(0xFF2196F3), Color(0xFF64B5F6))
                            )
                            else -> Brush.horizontalGradient(
                                colors = listOf(Color(0xFFF44336), Color(0xFFE57373))
                            )
                        }
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.3f)
                    ) {
                        Text(
                            item.region.first().toString(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(8.dp),
                            fontSize = 16.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        item.region.uppercase(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        color = Color.Black
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        item.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        maxLines = 2,
                        lineHeight = 16.sp
                    )
                }

                if (item.type == "Video") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.PlayCircle,
                            null,
                            tint = Color.Red,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            "Watch Now",
                            fontSize = 12.sp,
                            color = Color.Red,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PersonalizationDialog(onDismiss: () -> Unit, onRegionSelected: (String) -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.TouchApp,
                    null,
                    tint = Color(0xFF00668C),
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    "Quick Check-in",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Help us personalize your experience",
                    color = Color.Gray,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(32.dp))
                Text(
                    "Where is your main pain?",
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(16.dp))

                val regions = listOf("Knee", "Back", "Shoulder", "Ankle", "Hip", "Neck")
                regions.chunked(2).forEach { rowRegions ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowRegions.forEach { region ->
                            OutlinedButton(
                                onClick = { onRegionSelected(region) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(region)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                TextButton(onClick = { onRegionSelected("All") }) {
                    Text("Skip for now", color = Color.Gray)
                }
            }
        }
    }
}

// ==========================================
// BUNDLE DETAIL SCREEN
// ==========================================
@Composable
fun BundleDetailScreen(navController: NavController, bundle: ConditionBundle) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    Scaffold(
        bottomBar = {
            Surface(
                shadowElevation = 16.dp,
                color = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { navController.navigate("appointments") },
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth()
                        .height(56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF00668C)
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        Icons.Default.CalendarMonth,
                        null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Book Appointment", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF00668C),
                                Color(0xFF68CDD2)
                            )
                        )
                    )
            ) {
                IconButton(
                    onClick = { navController.popBackStack() },
                    modifier = Modifier
                        .padding(16.dp)
                        .align(Alignment.TopStart)
                ) {
                    Icon(
                        Icons.Default.ArrowBack,
                        "Back",
                        tint = Color.White
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(24.dp)
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            bundle.region.uppercase(),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            letterSpacing = 1.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        bundle.title,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Column(modifier = Modifier.padding(24.dp)) {
                if (bundle.videoUrl.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFFFFEBEE)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                try {
                                    uriHandler.openUri(bundle.videoUrl)
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        context,
                                        "Cannot open video link",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Color.Red.copy(alpha = 0.1f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.PlayCircle,
                                    null,
                                    tint = Color.Red,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    "Watch Doctor's Explainer",
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black
                                )
                                Text(
                                    "Tap to open playlist",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }

                if (bundle.type != "Video") {
                    SectionHeader("Overview")
                    Text(
                        bundle.overview,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.DarkGray,
                        lineHeight = 24.sp
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                }

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFFFF0F0)
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(2.dp, Color(0xFFFFCDD2)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Outlined.Warning,
                            "Warning",
                            tint = Color(0xFFE53935),
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                "When to Seek Immediate Care",
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE53935),
                                fontSize = 16.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                bundle.redFlags,
                                style = MaterialTheme.typography.bodyMedium,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                SectionHeader("Common Symptoms")
                Spacer(modifier = Modifier.height(12.dp))
                bundle.symptoms.forEach { symptom ->
                    SymptomItem(symptom)
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Spacer(modifier = Modifier.height(32.dp))

                SectionHeader("Treatment Options")
                Spacer(modifier = Modifier.height(12.dp))
                bundle.treatmentOptions.forEach { treatment ->
                    TreatmentItem(treatment)
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Spacer(modifier = Modifier.height(100.dp))
            }
        }
    }
}

@Composable
fun SectionHeader(title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(24.dp)
                .background(
                    Color(0xFF00668C),
                    RoundedCornerShape(2.dp)
                )
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun SymptomItem(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFF8F9FA)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF00668C))
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
fun TreatmentItem(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFE3F2FD)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.MedicalServices,
                null,
                tint = Color(0xFF00668C),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
// ==========================================
// PROFILE & APPOINTMENT SCREENS - Add to main file
// ==========================================

// PROFILE SCREEN
@Composable
fun ProfileScreen(navController: NavController, viewModel: ProfileViewModel) {
    val profileState by viewModel.profileState.collectAsState()

    Scaffold(
        topBar = {
            Surface(
                shadowElevation = 4.dp,
                color = Color.White
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                    Text(
                        "My Profile",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = {
                        viewModel.logout()
                        navController.navigate("login") {
                            popUpTo("home") { inclusive = true }
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, "Logout", tint = Color(0xFFE53935))
                    }
                }
            }
        }
    ) { padding ->
        when {
            profileState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color(0xFF00668C))
                }
            }
            profileState.profile != null -> {
                val profile = profileState.profile!!
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (profile.photoUrl.isNotEmpty()) {
                        AsyncImage(
                            model = profile.photoUrl,
                            contentDescription = "Profile Photo",
                            modifier = Modifier
                                .size(120.dp)
                                .clip(CircleShape)
                                .border(4.dp, Color(0xFF00668C), CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF00668C).copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.AccountCircle,
                                null,
                                modifier = Modifier.size(80.dp),
                                tint = Color(0xFF00668C)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        "${profile.firstName} ${profile.lastName}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        profile.email,
                        color = Color.Gray,
                        style = MaterialTheme.typography.bodyMedium
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(4.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Text(
                                "Personal Information",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF00668C)
                            )
                            Spacer(modifier = Modifier.height(20.dp))

                            ProfileInfoItem(
                                icon = Icons.Default.Email,
                                label = "Email",
                                value = profile.email
                            )

                            if (profile.phone.isNotEmpty()) {
                                ProfileInfoItem(
                                    icon = Icons.Default.Phone,
                                    label = "Phone Number",
                                    value = profile.phone
                                )
                            }

                            if (profile.dob.isNotEmpty()) {
                                ProfileInfoItem(
                                    icon = Icons.Default.CalendarToday,
                                    label = "Date of Birth",
                                    value = profile.dob
                                )
                            }

                            ProfileInfoItem(
                                icon = Icons.Default.Person,
                                label = "User ID",
                                value = profile.uid.take(10) + "...",
                                isLast = true
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    OutlinedButton(
                        onClick = {
                            viewModel.logout()
                            navController.navigate("login") {
                                popUpTo("home") { inclusive = true }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color(0xFFE53935)
                        ),
                        border = BorderStroke(2.dp, Color(0xFFE53935)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            Icons.Default.ExitToApp,
                            "Logout",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Log Out", fontWeight = FontWeight.Bold)
                    }
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.ErrorOutline,
                            null,
                            modifier = Modifier.size(64.dp),
                            tint = Color.Gray
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Unable to load profile", color = Color.Gray)
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { navController.popBackStack() }) {
                            Text("Go Back")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileInfoItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    isLast: Boolean = false
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF00668C).copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    null,
                    tint = Color(0xFF00668C),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    label,
                    fontSize = 12.sp,
                    color = Color.Gray,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    value,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal,
                    color = Color.Black
                )
            }
        }
        if (!isLast) {
            Divider(color = Color.LightGray.copy(alpha = 0.3f))
        }
    }
}

// ==========================================
// APPOINTMENT LIST SCREEN
// ==========================================
@Composable
fun AppointmentListScreen(navController: NavController, viewModel: AppointmentViewModel) {
    Scaffold(
        topBar = {
            Surface(
                shadowElevation = 4.dp,
                color = Color.White
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "Back")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Book Appointment",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF00668C),
                                Color(0xFF68CDD2)
                            )
                        )
                    )
                    .padding(24.dp)
            ) {
                Column {
                    Icon(
                        Icons.Default.MedicalServices,
                        null,
                        tint = Color.White,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "Select Your Doctor",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Choose from our orthopedic specialists",
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            MockData.doctors.forEach { doctor ->
                DoctorCard(doctor) {
                    navController.navigate("book_appointment/${doctor.id}")
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun DoctorCard(doctor: Doctor, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(4.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF00668C).copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Person,
                    null,
                    tint = Color(0xFF00668C),
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    doctor.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    doctor.specialization,
                    color = Color(0xFF00668C),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Star,
                        null,
                        tint = Color(0xFFFFC107),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "${doctor.rating}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        "${doctor.experience} exp",
                        fontSize = 13.sp,
                        color = Color.Gray
                    )
                }
            }

            Icon(
                Icons.Default.ArrowForward,
                null,
                tint = Color(0xFF00668C)
            )
        }
    }
}

// ==========================================
// BOOK APPOINTMENT SCREEN
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookAppointmentScreen(navController: NavController, viewModel: AppointmentViewModel) {
    val appointmentState by viewModel.appointmentState.collectAsState()
    val context = LocalContext.current
    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState()

    LaunchedEffect(appointmentState.bookingSuccess) {
        if (appointmentState.bookingSuccess) {
            Toast.makeText(
                context,
                "Appointment booked successfully!",
                Toast.LENGTH_LONG
            ).show()
            viewModel.resetBooking()
            navController.popBackStack("home", false)
        }
    }

    LaunchedEffect(appointmentState.error) {
        appointmentState.error?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
        }
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        val date = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                            .format(Date(it))
                        viewModel.selectDate(date)
                    }
                    showDatePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Scaffold(
        topBar = {
            Surface(
                shadowElevation = 4.dp,
                color = Color.White
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "Back")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Schedule Appointment",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                shadowElevation = 16.dp,
                color = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { viewModel.bookAppointment() },
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth()
                        .height(56.dp),
                    enabled = !appointmentState.isLoading &&
                            appointmentState.selectedDate.isNotEmpty() &&
                            appointmentState.selectedTimeSlot.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF00668C),
                        disabledContainerColor = Color.Gray
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (appointmentState.isLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Icon(Icons.Default.Check, null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Confirm Booking", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            appointmentState.selectedDoctor?.let { doctor ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFE3F2FD)
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF00668C)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Person,
                                null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                doctor.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            Text(
                                doctor.specialization,
                                color = Color(0xFF00668C),
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                "Select Date",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDatePicker = true },
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color.LightGray),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.CalendarToday,
                            null,
                            tint = Color(0xFF00668C)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            if (appointmentState.selectedDate.isEmpty())
                                "Choose a date"
                            else
                                appointmentState.selectedDate,
                            color = if (appointmentState.selectedDate.isEmpty())
                                Color.Gray else Color.Black
                        )
                    }
                    Icon(
                        Icons.Default.ArrowDropDown,
                        null,
                        tint = Color.Gray
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                "Select Time Slot",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))

            TimeSlotGrid(
                selectedSlot = appointmentState.selectedTimeSlot,
                onSlotSelected = { viewModel.selectTimeSlot(it) }
            )

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                "Describe Your Issue",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = appointmentState.issue,
                onValueChange = { viewModel.updateIssue(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                placeholder = { Text("Tell us about your pain or condition...") },
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF00668C),
                    unfocusedBorderColor = Color.LightGray
                )
            )

            Spacer(modifier = Modifier.height(100.dp))
        }
    }
}

@Composable
fun TimeSlotGrid(selectedSlot: String, onSlotSelected: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MockData.timeSlots.chunked(3).forEach { rowSlots ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowSlots.forEach { slot ->
                    TimeSlotChip(
                        slot = slot,
                        isSelected = selectedSlot == slot,
                        onSelect = { onSlotSelected(slot) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - rowSlots.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun TimeSlotChip(
    slot: String,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(56.dp)
            .clickable { onSelect() },
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) Color(0xFF00668C) else Color.White,
        border = BorderStroke(
            1.dp,
            if (isSelected) Color(0xFF00668C) else Color.LightGray
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Text(
                slot,
                color = if (isSelected) Color.White else Color.Black,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                fontSize = 14.sp
            )
        }
    }
}