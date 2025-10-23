package com.example.lifetracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.lifetracker.ui.theme.LifeTrackerTheme
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LifecycleEvent(
    val eventName: String,
    val timestamp: String,
    val color: Color
)

data class LifeTrackerUiState(
    val log: List<LifecycleEvent> = emptyList(),
    val isSnackbarEnabled: Boolean = true
)


class LifeTrackerViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(LifeTrackerUiState())
    val uiState: StateFlow<LifeTrackerUiState> = _uiState.asStateFlow()

    private val _snackbarEvent = Channel<String>(Channel.BUFFERED)
    val snackbarEvent = _snackbarEvent.receiveAsFlow()

    fun logEvent(eventName: String) {
        val timestamp = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())

        val color = when (eventName) {
            "ON_CREATE", "ON_START", "ON_RESUME" -> Color(0xFF4CAF50) // Green (Starting/Active)
            "ON_PAUSE", "ON_STOP", "ON_DESTROY" -> Color(0xFFF44336) // Red (Stopping/Inactive)
            "ON_RESTART" -> Color(0xFFFF9800) // Orange (Restarting)
            else -> Color.Gray
        }

        val newEvent = LifecycleEvent(eventName, timestamp, color)

        _uiState.update { currentState ->
            currentState.copy(log = currentState.log + newEvent)
        }

        if (_uiState.value.isSnackbarEnabled) {
            viewModelScope.launch {
                _snackbarEvent.send("Transition: $eventName")
            }
        }
    }
    fun toggleSnackbar(enabled: Boolean) {
        _uiState.update { it.copy(isSnackbarEnabled = enabled) }
    }
}

class MainActivity : ComponentActivity() {

    private val viewModel: LifeTrackerViewModel by viewModels()

    private val lifecycleObserver = object : DefaultLifecycleObserver {
        override fun onCreate(owner: LifecycleOwner) = viewModel.logEvent("ON_CREATE")
        override fun onStart(owner: LifecycleOwner) = viewModel.logEvent("ON_START")
        override fun onResume(owner: LifecycleOwner) = viewModel.logEvent("ON_RESUME")
        override fun onPause(owner: LifecycleOwner) = viewModel.logEvent("ON_PAUSE")
        override fun onStop(owner: LifecycleOwner) = viewModel.logEvent("ON_STOP")
        override fun onDestroy(owner: LifecycleOwner) = viewModel.logEvent("ON_DESTROY")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycle.addObserver(lifecycleObserver)

        setContent {
            LifeTrackerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    LifeTrackerScreen(viewModel = viewModel)
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeTrackerScreen(viewModel: LifeTrackerViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvent.collect { message ->
            scope.launch {
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    LaunchedEffect(uiState.log.size) {
        if (uiState.log.isNotEmpty()) {
            listState.animateScrollToItem(uiState.log.size - 1)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("LifeTracker - Activity Logger") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SettingsAndStatusCard(
                log = uiState.log,
                isSnackbarEnabled = uiState.isSnackbarEnabled,
                onSnackbarToggle = viewModel::toggleSnackbar
            )

            Text(
                text = "Lifecycle Event Log",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Divider(modifier = Modifier.padding(horizontal = 16.dp))

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(uiState.log) { event ->
                    LogEntryRow(event = event)
                }
            }
        }
    }
}

@Composable
fun SettingsAndStatusCard(
    log: List<LifecycleEvent>,
    isSnackbarEnabled: Boolean,
    onSnackbarToggle: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            val currentEvent = log.lastOrNull()
            Text(
                text = "Current State:",
                style = MaterialTheme.typography.titleMedium
            )
            Row(
                modifier = Modifier.fillMaxWidth().animateContentSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = currentEvent?.eventName ?: "N/A",
                    color = currentEvent?.color ?: Color.Gray,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = currentEvent?.timestamp ?: "",
                    style = MaterialTheme.typography.labelMedium
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Divider()
            Spacer(modifier = Modifier.height(16.dp)) // <-- FIX: Changed 'f' to 'dp'

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Show Snackbar Notifications", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = isSnackbarEnabled, onCheckedChange = onSnackbarToggle)
            }
        }
    }
}

@Composable
fun LogEntryRow(event: LifecycleEvent) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, event.color.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
            .background(event.color.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .height(12.dp)
                .padding(end = 8.dp)
                .background(event.color, RoundedCornerShape(2.dp))
                .fillMaxWidth(0.01f)
        )

        Text(
            text = event.eventName,
            color = event.color,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f)
        )

        Text(
            text = event.timestamp,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Preview(showBackground = true)
@Composable
fun LifeTrackerScreenPreview() {
    LifeTrackerTheme {
        val mockViewModel = LifeTrackerViewModel().apply {
            logEvent("ON_CREATE")
            logEvent("ON_START")
            logEvent("ON_RESUME")
        }
        LifeTrackerScreen(viewModel = mockViewModel)
    }
}

