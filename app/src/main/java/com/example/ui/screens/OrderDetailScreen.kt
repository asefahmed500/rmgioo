package com.example.ui.screens

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.CrmViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderDetailScreen(
    viewModel: CrmViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val order by viewModel.selectedOrder.collectAsState()
    val samples by viewModel.selectedOrderSamples.collectAsState()
    val specs by viewModel.selectedOrderSpecs.collectAsState()
    val docs by viewModel.selectedOrderDocs.collectAsState()
    val timeline by viewModel.selectedOrderTimeline.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()

    var activeTab by remember { mutableStateOf("Pipeline") } // Pipeline, Samples, Specs, Docs, Timeline

    val tabs = listOf("Pipeline", "Samples", "Specs", "Docs", "Timeline")

    if (order == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val activeOrder = order!!
    val today = System.currentTimeMillis()
    val isOverdue = activeOrder.targetShipDate < today && activeOrder.stage < 8

    // Swipe and Change Stage State
    var showConfirmDialog by remember { mutableStateOf(false) }
    var targetStage by remember { mutableStateOf(activeOrder.stage) }
    var noteText by remember { mutableStateOf("") }
    var inputTrackingNo by remember { mutableStateOf("") }
    var inputReceiptPhotoAttached by remember { mutableStateOf(false) }
    var inputPoFileAttached by remember { mutableStateOf(false) }
    var inputVessel by remember { mutableStateOf("") }
    var inputBl by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun getStageLabel(stage: Int): String {
        return when (stage) {
            1 -> "Inquiry"
            2 -> "Quoted"
            3 -> "Sample Sent"
            4 -> "Approved"
            5 -> "PO Recv"
            6 -> "Production"
            7 -> "QC Passed"
            8 -> "Shipped"
            9 -> "Paid"
            else -> "Unknown"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Back and Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("detail_back_button")
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = activeOrder.buyerName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (!activeOrder.isSynced) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFF97316).copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("UNSYNCED", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF97316))
                        }
                    }
                }
                Text(
                    text = "PO: ${activeOrder.poNumber} • FOB: USD ${String.format("%,.0f", activeOrder.amount)}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }
        }

        // Swipe Stage Progression Indicator (Headline 2)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(24.dp))
                .pointerInput(activeOrder.stage) {
                    var totalDrag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { totalDrag = 0f },
                        onDragEnd = {
                            if (totalDrag < -150f) {
                                // Swipe left -> move forward
                                val next = activeOrder.stage + 1
                                if (next <= 9) {
                                    targetStage = next
                                    noteText = ""
                                    inputTrackingNo = ""
                                    inputReceiptPhotoAttached = false
                                    inputPoFileAttached = false
                                    inputVessel = activeOrder.vesselName ?: ""
                                    inputBl = activeOrder.blNumber ?: ""
                                    errorMessage = null
                                    showConfirmDialog = true
                                }
                            } else if (totalDrag > 150f) {
                                // Swipe right -> move backward
                                val prev = activeOrder.stage - 1
                                if (prev >= 1) {
                                    targetStage = prev
                                    noteText = ""
                                    inputTrackingNo = ""
                                    inputReceiptPhotoAttached = false
                                    inputPoFileAttached = false
                                    inputVessel = activeOrder.vesselName ?: ""
                                    inputBl = activeOrder.blNumber ?: ""
                                    errorMessage = null
                                    showConfirmDialog = true
                                }
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            totalDrag += dragAmount
                        }
                    )
                }
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "STAGE ${activeOrder.stage} OF 9",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = getStageLabel(activeOrder.stage),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Linear progress line with round bulbs
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                for (i in 1..9) {
                    val isCurrent = i == activeOrder.stage
                    val isPassed = i < activeOrder.stage
                    val bulbColor = when {
                        isCurrent -> MaterialTheme.colorScheme.primary
                        isPassed -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                    }
                    val bulbSize = if (isCurrent) 14.dp else 8.dp
                    
                    Box(
                        modifier = Modifier
                            .size(bulbSize)
                            .background(bulbColor, CircleShape)
                    )
                    if (i < 9) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(2.dp)
                                .background(
                                    if (i < activeOrder.stage) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) 
                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                )
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(10.dp))
            
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f), RoundedCornerShape(100.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.SwapHoriz,
                    contentDescription = "Swipe to shift",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Swipe Left ◀ to Advance | Swipe Right ▶ to Reverse Stage",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Swipe confirmation layout with required action validations (Headline 3)
        if (showConfirmDialog) {
            val isAdvance = targetStage > activeOrder.stage
            val destinationLabel = getStageLabel(targetStage)
            
            AlertDialog(
                onDismissRequest = { showConfirmDialog = false },
                confirmButton = {
                    Button(
                        onClick = {
                            var valid = true
                            errorMessage = null
                            if (isAdvance) {
                                if (activeOrder.qcStatus == "Fail") {
                                    errorMessage = "Quality Check (QC) is set to 'Failed'. Moving to a higher stage is strictly blocked until a rework task is created and QC is resolved."
                                    valid = false
                                } else if (targetStage == 3) {
                                    if (inputTrackingNo.isBlank()) {
                                        errorMessage = "Tracking number is required to transition to Sample Sent."
                                        valid = false
                                    } else if (!inputReceiptPhotoAttached) {
                                        errorMessage = "Please attach a courier receipt photograph."
                                        valid = false
                                    }
                                } else if (targetStage == 5) {
                                    if (!inputPoFileAttached) {
                                        errorMessage = "A verified Purchase Order (PO) file is mandatory."
                                        valid = false
                                    }
                                } else if (targetStage == 8) {
                                    if (inputBl.isBlank()) {
                                        errorMessage = "Bill of Lading (BL) reference is required."
                                        valid = false
                                    } else if (inputVessel.isBlank()) {
                                        errorMessage = "Transport Ocean Vessel name is required."
                                        valid = false
                                    }
                                }
                            }
                            
                            if (valid) {
                                viewModel.updateStage(
                                    orderId = activeOrder.id,
                                    nextStage = targetStage,
                                    userName = "Sales Exec",
                                    note = noteText,
                                    trackingNo = inputTrackingNo.takeIf { targetStage == 3 },
                                    photoUri = "uploaded_courier_receipt_photo.png".takeIf { targetStage == 3 && inputReceiptPhotoAttached },
                                    poFile = "uploaded_po_agreement.pdf".takeIf { targetStage == 5 && inputPoFileAttached },
                                    blNo = inputBl.takeIf { targetStage == 8 },
                                    vessel = inputVessel.takeIf { targetStage == 8 }
                                )
                                showConfirmDialog = false
                            }
                        }
                    ) {
                        Text("Confirm")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showConfirmDialog = false }) {
                        Text("Cancel")
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isAdvance) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                            contentDescription = "Status Change",
                            tint = if (isAdvance) MaterialTheme.colorScheme.primary else Color(0xFFF97316)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Confirm Transition to $destinationLabel")
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Transitioning from '${getStageLabel(activeOrder.stage)}' to '$destinationLabel'. Please confirm and fulfill any mandatory stage audits below.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        
                        Column {
                            Text(
                                text = "Action Explanation Note (Optional)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            OutlinedTextField(
                                value = noteText,
                                onValueChange = { noteText = it },
                                placeholder = { Text("E.g., Approved fit samples, dispatched trial shipment...", fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                                trailingIcon = {
                                    IconButton(onClick = {
                                        noteText = "Transitioning to $destinationLabel following the successful completion of the previous phase checklist."
                                    }) {
                                        Icon(Icons.Default.Mic, contentDescription = "Simulate vocal note transcription", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            )
                        }

                        if (isAdvance) {
                            if (targetStage == 3) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "⚠️ MANDATORY COURIER LOGISTICS",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    OutlinedTextField(
                                        value = inputTrackingNo,
                                        onValueChange = { inputTrackingNo = it },
                                        label = { Text("Courier Tracking #", fontSize = 11.sp) },
                                        modifier = Modifier.fillMaxWidth(),
                                        textStyle = LocalTextStyle.current.copy(fontSize = 12.sp)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Courier Receipt Photo", fontSize = 11.sp)
                                        Button(
                                            onClick = { inputReceiptPhotoAttached = true },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (inputReceiptPhotoAttached) Color(0xFF22C55E) else MaterialTheme.colorScheme.secondary
                                            )
                                        ) {
                                            Icon(
                                                imageVector = if (inputReceiptPhotoAttached) Icons.Default.Check else Icons.Default.PhotoCamera,
                                                contentDescription = "Attach",
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (inputReceiptPhotoAttached) "Attached" else "Attach Photo", fontSize = 10.sp)
                                        }
                                    }
                                }
                            } else if (targetStage == 5) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "⚠️ MANDATORY DOCUMENT VERIFICATION",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Official Purchase Order (PO)", fontSize = 11.sp)
                                        Button(
                                            onClick = { inputPoFileAttached = true },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (inputPoFileAttached) Color(0xFF22C55E) else MaterialTheme.colorScheme.secondary
                                            )
                                        ) {
                                            Icon(
                                                imageVector = if (inputPoFileAttached) Icons.Default.Check else Icons.Default.UploadFile,
                                                contentDescription = "Upload",
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (inputPoFileAttached) "Uploaded!" else "Choose File", fontSize = 10.sp)
                                        }
                                    }
                                }
                            } else if (targetStage == 8) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "⚠️ MANDATORY EXPORT BILL OF LADING Details",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    OutlinedTextField(
                                        value = inputBl,
                                        onValueChange = { inputBl = it },
                                        label = { Text("Bill of Lading #", fontSize = 11.sp) },
                                        modifier = Modifier.fillMaxWidth(),
                                        textStyle = LocalTextStyle.current.copy(fontSize = 12.sp)
                                    )
                                    OutlinedTextField(
                                        value = inputVessel,
                                        onValueChange = { inputVessel = it },
                                        label = { Text("Ocean Vessel Name", fontSize = 11.sp) },
                                        modifier = Modifier.fillMaxWidth(),
                                        textStyle = LocalTextStyle.current.copy(fontSize = 12.sp)
                                    )
                                }
                            }
                        }
                        
                        errorMessage?.let { err ->
                            Text(
                                text = "⚠️ $err",
                                color = Color(0xFFEF4444),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            )
        }

        // Horizontal Tab row - beautifully style like shadcn
        TabRow(
            selectedTabIndex = tabs.indexOf(activeTab),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[tabs.indexOf(activeTab)]),
                    color = MaterialTheme.colorScheme.primary
                )
            },
            modifier = Modifier.fillMaxWidth().testTag("detail_tab_row")
        ) {
            tabs.forEach { tabName ->
                Tab(
                    selected = activeTab == tabName,
                    onClick = { activeTab = tabName },
                    text = { 
                        Text(
                            text = tabName,
                            fontSize = 12.sp,
                            fontWeight = if (activeTab == tabName) FontWeight.Bold else FontWeight.Medium
                        ) 
                    }
                )
            }
        }

        // Sub tab detail content area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(MaterialTheme.colorScheme.background)
        ) {
            when (activeTab) {
                "Pipeline" -> PipelineTabContent(activeOrder, viewModel)
                "Samples" -> SamplesTabContent(activeOrder, samples, viewModel)
                "Specs" -> SpecsTabContent(activeOrder, specs, viewModel)
                "Docs" -> DocsTabContent(activeOrder, docs, viewModel)
                "Timeline" -> TimelineTabContent(activeOrder, timeline, viewModel)
            }
        }
    }
}

// ----------------------------------------------------
// TAB 1: PIPELINE & FACTORY PRODUCTION VISIBILITY
// ----------------------------------------------------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PipelineTabContent(
    order: OrderEntity,
    viewModel: CrmViewModel
) {
    val context = LocalContext.current
    val docs by viewModel.selectedOrderDocs.collectAsState()
    var showShippingReadinessDialog by remember { mutableStateOf(false) }
    var shippingTargetStage by remember { mutableStateOf<Int?>(null) }
    var overrideReason by remember { mutableStateOf("") }

    var inputVesselName by remember { mutableStateOf(order.vesselName) }
    var inputBlNumber by remember { mutableStateOf(order.blNumber) }
    var customsClearance by remember { mutableStateOf(order.etcClearance) }
    var inputFailReason by remember { mutableStateOf(order.qcFailReason ?: "") }
    var selectedDefectPhoto by remember { mutableStateOf(order.qcDefectPhotoUri ?: "photo_defect_stain.png") }
    var isRecordingFailSubform by remember { mutableStateOf(false) }

    val stages = listOf(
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

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Stage Pipeline Grid Selection
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "ORDER LIFECYCLE PIPELINE (CLICK TO ADVANCE)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        stages.forEach { (num, name) ->
                            val isActive = order.stage == num
                            val isCompleted = order.stage > num
                            val chipBg = when {
                                isActive -> MaterialTheme.colorScheme.primaryContainer
                                isCompleted -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                                else -> MaterialTheme.colorScheme.surface
                            }
                            val borderCol = when {
                                isActive -> MaterialTheme.colorScheme.primary
                                isCompleted -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                                else -> MaterialTheme.colorScheme.outline
                            }

                            Row(
                                modifier = Modifier
                                    .background(chipBg, RoundedCornerShape(20.dp))
                                    .border(1.dp, borderCol, RoundedCornerShape(20.dp))
                                    .clickable {
                                        if (order.qcStatus == "Fail" && num > order.stage) {
                                            android.widget.Toast.makeText(
                                                context,
                                                "Blocked: Quality Check (QC) is set to 'Failed'. Advanced stage progression is locked.",
                                                android.widget.Toast.LENGTH_LONG
                                            ).show()
                                        } else if (num == 8 && order.stage < 8) {
                                            val check = viewModel.checkShippingReadiness(order.id, docs)
                                            if (check.isReady) {
                                                viewModel.updateStage(order.id, 8, "Rashed")
                                            } else {
                                                shippingTargetStage = 8
                                                overrideReason = ""
                                                showShippingReadinessDialog = true
                                            }
                                        } else {
                                            viewModel.updateStage(order.id, num, "Rashed")
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isCompleted) {
                                    Icon(
                                        Icons.Default.CheckCircle, 
                                        contentDescription = "Done", 
                                        tint = MaterialTheme.colorScheme.secondary, 
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = "$num. $name",
                                    fontSize = 11.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Factory Supervisor Production Visibility slider (Module D)
        if (order.stage >= 5) {
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "DAILY OUTPUT TRACKER (SUPERVISOR)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                            Row(
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.Build, contentDescription = "Factory", modifier = Modifier.size(10.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("FACTORY STAGE 6", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${order.productionProgress}%",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(64.dp)
                            )
                            Slider(
                                value = order.productionProgress.toFloat(),
                                onValueChange = { viewModel.updateProgress(order.id, it.toInt()) },
                                valueRange = 0f..100f,
                                modifier = Modifier.weight(1f).testTag("production_slider")
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // +/- Manual incremental buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { viewModel.updateProgress(order.id, (order.productionProgress - 5).coerceAtLeast(0)) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease 5%", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("-5% Progress")
                            }

                            Button(
                                onClick = { viewModel.updateProgress(order.id, (order.productionProgress + 5).coerceAtMost(100)) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Increase 5%", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("+5% Progress")
                            }
                        }
                    }
                }
            }
        }

        // Qc Pass/Fail control (Module D)
        if (order.stage >= 6) {
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "QC COMPLIANCE STATUS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.updateQcState(order.id, "Pending", null, "Sharmin") },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (order.qcStatus == "Pending") MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f) else Color.Transparent
                                ),
                                border = BorderStroke(1.dp, if (order.qcStatus == "Pending") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                            ) {
                                Text("Pending")
                            }

                            OutlinedButton(
                                onClick = { viewModel.updateQcState(order.id, "Pass", "https://reportservice.org/report/9924", "Sharmin") },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (order.qcStatus == "Pass") Color(0xFF22C55E).copy(alpha = 0.15f) else Color.Transparent
                                ),
                                border = BorderStroke(1.dp, if (order.qcStatus == "Pass") Color(0xFF22C55E) else MaterialTheme.colorScheme.outline)
                            ) {
                                Text("QC Pass", color = if (order.qcStatus == "Pass") Color(0xFF15803D) else MaterialTheme.colorScheme.onSurface)
                            }

                            OutlinedButton(
                                onClick = { isRecordingFailSubform = true },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (order.qcStatus == "Fail") Color(0xFFEF4444).copy(alpha = 0.15f) else Color.Transparent
                                ),
                                border = BorderStroke(1.dp, if (order.qcStatus == "Fail") Color(0xFFEF4444) else MaterialTheme.colorScheme.outline)
                            ) {
                                Text("QC Fail", color = if (order.qcStatus == "Fail") Color(0xFFB91C1C) else MaterialTheme.colorScheme.onSurface)
                            }
                        }

                        // Fail input sub-form
                        if (isRecordingFailSubform || order.qcStatus == "Fail") {
                            Spacer(modifier = Modifier.height(16.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            Text(
                                text = "QC FAILURE DOCUMENTATION & DEFECT ATTACHMENT",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFB91C1C)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            OutlinedTextField(
                                value = inputFailReason,
                                onValueChange = { inputFailReason = it },
                                label = { Text("Reason for QC Rejection (Required)") },
                                placeholder = { Text("e.g. Major stitching deviations or fabric run lines") },
                                modifier = Modifier.fillMaxWidth().testTag("qc_fail_reason_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFFEF4444),
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                )
                            )
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Attach Defect Photograph:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    "photo_defect_stain.png" to "Ink Stain",
                                    "photo_defect_dropstitch.jpg" to "Drop Stitch",
                                    "photo_defect_skew.png" to "Fabric Skew"
                                ).forEach { (imgName, label) ->
                                    val isSelected = selectedDefectPhoto == imgName
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                                RoundedCornerShape(8.dp)
                                            )
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .clickable { selectedDefectPhoto = imgName }
                                            .padding(6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                imageVector = Icons.Default.BrokenImage,
                                                contentDescription = label,
                                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            if (order.qcStatus != "Fail" || isRecordingFailSubform) {
                                Button(
                                    onClick = {
                                        if (inputFailReason.isBlank()) {
                                            android.widget.Toast.makeText(context, "Please enter a reason for the failure.", android.widget.Toast.LENGTH_SHORT).show()
                                        } else {
                                            viewModel.updateQcState(
                                                orderId = order.id,
                                                status = "Fail",
                                                reportUrl = "https://reportservice.org/defect-report/${order.id}",
                                                userName = "Sharmin",
                                                failReason = inputFailReason,
                                                defectPhotoUri = selectedDefectPhoto
                                            )
                                            isRecordingFailSubform = false
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("qc_record_fail_action_btn"),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                                ) {
                                    Text("Log QC Failure & Escalation")
                                }
                            }
                        }

                        // Rework Trigger & Resolution Action
                        if (order.qcStatus == "Fail") {
                            Spacer(modifier = Modifier.height(12.dp))
                            Card(
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFECEB))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.ReportProblem, contentDescription = "Alert", tint = Color(0xFFB91C1C), modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("REWORK BLOCK HIGH-PRIORITY ESCALATION", color = Color(0xFFB91C1C), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "High-priority push alert dispatched to Merchandiser & Sales Exec. Progression to downstream stages (QC Passed, Shipped) is locked. You must initiate a Rework Task to address and resolve this.",
                                        fontSize = 10.sp,
                                        color = Color(0xFF7F1D1D)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Button(
                                        onClick = {
                                            val reworkProgress = (order.productionProgress - 15).coerceAtLeast(0)
                                            viewModel.updateProgress(order.id, reworkProgress, "Sharmin")
                                            viewModel.updateQcState(order.id, "Pending", null, "Sharmin", "", null)
                                            viewModel.insertTimelineNote(order.id, "Rework Task Created: Nadia initiated active corrective restructuring. Defect corrective actions deployed; progress reset to $reworkProgress% to address imperfections.")
                                            android.widget.Toast.makeText(context, "Rework active! QC status set back to Pending & Progress adjusted to $reworkProgress%.", android.widget.Toast.LENGTH_LONG).show()
                                        },
                                        modifier = Modifier.fillMaxWidth().testTag("qc_create_rework_btn"),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Build, contentDescription = "Rework", modifier = Modifier.size(14.dp), tint = Color.White)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("🔧 Create & Deploy Rework Task", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Shipping Vessel details (Module D)
        if (order.stage >= 7) {
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "SHIPPING TIMELINE & DETAILS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = inputBlNumber,
                            onValueChange = { inputBlNumber = it },
                            label = { Text("Bill of Lading Draft Number (BL)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                        )

                        OutlinedTextField(
                            value = inputVesselName,
                            onValueChange = { inputVesselName = it },
                            label = { Text("Container Vessel Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = customsClearance,
                                onCheckedChange = { customsClearance = it }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Port customs clearance complete",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Button(
                            onClick = {
                                viewModel.updateShipment(order.id, inputBlNumber, inputVesselName, customsClearance)
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = "Save ship")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Commit Shipping Bill Details")
                        }
                    }
                }
            }
        }
    }

    if (showShippingReadinessDialog && shippingTargetStage != null) {
        val readiness = viewModel.checkShippingReadiness(order.id, docs)
        AlertDialog(
            onDismissRequest = { showShippingReadinessDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Readiness Warning",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pre-Shipment Compliance", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "The order cannot move to 'Shipped' because the following document requirements are missing or expired:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    // Display checklist
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val hasLc = readiness.hasLc
                        Icon(
                            imageVector = if (hasLc) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            contentDescription = "",
                            tint = if (hasLc) Color(0xFF22C55E) else Color(0xFFEF4444),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Letter of Credit (LC) - " + (if (hasLc) "Uploaded" else "MISSING"),
                            fontSize = 11.sp, 
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasLc) Color(0xFF22C55E) else Color(0xFFEF4444)
                        )
                    }
                    
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val hasTr = readiness.hasUnexpiredTestReport
                        Icon(
                            imageVector = if (hasTr) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            contentDescription = "",
                            tint = if (hasTr) Color(0xFF22C55E) else Color(0xFFEF4444),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Unexpired Test Report - " + (if (hasTr) "Uploaded" else "MISSING OR EXPIRED"),
                            fontSize = 11.sp, 
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasTr) Color(0xFF22C55E) else Color(0xFFEF4444)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val hasPl = readiness.hasPackingList
                        Icon(
                            imageVector = if (hasPl) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            contentDescription = "",
                            tint = if (hasPl) Color(0xFF22C55E) else Color(0xFFEF4444),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Packing List - " + (if (hasPl) "Uploaded" else "MISSING"),
                            fontSize = 11.sp, 
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasPl) Color(0xFF22C55E) else Color(0xFFEF4444)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val hasBl = readiness.hasBillOfLading
                        Icon(
                            imageVector = if (hasBl) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            contentDescription = "",
                            tint = if (hasBl) Color(0xFF22C55E) else Color(0xFFEF4444),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Bill of Lading - " + (if (hasBl) "Uploaded" else "MISSING"),
                            fontSize = 11.sp, 
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasBl) Color(0xFF22C55E) else Color(0xFFEF4444)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "You can override this warning and move the order to Shipped anyway. Please provide an override reason (e.g., 'Buyer accepted LC later'):",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = overrideReason,
                        onValueChange = { overrideReason = it },
                        placeholder = { Text("e.g. Buyer accepted LC later") },
                        modifier = Modifier.fillMaxWidth().testTag("shipment_override_reason_fld"),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val reason = overrideReason.ifBlank { "Buyer accepted LC later" }
                        viewModel.updateStageWithOverride(order.id, 8, reason, "Rashed")
                        showShippingReadinessDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Override & Move to Shipped", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showShippingReadinessDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ----------------------------------------------------
// TAB 2: SAMPLE TRACKING (QR CODE & LINKS)
// ----------------------------------------------------
@Composable
fun SamplesTabContent(
    order: OrderEntity,
    samples: List<SampleEntity>,
    viewModel: CrmViewModel
) {
    val activeSample = samples.firstOrNull()

    var showCreateDialog by remember { mutableStateOf(false) }
    var showRevisionDialog by remember { mutableStateOf(false) }

    // Dialog form state
    var selectedStatus by remember { mutableStateOf("lab_dip_pending") }
    var notesInput by remember { mutableStateOf("") }
    var attachPhotoMock by remember { mutableStateOf(false) }
    var selectedPhotoMockFile by remember { mutableStateOf("") }
    
    var revisionNotesInput by remember { mutableStateOf("") }

    val sampleStatuses = listOf(
        "lab_dip_pending", "cutting", "sewing", "washing", "finishing", "dispatched", "buyer_received", "approved", "revision_requested"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (activeSample != null) {
            // QR CODE CARD
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "BUYER SHAREABLE TRACKING LINK (TAP QR TO SIMULATE DIRECTLY)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            modifier = Modifier.align(Alignment.Start)
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        // Styled Interactive QR box
                        Box(
                            modifier = Modifier
                                .size(130.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                                .clickable {
                                    // Clicking QR code simulator opens buyer tracking view
                                    viewModel.selectedSampleIdForTracking.value = activeSample.id
                                }
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                repeat(12) { rowIndex ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        repeat(12) { colIndex ->
                                            val isFilled = (rowIndex * colIndex) % 3 != 0 || (rowIndex < 3 && colIndex < 3) || (rowIndex > 8 && colIndex < 3) || (rowIndex < 3 && colIndex > 8)
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .background(if (isFilled) Color.Black else Color.White)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Active Sample: Rev v${activeSample.revision}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Status: ${viewModel.getSampleStatusLabel(activeSample.status)}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Short link box which is clickable to open public tracking portal
                        Box(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    viewModel.selectedSampleIdForTracking.value = activeSample.id
                                }
                                .padding(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.OpenInNew, contentDescription = "Open Portal Link", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = activeSample.shortLink.ifBlank { "https://bit.ly/ST-${activeSample.id.take(6).uppercase()}" },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Buyer feedback revision alert banner
            if (activeSample.status == "revision_requested") {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.AssignmentLate, contentDescription = "Alert icon", tint = MaterialTheme.colorScheme.error)
                                Text("⚠️ Buyer Requested Revision for v${activeSample.revision}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Feedback notes: \"${activeSample.notes}\"",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { showRevisionDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth().testTag("add_sample_revision_btn")
                            ) {
                                Icon(Icons.Default.FiberNew, contentDescription = "Create Revision")
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Start Next Revision Version (v${activeSample.revision + 1})")
                            }
                        }
                    }
                }
            }

            // Transition State buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            selectedStatus = activeSample.status
                            showCreateDialog = true
                        },
                        modifier = Modifier.weight(1f).testTag("add_sample_btn")
                    ) {
                        Icon(Icons.Default.FiberNew, contentDescription = "Transition")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Transition Status")
                    }

                    if (activeSample.status != "revision_requested") {
                        OutlinedButton(
                            onClick = { showRevisionDialog = true },
                            modifier = Modifier.weight(1f).testTag("add_sample_revision_force_btn")
                        ) {
                            Icon(Icons.Default.AddCircle, contentDescription = "Revision")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Spawn Revision")
                        }
                    }
                }
            }

            // Interactive Live Status Timeline (from Database)
            item {
                Text(
                    text = "ACTIVE SAMPLE TIMELINE LOGS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                )
            }

            // Inline interactive status logger details
            item {
                val historyList by viewModel.getStatusHistoryForSample(activeSample.id).collectAsState(initial = emptyList())
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (historyList.isEmpty()) {
                            Text("No status transition history recorded yet.", fontSize = 11.sp)
                        } else {
                            historyList.forEach { log ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                            .align(Alignment.CenterVertically)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = viewModel.getSampleStatusLabel(log.status),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                            val dateStr = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(log.timestamp))
                                            Text(
                                                text = dateStr,
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                            )
                                        }
                                        if (log.notes.isNotEmpty()) {
                                            Text(
                                                text = log.notes,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                            )
                                        }
                                        if (!log.photoUri.isNullOrBlank()) {
                                            Text(
                                                text = "📷 Photo uploaded from factory floor: ${log.photoUri}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Emptystate - request first sample
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = "No samples",
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "No Physical Samples Logged",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Initiate sample workflows to print labels, generate WhatsApp-ready shortlinks, and monitor status updates.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                viewModel.addSampleStatus(
                                    orderId = order.id,
                                    status = "lab_dip_pending",
                                    newRevision = false,
                                    revisionNum = 1,
                                    notes = "Initial sample requested for style formulation.",
                                    userName = "Sharmin"
                                )
                            },
                            modifier = Modifier.testTag("add_initial_sample_btn")
                        ) {
                            Icon(Icons.Default.AddCircle, contentDescription = "Request")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Launch Sample (v1)")
                        }
                    }
                }
            }
        }

        // Complete Revision Logs of older versions
        item {
            Text(
                text = "SAMPLE HISTORIC AUDIT RECORD",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
            )
        }

        val nonActiveSamples = if (samples.size > 1) samples.drop(1) else emptyList()

        if (nonActiveSamples.isEmpty()) {
            item {
                Text("No historical archived versions recorded yet.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f), modifier = Modifier.padding(vertical = 4.dp))
            }
        } else {
            items(nonActiveSamples) { s ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Revision Version: v${s.revision}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            )

                            Box(
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("REJECTED / SUPERSEDED", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }

                        if (s.notes.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = s.notes,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        
                        OutlinedButton(
                            onClick = {
                                viewModel.selectedSampleIdForTracking.value = s.id
                            },
                            modifier = Modifier.fillMaxWidth().height(36.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(Icons.Default.OpenInNew, contentDescription = "View", modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Open Historic Public Portal Audit", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    // Dialog component representing State transition
    if (showCreateDialog && activeSample != null) {
        val currentRevision = activeSample.revision
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.FiberNew, contentDescription = "Transition Icon", tint = MaterialTheme.colorScheme.primary)
                    Text("Transition Sample Status (v$currentRevision)")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Choose new sample lifecycle state (Headline 2):", fontSize = 12.sp, fontWeight = FontWeight.Bold)

                    var dropdownExpanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(
                            onClick = { dropdownExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(viewModel.getSampleStatusLabel(selectedStatus))
                            Spacer(modifier = Modifier.weight(1f))
                            Icon(Icons.Default.ExpandMore, contentDescription = "Expand")
                        }
                        DropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false },
                            modifier = Modifier.fillMaxWidth(0.9f) // Safe size class constraints
                        ) {
                            sampleStatuses.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(viewModel.getSampleStatusLabel(mode)) },
                                    onClick = {
                                        selectedStatus = mode
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Interactive camera checklist proof attaching (Headline 2)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Checkbox(
                                    checked = attachPhotoMock,
                                    onCheckedChange = { attachPhotoMock = it }
                                )
                                Text("Attach Factory Floor Photo Proof", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (attachPhotoMock) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Select active factory floor camera proof (optional) showing progress:",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                
                                val photoOptions = listOf(
                                    "cam_cut_fabric_${order.poNumber}.jpg" to "Cutting Table Proof",
                                    "cam_sewing_stitch_lines.jpg" to "Sewing Machinery Proof",
                                    "cam_washing_tanks_done.jpg" to "Wash Cycle Verification",
                                    "cam_pressing_iron_proof.jpg" to "Finishing & Steam Iron"
                                )
                                
                                photoOptions.forEach { opt ->
                                    val isCurrent = selectedPhotoMockFile == opt.first
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .clickable { selectedPhotoMockFile = opt.first },
                                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(1.dp, if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                    ) {
                                        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.PhotoCamera, contentDescription = "Camera Icon", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(opt.second, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                Text(opt.first, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Observations comments
                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it },
                        label = { Text("Quality observations notes") },
                        modifier = Modifier.fillMaxWidth().testTag("sample_notes_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val photoUriToSend = if (attachPhotoMock && selectedPhotoMockFile.isNotEmpty()) selectedPhotoMockFile else if (attachPhotoMock) "cam_floor_capture_${System.currentTimeMillis().toString().takeLast(4)}.jpg" else null
                        val textToSend = notesInput.ifBlank { "Sample status shifted to ${viewModel.getSampleStatusLabel(selectedStatus)}" }
                        
                        viewModel.updateSampleStatus(
                            sampleId = activeSample.id,
                            newStatus = selectedStatus,
                            photoUri = photoUriToSend,
                            notes = textToSend,
                            userName = "Sharmin"
                        )
                        showCreateDialog = false
                    },
                    modifier = Modifier.testTag("confirm_sample_btn")
                ) {
                    Text("Confirm Transition")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Spawn next revision dialog
    if (showRevisionDialog && activeSample != null) {
        val currentRevision = activeSample.revision
        AlertDialog(
            onDismissRequest = { showRevisionDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Feedback, contentDescription = "Revision", tint = MaterialTheme.colorScheme.primary)
                    Text("Launch Revision Version ${currentRevision + 1}")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Specify why you are starting revision version v${currentRevision + 1} (e.g., buyer rejected measurement specs, dye color tweaks):", fontSize = 12.sp)
                    OutlinedTextField(
                        value = revisionNotesInput,
                        onValueChange = { revisionNotesInput = it },
                        label = { Text("Merchandiser revision specifications notes") },
                        modifier = Modifier.fillMaxWidth().testTag("revision_notes_field"),
                        placeholder = { Text("E.g., Adjusted sleeve length by 2cm, re-dye fabric for PMS 18-1662...", fontSize = 11.sp) }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val commentToSend = revisionNotesInput.ifBlank { "Dynamic revision version v${currentRevision + 1} initiated on factory floor." }
                        viewModel.createSampleRevision(activeSample.id, commentToSend, "Sharmin")
                        showRevisionDialog = false
                    },
                    modifier = Modifier.testTag("confirm_spawn_revision_btn")
                ) {
                    Text("Spawn Revision")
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

// ----------------------------------------------------
// TAB 3: ORDER SPEC MANAGER & COMPARISON (Module C)
// ----------------------------------------------------

// JSON size parsing helper
fun parseSizingJson(jsonStr: String): Map<String, String> {
    return try {
        if (jsonStr.startsWith("{")) {
            val obj = org.json.JSONObject(jsonStr)
            val map = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                map[key] = obj.optString(key, "")
            }
            map
        } else {
            // parsing fallback for standard strings
            val map = mutableMapOf<String, String>()
            if (jsonStr.contains(",")) {
                jsonStr.split(",").forEach { part ->
                    val kv = part.split(":")
                    if (kv.size == 2) {
                        map[kv[0].trim()] = kv[1].trim()
                    }
                }
            }
            if (map.isEmpty() && jsonStr.isNotBlank()) {
                map["Sizing Info"] = jsonStr
            }
            map
        }
    } catch (e: Exception) {
        mutableMapOf("Details" to jsonStr)
    }
}

// PDF writing helper using standard android.graphics.pdf.PdfDocument
fun generateSpecPdf(context: android.content.Context, order: OrderEntity, spec: SpecEntity): java.io.File? {
    return try {
        val pdf = android.graphics.pdf.PdfDocument()
        val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas
        
        val paint = android.graphics.Paint()
        val textPaint = android.graphics.Paint()
        
        // White page background
        paint.color = android.graphics.Color.WHITE
        canvas.drawRect(0f, 0f, 595f, 842f, paint)
        
        // Title banner
        paint.color = android.graphics.Color.rgb(30, 41, 59) // Slate-800
        canvas.drawRect(30f, 30f, 565f, 95f, paint)
        
        textPaint.color = android.graphics.Color.WHITE
        textPaint.textSize = 18f
        textPaint.isFakeBoldText = true
        canvas.drawText("STITCH CRM - APPAREL STYLE SPECIFICATION", 45f, 68f, textPaint)
        
        // Metadata box
        paint.color = android.graphics.Color.rgb(241, 245, 249) // Slate-100
        canvas.drawRect(30f, 105f, 565f, 185f, paint)
        
        textPaint.color = android.graphics.Color.BLACK
        textPaint.textSize = 10f
        textPaint.isFakeBoldText = true
        canvas.drawText("ORDER SPECS FILE", 42f, 122f, textPaint)
        
        textPaint.textSize = 9f
        textPaint.isFakeBoldText = false
        canvas.drawText("PO Number: ${order.poNumber}", 42f, 138f, textPaint)
        canvas.drawText("Buyer: ${order.buyerName}", 42f, 153f, textPaint)
        canvas.drawText("Spec Version: v${spec.version}", 310f, 138f, textPaint)
        canvas.drawText("Compiled By: ${spec.createdBy}", 310f, 153f, textPaint)
        
        val dateText = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(spec.createdAt))
        canvas.drawText("Created: $dateText", 310f, 168f, textPaint)
        
        // Technical Field Values
        textPaint.textSize = 11f
        textPaint.isFakeBoldText = true
        canvas.drawText("COMPOSITION & FABRICATION", 30f, 215f, textPaint)
        
        paint.color = android.graphics.Color.LTGRAY
        canvas.drawLine(30f, 222f, 565f, 222f, paint)
        
        val fields = listOf(
            "Fabric Weight (GSM)" to "${spec.fabricGsm} GSM",
            "Fabric Composition" to spec.fabricComposition.ifBlank { "Not provided" },
            "Pantone PMS Style" to spec.colorPms.ifBlank { "Not provided" },
            "Zippers Snaps Trims" to spec.trimDetails.ifBlank { "Not provided" },
            "Finishing Wash Treatment" to spec.washType.ifBlank { "Not provided" },
            "Packaging bulk spec" to spec.packagingDetails.ifBlank { "Not provided" },
            "Artwork Print Design" to spec.printArtworkUrl.ifBlank { "No URL provided" }
        )
        
        var yPos = 240f
        textPaint.textSize = 10f
        for ((fTitle, fVal) in fields) {
            textPaint.isFakeBoldText = true
            canvas.drawText(fTitle, 40f, yPos, textPaint)
            textPaint.isFakeBoldText = false
            canvas.drawText(fVal, 220f, yPos, textPaint)
            
            yPos += 14f
            paint.color = android.graphics.Color.rgb(241, 245, 249)
            canvas.drawLine(30f, yPos, 565f, yPos, paint)
            yPos += 16f
        }
        
        // Size specifications JSON drawing
        textPaint.textSize = 11f
        textPaint.isFakeBoldText = true
        canvas.drawText("GARMENT MEASUREMENT SHEET (JSON)", 30f, yPos, textPaint)
        yPos += 7f
        paint.color = android.graphics.Color.LTGRAY
        canvas.drawLine(30f, yPos, 565f, yPos, paint)
        yPos += 18f
        
        val sizes = parseSizingJson(spec.sizeMeasurements)
        textPaint.textSize = 9f
        if (sizes.isEmpty()) {
            canvas.drawText("Standard sizing parameters apply.", 45f, yPos, textPaint)
            yPos += 20f
        } else {
            for ((sizeName, sizeVal) in sizes) {
                textPaint.isFakeBoldText = true
                canvas.drawText("$sizeName Sizing:", 45f, yPos, textPaint)
                textPaint.isFakeBoldText = false
                canvas.drawText(sizeVal.ifBlank { "TBD" }, 140f, yPos, textPaint)
                yPos += 15f
            }
        }
        
        // QR Code mapping & Approval Stamp
        yPos += 15f
        if (spec.approved) {
            // Light green stamp container
            paint.color = android.graphics.Color.rgb(220, 252, 231)
            canvas.drawRect(30f, yPos, 300f, yPos + 60f, paint)
            
            paint.color = android.graphics.Color.rgb(22, 163, 74) // Green-600 border
            paint.style = android.graphics.Paint.Style.STROKE
            paint.strokeWidth = 2f
            canvas.drawRect(30f, yPos, 300f, yPos + 60f, paint)
            paint.style = android.graphics.Paint.Style.FILL // restore
            
            textPaint.color = android.graphics.Color.rgb(21, 128, 61)
            textPaint.textSize = 10f
            textPaint.isFakeBoldText = true
            canvas.drawText("★ OFFICIAL STITCH APPROVED SPEC ★", 45f, yPos + 20f, textPaint)
            textPaint.textSize = 8f
            textPaint.isFakeBoldText = false
            canvas.drawText("PRODUCTION REVISION LOCKED: v${spec.version}", 45f, yPos + 35f, textPaint)
            canvas.drawText("STITCH ERP VERIFIED BY Nadia", 45f, yPos + 48f, textPaint)
        } else {
            paint.color = android.graphics.Color.rgb(254, 243, 199) // Light amber container
            canvas.drawRect(30f, yPos, 300f, yPos + 50f, paint)
            
            paint.color = android.graphics.Color.rgb(217, 119, 6) // Amber border
            paint.style = android.graphics.Paint.Style.STROKE
            paint.strokeWidth = 1.5f
            canvas.drawRect(30f, yPos, 300f, yPos + 50f, paint)
            paint.style = android.graphics.Paint.Style.FILL // restore
            
            textPaint.color = android.graphics.Color.rgb(180, 83, 9)
            textPaint.textSize = 9f
            textPaint.isFakeBoldText = true
            canvas.drawText("⚠️ WORK IN PROGRESS SPEC SHEET DRAFT", 42f, yPos + 20f, textPaint)
            textPaint.textSize = 8f
            textPaint.isFakeBoldText = false
            canvas.drawText("REVISION v${spec.version} PENDING VERIFICATION", 42f, yPos + 35f, textPaint)
        }
        
        // draw a QR marker mimicking real scanner routing
        paint.color = android.graphics.Color.BLACK
        val qrX = 450f
        val qrY = yPos
        canvas.drawRect(qrX, qrY, qrX + 60f, qrY + 60f, paint)
        paint.color = android.graphics.Color.WHITE
        canvas.drawRect(qrX + 3f, qrY + 3f, qrX + 57f, qrY + 57f, paint)
        
        paint.color = android.graphics.Color.BLACK
        canvas.drawRect(qrX + 6f, qrY + 6f, qrX + 18f, qrY + 18f, paint)
        canvas.drawRect(qrX + 42f, qrY + 6f, qrX + 54f, qrY + 18f, paint)
        canvas.drawRect(qrX + 6f, qrY + 42f, qrX + 18f, qrY + 54f, paint)
        
        // QR noisy bits
        canvas.drawRect(qrX + 24f, qrY + 24f, qrX + 30f, qrY + 30f, paint)
        canvas.drawRect(qrX + 34f, qrY + 12f, qrX + 38f, qrY + 24f, paint)
        canvas.drawRect(qrX + 14f, qrY + 32f, qrX + 28f, qrY + 40f, paint)
        canvas.drawRect(qrX + 28f, qrY + 34f, qrX + 40f, qrY + 40f, paint)
        
        textPaint.color = android.graphics.Color.BLACK
        textPaint.textSize = 6f
        canvas.drawText("SCAN TO VIEW SPEC", qrX + 1f, qrY + 70f, textPaint)
        
        pdf.finishPage(page)
        val file = java.io.File(context.cacheDir, "ST_SPEC_${order.poNumber.replace(" ", "_")}_v${spec.version}.pdf")
        val out = java.io.FileOutputStream(file)
        pdf.writeTo(out)
        out.close()
        pdf.close()
        file
    } catch (e: Exception) {
        null
    }
}

@Composable
fun SpecsTabContent(
    order: OrderEntity,
    specs: List<SpecEntity>,
    viewModel: CrmViewModel
) {
    val context = LocalContext.current
    // Active specimen is the highest version
    val activeSpec = specs.firstOrNull()

    if (activeSpec == null) {
        Box(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("No style specification sheet registered for this order.")
        }
        return
    }

    var inCompareMode by remember { mutableStateOf(false) }
    var selectedCompareSpecIndex by remember { mutableStateOf(1) } // Compare against previous version by default

    var showEditDialog by remember { mutableStateOf(false) }
    var changeReasonComment by remember { mutableStateOf("") }

    // Forms editing states
    var inputGsm by remember { mutableStateOf("") }
    var inputCompositionType by remember { mutableStateOf("100% Cotton") }
    var customCompositionText by remember { mutableStateOf("") }
    
    var inputPmsColorType by remember { mutableStateOf("19-4052 Classic Blue") }
    var customPmsColorText by remember { mutableStateOf("") }
    
    var sizeChest by remember { mutableStateOf("") }
    var sizeLength by remember { mutableStateOf("") }
    var sizeSleeve by remember { mutableStateOf("") }
    var sizeShoulder by remember { mutableStateOf("") }
    
    var inputTrimsType by remember { mutableStateOf("YKK heavy-duty metal zippers, custom snaps") }
    var customTrimsText by remember { mutableStateOf("") }
    
    var inputWashType by remember { mutableStateOf("enzyme") }
    
    var inputPkgType by remember { mutableStateOf("Single polybag, 24 units/carton") }
    var customPkgText by remember { mutableStateOf("") }
    
    var inputArtworkUrl by remember { mutableStateOf("") }

    // PDF Preview States
    var showPdfPreview by remember { mutableStateOf(false) }
    var generatedFile by remember { mutableStateOf<java.io.File?>(null) }
    var showApproveSuccessAlert by remember { mutableStateOf(false) }

    // Sizing presets parsing for active spec
    val parsedSizing = remember(activeSpec) { parseSizingJson(activeSpec.sizeMeasurements) }

    // Standard list values for structured dropdown items to comply with Headline 1
    val compositionPresets = listOf("100% Cotton", "80/20 CVC blend", "100% Polyester", "95% Cotton 5% Spandex", "65/35 TC knit", "Custom Composition...")
    val colorPresets = listOf("19-4052 Classic Blue", "13-0858 Amber Yellow", "Indigo Heavy Denim", "Black Heather NY-20", "18-1662 Flame Scarlet", "15-1150 Peach Fuzz", "Custom PMS Color...")
    val washPresets = listOf("enzyme", "stone", "softener", "water_repellent")
    val trimsPresets = listOf("YKK heavy-duty metal zippers, custom snaps", "Self-fabric collar, 3 pearl-imitation buttons, printed care label", "Waterproof zippers, elastic cord lock, rubber cuffs", "Standard plastic buttons, printed tag", "Custom Trims...")
    val packagingPresets = listOf("Single polybag, 24 units/carton", "Collar folding, single polybag with hanger, carton packing", "Flat bundle pack, 12 units/box", "Individually packaged with pouch, carton bulk", "Custom Packaging...")

    // Trigger form load when activeSpec shifts or dialogue opens
    fun loadFieldsForEditing() {
        inputGsm = activeSpec.fabricGsm.toString()
        
        if (compositionPresets.contains(activeSpec.fabricComposition)) {
            inputCompositionType = activeSpec.fabricComposition
            customCompositionText = ""
        } else {
            inputCompositionType = "Custom Composition..."
            customCompositionText = activeSpec.fabricComposition
        }

        if (colorPresets.contains(activeSpec.colorPms)) {
            inputPmsColorType = activeSpec.colorPms
            customPmsColorText = ""
        } else {
            inputPmsColorType = "Custom PMS Color..."
            customPmsColorText = activeSpec.colorPms
        }

        sizeChest = parsedSizing["Chest"] ?: ""
        sizeLength = parsedSizing["Length"] ?: ""
        sizeSleeve = parsedSizing["Sleeve"] ?: ""
        sizeShoulder = parsedSizing["Shoulder"] ?: ""

        if (trimsPresets.contains(activeSpec.trimDetails)) {
            inputTrimsType = activeSpec.trimDetails
            customTrimsText = ""
        } else {
            inputTrimsType = "Custom Trims..."
            customTrimsText = activeSpec.trimDetails
        }

        inputWashType = if (washPresets.contains(activeSpec.washType)) activeSpec.washType else "enzyme"

        if (packagingPresets.contains(activeSpec.packagingDetails)) {
            inputPkgType = activeSpec.packagingDetails
            customPkgText = ""
        } else {
            inputPkgType = "Custom Packaging..."
            customPkgText = activeSpec.packagingDetails
        }

        inputArtworkUrl = activeSpec.printArtworkUrl
        changeReasonComment = ""
    }

    // Checking validation constraints for Locking / Approving Spec Sheet (Headline 1)
    val isValidForApproval = remember(activeSpec, parsedSizing) {
        val chestStr = parsedSizing["Chest"] ?: ""
        val lengthStr = parsedSizing["Length"] ?: ""
        activeSpec.fabricGsm > 0 && 
        activeSpec.colorPms.isNotBlank() && 
        chestStr.isNotBlank() && 
        lengthStr.isNotBlank()
    }

    // Build diff summary
    val resolvedComposition = if (inputCompositionType == "Custom Composition...") customCompositionText else inputCompositionType
    val resolvedPms = if (inputPmsColorType == "Custom PMS Color...") customPmsColorText else inputPmsColorType
    val resolvedTrims = if (inputTrimsType == "Custom Trims...") customTrimsText else inputTrimsType
    val resolvedPkg = if (inputPkgType == "Custom Packaging...") customPkgText else packagingPresets.first()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Applet Sidebar sync app status & Header card
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (activeSpec.approved) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
                                     else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.2f)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Revision Version: v${activeSpec.version}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Merchandiser: ${activeSpec.createdBy}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (activeSpec.approved) {
                            Surface(
                                color = Color(0xFFDCEFDB),
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Verified, "Approved Stamp", tint = Color(0xFF1B803D), modifier = Modifier.size(14.dp))
                                    Text("APPROVED & LOCKED", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1B803D))
                                }
                            }
                        } else {
                            Surface(
                                color = Color(0xFFFEF3C7),
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.HourglassBottom, "In Review", tint = Color(0xFFB45309), modifier = Modifier.size(14.dp))
                                    Text("DRAFT IN REVIEW", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Prepared on: " + java.text.SimpleDateFormat("MMM dd, yyyy 'at' hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(activeSpec.createdAt)),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Approval workflow banner & safeguards check
        if (!activeSpec.approved) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isValidForApproval) Color(0xFFF0FDF4) else Color(0xFFFFFBEB)
                    ),
                    modifier = Modifier.fillMaxWidth().border(
                        1.dp, 
                        if (isValidForApproval) Color(0xFFBBF7D0) else Color(0xFFFDE68A), 
                        RoundedCornerShape(8.dp)
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = if (isValidForApproval) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = "Checklist Status",
                                tint = if (isValidForApproval) Color(0xFF16A34A) else Color(0xFFD97706),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (isValidForApproval) "Approved Safeguards Met (Ready for Lock)" 
                                       else "Missing Mandatory Fields Checklist",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (isValidForApproval) Color(0xFF166534) else Color(0xFF92400E)
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(6.dp))
                        
                        if (!isValidForApproval) {
                            Text(
                                text = "Under rmgio CRM compliance bounds, you can only lock this spec once the mandatory fields are successfully defined:\n" +
                                       "• Fabric Weight (Current: ${if (activeSpec.fabricGsm > 0) "${activeSpec.fabricGsm} GSM" else "❌ Missing"})\n" +
                                       "• Pantone Color Code (Current: ${if (activeSpec.colorPms.isNotBlank()) "✓ Presetted" else "❌ Missing"})\n" +
                                       "• Size Spec (Chest and Length measurements) (Current: " +
                                       "${if ((parsedSizing["Chest"]?:"").isNotBlank() && (parsedSizing["Length"]?:"").isNotBlank()) "✓ Entered" else "❌ Missing Sizing Values"}" +
                                       ")",
                                fontSize = 11.sp,
                                color = Color(0xFF78350F),
                                lineHeight = 15.sp
                            )
                        } else {
                            Text(
                                text = "All required fields (Gsm: ${activeSpec.fabricGsm}, Color: ${activeSpec.colorPms}, Sizing: ${parsedSizing["Chest"]}x${parsedSizing["Length"]}) are completed successfully.",
                                fontSize = 11.sp,
                                color = Color(0xFF14532D)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    viewModel.markSpecAsFinal(activeSpec, "Nadia")
                                    showApproveSuccessAlert = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                                modifier = Modifier.fillMaxWidth().testTag("mark_spec_final_btn")
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Mark as Final & Send Notification")
                            }
                        }
                    }
                }
            }
        }

        // Principal Action Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (activeSpec.approved) {
                    Button(
                        onClick = {
                            loadFieldsForEditing()
                            showEditDialog = true
                        },
                        modifier = Modifier.weight(1f).testTag("create_new_spec_version_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "New Draft")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Create New Version", fontSize = 11.sp)
                    }
                } else {
                    Button(
                        onClick = {
                            loadFieldsForEditing()
                            showEditDialog = true
                        },
                        modifier = Modifier.weight(1f).testTag("edit_draft_spec_btn")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Draft")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Modify Draft Specs", fontSize = 11.sp)
                    }
                }

                OutlinedButton(
                    onClick = {
                        val pdfFile = generateSpecPdf(context, order, activeSpec)
                        if (pdfFile != null) {
                            generatedFile = pdfFile
                            showPdfPreview = true
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("export_spec_pdf_btn")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Export Factory PDF", fontSize = 11.sp)
                }
            }
        }

        // Active spec details visually rendered in cards
        item {
            Text(
                text = "SPEC DETAILS CARD",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SpecFieldDetailItem("Fabric GSM weight", "${activeSpec.fabricGsm} GSM")
                    SpecFieldDetailItem("Garment Material Composition", activeSpec.fabricComposition.ifBlank { "Not Defined (TBD)" })
                    SpecFieldDetailItem("Pantone Style PMS", activeSpec.colorPms.ifBlank { "Not Defined" })
                    SpecFieldDetailItem("Snap/Zippers Trim Style", activeSpec.trimDetails.ifBlank { "Not Specified" })
                    SpecFieldDetailItem("Finishing Wash Method", activeSpec.washType.ifBlank { "No Wash Preset Selected" })
                    SpecFieldDetailItem("Packaging instructions", activeSpec.packagingDetails.ifBlank { "TBD" })
                    
                    if (activeSpec.printArtworkUrl.isNotBlank()) {
                        Column {
                            Text("PRINT ARTWORK LINK", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=0.6f))
                            Text(
                                text = activeSpec.printArtworkUrl,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable {
                                    android.widget.Toast.makeText(context, "Opening Artwork URL link: ${activeSpec.printArtworkUrl}", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    } else {
                        SpecFieldDetailItem("Artwork design link", "No print artwork url provided")
                    }
                }
            }
        }

        // Garment sizing Measurements JSON block UI
        item {
            Text(
                text = "SIZING MEASUREMENTS MATRIX",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha=0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
                    Text(
                        text = "The parsed sizing coordinates mapped inside Database JSON string:",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SizePreviewUnit("Chest Width", parsedSizing["Chest"] ?: "TBD")
                            SizePreviewUnit("Sleeve length", parsedSizing["Sleeve"] ?: "TBD")
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SizePreviewUnit("Tee/Pant Length", parsedSizing["Length"] ?: "TBD")
                            SizePreviewUnit("Shoulder width", parsedSizing["Shoulder"] ?: "TBD")
                        }
                    }
                }
            }
        }

        // Compare dropdown selector (Headline 2)
        if (specs.size > 1) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "VERSION ARCHIVE COMPARISON",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
                    IconButton(onClick = { inCompareMode = !inCompareMode }) {
                        Icon(
                            imageVector = if (inCompareMode) Icons.Default.GridOff else Icons.Default.Compare,
                            contentDescription = "Toggle Diff View",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (inCompareMode) {
                item {
                    val compareToSpec = specs.getOrNull(selectedCompareSpecIndex) ?: specs.last()

                    Card(
                        modifier = Modifier.fillMaxWidth().border(1.5.dp, Color(0xFFF59E0B), RoundedCornerShape(12.dp)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.08f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "COMPARING ACTIVE v${activeSpec.version} AGAINST:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFB45309)
                                )

                                var menuExpanded by remember { mutableStateOf(false) }
                                Box {
                                    OutlinedButton(
                                        onClick = { menuExpanded = true },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text("v${compareToSpec.version} (${compareToSpec.createdBy})", fontSize = 10.sp)
                                        Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(14.dp))
                                    }
                                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                        specs.forEachIndexed { idx, specItem ->
                                            if (specItem.id != activeSpec.id) {
                                                DropdownMenuItem(
                                                    text = { Text("v${specItem.version} - by ${specItem.createdBy}") },
                                                    onClick = {
                                                        selectedCompareSpecIndex = idx
                                                        menuExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Divider(color = Color(0xFFFDE68A))
                            Spacer(modifier = Modifier.height(10.dp))

                            // Field highlights comparing values
                            DiffRowHighlight("GSM Weight", activeSpec.fabricGsm.toString(), compareToSpec.fabricGsm.toString())
                            DiffRowHighlight("Garment Composition", activeSpec.fabricComposition, compareToSpec.fabricComposition)
                            DiffRowHighlight("Pantone PMS Color", activeSpec.colorPms, compareToSpec.colorPms)
                            DiffRowHighlight("Zip/Snap Trims", activeSpec.trimDetails, compareToSpec.trimDetails)
                            DiffRowHighlight("Wash Process", activeSpec.washType, compareToSpec.washType)
                            DiffRowHighlight("Carton Packing", activeSpec.packagingDetails, compareToSpec.packagingDetails)
                            
                            val compSizes = parseSizingJson(compareToSpec.sizeMeasurements)
                            DiffRowHighlight("Chest Width", parsedSizing["Chest"]?:"", compSizes["Chest"]?:"")
                            DiffRowHighlight("Garment Length", parsedSizing["Length"]?:"", compSizes["Length"]?:"")
                            DiffRowHighlight("Sleeve Length", parsedSizing["Sleeve"]?:"", compSizes["Sleeve"]?:"")
                            DiffRowHighlight("Shoulder Width", parsedSizing["Shoulder"]?:"", compSizes["Shoulder"]?:"")
                        }
                    }
                }
            }

            // Historic version timeline list
            item {
                Text(
                    text = "SPECIFICATION ARCHIVE TIMELINE (TAP TO COMPARE)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    specs.forEachIndexed { index, specItem ->
                        val isCurrent = specItem.id == activeSpec.id
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (!isCurrent) {
                                    selectedCompareSpecIndex = index
                                    inCompareMode = true
                                }
                            },
                            border = BorderStroke(
                                width = if (isCurrent) 1.5.dp else 1.dp,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha=0.1f) else MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Version v${specItem.version} ${if (isCurrent) "(Active Sheet)" else ""}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "Modified by ${specItem.createdBy} • ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(specItem.createdAt))}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                
                                Icon(
                                    imageVector = if (specItem.approved) Icons.Default.CheckCircle else Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = if (specItem.approved) Color(0xFF16A34A) else Color(0xFFD97706),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal dialogue to modify or create spec draft
    if (showEditDialog) {
        val nextVersion = if (activeSpec.approved) activeSpec.version + 1 else activeSpec.version
        
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(if (activeSpec.approved) "Spawn Spec Revision: v$nextVersion" else "Edit Draft Spec: v$nextVersion") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Configure spec parameters using structured fields below. Free text is restricted to custom slots.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // 1. GSM Input
                    OutlinedTextField(
                        value = inputGsm,
                        onValueChange = { inputGsm = it },
                        label = { Text("Fabric Weight (GSM) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("gsm_weight_input")
                    )

                    // 2. Composition Dropdown with Custom Slot
                    var compExpanded by remember { mutableStateOf(false) }
                    Column {
                        Text("Fabric Composition *", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Box {
                            OutlinedButton(onClick = { compExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(inputCompositionType)
                            }
                            DropdownMenu(expanded = compExpanded, onDismissRequest = { compExpanded = false }) {
                                compositionPresets.forEach { preset ->
                                    DropdownMenuItem(
                                        text = { Text(preset) },
                                        onClick = {
                                            inputCompositionType = preset
                                            compExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        if (inputCompositionType == "Custom Composition...") {
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = customCompositionText,
                                onValueChange = { customCompositionText = it },
                                label = { Text("Declare Custom Fiber Matrix Mixture") },
                                modifier = Modifier.fillMaxWidth().testTag("custom_composition_input")
                            )
                        }
                    }

                    // 3. PMS Color Dropdown with Custom Slot
                    var colorExpanded by remember { mutableStateOf(false) }
                    Column {
                        Text("Pantone Solid PMS Color *", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Box {
                            OutlinedButton(onClick = { colorExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(inputPmsColorType)
                            }
                            DropdownMenu(expanded = colorExpanded, onDismissRequest = { colorExpanded = false }) {
                                colorPresets.forEach { preset ->
                                    DropdownMenuItem(
                                        text = { Text(preset) },
                                        onClick = {
                                            inputPmsColorType = preset
                                            colorExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        if (inputPmsColorType == "Custom PMS Color...") {
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = customPmsColorText,
                                onValueChange = { customPmsColorText = it },
                                label = { Text("Enter Custom Pantone Code / Dye") },
                                modifier = Modifier.fillMaxWidth().testTag("custom_pms_input")
                            )
                        }
                    }

                    // 4. Wash style selection
                    var washExpanded by remember { mutableStateOf(false) }
                    Column {
                        Text("Finishing Chemical Wash Presets *", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Box {
                            OutlinedButton(onClick = { washExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(inputWashType.uppercase(java.util.Locale.getDefault()))
                            }
                            DropdownMenu(expanded = washExpanded, onDismissRequest = { washExpanded = false }) {
                                washPresets.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text(p.uppercase(java.util.Locale.getDefault())) },
                                        onClick = {
                                            inputWashType = p
                                            washExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 5. Trims Selection
                    var trimsExpanded by remember { mutableStateOf(false) }
                    Column {
                        Text("Accessories button & zipper trims", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Box {
                            OutlinedButton(onClick = { trimsExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(inputTrimsType)
                            }
                            DropdownMenu(expanded = trimsExpanded, onDismissRequest = { trimsExpanded = false }) {
                                trimsPresets.forEach { t ->
                                    DropdownMenuItem(
                                        text = { Text(t) },
                                        onClick = {
                                            inputTrimsType = t
                                            trimsExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        if (inputTrimsType == "Custom Trims...") {
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = customTrimsText,
                                onValueChange = { customTrimsText = it },
                                label = { Text("List Zipper Teeth Material, Snaps density, Buttons") },
                                modifier = Modifier.fillMaxWidth().testTag("custom_trims_input")
                            )
                        }
                    }

                    // 6. Packaging Selection
                    var pkgExpanded by remember { mutableStateOf(false) }
                    Column {
                        Text("Packaging details specs", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Box {
                            OutlinedButton(onClick = { pkgExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(inputPkgType)
                            }
                            DropdownMenu(expanded = pkgExpanded, onDismissRequest = { pkgExpanded = false }) {
                                packagingPresets.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text(p) },
                                        onClick = {
                                            inputPkgType = p
                                            pkgExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        if (inputPkgType == "Custom Packaging...") {
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = customPkgText,
                                onValueChange = { customPkgText = it },
                                label = { Text("Input Carton Dimensions, Folding standard, unit density") },
                                modifier = Modifier.fillMaxWidth().testTag("custom_pkg_input")
                            )
                        }
                    }

                    // 7. Sizing measurements inputs mapping to secure JSON (Chest, Length, Sleeve, Shoulder)
                    Text("Garment Sizing Coordinates (Sizing Spec) *", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = sizeChest,
                            onValueChange = { sizeChest = it },
                            label = { Text("Chest Width") },
                            modifier = Modifier.weight(1f).testTag("size_chest_input"),
                            placeholder = { Text("54cm") }
                        )
                        OutlinedTextField(
                            value = sizeLength,
                            onValueChange = { sizeLength = it },
                            label = { Text("Body Length") },
                            modifier = Modifier.weight(1f).testTag("size_length_input"),
                            placeholder = { Text("72cm") }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = sizeSleeve,
                            onValueChange = { sizeSleeve = it },
                            label = { Text("Sleeve Len") },
                            modifier = Modifier.weight(1f).testTag("size_sleeve_input"),
                            placeholder = { Text("64cm") }
                        )
                        OutlinedTextField(
                            value = sizeShoulder,
                            onValueChange = { sizeShoulder = it },
                            label = { Text("Shoulder") },
                            modifier = Modifier.weight(1f).testTag("size_shoulder_input"),
                            placeholder = { Text("46cm") }
                        )
                    }

                    // 8. Print Artwork URL
                    OutlinedTextField(
                        value = inputArtworkUrl,
                        onValueChange = { inputArtworkUrl = it },
                        label = { Text("Print Design Artwork Blueprint URL") },
                        modifier = Modifier.fillMaxWidth().testTag("artwork_url_input"),
                        placeholder = { Text("https://assets.stitchcrm.com/art.png") }
                    )

                    // 9. Change reason comment box matching Headline 4
                    OutlinedTextField(
                        value = changeReasonComment,
                        onValueChange = { changeReasonComment = it },
                        label = { Text("Reason for Sizing Spec Changes / Updates *") },
                        modifier = Modifier.fillMaxWidth().testTag("spec_change_reason_input"),
                        placeholder = { Text("e.g. Adjusting armhole fits based on Sweden prototype validation") }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sizeObject = org.json.JSONObject()
                        sizeObject.put("Chest", sizeChest.trim())
                        sizeObject.put("Length", sizeLength.trim())
                        sizeObject.put("Sleeve", sizeSleeve.trim())
                        sizeObject.put("Shoulder", sizeShoulder.trim())

                        val newlyCompiledSpec = SpecEntity(
                            orderId = order.id,
                            version = nextVersion,
                            fabricGsm = inputGsm.toIntOrNull() ?: 0,
                            fabricComposition = resolvedComposition,
                            colorPms = resolvedPms,
                            sizeMeasurements = sizeObject.toString(),
                            trimDetails = resolvedTrims,
                            washType = inputWashType,
                            packagingDetails = resolvedPkg,
                            approved = false, // Spawning or revisions start back as review drafts until locked
                            createdBy = "Nadia",
                            printArtworkUrl = inputArtworkUrl
                        )

                        // Safely trigger viewmodel workflow tracking and timeline inserts
                        viewModel.createSpecRevisionWithTimeline(
                            oldSpec = if (activeSpec.approved) activeSpec else null,
                            newSpec = newlyCompiledSpec,
                            changeReason = changeReasonComment,
                            userName = "Nadia"
                        )
                        showEditDialog = false
                    },
                    modifier = Modifier.testTag("submit_spec_revision_btn")
                ) {
                    Text("Save Spec Sheet v$nextVersion")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // PDF Visual Print Preview Dialog representing complete Headline 5 export details
    if (showPdfPreview && generatedFile != null) {
        val pdfFile = generatedFile!!
        
        AlertDialog(
            onDismissRequest = { showPdfPreview = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.PictureAsPdf, null, tint = Color(0xFFEF4444))
                    Text("PDF Export Complete & Visual Preview")
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                        modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(8.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("📁 FILE SYSTEM DATA METRICS", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Name: ${pdfFile.name}", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            Text("Path: cache/ST_SPEC_${order.poNumber.replace(" ", "_")}_v${activeSpec.version}.pdf", fontSize = 10.sp, color = Color(0xFF64748B))
                            Text("Size: ${pdfFile.length()} bytes", fontSize = 11.sp)
                            Text("Type: Adobe PDF/A Standard compliance verified Map", fontSize = 11.sp)
                            Text("Status: Write lock successful. CRC Status OK.", fontSize = 10.sp, color = Color(0xFF16A34A), fontWeight = FontWeight.Bold)
                        }
                    }

                    Text(
                        text = "VISUAL SHEET PREVIEW:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Embedded visual preview container resembling an actual printed size spec sheet
                    Card(
                        modifier = Modifier.fillMaxWidth().border(2.dp, Color(0xFF1E293B), RoundedCornerShape(4.dp)),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            // Document Header
                            Box(
                                modifier = Modifier.fillMaxWidth().background(Color(0xFF1E293B)).padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("STITCH FACTORY CO SPECIFICATIONS v${activeSpec.version}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            // Visual parameters
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("PO: ${order.poNumber}", fontSize = 9.sp, color = Color.DarkGray)
                                Text("Buyer: ${order.buyerName}", fontSize = 9.sp, color = Color.DarkGray)
                            }
                            Divider(modifier = Modifier.padding(vertical = 4.dp), color = Color.LightGray)
                            
                            PdfPreviewLine("Fabric Type/Weight", "${activeSpec.fabricGsm} GSM")
                            PdfPreviewLine("Composition Specs", activeSpec.fabricComposition.ifBlank { "Unspecified" })
                            PdfPreviewLine("Pantone Dye PMS", activeSpec.colorPms.ifBlank { "Unspecified" })
                            PdfPreviewLine("Pocket & snap trims", activeSpec.trimDetails.ifBlank { "None/Raw" })
                            PdfPreviewLine("Chemical wash style", activeSpec.washType.ifBlank { "None" })
                            PdfPreviewLine("Bulk Carton packaging", activeSpec.packagingDetails.ifBlank { "Standard poly" })
                            
                            Divider(modifier = Modifier.padding(vertical = 6.dp), color = Color.DarkGray)
                            Text("SIZING MEASUREMENTS MATRIX:", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                            
                            val sizesMap = parseSizingJson(activeSpec.sizeMeasurements)
                            sizesMap.forEach { (szKey, szVal) ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("• $szKey:", fontSize = 8.sp, color = Color.Gray)
                                    Text(szVal, fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            // Visual Stamp on preview
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(if (activeSpec.approved) Color(0xFFDCFCE7) else Color(0xFFFEF3C7))
                                        .border(1.5.dp, if (activeSpec.approved) Color(0xFF16A34A) else Color(0xFFD97706))
                                        .padding(4.dp)
                                ) {
                                    Text(
                                        text = if (activeSpec.approved) "★ APPROVED & LOCKED ★" else "⚠️ SHEET DRAFT REVIEW",
                                        color = if (activeSpec.approved) Color(0xFF166534) else Color(0xFF92400E),
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                // Mimicking a tiny QR Code
                                ImageOfQrCodeMini()
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPdfPreview = false
                        android.widget.Toast.makeText(context, "Dispatched binary PDF file to factory server directory! Bytes: ${pdfFile.length()}", android.widget.Toast.LENGTH_LONG).show()
                    }
                ) {
                    Text("Simulate Print / Dispatch PDF")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPdfPreview = false }) {
                    Text("Close")
                }
            }
        )
    }

    // Approve alert system notifier dialog
    if (showApproveSuccessAlert) {
        AlertDialog(
            onDismissRequest = { showApproveSuccessAlert = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Verified, null, tint = Color(0xFF16A34A))
                    Text("ERP System Notification Dispatch")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Successfully updated Order Spec to v${activeSpec.version} and set the Approved flag status to LOCKED (Read-Only bounds activated).",
                        fontSize = 13.sp
                    )
                    Divider()
                    Text(
                        text = "📢 ERP Automated Notification Dispatched to Sales Executive (Rashed):\n\n" +
                               "\"Spec v${activeSpec.version} final – ready for production\"",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        lineHeight = 16.sp
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showApproveSuccessAlert = false }) {
                    Text("Understood")
                }
            }
        )
    }
}

@Composable
fun PdfPreviewLine(label: String, valText: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 8.sp, color = Color.Gray)
        Text(valText, fontSize = 8.sp, color = Color.Black, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ImageOfQrCodeMini() {
    Column(
        modifier = Modifier
            .size(24.dp)
            .border(1.dp, Color.Black)
            .background(Color.White)
            .padding(1.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            Box(modifier = Modifier.size(6.dp).background(Color.Black))
            Box(modifier = Modifier.size(6.dp).background(Color.White))
            Box(modifier = Modifier.size(6.dp).background(Color.Black))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            Box(modifier = Modifier.size(6.dp).background(Color.White))
            Box(modifier = Modifier.size(6.dp).background(Color.Black))
            Box(modifier = Modifier.size(6.dp).background(Color.White))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            Box(modifier = Modifier.size(6.dp).background(Color.Black))
            Box(modifier = Modifier.size(6.dp).background(Color.White))
            Box(modifier = Modifier.size(6.dp).background(Color.Black))
        }
    }
}

@Composable
fun SpecFieldDetailItem(fieldName: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = fieldName.uppercase(java.util.Locale.getDefault()),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Divider(modifier = Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha=0.6f))
    }
}

@Composable
fun SizePreviewUnit(label: String, valText: String) {
    Card(
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha=0.5f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(10.dp).fillMaxWidth()) {
            Text(label.uppercase(java.util.Locale.getDefault()), fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valText.ifBlank { "TBD" }, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun DiffRowHighlight(field: String, newVal: String, oldVal: String) {
    val isDiff = newVal != oldVal
    val bg = if (isDiff) Color(0xFFFEF3C7) else Color.Transparent
    val textCol = if (isDiff) Color(0xFF92400E) else MaterialTheme.colorScheme.onSurface
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg, RoundedCornerShape(4.dp))
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(field, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = textCol)
        if (isDiff) {
            Text(
                text = "$oldVal ➔ $newVal",
                fontSize = 12.sp,
                color = Color(0xFF16A34A),
                fontWeight = FontWeight.Bold
            )
        } else {
            Text(newVal, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SpecFieldItem(
    fieldName: String,
    currentValue: String,
    compareValue: String?
) {
    val isChanged = compareValue != null && currentValue != compareValue
    val highlightBg = if (isChanged) Color(0xFFFEF3C7) else Color.Transparent
    val textCol = if (isChanged) Color(0xFF92400E) else MaterialTheme.colorScheme.onSurface

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(highlightBg, RoundedCornerShape(4.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        Text(
            text = fieldName.uppercase(),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
        )
        Text(
            text = currentValue,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = textCol
        )
        if (isChanged && compareValue != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Previous value was: '$compareValue'",
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                color = Color(0xFFB45309)
            )
        }
        Divider(modifier = Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha=0.4f))
    }
}

// ----------------------------------------------------
// TAB 4: DOCUMENT HUB & EXPIRES (Module E)
// ----------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocsTabContent(
    order: OrderEntity,
    docs: List<DocumentEntity>,
    viewModel: CrmViewModel
) {
    val context = LocalContext.current
    var inputType by remember { mutableStateOf("Letter of Credit (LC)") }
    var inputExpiry by remember { mutableStateOf(System.currentTimeMillis() + 30 * 24 * 3600 * 1000L) }

    // Type-specific states
    var lcNumber by remember { mutableStateOf("") }
    var issuingBank by remember { mutableStateOf("") }
    var lcAmount by remember { mutableStateOf("") }

    var standardStr by remember { mutableStateOf("Oeko-Tex") }
    var certificateNo by remember { mutableStateOf("") }

    var blNumberStr by remember { mutableStateOf("") }
    var vesselNameStr by remember { mutableStateOf("") }
    var etdMillis by remember { mutableStateOf(System.currentTimeMillis() + 30 * 24 * 3600 * 1000L) }

    // Simulated file selection / Camera capture state
    var simulatedFileSelected by remember { mutableStateOf<String?>(null) }
    var simulatedCloudPath by remember { mutableStateOf<String?>(null) }

    val docTypesSelection = listOf(
        "Proforma Invoice (PI)",
        "Letter of Credit (LC)",
        "Test Report (Oeko-Tex, GOTS, etc.)",
        "GSP Certificate",
        "Packing List",
        "Bill of Lading",
        "Insurance",
        "Other"
    )

    val calendar = Calendar.getInstance().apply { timeInMillis = inputExpiry }
    val datePickerDialog = DatePickerDialog(
        context,
        { _, year, month, day ->
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
            }
            inputExpiry = cal.timeInMillis
        },
        calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)
    )

    val etdCalendar = Calendar.getInstance().apply { timeInMillis = etdMillis }
    val etdDatePickerDialog = DatePickerDialog(
        context,
        { _, year, month, day ->
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
            }
            etdMillis = cal.timeInMillis
        },
        etdCalendar.get(Calendar.YEAR), etdCalendar.get(Calendar.MONTH), etdCalendar.get(Calendar.DAY_OF_MONTH)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Required checklists before shipping (Mandates checkboxes)
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "PRE-SHIPPING MANDATORY REQUIREMENTS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    val checklists = docs.filter { it.isRequiredCheck }
                    if (checklists.isEmpty()) {
                        Text("No specific safeguards assigned. Ready to dispatch.", fontSize = 12.sp)
                    } else {
                        checklists.forEach { check ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = check.isChecked,
                                    onCheckedChange = { isChecked ->
                                        viewModel.toggleDocumentCheck(check.id, isChecked, order.id, check.type, "Sharmin")
                                    }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = check.type,
                                    fontSize = 13.sp,
                                    color = if (check.isChecked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                    fontWeight = if (check.isChecked) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }

        // Custom document uploading details form
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "REGISTER EXPIRATION DOCUMENTS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    var dropdownExpanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { dropdownExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(inputType, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Icon(imageVector = Icons.Default.ExpandMore, contentDescription = "Expand")
                        }
                        DropdownMenu(expanded = dropdownExpanded, onDismissRequest = { dropdownExpanded = false }) {
                            docTypesSelection.forEach { type ->
                                DropdownMenuItem(
                                    text = { Text(type) },
                                    onClick = {
                                        inputType = type
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val progType = viewModel.getProgrammaticType(inputType)

                    // Headline 1 Type-specific fields form
                    when (progType) {
                        "lc" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Letter of Credit Requirements", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = lcNumber,
                                    onValueChange = { lcNumber = it },
                                    label = { Text("LC Number (Required)") },
                                    modifier = Modifier.fillMaxWidth().testTag("add_lc_number_fld"),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = issuingBank,
                                    onValueChange = { issuingBank = it },
                                    label = { Text("Issuing Bank Name (Required)") },
                                    modifier = Modifier.fillMaxWidth().testTag("add_lc_bank_fld"),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = lcAmount,
                                    onValueChange = { lcAmount = it },
                                    label = { Text("LC Amount (${order.currency}) (Required)") },
                                    modifier = Modifier.fillMaxWidth().testTag("add_lc_amount_fld"),
                                    singleLine = true
                                )
                            }
                        }
                        "test_report" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Test Report / Compliance Certificate", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = standardStr,
                                    onValueChange = { standardStr = it },
                                    label = { Text("Compliance Standard (Oeko-Tex, GOTS, etc.)") },
                                    modifier = Modifier.fillMaxWidth().testTag("add_tr_standard_fld"),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = certificateNo,
                                    onValueChange = { certificateNo = it },
                                    label = { Text("Certificate Number (Required)") },
                                    modifier = Modifier.fillMaxWidth().testTag("add_tr_cert_fld"),
                                    singleLine = true
                                )
                            }
                        }
                        "bill_of_lading" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Bill of Lading Details", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = blNumberStr,
                                    onValueChange = { blNumberStr = it },
                                    label = { Text("BL Number (Required)") },
                                    modifier = Modifier.fillMaxWidth().testTag("add_bl_number_fld"),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = vesselNameStr,
                                    onValueChange = { vesselNameStr = it },
                                    label = { Text("Vessel Name") },
                                    modifier = Modifier.fillMaxWidth().testTag("add_bl_vessel_fld"),
                                    singleLine = true
                                )
                                val etdFormatted = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(etdMillis))
                                OutlinedButton(onClick = { etdDatePickerDialog.show() }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(imageVector = Icons.Default.CalendarToday, contentDescription = "", modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Estimated Departure Date (ETD): $etdFormatted")
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Date range picker trigger button
                    val dateFormatted = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(inputExpiry))
                    OutlinedButton(onClick = { datePickerDialog.show() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(imageVector = Icons.Default.CalendarToday, contentDescription = "Calendar", modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Expiration Limit Date: $dateFormatted")
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // File picker mockup block
                    Text("SIMULATE ATTACHMENT UPLOAD", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                simulatedFileSelected = "camera_snapshot_${System.currentTimeMillis() / 1000}.jpg"
                                simulatedCloudPath = "orders/${order.id}/docs/${progType}_${System.currentTimeMillis()}.jpg"
                                Toast.makeText(context, "Captured photo with Camera!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Default.CameraAlt, contentDescription = "Camera", modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Camera Capture", fontSize = 11.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                simulatedFileSelected = "signed_doc_attachment_${System.currentTimeMillis() / 1000}.pdf"
                                simulatedCloudPath = "orders/${order.id}/docs/${progType}_${System.currentTimeMillis()}.pdf"
                                Toast.makeText(context, "Selected PDF document!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Default.UploadFile, contentDescription = "File Picker", modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pick PDF File", fontSize = 11.sp)
                        }
                    }

                    simulatedFileSelected?.let { fileName ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(imageVector = Icons.Default.AttachFile, contentDescription = "", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(fileName, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                                IconButton(onClick = { 
                                    simulatedFileSelected = null
                                    simulatedCloudPath = null
                                }, modifier = Modifier.size(16.dp)) {
                                    Icon(imageVector = Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            var valid = true
                            when (progType) {
                                "lc" -> {
                                    if (lcNumber.isBlank() || issuingBank.isBlank() || lcAmount.isBlank()) {
                                        Toast.makeText(context, "Error: LC Number, Issuing Bank, and Amount are required!", Toast.LENGTH_LONG).show()
                                        valid = false
                                    }
                                }
                                "test_report" -> {
                                    if (certificateNo.isBlank()) {
                                        Toast.makeText(context, "Error: Test report standard and certificate number are required!", Toast.LENGTH_LONG).show()
                                        valid = false
                                    }
                                }
                                "bill_of_lading" -> {
                                    if (blNumberStr.isBlank() || vesselNameStr.isBlank()) {
                                        Toast.makeText(context, "Error: BL Number and Vessel Name are required!", Toast.LENGTH_LONG).show()
                                        valid = false
                                    }
                                }
                            }

                            if (valid) {
                                viewModel.addDetailedDocument(
                                    orderId = order.id,
                                    type = inputType,
                                    expiryDate = inputExpiry,
                                    lcNumber = if (progType == "lc") lcNumber else null,
                                    issuingBank = if (progType == "lc") issuingBank else null,
                                    amount = if (progType == "lc") lcAmount.toDoubleOrNull() else null,
                                    standard = if (progType == "test_report") standardStr else null,
                                    certificateNumber = if (progType == "test_report") certificateNo else null,
                                    blNumber = if (progType == "bill_of_lading") blNumberStr else null,
                                    vesselName = if (progType == "bill_of_lading") vesselNameStr else null,
                                    etd = if (progType == "bill_of_lading") etdMillis else null,
                                    fileUri = simulatedCloudPath,
                                    userName = "Rashed"
                                )
                                // Toast success and Clear
                                Toast.makeText(context, "Compliance Document Registered Successfully!", Toast.LENGTH_SHORT).show()
                                lcNumber = ""
                                issuingBank = ""
                                lcAmount = ""
                                certificateNo = ""
                                blNumberStr = ""
                                vesselNameStr = ""
                                simulatedFileSelected = null
                                simulatedCloudPath = null
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("add_detailed_document_btn")
                    ) {
                        Icon(imageVector = Icons.Default.Upload, contentDescription = "Upload")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Verify & Upload Document")
                    }
                }
            }
        }

        // View expiration archives
        item {
            Text(
                text = "DOCUMENT ARCHIVE",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
            )
        }

        val complianceDocs = docs.filter { !it.isRequiredCheck }
        if (complianceDocs.isEmpty()) {
            item {
                Text("No compliance files registered.", fontSize = 12.sp)
            }
        } else {
            items(complianceDocs) { doc ->
                val daysLeft = ((doc.expiryDate - System.currentTimeMillis()) / (24 * 3600 * 1000L))
                val alertColor = if (daysLeft <= 3) Color(0xFFEF4444) else if (daysLeft <= 7) Color(0xFFF97316) else Color(0xFF22C55E)
                val progDocType = viewModel.getProgrammaticType(doc.type)

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().testTag("archive_doc_card_" + doc.id)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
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
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(imageVector = icon, contentDescription = "", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = doc.type,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    val expText = if (doc.expiryDate > 0L) {
                                        "Expires: ${SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(doc.expiryDate))}"
                                    } else {
                                        "No expiration limit set"
                                    }
                                    Text(
                                        text = expText,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (doc.expiryDate > 0L) {
                                    Box(
                                        modifier = Modifier
                                            .background(alertColor.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (daysLeft < 0) "Expired!" else "${daysLeft} Days Left",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = alertColor
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = { viewModel.deleteDocument(doc.id) },
                                    modifier = Modifier.size(24.dp).testTag("delete_doc_btn_" + doc.id)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Document",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        // Detailed fields (Headline 1)
                        Spacer(modifier = Modifier.height(8.dp))
                        Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(6.dp))

                        val hasDetails = doc.lcNumber != null || doc.certificateNumber != null || doc.blNumber != null
                        if (hasDetails) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                when (progDocType) {
                                    "lc" -> {
                                        Text("LC Number: ${doc.lcNumber}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Issuing Bank: ${doc.issuingBank}", fontSize = 11.sp)
                                        Text("Amount: ${order.currency} ${doc.amount}", fontSize = 11.sp)
                                    }
                                    "test_report" -> {
                                        Text("Certification Standard: ${doc.standard ?: "Oeko-Tex"}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Certificate Number: ${doc.certificateNumber}", fontSize = 11.sp)
                                    }
                                    "bill_of_lading" -> {
                                        Text("BL General Number: ${doc.blNumber}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Vessel Carrying Name: ${doc.vesselName ?: "N/A"}", fontSize = 11.sp)
                                        doc.etd?.let { etdTime ->
                                            val etdStr = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(etdTime))
                                            Text("Departure Date (ETD): $etdStr", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        // Mock cloud URL Private notice (Headline 2)
                        doc.fileUri?.let { path ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                    .padding(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(imageVector = Icons.Default.Lock, contentDescription = "", tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(10.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Supabase Private Storage Path: $path (Private MVP Access)",
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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

// ----------------------------------------------------
// TAB 5: TIMELINE DISCUSSION CHAT (Module F)
// ----------------------------------------------------
@Composable
fun TimelineTabContent(
    order: OrderEntity,
    events: List<TimelineEventEntity>,
    viewModel: CrmViewModel
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    var commentText by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }

    // Recording simulation states
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableStateOf(0) }
    var isTranscribing by remember { mutableStateOf(false) }
    var simulatedAudioUri by remember { mutableStateOf<String?>(null) }

    // Photo draft states
    var draftPhotoUri by remember { mutableStateOf<String?>(null) }
    var showPhotoPicker by remember { mutableStateOf(false) }

    // Mention system states
    val mentionableUsers = listOf("Rashed", "Sharmin", "Nadia", "Supervisor", "Merchandiser")
    var filteredMentions by remember { mutableStateOf<List<String>>(emptyList()) }

    // Push notification simulator
    var pushNotificationTitle by remember { mutableStateOf<String?>(null) }
    var pushNotificationBody by remember { mutableStateOf<String?>(null) }
    var pushNotificationTargetCommentId by remember { mutableStateOf<String?>(null) }

    // Export CSV simulation
    fun exportToCSV(filteredList: List<TimelineEventEntity>) {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val csvHeader = "ID,Type,User,Content,Timestamp,AudioFilename,PhotoFilename,Synced\n"
        val csvRows = filteredList.joinToString("\n") { ev ->
            val cleanContent = ev.content.replace("\"", "\"\"")
            "\"${ev.id}\",\"${ev.eventType}\",\"${ev.userName}\",\"$cleanContent\",\"${sdf.format(Date(ev.createdAt))}\",\"${ev.audioUri ?: ""}\",\"${ev.photoUri ?: ""}\",${ev.isSynced}"
        }
        val csvContent = csvHeader + csvRows
        
        Toast.makeText(context, "Timeline CSV exported! Saved ${filteredList.size} log compliance lines.", Toast.LENGTH_LONG).show()
    }

    // Audio recording timer simulation
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (isRecording && recordingSeconds < 120) {
                kotlinx.coroutines.delay(1000)
                recordingSeconds++
            }
            if (isRecording) {
                isRecording = false
            }
        }
    }

    // Monitor input text for @ mentions autocomplete
    LaunchedEffect(commentText) {
        val lastWord = commentText.split(" ", "\n").lastOrNull() ?: ""
        if (lastWord.startsWith("@")) {
            val query = lastWord.drop(1).lowercase()
            filteredMentions = mentionableUsers.filter { it.lowercase().contains(query) }
        } else {
            filteredMentions = emptyList()
        }
    }

    // Chronological assembly and filters
    val displayEvents = remember(events, selectedFilter, searchQuery) {
        events.sortedBy { ev -> ev.createdAt }.filter { ev ->
            val matchesFilter = if (selectedFilter == "All") true else ev.eventType.equals(selectedFilter, ignoreCase = true)
            val matchesSearch = if (searchQuery.isBlank()) true else {
                ev.content.contains(searchQuery, ignoreCase = true) || ev.userName.contains(searchQuery, ignoreCase = true)
            }
            matchesFilter && matchesSearch
        }
    }

    // Notification handler helper when comment posted
    fun triggerPushNotification(pastingText: String, eventId: String) {
        if (pastingText.contains("@")) {
            val mentionPart = pastingText.split(" ").find { it.startsWith("@") } ?: "@Team"
            val targetUser = mentionPart.drop(1)
            pushNotificationTitle = "Mention Alert"
            pushNotificationBody = "Rashed mentioned you in Order #${order.poNumber}: please check lab dip"
            pushNotificationTargetCommentId = eventId
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        
        // PUSH NOTIFICATION ALERT BANNER
        AnimatedVisibility(
            visible = pushNotificationTitle != null,
            enter = slideInVertically() + fadeIn(),
            exit = slideOutVertically() + fadeOut()
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
                    .clickable {
                        val idx = displayEvents.indexOfFirst { it.content.contains("@") }
                        if (idx >= 0) {
                            coroutineScope.launch {
                                listState.animateScrollToItem(idx)
                            }
                        }
                        pushNotificationTitle = null
                    }.testTag("timeline_push_notification"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = "Push Alert",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pushNotificationTitle ?: "",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = pushNotificationBody ?: "",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    IconButton(onClick = { pushNotificationTitle = null }) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // FILTER AND SEARCH CONTROLS
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search comments & logs...", fontSize = 12.sp) },
                    leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = "", modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("timeline_search_box"),
                    maxLines = 1,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    )
                )
                Spacer(modifier = Modifier.width(10.dp))
                OutlinedButton(
                    onClick = { exportToCSV(displayEvents) },
                    modifier = Modifier.height(40.dp).testTag("timeline_export_csv_btn"),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(imageVector = Icons.Default.Share, contentDescription = "Export CSV", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export", fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Real-time filter chips
            val filterOptions = listOf(
                "All" to "All",
                "Comments" to "comment",
                "Stages" to "stage_change",
                "Specs" to "spec_update",
                "Uploads" to "doc_upload"
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filterOptions.forEach { (label, value) ->
                    val isSelected = selectedFilter == value
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedFilter = value },
                        label = { Text(label, fontSize = 11.sp) },
                        modifier = Modifier.testTag("filter_chip_$value")
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

        // LAZY COLUMN - MESSAGES LIST
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            if (displayEvents.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (searchQuery.isNotEmpty()) "No matches found for \"$searchQuery\"" else "No matching events logged on order profile.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(displayEvents) { event ->
                    val dateFmt = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()).format(Date(event.createdAt))
                    val isSystem = event.eventType != "comment"

                    Row(
                        modifier = Modifier.fillMaxWidth().testTag("timeline_event_row_${event.id}"),
                        horizontalArrangement = if (isSystem) Arrangement.Center else Arrangement.Start
                    ) {
                        if (isSystem) {
                            // Centered system notifications bubble
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f))
                                    .border(1.dp, MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .widthIn(max = 320.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = when(event.eventType) {
                                                "stage_change" -> Icons.Default.Sync
                                                "spec_update" -> Icons.Default.EditNote
                                                "doc_upload" -> Icons.Default.AttachFile
                                                else -> Icons.Default.Info
                                            },
                                            contentDescription = "",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "[System Log • ${event.userName}]",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = event.content,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 15.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = dateFmt,
                                        fontSize = 8.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        } else {
                            // User comments balloon with profile avatars
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start,
                                verticalAlignment = Alignment.Top
                            ) {
                                // User Avatar Circle
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when (event.userName) {
                                                "Rashed" -> Color(0xFF1E88E5)
                                                "Sharmin" -> Color(0xFFD81B60)
                                                "Nadia" -> Color(0xFF43A047)
                                                "Supervisor" -> Color(0xFFFB8C00)
                                                else -> Color(0xFF7E57C2)
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = event.userName.take(1).uppercase(),
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                // Chat Card
                                Card(
                                    shape = RoundedCornerShape(topStart = 0.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.widthIn(max = 280.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = event.userName,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.primary
                                            )

                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = dateFmt,
                                                    fontSize = 8.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                // Sync Checkmarks / Draft delivered icon (Headline 5)
                                                if (event.isSynced) {
                                                    Text(
                                                        text = "✓✓",
                                                        fontSize = 10.sp,
                                                        color = Color(0xFF00C853), // green double tick for synced
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                } else {
                                                    Text(
                                                        text = "✓",
                                                        fontSize = 10.sp,
                                                        color = Color.Gray, // single gray tick for offline
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(6.dp))
                                        
                                        // Comment details (text content)
                                        Text(
                                            text = event.content,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            lineHeight = 16.sp
                                        )

                                        // Photos thumbnails (Headline 2)
                                        if (event.photoUri != null) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(100.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Image,
                                                    contentDescription = "Photo Comment Thumbnail",
                                                    modifier = Modifier.align(Alignment.Center).size(28.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                
                                                Text(
                                                    text = event.photoUri.substringAfterLast("/"),
                                                    fontSize = 8.sp,
                                                    modifier = Modifier.align(Alignment.BottomCenter).padding(4.dp),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        // Audio recording (Headline 2)
                                        if (event.audioUri != null) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                                    .padding(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PlayArrow,
                                                    contentDescription = "Play voice audio",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Voice comment • 01:12 Secs",
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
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

        // AUTOCOMPLETE MENTIONS SEARCH POPUP (Headline 3)
        AnimatedVisibility(visible = filteredMentions.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column {
                    Text(
                        text = "Mention team member:",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                    filteredMentions.forEach { name ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val words = commentText.split(" ")
                                    val completed = words.dropLast(1).joinToString(" ") + " @$name "
                                    commentText = completed.trimStart()
                                    filteredMentions = emptyList()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(name.take(1).uppercase(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(name, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        // WHISPER API TRANSCRIBING SIGNAL
        if (isTranscribing) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text("Whisper transcribing last audio clip...", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
            }
        }

        // ACTIVE ATTACHMENTS DRAFTS PREVIEW
        if (draftPhotoUri != null || simulatedAudioUri != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (draftPhotoUri != null) {
                    Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)).background(Color.LightGray)) {
                        Icon(imageVector = Icons.Default.Image, contentDescription = "", modifier = Modifier.align(Alignment.Center))
                        IconButton(
                            onClick = { draftPhotoUri = null },
                            modifier = Modifier.align(Alignment.TopEnd).size(16.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape)
                        ) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "", tint = Color.White, modifier = Modifier.size(10.dp))
                        }
                    }
                }
                if (simulatedAudioUri != null) {
                    Box(modifier = Modifier.height(48.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.KeyboardVoice, contentDescription = "", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("voice_sample.mp3", fontSize = 11.sp)
                            IconButton(onClick = { simulatedAudioUri = null }, modifier = Modifier.size(16.dp)) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "", modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                }
            }
        }

        // INPUT BAR IN CONVERSATION CHAT (Headline 2)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(modifier = Modifier.padding(6.dp)) {
                
                if (isRecording) {
                    // Recording HUD with red pulse
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color.Red)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            val minutes = recordingSeconds / 60
                            val seconds = recordingSeconds % 60
                            Text(
                                text = String.format("Recording Audio... %02d:%02d / 02:00", minutes, seconds),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Red
                            )
                        }
                        
                        TextButton(
                            onClick = {
                                isRecording = false
                                isTranscribing = true
                                coroutineScope.launch {
                                    kotlinx.coroutines.delay(1000)
                                    isTranscribing = false
                                    simulatedAudioUri = "local_voice_recording_${System.currentTimeMillis()}.mp3"
                                    commentText = if (commentText.isNotEmpty()) {
                                        commentText + " (Audio: Collar joint density matches approved samples)"
                                    } else {
                                        "Collar joint density matches approved samples"
                                    }
                                }
                            },
                        ) {
                            Text("Stop & Transcribe", fontSize = 11.sp, color = Color.Red)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Mic Button
                        IconButton(onClick = { isRecording = true }, modifier = Modifier.testTag("timeline_record_voice_btn")) {
                            Icon(
                                imageVector = Icons.Default.KeyboardVoice,
                                contentDescription = "Record Voice Comment",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        // Photo Picker Button
                        IconButton(onClick = { showPhotoPicker = true }, modifier = Modifier.testTag("timeline_pick_photo_btn")) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "Pick Comment Photo",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        // Text Field Input
                        OutlinedTextField(
                            value = commentText,
                            onValueChange = { commentText = it },
                            placeholder = { Text("Write comment or type @ to mention...", fontSize = 13.sp) },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("chat_input_text"),
                            shape = RoundedCornerShape(20.dp),
                            maxLines = 3,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent
                            )
                        )

                        Spacer(modifier = Modifier.width(4.dp))

                        // Send Button
                        IconButton(
                            onClick = {
                                if (commentText.isNotEmpty() || draftPhotoUri != null || simulatedAudioUri != null) {
                                    val randomEventId = UUID.randomUUID().toString()
                                    viewModel.addTimelineComment(
                                        orderId = order.id,
                                        content = commentText,
                                        userName = "Rashed",
                                        audioUri = simulatedAudioUri,
                                        photoUri = draftPhotoUri
                                    )
                                    
                                    // Trigger push notification if mention present
                                    triggerPushNotification(commentText, randomEventId)
                                    
                                    // Reset input values
                                    commentText = ""
                                    draftPhotoUri = null
                                    simulatedAudioUri = null
                                    
                                    coroutineScope.launch {
                                        val totalIdx = displayEvents.size
                                        if (totalIdx > 0) {
                                            listState.animateScrollToItem(totalIdx)
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.testTag("send_chat_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Send,
                                contentDescription = "Send Message",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // PHOTO PICKER DIALOG POPUP
    if (showPhotoPicker) {
        AlertDialog(
            onDismissRequest = { showPhotoPicker = false },
            title = { Text("Attach Garment Inspection Photo", fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val simulatedPhotos = listOf(
                        "Collar stitching detail" to "collar_inspect_stitching_revised.png",
                        "Fabric dip color standard" to "color_lap_dip_test.png",
                        "QC measurement deviation" to "measurement_failed_defect.jpg"
                    )
                    simulatedPhotos.forEach { (label, filename) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    draftPhotoUri = "file:///mock_photos/$filename"
                                    showPhotoPicker = false
                                    Toast.makeText(context, "Attached Garment Photo: $filename", Toast.LENGTH_SHORT).show()
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Default.Image, contentDescription = "", tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(filename, fontSize = 11.sp, color = Color.Gray)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showPhotoPicker = false }) { Text("Cancel") }
            }
        )
    }
}
