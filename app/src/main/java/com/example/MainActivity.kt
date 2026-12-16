package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutUser
import com.example.core.configureAppCheck
import com.example.data.CloudGalleryRepository
import com.example.data.CreationItem
import com.example.data.PreferencesRepository
import com.example.ui.GalleryUiState
import com.example.ui.StudioViewModel
import com.example.ui.components.StudioToolId
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.StudioStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.AudioTextStudioScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.ImageStudioScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.screens.VideoStudioScreen
import com.example.ui.theme.MtalibaniStudioTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_TOOLS = "tools"
private const val ROUTE_GALLERY = "gallery"
private const val ROUTE_ACCOUNT = "account"
private const val ROUTE_TOOL_PREFIX = "tool/"

private data class TopLevelNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent BEFORE UI or any Firebase operation.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val prefsRepo = remember(context) { PreferencesRepository(context.applicationContext) }
            val language by prefsRepo.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.SWAHILI)
            val darkTheme by prefsRepo.darkThemeFlow.collectAsStateWithLifecycle(initialValue = true)
            val strings = remember(language) { stringsFor(language) }

            MtalibaniStudioTheme(darkTheme = darkTheme) {
                AppNavigation(
                    strings = strings,
                    language = language,
                    darkTheme = darkTheme,
                    onSelectLanguage = { lang -> scope.launch { prefsRepo.setLanguage(lang) } },
                    onToggleDarkTheme = { isDark -> scope.launch { prefsRepo.setDarkTheme(isDark) } }
                )
            }
        }
    }
}

@Composable
private fun AppNavigation(
    strings: StudioStrings,
    language: AppLanguage,
    darkTheme: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            strings = strings,
            language = language,
            onToggleLanguage = {
                val next = if (language == AppLanguage.SWAHILI) AppLanguage.ENGLISH else AppLanguage.SWAHILI
                onSelectLanguage(next)
            },
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedStudioApp(
                user = user,
                currentUserId = user.uid,
                strings = strings,
                language = language,
                darkTheme = darkTheme,
                onSelectLanguage = onSelectLanguage,
                onToggleDarkTheme = onToggleDarkTheme,
                onSignOut = {
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedStudioApp(
    user: FirebaseUser,
    currentUserId: String,
    strings: StudioStrings,
    language: AppLanguage,
    darkTheme: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val galleryRepository = remember(appContext) { CloudGalleryRepository(appContext) }
    val studioViewModel: StudioViewModel = viewModel(
        key = currentUserId,
        factory = StudioViewModel.provideFactory(
            appContext = appContext,
            galleryRepository = galleryRepository,
            currentUserId = currentUserId
        )
    )

    val galleryState by studioViewModel.galleryState.collectAsStateWithLifecycle()
    val cloudCount = (galleryState as? GalleryUiState.Success)?.items?.size ?: 0
    var selectedGalleryItem by remember { mutableStateOf<CreationItem?>(null) }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val showMessage: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val topLevelItems = remember(strings) {
        listOf(
            TopLevelNavItem(
                route = ROUTE_DASHBOARD,
                label = strings.navDashboard,
                selectedIcon = Icons.Filled.Home,
                unselectedIcon = Icons.Outlined.Home
            ),
            TopLevelNavItem(
                route = ROUTE_TOOLS,
                label = strings.navCreate,
                selectedIcon = Icons.Filled.AutoAwesome,
                unselectedIcon = Icons.Outlined.AutoAwesome
            ),
            TopLevelNavItem(
                route = ROUTE_GALLERY,
                label = strings.navGallery,
                selectedIcon = Icons.Filled.Collections,
                unselectedIcon = Icons.Outlined.Collections
            ),
            TopLevelNavItem(
                route = ROUTE_ACCOUNT,
                label = strings.navProfile,
                selectedIcon = Icons.Filled.Person,
                unselectedIcon = Icons.Outlined.Person
            )
        )
    }

    val isTopLevelRoute = topLevelItems.any { it.route == currentRoute }

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openTool: (StudioToolId) -> Unit = { toolId ->
        navController.navigate("$ROUTE_TOOL_PREFIX${toolId.name}")
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail && isTopLevelRoute) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        topLevelItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${item.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail && isTopLevelRoute) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        topLevelItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag("rail_${item.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 820.dp)
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                strings = strings,
                                language = language,
                                galleryState = galleryState,
                                onToggleLanguage = {
                                    val next = if (language == AppLanguage.SWAHILI) AppLanguage.ENGLISH else AppLanguage.SWAHILI
                                    onSelectLanguage(next)
                                },
                                onOpenTool = openTool,
                                onOpenGallery = { navigateTopLevel(ROUTE_GALLERY) },
                                onSelectCreation = { item ->
                                    selectedGalleryItem = item
                                    navigateTopLevel(ROUTE_GALLERY)
                                }
                            )
                        }
                        composable(ROUTE_TOOLS) {
                            ToolsHubScreen(
                                strings = strings,
                                onOpenTool = openTool
                            )
                        }
                        composable(ROUTE_GALLERY) {
                            GalleryScreen(
                                galleryState = galleryState,
                                viewModel = studioViewModel,
                                strings = strings,
                                selectedItem = selectedGalleryItem,
                                onSelectItem = { selectedGalleryItem = it },
                                onShowMessage = showMessage
                            )
                        }
                        composable(ROUTE_ACCOUNT) {
                            AccountScreen(
                                user = user,
                                strings = strings,
                                language = language,
                                darkTheme = darkTheme,
                                cloudCount = cloudCount,
                                onSelectLanguage = onSelectLanguage,
                                onToggleDarkTheme = onToggleDarkTheme,
                                onSignOut = onSignOut
                            )
                        }
                        composable("${ROUTE_TOOL_PREFIX}{toolId}") { backStackEntry ->
                            val rawId = backStackEntry.arguments?.getString("toolId")
                            val toolId = StudioToolId.entries.firstOrNull { it.name == rawId }
                                ?: StudioToolId.IMAGE_GEN
                            when (toolId) {
                                StudioToolId.IMAGE_GEN,
                                StudioToolId.POSTER_MAKER,
                                StudioToolId.PHOTO_EDIT -> {
                                    ImageStudioScreen(
                                        mode = toolId,
                                        viewModel = studioViewModel,
                                        strings = strings,
                                        onShowMessage = showMessage,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                StudioToolId.VIDEO_GEN,
                                StudioToolId.IMAGE_TO_VIDEO -> {
                                    VideoStudioScreen(
                                        isImageToVideo = toolId == StudioToolId.IMAGE_TO_VIDEO,
                                        viewModel = studioViewModel,
                                        strings = strings,
                                        language = language,
                                        onShowMessage = showMessage,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                StudioToolId.SONG_WRITER,
                                StudioToolId.MUSIC_ASSISTANT,
                                StudioToolId.YOUTUBE_SEO -> {
                                    AudioTextStudioScreen(
                                        mode = toolId,
                                        viewModel = studioViewModel,
                                        strings = strings,
                                        language = language,
                                        onShowMessage = showMessage,
                                        onBack = { navController.popBackStack() }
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
