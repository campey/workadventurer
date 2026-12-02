package app.workadventurer.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import app.workadventurer.app.net.NetSnapshot
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.navArgument
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.workadventurer.app.session.Command
import app.workadventurer.app.audio.AudioDevice
import app.workadventurer.app.audio.AudioRoute
import app.workadventurer.app.session.Connection
import app.workadventurer.app.session.SessionState
import app.workadventurer.protocol.Texture
import app.workadventurer.protocol.catalog.AdapterUpdates
import app.workadventurer.protocol.WokaCatalogue
import app.workadventurer.protocol.WorldMeta
import androidx.compose.ui.graphics.ImageBitmap
import app.workadventurer.protocol.WokaTexture
import kotlinx.coroutines.launch

/**
 * The one screen host: a navigation graph under a scaffold whose bottom bar (mic, camera, more) is on every screen and whose top
 * bar (world, you) is on every screen inside a world. The screen shown follows the connection ([routeFor]): Join until the room
 * is joined, the Users screen while in it. The world panel slides in from the left, your sheet and the audio and video sheet
 * come up from the bottom; none of them is a screen, so Back closes them first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(
    state: SessionState,
    /** The mic choice remembered for the next join; the bar shows this before a room is joined. */
    micWanted: Boolean,
    notice: String?,
    initialName: String,
    wokaLoader: WokaLoader,
    /** Your woka layers as last seen for a world's server, for the Join preview (empty if never joined there). */
    texturesFor: (roomUrl: String) -> List<Texture>,
    /** How often you have been in each area of a room (by area key), for ordering the Users list. */
    visitsFor: (roomUrl: String) -> Map<String, Int> = { emptyMap() },
    onJoin: (name: String, room: String) -> Unit,
    onLeave: () -> Unit,
    onShareLogs: () -> Unit,
    onShareLink: (url: String) -> Unit,
    onMicChoice: (muted: Boolean) -> Unit,
    onCommand: (Command) -> Unit,
    /** Which devices there are and which one a call uses (#164); the speaker button opens the sheet where you pick one. */
    audio: AudioRoute = AudioRoute(),
    onAudioPick: (AudioDevice) -> Unit = {},
    /** The woka picker (#108): the woka chosen for a room's server, a room's catalogue, and what happens when one is picked. */
    chosenWokaFor: (roomUrl: String) -> Texture? = { null },
    loadWokas: suspend (roomUrl: String) -> Result<WokaCatalogue> = { Result.failure(IllegalStateException("no catalogue")) },
    onChooseWoka: (roomUrl: String, woka: WokaTexture) -> Unit = { _, _ -> },
    /** What a world says about itself, and its picture, for the Join screen's world tile (#108); null when unavailable. */
    loadWorldMeta: suspend (roomUrl: String) -> WorldMeta? = { null },
    loadPicture: suspend (url: String) -> ImageBitmap? = { null },
    /** The Network sheet's numbers (#171); [onNetworkWatching] tells when the sheet is open, so the call links are only read then. */
    net: NetSnapshot = NetSnapshot(),
    onNetworkWatching: (Boolean) -> Unit = {},
    onNetworkReset: () -> Unit = {},
    /** The adapter-updates preference (ask / auto / never) and how to change it; shown in the Settings sheet. */
    adapterUpdates: AdapterUpdates = AdapterUpdates.ASK,
    onAdapterUpdates: (AdapterUpdates) -> Unit = {},
) {
    val nav = rememberNavController()
    // The chimes WorkAdventure's web client plays when you or others join and leave your conversation (#134).
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val cues = remember { app.workadventurer.app.CuePlayer(appContext) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { cues.release() } }
    var lastSeen by remember { mutableStateOf<SessionState?>(null) }
    var settleUntil by remember { mutableStateOf(0L) }
    var lastActiveLine by remember { mutableStateOf("") }
    LaunchedEffect(state) {
        val before = lastSeen
        // Timeline of your conversation for working out why chimes ring (docs/chime-timing.puml): one line per change.
        usersModel(state).active.let { c ->
            val line = c?.let { "${it.key} members=${it.members.map { m -> m.userId }}" } ?: "none"
            if (line != lastActiveLine) { android.util.Log.i("WaChime", line); lastActiveLine = line }
        }
        // Only between two connected states: a reconnect empties and refills the room, which is not people coming and going.
        if (before != null && before.connection is Connection.Connected && state.connection is Connection.Connected) {
            val now = android.os.SystemClock.elapsedRealtime()
            soundCues(before, state, settling = now < settleUntil).forEach(cues::play)
            if (joinedConversation(before, state)) settleUntil = now + CUE_SETTLE_MS
        }
        lastSeen = state
    }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showAvSheet by remember { mutableStateOf(false) }
    // The room whose catalogue the picker shows (the Join screen's address, or the room you are in), and a count that changes on every pick
    // so the tiles that show your choice read it again.
    var wokaRoom by remember { mutableStateOf("") }
    var wokaPicks by remember { mutableStateOf(0) }
    var showNetwork by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val settingsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val networkSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    DisposableEffect(showNetwork) {
        onNetworkWatching(showNetwork)
        onDispose { onNetworkWatching(false) }
    }
    val avSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val drawer = rememberDrawerState(DrawerValue.Closed)

    // This Material version's drawer doesn't take Back itself: without this, Back with the panel open leaves the app.
    BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }

    val lastTarget = remember { arrayOf<Route>(Route.Join) } // the consent question keeps whatever screen is showing
    val target = routeFor(state.connection, lastTarget[0])
    SideEffect { lastTarget[0] = target }
    LaunchedEffect(target) {
        nav.navigate(target.path) { popUpTo(nav.graph.id) { inclusive = true } }
        drawer.close() // never leave the world panel open over the Join screen after leaving
    }
    // A person or bubble vanished under the open screen: go back to where we were (a leaver's row shows it in the list).
    val goneBack: () -> Unit = { nav.popBackStack() }
    LaunchedEffect(notice) { if (notice != null) snackbar.showSnackbar(notice) }

    // Walking into a Jitsi area: we don't support those yet (#119), so say so once, rather than leave someone in a call they can't hear.
    // Read again when the areas we are in change, so the list doesn't reshuffle while you look at it.
    val visits = remember(state.roomName, state.inAreas) { visitsFor(state.roomName) }
    var areasBefore by remember { mutableStateOf(emptyList<app.workadventurer.protocol.Area>()) }
    LaunchedEffect(state.inAreas) {
        if (jitsiEntered(areasBefore, state.inAreas) != null) snackbar.showSnackbar(JITSI_NOT_SUPPORTED_MESSAGE)
        areasBefore = state.inAreas
    }

    // In a room the bar shows (and drives) the live mic; before joining it shows the remembered choice.
    val inRoom = target == Route.Users
    val muted = if (inRoom) state.muted else !micWanted
    val bar = avBarState(muted)
    val details = worldDetails(state.roomName)

    CompositionLocalProvider(LocalWokaLoader provides wokaLoader) {
        ModalNavigationDrawer(
            drawerState = drawer,
            gesturesEnabled = inRoom,
            drawerContent = {
                WorldPanel(
                    details = details, myStatus = state.myStatus,
                    roomUrl = state.roomName, loadWorldMeta = loadWorldMeta, loadPicture = loadPicture,
                    onShareLink = { onShareLink(shareableRoomUrl(state.roomName)); scope.launch { drawer.close() } },
                    onShareLogs = onShareLogs,
                    onLeave = onLeave,
                    myName = state.myName, myTextures = state.myTextures, connected = state.connection is Connection.Connected,
                    pendingWoka = remember(wokaPicks, state.roomName, state.myTextures) {
                        chosenWokaFor(state.roomName)?.takeIf { c -> state.myTextures.none { it.id == c.id } }
                    },
                    onWoka = { wokaRoom = state.roomName; scope.launch { drawer.close() }; nav.navigate(Route.Woka.path) },
                    onRejoin = { name -> scope.launch { drawer.close() }; onJoin(name, state.roomName) },
                )
            },
        ) {
            Scaffold(
                // Edge to edge doesn't resize for the keyboard by itself: lift everything (including Join) above it.
                modifier = Modifier.imePadding(),
                snackbarHost = { SnackbarHost(snackbar) },
                topBar = {
                    if (inRoom) {
                        RoomTopBar(
                            worldName = details.name, myName = state.myName, myTextures = state.myTextures, myStatus = state.myStatus,
                            onOpen = { scope.launch { drawer.open() } },
                        )
                    }
                },
                bottomBar = {
                    AvBar(
                        state = bar,
                        onToggleMic = { onMicChoice(!muted) },
                        onCamera = { scope.launch { snackbar.showSnackbar(bar.cameraMessage) } },
                        audioDevice = audio.active,
                        onAudio = { showAvSheet = true },
                        onNetwork = { showNetwork = true },
                    )
                },
            ) { padding ->
                NavHost(
                    nav, startDestination = target.path, modifier = Modifier.padding(padding),
                    // Between the top-level screens (Join, Users) just fade; going deeper slides in from the right (below).
                    enterTransition = { fadeIn() }, exitTransition = { fadeOut() },
                    popEnterTransition = { fadeIn() }, popExitTransition = { fadeOut() },
                ) {
                    composable(Route.Join.path) {
                        JoinScreen(
                            state.connection, initialName, texturesFor,
                            chosenFor = chosenWokaFor, wokaPicks = wokaPicks,
                            loadWorldMeta = loadWorldMeta, loadPicture = loadPicture,
                            onWoka = { room -> wokaRoom = room; nav.navigate(Route.Woka.path) },
                            onJoin = onJoin, onSettings = { showSettings = true },
                        )
                    }
                    composable(
                        Route.Woka.path,
                        enterTransition = { slideInHorizontally { it } },
                        exitTransition = { fadeOut() },
                        popEnterTransition = { fadeIn() },
                        popExitTransition = { slideOutHorizontally { it } },
                    ) {
                        WokaPickerScreen(
                            wokaRoom, chosenWokaFor(wokaRoom), loadWokas,
                            onChoose = { woka -> onChooseWoka(wokaRoom, woka); wokaPicks++; nav.popBackStack() },
                            onBack = { nav.popBackStack() },
                        )
                    }
                    composable(
                        Route.Users.path,
                        // The list steps left a little when a screen slides in over it, and back when it leaves.
                        exitTransition = { if (targetState.destination.route.isDeeper()) slideOutHorizontally { -it / 4 } + fadeOut() else fadeOut() },
                        popEnterTransition = { if (initialState.destination.route.isDeeper()) slideInHorizontally { -it / 4 } + fadeIn() else fadeIn() },
                    ) { UsersScreen(
                        state, onOpenPerson = { nav.navigate(Route.User(it).path) }, onOpenConversation = { nav.navigate(Route.Conversation(it).path) },
                        onCommand = onCommand, visits = visits,
                    ) }
                    composable(
                        Route.Conversation.PATTERN,
                        enterTransition = { slideInHorizontally { it } },
                        exitTransition = { if (targetState.destination.route == Route.User.PATTERN) slideOutHorizontally { -it / 4 } + fadeOut() else fadeOut() },
                        popEnterTransition = { if (initialState.destination.route == Route.User.PATTERN) slideInHorizontally { -it / 4 } + fadeIn() else fadeIn() },
                        popExitTransition = { slideOutHorizontally { it } },
                    ) { entry ->
                        val route = parseRoute("conversation/${entry.arguments?.getString("kind")}/${entry.arguments?.getString("id")}") as? Route.Conversation
                        if (route != null) {
                            ConversationScreen(route.key, state, onBack = { nav.popBackStack() }, onOpenPerson = { nav.navigate(Route.User(it).path) }, onCommand = onCommand, onGone = goneBack)
                        }
                    }
                    composable(
                        Route.User.PATTERN,
                        arguments = listOf(navArgument("userId") { type = NavType.IntType }),
                        enterTransition = { slideInHorizontally { it } },
                        exitTransition = { fadeOut() },
                        popEnterTransition = { fadeIn() },
                        popExitTransition = { slideOutHorizontally { it } },
                    ) { entry ->
                        UserDetailScreen(
                            entry.arguments?.getInt("userId") ?: -1, state, onBack = { nav.popBackStack() },
                            onOpenConversation = { nav.navigate(Route.Conversation(it).path) }, onCommand = onCommand, onGone = goneBack,
                        )
                    }
                }
            }
        }

        (state.connection as? Connection.NeedsConsent)?.let { c ->
            AdapterConsentDialog(c.offer) { answer -> onCommand(Command.AnswerAdapter(answer)) }
        }
        if (showSettings) SettingsSheet(adapterUpdates, onPick = onAdapterUpdates, onDismiss = { showSettings = false }, sheetState = settingsSheetState)
        if (showNetwork) NetworkSheet(net, onDismiss = { showNetwork = false }, sheetState = networkSheetState, onReset = onNetworkReset)
        if (showAvSheet) AvSheet(
            onDismiss = { showAvSheet = false }, sheetState = avSheetState,
            devices = audio.devices, active = audio.active, onPick = onAudioPick,
        )
    }
}

/** The screens that slide in over the list. */
private fun String?.isDeeper() = this == Route.User.PATTERN || this == Route.Conversation.PATTERN
