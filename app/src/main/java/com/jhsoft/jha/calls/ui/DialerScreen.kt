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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
    return runCatching {
        context.contentResolver.query(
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
        }.orEmpty()
    }.getOrDefault(emptyList())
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
    return runCatching {
        context.contentResolver.query(CallLog.Calls.CONTENT_URI, projection, null, null, sort)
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
            }.orEmpty()
    }.getOrDefault(emptyList())
}

private fun recentCallWhen(dateMs: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(dateMs))

/**
 * JHA's own dialer screen (phase 1): keypad + contacts + recent calls.
 * Calls still go out through the system dialer (ACTION_DIAL) for now;
 * becoming the default Phone app is a later, separately tested step.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialerScreen(onBack: () -> Unit) {
    val c = MikaTheme.colors
    val context = LocalContext.current
    var number by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var permTick by remember { mutableIntStateOf(0) }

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
        hasContacts, query, permTick,
    ) {
        value = if (hasContacts) {
            withContext(Dispatchers.IO) { loadDialContacts(context, query) }
        } else {
            emptyList()
        }
    }
    val recents by produceState(initialValue = emptyList<RecentCall>(), hasCallLog, permTick) {
        value = if (hasCallLog) {
            withContext(Dispatchers.IO) { loadRecentCalls(context) }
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

    KeyboardDismissArea(Modifier.fillMaxSize()) {
        PageScaffold("Phone", onBack) {
            Column(
                Modifier.padding(horizontal = 2.dp, vertical = 6.dp),
            ) {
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

                Spacer(Modifier.height(14.dp))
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
                                    ),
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
                            .clickable(enabled = number.isNotBlank()) { dial() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            MikaIcons.Handset,
                            contentDescription = "Call",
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

                Spacer(Modifier.height(18.dp))
                Text("Contacts", style = MikaType.Title, color = c.ink, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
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
                                modifier = Modifier.weight(1f),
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
                    if (contacts.isEmpty()) {
                        Text("No contacts match.", style = MikaType.Caption, color = c.ink3)
                    } else {
                        contacts.take(20).forEach { contact ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { number = contact.number.replace(" ", "") }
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

                Spacer(Modifier.height(16.dp))
                Text("Recent", style = MikaType.Title, color = c.ink, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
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
                } else if (recents.isEmpty()) {
                    Text("No recent calls.", style = MikaType.Caption, color = c.ink3)
                } else {
                    recents.forEach { call ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { number = call.number.replace(" ", "") }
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
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
