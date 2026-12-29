package com.calllog.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.calllog.app.AppViewModel.ChangeResult
import com.calllog.app.data.PasswordStore
import kotlinx.coroutines.launch

private const val NOT_SAVED = "The password couldn’t be saved. Free up some storage and try again."

// Typed passwords use remember, not rememberSaveable, so they are never written to disk.

/** Content at the top and actions at the bottom, scrolling when the keyboard leaves too little room. */
@Composable
fun FormPage(actions: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
    verticalArrangement = Arrangement.SpaceBetween,
) {
    Column(Modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), content = actions)
}

@Composable
fun CreatePasswordScreen(onCreate: suspend (String) -> Boolean) {
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var tried by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val problems = newPasswordProblems(password, repeat)

    fun submit() {
        tried = true
        if (busy || problems.any { it != null }) return
        busy = true
        scope.launch {
            failed = !onCreate(password)
            busy = false
        }
    }

    FormPage(
        actions = {
            Small("Keep it somewhere safe. A forgotten password can’t be reset, because it’s stored only on this phone.")
            PrimaryButton("Continue", enabled = !busy, onClick = ::submit)
        },
    ) {
        Spacer(Modifier.height(16.dp))
        Badge(Icons.Lock, Palette.AccentTint, Palette.Accent, 56.dp)
        Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Title("Create a password")
            Body("You’ll enter it each time you open Call log.")
        }
        PasswordField("Password", password, { password = it }, visible, problems[0].takeIf { tried })
        PasswordField(
            "Repeat password", repeat, { repeat = it }, visible,
            if (failed) NOT_SAVED else problems[1].takeIf { tried }, ::submit,
        )
        ShowPassword(visible) { visible = it }
    }
}

@Composable
fun UnlockScreen(onUnlock: suspend (String) -> Boolean) {
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun submit() {
        if (busy) return
        if (password.isEmpty()) {
            error = "Enter your password."
            return
        }
        busy = true
        scope.launch {
            if (!onUnlock(password)) {
                password = ""
                error = "Wrong password. Try again."
            }
            busy = false
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(top = 96.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Badge(Icons.Lock, Palette.AccentTint, Palette.Accent, 56.dp)
            Title("Call log is locked", Modifier.padding(top = 8.dp))
            Body("Enter your password to open it.")
        }
        PasswordField("Password", password, { password = it; error = null }, visible, error, ::submit)
        ShowPassword(visible) { visible = it }
        PrimaryButton("Unlock", enabled = !busy, onClick = ::submit)
    }
}

@Composable
fun ChangePasswordScreen(onChange: suspend (String, String) -> ChangeResult, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var tried by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ChangeResult?>(null) }
    val problems = newPasswordProblems(password, repeat)

    fun submit() {
        tried = true
        result = null
        if (busy || current.isEmpty() || problems.any { it != null }) return
        busy = true
        scope.launch {
            result = onChange(current, password)
            if (result == ChangeResult.CHANGED) {
                current = ""
                password = ""
                repeat = ""
                tried = false
            }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("Change password", onBack)
        FormPage(
            actions = {
                if (result == ChangeResult.CHANGED) {
                    Text(
                        "Password changed",
                        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                        color = Palette.Accent,
                        textAlign = TextAlign.Center,
                    )
                }
                PrimaryButton("Change password", enabled = !busy, onClick = ::submit)
            },
        ) {
            PasswordField(
                "Current password", current, { current = it; result = null }, visible,
                when {
                    result == ChangeResult.WRONG_PASSWORD -> "Wrong password. Try again."
                    tried && current.isEmpty() -> "Enter your current password."
                    else -> null
                },
            )
            PasswordField("New password", password, { password = it }, visible, problems[0].takeIf { tried })
            PasswordField(
                "Repeat new password", repeat, { repeat = it }, visible,
                if (result == ChangeResult.NOT_SAVED) NOT_SAVED else problems[1].takeIf { tried }, ::submit,
            )
            ShowPassword(visible) { visible = it }
        }
    }
}

/** What is wrong with a new password and with its repeat, or null where nothing is. */
fun newPasswordProblems(password: String, repeat: String): List<String?> {
    val short = password.length < PasswordStore.MIN_LENGTH
    return listOf(
        "Use at least ${PasswordStore.MIN_LENGTH} characters.".takeIf { short },
        "The passwords don’t match.".takeIf { !short && password != repeat },
    )
}
