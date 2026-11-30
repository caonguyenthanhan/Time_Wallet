package com.timewallet.mvp

import com.timewallet.mvp.data.local.AiPreferences
import com.timewallet.mvp.data.local.AiProviderPreset
import com.timewallet.mvp.domain.model.GoalKind
import com.timewallet.mvp.domain.model.GoalPeriod
import com.timewallet.mvp.domain.model.GoalTargetType
import com.timewallet.mvp.domain.model.Habit
import com.timewallet.mvp.domain.model.HabitFrequency
import com.timewallet.mvp.domain.model.LedgerRecord
import com.timewallet.mvp.domain.model.TaskItem
import com.timewallet.mvp.domain.model.TaskPriority
import com.timewallet.mvp.domain.model.TaskStatus
import com.timewallet.mvp.domain.model.TimeCategory
import com.timewallet.mvp.domain.model.TimeLayer
import com.timewallet.mvp.domain.usecase.CoachActionKind
import com.timewallet.mvp.domain.usecase.CoachDigestBuilder
import com.timewallet.mvp.domain.usecase.CoachGuard
import com.timewallet.mvp.domain.usecase.DailySchedulePlannerEngine
import com.timewallet.mvp.domain.usecase.DayPlanItemSource
import com.timewallet.mvp.domain.usecase.GoalRules
import com.timewallet.mvp.domain.usecase.TagRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class V230AiCoachAndDayPlannerTest {

    private val zone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")

    private fun epoch(date: String, hour: Int, min: Int): Long {
        val d = LocalDate.parse(date)
        return ZonedDateTime.of(d.year, d.monthValue, d.dayOfMonth, hour, min, 0, 0, zone).toInstant().toEpochMilli()
    }

    private fun timedRecord(
        id: String,
        title: String,
        category: TimeCategory,
        date: String,
        startH: Int,
        startM: Int,
        endH: Int,
        endM: Int,
        layer: TimeLayer = TimeLayer.MEASURED,
        tagId: String? = null
    ): LedgerRecord {
        val s = epoch(date, startH, startM)
        val e = epoch(date, endH, endM)
        return LedgerRecord(
            id = id,
            source = "test",
            layer = layer,
            createdAt = s,
            userConfirmedAt = s,
            category = category,
            title = title,
            date = date,
            durationSeconds = (e - s) / 1000L,
            startedAt = s,
            endedAt = e,
            timezone = zone.id,
            status = if (layer == TimeLayer.PLANNED) "PLANNED" else "CONFIRMED",
            idempotencyKey = "idem_$id",
            tagId = tagId
        )
    }

    @Test
    fun `phase1 coach untagged ignores REST and categories without active tags`() {
        val date = "2026-11-29"
        val nowMs = epoch(date, 16, 0)
        val workTag = TagRules.newTag("Review code", TagRules.nameKey("Review code"), TimeCategory.WORK, 1L, "tag_work_code")
        val records = listOf(
            timedRecord("r1", "Ngủ", TimeCategory.REST, date, 0, 0, 7, 0),          // 420p - không có tag ở REST -> bỏ qua
            timedRecord("r2", "Xem YouTube", TimeCategory.FUN, date, 13, 0, 15, 0), // 120p - không có tag ở FUN -> bỏ qua
            timedRecord("r3", "Dạy học", TimeCategory.WORK, date, 9, 0, 10, 0)      // 60p - WORK có tag -> tính 60p
        )

        val digest = CoachDigestBuilder.build(
            records = records,
            tags = listOf(workTag),
            goals = emptyList(),
            days = 7,
            nowEpochMs = nowMs,
            zone = zone
        )

        assertTrue("Expected untagged total 60p only for tagged WORK category", digest.text.contains("Công việc: 60 phút (tổng 60 phút)"))
        assertFalse("Must not count REST untagged", digest.text.contains("Nghỉ ngơi: "))
        assertFalse("Must not count FUN untagged", digest.text.contains("Giải trí: "))
    }

    @Test
    fun `phase1 coach guard blocks TAG without active tag and maps schedule review`() {
        val date = "2026-11-29"
        val nowMs = epoch(date, 16, 0)
        val workTag = TagRules.newTag("Code", TagRules.nameKey("Code"), TimeCategory.WORK, 1L, "tag_work")
        val tags = listOf(workTag)
        val digest = CoachDigestBuilder.build(
            records = listOf(
                timedRecord("r1", "Lập trình", TimeCategory.WORK, date, 9, 0, 10, 0),
                timedRecord("r2", "Dạy học", TimeCategory.WORK, date, 14, 0, 15, 0, layer = TimeLayer.PLANNED)
            ),
            tags = tags,
            goals = emptyList(),
            days = 1,
            nowEpochMs = nowMs,
            zone = zone
        )

        val rawItems = listOf(
            mapOf("title" to "Rà lại kế hoạch dự kiến hôm nay: dạy học", "kind" to "PLAN", "target" to "Công việc"),
            mapOf("title" to "Gắn Tag cho Giải trí", "kind" to "TAG", "target" to "Giải trí"),
            mapOf("title" to "Gắn Tag cho Công việc", "kind" to "TAG", "target" to "Công việc")
        )

        val kept = CoachGuard.validActionItems(rawItems, digest, tags)
        assertEquals(2, kept.size)
        assertEquals(CoachActionKind.REVIEW_SCHEDULE, kept[0].kind)
        assertEquals(CoachActionKind.TAG, kept[1].kind)
    }

    @Test
    fun `phase1 provider preset detects non-Foza providers accurately`() {
        assertEquals(AiProviderPreset.FOZA, AiProviderPreset.detectFromBaseUrl(AiPreferences.DEFAULT_AI_BASE_URL))
        assertEquals(AiProviderPreset.OPENAI, AiProviderPreset.detectFromBaseUrl("https://api.openai.com/v1"))
        assertEquals(AiProviderPreset.GEMINI, AiProviderPreset.detectFromBaseUrl("https://generativelanguage.googleapis.com/v1beta/openai"))
    }

    @Test
    fun `phase2 schedule calendar panel stays docked at bottom without top flip`() {
        val file = File("src/main/java/com/timewallet/mvp/ui/screens/ScheduleCalendarView.kt")
            .takeIf { it.exists() }
            ?: File("app/src/main/java/com/timewallet/mvp/ui/screens/ScheduleCalendarView.kt")
        val content = file.readText()
        assertFalse("dockToolbarAtTop flip must be removed", content.contains("dockToolbarAtTop"))
        assertTrue("BottomCenter fixed toolbar must remain", content.contains("Alignment.BottomCenter"))
        assertTrue("Header date row must stabilize min height", content.contains(".heightIn(min = 32.dp)"))
    }

    @Test
    fun `phase3 recommendedTargetDate defaults to tomorrow after 19h or low remaining gap`() {
        val date = "2026-11-29"
        val morningNow = epoch(date, 9, 0)
        val eveningNow = epoch(date, 19, 15)

        assertEquals(
            LocalDate.parse(date),
            DailySchedulePlannerEngine.recommendedTargetDate(morningNow, emptyList(), zone = zone)
        )
        assertEquals(
            LocalDate.parse(date).plusDays(1),
            DailySchedulePlannerEngine.recommendedTargetDate(eveningNow, emptyList(), zone = zone)
        )
    }

    @Test
    fun `phase3 full-day planner packs tasks habits and goals without overlapping blocks or meals`() {
        val date = "2026-11-29"
        val nowMs = epoch(date, 7, 30)
        val existingRecords = listOf(
            // Họp sáng 09:00–10:30
            timedRecord("busy_1", "Họp nhóm", TimeCategory.WORK, date, 9, 0, 10, 30, layer = TimeLayer.PLANNED),
            // Đã xếp sẵn 30p tập thể dục dự kiến -> trừ khỏi bù mục tiêu
            timedRecord("planned_goal", "Chạy bộ", TimeCategory.HEALTH, date, 17, 0, 17, 30, layer = TimeLayer.PLANNED)
        )
        val tasks = listOf(
            TaskItem(
                id = "t1",
                title = "Hoàn thiện báo cáo Q4",
                category = TimeCategory.WORK,
                priority = TaskPriority.P1,
                estimatedMinutes = 60,
                dueDateLocal = date,
                status = TaskStatus.TODO
            )
        )
        val habits = listOf(
            Habit(
                id = "h1",
                title = "Đọc sách chuyên môn",
                category = TimeCategory.LEARN,
                frequency = HabitFrequency.DAILY,
                minSessionMinutes = 30
            )
        )
        val goals = listOf(
            GoalRules.create(
                targetType = GoalTargetType.CATEGORY,
                targetKey = TimeCategory.HEALTH.key,
                kind = GoalKind.MIN,
                period = GoalPeriod.DAY,
                targetSeconds = 60L * 60L,
                today = LocalDate.parse(date),
                nowEpochMs = nowMs,
                id = "g1",
                groupId = "grp1"
            )
        )

        val proposal = DailySchedulePlannerEngine.generateDayPlan(
            targetDate = LocalDate.parse(date),
            records = existingRecords,
            tasks = tasks,
            habits = habits,
            goals = goals,
            nowEpochMs = nowMs,
            zone = zone
        )

        assertEquals(3, proposal.items.size)
        val taskItem = proposal.items.first { it.source == DayPlanItemSource.TASK }
        val habitItem = proposal.items.first { it.source == DayPlanItemSource.HABIT }
        val goalItem = proposal.items.first { it.source == DayPlanItemSource.GOAL_DEFICIT }

        assertEquals(60, taskItem.durationMinutes)
        assertEquals(30, habitItem.durationMinutes)
        // Mục tiêu HEALTH 60p đã có 30p PLANNED -> chỉ bù 30p!
        assertEquals(30, goalItem.durationMinutes)

        // Không có khối nào chồng lấn 09:00–10:30, 12:00–13:00 (trưa), 17:00–17:30, hoặc 18:00–19:00 (tối)
        proposal.items.forEach { item ->
            assertFalse("Must not overlap morning meeting", item.startMinute < 10 * 60 + 30 && item.endMinute > 9 * 60)
            assertFalse("Must not overlap lunch 12:00-13:00", item.startMinute < 13 * 60 && item.endMinute > 12 * 60)
            assertFalse("Must not overlap dinner 18:00-19:00", item.startMinute < 19 * 60 && item.endMinute > 18 * 60)
            assertFalse("Must not overlap 17:00-17:30 planned", item.startMinute < 17 * 60 + 30 && item.endMinute > 17 * 60)
        }
    }
}
