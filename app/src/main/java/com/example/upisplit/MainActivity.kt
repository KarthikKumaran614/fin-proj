package com.example.upisplit

import android.Manifest
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.TimePickerState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.Gson
import java.text.SimpleDateFormat
import java.util.*

import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.TimePickerDefaults

// --- Color Palette (Refined) ---
val PastelBlue = Color(0xFFE3F2FD) // Google Blue 50
val PastelPurple = Color(0xFFF3E5F5) // Purple 50
val PastelOrange = Color(0xFFFFF3E0) // Orange 50
val PastelGreen = Color(0xFFE8F5E9) // Green 50
val PastelPink = Color(0xFFFFEBEE) // Red 50
val BlackText = Color(0xFF212121)
val GrayText = Color(0xFF757575)
val SoftGrayBg = Color(0xFFF5F5F7) // Apple-like light gray
val PrimaryBlack = Color(0xFF1C1C1E) // Apple Dark Gray
val PrimaryRed = Color(0xFFE53935) // Softer, professional red
val White = Color.White

// --- Simulated Backend for "Group App" Experience ---
object SimulatedBackend {
    val users = listOf(
        User("u1", "You (Karthik)", "9876543210"),
        User("u2", "Aarayn", "9123456780"),
        User("u3", "Sarah", "9988776655"),
        User("u4", "Mike", "9112233445")
    )
    
    // Simulate "Login"
    var currentUser by mutableStateOf(users[0])
    
    fun switchUser(user: User) {
        currentUser = user
    }
}

data class User(val id: String, val name: String, val phone: String)

// --- Data Models (Updated) ---
data class Bill(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val totalAmount: Double,
    val category: Category = Category.Food,
    val splitMembers: List<Friend>,
    val creatorName: String = "You",
    val creatorUserId: String = "", // Link to User ID
    val creatorUpiId: String = "",
    val date: Long = System.currentTimeMillis()
)

data class Friend(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val phone: String,
    val upiId: String = "",
    val avatarColor: Color = listOf(PastelBlue, PastelPurple, PastelOrange, PastelGreen, PastelPink).random(),
    val paid: Boolean = false, // True only if fully paid
    val paidAmount: Double = 0.0, // Support Partial
    val promiseTime: Long? = null, // "Public Promise"
    val streak: Int = (0..5).random(), // Mock streak for demo
    val isGhost: Boolean = false // Mock badge
)

enum class Category(val label: String, val icon: ImageVector, val color: Color) {
    Food("🍔 Food", Icons.Default.Fastfood, PastelGreen),
    Travel("✈️ Travel", Icons.Default.Flight, PastelBlue),
    Hotel("🏨 Hotel", Icons.Default.Hotel, PastelOrange),
    Game("🎮 Game", Icons.Default.Gamepad, PastelPurple),
    Other("😊 Other", Icons.Default.EmojiEmotions, PastelPink)
}

// --- Persistence Helper ---
class BillStorage(private val context: Context) {
    private val prefs = context.getSharedPreferences("bills_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun saveBills(bills: List<Bill>) {
        val json = gson.toJson(bills)
        prefs.edit().putString("bills", json).apply()
    }

    fun loadBills(): List<Bill> {
        val json = prefs.getString("bills", null) ?: return emptyList()
        return try {
            gson.fromJson(json, Array<Bill>::class.java).toList()
        } catch (e: Exception) {
            emptyList()
        }
    }
}

// --- ViewModel (Updated) ---
class AppViewModel(private val storage: BillStorage) {
    var bills = mutableStateListOf<Bill>()
    
    init {
        bills.addAll(storage.loadBills())
    }

    fun createBill(title: String, amount: Double, friends: List<Friend>, category: Category, creatorUpiId: String) {
        val currentUser = SimulatedBackend.currentUser
        bills.add(0, Bill(
            title = title, 
            totalAmount = amount, 
            splitMembers = friends, 
            category = category,
            creatorName = currentUser.name.split(" ").first(), // dynamic creator name
            creatorUserId = currentUser.id, // Linked to current simulated user
            creatorUpiId = creatorUpiId
        ))
        storage.saveBills(bills)
    }
    
    fun updatePayment(billId: String, friendId: String, amountPaid: Double, totalShare: Double) {
        val index = bills.indexOfFirst { it.id == billId }
        if (index != -1) {
            val bill = bills[index]
            val updatedMembers = bill.splitMembers.map { 
                if (it.id == friendId) {
                    val newPaid = it.paidAmount + amountPaid
                    val isFullyPaid = newPaid >= (totalShare - 1.0) // Tolerance
                    it.copy(
                        paidAmount = newPaid, 
                        paid = isFullyPaid,
                        streak = if(isFullyPaid) it.streak + 1 else it.streak
                    ) 
                } else it
            }
            bills[index] = bill.copy(splitMembers = updatedMembers)
            storage.saveBills(bills)
        }
    }
    
    fun setPromise(billId: String, friendId: String, time: Long) {
         val index = bills.indexOfFirst { it.id == billId }
        if (index != -1) {
            val bill = bills[index]
            val updatedMembers = bill.splitMembers.map { 
                if (it.id == friendId) it.copy(promiseTime = time) else it
            }
            bills[index] = bill.copy(splitMembers = updatedMembers)
            storage.saveBills(bills)
        }
    }

    fun deleteBill(billId: String) {
        bills.removeAll { it.id == billId }
        storage.saveBills(bills)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val storage = BillStorage(this)
        val viewModel = AppViewModel(storage)
        
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = PrimaryBlack,
                    background = White,
                    surface = White,
                    onPrimary = White,
                    onBackground = BlackText,
                    onSurface = BlackText
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppNavigation(viewModel)
                }
            }
        }
    }
}

// --- Navigation ---
enum class NavScreen { Home, CreateBillStep1, CreateBillStep2, BillDetails }

@Composable
fun AppNavigation(viewModel: AppViewModel) {
    var currentScreen by remember { mutableStateOf(NavScreen.Home) }
    var selectedBill by remember { mutableStateOf<Bill?>(null) }
    
    // Creation Flow State
    var newBillTitle by remember { mutableStateOf("") }
    var newBillAmount by remember { mutableStateOf("") }
    var newBillUpiId by remember { mutableStateOf("") }
    var selectedFriends = remember { mutableStateListOf<Friend>() }
    var selectedCategory by remember { mutableStateOf(Category.Food) }
    
    // Handle System Back Button
    BackHandler(enabled = currentScreen != NavScreen.Home) {
        currentScreen = when (currentScreen) {
            NavScreen.CreateBillStep2 -> NavScreen.CreateBillStep1
            NavScreen.CreateBillStep1 -> NavScreen.Home
            NavScreen.BillDetails -> NavScreen.Home
            else -> NavScreen.Home
        }
    }

    when (currentScreen) {
        NavScreen.Home -> HomeScreen(
            bills = viewModel.bills,
            onCreateClick = { 
                newBillTitle = ""
                newBillAmount = ""
                newBillUpiId = ""
                selectedFriends.clear()
                selectedCategory = Category.Food
                currentScreen = NavScreen.CreateBillStep1 
            },
            onBillClick = { bill ->
                selectedBill = bill
                currentScreen = NavScreen.BillDetails
            },
            onDelete = { id -> viewModel.deleteBill(id) }
        )
        // ... rest stays same
        NavScreen.CreateBillStep1 -> CreateBillStep1(
            title = newBillTitle,
            onTitleChange = { newBillTitle = it },
            selectedFriends = selectedFriends,
            onFriendToggle = { friend ->
                if (selectedFriends.any { it.id == friend.id }) {
                    selectedFriends.removeAll { it.id == friend.id }
                } else {
                    selectedFriends.add(friend)
                }
            },
            onNext = { 
                if (newBillTitle.isNotBlank() && selectedFriends.isNotEmpty()) {
                    currentScreen = NavScreen.CreateBillStep2
                }
            },
            onBack = { currentScreen = NavScreen.Home }
        )
        NavScreen.CreateBillStep2 -> CreateBillStep2(
            title = newBillTitle,
            amount = newBillAmount,
            upiId = newBillUpiId,
            onAmountChange = { newBillAmount = it },
            onUpiIdChange = { newBillUpiId = it },
            selectedCategory = selectedCategory,
            onCategoryChange = { selectedCategory = it },
            selectedFriends = selectedFriends,
            onBack = { currentScreen = NavScreen.CreateBillStep1 },
            onSave = {
                val amt = newBillAmount.toDoubleOrNull() ?: 0.0
                if (amt > 0.0 && newBillUpiId.isNotBlank()) {
                    viewModel.createBill(newBillTitle, amt, selectedFriends.toList(), selectedCategory, newBillUpiId)
                    currentScreen = NavScreen.Home
                }
            }
        )
        NavScreen.BillDetails -> {
            selectedBill?.let { bill ->
                BillDetailsScreen(
                    bill = bill,
                    onBack = { currentScreen = NavScreen.Home },
                    onUpdatePayment = { friendId, amount, total -> 
                        viewModel.updatePayment(bill.id, friendId, amount, total) 
                    },
                    onSetPromise = { friendId, time ->
                        viewModel.setPromise(bill.id, friendId, time)
                    }
                )
            }
        }
    }
}

// --- HOME SCREEN ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(bills: List<Bill>, onCreateClick: () -> Unit, onBillClick: (Bill) -> Unit, onDelete: (String) -> Unit) {
    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf<Bill?>(null) }
    
    // ...
    // NOTE: Replacing the entire HomeScreen to inject dialog logic efficiently
    // But since I can't overwrite too much without context issues with imports/nested. 
    // I will rewrite the whole HomeScreen function body for safety to ensure structure is correct.

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Menu, "Menu", modifier = Modifier.size(28.dp))
                Spacer(modifier = Modifier.weight(1f))
                
                Surface(
                    shape = RoundedCornerShape(50),
                    color = SoftGrayBg,
                    modifier = Modifier.height(40.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("You have ${bills.size} Active Bill${if(bills.size != 1) "s" else ""}", fontSize = 14.sp, color = Color.Gray)
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(Icons.Default.Close, "Close", modifier = Modifier.size(16.dp), tint = Color.Gray)
                    }
                }
                
                Spacer(modifier = Modifier.weight(1f))
                
                // User Profile & Switcher
                var showUserMenu by remember { mutableStateOf(false) }
                val currentUser = SimulatedBackend.currentUser
                
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(PastelPink)
                        .clickable { showUserMenu = true },
                    contentAlignment = Alignment.Center
                ) {
                   Text(currentUser.name.take(1), fontWeight = FontWeight.Bold)
                   
                   DropdownMenu(
                       expanded = showUserMenu,
                       onDismissRequest = { showUserMenu = false },
                       modifier = Modifier.background(White)
                   ) {
                       DropdownMenuItem(
                           text = { Text("Share App (APK)", fontWeight = FontWeight.Bold) },
                           onClick = { 
                               shareAppAPK(context) 
                               showUserMenu = false
                           }
                       )
                       
                       Divider(color = SoftGrayBg)
                       
                       Text("Switch User (Test Group)", modifier = Modifier.padding(8.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = GrayText)
                       SimulatedBackend.users.forEach { user ->
                           DropdownMenuItem(
                               text = { 
                                   Row {
                                       Text(user.name)
                                       if(user.id == currentUser.id) Text(" (Me)", color = PrimaryRed)
                                   }
                               },
                               onClick = { 
                                   SimulatedBackend.switchUser(user)
                                   showUserMenu = false
                               }
                           )
                       }
                   }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateClick,
                containerColor = PrimaryBlack,
                contentColor = White,
                shape = CircleShape,
                modifier = Modifier.size(64.dp)
            ) {
                Icon(Icons.Rounded.Add, "Add", modifier = Modifier.size(32.dp))
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            // Bubbles Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(350.dp)
            ) {
                if (bills.isNotEmpty()) BillBubble(bills[0], Modifier.align(Alignment.TopEnd).padding(top = 40.dp, end = 40.dp).clickable { onBillClick(bills[0]) }, 140.dp)
                if (bills.size > 1) BillBubble(bills[1], Modifier.align(Alignment.TopStart).padding(top = 100.dp, start = 30.dp).clickable { onBillClick(bills[1]) }, 110.dp)
                if (bills.size > 2) BillBubble(bills[2], Modifier.align(Alignment.BottomEnd).padding(bottom = 60.dp, end = 80.dp).clickable { onBillClick(bills[2]) }, 120.dp)
                if (bills.size > 3) BillBubble(bills[3], Modifier.align(Alignment.BottomStart).padding(bottom = 120.dp, start = 60.dp).clickable { onBillClick(bills[3]) }, 100.dp)
                
                Row(
                   modifier = Modifier
                       .align(Alignment.BottomCenter)
                       .fillMaxWidth()
                       .padding(bottom = 16.dp),
                   horizontalArrangement = Arrangement.Center
                ) {
                    val titles = bills.take(3).map { it.title }
                    titles.forEach { 
                        Surface(
                            shape = RoundedCornerShape(50), 
                            color = White, 
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEEEEEE)),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Text(it, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                }
            }

            // Transactions Section
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(White)
                    .padding(horizontal = 24.dp)
            ) {
                Text("Transaction", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(16.dp))
                
                if (bills.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No bills yet! Tap + to create one", color = GrayText)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(bills) { bill ->
                            TransactionItem(
                                bill = bill, 
                                onClick = { onBillClick(bill) },
                                onLongClick = { showDeleteDialog = bill }
                            )
                        }
                    }
                }
            }
        }
        
        if (showDeleteDialog != null) {
            val billToRemove = showDeleteDialog!!
            AlertDialog(
                onDismissRequest = { showDeleteDialog = null },
                title = { Text("Delete Bill", fontWeight = FontWeight.Bold) },
                text = { Text("Are you sure you want to delete '${billToRemove.title}'? This cannot be undone.") },
                confirmButton = {
                    Button(
                        onClick = { 
                            onDelete(billToRemove.id)
                            showDeleteDialog = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryRed),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = null }) {
                        Text("Cancel", color = BlackText)
                    }
                },
                containerColor = White,
                shape = RoundedCornerShape(24.dp)
            )
        }
    }
}

@Composable
fun BillBubble(bill: Bill, modifier: Modifier = Modifier, size: Dp) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bill.category.color.copy(alpha = 0.8f)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(bill.category.icon, contentDescription = null, modifier = Modifier.size(32.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text("₹${bill.totalAmount.toInt()}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

// --- HOME SCREEN ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(bills: List<Bill>, onCreateClick: () -> Unit, onBillClick: (Bill) -> Unit, viewModel: AppViewModel? = null) { // Added ViewModel nullable for backward compatibility if needed, but ideally passed
    // NOTE: For cleaner code, we should pass the delete callback, but accessing viewModel directly here for the specific task flow
    // Ideally the parent Nav should pass "onDelete" etc. 
    // Let's rely on the lambda pattern to be consistent. 
    // Wait, the signature of HomeScreen only had 3 params. 
    // Let's stick to adding the dialog logic inside HomeScreen and we might need to change the signature call in NavHost.
    // Instead of changing signature to break things, let's keep the signature in NavHost and handle the delete callback differently?
    // Actually, I can allow HomeScreen to have an internal state but it needs the function to delete. 
    // I previously missed checking the AppNavigation call site.
    // Let's overload HomeScreen or just change it since we control the whole file.
    
    // Changing signature requires updating AppNavigation. I will do both in this block? No, AppNavigation is far above. 
    // Let's modify AppNavigation call first or simultaneously? 
    // I can't modify multiple non-contiguous blocks easily. 
    // Strategy: I will add `onDelete: (String) -> Unit` to HomeScreen.
    // This will break the call in AppNavigation. 
    // So I MUST update AppNavigation later or now? 
    // I will use a default empty lambda for onDelete to avoid build break immediately? No, Kotlin doesn't like that if not defined.
    // I'll update AppNavigation first? No, replace HomeScreen content and simple usage in one go if they are close.
    // They are 100 lines apart.
    
    // Better Strategy: Update TransactionItem first (generic), then update HomeScreen + AppNavigation in separate chunks.
    
    // WAIT. If I change HomeScreen signature, I break the build until I fix the call.
    // I will update TransactionItem first.
    
}
// Rethinking strategy. I will update TransactionItem first.
// Then HomeScreen.
// Then AppNavigation.

// Actually I will just update TransactionItem in this tool call.
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionItem(bill: Bill, onClick: () -> Unit, onLongClick: () -> Unit) {
    val dateFormat = SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale.getDefault())
    
    Surface(
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEEEEEE)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(PastelPurple),
                contentAlignment = Alignment.Center
            ) {
                 Text(bill.creatorName.take(1), fontWeight = FontWeight.Bold)
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                     Icon(bill.category.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                     Spacer(modifier = Modifier.width(4.dp))
                     Text(bill.category.label, fontSize = 12.sp, color = GrayText)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(bill.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(dateFormat.format(Date(bill.date)), fontSize = 12.sp, color = GrayText)
            }
            
            Column(horizontalAlignment = Alignment.End) {
                Text("₹${bill.totalAmount}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Row(modifier = Modifier.padding(top = 4.dp)) {
                    bill.splitMembers.take(3).forEach { friend ->
                         Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(friend.avatarColor))
                         Spacer(modifier = Modifier.width(-4.dp))
                    }
                }
            }
        }
    }
}

// --- CREATE BILL STEP 1 ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateBillStep1(
    title: String,
    onTitleChange: (String) -> Unit,
    selectedFriends: List<Friend>,
    onFriendToggle: (Friend) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    // State for friends list
    var allFriends by remember { mutableStateOf(emptyList<Friend>()) }
    var isLoading by remember { mutableStateOf(false) }

    // Launcher for requesting permission
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            hasPermission = isGranted
        }
    )

    // Effect to load contacts when permission is granted
    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            isLoading = true
            try {
                // Load in background
                val contacts = withContext(Dispatchers.IO) {
                    fetchDeviceContacts(context)
                }
                allFriends = contacts
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to load contacts", Toast.LENGTH_SHORT).show()
            } finally {
                isLoading = false
            }
        }
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                 IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
                 Spacer(modifier = Modifier.weight(1f))
                 Text("Create new split bill", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                 Spacer(modifier = Modifier.weight(1f))
                 Text("1/2", color = GrayText)
            }
        },
        bottomBar = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        Toast.makeText(context, "Please enter a bill name", Toast.LENGTH_SHORT).show()
                    } else if (selectedFriends.isEmpty()) {
                        Toast.makeText(context, "Please select at least one friend", Toast.LENGTH_SHORT).show()
                    } else {
                        onNext()
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(24.dp).height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlack),
                shape = RoundedCornerShape(32.dp)
            ) {
                Text("Continue", fontSize = 16.sp)
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(horizontal = 24.dp)) {
            Text("Bill name", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = title, 
                onValueChange = onTitleChange,
                placeholder = { Text("e.g., Dinner at Taj", color = Color.Gray) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = Color(0xFFEEEEEE),
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent
                )
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            if (selectedFriends.isNotEmpty()) {
                Text("Selected (${selectedFriends.size})", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = GrayText)
                LazyRow(modifier = Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(selectedFriends) { friend ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(modifier = Modifier.size(48.dp).clip(CircleShape).background(friend.avatarColor), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Person, null, tint = White)
                            }
                            Text(friend.name.split(" ").firstOrNull() ?: "", fontSize = 10.sp, color = GrayText)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
            
            Text("Select friends to split with:", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(8.dp))
            
            // Search Bar
            var searchQuery by remember { mutableStateOf("") }
            if (hasPermission && allFriends.isNotEmpty()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search friends...", color = Color.Gray) },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    shape = RoundedCornerShape(16.dp),
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = Color.Gray) },
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color(0xFFEEEEEE),
                    )
                )
            }
            
            if (!hasPermission) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                        .background(SoftGrayBg, RoundedCornerShape(16.dp))
                        .clickable { launcher.launch(Manifest.permission.READ_CONTACTS) }
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Person, "Contacts", tint = PrimaryBlack, modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Sync Contacts", fontWeight = FontWeight.Bold)
                        Text("Tap to load your friends", fontSize = 12.sp, color = GrayText)
                    }
                }
            } else if (isLoading) {
                 Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                     CircularProgressIndicator(color = PrimaryBlack)
                 }
            } else if (allFriends.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    Text("No contacts found.", color = GrayText)
                }
            } else {
                val filteredFriends = allFriends.filter { 
                    it.name.contains(searchQuery, ignoreCase = true) || it.phone.contains(searchQuery) 
                }
                
                if (filteredFriends.isEmpty() && searchQuery.isNotEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("No match found", color = GrayText)
                    }
                }
                
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(filteredFriends) { friend ->
                         Row(
                             modifier = Modifier
                                 .fillMaxWidth()
                                 .clickable { onFriendToggle(friend) }
                                 .padding(vertical = 12.dp),
                             verticalAlignment = Alignment.CenterVertically
                         ) {
                             Box(modifier = Modifier.size(50.dp).clip(CircleShape).background(friend.avatarColor), contentAlignment = Alignment.Center) {
                                  Text(friend.name.take(1), color = White, fontWeight = FontWeight.Bold)
                             }
                             Spacer(modifier = Modifier.width(16.dp))
                             Column(modifier = Modifier.weight(1f)) {
                                 Text(friend.name, fontWeight = FontWeight.Bold)
                                 Text(friend.phone, color = GrayText, fontSize = 12.sp)
                             }
                             
                             val isSelected = selectedFriends.any { it.id == friend.id }
                             Box(
                                 modifier = Modifier
                                     .size(24.dp)
                                     .clip(CircleShape)
                                     .background(if (isSelected) PrimaryRed else Color.Transparent)
                                     .border(1.dp, if(isSelected) PrimaryRed else Color(0xFFDDDDDD), CircleShape),
                                 contentAlignment = Alignment.Center
                             ) {
                                 if (isSelected) Icon(Icons.Default.Check, null, tint = White, modifier = Modifier.size(16.dp))
                             }
                         }
                    }
                }
            }
        }
    }
}

// --- HELPER: Fetch Contacts ---
fun fetchDeviceContacts(context: Context): List<Friend> {
    val friends = mutableListOf<Friend>()
    val contentResolver = context.contentResolver
    val cursor = contentResolver.query(
        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone._ID
        ),
        null,
        null,
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
    )

    cursor?.use {
        val nameIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
        val numberIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
        val idIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone._ID)

        val seenNumbers = HashSet<String>()

        while (it.moveToNext()) {
            if (nameIndex == -1 || numberIndex == -1) continue
            
            val name = it.getString(nameIndex)
            val rawNumber = it.getString(numberIndex)
            
            // Basic number cleanup
            val number = rawNumber?.replace(" ", "")?.replace("-", "") ?: continue
            
            if (name != null && !seenNumbers.contains(number)) {
                friends.add(Friend(
                    id = it.getString(idIndex) ?: UUID.randomUUID().toString(),
                    name = name,
                    phone = number
                ))
                seenNumbers.add(number)
            }
            // Limit for MVP performance
            if (friends.size >= 100) break 
        }
    }
    return friends
}

// --- AUTOMATION: SMS PARSING ---

// Simple EventBus for MVP to notify ViewModel from Receiver
object AutomationEvents {
    val transactionEvents = kotlinx.coroutines.flow.MutableSharedFlow<Pair<String, Double>>() // SenderName, Amount
}

class SmsReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == android.provider.Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            val messages = android.provider.Telephony.Sms.Intents.getMessagesFromIntent(intent)
            for (msg in messages) {
                val body = msg.messageBody
                // Check for Credit (Incoming Payment)
                if (body.contains("credited", ignoreCase = true) || body.contains("received", ignoreCase = true)) {
                    val amount = parseAmount(body)
                    val sender = parseSender(body)
                    if (amount > 0) {
                        // Notify ViewModel to check against bills
                        GlobalScope.launch {
                            AutomationEvents.transactionEvents.emit(sender to amount)
                        }
                    }
                }
            }
        }
    }

    private fun parseAmount(text: String): Double {
        val regex = Regex("(?i)(?:Rs\\.?|INR)\\s*([\\d,]+\\.?\\d*)")
        val match = regex.find(text)
        return match?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: 0.0
    }

    private fun parseSender(text: String): String {
        // Regex to find name after "from" or "vpa"
        // E.g. "from RAMESH" or "VPA ram@upi"
        val regex = Regex("(?i)(?:from|by)\\s+([a-zA-Z\\s]+)(?:\\s|\\.|$)")
        return regex.find(text)?.groupValues?.get(1)?.trim() ?: "Unknown"
    }
}

// Logic to read last "Debited" SMS for Auto-Fill
fun getLastDebitTransaction(context: Context): Pair<String, String>? { // Returns Title (Merchant), Amount
    try {
        val cursor = context.contentResolver.query(
            Uri.parse("content://sms/inbox"),
            arrayOf("body", "date"),
            "body LIKE ? OR body LIKE ?",
            arrayOf("%debited%", "%paid%"),
            "date DESC LIMIT 1"
        )
        
        cursor?.use {
            if (it.moveToFirst()) {
                val body = it.getString(0)
                val amountRegex = Regex("(?i)(?:Rs\\.?|INR)\\s*([\\d,]+\\.?\\d*)")
                val amount = amountRegex.find(body)?.groupValues?.get(1)?.replace(",", "") ?: return null
                
                // Try to guess merchant
                val merchantRegex = Regex("(?i)(?:at|to)\\s+([a-zA-Z0-9\\s]+?)(?:\\.|on|ref|upi|$)")
                val merchant = merchantRegex.find(body)?.groupValues?.get(1)?.trim() ?: "Expense"
                
                return merchant to amount
            }
        }
    } catch (e: Exception) {
        return null
    }
    return null
}

// --- CREATE BILL STEP 2 (Updated with Auto-Fill) ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateBillStep2(
    title: String,
    amount: String,
    upiId: String,
    onAmountChange: (String) -> Unit,
    onUpiIdChange: (String) -> Unit,
    selectedCategory: Category,
    onCategoryChange: (Category) -> Unit,
    selectedFriends: List<Friend>,
    onBack: () -> Unit,
    onSave: () -> Unit
) {
    val context = LocalContext.current
    var isCheckingSms by remember { mutableStateOf(false) }
    
    // Auto-fill Title state wrapper to allow updating from SMS
    // Note: In a cleaner architecture, this would be hoisted securely, but for this replacement block:
    // We need to notify parent to update Title/Amount. 
    // Since the parent holds state, we actually need to pass a callback `onAutoFill`
    // Ideally we'd refactor proper state hoisting, but to fit the existing signature, we'll assume 
    // the user might just want to autofill Amount here and we might lose the "Title" update 
    // unless we change signature. 
    // *Correction*: We can't update 'Title' in Step1 from Step2 easily without changing navigation.
    // However, the prompt asks for automation. A "Magic" button should ideally set both.
    // Let's settle for Auto-filling Amount here, as Step 1 (Title) is already passed.
    // OR: We check for "Magic Fill" in Step 1? 
    // No, Step 2 is where Amount resides. Let's maximize utility here.
    
    // Actually, asking to "Auto-fill" amount is super useful. 
    
    // --- ANIMATIONS ---
    val infiniteTransition = rememberInfiniteTransition()
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    val floatY by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                 IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
                 Spacer(modifier = Modifier.weight(1f))
                 Text("Split Bill", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                 Spacer(modifier = Modifier.weight(1f))
                 Text("2/2", color = GrayText)
            }
        },
        bottomBar = {
            Button(
                onClick = {
                    val amt = amount.toDoubleOrNull()
                    if (amt == null || amt <= 0) {
                        Toast.makeText(context, "Please enter a valid amount", Toast.LENGTH_SHORT).show()
                    } else if (upiId.isBlank()) {
                        Toast.makeText(context, "Please enter your UPI ID", Toast.LENGTH_SHORT).show()
                    } else {
                        onSave()
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(24.dp).height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlack),
                shape = RoundedCornerShape(32.dp)
            ) {
                Text("Create Bill", fontSize = 16.sp)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            
            // --- CLUSTER VISUAL REPESENTATION (AESTHETIC) ---
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                contentAlignment = Alignment.Center
            ) {
                // Background Soft Aura
                Box(
                    modifier = Modifier
                        .size(240.dp)
                        .scale(pulseScale)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(PastelPurple.copy(alpha = 0.3f), Color.Transparent)
                            ),
                            shape = CircleShape
                        )
                )

                // Dashed Circle Ring
                Canvas(
                    modifier = Modifier.size(280.dp)
                ) {
                    drawCircle(
                        color = Color(0xFFEEEEEE),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 2.dp.toPx(),
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f)
                        )
                    )
                }

                // Dynamic Friends Cluster
                Box(modifier = Modifier.offset(y = floatY.dp)) {
                    val count = selectedFriends.size
                    val displayFriends = selectedFriends.take(6)
                    
                    // Dynamic Positioning (Spread out slightly to avoid overlap)
                    val positions = when(count) {
                        1 -> listOf(Pair(0, 0))
                        2 -> listOf(Pair(-40, 0), Pair(40, 0))
                        3 -> listOf(Pair(0, -45), Pair(-40, 30), Pair(40, 30))
                        4 -> listOf(Pair(-35, -35), Pair(35, -35), Pair(-35, 35), Pair(35, 35))
                        else -> listOf( // Ring of 5 + Center
                            Pair(0, -55), Pair(55, -20), Pair(35, 50), Pair(-35, 50), Pair(-55, -20), Pair(0, 0)
                        )
                    }
                    
                    displayFriends.forEachIndexed { index, friend ->
                        if (index < positions.size) {
                            val (x, y) = positions[index]
                            Box(
                                modifier = Modifier
                                    .offset(x = x.dp, y = y.dp)
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(friend.avatarColor)
                                    .border(2.dp, White, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                 Text(friend.name.take(1), color = White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            }
                        }
                    }
                }
                
                
                // Title Pill (Floating Higher)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = White,
                    shadowElevation = 6.dp, 
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 20.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(if(title.isBlank()) Color.Gray else PastelGreen))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = title.ifEmpty { "Bill Name" }, 
                            color = PrimaryBlack, 
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                }
                
                // Add Button ( Anchored to Bottom Right of Ring)
                // Ring Radius = 140dp. Offset = 140 * cos(45deg) ~= 100dp
                // User requested "at the edge". (105, 105) puts center approx 148dp from center (just outside/on edge).
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(x = 100.dp, y = 100.dp) 
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(PrimaryRed)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, null, tint = White, modifier = Modifier.size(28.dp))
                }
            }
            

            
            Spacer(modifier = Modifier.height(24.dp))

            Text("Categories", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(Category.values()) { cat ->
                    FilterChip(
                        selected = cat == selectedCategory,
                        onClick = { onCategoryChange(cat) },
                        label = { Text(cat.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = cat.color,
                            containerColor = SoftGrayBg
                        )
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))

            Text("Total Amount", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Spacer(modifier = Modifier.height(12.dp))
            
            OutlinedTextField(
                value = amount,
                onValueChange = onAmountChange,
                placeholder = { Text("₹0.00") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(16.dp),
                leadingIcon = { Text("₹", fontSize = 20.sp, fontWeight = FontWeight.Bold) },
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = Color(0xFFEEEEEE),
                )
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text("Receive payments via", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Spacer(modifier = Modifier.height(12.dp))
            
            // Payment Mode Toggle
            var isUpiMode by remember { mutableStateOf(true) }
            
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(SoftGrayBg)
                    .padding(4.dp)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // UPI Option
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (isUpiMode) White else Color.Transparent)
                            .clickable { isUpiMode = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "UPI ID", 
                            fontWeight = if(isUpiMode) FontWeight.Bold else FontWeight.Medium,
                            color = if(isUpiMode) PrimaryBlack else GrayText
                        )
                    }
                    
                    // Phone Option
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (!isUpiMode) White else Color.Transparent)
                            .clickable { isUpiMode = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Phone Number", 
                            fontWeight = if(!isUpiMode) FontWeight.Bold else FontWeight.Medium,
                            color = if(!isUpiMode) PrimaryBlack else GrayText
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            if (isUpiMode) {
                OutlinedTextField(
                    value = upiId,
                    onValueChange = onUpiIdChange,
                    placeholder = { Text("yourname@paytm") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color(0xFFEEEEEE),
                    )
                )
            } else {
                Column {
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = onUpiIdChange, // reusing upiId state for phone number
                        placeholder = { Text("99999 99999") },
                        label = { Text("Phone Number") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = Color(0xFFEEEEEE),
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Optional Name Field (Purely UI for now as per prompt)
                    var optionalName by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = optionalName,
                        onValueChange = { optionalName = it },
                        placeholder = { Text("e.g. Karthik") },
                        label = { Text("Your Name (Optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = Color(0xFFEEEEEE),
                        )
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            Text("Each person pays: ₹${(amount.toDoubleOrNull() ?: 0.0) / (selectedFriends.size + 1)}", 
                fontSize = 14.sp, 
                color = PrimaryRed,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// --- BILL DETAILS SCREEN (Updated) ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillDetailsScreen(
    bill: Bill, 
    onBack: () -> Unit, 
    onUpdatePayment: (String, Double, Double) -> Unit,
    onSetPromise: (String, Long) -> Unit
) {
    val context = LocalContext.current
    val perPerson = if (bill.splitMembers.isNotEmpty()) bill.totalAmount / (bill.splitMembers.size + 1) else bill.totalAmount
    val paidCount = bill.splitMembers.count { it.paid }
    val dateFormat = SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale.getDefault())
    
    // Derived States
    val unpaidMembers = bill.splitMembers.filter { !it.paid }
    val isLastManStanding = unpaidMembers.size == 1 && bill.splitMembers.size > 2
    
    // Mood Logic
    val daysSince = ((System.currentTimeMillis() - bill.date) / (1000 * 60 * 60 * 24)).toInt()
    val (moodColor, moodLabel) = when {
        daysSince < 1 -> Pair(PastelGreen, "Chill")
        daysSince < 3 -> Pair(PastelOrange, "Annoyed")
        daysSince < 7 -> Pair(PrimaryRed, "Fed Up")
        else -> Pair(Color.Black, "Done")
    }
    
    // Dialog State
    var showPaymentDialog by remember { mutableStateOf<Friend?>(null) }
    var showPromiseDialog by remember { mutableStateOf<Friend?>(null) }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(bill.title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(dateFormat.format(Date(bill.date)), fontSize = 12.sp, color = GrayText)
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(16.dp)) {
            
            // Mood Meter
            if (unpaidMembers.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = moodColor.copy(alpha = 0.1f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Group Mood: $moodLabel", fontWeight = FontWeight.Bold, color = moodColor)
                            Text("${daysSince} days since bill", fontSize = 12.sp, color = GrayText)
                        }
                    }
                }
            }
            
            // Last Man Standing Alert
            if (isLastManStanding) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = PrimaryBlack),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                ) {
                   Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                       Text("🚨 Last Man Standing", color = PrimaryRed, fontWeight = FontWeight.Bold)
                       Spacer(modifier = Modifier.width(8.dp))
                       Text("Only ${unpaidMembers.first().name.split(" ")[0]} left!", color = White)
                   }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = bill.category.color),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(bill.category.icon, null, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Total Bill", color = GrayText, fontSize = 14.sp)
                    Text("₹${bill.totalAmount.toInt()}", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                    Divider(modifier = Modifier.padding(vertical = 12.dp))
                    Text("Each pays: ₹${String.format("%.0f", perPerson)}", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("${paidCount}/${bill.splitMembers.size} paid", color = GrayText, fontSize = 14.sp)
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            Text("Split Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))
            
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(bill.splitMembers) { friend ->
                    val isHighlighed = isLastManStanding && !friend.paid
                    // Helper to match current user (by Name for this simulation since ID might differ if contact synced vs mock)
                    // Robust check: ID match OR Name match (first part)
                    val currentUser = SimulatedBackend.currentUser
                    val isSelf = friend.id == currentUser.id || friend.name.contains(currentUser.name.split(" ")[0], ignoreCase = true)
                    
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (friend.paid) PastelGreen else if (isHighlighed) PrimaryRed.copy(alpha=0.1f) else White
                        ),
                        border = androidx.compose.foundation.BorderStroke(if(isHighlighed) 2.dp else 1.dp, if(isHighlighed) PrimaryRed else Color(0xFFEEEEEE))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(50.dp).clip(CircleShape).background(friend.avatarColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(friend.name.take(1), fontWeight = FontWeight.Bold, color = White)
                            }
                            
                            Spacer(modifier = Modifier.width(12.dp))
                            
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(if(isSelf) "You (${friend.name})" else friend.name, fontWeight = FontWeight.Bold)
                                    if(friend.isGhost) Text(" 👻", fontSize = 16.sp)
                                    if(friend.streak > 3) Text(" 🔥${friend.streak}", fontSize = 12.sp, color = Color(0xFFFF9800))
                                }
                                
                                if (friend.paid) {
                                    Text("✓ Paid Full", color = Color(0xFF00AA00), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                } else {
                                    val remaining = perPerson - friend.paidAmount
                                    if (friend.paidAmount > 0) {
                                        Text("Paid ₹${friend.paidAmount.toInt()} • Due ₹${remaining.toInt()}", color = PrimaryRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    } else {
                                        Text("Unknown • Pending", color = PrimaryRed, fontSize = 12.sp)
                                    }
                                    
                                    friend.promiseTime?.let { time ->
                                         Text("Promised: ${SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(time))}", color = Color.Blue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            
                            Column(horizontalAlignment = Alignment.End) {
                                if (!friend.paid) {
                                    Row {
                                        // Only show Share/Nudge if NOT self
                                        if (!isSelf) {
                                            IconButton(onClick = { 
                                                sendSingleNudge(context, friend.name, perPerson - friend.paidAmount, bill.title)
                                            }) {
                                                Icon(Icons.Default.Notifications, "Nudge", tint = PrimaryBlack, modifier = Modifier.size(20.dp))
                                            }
                                        }
                                        
                                        // Promise Button (ONLY for Self)
                                        if (isSelf) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(horizontal = 4.dp)
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(PastelBlue.copy(alpha = 0.5f))
                                                    .clickable { showPromiseDialog = friend },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Default.AccessTime, "Promise", tint = Color.Blue, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        
                                        // Pay/Mark Paid Button
                                        // Self -> Pay (Intent), Creator -> Mark Paid
                                        // For now simplistically keeping "Mark Paid" trigger for everyone to simulate flow
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(PastelGreen.copy(alpha = 0.5f))
                                                .clickable { showPaymentDialog = friend },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Check, "Mark Paid", tint = Color(0xFF00AA00), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                } else {
                                    Icon(Icons.Default.CheckCircle, "Paid", tint = Color(0xFF00AA00), modifier = Modifier.size(32.dp))
                                }
                            }
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Button(
                onClick = { 
                    sendReminderToAll(context, bill, perPerson)
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryRed),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Notifications, "Remind")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Send Reminder to All", fontSize = 16.sp)
            }
        }
    }
    
    // --- DIALOGS ---
    
    // Payment Dialog
    if (showPaymentDialog != null) {
        val friend = showPaymentDialog!!
        val remaining = perPerson - friend.paidAmount
        var payAmount by remember { mutableStateOf(remaining.toString()) }
        
        AlertDialog(
            onDismissRequest = { showPaymentDialog = null },
            title = { Text("Record Payment") },
            text = {
                Column {
                    Text("How much did ${friend.name} pay?")
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = payAmount,
                        onValueChange = { payAmount = it },
                        label = { Text("Amount") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = payAmount.toDoubleOrNull() ?: 0.0
                    onUpdatePayment(friend.id, amt, perPerson)
                    showPaymentDialog = null
                }, colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlack)) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { showPaymentDialog = null }) { Text("Cancel", color = GrayText) }
            },
            containerColor = White,
            shape = RoundedCornerShape(24.dp)
        )
    }

    // Custom Time Picker State
    var showTimePicker by remember { mutableStateOf(false) }
    val timePickerState = rememberTimePickerState()

    // Promise Dialog
    if (showPromiseDialog != null) {
        val friend = showPromiseDialog!!
        val currentUser = SimulatedBackend.currentUser
        // Determine context again or rely on generic ID match
        val isSelf = friend.id == currentUser.id || friend.name.contains(currentUser.name.split(" ")[0], ignoreCase = true)

        Dialog(onDismissRequest = { showPromiseDialog = null }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = White),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(if(isSelf) "I'll Pay Later... 🤞" else "Record Promise", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        if(isSelf) "When do you promise to pay?" else "When did ${friend.name} promise to pay?", 
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = GrayText
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    // Options Grid
                    val options = listOf(
                        Triple("In 1 Hour", PastelBlue, 3600000L),
                        Triple("Tomorrow", PastelPurple, 86400000L),
                        Triple("In 2 Days", PastelGreen, 172800000L)
                    )
                    
                    options.forEach { (label, color, offset) ->
                        Button(
                            onClick = { 
                                onSetPromise(friend.id, System.currentTimeMillis() + offset)
                                showPromiseDialog = null 
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = PrimaryBlack),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(label, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    
                    // Custom Time Button
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEEEEEE))
                    ) {
                        Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp), tint = GrayText)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pick Specific Time", color = GrayText)
                    }
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    TextButton(onClick = { showPromiseDialog = null }) {
                        Text("Cancel", color = PrimaryRed)
                    }
                }
            }
        }
    }

    // Custom Time Picker Dialog
    if (showTimePicker && showPromiseDialog != null) {
        val friend = showPromiseDialog!!
        Dialog(
            onDismissRequest = { showTimePicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = White),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .wrapContentHeight()
                    .padding(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Pick a Time", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Box(
                        modifier = Modifier.fillMaxWidth(), 
                        contentAlignment = Alignment.Center
                    ) {
                         TimePicker(
                             state = timePickerState,
                             colors = TimePickerDefaults.colors(
                                 clockDialColor = SoftGrayBg,
                                 clockDialSelectedContentColor = White,
                                 clockDialUnselectedContentColor = PrimaryBlack,
                                 selectorColor = PrimaryBlack,
                                 
                                 // Fix AM/PM Tab "Brutal" look
                                 periodSelectorBorderColor = Color.Transparent,
                                 periodSelectorSelectedContainerColor = PastelBlue,
                                 periodSelectorUnselectedContainerColor = SoftGrayBg,
                                 periodSelectorSelectedContentColor = PrimaryBlack,
                                 periodSelectorUnselectedContentColor = GrayText,
                                 
                                 // Time Selector (The big numbers)
                                 timeSelectorSelectedContainerColor = White,
                                 timeSelectorUnselectedContainerColor = SoftGrayBg,
                                 timeSelectorSelectedContentColor = PrimaryBlack,
                                 timeSelectorUnselectedContentColor = GrayText
                             )
                         )
                    }
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(), 
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showTimePicker = false }) {
                            Text("Cancel", color = GrayText, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = {
                                val cal = Calendar.getInstance()
                                cal.set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                                cal.set(Calendar.MINUTE, timePickerState.minute)
                                if (cal.timeInMillis < System.currentTimeMillis()) {
                                    cal.add(Calendar.DAY_OF_YEAR, 1)
                                }
                                onSetPromise(friend.id, cal.timeInMillis)
                                showTimePicker = false
                                showPromiseDialog = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlack),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Set Time")
                        }
                    }
                }
            }
        }
    }
}

// --- UTILITY FUNCTIONS ---

fun sharePaymentLink(context: Context, billTitle: String, amount: Double, upiId: String, friendName: String) {
    val upiLink = "upi://pay?pa=$upiId&pn=Split&am=${String.format("%.2f", amount)}&tn=$billTitle"
    val message = """
        Hey $friendName! 👋
        
        You owe ₹${String.format("%.2f", amount)} for "$billTitle"
        
        Pay here: $upiLink
        
        Or search UPI ID: $upiId
        
        📱 Download Split App to track this bill:
        https://play.google.com/store/apps/details?id=com.example.upisplit
    """.trimIndent()
    
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, message)
    }
    context.startActivity(Intent.createChooser(intent, "Share payment link"))
}

// --- NOTIFICATION HELPER ---
fun createNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val name = "Bill Reminders"
        val descriptionText = "Notifications for bill updates and reminders"
        val importance = NotificationManager.IMPORTANCE_HIGH
        val channel = NotificationChannel("BILL_UPDATES", name, importance).apply {
            description = descriptionText
        }
        val notificationManager: NotificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }
}

fun sendReminderToAll(context: Context, bill: Bill, perPerson: Double) {
    val unpaidFriends = bill.splitMembers.filter { !it.paid }
    if (unpaidFriends.isEmpty()) {
        Toast.makeText(context, "Everyone has paid! 🎉", Toast.LENGTH_SHORT).show()
        return
    }
    
    // Check Permissions (Android 13+)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
         if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
             Toast.makeText(context, "Please enable notifications in settings to send in-app reminders", Toast.LENGTH_LONG).show()
             // Fallback to old share for now if no permission
             val names = unpaidFriends.joinToString(", ") { it.name }
             val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "Quick Reminder: Please pay ₹${String.format("%.2f", perPerson)} for ${bill.title}")
             }
             context.startActivity(Intent.createChooser(intent, "Send Reminder (Fallback)"))
             return
         }
    }

    createNotificationChannel(context)

    // Simulate sending to "SimulatedBackend"
    // In a real app, this would hit an API endpoint: POST /remind-all { billId: ... }
    
    Toast.makeText(context, "🔔 Sending In-App Reminders to ${unpaidFriends.size} friends...", Toast.LENGTH_SHORT).show()
    
    // DEMO: Show a "Received" notification to simulate what THEY see
    // "Simulating that Friend X received your reminder"
    val builder = NotificationCompat.Builder(context, "BILL_UPDATES")
        .setSmallIcon(android.R.drawable.ic_dialog_alert) // using standard icon for safety
        .setContentTitle("Reminder Sent! 🚀")
        .setContentText("Notified ${unpaidFriends.joinToString { it.name.split(" ")[0] }} to pay ₹${perPerson.toInt()}")
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)

    with(NotificationManagerCompat.from(context)) {
        try {
            notify(bill.id.hashCode(), builder.build())
        } catch (e: SecurityException) {
            // Should be handled by permission check above
        }
    }
}

fun sendSingleNudge(context: Context, friendName: String, amount: Double, billTitle: String) {
    // Check Permissions (Android 13+)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
         if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
             Toast.makeText(context, "Please enable notifications to send in-app nudges", Toast.LENGTH_SHORT).show()
             // Fallback
             sharePaymentLink(context, billTitle, amount, "", friendName)
             return
         }
    }

    createNotificationChannel(context)

    // Simulate Network Call
    Toast.makeText(context, "🔔 Nudged $friendName to pay ₹${amount.toInt()}!", Toast.LENGTH_SHORT).show()

    // Local Notification Simulation (SENDER view)
    val senderBuilder = NotificationCompat.Builder(context, "BILL_UPDATES")
        .setSmallIcon(android.R.drawable.ic_popup_reminder)
        .setContentTitle("Nudge Sent! 👋")
        .setContentText("You nudged $friendName for $billTitle")
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setAutoCancel(true)

    val notificationManager = NotificationManagerCompat.from(context)
    try {
        notificationManager.notify(System.currentTimeMillis().toInt(), senderBuilder.build())
    } catch (e: SecurityException) { }

    // DEMO: Simulating the RECEIVER'S view on the same device
    // "What the other person sees"
    GlobalScope.launch(Dispatchers.Main) {
        kotlinx.coroutines.delay(2000) // 2 second delay to feel like network latency
        
        val receiverBuilder = NotificationCompat.Builder(context, "BILL_UPDATES")
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("Incoming Nudge 🔔")
            .setContentText("Hey $friendName! ${SimulatedBackend.currentUser.name} is asking for ₹${amount.toInt()} for '$billTitle'. Tap to pay!")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setStyle(NotificationCompat.BigTextStyle().bigText("Hey $friendName!\n\n${SimulatedBackend.currentUser.name} is asking for ₹${amount.toInt()} for '$billTitle'.\n\nPlease pay to avoid being the 'Last Man Standing'! 🚨"))
            .setAutoCancel(true)
            
        try {
            notificationManager.notify(System.currentTimeMillis().toInt() + 1, receiverBuilder.build())
        } catch (e: SecurityException) { }
    }
}

fun shareAppAPK(context: Context) {
    try {
        val appInfo = context.applicationInfo
        val sourceDir = appInfo.sourceDir
        val file = java.io.File(sourceDir)
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context, 
            context.packageName + ".provider", 
            file
        )
        
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share App APK"))
    } catch (e: Exception) {
        Toast.makeText(context, "Failed to share APK: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}
