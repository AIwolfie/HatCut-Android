package online.aiwolfie.hatcut

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import online.aiwolfie.hatcut.ui.home.PrivacyScreen

private suspend fun google(context: Context) : com.google.firebase.auth.AuthCredential {
    val option = GetSignInWithGoogleOption.Builder(context.getString(R.string.default_web_client_id)).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    val result = CredentialManager.create(context).getCredential(context, request)
    val account = GoogleIdTokenCredential.createFrom(result.credential.data)
    return GoogleAuthProvider.getCredential(account.idToken, null)
}

internal suspend fun leaveAccount(context: Context, delete: Boolean) {
    val auth = FirebaseAuth.getInstance()
    val user = auth.currentUser ?: return
    if (delete) {
        user.reauthenticate(google(context)).await()
        TemplateStore.removeOwned(user.uid)
        user.delete().await()
    } else auth.signOut()
    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
    }
}

@Composable
internal fun AccountGate(content: @Composable () -> Unit) {
    val auth = remember { FirebaseAuth.getInstance() }
    var uid by remember { mutableStateOf(auth.currentUser?.uid) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { uid = it.currentUser?.uid }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }
    if (uid != null) {
        key(uid) {
            val hub = remember { CloudHub() }
            CompositionLocalProvider(LocalHub provides hub) { WithAds(content) }
        }
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var policy by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize()) {
        if (policy) PrivacyScreen { policy = false }
        else Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(104.dp))
            Text("HatCut", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Text("Sign in to edit and share templates. Your project files stay on this device.",
                textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            Button(enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), onClick = {
                busy = true
                error = false
                scope.launch {
                    try {
                        auth.signInWithCredential(google(context)).await()
                    } catch (_: GetCredentialCancellationException) {
                        // The chooser was dismissed.
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { error = true }
                    finally { busy = false }
                }
            }) { Text(if (busy) "Signing in…" else "Sign in with Google") }
            if (error) Text("Sign-in failed. Check your connection and Google account, then try again.",
                color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 12.dp))
            Spacer(Modifier.height(20.dp))
            Text("Firebase Authentication receives your Google account details. Projects are shared by users of this device. Only templates you choose to publish go online.",
                style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            TextButton(onClick = { policy = true }) { Text("Privacy policy and account deletion") }
        }
    }
}
