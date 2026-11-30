package com.timewallet.mvp.domain.usecase

import com.timewallet.mvp.domain.i18n.AppLocale

/**
 * WALLY v1.0.8 (V106-N1, V107-F1/F2): kiến trúc "trạng thái giao dịch do ỨNG DỤNG phát ngôn".
 *
 * Quy tắc cốt lõi: AI chỉ hiểu và diễn giải; AI KHÔNG BAO GIỜ là nguồn của câu "đã lưu / chưa lưu / đang chờ". Trạng thái đó
 * chỉ lấy từ ứng dụng (số đề xuất đang chờ, kết quả commit). Mỗi lượt được xếp vào một loại; loại quyết định thẻ trả lời:
 *
 *  - RECORD   (có đề xuất, không truy vấn): không dựng thẻ lời đáp AI; thẻ đề xuất + thông báo do ứng dụng tạo là nội dung chính.
 *  - MIXED    (có đề xuất VÀ truy vấn): bỏ lời đáp AI; headline/số liệu do LedgerQueryEngine tính, kèm dòng nói rõ số liệu chỉ gồm
 *             bản ghi đã lưu và các đề xuất đang chờ chưa được tính, chưa được lưu. Giữ đủ mọi truy vấn hợp lệ.
 *  - QUERY    (chỉ truy vấn): lời đáp AI (đã qua ReplyGuard) chỉ là phần mở đầu; số liệu do engine tính.
 *  - TRANSACTION_CHAT (không đề xuất, không truy vấn, nhưng câu liên quan ghi nhận / hỏi đã lưu chưa / đang còn đề xuất chờ):
 *             thẻ do ỨNG DỤNG tạo, là nội dung chính; lời đáp AI bị bỏ hoàn toàn (không đứng cạnh, không bị "chú thích" bên dưới).
 *             Ngoại lệ duy nhất (v1.0.13, G2): CÂU HỎI LẠI của AI đã qua ReplyGuard ("Bạn muốn ghi 2 giờ hay 3 giờ?") là nội dung chính của thẻ,
 *             và dòng "Chưa có gì được lưu..." do ứng dụng đứng ngay dưới nó. Chỉ lấy các câu hỏi; câu khẳng định của AI vẫn không bao giờ hiện,
 *             và khi người dùng hỏi "đã lưu chưa" thì luôn do ứng dụng trả lời. Lời đáp bị ReplyGuard bỏ thì vẫn là thẻ chung của ứng dụng.
 *  - PLAIN_CHAT: hội thoại không liên quan giao dịch: giữ nguyên lời đáp tự nhiên của AI.
 */
object WallyTurnPolicy {

    enum class Kind { RECORD, MIXED, QUERY, TRANSACTION_CHAT, PLAIN_CHAT }

    private const val B = """(?<![\p{L}\p{N}])"""
    private const val E = """(?![\p{L}\p{N}])"""

    // "Ghi chưa?", "đã lưu chưa", "xong chưa", "lưu rồi à", "có ghi không"...
    private val statusQuestion = Rx.uni(
        """$B(?:đã\s+|được\s+|có\s+)?(?:ghi(?:\s*nhận)?|lưu|thêm|cập\s*nhật|xác\s*nhận|hoàn\s*tất|xong|vào\s+sổ)\s+(?:rồi\s+)?(?:chưa|không|à|hả|nhỉ|phải\s+không)$E|(?:have\s+you|did\s+you|is\s+(?:it|that)|was\s+(?:it|that))\s+(?:already\s+)?(?:log(?:ged)?|record(?:ed)?|sav(?:e|ed)|add(?:ed)?|updat(?:e|ed)|confirm(?:ed)?)|$B(?:already\s+)?(?:logged|recorded|saved|added|confirmed)\s*(?:yet|\?)$E""",
        RegexOption.IGNORE_CASE
    )

    // Động từ ghi nhận (loại "ghi chú").
    private val recordVerb = Rx.uni(
        """$B(?:ghi\s*nhận|ghi\s*lại|ghi(?!\s+chú)|lưu|thêm|nhập|log|record|save|add|track|enter)$E""",
        RegexOption.IGNORE_CASE
    )

    // Câu hỏi thông tin thuần ("bao nhiêu", "nên làm gì"): có số giờ nhưng không phải yêu cầu ghi.
    private val informationQuestion = Rx.uni(
        """bao\s+nhiêu|như\s+thế\s+nào|thế\s+nào|làm\s+sao|vì\s+sao|tại\s+sao|là\s+gì|ở\s+đâu|${B}nên\s+(?!ghi|lưu)|$B(?:how\s+much|how\s+many|how\s+long|why|what\s+is|what's|where|when|which|how\s+(?:do|to|did|was|is|about))$E|${B}should\s+i\s+(?!log|save|record|add)""",
        RegexOption.IGNORE_CASE
    )

    // Cách nói "hoàn tất" mềm trong lời đáp (dùng để bỏ lời đáp khi đang có đề xuất chờ).
    private val weakCompletion = Rx.uni(
        """$B(?:xong|hoàn\s*tất|ổn\s*thỏa|đâu\s+vào\s+đấy|done|finished|all\s+set|all\s+good|sorted)$E|${B}rồi\s+(?:nhé|nha|đó|nè)$E""",
        RegexOption.IGNORE_CASE
    )

    fun isStatusQuestion(userText: String): Boolean = statusQuestion.containsMatchIn(userText)

    /** Câu của người dùng liên quan tới việc ghi nhận (có thời lượng, có động từ ghi, hoặc hỏi đã lưu chưa), trừ câu hỏi thông tin thuần. */
    fun isTransactionRelated(userText: String): Boolean {
        if (statusQuestion.containsMatchIn(userText)) return true
        if (informationQuestion.containsMatchIn(userText)) return false
        return VietnameseChatParser.allDurationMinutes(userText).isNotEmpty() || recordVerb.containsMatchIn(userText)
    }

    fun hasCompletionSemantics(reply: String?): Boolean = !reply.isNullOrBlank() && weakCompletion.containsMatchIn(reply)

    fun classify(userText: String, proposalCount: Int, queryCount: Int, pendingDrafts: Int): Kind = when {
        proposalCount > 0 && queryCount > 0 -> Kind.MIXED
        proposalCount > 0 -> Kind.RECORD
        queryCount > 0 -> Kind.QUERY
        pendingDrafts > 0 || isTransactionRelated(userText) -> Kind.TRANSACTION_CHAT
        else -> Kind.PLAIN_CHAT
    }

    /** Dòng đứng ngay dưới headline của thẻ MIXED; không chứa số đề xuất nên không cũ đi sau khi xác nhận. */
    const val MIXED_LEAD_LINE =
        "Số liệu bên dưới tính từ các bản ghi đã lưu tại thời điểm hỏi; các đề xuất đang chờ xác nhận chưa được tính và chưa được lưu."

    fun mixedLeadLine(locale: AppLocale = AppLocale.VI): String = if (locale == AppLocale.EN) {
        "Numbers below use saved records at the time you asked; pending proposals are not included or saved yet."
    } else MIXED_LEAD_LINE

    const val STATUS_LABEL = "Trạng thái ghi nhận"

    fun statusLabel(locale: AppLocale = AppLocale.VI): String =
        if (locale == AppLocale.EN) "Recording status" else STATUS_LABEL

    /**
     * Thẻ trạng thái do ứng dụng tạo (TRANSACTION_CHAT). Là nội dung chính (headline), không phải chú thích.
     * Đánh dấu [ChatAnswer.isTransactionStatus] để ViewModel xóa thẻ khi danh sách đề xuất đổi (tránh số "đang chờ" bị cũ).
     */
    fun statusCard(
        question: String,
        pendingDrafts: Int,
        notes: List<String>,
        askBack: String? = null,
        locale: AppLocale = AppLocale.VI
    ): ChatAnswer {
        val en = locale == AppLocale.EN
        val statusQ = isStatusQuestion(question)
        val headline = if (pendingDrafts > 0) {
            if (en) {
                val noun = if (pendingDrafts == 1) "proposal is" else "proposals are"
                "Nothing saved yet. $pendingDrafts $noun waiting for your confirmation."
            } else {
                "Chưa có gì được lưu. Còn $pendingDrafts đề xuất đang chờ bạn xác nhận."
            }
        } else {
            if (en) {
                "Nothing saved yet: Wally couldn't create a recording proposal from this message."
            } else {
                "Chưa có gì được lưu: Wally chưa tạo được đề xuất ghi nhận nào từ câu này."
            }
        }
        val lines = buildList {
            if (pendingDrafts > 0) {
                add(
                    if (en) "Tap Confirm on a proposal card to save to the ledger, or Clear all."
                    else "Bấm Xác nhận ở thẻ đề xuất để lưu vào sổ cái, hoặc Bỏ hết."
                )
                if (!statusQ && isTransactionRelated(question)) {
                    add(
                        if (en) "That message didn't create any new proposals."
                        else "Câu vừa rồi chưa tạo thêm đề xuất mới."
                    )
                }
            } else if (statusQ) {
                add(
                    if (en) "No pending proposals right now. Records are saved only after you tap Confirm; check History for saved entries."
                    else "Hiện không có đề xuất nào đang chờ. Bản ghi chỉ được lưu sau khi bạn bấm Xác nhận; xem Nhật ký để biết các bản ghi đã lưu."
                )
            } else {
                add(
                    if (en) "Specify an activity and duration, e.g. \"Study 45m\", or use Manual Entry."
                    else "Hãy nêu rõ hoạt động và thời lượng, ví dụ \"Học 45p\", hoặc dùng Ghi thủ công."
                )
            }
        }
        if (askBack != null) {
            // Câu hỏi của AI là nội dung chính (nhãn mặc định "Cần hỏi lại"); trạng thái "chưa lưu" do ứng dụng nói ở dòng dưới.
            val below = if (pendingDrafts > 0) listOf(headline) + lines
            else listOf(
                if (en) "Nothing saved yet. Please re-enter the full request (activity and duration), or use Manual Entry."
                else "Chưa có gì được lưu. Hãy nhập lại cả câu cho rõ (hoạt động và thời lượng), hoặc dùng Ghi thủ công."
            )
            return ChatAnswer(
                question = question,
                headline = askBack,
                lines = below,
                notes = notes.distinct(),
                isClarification = true,
                isTransactionStatus = true,
                label = null
            )
        }
        return ChatAnswer(
            question = question,
            headline = headline,
            lines = lines,
            notes = notes.distinct(),
            isClarification = true,
            label = statusLabel(locale),
            isTransactionStatus = true
        )
    }

    /** Các câu hỏi của lời đáp AI (đã qua ReplyGuard) nối thành một; null nếu không có câu hỏi nào hoặc người dùng đang hỏi trạng thái lưu. */
    internal fun askBackOf(question: String, reply: String?): String? =
        if (reply.isNullOrBlank() || isStatusQuestion(question)) null
        else ReplyGuard.questionSentences(reply).joinToString(" ").takeIf { it.isNotBlank() }

    /**
     * Dựng thẻ trả lời của một lượt AI thành công (không lỗi). Dùng cho cả ViewModel (qua reducer) và test pipeline.
     * @param pendingDrafts số đề xuất đang chờ SAU khi đã gộp đề xuất mới của lượt này.
     */
    fun buildCard(
        question: String,
        outcome: ParseChatOutcome,
        answers: List<QueryAnswer>,
        pendingDrafts: Int,
        allowAdvisoryCard: Boolean = false,
        locale: AppLocale = AppLocale.VI
    ): ChatAnswer? {
        val en = locale == AppLocale.EN
        if (outcome.tagAssignmentProposals.isNotEmpty() && outcome.proposals.isEmpty() && outcome.queries.isEmpty()) {
            return ChatAnswer(
                question = question,
                headline = if (en) {
                    "Matched session(s) for tag update — review and tap ✓ Apply tag below."
                } else {
                    "Đã đối chiếu phiên cần cập nhật Tag — kiểm tra rồi bấm ✓ Duyệt gắn Tag bên dưới."
                },
                lines = outcome.tagAssignmentProposals.map { p ->
                    val target = p.newTagName?.let { "Tag $it" } ?: if (en) "Remove tag" else "Bỏ Tag"
                    "${p.recordTitle} (${p.recordDateLocal} ${p.recordTimeLabel}) → $target"
                },
                notes = outcome.warnings.distinct(),
                isClarification = false,
                label = if (en) "Pending tag review" else "Chờ duyệt gắn Tag"
            )
        }
        if (outcome.proposals.isEmpty() &&
            outcome.tagAssignmentProposals.isEmpty() &&
            outcome.queries.isEmpty() &&
            outcome.clarificationSuggestions.isNotEmpty() &&
            outcome.reply?.trim()?.endsWith("?") == true
        ) {
            return ChatAnswer(
                question = question,
                headline = outcome.reply.trim(),
                lines = listOfNotNull(
                    outcome.pendingClarification?.let { p ->
                        buildString {
                            append(if (en) "Preparing: " else "Đang chuẩn bị: ")
                            append(p.title)
                            append(" · ")
                            append(p.dateLocal)
                            if (!p.tagName.isNullOrBlank()) append(" · Tag: ${p.tagName}")
                        }
                    }
                ),
                notes = outcome.warnings.distinct(),
                isClarification = true,
                suggestions = outcome.clarificationSuggestions,
                label = if (outcome.pendingClarification != null) {
                    if (en) "Schedule clarification" else "Cần làm rõ lịch"
                } else {
                    if (en) "Choose session to tag" else "Chọn phiên cần gắn Tag"
                }
            )
        }
        val kind = classify(question, outcome.proposals.size, outcome.queries.size, pendingDrafts)
        return when (kind) {
            Kind.RECORD -> {
                if (allowAdvisoryCard && !outcome.reply.isNullOrBlank()) {
                    WallyAnswerBuilder.build(
                        question = question,
                        reply = outcome.reply,
                        answers = emptyList(),
                        notes = (outcome.warnings + if (en) {
                            "The proposals below are drafts waiting for your confirmation."
                        } else {
                            "Các đề xuất bên dưới chỉ là bản nháp chờ bạn bấm Xác nhận."
                        }).distinct(),
                        proposalCount = 0,
                        locale = locale
                    )
                } else null
            }
            Kind.MIXED -> WallyAnswerBuilder.build(
                question = question,
                reply = null,
                answers = answers,
                notes = outcome.warnings,
                proposalCount = 0,
                leadLines = listOf(mixedLeadLine(locale)),
                locale = locale
            )
            Kind.QUERY -> {
                val reply = outcome.reply?.takeUnless { pendingDrafts > 0 && hasCompletionSemantics(it) }
                WallyAnswerBuilder.build(question, reply, answers, outcome.warnings, proposalCount = 0, locale = locale)
            }
            Kind.TRANSACTION_CHAT -> statusCard(
                question = question,
                pendingDrafts = pendingDrafts,
                notes = outcome.warnings,
                askBack = askBackOf(question, outcome.reply),
                locale = locale
            )
            Kind.PLAIN_CHAT -> {
                val base = WallyAnswerBuilder.build(question, outcome.reply, answers, outcome.warnings, proposalCount = 0, locale = locale)
                val pending = outcome.pendingClarification
                val isAskClarify = base != null &&
                    outcome.proposals.isEmpty() &&
                    outcome.queries.isEmpty() &&
                    (pending != null || outcome.clarificationSuggestions.isNotEmpty()) &&
                    outcome.reply?.trim()?.endsWith("?") == true
                if (isAskClarify) {
                    val contextLine = pending?.let { p ->
                        buildString {
                            append(if (en) "Preparing: " else "Đang chuẩn bị: ")
                            append(p.title)
                            append(" · ")
                            append(p.dateLocal)
                            if (!p.tagName.isNullOrBlank()) append(" · Tag: ${p.tagName}")
                        }
                    }
                    base.copy(
                        isClarification = true,
                        label = if (en) "Schedule clarification" else "Cần làm rõ lịch",
                        lines = listOfNotNull(contextLine) + base.lines,
                        suggestions = outcome.clarificationSuggestions.ifEmpty { base.suggestions }
                    )
                } else {
                    base
                }
            }
        }
    }
}
