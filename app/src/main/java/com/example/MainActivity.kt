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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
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
import com.example.data.ai.MultiAgentOrchestrator
import com.example.data.model.UiState
import com.example.data.repository.CreatorFirestoreRepository
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.signOut
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CharactersScreen
import com.example.ui.screens.ProductionDetailScreen
import com.example.ui.screens.PromptsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.CreatorOSTheme
import com.example.ui.viewmodel.CreatorStudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_STUDIO = "studio"
const val ROUTE_CHARACTERS = "characters"
const val ROUTE_PROMPTS = "prompts"
const val ROUTE_PRODUCTION_DETAIL = "production_detail/{productionId}"

private data class StudioNavItem(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val STUDIO_NAV_ITEMS =
  listOf(
    StudioNavItem(
      route = ROUTE_STUDIO,
      labelRes = R.string.nav_studio,
      selectedIcon = Icons.Rounded.AutoAwesome,
      unselectedIcon = Icons.Outlined.AutoAwesome,
      testTag = "nav_studio",
    ),
    StudioNavItem(
      route = ROUTE_CHARACTERS,
      labelRes = R.string.nav_characters,
      selectedIcon = Icons.Rounded.Face,
      unselectedIcon = Icons.Outlined.Face,
      testTag = "nav_characters",
    ),
    StudioNavItem(
      route = ROUTE_PROMPTS,
      labelRes = R.string.nav_prompts,
      selectedIcon = Icons.Rounded.Description,
      unselectedIcon = Icons.Outlined.Description,
      testTag = "nav_prompts",
    ),
  )

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    setContent { AppNavigation() }
  }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
  val currentUser by
    auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val user = currentUser

  if (user == null) {
    CreatorOSTheme(darkTheme = true) {
      Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        AuthScreen(onAuthSuccess = {})
      }
    }
  } else {
    key(user.uid) { CreatorOSMainContent(currentUserId = user.uid) }
  }
}

@Composable
private fun CreatorOSMainContent(currentUserId: String) {
  val viewModel: CreatorStudioViewModel =
    viewModel(
      key = currentUserId,
      factory =
        viewModelFactory {
          initializer {
            val app =
              checkNotNull(this[APPLICATION_KEY]) {
                "APPLICATION_KEY missing from CreationExtras"
              }
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            CreatorStudioViewModel(
              repository = CreatorFirestoreRepository(db),
              orchestrator = MultiAgentOrchestrator(),
              currentUserId = currentUserId,
            )
          }
        },
    )

  val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
  val charactersState by viewModel.charactersState.collectAsStateWithLifecycle()
  val promptsState by viewModel.promptsState.collectAsStateWithLifecycle()
  val productionsState by viewModel.productionsState.collectAsStateWithLifecycle()
  val agentRunState by viewModel.agentRunState.collectAsStateWithLifecycle()
  val topicBrief by viewModel.topicBrief.collectAsStateWithLifecycle()
  val selectedPlatform by viewModel.selectedPlatform.collectAsStateWithLifecycle()
  val selectedDurationSec by viewModel.selectedDurationSec.collectAsStateWithLifecycle()
  val selectedCharacterId by viewModel.selectedCharacterId.collectAsStateWithLifecycle()
  val selectedEngine by viewModel.selectedEngine.collectAsStateWithLifecycle()
  val appliedPromptTitle by viewModel.appliedPromptTitle.collectAsStateWithLifecycle()
  val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route
  val showTopLevelNav = currentRoute in setOf(ROUTE_STUDIO, ROUTE_CHARACTERS, ROUTE_PROMPTS)

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(snackbarMessage) {
    val msg = snackbarMessage
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearSnackbar()
    }
  }

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  CreatorOSTheme(darkTheme = isDarkTheme) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useNavigationRail = maxWidth >= 600.dp

      Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
          if (showTopLevelNav && !useNavigationRail) {
            NavigationBar {
              STUDIO_NAV_ITEMS.forEach { item ->
                val selected = currentRoute == item.route
                NavigationBarItem(
                  selected = selected,
                  onClick = {
                    if (!selected) {
                      navController.navigate(item.route) {
                        popUpTo(ROUTE_STUDIO) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                      }
                    }
                  },
                  icon = {
                    Icon(
                      imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                      contentDescription = stringResource(item.labelRes),
                    )
                  },
                  label = { Text(stringResource(item.labelRes)) },
                  modifier = Modifier.testTag(item.testTag),
                )
              }
            }
          }
        },
      ) { innerPadding ->
        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          if (showTopLevelNav && useNavigationRail) {
            NavigationRail(modifier = Modifier.fillMaxHeight()) {
              STUDIO_NAV_ITEMS.forEach { item ->
                val selected = currentRoute == item.route
                NavigationRailItem(
                  selected = selected,
                  onClick = {
                    if (!selected) {
                      navController.navigate(item.route) {
                        popUpTo(ROUTE_STUDIO) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                      }
                    }
                  },
                  icon = {
                    Icon(
                      imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                      contentDescription = stringResource(item.labelRes),
                    )
                  },
                  label = { Text(stringResource(item.labelRes)) },
                  modifier = Modifier.testTag(item.testTag),
                )
              }
            }
          }

          Box(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            contentAlignment = Alignment.TopCenter,
          ) {
            NavHost(
              navController = navController,
              startDestination = ROUTE_STUDIO,
              modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
            ) {
              composable(ROUTE_STUDIO) {
                StudioScreen(
                  charactersState = charactersState,
                  promptsState = promptsState,
                  productionsState = productionsState,
                  selectedCharacterId = selectedCharacterId,
                  isOpenAiConfigured = viewModel.isOpenAiConfigured,
                  selectedEngine = selectedEngine,
                  selectedPlatform = selectedPlatform,
                  selectedDurationSec = selectedDurationSec,
                  topicBrief = topicBrief,
                  appliedPromptTitle = appliedPromptTitle,
                  agentRunState = agentRunState,
                  isDarkTheme = isDarkTheme,
                  onToggleTheme = viewModel::toggleTheme,
                  onSignOut = { signOut(credentialManager = credentialManager, scope = scope) },
                  onSelectCharacter = viewModel::selectCharacter,
                  onSelectEngine = viewModel::selectEngine,
                  onSelectPlatform = viewModel::selectPlatform,
                  onSelectDuration = viewModel::selectDuration,
                  onTopicBriefChange = viewModel::updateTopicBrief,
                  onClearAppliedPrompt = viewModel::clearAppliedPrompt,
                  onDismissAgentStatus = viewModel::clearAgentStatus,
                  onOrchestrate = { character ->
                    viewModel.orchestrateProduction(character) { prodId ->
                      navController.navigate("production_detail/$prodId")
                    }
                  },
                  onCreateBlank = { character ->
                    viewModel.createBlankProduction(character) { prodId ->
                      navController.navigate("production_detail/$prodId")
                    }
                  },
                  onOpenProduction = { prodId ->
                    navController.navigate("production_detail/$prodId")
                  },
                  onNavigateCharacters = {
                    navController.navigate(ROUTE_CHARACTERS) {
                      popUpTo(ROUTE_STUDIO) { saveState = true }
                      launchSingleTop = true
                      restoreState = true
                    }
                  },
                  onNavigatePrompts = {
                    navController.navigate(ROUTE_PROMPTS) {
                      popUpTo(ROUTE_STUDIO) { saveState = true }
                      launchSingleTop = true
                      restoreState = true
                    }
                  },
                )
              }

              composable(ROUTE_CHARACTERS) {
                CharactersScreen(
                  charactersState = charactersState,
                  selectedCharacterId = selectedCharacterId,
                  onSelectForStudio = { character ->
                    viewModel.selectCharacter(character.id)
                    navController.navigate(ROUTE_STUDIO) {
                      popUpTo(ROUTE_STUDIO) { saveState = true }
                      launchSingleTop = true
                      restoreState = true
                    }
                  },
                  onSaveCharacter = viewModel::saveCharacter,
                  onDeleteCharacter = viewModel::deleteCharacter,
                  onShowMessage = viewModel::notifyUser,
                )
              }

              composable(ROUTE_PROMPTS) {
                PromptsScreen(
                  promptsState = promptsState,
                  charactersState = charactersState,
                  onToggleFavorite = viewModel::togglePromptFavorite,
                  onSavePrompt = viewModel::savePrompt,
                  onDeletePrompt = viewModel::deletePrompt,
                  onUseInStudio = { prompt, filledText ->
                    viewModel.applyPromptToStudio(prompt, filledText)
                    navController.navigate(ROUTE_STUDIO) {
                      popUpTo(ROUTE_STUDIO) { saveState = true }
                      launchSingleTop = true
                      restoreState = true
                    }
                  },
                  onRefineWithAi = viewModel::refinePromptWithAi,
                  onShowMessage = viewModel::notifyUser,
                )
              }

              composable(
                route = ROUTE_PRODUCTION_DETAIL,
                arguments = listOf(navArgument("productionId") { type = NavType.StringType }),
              ) { entry ->
                val productionId = entry.arguments?.getString("productionId").orEmpty()
                val productionFlow =
                  remember(productionId) { viewModel.observeProduction(productionId) }
                val shotsFlow = remember(productionId) { viewModel.observeShots(productionId) }
                val productionState by productionFlow.collectAsStateWithLifecycle()
                val shotsState by shotsFlow.collectAsStateWithLifecycle()
                val characters = (charactersState as? UiState.Success)?.data.orEmpty()

                ProductionDetailScreen(
                  productionState = productionState,
                  shotsState = shotsState,
                  characters = characters,
                  onBack = { navController.popBackStack() },
                  onUpdateStatus = { newStatus ->
                    viewModel.updateProductionStatus(productionId, newStatus)
                  },
                  onDeleteProduction = {
                    viewModel.deleteProduction(productionId) { navController.popBackStack() }
                  },
                  onToggleShotCompleted = { shot ->
                    viewModel.toggleShotCompleted(productionId, shot)
                  },
                  onSaveShot = { shot -> viewModel.saveShot(productionId, shot) },
                  onDeleteShot = { shotId -> viewModel.deleteShot(productionId, shotId) },
                  onShowMessage = viewModel::notifyUser,
                )
              }
            }
          }
        }
      }
    }
  }
}
