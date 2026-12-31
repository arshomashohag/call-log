package com.calllog.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calllog.app.AppViewModel.ChangeResult
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch

@Composable
fun ExportScreen(onWrite: suspend (Uri, Long, Long) -> Int, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    var start by remember { mutableStateOf(today) }
    var end by remember { mutableStateOf(today) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val valid = !start.isAfter(end)
    val zone = ZoneId.systemDefault()

    val saver = rememberLauncherForActivityResult(CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        message = null
        scope.launch {
            message = try {
                val startMillis = start.atStartOfDay(zone).toInstant().toEpochMilli()
                val endMillis = end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                val count = onWrite(uri, startMillis, endMillis)
                "Saved $count ${if (count == 1) "call" else "calls"} to the file."
            } catch (e: Exception) {
                "Couldn’t save the file. ${e.message ?: ""}".trim()
            }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("Export to CSV", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Body("Save your logged calls between two dates as a CSV file you can open in a spreadsheet.")
            DatePickerField("Start date", start) { start = it; message = null }
            DatePickerField("End date", end) { end = it; message = null }
            if (!valid) {
                Text("The start date is after the end date.", color = Palette.Missed, fontSize = 14.sp, lineHeight = 20.sp)
            }
            PrimaryButton("Export CSV", enabled = valid && !busy) {
                saver.launch("call-log-${start}_${end}.csv")
            }
            if (message != null) {
                Text(
                    message!!,
                    Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                    color = Palette.Accent,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                )
            }
        }
    }
}
