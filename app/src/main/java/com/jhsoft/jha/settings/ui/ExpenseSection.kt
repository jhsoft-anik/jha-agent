package com.jhsoft.jha.settings.ui

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.jhsoft.jha.R
import com.jhsoft.jha.i18n.tr
import com.jhsoft.jha.task.ExpenseTracker
import com.jhsoft.jha.ui.components.ButtonKind
import com.jhsoft.jha.ui.components.GroupCard
import com.jhsoft.jha.ui.components.GroupLabel
import com.jhsoft.jha.ui.components.MikaButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 「任务运行」里的本月支出:点一次起一趟只读任务去翻本月交易短信,结果在新对话里(带通知)。
 * 排程要写文件+挂闹钟,放后台线程;起好了提示一声,不强迫跳页。
 */
@Composable
internal fun ExpenseSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }

    GroupLabel(tr(R.string.expense_title))
    GroupCard(note = tr(R.string.expense_sub)) {
        MikaButton(
            tr(R.string.expense_button),
            {
                if (busy) return@MikaButton
                busy = true
                scope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) { ExpenseTracker.start(context) }
                        Toast.makeText(context, R.string.expense_started, Toast.LENGTH_LONG).show()
                    }.onFailure {
                        Toast.makeText(context, R.string.expense_failed, Toast.LENGTH_LONG).show()
                    }
                    busy = false
                }
            },
            Modifier.testTag("expense-start"),
            kind = ButtonKind.Secondary,
            enabled = !busy,
        )
    }
}
