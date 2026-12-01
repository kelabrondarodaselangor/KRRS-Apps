package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.KrrsRepository
import com.example.data.PreferencesManager
import com.example.data.model.RolePermissions
import com.example.ui.components.KrrsBottomNavBar
import com.example.ui.components.KrrsNavRail
import com.example.ui.components.NavDestinationItem
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.MeetingsScreen
import com.example.ui.screens.MemberDirectoryScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.UserManagementScreen
import com.example.ui.viewmodel.KrrsViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object KrrsRoutes {
    const val DASHBOARD = "dashboard"
    const val MEMBERS = "members"
    const val FINANCES = "finances"
    const val MEETINGS = "meetings"
    const val MEETING_DETAIL = "meetings/{meetingId}"
    const val ATTENDANCE = "attendance"
    const val ATTENDANCE_MEETING = "attendance/{meetingId}"
    const val REPORTS = "reports"
    const val USERS = "users"
    const val SETTINGS = "settings"
}

@Composable
fun KrrsApp() {
    val context = LocalContext.current
    val preferencesManager = remember(context) { PreferencesManager(context) }

    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (showSplash) {
        SplashScreen(
            preferencesManager = preferencesManager,
            onFinished = { showSplash = false }
        )
    } else if (currentUser == null) {
        AuthScreen(
            preferencesManager = preferencesManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val user = currentUser!!
        key(user.uid) {
            AuthenticatedKrrsShell(
                firebaseUser = user,
                preferencesManager = preferencesManager
            )
        }
    }
}

@Composable
private fun AuthenticatedKrrsShell(
    firebaseUser: FirebaseUser,
    preferencesManager: PreferencesManager
) {
    val viewModel: KrrsViewModel = viewModel(
        key = firebaseUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                KrrsViewModel(
                    repository = KrrsRepository(db),
                    preferencesManager = preferencesManager,
                    currentUserId = firebaseUser.uid,
                    firebaseUser = firebaseUser
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val role by viewModel.currentRole.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navItems = remember(role) {
        buildList {
            add(NavDestinationItem(KrrsRoutes.DASHBOARD, "Dashboard", Icons.Outlined.Dashboard, Icons.Filled.Dashboard))
            add(NavDestinationItem(KrrsRoutes.MEMBERS, "Members", Icons.Outlined.Groups, Icons.Filled.Groups))
            if (RolePermissions.canAccessFinances(role)) {
                add(NavDestinationItem(KrrsRoutes.FINANCES, "Finance", Icons.Outlined.AccountBalanceWallet, Icons.Filled.AccountBalanceWallet))
            }
            add(NavDestinationItem(KrrsRoutes.MEETINGS, "Meetings", Icons.Outlined.Event, Icons.Filled.Event))
            add(NavDestinationItem(KrrsRoutes.SETTINGS, "Settings", Icons.Outlined.Settings, Icons.Filled.Settings))
        }
    }

    val showTopLevelNav = currentRoute in navItems.map { it.route }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(KrrsRoutes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    KrrsBottomNavBar(
                        items = navItems,
                        currentRoute = currentRoute,
                        onNavigate = ::navigateTopLevel
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                if (showTopLevelNav && useRail) {
                    KrrsNavRail(
                        items = navItems,
                        currentRoute = currentRoute,
                        onNavigate = ::navigateTopLevel
                    )
                }

                NavHost(
                    navController = navController,
                    startDestination = KrrsRoutes.DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(KrrsRoutes.DASHBOARD) {
                        DashboardScreen(
                            viewModel = viewModel,
                            onNavigateMembers = { navigateTopLevel(KrrsRoutes.MEMBERS) },
                            onNavigateFinances = { navController.navigate(KrrsRoutes.FINANCES) },
                            onNavigateMeetings = { navigateTopLevel(KrrsRoutes.MEETINGS) },
                            onNavigateAttendance = { navController.navigate(KrrsRoutes.ATTENDANCE) },
                            onNavigateReports = { navController.navigate(KrrsRoutes.REPORTS) },
                            onNavigateUserManagement = { navController.navigate(KrrsRoutes.USERS) },
                            onNavigateSettings = { navigateTopLevel(KrrsRoutes.SETTINGS) },
                            onOpenMeetingDetail = { mtgId ->
                                navController.navigate("meetings/$mtgId")
                            }
                        )
                    }

                    composable(KrrsRoutes.MEMBERS) {
                        MemberDirectoryScreen(viewModel = viewModel)
                    }

                    composable(KrrsRoutes.FINANCES) {
                        FinanceScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(KrrsRoutes.MEETINGS) {
                        MeetingsScreen(
                            viewModel = viewModel,
                            onOpenAttendanceForMeeting = { mtgId ->
                                navController.navigate("attendance/$mtgId")
                            }
                        )
                    }

                    composable(
                        route = KrrsRoutes.MEETING_DETAIL,
                        arguments = listOf(navArgument("meetingId") { type = NavType.StringType })
                    ) { entry ->
                        val meetingId = entry.arguments?.getString("meetingId")
                        MeetingsScreen(
                            viewModel = viewModel,
                            initialMeetingId = meetingId,
                            onOpenAttendanceForMeeting = { mtgId ->
                                navController.navigate("attendance/$mtgId")
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(KrrsRoutes.ATTENDANCE) {
                        AttendanceScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = KrrsRoutes.ATTENDANCE_MEETING,
                        arguments = listOf(navArgument("meetingId") { type = NavType.StringType })
                    ) { entry ->
                        val meetingId = entry.arguments?.getString("meetingId")
                        AttendanceScreen(
                            viewModel = viewModel,
                            initialMeetingId = meetingId,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(KrrsRoutes.REPORTS) {
                        ReportsScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(KrrsRoutes.USERS) {
                        UserManagementScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(KrrsRoutes.SETTINGS) {
                        SettingsScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }
}
