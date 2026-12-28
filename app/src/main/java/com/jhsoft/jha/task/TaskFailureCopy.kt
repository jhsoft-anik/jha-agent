package com.jhsoft.jha.task

import com.jhsoft.jha.R
import com.jhsoft.jha.core.agent.FailureCode
import com.jhsoft.jha.core.agent.TaskState
import com.jhsoft.jha.i18n.tr

/** Translate structured failures before publishing or saving the result. */
internal fun localizeTaskFailure(state: TaskState): TaskState {
    if (state !is TaskState.Failed) return state
    val reason = when (state.code) {
        FailureCode.ModelRateLimited -> tr(R.string.task_model_rate_limited)
        null -> return state
    }
    return state.copy(reason = reason)
}
