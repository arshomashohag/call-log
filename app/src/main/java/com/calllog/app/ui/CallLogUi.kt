package com.calllog.app.ui

import android.Manifest.permission.READ_CALL_LOG
import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.READ_PHONE_NUMBERS
import android.Manifest.permission.READ_PHONE_STATE
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calllog.app.AppViewModel
import com.calllog.app.BuildConfig
import com.calllog.app.Screen

@Composable
fun CallLogUi(vm: AppViewModel) = CallLogTheme {
    Surface(Modifier.fillMaxSize(), color = Palette.Background) {
        Box(Modifier.safeDrawingPadding()) {
            when {
                !vm.hasPassword -> CreatePasswordScreen(vm::createPassword)
                !vm.unlocked -> UnlockScreen(vm::unlock)
                !vm.canReadCalls -> PermissionScreen(vm::checkAccess)
                else -> UnlockedScreens(vm)
            }
        }
    }
}

@Composable
private fun UnlockedScreens(vm: AppViewModel) {
    val listState = rememberLazyListState() // Kept here so the list stays put behind the other screens.
    val back = {
        val parent = when (vm.screen) {
            Screen.ChangePassword, Screen.Export -> Screen.Settings
            else -> Screen.Home
        }
        vm.open(parent)
    }
    BackHandler(enabled = vm.screen != Screen.Home, onBack = back)
    when (val screen = vm.screen) {
        Screen.Home -> HomeScreen(
            calls = vm.calls,
            endReached = vm.endReached,
            filter = vm.filter,
            sort = vm.sort,
            filteredCount = vm.filteredCount,
            onFilter = vm::changeFilter,
            onSort = vm::changeSort,
            listState = listState,
            onLoadMore = vm::loadMore,
            onOpen = { vm.open(Screen.Details(it)) },
            onSettings = { vm.open(Screen.Settings) },
        )
        is Screen.Details -> DetailsScreen(screen.call, back)
        Screen.Settings -> SettingsScreen(
            onStatistics = { vm.open(Screen.Statistics) },
            onChangePassword = { vm.open(Screen.ChangePassword) },
            onExport = { vm.open(Screen.Export) },
            onBack = back,
        )
        Screen.ChangePassword -> ChangePasswordScreen(vm::changePassword, back)
        Screen.Export -> ExportScreen(vm::writeCsv, back)
        Screen.Statistics -> StatisticsScreen(vm::statistics, back)
    }
}

@Composable
private fun PermissionScreen(onAnswer: () -> Unit) {
    val activity = LocalActivity.current
    var blocked by remember { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(RequestMultiplePermissions()) { answers ->
        // Android stops asking after repeated refusals; from then on only its settings page helps.
        blocked = answers[READ_CALL_LOG] == false && activity?.shouldShowRequestPermissionRationale(READ_CALL_LOG) == false
        onAnswer()
    }
    FormPage(
        actions = {
            if (blocked) {
                Small("Call history access is off. Turn it on in Android settings, under Permissions.")
                PrimaryButton("Open settings") {
                    activity?.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null)),
                    )
                }
            } else {
                Small("Your call log stays on this phone. The app has no internet access.")
                PrimaryButton("Allow access") {
                    request.launch(arrayOf(READ_CALL_LOG, READ_CONTACTS, READ_PHONE_STATE, READ_PHONE_NUMBERS))
                }
            }
        },
    ) {
        Spacer(Modifier.height(16.dp))
        Badge(Icons.Phone, Palette.AccentTint, Palette.Accent, 56.dp)
        Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Title("Allow access to your calls")
            Body("Android will ask you to approve each of these.")
        }
        Column {
            Reason(Icons.Phone, "Call history", "To record who called, when, and for how long.")
            Reason(Icons.Person, "Contacts", "To show a name when the number is saved.")
            Reason(Icons.Sim, "Phone", "To show which of your numbers was used.")
        }
    }
}

@Composable
private fun Reason(icon: ImageVector, title: String, text: String) {
    HorizontalDivider(color = Palette.Line)
    Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(icon, null, tint = Palette.Accent)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium)
            Small(text)
        }
    }
}

@Composable
private fun SettingsScreen(
    onStatistics: () -> Unit,
    onChangePassword: () -> Unit,
    onExport: () -> Unit,
    onBack: () -> Unit,
) = Column(Modifier.fillMaxSize()) {
    TopBar("Settings", onBack)
    SectionLabel("Call log", Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp))
    NavRow(Icons.Chart, "Statistics", onStatistics)
    NavRow(Icons.Download, "Export to CSV", onExport)
    HorizontalDivider(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp), color = Palette.Line)
    SectionLabel("Security", Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp))
    NavRow(Icons.Lock, "Change password", onChangePassword)
    HorizontalDivider(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp), color = Palette.Line)
    SectionLabel("About", Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp))
    About(Icons.Device, "Stored on this phone only", "The app has no internet access.")
    About(Icons.Info, "Version", BuildConfig.VERSION_NAME)
}

@Composable
private fun NavRow(icon: ImageVector, label: String, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 64.dp).padding(horizontal = 20.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(icon, null, tint = Palette.Muted)
    Text(label, Modifier.weight(1f), fontSize = 16.sp)
    Icon(Icons.Forward, null, tint = Palette.Muted)
}

@Composable
private fun About(icon: ImageVector, title: String, text: String) = Row(
    Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(icon, null, tint = Palette.Muted)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, fontSize = 16.sp, lineHeight = 24.sp)
        Small(text)
    }
}
