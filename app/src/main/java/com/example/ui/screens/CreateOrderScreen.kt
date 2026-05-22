package com.example.ui.screens

import android.app.DatePickerDialog
import android.widget.DatePicker
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.CrmViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateOrderScreen(
    viewModel: CrmViewModel,
    onSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    // Form states - General
    var buyerName by remember { mutableStateOf("") }
    var poNumber by remember { mutableStateOf("") }
    var totalQty by remember { mutableStateOf("") }
    var fobPrice by remember { mutableStateOf("") }
    var targetShipDate by remember { mutableStateOf(System.currentTimeMillis() + 30 * 24 * 3600 * 1000L) } // default 30 days ahead

    // Form states - Spec (v1)
    var fabricGsm by remember { mutableStateOf("220") }
    var fabricComposition by remember { mutableStateOf("100% Pique Cotton") }
    var colorPms by remember { mutableStateOf("PMS 19-4052 Classic Blue") }
    var chestMeasurement by remember { mutableStateOf("104cm") }
    var lengthMeasurement by remember { mutableStateOf("72cm") }
    var sleeveMeasurement by remember { mutableStateOf("22cm") }
    var trimsDetails by remember { mutableStateOf("Pearl-imitation buttons, embroidered neck tag, side slits brand labels") }
    var washType by remember { mutableStateOf("Silicon Softness Wash") }
    var packagingDetails by remember { mutableStateOf("Individual flat-folding, bulk packed 24 units per cardboard carton container") }

    // Date picker dialog
    val calendar = Calendar.getInstance().apply { timeInMillis = targetShipDate }
    val datePickerDialog = DatePickerDialog(
        context,
        { _: DatePicker, year: Int, month: Int, dayOfMonth: Int ->
            val selectedCalendar = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, dayOfMonth)
            }
            targetShipDate = selectedCalendar.timeInMillis
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH)
    )

    val calculatedAmount = remember(totalQty, fobPrice) {
        val qty = totalQty.toIntOrNull() ?: 0
        val price = fobPrice.toDoubleOrNull() ?: 0.0
        qty * price
    }

    var showError by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(scrollState)
    ) {
        Text(
            text = "Create New RMG Order Lead",
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(vertical = 12.dp)
        )

        Card(
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "GENERAL DETAILS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                // Buyer name
                OutlinedTextField(
                    value = buyerName,
                    onValueChange = { buyerName = it },
                    label = { Text("Buyer / Exporter Name") },
                    placeholder = { Text("e.g. H&M (Sweden), Zara") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("create_buyer_input")
                )

                // PO number
                OutlinedTextField(
                    value = poNumber,
                    onValueChange = { poNumber = it },
                    label = { Text("Purchase Order (PO) Number") },
                    placeholder = { Text("e.g. PO-ZR-8824") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("create_po_input")
                )

                // Quantity and FOB
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = totalQty,
                        onValueChange = { totalQty = it },
                        label = { Text("Total Qty (pcs)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("create_qty_input")
                    )

                    OutlinedTextField(
                        value = fobPrice,
                        onValueChange = { fobPrice = it },
                        label = { Text("FOB Price (USD)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("create_fob_input")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Auto-calculated Amount summary
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Auto-Calculated Export Value:",
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "USD ${String.format("%,.0f", calculatedAmount)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Target ship date selection
                val dateStr = SimpleDateFormat("EEEE, MMM dd, yyyy", Locale.getDefault()).format(Date(targetShipDate))
                OutlinedButton(
                    onClick = { datePickerDialog.show() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        Icons.Default.CalendarToday,
                        contentDescription = "Target Delivery Date",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Delivery Date: $dateStr")
                }
            }
        }

        // Style spec card (v1)
        Card(
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "STYLE SPECIFICATIONS - VERSION 1",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                // GSM & Composition
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = fabricGsm,
                        onValueChange = { fabricGsm = it },
                        label = { Text("Fabric GSM") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = fabricComposition,
                        onValueChange = { fabricComposition = it },
                        label = { Text("Composition") },
                        singleLine = true,
                        modifier = Modifier.weight(2.0f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // PMS color
                OutlinedTextField(
                    value = colorPms,
                    onValueChange = { colorPms = it },
                    label = { Text("Pantone / Buyer Color PMS") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Measurements table mockup
                Text(
                    text = "Size Measurements Info",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    modifier = Modifier.padding(bottom = 6.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = chestMeasurement,
                        onValueChange = { chestMeasurement = it },
                        label = { Text("Chest") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lengthMeasurement,
                        onValueChange = { lengthMeasurement = it },
                        label = { Text("Length") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sleeveMeasurement,
                        onValueChange = { sleeveMeasurement = it },
                        label = { Text("Sleeve") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Trims
                OutlinedTextField(
                    value = trimsDetails,
                    onValueChange = { trimsDetails = it },
                    label = { Text("Trims, Buttons, Snaps & Labels") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Wash
                OutlinedTextField(
                    value = washType,
                    onValueChange = { washType = it },
                    label = { Text("Industrial Wash Specification") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Bulk Packaging
                OutlinedTextField(
                    value = packagingDetails,
                    onValueChange = { packagingDetails = it },
                    label = { Text("Bulk Cargo Packaging Structure") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (showError.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .background(Color(0xFFEF4444).copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Info, contentDescription = "Error", tint = Color(0xFFEF4444))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = showError,
                    fontSize = 12.sp,
                    color = Color(0xFFEF4444),
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Button(
            onClick = {
                if (buyerName.isEmpty()) {
                    showError = "Please enter the buyer's name"
                    return@Button
                }
                if (poNumber.isEmpty()) {
                    showError = "Please enter purchase order (PO) number"
                    return@Button
                }
                val qtyInt = totalQty.toIntOrNull()
                if (qtyInt == null || qtyInt <= 0) {
                    showError = "Please enter positive total quantity order"
                    return@Button
                }
                val priceDouble = fobPrice.toDoubleOrNull()
                if (priceDouble == null || priceDouble <= 0) {
                    showError = "Please enter valid FOB unit price"
                    return@Button
                }

                showError = ""
                viewModel.createOrder(
                    buyerName = buyerName,
                    poNumber = poNumber,
                    targetShipDate = targetShipDate,
                    totalQty = qtyInt,
                    amount = calculatedAmount,
                    fabricGsm = fabricGsm.toIntOrNull() ?: 220,
                    colorPms = colorPms,
                    sizeSpecs = "Chest: $chestMeasurement, Length: $lengthMeasurement, Sleeve: $sleeveMeasurement",
                    trims = trimsDetails,
                    wash = washType,
                    packaging = packagingDetails,
                    creator = "Rashed"
                )
                onSuccess()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_order_button"),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(20.dp)
        ) {
            Icon(Icons.Default.PostAdd, contentDescription = "Add order", modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Instantiate Style Order", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}
