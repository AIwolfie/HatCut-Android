package online.aiwolfie.hatcut

import androidx.compose.runtime.Composable

// No Firebase app or client SDK for the local debug package.
@Composable internal fun AccountGate(content: @Composable () -> Unit) = content()
@Composable internal fun CloudPanel(hub: CloudHub, open: (String) -> Unit) = Unit
