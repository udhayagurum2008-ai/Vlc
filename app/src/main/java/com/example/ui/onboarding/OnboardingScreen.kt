package com.example.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.capability.DeviceCapabilityReport
import com.example.ui.components.CapabilityReportCard
import com.example.ui.components.ClearPlayLogoMark
import com.example.ui.components.WhatEnhanceCantDoSheet
import com.example.ui.theme.ClearPlayThemeTokens
import com.example.ui.theme.TechMonoMedium
import com.example.ui.theme.TechMonoSmall
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    capabilityReport: DeviceCapabilityReport?,
    isScanningCapabilities: Boolean,
    onRunCapabilityCheck: () -> Unit,
    onCompleteOnboarding: () -> Unit,
) {
    val extended = ClearPlayThemeTokens.extended
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()
    var showCapabilityStep by remember { mutableStateOf(false) }
    var showHonestLimits by remember { mutableStateOf(false) }

    LaunchedEffect(showCapabilityStep) {
        if (showCapabilityStep && capabilityReport == null) {
            onRunCapabilityCheck()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
        ) {
            // Top bar with ClearPlay wordmark & Skip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ClearPlayLogoMark(modifier = Modifier.size(30.dp))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                if (!showCapabilityStep) {
                    TextButton(
                        onClick = {
                            showCapabilityStep = true
                            onRunCapabilityCheck()
                        },
                        modifier = Modifier.testTag("onboarding_skip_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_skip),
                            color = extended.mutedText,
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = showCapabilityStep,
                modifier = Modifier.weight(1f),
                label = "onboarding_step_switch",
            ) { inCapabilityStep ->
                if (!inCapabilityStep) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("onboarding_pager"),
                        ) { page ->
                            when (page) {
                                0 -> OnboardingPagePlaysEverything(isActive = pagerState.currentPage == 0)
                                1 -> OnboardingPageMakeItSharper()
                                else -> OnboardingPageMadeForMovies(isActive = pagerState.currentPage == 2)
                            }
                        }

                        // Pager dots & primary CTA
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                repeat(3) { index ->
                                    val selected = pagerState.currentPage == index
                                    val dotWidth by animateFloatAsState(
                                        targetValue = if (selected) 28f else 8f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "dot_width",
                                    )
                                    Box(
                                        modifier = Modifier
                                            .height(8.dp)
                                            .width(dotWidth.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.outline
                                                },
                                            ),
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    if (pagerState.currentPage < 2) {
                                        scope.launch {
                                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                        }
                                    } else {
                                        showCapabilityStep = true
                                        onRunCapabilityCheck()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("onboarding_primary_button"),
                                shape = RoundedCornerShape(18.dp),
                            ) {
                                Text(
                                    text = if (pagerState.currentPage < 2) {
                                        stringResource(R.string.onboarding_next)
                                    } else {
                                        stringResource(R.string.onboarding_get_started)
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                } else {
                    // Capability check result screen
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.capability_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = stringResource(R.string.capability_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = extended.mutedText,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            CapabilityReportCard(
                                report = capabilityReport,
                                isScanning = isScanningCapabilities,
                                onShowHonestLimits = { showHonestLimits = true },
                                onRescan = onRunCapabilityCheck,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        Button(
                            onClick = onCompleteOnboarding,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp)
                                .height(54.dp)
                                .testTag("onboarding_enter_library_button"),
                            shape = RoundedCornerShape(18.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.onboarding_enter_library),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHonestLimits) {
        WhatEnhanceCantDoSheet(onDismiss = { showHonestLimits = false })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingPagePlaysEverything(isActive: Boolean) {
    val extended = ClearPlayThemeTokens.extended
    val formats = remember {
        listOf("MKV", "MP4", "HEVC", "AV1", "VP9", "AVI", "MOV", "WEBM", "TS", "FLAC", "OPUS", "ASS / SRT", "HLS / RTSP")
    }
    var visibleCount by remember { mutableStateOf(0) }
    LaunchedEffect(isActive) {
        if (isActive) {
            visibleCount = 0
            for (i in 1..formats.size) {
                delay(45)
                visibleCount = i
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ClearPlayLogoMark(modifier = Modifier.size(64.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    formats.forEachIndexed { idx, chip ->
                        AnimatedVisibility(
                            visible = idx < visibleCount,
                            enter = fadeIn() + slideInVertically { it / 2 },
                            exit = fadeOut(),
                        ) {
                            val isAccent = idx % 3 == 0
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isAccent) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    extended.raisedSurface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isAccent) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                    },
                                ),
                            ) {
                                Text(
                                    text = chip,
                                    style = TechMonoMedium,
                                    color = if (isAccent) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
        Text(
            text = stringResource(R.string.onboarding_page1_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.onboarding_page1_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = extended.mutedText,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun OnboardingPageMakeItSharper() {
    val extended = ClearPlayThemeTokens.extended
    val primary = MaterialTheme.colorScheme.primary
    val accent = extended.accentCyan
    val amber = extended.highlightAmber
    var splitFraction by remember { mutableFloatStateOf(0.52f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Interactive real-time split-screen illustration: Original 720p (left) vs Upscaled (right)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .testTag("onboarding_split_preview"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            splitFraction = (change.position.x / size.width.toFloat()).coerceIn(0.15f, 0.85f)
                        }
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val splitX = size.width * splitFraction

                    // Left side: softer, blocky low-res cinema mountain & moon scene
                    clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFF141622), Color(0xFF0A0B10)),
                            ),
                        )
                        // Coarse pixel blocks simulating 720p soft frame
                        val step = 18f
                        var y = 0f
                        while (y < size.height) {
                            var x = 0f
                            while (x < splitX) {
                                val horizon = size.height * (0.64f - 0.14f * kotlin.math.sin((x / size.width) * 4.5f).toFloat())
                                val isMountain = y > horizon
                                val blockColor = if (isMountain) {
                                    primary.copy(alpha = 0.24f)
                                } else {
                                    Color(0xFF1A1E2E).copy(alpha = 0.45f)
                                }
                                drawRect(
                                    color = blockColor,
                                    topLeft = Offset(x, y),
                                    size = Size(step - 1f, step - 1f),
                                )
                                x += step
                            }
                            y += step
                        }
                        // Soft diffused moon
                        drawCircle(
                            color = amber.copy(alpha = 0.35f),
                            radius = size.minDimension * 0.16f,
                            center = Offset(size.width * 0.34f, size.height * 0.34f),
                        )
                    }

                    // Right side: sharp, contrast-enhanced crisp cinema horizon & glowing peaks
                    clipRect(left = splitX, top = 0f, right = size.width, bottom = size.height) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFF120F28), Color(0xFF06070B)),
                            ),
                        )
                        // Crisp glowing stars
                        for (i in 0 until 24) {
                            val sx = size.width * (0.1f + ((i * 37) % 85) / 100f)
                            val sy = size.height * (0.08f + ((i * 23) % 45) / 100f)
                            drawCircle(
                                color = Color.White.copy(alpha = 0.85f),
                                radius = if (i % 3 == 0) 2.2f else 1.4f,
                                center = Offset(sx, sy),
                            )
                        }
                        // Sharp geometric ridges with luminous cyan rim-light
                        val ridge = Path().apply {
                            moveTo(0f, size.height)
                            lineTo(0f, size.height * 0.68f)
                            lineTo(size.width * 0.28f, size.height * 0.50f)
                            lineTo(size.width * 0.54f, size.height * 0.62f)
                            lineTo(size.width * 0.78f, size.height * 0.38f)
                            lineTo(size.width, size.height * 0.56f)
                            lineTo(size.width, size.height)
                            close()
                        }
                        drawPath(
                            path = ridge,
                            brush = Brush.verticalGradient(
                                listOf(primary.copy(alpha = 0.65f), Color(0xFF0B0C14)),
                            ),
                        )
                        drawLine(
                            color = accent,
                            start = Offset(size.width * 0.54f, size.height * 0.62f),
                            end = Offset(size.width * 0.78f, size.height * 0.38f),
                            strokeWidth = 3f,
                        )
                        drawLine(
                            color = accent.copy(alpha = 0.85f),
                            start = Offset(size.width * 0.78f, size.height * 0.38f),
                            end = Offset(size.width, size.height * 0.56f),
                            strokeWidth = 2.5f,
                        )
                        // Crisp ring highlight
                        drawCircle(
                            color = amber,
                            radius = size.minDimension * 0.10f,
                            center = Offset(size.width * 0.72f, size.height * 0.25f),
                        )
                    }

                    // Draggable divider line + handle
                    drawLine(
                        color = accent,
                        start = Offset(splitX, 0f),
                        end = Offset(splitX, size.height),
                        strokeWidth = 3f,
                    )
                    drawCircle(
                        color = Color(0xFF0E0F14),
                        radius = 18f,
                        center = Offset(splitX, size.height / 2f),
                    )
                    drawCircle(
                        color = accent,
                        radius = 14f,
                        center = Offset(splitX, size.height / 2f),
                    )
                }

                // Honest comparison labels
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_page2_split_original),
                        style = TechMonoSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.76f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_page2_split_enhanced),
                        style = TechMonoSmall,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_page2_drag_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
        Text(
            text = stringResource(R.string.onboarding_page2_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.onboarding_page2_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = extended.mutedText,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun OnboardingPageMadeForMovies(isActive: Boolean) {
    val extended = ClearPlayThemeTokens.extended
    val features = listOf(
        Triple(Icons.Rounded.MovieFilter, stringResource(R.string.feature_chip_framerate), "Matches 24/25/30/60 Hz panels"),
        Triple(Icons.Rounded.LightMode, stringResource(R.string.feature_chip_ambilight), "Soft letterbox edge aura"),
        Triple(Icons.Rounded.ClosedCaption, stringResource(R.string.feature_chip_dualsubs), "Two languages styled independently"),
        Triple(Icons.Rounded.Hd, stringResource(R.string.feature_chip_hdr), "System HDR or clean tone-mapping"),
        Triple(Icons.Rounded.Devices, stringResource(R.string.feature_chip_syncwatch), "Two phones in sync, zero internet"),
        Triple(Icons.Rounded.Lock, stringResource(R.string.feature_chip_privacy), "No ads, no tracking, nothing leaves"),
    )

    var visibleRows by remember { mutableStateOf(0) }
    LaunchedEffect(isActive) {
        if (isActive) {
            visibleRows = 0
            for (i in 1..features.size) {
                delay(65)
                visibleRows = i
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            features.forEachIndexed { index, (icon, title, desc) ->
                AnimatedVisibility(
                    visible = index < visibleRows,
                    enter = fadeIn() + slideInVertically { it / 3 },
                ) {
                    CinemaFeatureRow(icon = icon, title = title, subtitle = desc)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.onboarding_page3_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.onboarding_page3_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = extended.mutedText,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun CinemaFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    val extended = ClearPlayThemeTokens.extended
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = extended.accentCyan,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.mutedText,
                )
            }
        }
    }
}
