package com.example.clubpoker.ui.compliance

import com.example.clubpoker.data.userFriendlyMessage
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.BuildConfig
import com.example.clubpoker.data.ServerEnvironment
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.ui.common.ActiveServerTag
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.launch

private val GRIEVANCE_CATEGORIES = listOf(
    "Gameplay",
    "Billing",
    "Moderation",
    "Account",
    "Other",
)

private const val MAX_SUBJECT_LEN = 120
private const val MAX_DESCRIPTION_LEN = 2000

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GrievanceScreen(
    api: PokerApiClient,
    session: UserSession,
    initialCategory: String = "Gameplay",
    onBack: () -> Unit,
    remoteConfig: com.example.clubpoker.data.RemoteConfig = com.example.clubpoker.data.RemoteConfig.DEFAULT,
) {
    val scope = rememberCoroutineScope()
    val normalizedInitial = remember(initialCategory) {
        GRIEVANCE_CATEGORIES.firstOrNull { it.equals(initialCategory.trim(), ignoreCase = true) }
            ?: "Gameplay"
    }

    var selectedCategory by remember(normalizedInitial) { mutableStateOf(normalizedInitial) }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var submittedTicketId by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        containerColor = PokerColors.DeepBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PokerColors.SurfaceDark),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = PokerColors.TextPrimary,
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Support & Grievance",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (BuildConfig.DEBUG) {
                                "Compliance & reporting • ${ServerEnvironment.shortLabel(session.serverUrl)}"
                            } else {
                                "Compliance & reporting"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.TextMuted,
                        )
                    }
                },
                actions = {
                    ActiveServerTag(
                        serverUrl = session.serverUrl,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val ticketId = submittedTicketId
            if (ticketId != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = PokerColors.FeltEdge),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, PokerColors.SignalGood.copy(alpha = 0.6f), RoundedCornerShape(16.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = PokerColors.SignalGood,
                                modifier = Modifier.size(28.dp),
                            )
                            Column {
                                Text(
                                    text = "Grievance Submitted",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = PokerColors.SignalGood,
                                )
                                Text(
                                    text = "Report Submitted",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PokerColors.Gold,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        Text(
                            text = "Your report has been logged for review under category \"$selectedCategory\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PokerColors.TextPrimary,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    submittedTicketId = null
                                    subject = ""
                                    description = ""
                                    errorMessage = null
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Submit Another", color = PokerColors.TextPrimary)
                            }
                            Button(
                                onClick = onBack,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PokerColors.Gold,
                                    contentColor = Color(0xFF1A1304),
                                ),
                            ) {
                                Text("Done", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, PokerColors.SurfaceElevated, RoundedCornerShape(16.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Category",
                            style = MaterialTheme.typography.labelLarge,
                            color = PokerColors.Gold,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val categories = remoteConfig.limits.grievanceCategories
                        val maxSubj = remoteConfig.limits.grievanceSubjectMaxLen
                        val maxDesc = remoteConfig.limits.grievanceDescriptionMaxLen
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            categories.forEach { category ->
                                FilterChip(
                                    selected = selectedCategory == category.id,
                                    onClick = { selectedCategory = category.id },
                                    label = { Text(category.label) },
                                )
                            }
                        }

                        OutlinedTextField(
                            value = subject,
                            onValueChange = {
                                subject = it.take(maxSubj)
                                errorMessage = null
                            },
                            label = { Text("Subject") },
                            placeholder = { Text("Brief summary of the issue") },
                            singleLine = true,
                            supportingText = {
                                Text("${subject.trim().length}/$maxSubj")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = description,
                            onValueChange = {
                                description = it.take(maxDesc)
                                errorMessage = null
                            },
                            label = { Text("Description") },
                            placeholder = { Text("Include table code, hand ID, or details...") },
                            minLines = 5,
                            maxLines = 10,
                            supportingText = {
                                Text("${description.trim().length}/$maxDesc")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (errorMessage != null) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0x33B22A30)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = errorMessage.orEmpty(),
                                    color = Color(0xFFFFB4AB),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val cleanSubject = subject.trim()
                                val cleanDesc = description.trim()
                                when {
                                    cleanSubject.isEmpty() ->
                                        errorMessage = "Subject is required (1-$MAX_SUBJECT_LEN characters)."
                                    cleanSubject.length > MAX_SUBJECT_LEN ->
                                        errorMessage = "Subject cannot exceed $MAX_SUBJECT_LEN characters."
                                    cleanDesc.isEmpty() ->
                                        errorMessage = "Description is required (1-$MAX_DESCRIPTION_LEN characters)."
                                    cleanDesc.length > MAX_DESCRIPTION_LEN ->
                                        errorMessage = "Description cannot exceed $MAX_DESCRIPTION_LEN characters."
                                    else -> {
                                        scope.launch {
                                            submitting = true
                                            errorMessage = null
                                            api.submitGrievance(
                                                serverUrl = session.serverUrl,
                                                token = session.accessToken,
                                                category = selectedCategory,
                                                subject = cleanSubject,
                                                description = cleanDesc,
                                            ).onSuccess { receipt ->
                                                submitting = false
                                                submittedTicketId = receipt.ticketId
                                                scope.launch {
                                                    api.submitDiagnosticReport(
                                                        serverUrl = session.serverUrl,
                                                        token = session.accessToken,
                                                        summary = "[$selectedCategory] $cleanSubject (#${receipt.ticketId})",
                                                        appVersion = BuildConfig.VERSION_NAME,
                                                    )
                                                }
                                            }.onFailure { err ->
                                                submitting = false
                                                errorMessage = err.userFriendlyMessage("Failed to submit grievance")
                                            }
                                        }
                                    }
                                }
                            },
                            enabled = !submitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PokerColors.Gold,
                                contentColor = Color(0xFF1A1304),
                            ),
                        ) {
                            if (submitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF1A1304),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Submitting...", fontWeight = FontWeight.Bold)
                            } else {
                                Text("Submit Report", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
        }
    }
}
