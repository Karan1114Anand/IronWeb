package app.ironweb.ui.links

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ironweb.data.db.LinkEntity
import app.ironweb.domain.YouTubeRef
import app.ironweb.ui.components.IronIcons
import app.ironweb.ui.theme.FrostSteel
import app.ironweb.ui.theme.Iron
import app.ironweb.ui.theme.MillSteel
import app.ironweb.ui.theme.NumeralStyle
import app.ironweb.ui.theme.Temper
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.delay

enum class PlaceholderReason { UNPLAYABLE, OFFLINE }

object PlayerTags {
    const val PLACEHOLDER = "video-placeholder"
    const val PLAYER = "video-player"
}

const val UNPLAYABLE_TEXT = "This video can't be played here. It may be private, removed, or blocked from embedding."
const val OFFLINE_TEXT = "This video can't load right now. Check your connection and try again."

/** No onReady within this time is treated as offline (no ACCESS_NETWORK_STATE permission is requested). */
const val READY_TIMEOUT_MS = 10_000L

/** Route entry: loads the link, hosts [VideoPlayerScreen] or a placeholder when the link is gone or not a video. */
@Composable
fun VideoPlayerRoute(vm: PlayerViewModel, onBack: () -> Unit, contentPadding: PaddingValues = PaddingValues()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }
    var confirmRemove by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        when (val s = state) {
            PlayerLinkState.Loading -> Box(Modifier.fillMaxSize())
            PlayerLinkState.Missing -> Column(Modifier.padding(contentPadding).padding(16.dp)) {
                Text("This link no longer exists.", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onBack, shape = MaterialTheme.shapes.small) { Text("Close") }
            }
            is PlayerLinkState.Loaded -> {
                val resolved = remember(s.link.url) { LinkResolver.resolve(s.link.url) }
                val openInYouTube = { LinkOpener.openInBrowser(context, s.link.url, onError = vm::message); Unit }
                if (resolved is ResolvedLink.YouTube) {
                    VideoPlayerScreen(
                        link = s.link,
                        ref = resolved.ref,
                        onBack = onBack,
                        onProgress = vm::record,
                        onNoteChange = vm::saveNote,
                        onOpenInYouTube = openInYouTube,
                        onRemove = { confirmRemove = true },
                        snackbar = snackbar,
                        contentPadding = contentPadding,
                    )
                } else {
                    Column(Modifier.padding(contentPadding)) {
                        PlayerTopBar(LinkLabels.title(s.link.title, resolved), onBack)
                        VideoPlaceholder(PlaceholderReason.UNPLAYABLE, onOpenInYouTube = null, onRemove = { confirmRemove = true })
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(contentPadding))
    }
    if (confirmRemove) {
        RemoveLinkDialog(onDismiss = { confirmRemove = false }, onConfirm = { confirmRemove = false; vm.remove(onBack) })
    }
}

/**
 * Embedded YouTube player for one link. Starts at the saved position (else the link's own start time),
 * reports progress through a 5 s [VideoProgressThrottle] and flushes on pause, stop, back and dispose.
 */
@Composable
fun VideoPlayerScreen(
    link: LinkEntity,
    ref: YouTubeRef,
    onBack: () -> Unit,
    onProgress: (positionSec: Int, durationSec: Int) -> Unit,
    onNoteChange: (String) -> Unit,
    onOpenInYouTube: () -> Unit,
    onRemove: () -> Unit,
    snackbar: SnackbarHostState,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val progress by rememberUpdatedState(onProgress)
    val throttle = remember(link.id) { VideoProgressThrottle { p, d -> progress(p, d) } }
    // The start position is fixed when the screen opens; later progress writes must not restart the video.
    val startAt = remember(link.id) { if (link.lastPositionSec > 0) link.lastPositionSec else ref.startSeconds }
    val resumed = remember(link.id) { link.lastPositionSec > 0 }
    var failure by remember(link.id) { mutableStateOf<PlaceholderReason?>(null) }
    var attempt by remember(link.id) { mutableIntStateOf(0) }
    var ready by remember(link.id, attempt) { mutableStateOf(false) }

    val back = { throttle.flush(); onBack() }
    BackHandler { back() }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, throttle) {
        val observer = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_PAUSE || e == Lifecycle.Event.ON_STOP) throttle.flush()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer); throttle.flush() }
    }

    LaunchedEffect(link.id, attempt, failure) {
        if (failure != null) return@LaunchedEffect
        delay(READY_TIMEOUT_MS)
        if (!ready) failure = PlaceholderReason.OFFLINE
    }

    // "Video finished" once, when the repository marks the link finished while this screen is open.
    var wasFinished by remember(link.id) { mutableStateOf(link.finishedDate != null) }
    LaunchedEffect(link.finishedDate) {
        if (!wasFinished && link.finishedDate != null) {
            wasFinished = true
            snackbar.showSnackbar("Video finished")
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .imePadding(),
    ) {
        PlayerTopBar(LinkLabels.title(link.title, ResolvedLink.YouTube(ref, LinkResolver.canonical(ref))), back)
        Box(
            Modifier
                .fillMaxWidth()
                // The placeholder may need more room than 16:9 at large font sizes.
                .then(if (failure == null) Modifier.aspectRatio(16f / 9f) else Modifier.heightIn(min = 200.dp))
                .background(Iron),
        ) {
            val f = failure
            if (f == null) {
                key(attempt) {
                    YouTubePlayerHost(
                        videoId = ref.videoId,
                        startSeconds = startAt,
                        throttle = throttle,
                        onReady = { ready = true },
                        onError = { failure = PlaceholderReason.UNPLAYABLE },
                    )
                }
            } else {
                VideoPlaceholder(
                    reason = f,
                    onOpenInYouTube = onOpenInYouTube,
                    onRemove = onRemove,
                    onRetry = if (f == PlaceholderReason.OFFLINE) ({ failure = null; attempt++ }) else null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp),
                )
            }
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (link.finishedDate != null) {
                    Icon(IronIcons.Check, contentDescription = null, tint = Temper.Blue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Finished", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(14.dp))
                }
                if (startAt > 0) {
                    Text(
                        (if (resumed) "Resumed at " else "Starts at ") + LinkLabels.playback(startAt),
                        style = NumeralStyle.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            ProgressNoteField(link.id, link.progressNote, onNoteChange)
            // The failure placeholder already offers "Open in YouTube".
            if (failure == null) {
                TextButton(onClick = onOpenInYouTube, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(IronIcons.External, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open in YouTube")
                }
            }
        }
    }
}

@Composable
private fun PlayerTopBar(title: String, onBack: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = 4.dp, end = 16.dp),
    ) {
        IconButton(onClick = onBack) { Icon(IronIcons.Back, contentDescription = "Back") }
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp)
                .semantics { heading() },
        )
    }
}

/**
 * Hosts the library's [YouTubePlayerView] (its IFrame WebView is the only WebView in the app).
 * Lifecycle-aware: added as an observer (the view pauses itself on stop) and released on dispose.
 */
@Composable
private fun YouTubePlayerHost(
    videoId: String,
    startSeconds: Int,
    throttle: VideoProgressThrottle,
    onReady: () -> Unit,
    onError: () -> Unit,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val ready by rememberUpdatedState(onReady)
    val error by rememberUpdatedState(onError)
    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .testTag(PlayerTags.PLAYER),
        factory = { ctx ->
            YouTubePlayerView(ctx).apply {
                enableAutomaticInitialization = false
                lifecycle.addObserver(this)
                var playing = false
                val listener = object : AbstractYouTubePlayerListener() {
                    override fun onReady(youTubePlayer: YouTubePlayer) {
                        ready()
                        youTubePlayer.loadVideo(videoId, startSeconds.toFloat())
                    }

                    override fun onStateChange(youTubePlayer: YouTubePlayer, state: PlayerConstants.PlayerState) {
                        playing = state == PlayerConstants.PlayerState.PLAYING
                        when (state) {
                            PlayerConstants.PlayerState.ENDED -> {
                                if (throttle.lastDuration > 0) throttle.report(throttle.lastDuration)
                                throttle.flush()
                            }
                            PlayerConstants.PlayerState.PAUSED -> throttle.flush()
                            else -> Unit
                        }
                    }

                    // Only while playing: the player briefly reports 0 before seeking to the start position.
                    override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) {
                        if (playing) throttle.report(second.toInt())
                    }

                    override fun onVideoDuration(youTubePlayer: YouTubePlayer, duration: Float) {
                        throttle.updateDuration(duration.toInt())
                    }

                    override fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError) {
                        // VIDEO_NOT_FOUND, VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER, INVALID_PARAMETER_IN_REQUEST,
                        // HTML_5_PLAYER, REQUEST_MISSING_HTTP_REFERER, UNKNOWN: all end in the placeholder.
                        throttle.flush()
                        error()
                    }
                }
                val options = IFramePlayerOptions.Builder(ctx).controls(1).rel(0).fullscreen(0).build()
                initialize(listener, options)
            }
        },
        onRelease = { view ->
            throttle.flush()
            lifecycle.removeObserver(view)
            view.release()
        },
    )
}

/**
 * Shown instead of the player when the video can't play here (error or no onReady within
 * [READY_TIMEOUT_MS]). State-hoisted so it is testable without the real player.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoPlaceholder(
    reason: PlaceholderReason,
    onOpenInYouTube: (() -> Unit)?,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    Column(
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .background(MillSteel)
            .testTag(PlayerTags.PLACEHOLDER)
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(IronIcons.Warning, contentDescription = null, tint = Temper.Straw, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                if (reason == PlaceholderReason.OFFLINE) OFFLINE_TEXT else UNPLAYABLE_TEXT,
                style = MaterialTheme.typography.bodyMedium,
                color = FrostSteel,
            )
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (onRetry != null) {
                Button(onClick = onRetry, shape = MaterialTheme.shapes.small, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Try again")
                }
            }
            if (onOpenInYouTube != null) {
                OutlinedButton(
                    onClick = onOpenInYouTube,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FrostSteel),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Open in YouTube") }
            }
            TextButton(
                onClick = onRemove,
                colors = ButtonDefaults.textButtonColors(contentColor = FrostSteel.copy(alpha = 0.85f)),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Remove link") }
        }
    }
}
