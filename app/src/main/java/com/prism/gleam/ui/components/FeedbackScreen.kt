package com.prism.gleam.ui.components

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.prism.gleam.AppConstants
import com.prism.gleam.data.GleamPreferences
import com.prism.gleam.ui.theme.GleamTheme

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FeedbackScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = GleamTheme.colors

    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var isWebViewLoading by remember { mutableStateOf(true) }
    var showLogsModal by remember { mutableStateOf(false) }

    // Pre-checked log category toggles (personal/device-identifying data can be unchecked)
    var includePersonalDeviceInfo by remember { mutableStateOf(true) }
    var includeSystemAppInfo by remember { mutableStateOf(true) }
    var includeSensorInfo by remember { mutableStateOf(true) }

    val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
    val sensorName = lightSensor?.name ?: "Simulated/Standard HAL"
    val sensorVendor = lightSensor?.vendor ?: "Android OS"
    val sensorMaxRange = lightSensor?.maximumRange?.let { "${it.toInt()} lx" } ?: "N/A"
    val sensorPower = lightSensor?.power?.let { "$it mA" } ?: "N/A"

    fun buildSelectedLogs(): String {
        val lines = mutableListOf<String>()
        if (includePersonalDeviceInfo) {
            lines.add("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
        }
        if (includeSystemAppInfo) {
            lines.add("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            lines.add("App: Gleam v${AppConstants.APP_VERSION} (Build ${AppConstants.APP_BUILD_NUMBER})")
            lines.add("Gleam Active: ${GleamPreferences.isPoweredOn(context)}")
            lines.add("Auto Brightness: ${GleamPreferences.isAutoBrightness(context)}")
            lines.add("Restore Mode: ${GleamPreferences.getRestoreMode(context)}")
        }
        if (includeSensorInfo) {
            lines.add("Sensor: $sensorName ($sensorVendor)")
            lines.add("Sensor Range: $sensorMaxRange | Power: $sensorPower")
        }
        return if (lines.isEmpty()) "No log categories selected." else lines.joinToString("\n")
    }

    fun openBrowser(url: String) {
        GleamHaptics.playSubtleClick(view)
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Could not open browser", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler {
        if (webViewInstance?.canGoBack() == true) {
            webViewInstance?.goBack()
        } else {
            onBack()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Top Bar with Back, Title, Copy Logs, and Browser button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .shadow(
                            elevation = if (colors.isDark) 4.dp else 8.dp,
                            shape = CircleShape,
                            ambientColor = colors.contrastButton.copy(alpha = 0.08f),
                            spotColor = colors.contrastButton.copy(alpha = 0.12f)
                        )
                        .clip(CircleShape)
                        .background(colors.cardBackground)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                GleamHaptics.playSubtleClick(view)
                                if (webViewInstance?.canGoBack() == true) {
                                    webViewInstance?.goBack()
                                } else {
                                    onBack()
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(16.dp)) {
                        val strokeW = 2.4.dp.toPx()
                        drawLine(
                            color = colors.textTitle,
                            start = Offset(size.width * 0.65f, size.height * 0.15f),
                            end = Offset(size.width * 0.25f, size.height * 0.50f),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = colors.textTitle,
                            start = Offset(size.width * 0.25f, size.height * 0.50f),
                            end = Offset(size.width * 0.65f, size.height * 0.85f),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Send Feedback",
                        color = colors.textTitle,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "tally.so/r/aOO1oZ",
                        color = colors.textSub,
                        fontSize = 11.sp
                    )
                }

                // Copy Logs Button (near Browser button)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.cardBackground)
                        .border(1.dp, colors.trackGroove, RoundedCornerShape(10.dp))
                        .clickable {
                            GleamHaptics.playSubtleClick(view)
                            showLogsModal = true
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "Copy Logs",
                        color = colors.textTitle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // External Browser Button
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.cardBackground)
                        .border(1.dp, colors.trackGroove, RoundedCornerShape(10.dp))
                        .clickable { openBrowser(AppConstants.FEEDBACK_FORM_URL) }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "Browser ↗",
                        color = colors.primaryAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Loading progress indicator
            AnimatedVisibility(
                visible = isWebViewLoading,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.primaryAccent,
                    trackColor = colors.trackGroove
                )
            }

            // Direct In-App WebView
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(v: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(v, url, favicon)
                                isWebViewLoading = true
                            }

                            override fun onPageFinished(v: WebView?, url: String?) {
                                super.onPageFinished(v, url)
                                isWebViewLoading = false
                            }
                        }
                        loadUrl(AppConstants.FEEDBACK_FORM_URL)
                        webViewInstance = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    // Debug Logs Modal Bottom Sheet
    if (showLogsModal) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val logText = buildSelectedLogs()
        val hasSelection = includePersonalDeviceInfo || includeSystemAppInfo || includeSensorInfo

        ModalBottomSheet(
            onDismissRequest = { showLogsModal = false },
            sheetState = sheetState,
            containerColor = colors.cardBackground,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 32.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Debug Logs",
                        color = colors.textTitle,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.canvas)
                            .clickable { showLogsModal = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "✕",
                            color = colors.textSub,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Choose what diagnostic data to include before copying. Uncheck personal device info if you prefer to keep it private.",
                    color = colors.textSub,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Checkbox 1: Personal / Device Info (Pre-checked)
                LogOptionCheckbox(
                    label = "Personal / Device Name & Model",
                    detail = "${Build.MANUFACTURER} ${Build.MODEL}",
                    checked = includePersonalDeviceInfo,
                    onCheckedChange = { includePersonalDeviceInfo = it }
                )

                // Checkbox 2: System & App State (Pre-checked)
                LogOptionCheckbox(
                    label = "Android OS & App Info",
                    detail = "Android ${Build.VERSION.RELEASE} • Gleam v${AppConstants.APP_VERSION}",
                    checked = includeSystemAppInfo,
                    onCheckedChange = { includeSystemAppInfo = it }
                )

                // Checkbox 3: Sensor Hardware (Pre-checked)
                LogOptionCheckbox(
                    label = "Light Sensor Hardware",
                    detail = "$sensorName ($sensorMaxRange)",
                    checked = includeSensorInfo,
                    onCheckedChange = { includeSensorInfo = it }
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Preview Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.canvas)
                        .border(1.dp, colors.trackGroove, RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = logText,
                        color = colors.textSub,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 17.sp
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = {
                        GleamHaptics.playSubtleClick(view)
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Gleam Debug Logs", logText))
                        Toast.makeText(context, "Debug logs copied to clipboard", Toast.LENGTH_SHORT).show()
                        showLogsModal = false
                    },
                    enabled = hasSelection,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.contrastButton,
                        contentColor = colors.contrastButtonText
                    )
                ) {
                    Text(
                        text = "Copy Logs",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun LogOptionCheckbox(
    label: String,
    detail: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = GleamTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = colors.primaryAccent,
                uncheckedColor = colors.textMuted,
                checkmarkColor = colors.contrastButtonText
            )
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = colors.textTitle,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = detail,
                color = colors.textSub,
                fontSize = 11.5.sp
            )
        }
    }
}
