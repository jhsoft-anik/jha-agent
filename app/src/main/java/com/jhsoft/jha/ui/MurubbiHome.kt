package com.jhsoft.jha.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jhsoft.jha.R
import com.jhsoft.jha.ui.theme.MikaIcons
import com.jhsoft.jha.ui.theme.MikaShapes
import com.jhsoft.jha.ui.theme.MikaTheme
import com.jhsoft.jha.ui.theme.MikaType

/**
 * 大按钮模式首页(给长辈):特大按钮——和 Junior 说话、聊天、WhatsApp、打电话。
 * 设置只留右上角小齿轮,免得误触。盖在聊天页上面,点「聊天」就让开,聊天里有小「主页」钮回来。
 */
@Composable
internal fun MurubbiHome(
    onVoice: () -> Unit,
    onChat: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val c = MikaTheme.colors

    fun openWhatsApp() {
        val launch = context.packageManager.getLaunchIntentForPackage("com.whatsapp")
            ?: context.packageManager.getLaunchIntentForPackage("com.whatsapp.w4b")
        if (launch != null) {
            context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else {
            Toast.makeText(context, R.string.murubbi_no_whatsapp, Toast.LENGTH_LONG).show()
        }
    }

    fun openDialer() {
        context.startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    Box(modifier.fillMaxSize().background(c.bg)) {
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).testTag("murubbi-settings"),
        ) {
            Icon(MikaIcons.Gear, contentDescription = stringResource(R.string.settings_title), tint = c.ink3)
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 30.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.murubbi_hello),
                style = MikaType.LargeTitle,
                color = c.ink,
                modifier = Modifier.padding(top = 18.dp),
            )
            Text(stringResource(R.string.murubbi_ask), style = MikaType.Body, color = c.ink2)
            MurubbiButton(
                stringResource(R.string.murubbi_voice), Color(0xFF2EA043), Color.White,
                Modifier.testTag("murubbi-voice"), onVoice,
            )
            MurubbiButton(
                stringResource(R.string.murubbi_chat), c.fill, c.ink,
                Modifier.testTag("murubbi-chat"), onChat,
            )
            MurubbiButton(
                stringResource(R.string.murubbi_whatsapp), Color(0xFF128C7E), Color.White,
                Modifier.testTag("murubbi-whatsapp"), ::openWhatsApp,
            )
            MurubbiButton(
                stringResource(R.string.murubbi_call), c.fill, c.ink,
                Modifier.testTag("murubbi-call"), ::openDialer,
            )
        }
    }
}

/** 聊天页右下角的小「主页」钮:从大按钮模式的聊天里回来。 */
@Composable
internal fun MurubbiBackChip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MikaTheme.colors
    Box(
        modifier.clip(MikaShapes.Chip).background(c.surface).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.murubbi_home), style = MikaType.BodyStrong.copy(color = c.ink))
    }
}

@Composable
private fun MurubbiButton(title: String, background: Color, foreground: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().height(88.dp).clip(MikaShapes.Tile).background(background).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, style = MikaType.LargeTitle, color = foreground)
    }
}
