package com.timewallet.mvp.domain.observation

import java.util.Locale

/**
 * Bộ phân loại ứng dụng cho tầng Quan sát (tách biệt dữ liệu `Confirmed` và `Inferred`).
 *
 * Bất biến cốt lõi:
 * - Quy tắc `USER_CONFIRMED` (do người dùng hiệu chỉnh) LUÔN thắng mọi suy luận hệ thống và KHÔNG BAO GIỜ bị ghi đè.
 * - Quy tắc hệ thống luôn mang nhãn `SYSTEM_INFERRED` để người dùng biết và sửa 1 chạm khi cần.
 */
object AppCategoryClassifier {

    // Android ApplicationInfo.CATEGORY_* constants (API 26+) để dùng thuần JVM không cần android.content.pm
    const val ANDROID_CATEGORY_UNDEFINED = -1
    const val ANDROID_CATEGORY_GAME = 0
    const val ANDROID_CATEGORY_AUDIO = 1
    const val ANDROID_CATEGORY_VIDEO = 2
    const val ANDROID_CATEGORY_IMAGE = 3
    const val ANDROID_CATEGORY_SOCIAL = 4
    const val ANDROID_CATEGORY_NEWS = 5
    const val ANDROID_CATEGORY_MAPS = 6
    const val ANDROID_CATEGORY_PRODUCTIVITY = 7

    private val exactPackageHints: Map<String, ObservedGroup> = mapOf(
        // Work & Productivity
        "com.google.android.gm" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.microsoft.office.outlook" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.microsoft.teams" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.slack" to ObservedGroup.WORK_PRODUCTIVITY,
        "notion.id" to ObservedGroup.WORK_PRODUCTIVITY,
        "md.obsidian" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.google.android.apps.docs" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.google.android.apps.docs.editors.docs" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.google.android.apps.docs.editors.sheets" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.google.android.apps.docs.editors.slides" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.google.android.calendar" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.github.android" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.termux" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.atlassian.android.jira.core" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.trello" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.todoist" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.timewallet.mvp" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.openai.chatgpt" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.anthropic.claude" to ObservedGroup.WORK_PRODUCTIVITY,
        "com.google.android.apps.bard" to ObservedGroup.WORK_PRODUCTIVITY,

        // Learning & Reading
        "com.duolingo" to ObservedGroup.LEARNING_READING,
        "com.ichi2.anki" to ObservedGroup.LEARNING_READING,
        "com.amazon.kindle" to ObservedGroup.LEARNING_READING,
        "com.google.android.apps.books" to ObservedGroup.LEARNING_READING,
        "org.coursera.android" to ObservedGroup.LEARNING_READING,
        "com.udemy.android" to ObservedGroup.LEARNING_READING,
        "com.medium.reader" to ObservedGroup.LEARNING_READING,
        "org.wikipedia" to ObservedGroup.LEARNING_READING,
        "com.ted.android" to ObservedGroup.LEARNING_READING,
        "com.quizlet.quizletandroid" to ObservedGroup.LEARNING_READING,
        "com.google.android.apps.magazines" to ObservedGroup.LEARNING_READING,

        // Communication
        "com.zing.zalo" to ObservedGroup.COMMUNICATION,
        "com.facebook.orca" to ObservedGroup.COMMUNICATION,
        "com.whatsapp" to ObservedGroup.COMMUNICATION,
        "org.telegram.messenger" to ObservedGroup.COMMUNICATION,
        "org.telegram.messenger.web" to ObservedGroup.COMMUNICATION,
        "com.viber.voip" to ObservedGroup.COMMUNICATION,
        "com.discord" to ObservedGroup.COMMUNICATION,
        "com.google.android.apps.messaging" to ObservedGroup.COMMUNICATION,
        "com.samsung.android.messaging" to ObservedGroup.COMMUNICATION,
        "com.google.android.dialer" to ObservedGroup.COMMUNICATION,
        "com.samsung.android.dialer" to ObservedGroup.COMMUNICATION,
        "us.zoom.videomeetings" to ObservedGroup.COMMUNICATION,
        "com.google.android.apps.meetings" to ObservedGroup.COMMUNICATION,

        // Entertainment & Video
        "com.google.android.youtube" to ObservedGroup.ENTERTAINMENT_VIDEO,
        "com.netflix.mediaclient" to ObservedGroup.ENTERTAINMENT_VIDEO,
        "com.spotify.music" to ObservedGroup.ENTERTAINMENT_VIDEO,
        "com.google.android.apps.youtube.music" to ObservedGroup.ENTERTAINMENT_VIDEO,
        "tv.twitch.android.app" to ObservedGroup.ENTERTAINMENT_VIDEO,
        "com.zing.mp3" to ObservedGroup.ENTERTAINMENT_VIDEO,
        "com.fptplay.activity" to ObservedGroup.ENTERTAINMENT_VIDEO,

        // Social Media
        "com.facebook.katana" to ObservedGroup.SOCIAL,
        "com.facebook.lite" to ObservedGroup.SOCIAL,
        "com.instagram.android" to ObservedGroup.SOCIAL,
        "com.instagram.barcelona" to ObservedGroup.SOCIAL,
        "com.zhiliaoapp.musically" to ObservedGroup.SOCIAL,
        "com.ss.android.ugc.trill" to ObservedGroup.SOCIAL,
        "com.twitter.android" to ObservedGroup.SOCIAL,
        "com.reddit.frontpage" to ObservedGroup.SOCIAL,
        "com.pinterest" to ObservedGroup.SOCIAL,
        "com.linkedin.android" to ObservedGroup.SOCIAL,

        // Utility & Tools
        "com.android.settings" to ObservedGroup.UTILITY,
        "com.google.android.apps.maps" to ObservedGroup.UTILITY,
        "com.grabtaxi.passenger" to ObservedGroup.UTILITY,
        "com.shopee.vn" to ObservedGroup.UTILITY,
        "com.android.chrome" to ObservedGroup.UTILITY,
        "org.mozilla.firefox" to ObservedGroup.UTILITY,
        "com.microsoft.emmx" to ObservedGroup.UTILITY,
        "com.brave.browser" to ObservedGroup.UTILITY,
        "com.google.android.apps.photos" to ObservedGroup.UTILITY,
        "com.android.vending" to ObservedGroup.UTILITY
    )

    /**
     * Trả về quy tắc phân loại hiện hành cho một ứng dụng.
     * Nếu đã có quy tắc `USER_CONFIRMED`, giữ nguyên nhóm và nguồn `USER_CONFIRMED` (chỉ làm mới `appLabel` nếu thiếu).
     */
    fun resolve(
        packageName: String,
        appLabel: String,
        androidCategory: Int = ANDROID_CATEGORY_UNDEFINED,
        existingRule: AppCategoryRule? = null,
        nowMs: Long = 0L
    ): AppCategoryRule {
        val cleanPkg = packageName.trim()
        val cleanLabel = appLabel.trim().ifEmpty { existingRule?.appLabel?.ifBlank { null } ?: UsageEventsReconstructor.fallbackAppLabel(cleanPkg) }

        if (existingRule != null && existingRule.source == ClassificationSource.USER_CONFIRMED) {
            return existingRule.copy(
                appLabel = cleanLabel,
                androidCategory = if (androidCategory != ANDROID_CATEGORY_UNDEFINED) androidCategory else existingRule.androidCategory
            )
        }

        val inferredGroup = inferGroup(cleanPkg, cleanLabel, androidCategory)
        return AppCategoryRule(
            packageName = cleanPkg,
            appLabel = cleanLabel,
            group = inferredGroup,
            source = ClassificationSource.SYSTEM_INFERRED,
            androidCategory = androidCategory,
            updatedAtMs = nowMs
        )
    }

    /**
     * Người dùng hiệu chỉnh nhóm của một ứng dụng -> lưu vĩnh viễn dưới dạng `USER_CONFIRMED`.
     */
    fun applyUserOverride(
        packageName: String,
        appLabel: String,
        newGroup: ObservedGroup,
        androidCategory: Int = ANDROID_CATEGORY_UNDEFINED,
        nowMs: Long
    ): AppCategoryRule = AppCategoryRule(
        packageName = packageName.trim(),
        appLabel = appLabel.trim().ifEmpty { UsageEventsReconstructor.fallbackAppLabel(packageName) },
        group = newGroup,
        source = ClassificationSource.USER_CONFIRMED,
        androidCategory = androidCategory,
        updatedAtMs = nowMs
    )

    internal fun inferGroup(
        packageName: String,
        appLabel: String,
        androidCategory: Int
    ): ObservedGroup {
        val pkgLower = packageName.lowercase(Locale.US)
        exactPackageHints[pkgLower]?.let { return it }

        // Suy luận theo từ khóa package phổ biến trước khi fallback sang Android category
        when {
            pkgLower.contains("zalo") || pkgLower.contains("messenger") || pkgLower.contains("telegram") ||
                pkgLower.contains("whatsapp") || pkgLower.contains("chat") || pkgLower.contains("dialer") ->
                return ObservedGroup.COMMUNICATION
            pkgLower.contains("tiktok") || pkgLower.contains("facebook") || pkgLower.contains("instagram") ||
                pkgLower.contains("reddit") || pkgLower.contains("twitter") ->
                return ObservedGroup.SOCIAL
            pkgLower.contains("youtube") || pkgLower.contains("netflix") || pkgLower.contains("spotify") ||
                pkgLower.contains("game") || pkgLower.contains("video") || pkgLower.contains("music") ->
                return ObservedGroup.ENTERTAINMENT_VIDEO
            pkgLower.contains("kindle") || pkgLower.contains("ebook") || pkgLower.contains("anki") ||
                pkgLower.contains("duolingo") || pkgLower.contains("study") || pkgLower.contains("learn") ->
                return ObservedGroup.LEARNING_READING
            pkgLower.contains("docs") || pkgLower.contains("office") || pkgLower.contains("calendar") ||
                pkgLower.contains("mail") || pkgLower.contains("notion") || pkgLower.contains("slack") ||
                pkgLower.contains("teams") || pkgLower.contains("github") ->
                return ObservedGroup.WORK_PRODUCTIVITY
            pkgLower.contains("bank") || pkgLower.contains("vcb") || pkgLower.contains("momo") ||
                pkgLower.contains("zalopay") || pkgLower.contains("maps") || pkgLower.contains("camera") ||
                pkgLower.contains("gallery") || pkgLower.contains("files") || pkgLower.contains("clock") ||
                pkgLower.contains("calculator") || pkgLower.contains("browser") ->
                return ObservedGroup.UTILITY
        }

        return when (androidCategory) {
            ANDROID_CATEGORY_PRODUCTIVITY -> ObservedGroup.WORK_PRODUCTIVITY
            ANDROID_CATEGORY_NEWS -> ObservedGroup.LEARNING_READING
            ANDROID_CATEGORY_SOCIAL -> ObservedGroup.SOCIAL
            ANDROID_CATEGORY_GAME, ANDROID_CATEGORY_VIDEO, ANDROID_CATEGORY_AUDIO -> ObservedGroup.ENTERTAINMENT_VIDEO
            ANDROID_CATEGORY_MAPS, ANDROID_CATEGORY_IMAGE -> ObservedGroup.UTILITY
            else -> {
                val labelLower = appLabel.lowercase(Locale.US)
                when {
                    labelLower.contains("mail") || labelLower.contains("note") || labelLower.contains("docs") ->
                        ObservedGroup.WORK_PRODUCTIVITY
                    labelLower.contains("book") || labelLower.contains("read") ->
                        ObservedGroup.LEARNING_READING
                    else -> ObservedGroup.OTHER
                }
            }
        }
    }
}
