package com.example.ui.user

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.R
import com.example.core.calc.BillingCalculator
import com.example.core.model.PublicSettings
import com.example.core.model.SyncStatus
import com.example.core.model.UserProfile
import com.example.core.model.UserStatus
import com.example.ui.components.AnnouncementBanner
import com.example.ui.components.PhotoZoomDialog
import com.example.ui.components.SyncStatusBadge
import com.example.ui.theme.Danger
import com.example.ui.theme.FooterBg
import com.example.ui.theme.Ink
import com.example.ui.theme.Line
import com.example.ui.theme.OrangeAccent
import com.example.ui.theme.SoftTealBg
import com.example.ui.theme.Steel
import com.example.ui.theme.Teal
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserHomeScreen(
    formState: BillFormState,
    settings: PublicSettings,
    userProfile: UserProfile?,
    syncStatus: SyncStatus,
    canOpenModerator: Boolean,
    onOpenDashboard: () -> Unit,
    onOpenModerator: () -> Unit,
    onLogoutClick: () -> Unit,
    onRequestStaffAccess: () -> Unit,
    onCustomerNameChange: (String) -> Unit,
    onCustomerMobileChange: (String) -> Unit,
    onBillDateChange: (String) -> Unit,
    onAdvanceChange: (String) -> Unit,
    onUpdateItemField: (String, String?, String?, String?, String?, String?, String?, Boolean) -> Unit,
    onAddItem: () -> Unit,
    onCopyItem: (String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onRemoveItemPhoto: (String) -> Unit,
    onPhotosSelected: (Context, List<Uri>, String?) -> Unit,
    onGenerateBill: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()

    var showDatePicker by remember { mutableStateOf(false) }
    var zoomedItemId by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRetakeItemId by remember { mutableStateOf<String?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        val targetId = pendingRetakeItemId
        pendingCameraUri = null
        pendingRetakeItemId = null
        if (success && uri != null) {
            onPhotosSelected(context, listOf(uri), targetId)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createTempPhotoUri(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            pendingRetakeItemId = null
            Toast.makeText(
                context,
                context.getString(R.string.camera_permission_denied),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onPhotosSelected(context, uris, null)
        }
    }

    fun launchCamera(targetItemId: String?) {
        pendingRetakeItemId = targetItemId
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            val uri = createTempPhotoUri(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val advanceNum = formState.advanceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val invoiceTotals = remember(formState.items, advanceNum) {
        BillingCalculator.computeInvoiceTotals(formState.items, advanceNum)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Utility Bar
        Surface(
            color = MaterialTheme.colorScheme.primary.let { Color(0xFF14202B) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (settings.logoUrl.isNotBlank()) {
                        AsyncImage(
                            model = settings.logoUrl,
                            contentDescription = settings.appName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        AsyncImage(
                            model = R.drawable.img_launcher_symbol,
                            contentDescription = settings.appName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = settings.appName,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SyncStatusBadge(status = syncStatus)

                    if (canOpenModerator) {
                        IconButton(
                            onClick = onOpenModerator,
                            modifier = Modifier.size(44.dp).testTag("open_moderator_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = "Moderator Portal",
                                tint = OrangeAccent
                            )
                        }
                    }

                    IconButton(
                        onClick = onLogoutClick,
                        modifier = Modifier.size(44.dp).testTag("logout_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Logout",
                            tint = Color.White
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 840.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (settings.announcementBanner.isNotBlank()) {
                AnnouncementBanner(message = settings.announcementBanner)
            }

            // A) Hero Section
            if (settings.heroVisible) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Ink),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        AsyncImage(
                            model = R.drawable.img_molvi_hero,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .matchParentSize()
                                .alpha(0.26f)
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Ink.copy(alpha = 0.9f), Steel.copy(alpha = 0.65f))
                                    )
                                )
                        )
                        Column(modifier = Modifier.padding(22.dp)) {
                            Text(
                                text = settings.heroTitle,
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = settings.heroSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFD5DCE2)
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            scrollState.animateScrollTo(380)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("hero_create_bill_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(settings.createBillBtnLabel)
                                }

                                OutlinedButton(
                                    onClick = onOpenDashboard,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("hero_dashboard_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Dashboard, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(settings.dashboardBtnLabel)
                                }
                            }
                        }
                    }
                }
            }

            // B) Short "Kaise kaam karta hai" Section
            if (settings.howItWorksVisible) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = settings.howItWorksTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = Ink
                        )
                        listOf(
                            settings.howItWorksStep1,
                            settings.howItWorksStep2,
                            settings.howItWorksStep3
                        ).filter { it.isNotBlank() }.forEach { stepText ->
                            Surface(
                                color = SoftTealBg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stepText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Ink,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            }

            // C) "Apna Bill Banayein" Section Header
            Text(
                text = settings.billFormTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = Ink,
                fontWeight = FontWeight.Bold
            )

            // Card 1. Aap ki maloomat
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = settings.step1Title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = formState.customerName,
                        onValueChange = onCustomerNameChange,
                        label = { Text("Naam *") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("customer_name_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = formState.customerMobile,
                            onValueChange = onCustomerMobileChange,
                            label = { Text("Mobile *") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.2f).testTag("customer_mobile_input")
                        )
                        OutlinedTextField(
                            value = formState.billDate,
                            onValueChange = onBillDateChange,
                            label = { Text("Date") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = { showDatePicker = true }) {
                                    Icon(Icons.Default.CalendarToday, contentDescription = "Tareekh chunein")
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("bill_date_input")
                        )
                    }
                }
            }

            // Card 2. Maal ki tafseel
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = settings.step2Title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    // Upload Photo Area at top
                    if (settings.photoUploadVisible) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Line, RoundedCornerShape(14.dp))
                                .background(Color(0xFFF8FAFC), RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = OrangeAccent, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Upload Photo (Auto-Fill)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Ink
                                    )
                                    Text(
                                        text = "Label ki photo dalein — AI size aur gauge khud bhar dega.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            AnimatedVisibility(visible = formState.isReadingPhotos) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = OrangeAccent
                                    )
                                    Text(
                                        text = "AI photo parh raha hai...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OrangeAccent
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { launchCamera(null) },
                                    enabled = !formState.isReadingPhotos,
                                    colors = ButtonDefaults.buttonColors(containerColor = Ink),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("upload_camera_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Camera")
                                }
                                Button(
                                    onClick = {
                                        galleryLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = !formState.isReadingPhotos,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("upload_gallery_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Gallery")
                                }
                            }
                        }
                    }

                    // Always visible manual Item Cards
                    formState.items.forEachIndexed { idx, item ->
                        ItemDraftCard(
                            index = idx,
                            item = item,
                            settings = settings,
                            canRemove = formState.items.size > 1,
                            onUpdateField = { d, h, l, g, q, r, updateRate ->
                                onUpdateItemField(item.localId, d, h, l, g, q, r, updateRate)
                            },
                            onCopy = { onCopyItem(item.localId) },
                            onRemove = { onRemoveItem(item.localId) },
                            onZoomPhoto = { zoomedItemId = item.localId }
                        )
                    }

                    OutlinedButton(
                        onClick = onAddItem,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_item_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(settings.addItemBtnLabel.removePrefix("+").trim())
                    }
                }
            }

            // Card 3. Advance aur bill
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = settings.step3Title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = formState.advanceText,
                        onValueChange = onAdvanceChange,
                        label = { Text("Advance (${settings.currency})") },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("advance_input")
                    )

                    Surface(
                        color = Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Kul T.FIT", style = MaterialTheme.typography.bodyMedium, color = Steel)
                                Text(BillingCalculator.formatDecimal(invoiceTotals.totalTFit), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Total", style = MaterialTheme.typography.titleMedium, color = Ink)
                                Text(
                                    BillingCalculator.formatMoney(invoiceTotals.totalAmount, settings.currency),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Ink,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Advance", style = MaterialTheme.typography.bodyMedium, color = Steel)
                                Text(BillingCalculator.formatMoney(invoiceTotals.advanceAmount, settings.currency), style = MaterialTheme.typography.bodyMedium)
                            }
                            HorizontalDivider(color = Line)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Balance", style = MaterialTheme.typography.titleMedium, color = Ink, fontWeight = FontWeight.Bold)
                                Text(
                                    BillingCalculator.formatMoney(invoiceTotals.balanceAmount, settings.currency),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = OrangeAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (formState.validationErrors.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("validation_errors_box")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                formState.validationErrors.forEach { err ->
                                    Text("• $err", style = MaterialTheme.typography.bodySmall, color = Danger)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onGenerateBill,
                        enabled = !formState.isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("generate_bill_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (formState.isSubmitting) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Bill ban raha hai...")
                        } else {
                            Text(settings.createBillBtnLabel, style = MaterialTheme.typography.titleMedium, color = Color.White)
                        }
                    }
                }
            }
        }

        // E) Footer
        if (settings.footerVisible) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(FooterBg)
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 800.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = settings.footerShopName,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Phone, contentDescription = null, tint = Teal, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(settings.footerPhone, style = MaterialTheme.typography.bodySmall, color = Color(0xFFD5DCE2))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = OrangeAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(settings.footerAddress, style = MaterialTheme.typography.bodySmall, color = Color(0xFFD5DCE2))
                    }

                    if (!canOpenModerator && userProfile != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        val isPending = userProfile.parsedStatus() == UserStatus.PENDING
                        TextButton(
                            onClick = {
                                if (!isPending) {
                                    onRequestStaffAccess()
                                    Toast.makeText(context, "Staff access ki darkhwast bhej di gayi hai.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = !isPending
                        ) {
                            Text(
                                text = if (isPending) "Staff Approval Pending Hai..." else "Staff Moderator Access Request Karein",
                                color = Color(0xFF9FB0C0),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        val formatted = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date(millis))
                        onBillDateChange(formatted)
                    }
                    showDatePicker = false
                }) {
                    Text("Chunein")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    val zoomedItem = formState.items.firstOrNull { it.localId == zoomedItemId }
    if (zoomedItem != null && zoomedItem.photoUri.isNotBlank()) {
        PhotoZoomDialog(
            photoUri = zoomedItem.photoUri,
            onDismiss = { zoomedItemId = null },
            onRetake = { launchCamera(zoomedItem.localId) },
            onRemove = { onRemoveItemPhoto(zoomedItem.localId) }
        )
    }
}

private fun createTempPhotoUri(context: Context): Uri {
    val dir = File(context.cacheDir, "photos").apply { mkdirs() }
    val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
