package com.ksm.cloudpool.feature.player

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WrapText
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import com.ksm.cloudpool.core.common.MimeTypes
import com.ksm.cloudpool.core.designsystem.component.EmptyState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Unified built-in viewer supporting BOTH Google Drive files and local device URIs:
 * - Pinch-to-zoom & pan image viewer
 * - Media3 ExoPlayer video/audio player
 * - Lightweight text/code viewer with line numbers & wrap toggle
 */
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
fun MediaPlayerScreen(
    title: String,
    mimeType: String,
    sourceUrl: String?,
    accessToken: String?,
    isLocal: Boolean,
    isLoadingToken: Boolean,
    okHttpClient: OkHttpClient,
    accountLabel: String? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTextViewer = MimeTypes.isTextOrCode(mimeType, title)
    var softWrap by remember { mutableStateOf(false) }
    var loadedText by remember(sourceUrl, accessToken) { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = if (isTextViewer) MaterialTheme.colorScheme.background else Color.Black,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = title.ifBlank { "Viewer" },
                            color = if (isTextViewer) MaterialTheme.colorScheme.onBackground else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!accountLabel.isNullOrBlank()) {
                            Text(
                                text = accountLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isTextViewer) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    Color.White.copy(alpha = 0.72f)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = if (isTextViewer) MaterialTheme.colorScheme.onBackground else Color.White,
                        )
                    }
                },
                actions = {
                    if (isTextViewer) {
                        IconButton(onClick = { softWrap = !softWrap }) {
                            Icon(
                                imageVector = Icons.Rounded.WrapText,
                                contentDescription = "Toggle wrap",
                            )
                        }
                        loadedText?.let { text ->
                            IconButton(onClick = { clipboard.setText(AnnotatedString(text)) }) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy text",
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isTextViewer) {
                        MaterialTheme.colorScheme.surfaceContainer
                    } else {
                        Color.Black.copy(alpha = 0.72f)
                    },
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isTextViewer) MaterialTheme.colorScheme.background else Color.Black)
                .padding(innerPadding),
            contentAlignment = Alignment.Center,
        ) {
            when {
                sourceUrl.isNullOrBlank() -> {
                    EmptyState(
                        icon = Icons.Rounded.Lock,
                        title = "File not available",
                        subtitle = "Return to your file list and try again.",
                    )
                }

                !isLocal && isLoadingToken -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Authorizing stream…",
                            color = if (isTextViewer) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                Color.White.copy(alpha = 0.8f)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                !isLocal && accessToken.isNullOrBlank() -> {
                    EmptyState(
                        icon = Icons.Rounded.Lock,
                        title = "Authorization required",
                        subtitle = "Re-authorize ${accountLabel ?: "this account"} in Drives to view this file.",
                    )
                }

                MimeTypes.isImage(mimeType) -> {
                    ZoomableImageViewer(
                        sourceUrl = sourceUrl,
                        contentDescription = title,
                        accessToken = if (isLocal) null else accessToken,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                isTextViewer -> {
                    TextCodeViewer(
                        sourceUrl = sourceUrl,
                        isLocal = isLocal,
                        accessToken = accessToken,
                        okHttpClient = okHttpClient,
                        softWrap = softWrap,
                        onLoaded = { loadedText = it },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                else -> {
                    UnifiedExoPlayerView(
                        streamUrl = sourceUrl,
                        isLocal = isLocal,
                        accessToken = accessToken,
                        okHttpClient = okHttpClient,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoomableImageViewer(
    sourceUrl: String,
    contentDescription: String,
    accessToken: String?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val model = remember(sourceUrl, accessToken) {
        val builder = ImageRequest.Builder(context).data(sourceUrl)
        if (!accessToken.isNullOrBlank()) {
            builder.httpHeaders(
                NetworkHeaders.Builder()
                    .set("Authorization", "Bearer $accessToken")
                    .build(),
            )
        }
        builder.build()
    }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 5f)
                    scale = newScale
                    offset = if (newScale > 1f) {
                        Offset(offset.x + pan.x, offset.y + pan.y)
                    } else {
                        Offset.Zero
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y,
                ),
        )
    }
}

@Composable
private fun TextCodeViewer(
    sourceUrl: String,
    isLocal: Boolean,
    accessToken: String?,
    okHttpClient: OkHttpClient,
    softWrap: Boolean,
    onLoaded: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var content by remember(sourceUrl, accessToken) { mutableStateOf<String?>(null) }
    var errorMessage by remember(sourceUrl, accessToken) { mutableStateOf<String?>(null) }

    LaunchedEffect(sourceUrl, accessToken, isLocal) {
        withContext(Dispatchers.IO) {
            runCatching {
                val maxChars = 512 * 1024
                val text = if (isLocal) {
                    val stream = context.contentResolver.openInputStream(Uri.parse(sourceUrl))
                        ?: error("Cannot open local file.")
                    stream.use { input ->
                        BufferedReader(InputStreamReader(input)).readTextLimited(maxChars)
                    }
                } else {
                    val req = Request.Builder()
                        .url(sourceUrl)
                        .header("Authorization", "Bearer $accessToken")
                        .get()
                        .build()
                    okHttpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("Failed to load file (HTTP ${resp.code}).")
                        val body = resp.body ?: error("Empty response.")
                        BufferedReader(InputStreamReader(body.byteStream())).readTextLimited(maxChars)
                    }
                }
                text
            }.onSuccess { text ->
                content = text
                onLoaded(text)
            }.onFailure { e ->
                errorMessage = e.localizedMessage ?: "Unable to read text file."
            }
        }
    }

    when {
        errorMessage != null -> {
            EmptyState(
                icon = Icons.Rounded.Lock,
                title = "Preview unavailable",
                subtitle = errorMessage.orEmpty(),
            )
        }

        content == null -> {
            CircularProgressIndicator()
        }

        else -> {
            val loadedContent = content.orEmpty()
            val lines = remember(loadedContent) { loadedContent.lines() }
            val vScroll = rememberScrollState()
            val hScroll = rememberScrollState()
            val baseModifier = if (softWrap) {
                modifier.verticalScroll(vScroll)
            } else {
                modifier.verticalScroll(vScroll).horizontalScroll(hScroll)
            }

            Column(
                modifier = baseModifier.padding(12.dp),
            ) {
                lines.forEachIndexed { index, line ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "${index + 1}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.width(38.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = line.ifEmpty { " " },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                            softWrap = softWrap,
                        )
                    }
                }
            }
        }
    }
}

private fun BufferedReader.readTextLimited(maxChars: Int): String {
    val sb = StringBuilder()
    val buf = CharArray(4096)
    while (sb.length < maxChars) {
        val read = read(buf, 0, minOf(buf.size, maxChars - sb.length))
        if (read == -1) break
        sb.append(buf, 0, read)
    }
    if (sb.length >= maxChars) {
        sb.append("\n\n… (preview truncated at 512 KB)")
    }
    return sb.toString()
}

@OptIn(UnstableApi::class)
@Composable
private fun UnifiedExoPlayerView(
    streamUrl: String,
    isLocal: Boolean,
    accessToken: String?,
    okHttpClient: OkHttpClient,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    val exoPlayer = remember(streamUrl, accessToken, isLocal) {
        val dataSourceFactory = if (isLocal) {
            DefaultDataSource.Factory(context)
        } else {
            OkHttpDataSource.Factory(okHttpClient)
                .setDefaultRequestProperties(mapOf("Authorization" to "Bearer $accessToken"))
        }
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(streamUrl))
                prepare()
                playWhenReady = true
            }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                player = exoPlayer
            }
        },
        update = { playerView ->
            playerView.player = exoPlayer
        },
    )
}
