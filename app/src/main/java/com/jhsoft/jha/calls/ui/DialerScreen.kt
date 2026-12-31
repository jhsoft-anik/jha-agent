package com.jhsoft.jha.calls.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.jhsoft.jha.ui.components.KeyboardDismissArea
import com.jhsoft.jha.ui.components.PageScaffold
import com.jhsoft.jha.ui.theme.MikaIcons
import com.jhsoft.jha.ui.theme.MikaShapes
import com.jhsoft.jha.ui.theme.MikaTheme
import com.jhsoft.jha.ui.theme.MikaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Dialer URI string for [number] (spaces stripped, '#' percent-encoded). Pure, for unit tests. */
internal fun dialNumberString(number: String): String =
    "tel:" + number.trim().replace(" ", "").replace("#", "%23")

internal fun dialUri(number: String): Uri = Uri.parse(dialNumberString(number))

/** What a keypad key inserts; long-pressing 0 inserts '+'. */
internal fun dialKeyValue(key: String, longPress: Boolean): String =
    if (longPress && key == "0") "+" else key

data class DialContact(val name: String, val number: String)

data class RecentCall(
    val name: String,
    val number: String,
    val kind: String,
    val dateMs: Long,
    val durationSec: Long,
)

/** Throws on failure so the UI can show a retry row instead of a misleading empty list. */
private fun loadDialContacts(context: Context, query: String): List<DialContact> {
    val q = query.trim()
    val projection = arrayOf(
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER,
    )
    val selection = if (q.isEmpty()) null else
        "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
    val args = if (q.isEmpty()) null else arrayOf("%$q%")
    val sort = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
    return context.contentResolver.query(
        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        projection, selection, args, sort,
    )?.use { cursor ->
        val nameIdx = cursor.getColumnIndexOrThrow(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        )
        val numberIdx = cursor.getColumnIndexOrThrow(
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        val seen = mutableSetOf<String>()
        val out = mutableListOf<DialContact>()
        while (cursor.moveToNext() && out.size < 30) {
            val name = cursor.getString(nameIdx).orEmpty()
            val number = cursor.getString(numberIdx).orEmpty()
            if (name.isNotBlank() && number.isNotBlank() && seen.add(name + "|" + number)) {
                out += DialContact(name, number)
            }
        }
        out
    } ?: throw IllegalStateException("contacts query returned null")
}

private fun loadRecentCalls(context: Context): List<RecentCall> {
    val projection = arrayOf(
        CallLog.Calls.NUMBER,
        CallLog.Calls.CACHED_NAME,
        CallLog.Calls.TYPE,
        CallLog.Calls.DATE,
        CallLog.Calls.DURATION,
    )
    val sort = "${CallLog.Calls.DATE} DESC"
    return context.contentResolver.query(CallLog.Calls.CONTENT_URI, projection, null, null, sort)
        ?.use { cursor ->
            val numberIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
            val nameIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
            val typeIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE)
            val dateIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DATE)
            val durationIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION)
            val out = mutableListOf<RecentCall>()
            while (cursor.moveToNext() && out.size < 15) {
                val kind = when (cursor.getInt(typeIdx)) {
                    CallLog.Calls.INCOMING_TYPE -> "Incoming"
                    CallLog.Calls.OUTGOING_TYPE -> "Outgoing"
                    CallLog.Calls.MISSED_TYPE -> "Missed"
                    CallLog.Calls.REJECTED_TYPE -> "Rejected"
                    else -> "Other"
                }
                out += RecentCall(
                    name = cursor.getString(nameIdx).orEmpty(),
                    number = cursor.getString(numberIdx).orEmpty(),
                    kind = kind,
                    dateMs = cursor.getLong(dateIdx),
                    durationSec = cursor.getLong(durationIdx),
                )
            }
            out
        } ?: throw IllegalStateException("call log query returned null")
}

private fun recentCallWhen(dateMs: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(dateMs))

/**
 * JHA's own dialer screen (phase 1): tabbed Keypad / Contacts / Recent.
 * Calls still go out through the system dialer (ACTION_DIAL) for now;
 * becoming the default Phone app is a later, separately tested step.
 * Load failures show a retry row instead of pretending the list is empty.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialerScreen(onBack: () -> Unit) {
    val c = MikaTheme.colors
    val context = LocalContext.current
    var number by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableIntStateOf(0) }
    var permTick by remember { mutableIntStateOf(0) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var contactsFailed by remember { mutableStateOf(false) }
    var recentsFailed by remember { mutableStateOf(false) }

    val contactsPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { permTick++ }
    val callLogPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { permTick++ }

    val hasContacts = remember(permTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
    }
    val hasCallLog = remember(permTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) ==
            PackageManager.PERMISSION_GRANTED
    }

    val contacts by produceState(
        initialValue = emptyList<DialContact>(),
        hasContacts, query, permTick, refreshTick,
    ) {
        contactsFailed = false
        value = if (hasContacts) {
            try {
                withContext(Dispatchers.IO) { loadDialContacts(context, query) }
            } catch (e: Exception) {
                contactsFailed = true
                emptyList()
            }
        } else {
            emptyList()
        }
    }
    val recents by produceState(
        initialValue = emptyList<RecentCall>(),
        hasCallLog, permTick, refreshTick,
    ) {
        recentsFailed = false
        value = if (hasCallLog) {
            try {
                withContext(Dispatchers.IO) { loadRecentCalls(context) }
            } catch (e: Exception) {
                recentsFailed = true
                emptyList()
            }
        } else {
            emptyList()
        }
    }

    fun dial() {
        val target = number.trim()
        if (target.isEmpty()) return
        runCatching {
            context.startActivity(Intent(Intent.ACTION_DIAL, dialUri(target)))
        }
    }

    fun fillNumber(value: String) {
        number = value.replace(" ", "")
        tab = 0
    }

    val keys = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("*", "0", "#"),
    )
    val letters = mapOf(
        "2" to "ABC", "3" to "DEF", "4" to "GHI", "5" to "JKL",
        "6" to "MNO", "7" to "PQRS", "8" to "TUV", "9" to "WXYZ",
    )
    val tabLabels = listOf("Keypad", "Contacts", "Recent")

    KeyboardDismissArea(Modifier.fillMaxSize()) {
        PageScaffold("Phone", onBack) {
            Column(Modifier.padding(horizontal = 2.dp, vertical = 6.dp)) {
                // Number being dialled, always visible above the tabs.
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = c.glass,
                    border = BorderStroke(1.dp, c.glassEdge),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            number.ifEmpty { " " },
                            style = MikaType.Body.copy(fontSize = 24.sp, fontWeight = FontWeight.SemiBold),
                            color = if (number.isEmpty()) c.ink3 else c.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (number.isNotEmpty()) {
                            IconButton(
                                onClick = { number = number.dropLast(1) },
                                modifier = Modifier.size(42.dp),
                            ) {
                                Icon(MikaIcons.Close, contentDescription = "Delete digit", tint = c.ink2)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tabLabels.forEachIndexed { index, label ->
                        val selected = tab == index
                        Text(
                            label,
                            color = if (selected) Color.White else c.ink2,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(MikaShapes.Pill)
                                .background(if (selected) c.accent else c.glass)
                                .border(1.dp, if (selected) Color.Transparent else c.glassEdge, MikaShapes.Pill)
                                .clickable { tab = index }
                                .semantics { contentDescription = "$label tab" }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                when (tab) {
                    0 -> {
                        keys.forEach { rowKeys ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                rowKeys.forEach { key ->
                                    Column(
                                        Modifier
                                            .size(68.dp)
                                            .clip(CircleShape)
                                            .combinedClickable(
                                                onClick = { number += dialKeyValue(key, false) },
                                                onLongClick = {
                                                    if (key == "0") number += dialKeyValue(key, true)
                                                },
                                            )
                                            .semantics { contentDescription = "Key $key" },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(key, fontSize = 24.sp, fontWeight = FontWeight.Medium, color = c.ink)
                                        val sub = letters[key]
                                        if (sub != null) {
                                            Text(sub, fontSize = 8.sp, color = c.ink3, letterSpacing = 1.5.sp)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Spacer(Modifier.size(68.dp))
                            Box(
                                Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(if (number.isBlank()) c.greySoft else Color(0xFF2EA043))
                                    .clickable(enabled = number.isNotBlank()) { dial() }
                                    .semantics { contentDescription = "Call" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    MikaIcons.Handset,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Box(
                                Modifier.size(68.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (number.isNotEmpty()) {
                                    IconButton(onClick = { number = "" }, modifier = Modifier.size(48.dp)) {
                                        Icon(MikaIcons.Close, contentDescription = "Clear number", tint = c.ink3)
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (!hasContacts) {
                            Text(
                                "Allow contacts to call from here",
                                color = c.accent,
                                style = MikaType.Caption.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier
                                    .clip(MikaShapes.Pill)
                                    .clickable { contactsPermission.launch(Manifest.permission.READ_CONTACTS) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = c.glass,
                                border = BorderStroke(1.dp, c.glassEdge),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(MikaIcons.Search, contentDescription = null, tint = c.ink3, modifier = Modifier.size(16.dp))
                                    TextField(
                                        value = query,
                                        onValueChange = { query = it },
                                        modifier = Modifier
                                            .weight(1f)
                                            .semantics { contentDescription = "Search contacts" },
                                        placeholder = { Text("Search contacts...", color = c.ink3) },
                                        singleLine = true,
                                        textStyle = MikaType.Body.copy(color = c.ink, fontSize = 14.sp),
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = Color.Transparent,
                                            unfocusedContainerColor = Color.Transparent,
                                            disabledContainerColor = Color.Transparent,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent,
                                            disabledIndicatorColor = Color.Transparent,
                                            cursorColor = c.accent,
                                        ),
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            when {
                                contactsFailed -> LoadErrorRow("Couldn't load contacts") { refreshTick++ }
                                contacts.isEmpty() ->
                                    Text("No contacts match.", style = MikaType.Caption, color = c.ink3)
                                else -> contacts.take(30).forEach { contact ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { fillNumber(contact.number) }
                                            .semantics { contentDescription = "Call ${contact.name}" }
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(c.accentSoft),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                contact.name.firstOrNull()?.uppercase() ?: "?",
                                                color = c.accent,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(contact.name, style = MikaType.Body, color = c.ink, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(contact.number, style = MikaType.Caption, color = c.ink3, fontSize = 12.sp, maxLines = 1)
                                        }
                                        Icon(MikaIcons.Handset, contentDescription = null, tint = c.accent, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        if (!hasCallLog) {
                            Text(
                                "Allow call history to show recent calls",
                                color = c.accent,
                                style = MikaType.Caption.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier
                                    .clip(MikaShapes.Pill)
                                    .clickable { callLogPermission.launch(Manifest.permission.READ_CALL_LOG) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                            )
                        } else {
                            when {
                                recentsFailed -> LoadErrorRow("Couldn't load recent calls") { refreshTick++ }
                                recents.isEmpty() ->
                                    Text("No recent calls.", style = MikaType.Caption, color = c.ink3)
                                else -> recents.forEach { call ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { fillNumber(call.number) }
                                            .semantics { contentDescription = "Call ${call.name.ifBlank { call.number }}" }
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(c.fill),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                MikaIcons.Handset,
                                                contentDescription = null,
                                                tint = if (call.kind == "Missed") Color(0xFFE5483D) else c.ink2,
                                                modifier = Modifier.size(17.dp),
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                call.name.ifBlank { call.number },
                                                style = MikaType.Body,
                                                color = c.ink,
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                "${call.kind} · ${recentCallWhen(call.dateMs)}",
                                                style = MikaType.Caption,
                                                color = if (call.kind == "Missed") Color(0xFFE5483D) else c.ink3,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                            )
                                        }
                                        if (call.durationSec > 0) {
                                            Text(
                                                "${call.durationSec / 60}:${(call.durationSec % 60).toString().padStart(2, '0')}",
                                                style = MikaType.Caption,
                                                color = c.ink3,
                                                fontSize = 12.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun LoadErrorRow(message: String, onRetry: () -> Unit) {
    val c = MikaTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = c.badSoft,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(message, style = MikaType.Body, color = c.bad, modifier = Modifier.weight(1f))
            Text(
                "Retry",
                color = c.accent,
                style = MikaType.Caption.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier
                    .clip(MikaShapes.Pill)
                    .clickable(onClick = onRetry)
                    .semantics { contentDescription = "Retry loading" }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            )
        }
    }
}
