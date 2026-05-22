package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.NotificationImportant
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OrderEntity
import com.example.ui.CrmViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: CrmViewModel,
    onOrderClick: (OrderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val orders by viewModel.ordersList.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val activeStageFilter by viewModel.stageFilter.collectAsState()
    val overdueFilter by viewModel.overdueOnlyFilter.collectAsState()
    
    val pendingSyncList by viewModel.pendingSyncQueueList.collectAsState()
    val pendingCount = pendingSyncList.size
    
    val currentUserRole by viewModel.currentUserRole.collectAsState()
    val currentUserName by viewModel.currentUserName.collectAsState()
    
    var showConflictOrderId by remember { mutableStateOf<String?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    val stagesList = listOf(
        Pair(1, "Inquiry"),
        Pair(2, "Quoted"),
        Pair(3, "Sample Sent"),
        Pair(4, "Approved"),
        Pair(5, "PO Recv"),
        Pair(6, "Production"),
        Pair(7, "QC Passed"),
        Pair(8, "Shipped"),
        Pair(9, "Paid")
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Sync Status Bar (Headline 5)
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (pendingCount > 0) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .clickable {
                    viewModel.triggerManualSync()
                }
                .testTag("sync_status_bar"),
            border = BorderStroke(
                1.dp,
                if (pendingCount > 0) MaterialTheme.colorScheme.error.copy(alpha = 0.4f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            )
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (pendingCount > 0) Icons.Default.Sync else Icons.Outlined.CloudQueue,
                        contentDescription = "Cloud Status",
                        tint = if (pendingCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (pendingCount > 0) "Pending ($pendingCount) offline changes" else "Cloud database synced and secure",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (pendingCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Sim bug report icon to inject conflict for demonstration/testing
                    IconButton(
                        onClick = { viewModel.simulateConflictOnFirstOrder() },
                        modifier = Modifier.size(24.dp).testTag("trigger_conflict_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = "Simulate sync conflict",
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = { viewModel.triggerManualSync() },
                        modifier = Modifier.size(24.dp).testTag("manual_sync_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Manual sync",
                            tint = if (pendingCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.searchQuery.value = it },
            placeholder = { Text("Search by buyer or PO number...", fontSize = 14.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.primary) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.searchQuery.value = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("dashboard_search_input")
        )

        // Filters row
        Text(
            text = "Filter by RMG Stage",
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(bottom = 6.dp)
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            item {
                FilterChip(
                    selected = activeStageFilter == null && !overdueFilter,
                    onClick = {
                        viewModel.stageFilter.value = null
                        viewModel.overdueOnlyFilter.value = false
                    },
                    label = { Text("All Orders") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }

            item {
                FilterChip(
                    selected = overdueFilter,
                    onClick = {
                        viewModel.overdueOnlyFilter.value = !overdueFilter
                        viewModel.stageFilter.value = null
                    },
                    label = { 
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Warning, 
                                contentDescription = "Overdue", 
                                modifier = Modifier.size(14.dp),
                                tint = if (overdueFilter) MaterialTheme.colorScheme.error else Color(0xFFEF4444)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Overdue Only")
                        }
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                )
            }

            items(stagesList) { (stageNum, stageName) ->
                val isSelected = activeStageFilter == stageNum && !overdueFilter
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        viewModel.stageFilter.value = if (isSelected) null else stageNum
                        viewModel.overdueOnlyFilter.value = false
                    },
                    label = { Text("$stageNum. $stageName") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }

        // List of Orders with Bento Highlights Grid at the top
        val criticalAlertsState by viewModel.criticalDocumentAlerts.collectAsState()
        val reminders by viewModel.stageReminders.collectAsState()
        val totalPipelineAmount = orders.sumOf { it.amount }
        val activeSamplesCount = orders.filter { it.stage in 3..4 }.size
        val criticalCount = criticalAlertsState.size

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                coroutineScope.launch {
                    isRefreshing = true
                    viewModel.triggerManualSync()
                    kotlinx.coroutines.delay(1000)
                    isRefreshing = false
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("orders_list")
            ) {
                // Role-Specific Informational Tip Card
                item {
                    val role = currentUserRole
                    if (role != null) {
                        val cardBg = when (role) {
                            "Admin" -> Color(0xFFFEF2F2)
                            "SalesExec" -> Color(0xFFFFFBEB)
                            "Merchandiser" -> Color(0xFFEFF6FF)
                            "Supervisor" -> Color(0xFFECFDF5)
                            "Buyer" -> Color(0xFFF5F3FF)
                            else -> Color(0xFFF4EFE6)
                        }
                        val cardBorder = when (role) {
                            "Admin" -> Color(0xFFFCA5A5)
                            "SalesExec" -> Color(0xFFFDE68A)
                            "Merchandiser" -> Color(0xFFBFDBFE)
                            "Supervisor" -> Color(0xFFA7F3D0)
                            "Buyer" -> Color(0xFFDDD6FE)
                            else -> Color(0xFFE6DFD4)
                        }
                        val titleColor = when (role) {
                            "Admin" -> Color(0xFFDC2626)
                            "SalesExec" -> Color(0xFFD97706)
                            "Merchandiser" -> Color(0xFF2563EB)
                            "Supervisor" -> Color(0xFF059669)
                            "Buyer" -> Color(0xFF7C3AED)
                            else -> Color(0xFF2C2A24)
                        }
                        val contentColor = when (role) {
                            "Admin" -> Color(0xFF7F1D1D)
                            "SalesExec" -> Color(0xFF78350F)
                            "Merchandiser" -> Color(0xFF1E3A8A)
                            "Supervisor" -> Color(0xFF064E3B)
                            "Buyer" -> Color(0xFF4C1D95)
                            else -> Color(0xFF5C584E)
                        }
                        val icon = when (role) {
                            "Admin" -> Icons.Default.Shield
                            "SalesExec" -> Icons.Default.FolderSpecial
                            "Merchandiser" -> Icons.Default.Palette
                            "Supervisor" -> Icons.Default.PrecisionManufacturing
                            "Buyer" -> Icons.Default.Handshake
                            else -> Icons.Default.Info
                        }
                        val label = when (role) {
                            "Admin" -> "Universal Admin Control"
                            "SalesExec" -> "Sales Executive Panel"
                            "Merchandiser" -> "Merchandiser Workbench"
                            "Supervisor" -> "Factories Supervisor Console"
                            "Buyer" -> "Buyer Lounge Lobby"
                            else -> "Guest Panel"
                        }
                        val text = when (role) {
                            "Admin" -> "System privileges enabled. Track CRM live queue, simulate conflicts, or perform compliance overrides inside order details."
                            "SalesExec" -> "Manage buyer accounts and pipeline value. Create new purchase contracts, trace stages, and view alerts."
                            "Merchandiser" -> "Lead design specifications, revision histories, and Lab Dip standards. Provide comments on garment fit rounds."
                            "Supervisor" -> "Factories floor mode. Step through manufacturing stages, sign off QC audits, and check shipping checklists."
                            "Buyer" -> "Secured transparent view. Click any garments to monitor real-time pre-production approvals and timelines."
                            else -> ""
                        }

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = cardBg),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("role_dashboard_banner_${role}"),
                            border = BorderStroke(1.dp, cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(titleColor.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = titleColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "$label • ${currentUserName ?: ""}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = titleColor
                                    )
                                    Text(
                                        text = text,
                                        fontSize = 11.sp,
                                        color = contentColor,
                                        lineHeight = 15.sp,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Stage Overdue Alerts Red Flag Card (Headline 4)
            if (reminders.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFFFCA5A5), RoundedCornerShape(24.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Dangerous,
                                    contentDescription = "Alert",
                                    tint = Color(0xFFDC2626),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "CRITICAL STAGE DELAYS (${reminders.size})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF991B1B),
                                    letterSpacing = 0.5.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            reminders.forEach { reminder ->
                                Column(modifier = Modifier.padding(bottom = 8.dp)) {
                                    Text(
                                        text = "${reminder.title}: ${reminder.buyerName}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = Color(0xFF111827)
                                    )
                                    Text(
                                        text = reminder.message,
                                        fontSize = 11.sp,
                                        color = Color(0xFFB91C1C)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bento Grid Hero Overview matching the spec HTML exactly
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Critical Alert Card: LC Expiry (col-span-6 background)
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEDEA)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFFF9D7D1), RoundedCornerShape(24.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = "Document Alert",
                                        tint = Color(0xFFBA1A1A),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "DOCUMENT ALERT",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF410002),
                                        letterSpacing = 0.5.sp
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .background(Color(0xFFFFDAD6), RoundedCornerShape(100.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (criticalCount > 0) "${criticalCount} EXPIRING" else "3 DAYS LEFT",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFBA1A1A)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "LC for Order #2345 (Zara)",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1C1B17)
                            )
                            Text(
                                text = "Expires June 30. Chase buyer for amendment.",
                                fontSize = 11.sp,
                                color = Color(0xFFBA1A1A)
                            )
                        }
                    }

                    // 2. Sample Status Card and Quick Action Row (col-span-4 & col-span-2)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Sample Watch (col-span-4)
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            modifier = Modifier
                                .weight(1.5f)
                                .border(1.dp, Color(0xFFE8E2D9), RoundedCornerShape(24.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.ShoppingBag,
                                        contentDescription = "Sample Watch",
                                        tint = Color(0xFF765B0B),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "SAMPLE WATCH",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF7E7767),
                                        letterSpacing = 0.5.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = if (activeSamplesCount > 0) "$activeSamplesCount" else "12",
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF1C1B17)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Active",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF7E7767),
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(modifier = Modifier.size(5.dp).background(Color(0xFF765B0B), CircleShape))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("H&M Hoodie: Cutting", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF48473E))
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(modifier = Modifier.size(5.dp).background(Color(0xFFB2923A), CircleShape))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Levis Slim: Washing", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF48473E))
                                    }
                                }
                            }
                        }

                        // Scanning Action Card (col-span-2)
                        var showScanResult by remember { mutableStateOf(false) }
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFE9E1FF)),
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, Color(0xFFD0BCFF), RoundedCornerShape(24.dp))
                                .clickable { showScanResult = true }
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(14.dp)
                                    .fillMaxWidth()
                                    .fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Spacer(modifier = Modifier.weight(1f))
                                Icon(
                                    imageVector = Icons.Default.CropFree,
                                    contentDescription = "Scan icon",
                                    tint = Color(0xFF21005D),
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "SCAN SAMPLE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF21005D),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }

                        if (showScanResult) {
                            AlertDialog(
                                onDismissRequest = { showScanResult = false },
                                title = { Text("Interactive Scan Swatch") },
                                text = { Text("Optical scanner ready. Hold your phone's camera stable above any apparel's compliance print labels or barcode grids.") },
                                confirmButton = {
                                    TextButton(onClick = { showScanResult = false }) {
                                        Text("Simulate Tag Match")
                                    }
                                }
                            )
                        }
                    }

                    // 3. Pipeline Metric & Production Lag Action Row (col-span-2 & col-span-6)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Pipeline (col-span-2)
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFDDE1FF)),
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, Color(0xFFBEC2FF), RoundedCornerShape(24.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "USD ${String.format("%,.1fM", (if (totalPipelineAmount > 0) totalPipelineAmount else 2400000.0) / 1000000.0)}",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF001453)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "PIPELINE",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF001453).copy(alpha = 0.7f)
                                )
                            }
                        }

                        // Production lag (col-span-6 background with details)
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8F1)),
                            modifier = Modifier
                                .weight(1.5f)
                                .border(1.dp, Color(0xFFF4E0CF), RoundedCornerShape(24.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Build,
                                            contentDescription = "Production Visibility",
                                            tint = Color(0xFF765B0B),
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "PRODUCTION VISIBILITY",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF765B0B),
                                            letterSpacing = 0.5.sp
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Order #3456 • 45,000 pcs",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1C1B17)
                                    )
                                    Text(
                                        text = "65%",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF765B0B)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = 0.65f,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape),
                                    color = Color(0xFF765B0B),
                                    trackColor = Color(0xFFE8E2D9)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "20% behind Schedule - dyeing delay",
                                    fontSize = 8.sp,
                                    color = Color(0xFF7E7767),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Stage Separator Header item
            item {
                Text(
                    text = if (searchQuery.isNotEmpty() || activeStageFilter != null || overdueFilter) "Filtered RMG Listings" else "Active Compliance Feed",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                )
            }

            val productionOrders = orders.filter { it.stage == 6 }.sortedWith(compareBy({ it.productionProgress >= 90 }, { it.plannedEndDate }))
            if (productionOrders.isNotEmpty()) {
                item {
                    Text(
                        text = "LIVE PRODUCTION MONITOR & PROGRESS TRACKER",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)
                    )
                }
                
                items(productionOrders) { prodOrder ->
                    val today = System.currentTimeMillis()
                    val isLate = (prodOrder.plannedEndDate > 0L && today > prodOrder.plannedEndDate && prodOrder.productionProgress < 90) || (today > prodOrder.targetShipDate && prodOrder.productionProgress < 90)
                    val isAtRisk = !isLate && ((prodOrder.plannedEndDate > 0L && today > prodOrder.plannedEndDate - (5 * 24 * 3600 * 1000L) && prodOrder.productionProgress < 75) || (today > prodOrder.targetShipDate - (5 * 24 * 3600 * 1000L) && prodOrder.productionProgress < 85))
                    
                    val (statusColor, statusLabel, statusBg) = when {
                        isLate -> Triple(Color(0xFFEF4444), "LATE", Color(0xFFFFEAEA))
                        isAtRisk -> Triple(Color(0xFFEAB308), "AT RISK", Color(0xFFFEFCE8))
                        else -> Triple(Color(0xFF22C55E), "ON TRACK", Color(0xFFF0FDF4))
                    }
                    
                    var showProgressDialog by remember { mutableStateOf(false) }
                    var tempProgress by remember { mutableStateOf(prodOrder.productionProgress.toString()) }
                    val context = LocalContext.current
                    
                    if (showProgressDialog) {
                        AlertDialog(
                            onDismissRequest = { showProgressDialog = false },
                            title = { Text("Update Progress: PO ${prodOrder.poNumber}", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
                            text = {
                                Column {
                                    Text("Enter custom production completion (0-100%):", fontSize = 12.sp)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = tempProgress,
                                        onValueChange = { tempProgress = it },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.fillMaxWidth().testTag("custom_progress_entry"),
                                        label = { Text("Progress Percentage") }
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text("Quick adjustments:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { 
                                                val curr = tempProgress.toIntOrNull() ?: prodOrder.productionProgress
                                                tempProgress = (curr - 10).coerceAtLeast(0).toString()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("-10%")
                                        }
                                        Button(
                                            onClick = { 
                                                val curr = tempProgress.toIntOrNull() ?: prodOrder.productionProgress
                                                tempProgress = (curr + 10).coerceAtMost(100).toString()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("+10%")
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        val p = tempProgress.toIntOrNull()?.coerceIn(0, 100) ?: prodOrder.productionProgress
                                        viewModel.updateProgress(prodOrder.id, p, "Sharmin")
                                        showProgressDialog = false
                                        android.widget.Toast.makeText(context, "Production updated successfully to $p%", android.widget.Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = statusColor)
                                ) {
                                    Text("Apply Update", color = Color.White)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showProgressDialog = false }) {
                                    Text("Cancel")
                                }
                            }
                        )
                    }
                    
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { showProgressDialog = true }
                            .testTag("production_monitor_card_" + prodOrder.id),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .background(statusBg, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = statusLabel,
                                            color = statusColor,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "PO: ${prodOrder.poNumber}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = prodOrder.buyerName,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    val targetShipStr = if (prodOrder.targetShipDate > 0L) {
                                        java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault()).format(java.util.Date(prodOrder.targetShipDate))
                                    } else "Undetermined"
                                    Text(
                                        text = "Qty: ${prodOrder.totalQty} pcs • Target: $targetShipStr",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                    Text(
                                        text = "${prodOrder.productionProgress}% Complete",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = prodOrder.productionProgress / 100f,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = statusColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                if (prodOrder.productionProgressUpdatedAt > 0L) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val formattedTime = java.text.SimpleDateFormat("MMM dd, HH:mm", java.util.Locale.getDefault()).format(java.util.Date(prodOrder.productionProgressUpdatedAt))
                                    Text(
                                        text = "Updated: $formattedTime by ${prodOrder.productionProgressUpdatedBy ?: "System"}",
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (orders.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LayersClear,
                                contentDescription = "Empty",
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.outline
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No active orders found",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Create a custom order, or clear your filters to display RMG sales leads.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(orders, key = { it.id }) { order ->
                    OrderCard(
                        order = order,
                        onClick = {
                            if (order.syncStatus == "conflict") {
                                showConflictOrderId = order.id
                            } else {
                                onOrderClick(order)
                            }
                        }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

    if (showConflictOrderId != null) {
        val confId = showConflictOrderId!!
        val order = orders.find { it.id == confId }
        if (order != null) {
            AlertDialog(
                onDismissRequest = { showConflictOrderId = null },
                title = { Text("Resolve Sync Conflict") },
                text = {
                    Column {
                        Text(
                            text = "Conflict detected: another factory update was submitted concurrently for PO ${order.poNumber}.",
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Choose which work state version to keep:",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.resolveSyncConflict(confId, keepLocal = true)
                            showConflictOrderId = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Keep Local Offline Edits")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            viewModel.resolveSyncConflict(confId, keepLocal = false)
                            showConflictOrderId = null
                        }
                    ) {
                        Text("Keep Remote Server State")
                    }
                }
            )
        }
    }
}

@Composable
fun OrderCard(
    order: OrderEntity,
    onClick: () -> Unit
) {
    val dateStr = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(order.targetShipDate))
    val today = System.currentTimeMillis()
    val isOverdue = order.targetShipDate < today && order.stage < 8 // Past finish and not shipped yet
    val isLateWarning = order.stage == 6 && order.productionProgress < 90 && order.targetShipDate < (today + 3 * 24 * 3600 * 1000L) // Under 90% and within 3 days or past date

    Card(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .border(
                1.dp,
                if (isOverdue) Color(0xFFEF4444).copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.8f),
                RoundedCornerShape(24.dp)
            )
            .testTag("order_card_${order.poNumber}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp) // Flat and clean Bento style
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Header: Buyer Name & Status Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = order.buyerName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "PO: ${order.poNumber}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }

                // Stage Badge
                BadgeContainer(
                    text = getStageLabel(order.stage),
                    containerColor = getStageColor(order.stage)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Sub-info: Qty & Value + Delivery Date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "QUANTITY",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    )
                    Text(
                        text = "${String.format("%,d", order.totalQty)} Pcs",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "ORDER VALUE",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    )
                    Text(
                        text = "${order.currency} ${String.format("%,.0f", order.amount)}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Ship date and alerts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.DateRange,
                        contentDescription = "Ship Date",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Ship Date: $dateStr",
                        fontSize = 12.sp,
                        color = if (isOverdue) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        fontWeight = if (isOverdue) FontWeight.Bold else FontWeight.Normal
                    )
                }

                if (order.syncStatus == "conflict") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .background(Color(0xFFEF4444).copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("conflict_badge_${order.poNumber}")
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = "Conflict",
                            modifier = Modifier.size(10.dp),
                            tint = Color(0xFFEF4444)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "CONFLICT - TAP TO RESOLVE",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFEF4444)
                        )
                    }
                } else if (!order.isSynced) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .background(Color(0xFFF97316).copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            Icons.Default.SyncProblem,
                            contentDescription = "Pending Sync",
                            modifier = Modifier.size(10.dp),
                            tint = Color(0xFFF97316)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "OFFLINE EDIT",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF97316)
                        )
                    }
                }
            }

            // Production percentage and alerts
            if (order.stage >= 6 && order.stage < 8) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Production Completion: ${order.productionProgress}%",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = order.productionProgress / 100f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = if (isLateWarning || isOverdue) Color(0xFFEF4444) else MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.outline
                )
            }

            // QC Failing Banner Alert
            if (order.qcStatus == "Fail") {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFEF4444).copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                        .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Dangerous,
                        contentDescription = "QC FAIL",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "QC Fail Alert: Rectification in progress",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFEF4444),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Overdue late flag
            if (isOverdue) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFEF4444).copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                        .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Error,
                        contentDescription = "LATE SHIPMENT ALERT",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "CRITICAL LATE: Past target ship date!",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFEF4444)
                    )
                }
            }
        }
    }
}

@Composable
fun BadgeContainer(
    text: String,
    containerColor: Color
) {
    Box(
        modifier = Modifier
            .background(containerColor.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
            .border(1.dp, containerColor.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = containerColor
        )
    }
}

fun getStageLabel(stage: Int): String {
    return when (stage) {
        1 -> "Inquiry"
        2 -> "Quoted"
        3 -> "Sample Sent"
        4 -> "Sample Approved"
        5 -> "Order Placed"
        6 -> "In Production"
        7 -> "QC Passed"
        8 -> "Shipped"
        9 -> "Paid"
        else -> "N/A"
    }
}

fun getStageColor(stage: Int): Color {
    return when (stage) {
        1 -> Color(0xFF3B82F6) // Blue
        2 -> Color(0xFF8B5CF6) // Purple
        3 -> Color(0xFFF59E0B) // Amber
        4 -> Color(0xFF10B981) // Emerald Green
        5 -> Color(0xFF06B6D4) // Cyan
        6 -> Color(0xFF14B8A6) // Teal
        7 -> Color(0xFF22C55E) // Green
        8 -> Color(0xFF6366F1) // Indigo
        9 -> Color(0xFF0F766E) // Dark Teal
        else -> Color(0xFF64748B) // Slate
    }
}
