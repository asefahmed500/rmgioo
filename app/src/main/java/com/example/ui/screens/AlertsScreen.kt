package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.CrmViewModel
import com.example.ui.ExpiryNotification
import com.example.data.DocumentEntity
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsScreen(
    viewModel: CrmViewModel,
    modifier: Modifier = Modifier
) {
    val alerts by viewModel.criticalDocumentAlerts.collectAsState()
    val orders by viewModel.ordersList.collectAsState()
    val reminders by viewModel.stageReminders.collectAsState()

    // Expiry reminded and search states
    val expiryBanners by viewModel.expiryBanners.collectAsState()
    val documentSearchQuery by viewModel.documentSearchQuery.collectAsState()
    val documentFilterType by viewModel.documentFilterType.collectAsState()
    val documentFilterExpiryStatus by viewModel.documentFilterExpiryStatus.collectAsState()
    val filteredDocs by viewModel.filteredDocuments.collectAsState()

    // Trigger alert refresh when entering
    LaunchedEffect(orders) {
        viewModel.refreshDashboardAlerts()
    }

    var selectedTab by remember { mutableStateOf(0) }
    val tabTitles = listOf("Compliance Agenda", "9 AM Reminders", "Global Doc Hub")

    Column(
        modifier = modifier
            .fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Document Compliance Control Center",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Material 3 Tabs Navigation
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth().testTag("compliance_alerts_tabs")
        ) {
            tabTitles.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    modifier = Modifier.testTag("compliance_tab_$index")
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = title,
                            fontSize = 12.sp,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                            color = if (selectedTab == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    // TAB 0: Current Compliance Agenda (Next 7 Days, Checklist & Orders)
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("alerts_center_list")
                    ) {
                        // Expiry Calendar Alert Banner Section
                        item {
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Alarm,
                                        contentDescription = "Notification",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Document Compliance Tracker",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "rmgio audits Letter of Credits (LC), GSP cards, and Oeko-Tex test certificates automatically.",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                            }
                        }

                        // RMG STAGE ALERTS & ESCALATIONS
                        if (reminders.isNotEmpty()) {
                            item {
                                Text(
                                    text = "CRITICAL RMG PIPELINE ESCALATIONS",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFEF4444),
                                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                                )
                            }

                            items(reminders) { reminder ->
                                Card(
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                                        .clickable { viewModel.selectOrder(reminder.orderId) },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .background(Color(0xFFEF4444).copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Dangerous,
                                                contentDescription = "Alert",
                                                tint = Color(0xFFEF4444),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = reminder.title,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = Color(0xFFEF4444)
                                            )
                                            Text(
                                                text = "Order: ${reminder.buyerName} (PO: ${reminder.poNumber})",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = reminder.message,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                            )
                                            if (reminder.type == "PLANNED_VS_ACTUAL_DELAY") {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                TextButton(
                                                    onClick = { viewModel.snoozeOrderAlert(reminder.orderId) },
                                                    contentPadding = PaddingValues(0.dp),
                                                    modifier = Modifier.testTag("snooze_button_" + reminder.orderId)
                                                ) {
                                                    Icon(Icons.Default.Alarm, contentDescription = "Snooze", modifier = Modifier.size(12.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Snooze Alert (24h)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Expirations Agenda
                        item {
                            Text(
                                text = "CRITICAL COMPLIANCE CALENDAR (NEXT 7 DAYS)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                            )
                        }

                        if (alerts.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp)
                                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = "Safe",
                                            modifier = Modifier.size(40.dp),
                                            tint = Color(0xFF22C55E)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "All documents are fully compliant!",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = "No Letter of Credits or test reports are expiring within 7 days.",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                        )
                                    }
                                }
                            }
                        } else {
                            items(alerts) { (order, doc) ->
                                val today = System.currentTimeMillis()
                                val daysLeft = ((doc.expiryDate - today) / (24 * 3600 * 1000L)).coerceAtLeast(0)
                                val isCritical = daysLeft <= 3
                                val alertColor = if (isCritical) Color(0xFFEF4444) else Color(0xFFF97316)

                                Card(
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, alertColor.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
                                        .clickable { viewModel.selectOrder(order.id) },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .background(alertColor.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isCritical) Icons.Default.Dangerous else Icons.Default.Warning,
                                                contentDescription = "Alert",
                                                tint = alertColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = doc.type,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            Text(
                                                text = "Order PO: ${order.poNumber} (${order.buyerName})",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                            )
                                            Text(
                                                text = "Expires: ${SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(doc.expiryDate))}",
                                                fontSize = 12.sp,
                                                color = alertColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .background(alertColor.copy(alpha = 0.15f), RoundedCornerShape(100.dp))
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = if (isCritical) "CRITICAL (${daysLeft}d)" else "${daysLeft} Days Left",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = alertColor
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Checklist requirements across active orders (PI, LC, Test report details)
                        item {
                            Text(
                                text = "PRE-SHIPMENT REQUIREMENT CHECKLISTS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }

                        val activeProductionOrders = orders.filter { it.stage in 5..7 }
                        if (activeProductionOrders.isEmpty()) {
                            item {
                                Text(
                                    text = "No custom orders are currently in pre-shipment or production status phases.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                                )
                            }
                        } else {
                            items(activeProductionOrders) { order ->
                                Card(
                                    shape = RoundedCornerShape(24.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                                        .clickable { viewModel.selectOrder(order.id) }
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = order.buyerName,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = order.poNumber,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))

                                        // We display checklists
                                        RequirementCheckItem("Letter of Credit (LC) validated", order.stage >= 5)
                                        RequirementCheckItem("Oeko-Tex fabric chemistry certificate", order.stage >= 6)
                                        RequirementCheckItem("Bill of Lading and Telex drafts uploaded", order.stage >= 8)
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // TAB 1: 9 AM Expiry Reminders (Engine checks in next 30, 7, 1 days)
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Notifications, contentDescription = "", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Daily Expiry Reminder Engine", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Evaluates documents daily at 9:00 AM. Triggers in-app compliance notices at 30 days, 7 days, and 1 day before limit deadlines. Expired documents beyond 7 days are escalated directly to admin.",
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp
                                    )
                                }
                            }
                        }

                        if (expiryBanners.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("No active expiry reminder notifications.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                                }
                            }
                        } else {
                            items(expiryBanners) { alert ->
                                val bannerBg = when (alert.type) {
                                    "ESCALATED" -> Color(0xFFFEF2F2)
                                    "1_DAY" -> Color(0xFFFFF7ED)
                                    "EXPIRED" -> Color(0xFFFFF1F2)
                                    else -> MaterialTheme.colorScheme.surface
                                }
                                val borderCol = when (alert.type) {
                                    "ESCALATED" -> Color(0xFFEF4444)
                                    "1_DAY" -> Color(0xFFF97316)
                                    "EXPIRED" -> Color(0xFFFDA4AF)
                                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                }

                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = bannerBg),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, borderCol, RoundedCornerShape(12.dp))
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                Icon(
                                                    imageVector = if (alert.type == "ESCALATED" || alert.type == "EXPIRED") Icons.Default.Error else Icons.Default.Warning,
                                                    contentDescription = "Alert",
                                                    tint = borderCol,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = alert.warningText,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (alert.type == "ESCALATED") Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                        
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Order: ${alert.buyerName} | PO Code: ${alert.poNumber} | Doc Type: ${alert.docType}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        if (alert.escalationEmail != null) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Email, contentDescription = "", tint = Color(0xFFEF4444), modifier = Modifier.size(12.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Notice Sent: ${alert.escalationEmail}", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFEF4444))
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TextButton(
                                                onClick = { viewModel.selectOrder(alert.orderId) },
                                                contentPadding = PaddingValues(horizontal = 12.dp)
                                            ) {
                                                Text("Resolve Document", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }

                                            Spacer(modifier = Modifier.width(8.dp))

                                            Button(
                                                onClick = { viewModel.acknowledgeDocument(alert.docId) },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                                contentPadding = PaddingValues(horizontal = 12.dp),
                                                modifier = Modifier.height(30.dp).testTag("ack_doc_btn_" + alert.docId)
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = "", modifier = Modifier.size(12.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Acknowledge", fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // TAB 2: Global Document Hub (Keyword search & categorization filters)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Search bar
                        OutlinedTextField(
                            value = documentSearchQuery,
                            onValueChange = { viewModel.documentSearchQuery.value = it },
                            placeholder = { Text("Search LC bank, BL number, certificates...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                            modifier = Modifier.fillMaxWidth().testTag("compliance_doc_search_fld"),
                            singleLine = true
                        )

                        // Filters dropdown panels raw row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            var typeExpanded by remember { mutableStateOf(false) }
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(onClick = { typeExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = if (documentFilterType == "all") "All Types" else documentFilterType.uppercase(),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 11.sp
                                    )
                                    Icon(Icons.Default.FilterList, contentDescription = "", modifier = Modifier.size(12.dp))
                                }
                                DropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                                    val types = listOf(
                                        Pair("all", "All Types"),
                                        Pair("lc", "Letter of Credit"),
                                        Pair("pi", "Proforma Invoice"),
                                        Pair("test_report", "Test Reports"),
                                        Pair("gsp_certificate", "GSP Card"),
                                        Pair("packing_list", "Packing List"),
                                        Pair("bill_of_lading", "Bill of Lading"),
                                        Pair("insurance", "Insurance"),
                                        Pair("other", "Others")
                                    )
                                    types.forEach { (key, label) ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                viewModel.documentFilterType.value = key
                                                typeExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            var expiryExpanded by remember { mutableStateOf(false) }
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(onClick = { expiryExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = when (documentFilterExpiryStatus) {
                                            "all" -> "All Expirations"
                                            "expired" -> "Expired"
                                            "expiring_7" -> "< 7 Days"
                                            "exps_30" -> "< 30 Days"
                                            "valid" -> "Valid Doc"
                                            else -> "Filter Status"
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 11.sp
                                    )
                                    Icon(Icons.Default.Alarm, contentDescription = "", modifier = Modifier.size(12.dp))
                                }
                                DropdownMenu(expanded = expiryExpanded, onDismissRequest = { expiryExpanded = false }) {
                                    val statuses = listOf(
                                        Pair("all", "All Expirations"),
                                        Pair("expired", "Expired"),
                                        Pair("expiring_7", "Expiring (< 7 days)"),
                                        Pair("exps_30", "Expiring (< 30 days)"),
                                        Pair("valid", "Unexpired (> 7 days/No limit)")
                                    )
                                    statuses.forEach { (key, label) ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                viewModel.documentFilterExpiryStatus.value = key
                                                expiryExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Listing matches
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth().testTag("filtered_compliance_docs_list")
                        ) {
                            if (filteredDocs.isEmpty()) {
                                item {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("No matching compliance files located.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                                    }
                                }
                            } else {
                                items(filteredDocs) { doc ->
                                    val progDocType = viewModel.getProgrammaticType(doc.type)
                                    val order = orders.find { it.id == doc.orderId }
                                    
                                    val daysLeft = ((doc.expiryDate - System.currentTimeMillis()) / (24 * 3600 * 1000L))
                                    val alertColor = if (daysLeft <= 3) Color(0xFFEF4444) else if (daysLeft <= 7) Color(0xFFF97316) else Color(0xFF22C55E)

                                    Card(
                                        shape = RoundedCornerShape(8.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                            .clickable { viewModel.selectOrder(doc.orderId) }
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    val icon = when (progDocType) {
                                                        "lc" -> Icons.Default.CreditCard
                                                        "test_report" -> Icons.Default.VerifiedUser
                                                        "bill_of_lading" -> Icons.Default.LocalShipping
                                                        "packing_list" -> Icons.Default.Inventory
                                                        else -> Icons.Default.Description
                                                    }
                                                    Icon(icon, contentDescription = "", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(doc.type, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                }

                                                if (doc.expiryDate > 0L) {
                                                    Box(
                                                        modifier = Modifier
                                                            .background(alertColor.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                                    ) {
                                                        Text(
                                                            text = if (daysLeft < 0) "Expired" else "${daysLeft} Days Left",
                                                            fontSize = 8.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = alertColor
                                                        )
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(4.dp))
                                            if (order != null) {
                                                Text("Buyer: ${order.buyerName} | PO Code: ${order.poNumber}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }

                                            val detailsAvailable = doc.lcNumber != null || doc.certificateNumber != null || doc.blNumber != null
                                            if (detailsAvailable) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                val descText = when (progDocType) {
                                                    "lc" -> "LC: #$ {doc.lcNumber} | Bank: ${doc.issuingBank} | Amount: ${doc.amount}"
                                                    "test_report" -> "Standard: ${doc.standard} | Cert: #${doc.certificateNumber}"
                                                    "bill_of_lading" -> "BL: #${doc.blNumber} | Vessel: ${doc.vesselName}"
                                                    else -> "Metadata fields configured"
                                                }
                                                // Beautiful custom display
                                                Text(
                                                    text = when (progDocType) {
                                                        "lc" -> "LC: #${doc.lcNumber} | Bank: ${doc.issuingBank}"
                                                        "test_report" -> "Cert: #${doc.certificateNumber} (${doc.standard})"
                                                        "bill_of_lading" -> "BL: #${doc.blNumber} | Vessel: ${doc.vesselName ?: "N/A"}"
                                                        else -> "Compliance attachment logs"
                                                    },
                                                    fontSize = 10.sp, 
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold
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
    }
}

@Composable
fun RequirementCheckItem(
    title: String,
    checked: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (checked) Icons.Default.OfflinePin else Icons.Default.PendingActions,
            contentDescription = "Check",
            tint = if (checked) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            fontSize = 12.sp,
            color = if (checked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal
        )
    }
}
