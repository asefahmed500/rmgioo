package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.CrmViewModel

// Onboarding Slide Data
data class OnboardingSlide(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val iconTint: Color,
    val accentColor: Color
)

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun OnboardingScreen(viewModel: CrmViewModel) {
    val slides = listOf(
        OnboardingSlide(
            title = "Welcome to rmgio",
            description = "A bespoke RMG CRM designed specifically for production tracking, quality audits, and client approvals. Gain total visibility into the apparel manufacturing pipeline.",
            icon = Icons.Default.Storefront,
            iconTint = Color(0xFFF59E0B),
            accentColor = Color(0xFFF3EFE7)
        ),
        OnboardingSlide(
            title = "Real-Time Sync Queue",
            description = "Never lose factory progress. Make stage transfers, QC test certifications, or design approvals offline. Changes automatically queue and sync on reconnection.",
            icon = Icons.Default.Sync,
            iconTint = Color(0xFF3B82F6),
            accentColor = Color(0xFFEFF6FF)
        ),
        OnboardingSlide(
            title = "Role-Based Intelligence",
            description = "Tailored screens with specialized permissions. Experience seamless workspaces built distinctly for Universal Admins, Sales Execs, Merchandisers, QC Supervisors, and Buyers.",
            icon = Icons.Default.AdminPanelSettings,
            iconTint = Color(0xFF10B981),
            accentColor = Color(0xFFECFDF5)
        )
    )

    var currentSlideIndex by remember { mutableStateOf(0) }
    val slide = slides[currentSlideIndex]

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color(0xFFFAF7F2) // Signature organic backdrop
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header Action Area (Skip)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (currentSlideIndex < slides.size - 1) {
                    TextButton(
                        onClick = { viewModel.completeOnboarding() },
                        modifier = Modifier.testTag("onboarding_skip_btn")
                    ) {
                        Text(
                            "Skip",
                            color = Color(0xFF7E7767),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(36.dp))
                }
            }

            // Slide Content with Smooth Transition
            AnimatedContent(
                targetState = slide,
                transitionSpec = {
                    fadeIn(animationSpec = spring()) with fadeOut(animationSpec = spring())
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "SlideTransition"
            ) { targetSlide ->
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    // Modern Asymmetric Badge Frame
                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .clip(RoundedCornerShape(32.dp))
                            .background(targetSlide.accentColor)
                            .border(BorderStroke(1.dp, targetSlide.iconTint.copy(alpha = 0.2f)), RoundedCornerShape(32.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = targetSlide.icon,
                            contentDescription = targetSlide.title,
                            tint = targetSlide.iconTint,
                            modifier = Modifier.size(64.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(40.dp))

                    Text(
                        text = targetSlide.title,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF2C2A24),
                        textAlign = TextAlign.Center,
                        lineHeight = 32.sp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = targetSlide.description,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal,
                        color = Color(0xFF5C584E),
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }

            // Bottom Navigation & Actions Area
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Horizontal Dotted Page Indicators
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    slides.forEachIndexed { index, _ ->
                        val isSelected = index == currentSlideIndex
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(if (isSelected) 24.dp else 8.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) Color(0xFF2C2A24) else Color(0xFFD4CFC5))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(36.dp))

                // Action Button
                Button(
                    onClick = {
                        if (currentSlideIndex < slides.size - 1) {
                            currentSlideIndex++
                        } else {
                            viewModel.completeOnboarding()
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2C2A24),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("onboarding_action_btn")
                ) {
                    Text(
                        text = if (currentSlideIndex == slides.size - 1) "Get Started" else "Next",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// Role Login Option Data
data class RoleConfig(
    val id: String, // "Admin", "SalesExec", "Merchandiser", "Supervisor", "Buyer"
    val title: String,
    val description: String,
    val defaultUser: String,
    val icon: ImageVector,
    val themeColor: Color,
    val badgeBg: Color
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginPortalScreen(viewModel: CrmViewModel) {
    val roles = listOf(
        RoleConfig(
            id = "Admin",
            title = "Universal Admin",
            description = "Complete system control. Manage compliance checks, override failed audits, simulate server synchronization, inject conflicts.",
            defaultUser = "Admin (Mr. Kabir)",
            icon = Icons.Default.Shield,
            themeColor = Color(0xFFDC2626), // Red
            badgeBg = Color(0xFFFEF2F2)
        ),
        RoleConfig(
            id = "SalesExec",
            title = "Sales Executive",
            description = "Track overall orders lifecycle, create new purchase entries, monitor shipment milestones, and manage CRM analytics summaries.",
            defaultUser = "Rashed (Sales Executive)",
            icon = Icons.Default.FolderSpecial,
            themeColor = Color(0xFFD97706), // Amber
            badgeBg = Color(0xFFFFFBEB)
        ),
        RoleConfig(
            id = "Merchandiser",
            title = "Merchandiser",
            description = "Lead product design & reviews. Coordinate Lab Dip tolerances, approval revisions, fit samples status, and review checklists.",
            defaultUser = "Sharmin (Merchandise Lead)",
            icon = Icons.Default.Palette,
            themeColor = Color(0xFF2563EB), // Blue
            badgeBg = Color(0xFFEFF6FF)
        ),
        RoleConfig(
            id = "Supervisor",
            title = "Factories Supervisor",
            description = "Live supervisor mode. Advance order stages on factory floor, submit QC inspections, record transit documentation.",
            defaultUser = "Nadia (Factory Floor)",
            icon = Icons.Default.PrecisionManufacturing,
            themeColor = Color(0xFF059669), // Green
            badgeBg = Color(0xFFECFDF5)
        ),
        RoleConfig(
            id = "Buyer",
            title = "Buyer Partner",
            description = "Secure portal access. Enter purchase keys to review live sample statuses, inspect timeline histories, and log remarks.",
            defaultUser = "Buyer Portal",
            icon = Icons.Default.Handshake,
            themeColor = Color(0xFF7C3AED), // Purple
            badgeBg = Color(0xFFF5F3FF)
        )
    )

    var activeFormTab by remember { mutableStateOf("SignIn") } // "SignIn", "SignUp", "Demo"
    
    // Sign In form state
    var signInUser by remember { mutableStateOf("") }
    var signInPass by remember { mutableStateOf("") }
    
    // Sign Up form state
    var signUpUser by remember { mutableStateOf("") }
    var signUpPass by remember { mutableStateOf("") }
    var selectedSignUpRole by remember { mutableStateOf(roles[0]) }
    
    // Demo form state
    var selectedRole by remember { mutableStateOf(roles[0]) }
    var inputUserName by remember { mutableStateOf(selectedRole.defaultUser) }

    // Sync default username in demo tab when role changes
    LaunchedEffect(selectedRole) {
        inputUserName = selectedRole.defaultUser
    }

    var errorMessage by remember { mutableStateOf("") }
    var successMessage by remember { mutableStateOf("") }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color(0xFFFAF7F2),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Storefront,
                            contentDescription = "rmgio",
                            tint = Color(0xFF2C2A24),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "rmgio CRM",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color(0xFF2C2A24)
                        )
                    }
                },
                actions = {
                    // Allows resetting onboarding to demo flow
                    IconButton(
                        onClick = { viewModel.resetOnboarding() },
                        modifier = Modifier.testTag("reset_onboarding_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RotateLeft,
                            contentDescription = "Reset Onboarding",
                            tint = Color(0xFF7E7767)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // Header Description Block
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Bespoke Portal Access",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF2C2A24)
                )
                Text(
                    text = "Register professional credentials or select preloaded employee profiles below.",
                    fontSize = 13.sp,
                    color = Color(0xFF5C584E),
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                )
            }

            // High Contrast Custom Segmented Tab Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF4EFE6), RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val tabs = listOf(
                    "SignIn" to "Sign In",
                    "SignUp" to "Sign Up",
                    "Demo" to "Demo Roles"
                )
                tabs.forEach { (tabId, label) ->
                    val selected = activeFormTab == tabId
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) Color(0xFF2C2A24) else Color.Transparent)
                            .clickable {
                                activeFormTab = tabId
                                errorMessage = ""
                                successMessage = ""
                            }
                            .padding(vertical = 10.dp)
                            .testTag("auth_tab_$tabId"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else Color(0xFF7E7767)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Scrollable Active Tab View Container
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    when (activeFormTab) {
                        "SignIn" -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = "Secure Credentials Login",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2C2A24)
                                )
                                Text(
                                    text = "Authenticate with your bespoke username and security passcode to enter the factory floor systems.",
                                    fontSize = 12.sp,
                                    color = Color(0xFF7E7767),
                                    lineHeight = 16.sp
                                )

                                if (errorMessage.isNotEmpty()) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                                        border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Cancel,
                                                contentDescription = "Error",
                                                tint = Color(0xFFDC2626),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = errorMessage,
                                                color = Color(0xFF7F1D1D),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }

                                if (successMessage.isNotEmpty()) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFFECFDF5)),
                                        border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "Success",
                                                tint = Color(0xFF059669),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = successMessage,
                                                color = Color(0xFF064E3B),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = signInUser,
                                    onValueChange = { signInUser = it },
                                    label = { Text("Enter Username") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signin_username_input"),
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = null,
                                            tint = Color(0xFF7E7767)
                                        )
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color(0xFF2C2A24),
                                        unfocusedTextColor = Color(0xFF2C2A24),
                                        focusedBorderColor = Color(0xFF2C2A24),
                                        unfocusedBorderColor = Color(0xFFD4CFC5)
                                    )
                                )

                                OutlinedTextField(
                                    value = signInPass,
                                    onValueChange = { signInPass = it },
                                    label = { Text("Enter Security Password") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signin_password_input"),
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = Color(0xFF7E7767)
                                        )
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color(0xFF2C2A24),
                                        unfocusedTextColor = Color(0xFF2C2A24),
                                        focusedBorderColor = Color(0xFF2C2A24),
                                        unfocusedBorderColor = Color(0xFFD4CFC5)
                                    )
                                )

                                Button(
                                    onClick = {
                                        if (signInUser.isBlank() || signInPass.isBlank()) {
                                            errorMessage = "Please type both username and passcode."
                                        } else {
                                            val err = viewModel.loginWithCredentials(signInUser, signInPass)
                                            if (err != null) {
                                                errorMessage = err
                                            } else {
                                                successMessage = "Authentication verified!"
                                                errorMessage = ""
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF2C2A24),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("signin_submit_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LockOpen,
                                        contentDescription = "Sign In"
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Sign In", fontWeight = FontWeight.Bold)
                                }

                                TextButton(
                                    onClick = { activeFormTab = "SignUp" },
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Text(
                                        "Need an account? Try creating a profile here",
                                        color = Color(0xFF7E7767),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        "SignUp" -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = "Join rmgio RMG CRM",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2C2A24)
                                )
                                Text(
                                    text = "Configure your own personal department account. Choose an absolute workspace role below to configure customized features.",
                                    fontSize = 12.sp,
                                    color = Color(0xFF7E7767),
                                    lineHeight = 16.sp
                                )

                                if (errorMessage.isNotEmpty()) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                                        border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Cancel,
                                                contentDescription = "Error",
                                                tint = Color(0xFFDC2626),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = errorMessage,
                                                color = Color(0xFF7F1D1D),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = signUpUser,
                                    onValueChange = { signUpUser = it },
                                    label = { Text("Choose Username") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signup_username_input"),
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.PersonAdd,
                                            contentDescription = null,
                                            tint = Color(0xFF7E7767)
                                        )
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color(0xFF2C2A24),
                                        unfocusedTextColor = Color(0xFF2C2A24),
                                        focusedBorderColor = Color(0xFF2C2A24),
                                        unfocusedBorderColor = Color(0xFFD4CFC5)
                                    )
                                )

                                OutlinedTextField(
                                    value = signUpPass,
                                    onValueChange = { signUpPass = it },
                                    label = { Text("Enter Strong Passcode") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signup_password_input"),
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = Color(0xFF7E7767)
                                        )
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color(0xFF2C2A24),
                                        unfocusedTextColor = Color(0xFF2C2A24),
                                        focusedBorderColor = Color(0xFF2C2A24),
                                        unfocusedBorderColor = Color(0xFFD4CFC5)
                                    )
                                )

                                Text(
                                    text = "Select Department / Workspace Role",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2C2A24)
                                )

                                // Custom Horizontally Grid-like selection chips for roles
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    roles.forEach { roleOption ->
                                        val isSelected = selectedSignUpRole.id == roleOption.id
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isSelected) roleOption.badgeBg else Color(0xFFF4EFE6))
                                                .border(
                                                    BorderStroke(
                                                        width = if (isSelected) 1.5.dp else 1.dp,
                                                        color = if (isSelected) roleOption.themeColor else Color(0xFFE6DFD4)
                                                    ),
                                                    RoundedCornerShape(12.dp)
                                                )
                                                .clickable { selectedSignUpRole = roleOption }
                                                .padding(vertical = 10.dp, horizontal = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(
                                                    imageVector = roleOption.icon,
                                                    contentDescription = roleOption.title,
                                                    tint = if (isSelected) roleOption.themeColor else Color(0xFF7E7767),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = roleOption.id,
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSelected) roleOption.themeColor else Color(0xFF7E7767),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }

                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = selectedSignUpRole.badgeBg),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(10.dp)) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = "Role desc",
                                            tint = selectedSignUpRole.themeColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${selectedSignUpRole.title}: ${selectedSignUpRole.description}",
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                            color = selectedSignUpRole.themeColor
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (signUpUser.isBlank() || signUpPass.isBlank()) {
                                            errorMessage = "Please enter both username and password."
                                        } else {
                                            val registered = viewModel.registerUser(
                                                signUpUser,
                                                signUpPass,
                                                selectedSignUpRole.id
                                            )
                                            if (registered) {
                                                successMessage = "Account registered successfully! Signing in as $signUpUser."
                                                errorMessage = ""
                                                viewModel.loginAs(selectedSignUpRole.id, signUpUser)
                                            } else {
                                                errorMessage = "Username '$signUpUser' is already registered. Please sign in."
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = selectedSignUpRole.themeColor,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("signup_submit_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.HowToReg,
                                        contentDescription = "Sign Up"
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Register & Enter Workspace", fontWeight = FontWeight.Bold)
                                }

                                TextButton(
                                    onClick = { activeFormTab = "SignIn" },
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Text(
                                        "Already have an account? Sign in here",
                                        color = Color(0xFF7E7767),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        "Demo" -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = "Express Showcase Mode",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2C2A24)
                                )
                                Text(
                                    text = "Select any default profile to instantly experience different customized screens within seconds.",
                                    fontSize = 12.sp,
                                    color = Color(0xFF7E7767)
                                )

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    roles.forEach { roleItem ->
                                        val isCurrent = roleItem.id == selectedRole.id
                                        Card(
                                            onClick = { selectedRole = roleItem },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("role_option_${roleItem.id}"),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = if (isCurrent) Color.White else Color(0xFFF4EFE6)
                                            ),
                                            border = BorderStroke(
                                                width = if (isCurrent) 2.dp else 1.dp,
                                                color = if (isCurrent) roleItem.themeColor else Color(0xFFE6DFD4)
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(roleItem.badgeBg),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = roleItem.icon,
                                                        contentDescription = roleItem.title,
                                                        tint = roleItem.themeColor,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(14.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text(
                                                            text = roleItem.title,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 14.sp,
                                                            color = Color(0xFF2C2A24)
                                                        )
                                                        if (isCurrent) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .clip(CircleShape)
                                                                    .background(roleItem.themeColor)
                                                                    .size(8.dp)
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = roleItem.description,
                                                        fontSize = 11.sp,
                                                        color = Color(0xFF7E7767),
                                                        lineHeight = 15.sp,
                                                        modifier = Modifier.padding(top = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    border = BorderStroke(1.dp, Color(0xFFE6DFD4)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        OutlinedTextField(
                                            value = inputUserName,
                                            onValueChange = { inputUserName = it },
                                            label = { Text("Secure Username / Badge ID") },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("login_username_input"),
                                            shape = RoundedCornerShape(12.dp),
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color(0xFF2C2A24),
                                                unfocusedTextColor = Color(0xFF2C2A24),
                                                focusedContainerColor = Color.Transparent,
                                                unfocusedContainerColor = Color.Transparent,
                                                focusedBorderColor = selectedRole.themeColor,
                                                unfocusedBorderColor = Color(0xFFE6DFD4)
                                            ),
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Badge,
                                                    contentDescription = "User info",
                                                    tint = selectedRole.themeColor
                                                )
                                            }
                                        )

                                        Spacer(modifier = Modifier.height(14.dp))

                                        Button(
                                            onClick = {
                                                viewModel.loginAs(
                                                    role = selectedRole.id,
                                                    userName = inputUserName.ifBlank { selectedRole.defaultUser }
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = selectedRole.themeColor,
                                                contentColor = Color.White
                                            ),
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("login_submit_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.LockOpen,
                                                contentDescription = "Authorize"
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Authenticate & Enter",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold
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
