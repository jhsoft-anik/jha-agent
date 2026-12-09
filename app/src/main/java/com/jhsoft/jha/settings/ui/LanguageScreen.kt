package com.jhsoft.jha.settings.ui

import com.jhsoft.jha.R
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.jhsoft.jha.settings.FeatureFlags
import com.jhsoft.jha.settings.ThemeAccent
import com.jhsoft.jha.settings.VoiceSettings
import com.jhsoft.jha.settings.ThemeMode
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import com.jhsoft.jha.ui.theme.accentTone
import com.jhsoft.jha.ui.theme.SkinImage
import com.jhsoft.jha.ui.theme.LogoImage
import com.jhsoft.jha.ui.components.MikaLogo
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import com.jhsoft.jha.i18n.AppLanguage
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material3.Icon
import com.jhsoft.jha.ui.theme.MikaShapes
import com.jhsoft.jha.ui.components.GroupCard
import com.jhsoft.jha.ui.components.GroupLabel
import com.jhsoft.jha.ui.components.MikaSwitch
import com.jhsoft.jha.ui.components.ListRow
import com.jhsoft.jha.ui.components.PageScaffold
import com.jhsoft.jha.ui.components.RadioRow
import com.jhsoft.jha.ui.components.focusHighlightTarget
import com.jhsoft.jha.ui.theme.MikaIcons
import com.jhsoft.jha.ui.theme.MikaTheme
import com.jhsoft.jha.ui.theme.MikaType

/** 设置 › 语言:跟随系统、简体中文、繁體中文、English;选了马上换,界面跟着重建。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LanguageScreen(language: AppLanguage, onLanguage: (AppLanguage) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val flags = remember { FeatureFlags.get(context) }
    // 跟着设置走:任务里改了外观,这页也对得上
    val themeMode by remember(flags) { flags.themeModeChanges() }.collectAsState(flags.themeMode())
    val themeAccent by remember(flags) { flags.themeAccentChanges() }.collectAsState(flags.themeAccent())
    val skin by remember(flags) { flags.skinChanges() }.collectAsState(flags.skin())
    val scope = rememberCoroutineScope()
    val pickSkin = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            if (!SkinImage.import(context, uri)) Toast.makeText(context, R.string.skin_failed, Toast.LENGTH_SHORT).show()
        }
    }
    val logoVersion by remember(flags) { flags.logoVersionChanges() }.collectAsState(flags.logoVersion())
    val pickLogo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            if (!LogoImage.import(context, uri)) Toast.makeText(context, R.string.skin_failed, Toast.LENGTH_SHORT).show()
        }
    }
    val focusManager = LocalFocusManager.current
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    PageScaffold(stringResource(R.string.appearance_title), onBack, modifier = Modifier.imePadding()) {
        // 语言和外观放在同一页:都是「界面长什么样」
        GroupLabel(stringResource(R.string.appearance_group))
        GroupCard {
            Column(Modifier.fillMaxWidth().focusHighlightTarget(SettingsFocusKey.APPEARANCE)) {
                ThemeMode.entries.forEachIndexed { idx, m ->
                    RadioRow(
                        appearanceLabel(m), selected = m == themeMode, first = idx == 0,
                        note = if (m == ThemeMode.System) stringResource(R.string.appearance_system_detail) else null,
                        onClick = {
                            // 界面跟着设置当场换颜色,不重建,页面和滚动位置都不丢
                            if (m != themeMode) flags.setThemeMode(m)
                        },
                    )
                }
            }
        }
        GroupLabel(stringResource(R.string.accent_group))
        GroupCard {
            Column(Modifier.fillMaxWidth().focusHighlightTarget(SettingsFocusKey.ACCENT_COLOR)) {
                val dark = MikaTheme.colors.isDark
                // 背景图片的颜色在当强调色时,这里选的暂时不用,行变灰
                val followingImage = skin.accentHue != null
                ThemeAccent.entries.forEachIndexed { idx, a ->
                    RadioRow(
                        accentLabel(a), selected = a == themeAccent, first = idx == 0, enabled = !followingImage,
                        subtitle = if (a == ThemeAccent.Blue) stringResource(R.string.accent_default) else null,
                        onClick = { if (a != themeAccent) flags.setThemeAccent(a) },
                    ) {
                        // 色块按此刻的深浅色画,和选上以后看到的一样
                        Box(Modifier.size(18.dp).background(accentTone(a, dark).first, CircleShape))
                    }
                }
            }
        }
        GroupLabel(stringResource(R.string.skin_group))
        GroupCard {
            Column(Modifier.fillMaxWidth().focusHighlightTarget(SettingsFocusKey.BACKGROUND_SKIN)) {
                ListRow(
                    null, stringResource(if (skin.active) R.string.skin_change else R.string.skin_pick), first = true,
                    onClick = { pickSkin.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                )
                if (skin.active) SkinControls(skin, flags::setSkin, onClear = { SkinImage.clear(context) })
            }
        }
        GroupLabel(stringResource(R.string.logo_group))
        GroupCard {
            Column(Modifier.fillMaxWidth().focusHighlightTarget(SettingsFocusKey.CUSTOM_LOGO)) {
                // 悬浮胶囊和 App 内的 logo 换成用户的图;关于页和桌面图标不变
                ListRow(
                    null, stringResource(if (logoVersion != 0L) R.string.skin_change else R.string.skin_pick), first = true,
                    note = stringResource(R.string.logo_about),
                    onClick = { pickLogo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                ) { MikaLogo(28.dp) }
                if (logoVersion != 0L) ListRow(null, stringResource(R.string.logo_reset), onClick = { LogoImage.clear(context) })
            }
        }
        GroupLabel(stringResource(R.string.language_title))
        var langQuery by remember { mutableStateOf("") }
        var langSearchFocused by remember { mutableStateOf(false) }
        val c = MikaTheme.colors
        val filteredLanguages = remember(langQuery) { filterLanguages(langQuery) }

        LaunchedEffect(langSearchFocused, langQuery) {
            if (langSearchFocused || langQuery.isNotEmpty()) {
                bringIntoViewRequester.bringIntoView()
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .height(36.dp)
                .clip(MikaShapes.Pill)
                .background(c.fill)
                .then(if (langSearchFocused) Modifier.border(1.dp, c.accent, MikaShapes.Pill) else Modifier)
                .padding(horizontal = 10.dp)
                .bringIntoViewRequester(bringIntoViewRequester),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(MikaIcons.Search, null, Modifier.size(16.dp), tint = c.ink3)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (langQuery.isEmpty()) {
                    Text(stringResource(R.string.language_search_hint), style = MikaType.Caption, color = c.ink3, maxLines = 1)
                }
                BasicTextField(
                    value = langQuery,
                    onValueChange = { langQuery = it },
                    modifier = Modifier.fillMaxWidth().onFocusChanged { langSearchFocused = it.isFocused },
                    singleLine = true,
                    textStyle = MikaType.Caption.copy(color = c.ink),
                    cursorBrush = SolidColor(c.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                )
            }
            if (langQuery.isNotEmpty()) {
                Box(
                    Modifier.size(22.dp).clip(CircleShape).clickable {
                        langQuery = ""
                        focusManager.clearFocus()
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(MikaIcons.Close, null, Modifier.size(12.dp), tint = c.ink3)
                }
            }
        }
        GroupCard(Modifier.animateContentSize()) {
            Column(Modifier.fillMaxWidth().focusHighlightTarget(SettingsFocusKey.APP_LANGUAGE)) {
                if (filteredLanguages.isEmpty()) {
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(R.string.file_library_empty),
                            style = MikaType.Caption,
                            color = c.ink3,
                        )
                    }
                } else {
                    filteredLanguages.forEachIndexed { i, l ->
                        RadioRow(
                            languageLabel(l), selected = l == language, onClick = {
                                if (l != language) onLanguage(l)
                                focusManager.clearFocus()
                            },
                            first = i == 0,
                        )
                    }
                }
            }
        }
        // 聊天语言:Junior 在对话里用哪种语言回复;「跟 App 一样」就是不单独选,跟着界面语言走。
        GroupLabel(stringResource(R.string.chat_language))
        GroupCard(note = stringResource(R.string.chat_language_sub)) {
            val voiceSettings = remember { VoiceSettings.get(context) }
            val chatVoice by voiceSettings.state.collectAsState()
            RadioRow(
                stringResource(R.string.call_mode_language_follow), selected = chatVoice.chatLanguage == null,
                onClick = { voiceSettings.setChatLanguage(null) }, first = true,
                modifier = Modifier.testTag("chat-language-follow"),
            )
            AppLanguage.entries.filter { it != AppLanguage.System }.forEach { l ->
                RadioRow(
                    languageLabel(l), selected = chatVoice.chatLanguage == l.tag,
                    onClick = { voiceSettings.setChatLanguage(l.tag) },
                    modifier = Modifier.testTag("chat-language-${l.name.lowercase()}"),
                )
            }
        }
        // 大按钮模式:打开 App 先看到特大按钮(语音/聊天/WhatsApp/电话),给长辈用。
        val murubbi by remember(flags) { flags.murubbiModeChanges() }.collectAsState(flags.murubbiMode())
        GroupLabel(stringResource(R.string.murubbi_title))
        GroupCard(note = stringResource(R.string.murubbi_sub)) {
            ListRow(
                null, stringResource(R.string.murubbi_title), first = true,
                onClick = { flags.setMurubbiMode(!murubbi) },
            ) {
                MikaSwitch(murubbi, { flags.setMurubbiMode(it) }, Modifier.testTag("murubbi-switch"))
            }
        }
    }
}

/** 语言的名字:每种语言总用它自己的写法(日本語、Español…),「跟随系统」按当前语言写。 */
@Composable
fun languageLabel(l: AppLanguage): String = stringResource(
    when (l) {
        AppLanguage.System -> R.string.language_system
        AppLanguage.SimplifiedChinese -> R.string.language_simplified_chinese
        AppLanguage.TraditionalChinese -> R.string.language_traditional_chinese
        AppLanguage.Arabic -> R.string.language_arabic
        AppLanguage.Persian -> R.string.language_persian
        AppLanguage.English -> R.string.language_english
        AppLanguage.Bengali -> R.string.language_bengali
        AppLanguage.Japanese -> R.string.language_japanese
        AppLanguage.Korean -> R.string.language_korean
        AppLanguage.Spanish -> R.string.language_spanish
        AppLanguage.Portuguese -> R.string.language_portuguese
        AppLanguage.Russian -> R.string.language_russian
        AppLanguage.Indonesian -> R.string.language_indonesian
        AppLanguage.Turkish -> R.string.language_turkish
        AppLanguage.Vietnamese -> R.string.language_vietnamese
    },
)

// ---------- 隐私与数据 ----------
