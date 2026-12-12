package `in`.avaneeshc.newday.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.avaneeshc.newday.BuildConfig
import `in`.avaneeshc.newday.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    dailyProgressionByDefault: Boolean,
    onDailyProgressionByDefaultChange: (Boolean) -> Unit,
    readAloudByDefault: Boolean,
    onReadAloudByDefaultChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showPrivacyOverview by remember { mutableStateOf(false) }

    if (showPrivacyOverview) {
        AlertDialog(
            onDismissRequest = { showPrivacyOverview = false },
            title = { Text("Privacy overview") },
            text = {
                Text(
                    "NewDay stores imported PDFs, library details, reading progress, and " +
                        "annotations on this device. The app does not upload this data to a " +
                        "NewDay account. Text-to-speech is provided by your Android speech " +
                        "engine; check that provider's privacy information for its data practices."
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyOverview = false }) {
                    Text("Done")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings & About") },
                navigationIcon = {
                    androidx.compose.material3.IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        },
        modifier = modifier
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item {
                SectionTitle("Appearance")
            }
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEach { option ->
                        val title = when (option) {
                            ThemeMode.SYSTEM -> "System default"
                            ThemeMode.LIGHT -> "Light"
                            ThemeMode.DARK -> "Dark"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onThemeModeChange(option) }
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = themeMode == option,
                                onClick = { onThemeModeChange(option) }
                            )
                            Text(
                                text = title,
                                modifier = Modifier.padding(start = 12.dp),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
            item {
                SectionTitle("Reading defaults")
            }
            item {
                ListItem(
                    headlineContent = { Text("Daily progression") },
                    supportingContent = {
                        Text("Use daily page goals for newly imported PDFs")
                    },
                    trailingContent = {
                        Switch(
                            checked = dailyProgressionByDefault,
                            onCheckedChange = null
                        )
                    },
                    modifier = Modifier.clickable {
                        onDailyProgressionByDefaultChange(!dailyProgressionByDefault)
                    }
                )
            }
            item {
                ListItem(
                    headlineContent = { Text("Read aloud by default") },
                    supportingContent = {
                        Text("Enable text-to-speech for newly imported PDFs")
                    },
                    trailingContent = {
                        Switch(
                            checked = readAloudByDefault,
                            onCheckedChange = null
                        )
                    },
                    modifier = Modifier.clickable {
                        onReadAloudByDefaultChange(!readAloudByDefault)
                    }
                )
            }
            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                SectionTitle("About")
            }
            item {
                ListItem(
                    headlineContent = { Text("NewDay") },
                    supportingContent = { Text("A fresh page, every day.") }
                )
            }
            item {
                ListItem(
                    headlineContent = { Text("Version") },
                    supportingContent = { Text(BuildConfig.VERSION_NAME) }
                )
            }
            item {
                ListItem(
                    headlineContent = { Text("Privacy overview") },
                    supportingContent = { Text("How your documents and reading data are handled") },
                    leadingContent = {
                        Icon(Icons.Default.PrivacyTip, contentDescription = null)
                    },
                    modifier = Modifier.clickable { showPrivacyOverview = true }
                )
            }
            item {
                ListItem(
                    headlineContent = { Text("Send feedback") },
                    supportingContent = { Text("Share a suggestion or report a problem") },
                    leadingContent = {
                        Icon(Icons.Default.Feedback, contentDescription = null)
                    },
                    modifier = Modifier.clickable {
                        val sendIntent = Intent(
                            Intent.ACTION_SENDTO,
                            Uri.fromParts("mailto", "app.avaneesh@gmail.com", null)
                        ).apply {
                            putExtra(Intent.EXTRA_SUBJECT, "NewDay Feedback: ")
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Hi Avaneesh,\n\nI'd like to share some feedback about NewDay:\n\n"
                            )
                        }
                        try {
                            context.startActivity(sendIntent)
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(
                                context,
                                "No email app is available to send feedback.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
            }
            item {
                ListItem(
                    headlineContent = { Text("Source code") },
                    supportingContent = { Text("View the NewDay project on GitHub") },
                    leadingContent = {
                        Icon(Icons.Default.Code, contentDescription = null)
                    },
                    modifier = Modifier.clickable {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/Avaneesh-Chopdekar/NewDay")
                        )
                        try {
                            context.startActivity(intent)
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(
                                context,
                                "No app is available to open the project link.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
            }
            item {
                Text(
                    text = "Made with care by Avaneesh Chopdekar, with the hope that NewDay helps make daily reading a little more focused, consistent, and rewarding.",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary
    )
}
