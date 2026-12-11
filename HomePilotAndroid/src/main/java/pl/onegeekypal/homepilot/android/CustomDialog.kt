package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.window.Dialog

@Composable
fun CustomDialog(
    showDialog: Boolean,
    onDismiss: () -> Unit = {},
    title: String,
    content: String,
    onConfirm: () -> Unit = {},
    confirmText: String? = null,
    dismissText: String? = null,
) {
    if (showDialog) {
        Dialog(onDismissRequest = onDismiss) {
            Card(modifier = Modifier.padding(Space.x16)) {
                Column(
                    modifier = Modifier.padding(Space.x16),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(title, style = HomePilotType.headline)
                    Spacer(modifier = Modifier.height(Space.x8))
                    Text(content)
                    Spacer(modifier = Modifier.height(Space.x16))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        if (dismissText != null) {
                            Button(onClick = onDismiss) {
                                Text(dismissText)
                            }
                        }
                        Spacer(modifier = Modifier.width(Space.x8))
                        if (confirmText != null) {
                            Button(onClick = onConfirm) {
                                Text(confirmText)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview
@Composable
fun CustomDialogPreview() {
    CustomDialog(
        showDialog = true,
        onDismiss = {},
        title = "Title",
        dismissText = "Dismiss",
        confirmText = "Confirm",
        content = "Content",
        onConfirm = {},
    )
}
