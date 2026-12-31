package com.habital.app.domain.tasks

import com.habital.app.domain.model.BossSealStatus
import com.habital.app.domain.model.SubTaskItem
import com.habital.app.domain.model.TaskItem
import java.time.LocalDate
import kotlin.math.min

object TaskEngine {
    const val BASE_MINION_DAMAGE: Int = 5
    const val SUBTASK_BONUS_PER_ITEM: Int = 2
    const val MAX_SUBTASK_BONUS: Int = 10

    /**
     * A habit is sealed (0 dmg) when any incomplete linked task is due today or overdue.
     * Completing that linked task lifts the seal immediately going forward.
     */
    fun evaluateBossSeal(
        habitId: String,
        today: LocalDate,
        tasks: List<TaskItem>
    ): BossSealStatus {
        val blockingTask = tasks
            .filter { task ->
                task.linkedHabitId == habitId &&
                    !task.isCompleted &&
                    task.dueDate != null &&
                    !today.isBefore(task.dueDate)
            }
            .minWithOrNull(compareBy<TaskItem> { it.dueDate }.thenBy { it.createdAtDate }.thenBy { it.id })

        return if (blockingTask != null) {
            BossSealStatus(
                isSealed = true,
                blockingTaskId = blockingTask.id,
                blockingTaskTitle = blockingTask.title
            )
        } else {
            BossSealStatus(isSealed = false)
        }
    }

    /**
     * Standalone minion task bonus damage: 5 + min(5, completedSubTaskCount * 2).
     */
    fun minionDamage(completedSubTaskCount: Int): Int {
        val bonus = min(MAX_SUBTASK_BONUS, completedSubTaskCount.coerceAtLeast(0) * SUBTASK_BONUS_PER_ITEM)
        return BASE_MINION_DAMAGE + bonus
    }

    fun standaloneMinionDamage(task: TaskItem, subTasks: List<SubTaskItem>): Int {
        if (task.linkedHabitId != null) return 0
        val completedSubTasks = subTasks.count { it.taskId == task.id && it.isCompleted }
        return minionDamage(completedSubTasks)
    }
}
