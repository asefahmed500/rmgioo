package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.CrmViewModel
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val viewModel: CrmViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainAppContent(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppContent(viewModel: CrmViewModel) {
    val isOnboardingCompleted by viewModel.isOnboardingCompleted.collectAsState()
    val currentUserRole by viewModel.currentUserRole.collectAsState()
    val currentUserName by viewModel.currentUserName.collectAsState()

    if (!isOnboardingCompleted) {
        OnboardingScreen(viewModel = viewModel)
    } else if (currentUserRole == null) {
        LoginPortalScreen(viewModel = viewModel)
    } else {
        var activeBottomTab by remember { mutableStateOf("Dashboard") } // "Dashboard", "Create Order", "Alerts", "Analytics"

        val selectedOrderId by viewModel.selectedOrderId.collectAsState()
        val selectedSampleIdForTracking by viewModel.selectedSampleIdForTracking.collectAsState()
        val isOnline by viewModel.isOnline.collectAsState()
        val syncToast by viewModel.syncToast.collectAsState()
        val orders by viewModel.ordersList.collectAsState()

        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()

        val canCreateOrder = currentUserRole == "Admin" || currentUserRole == "SalesExec"
        val canViewAlerts = currentUserRole != "Buyer"
        val canViewAnalytics = currentUserRole == "Admin" || currentUserRole == "SalesExec"

        // Ensure active bottom tab is safe
        LaunchedEffect(currentUserRole) {
            if (activeBottomTab == "Create Order" && !canCreateOrder) {
                activeBottomTab = "Dashboard"
            }
            if (activeBottomTab == "Alerts" && !canViewAlerts) {
                activeBottomTab = "Dashboard"
            }
            if (activeBottomTab == "Analytics" && !canViewAnalytics) {
                activeBottomTab = "Dashboard"
            }
        }

        // Trigger compliance alerts loading on load
        LaunchedEffect(orders) {
            viewModel.refreshDashboardAlerts()
        }

        // Trigger sync status notifications when a synchronization occurs
        LaunchedEffect(syncToast) {
            syncToast?.let {
                snackbarHostState.showSnackbar(it)
                viewModel.dismissToast()
            }
        }

        if (selectedSampleIdForTracking != null) {
            BuyerTrackingPortalScreen(
                viewModel = viewModel,
                sampleId = selectedSampleIdForTracking!!,
                onBack = { viewModel.selectedSampleIdForTracking.value = null }
            )
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // User Profile/Initials Badge mapping dynamically based on roles
                                val initials = currentUserName?.split(" ")?.joinToString("") { it.take(1) }?.take(2)?.uppercase() ?: "AD"
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE8E2D9))
                                        .border(1.dp, Color(0xFFD1C9BC), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        initials,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF5B5446)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = currentUserName ?: "rmgio",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "Role: ${currentUserRole ?: "Admin"}", // Realized beautifully as defined in Bento Grid Spec
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF7E7767)
                                    )
                                }
                            }
                        },
                        actions = {
                            // Online / Offline synchronization switch widget (Module G)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .background(
                                        if (isOnline) Color(0xFF22C55E).copy(alpha = 0.1f) else Color(0xFFF97316).copy(alpha = 0.1f),
                                        RoundedCornerShape(20.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (isOnline) Color(0xFF22C55E).copy(alpha = 0.3f) else Color(0xFFF97316).copy(alpha = 0.3f),
                                        RoundedCornerShape(20.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isOnline) Icons.Default.CloudQueue else Icons.Default.CloudOff,
                                    contentDescription = "Sync State",
                                    tint = if (isOnline) Color(0xFF16A34A) else Color(0xFFEA580C),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = if (isOnline) "ON" else "OFF",
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isOnline) Color(0xFF16A34A) else Color(0xFFEA580C)
                                )
                                Switch(
                                    checked = isOnline,
                                    onCheckedChange = { viewModel.toggleNetworkSim() },
                                    modifier = Modifier
                                        .scale(0.5f)
                                        .testTag("sim_network_switch")
                                )
                            }
                            
                            Spacer(modifier = Modifier.width(4.dp))

                            // Interactive user logout button
                            IconButton(
                                onClick = { viewModel.logout() },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("app_logout_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Logout,
                                    contentDescription = "Sign Out / Switch Role",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                bottomBar = {
                    if (selectedOrderId == null) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.primaryContainer, // Rich #F3EFE7 matching Bento Nav
                            contentColor = MaterialTheme.colorScheme.primary,
                            tonalElevation = 0.dp,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .border(width = 1.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                                .testTag("app_navigation_bar")
                        ) {
                            NavigationBarItem(
                                selected = activeBottomTab == "Dashboard",
                                onClick = { activeBottomTab = "Dashboard" },
                                icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
                                label = { Text("Home", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.onBackground,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                                    unselectedTextColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                                )
                            )
                            if (canCreateOrder) {
                                NavigationBarItem(
                                    selected = activeBottomTab == "Create Order",
                                    onClick = { activeBottomTab = "Create Order" },
                                    icon = { Icon(Icons.Default.AddBox, contentDescription = "Add Order") },
                                    label = { Text("New Order", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.onBackground,
                                        indicatorColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                                        unselectedTextColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                                    )
                                )
                            }
                            if (canViewAlerts) {
                                NavigationBarItem(
                                    selected = activeBottomTab == "Alerts",
                                    onClick = { activeBottomTab = "Alerts" },
                                    icon = { Icon(Icons.Default.NotificationsActive, contentDescription = "Alerts") },
                                    label = { Text("Alerts", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.onBackground,
                                        indicatorColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                                        unselectedTextColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                                    )
                                )
                            }
                            if (canViewAnalytics) {
                                NavigationBarItem(
                                    selected = activeBottomTab == "Analytics",
                                    onClick = { activeBottomTab = "Analytics" },
                                    icon = { Icon(Icons.Default.BarChart, contentDescription = "Analytics") },
                                    label = { Text("Analytics", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.onBackground,
                                        indicatorColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                                        unselectedTextColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (selectedOrderId != null) {
                        OrderDetailScreen(
                            viewModel = viewModel,
                            onBack = { viewModel.selectOrder(null) }
                        )
                    } else {
                        when (activeBottomTab) {
                            "Dashboard" -> DashboardScreen(
                                viewModel = viewModel,
                                onOrderClick = { order -> viewModel.selectOrder(order.id) }
                            )
                            "Create Order" -> CreateOrderScreen(
                                viewModel = viewModel,
                                onSuccess = { activeBottomTab = "Dashboard" }
                            )
                            "Alerts" -> AlertsScreen(viewModel = viewModel)
                            "Analytics" -> AnalyticsScreen(viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }
}

// End of file
