package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SampleEntity
import com.example.data.SampleStatusHistoryEntity
import com.example.ui.CrmViewModel
import kotlinx.coroutines.flow.firstOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuyerTrackingPortalScreen(
    viewModel: CrmViewModel,
    sampleId: String,
    onBack: () -> Unit
) {
    var sampleState by remember { mutableStateOf<SampleEntity?>(null) }
    var historyList by remember { mutableStateOf<List<SampleStatusHistoryEntity>>(emptyList()) }
    var orderNameState by remember { mutableStateOf("ST-ORDER-2026") }
    var showRevisionDialog by remember { mutableStateOf(false) }
    var revisionComment by remember { mutableStateOf("") }

    // Observe changes reactively
    LaunchedEffect(sampleId) {
        viewModel.getSampleByIdFlow(sampleId).collect { sample ->
            sampleState = sample
            if (sample != null) {
                // Fetch associated order details to show name
                val order = viewModel.ordersList.value.find { it.id == sample.orderId }
                if (order != null) {
                    orderNameState = "${order.buyerName} - PO# ${order.poNumber}"
                }
                
                // Fetch status history
                viewModel.getStatusHistoryForSample(sampleId).collect { history ->
                    historyList = history
                }
            }
        }
    }

    Scaffold(
        topBar = {
            Column {
                // Simulated Mobile Web Address Bar to demonstrate no-login public tracking
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("tracker_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to CRM Dashboard",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    
                    // Web lock and simulated URL address
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Secure Connection",
                            tint = Color(0xFF16A34A),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "track.stitchcrm.com/s/${sampleId.take(12)}...",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            maxLines = 1
                        )
                    }
                }
                
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        
        if (sampleState == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            val sample = sampleState!!
            
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 32.dp, top = 16.dp)
            ) {
                // Public Header Banner with dynamic colors based on status
                item {
                    val statusLabel = viewModel.getSampleStatusLabel(sample.status)
                    val statusColor = when (sample.status.lowercase()) {
                        "approved" -> Color(0xFF22C55E)
                        "revision_requested", "revision_needed" -> Color(0xFFF97316)
                        else -> MaterialTheme.colorScheme.primary
                    }
                    
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = statusColor.copy(alpha = 0.08f)),
                        shape = RoundedCornerShape(16.dp),
                        border = borderStroke(statusColor.copy(alpha = 0.2f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(statusColor, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = statusLabel.uppercase(),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                
                                Text(
                                    text = "Version v${sample.revision}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                                )
                            }
                            
                            Spacer(modifier = Modifier.height(10.dp))
                            
                            Text(
                                text = orderNameState,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            
                            Spacer(modifier = Modifier.height(4.dp))
                            
                            Text(
                                text = "This is a public, secure tracking link. No login required to check status.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                            )
                        }
                    }
                }

                // Dynamic visual asset cards - representing the latest photo upload
                item {
                    Text(
                        text = "LATEST PRODUCTION FLOOR SNAPSHOT",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                    )
                    
                    Spacer(modifier = Modifier.height(6.dp))

                    val photoUri = historyList.firstOrNull { !it.photoUri.isNullOrBlank() }?.photoUri
                    
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!photoUri.isNullOrBlank()) {
                                // Draw mock visual image component representing the floor picture
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoCamera,
                                        contentDescription = "Production Snapshot",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Photo Attachment: $photoUri",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Captured in-factory and verified with secure cryptographic timestamp.",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                // Dynamic graphic generator representing sample progress
                                ImagePlaceholderForStatus(status = sample.status)
                            }
                        }
                    }
                }

                // Action panel for the buyer (no login required)
                item {
                    if (sample.status != "approved" && !sample.isSampleRejected) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Is there any change request or feedback?",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "If something is not matching order specifications, reject the sample directly. This instantly flags the factory floor.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            viewModel.updateSampleStatus(
                                                sampleId = sample.id,
                                                newStatus = "approved",
                                                photoUri = null,
                                                notes = "Approved by buyer via secure tracking link.",
                                                userName = "Buyer (Public Link)"
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("buyer_approve_btn")
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = "Approve")
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Approve Fit")
                                    }

                                    OutlinedButton(
                                        onClick = { showRevisionDialog = true },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEA580C)),
                                        border = borderStroke(Color(0xFFEA580C).copy(alpha = 0.4f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("buyer_reject_btn")
                                    ) {
                                        Icon(Icons.Default.Feedback, contentDescription = "Reject")
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Request Revision")
                                    }
                                }
                            }
                        }
                    } else if (sample.status == "approved") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFDCFCE7)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Default.Verified, contentDescription = "Verified", tint = Color(0xFF16A34A), modifier = Modifier.size(32.dp))
                                Column {
                                    Text("Sample Approved & Verified", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF14532D))
                                    Text("This sample revision has been fully validated of measurements and composition. Bulk raw garment cutting is unlocked.", fontSize = 11.sp, color = Color(0xFF166534))
                                }
                            }
                        }
                    } else {
                        // Sample has been rejected / Revision created already
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Default.HelpOutline, contentDescription = "Revision Ongoing", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                                Column {
                                    Text("Audit: Revision Version Closed", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Feedback has been logged and the sales executive started a new sample revision (v${sample.revision + 1}). Click back to view timeline.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
                                }
                            }
                        }
                    }
                }

                // Status history logs (Section 4)
                item {
                    Text(
                        text = "DETAILED LIFECYCLE HISTORY LOGS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                    )
                }

                if (historyList.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No status updates logged yet.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f))
                        }
                    }
                } else {
                    items(historyList) { log ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Timeline bar column
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(24.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (log.status == "approved") Color(0xFF16A34A)
                                            else if (log.status == "revision_requested") Color(0xFFEA580C)
                                            else MaterialTheme.colorScheme.primary
                                        )
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                // Vertical path line
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(40.dp)
                                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                )
                            }

                            // Dynamic details
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = viewModel.getSampleStatusLabel(log.status),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    
                                    val dateStr = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(log.timestamp))
                                    Text(
                                        text = dateStr,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                    )
                                }
                                
                                if (!log.notes.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = log.notes,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                                    )
                                }
                                
                                if (!log.photoUri.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Default.PhotoCamera, contentDescription = "Camera", modifier = Modifier.size(10.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Captured: ${log.photoUri}", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // Request Review comment popup dialog component
    if (showRevisionDialog && sampleState != null) {
        val sample = sampleState!!
        AlertDialog(
            onDismissRequest = { showRevisionDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.AssignmentLate, contentDescription = "Revision request icon", tint = Color(0xFFEA580C))
                    Text("Reject & Request Revision")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Tell the manufacturing floor what corrections to apply (e.g. adjust sleeve width, stitching density discrepancy, wash shade PMS alignment):",
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = revisionComment,
                        onValueChange = { revisionComment = it },
                        label = { Text("Quality Corrections Comments") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("revision_comment_input"),
                        placeholder = { Text("E.g. measurements off, sleeve is 2cm too short...", fontSize = 11.sp) }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val commentText = revisionComment.ifBlank { "Rejection feedback logged by buyer. Requesting sample modifications." }
                        // Update status to revision_requested
                        viewModel.updateSampleStatus(
                            sampleId = sample.id,
                            newStatus = "revision_requested",
                            photoUri = null,
                            notes = commentText,
                            userName = "Buyer (Public Link)"
                        )
                        // Add timeline comment to current order
                        viewModel.addTimelineComment(
                            orderId = sample.orderId,
                            content = "⚠️ Buyer requested sample revision via tracking link: \"$commentText\"",
                            userName = "Buyer Link Notification"
                        )
                        showRevisionDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C)),
                    modifier = Modifier.testTag("confirm_buyer_revision_btn")
                ) {
                    Text("Send Rejection Flag")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRevisionDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// Draw custom high fidelity visual illustration vectors based on current status
@Composable
fun ImagePlaceholderForStatus(status: String) {
    Box(
        modifier = Modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            val icon = when (status.lowercase()) {
                "lab_dip_pending" -> Icons.Default.Palette
                "cutting" -> Icons.Default.Hardware
                "sewing" -> Icons.Default.PlayForWork
                "washing" -> Icons.Default.LocalLaundryService
                "finishing" -> Icons.Default.DryCleaning
                "dispatched" -> Icons.Default.LocalShipping
                "buyer_received" -> Icons.Default.CheckCircle
                "approved" -> Icons.Default.Verified
                "revision_requested", "revision_needed" -> Icons.Default.AssignmentLate
                else -> Icons.Default.HelpOutline
            }
            
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                modifier = Modifier.size(56.dp)
            )
            
            Spacer(modifier = Modifier.height(10.dp))
            
            val statusDesc = when (status.lowercase()) {
                "lab_dip_pending" -> "Chemical colors and dye composition logs queued on lab systems."
                "cutting" -> "Fabric cutting logs generated. Yardage rolls aligned to size specs."
                "sewing" -> "Sewing lines active. Main machine stitch-count speed locks set."
                "washing" -> "Industrial wash cylinders processing materials for shrinkage."
                "finishing" -> "Ironing, tag logs printing, final seam testing ongoing."
                "dispatched" -> "Boxed secure package given to courier. Tracking link live."
                "buyer_received" -> "Courier reports delivery at buyer's front desk."
                "approved" -> "Validated completely. Ready for bulk assembly."
                "revision_requested", "revision_needed" -> "Correction comment dispatched to Merchandisers."
                else -> "Status: $status"
            }
            
            Text(
                text = statusDesc,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun borderStroke(color: Color) = androidx.compose.foundation.BorderStroke(1.dp, color)
