package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.WhatsAppConnectionStatus
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import com.example.ui.screens.AutomationDashboardScreen
import com.example.ui.screens.ConnectionScreen
import com.example.ui.theme.IosGreen
import com.example.ui.theme.IosRed
import com.example.ui.theme.PulseRelayTheme

const val ROUTE_CONNECTION = "connection"
const val ROUTE_DASHBOARD = "dashboard"

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val viewModel: MainViewModel = viewModel()
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      PulseRelayTheme(darkTheme = uiState.darkMode) {
        PulseRelayApp(
          uiState = uiState,
          viewModel = viewModel,
        )
      }
    }
  }
}

@Composable
fun PulseRelayApp(
  uiState: MainUiState,
  viewModel: MainViewModel,
) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_CONNECTION
  var autoNavigatedOnConnect by rememberSaveable { mutableStateOf(false) }

  // Automatically open main automation dashboard once WhatsApp transitions to CONNECTED
  LaunchedEffect(uiState.waStatus) {
    if (uiState.waStatus == WhatsAppConnectionStatus.CONNECTED && !autoNavigatedOnConnect) {
      autoNavigatedOnConnect = true
      if (currentRoute != ROUTE_DASHBOARD) {
        navController.navigate(ROUTE_DASHBOARD) {
          popUpTo(ROUTE_CONNECTION) { saveState = true }
          launchSingleTop = true
          restoreState = true
        }
      }
    } else if (uiState.waStatus == WhatsAppConnectionStatus.DISCONNECTED) {
      autoNavigatedOnConnect = false
    }
  }

  val navigateToTab: (String) -> Unit = { route ->
    if (route != currentRoute) {
      navController.navigate(route) {
        popUpTo(ROUTE_CONNECTION) { saveState = true }
        launchSingleTop = true
        restoreState = true
      }
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 840.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      topBar = {
        Surface(
          color = MaterialTheme.colorScheme.background,
          tonalElevation = 0.dp,
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Bolt,
                  contentDescription = stringResource(R.string.app_name),
                  tint = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.padding(6.dp),
                )
              }
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(
                  text = stringResource(R.string.app_name),
                  style = MaterialTheme.typography.titleLarge,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Box(
                    modifier = Modifier
                      .size(7.dp)
                      .background(
                        color = if (uiState.wsConnected) IosGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        shape = CircleShape,
                      ),
                  )
                  Spacer(modifier = Modifier.width(5.dp))
                  Text(
                    text = if (uiState.wsConnected) "Realtime Sync" else "REST Mode",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            IconButton(
              onClick = viewModel::toggleDarkMode,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("theme_toggle_button"),
            ) {
              Icon(
                imageVector = if (uiState.darkMode) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                contentDescription = "Toggle light or dark appearance",
                tint = MaterialTheme.colorScheme.onBackground,
              )
            }
          }
        }
      },
      bottomBar = {
        if (!useNavigationRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
          ) {
            NavigationBarItem(
              selected = currentRoute == ROUTE_CONNECTION,
              onClick = { navigateToTab(ROUTE_CONNECTION) },
              modifier = Modifier.testTag("nav_connection"),
              icon = {
                Icon(
                  imageVector = if (currentRoute == ROUTE_CONNECTION) Icons.Filled.Link else Icons.Outlined.Link,
                  contentDescription = stringResource(R.string.tab_connection),
                )
              },
              label = {
                Text(
                  text = stringResource(R.string.tab_connection),
                  fontWeight = FontWeight.SemiBold,
                )
              },
              colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
              ),
            )
            NavigationBarItem(
              selected = currentRoute == ROUTE_DASHBOARD,
              onClick = { navigateToTab(ROUTE_DASHBOARD) },
              modifier = Modifier.testTag("nav_automation"),
              icon = {
                Icon(
                  imageVector = if (currentRoute == ROUTE_DASHBOARD) Icons.Filled.Tune else Icons.Outlined.Tune,
                  contentDescription = stringResource(R.string.tab_automation),
                )
              },
              label = {
                Text(
                  text = stringResource(R.string.tab_automation),
                  fontWeight = FontWeight.SemiBold,
                )
              },
              colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
              ),
            )
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (useNavigationRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            NavigationRailItem(
              selected = currentRoute == ROUTE_CONNECTION,
              onClick = { navigateToTab(ROUTE_CONNECTION) },
              icon = {
                Icon(
                  imageVector = if (currentRoute == ROUTE_CONNECTION) Icons.Filled.Link else Icons.Outlined.Link,
                  contentDescription = stringResource(R.string.tab_connection),
                )
              },
              label = { Text(stringResource(R.string.tab_connection)) },
            )
            NavigationRailItem(
              selected = currentRoute == ROUTE_DASHBOARD,
              onClick = { navigateToTab(ROUTE_DASHBOARD) },
              icon = {
                Icon(
                  imageVector = if (currentRoute == ROUTE_DASHBOARD) Icons.Filled.Tune else Icons.Outlined.Tune,
                  contentDescription = stringResource(R.string.tab_automation),
                )
              },
              label = { Text(stringResource(R.string.tab_automation)) },
            )
          }
        }

        Box(modifier = Modifier.weight(1f)) {
          NavHost(
            navController = navController,
            startDestination = ROUTE_CONNECTION,
            modifier = Modifier.fillMaxSize(),
          ) {
            composable(ROUTE_CONNECTION) {
              ConnectionScreen(
                uiState = uiState,
                onServerUrlChange = viewModel::updateServerUrl,
                onEmailChange = viewModel::updateEmailInput,
                onPasswordChange = viewModel::updatePasswordInput,
                onSignIn = viewModel::signIn,
                onSignOut = viewModel::signOut,
                onCountryCodeChange = viewModel::updateCountryCode,
                onPhoneNumberChange = viewModel::updatePhoneNumber,
                onConnectClick = viewModel::connectWhatsApp,
                onGeneratePairingCodeClick = viewModel::generatePairingCode,
                onDisconnectClick = viewModel::disconnectWhatsApp,
                onOpenAutomationClick = { navigateToTab(ROUTE_DASHBOARD) },
              )
            }
            composable(ROUTE_DASHBOARD) {
              AutomationDashboardScreen(
                uiState = uiState,
                onNavigateToConnection = { navigateToTab(ROUTE_CONNECTION) },
                onTargetJidChange = viewModel::updateTargetJid,
                onLoadChats = viewModel::loadChats,
                onScriptTextChange = viewModel::updateScriptText,
                onSuffixChange = viewModel::updateSuffix,
                onSecretKeywordChange = viewModel::updateSecretKeywordInput,
                onClearSecretKeyword = viewModel::clearSecretKeyword,
                onCaseSensitiveChange = viewModel::updateCaseSensitive,
                onAllowSelfTriggerChange = viewModel::updateAllowSelfTrigger,
                onAllowTargetChatTriggerChange = viewModel::updateAllowTargetChatTrigger,
                onDelayMsChange = viewModel::updateDelayMsInput,
                onSaveConfigClick = { viewModel.saveFullAutomationConfig() },
                onStartClick = viewModel::startAutomation,
                onPauseClick = viewModel::pauseAutomation,
                onStopClick = viewModel::stopAutomation,
              )
            }
          }

          // Floating iOS-style toast banner
          androidx.compose.animation.AnimatedVisibility(
            visible = uiState.bannerMessage != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
              .align(Alignment.TopCenter)
              .padding(horizontal = 16.dp, vertical = 6.dp),
          ) {
            val bg = if (uiState.bannerIsError) IosRed else MaterialTheme.colorScheme.onBackground
            Surface(
              onClick = viewModel::dismissBanner,
              shape = CircleShape,
              color = bg,
              shadowElevation = 6.dp,
            ) {
              Text(
                text = uiState.bannerMessage.orEmpty(),
                style = MaterialTheme.typography.labelLarge,
                color = if (uiState.bannerIsError) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.background,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
              )
            }
          }
        }
      }
    }
  }
}
