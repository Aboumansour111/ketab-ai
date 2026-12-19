package ir.ketab.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppTests {
    @Test fun persianDigits() {
        assertEquals("۰", 0.fa())
        assertEquals("۱۲۳۴۵", 12345.fa())
        assertEquals("ص ۱۲", "ص 12".faDigits())
    }

    @Test fun quotaLabelHiddenWhenNoQuota() = assertNull(quotaLabel(null))

    @Test fun quotaLabelShowsRemaining() = assertEquals("سهمیهٔ امروز: ۱۸ پرسش باقی مانده", quotaLabel(18))

    @Test fun quotaLabelWhenFinished() {
        assertTrue(quotaLabel(0)!!.contains("تمام"))
        assertTrue(quotaLabel(-3)!!.contains("تمام"))
    }

    @Test fun chatRoundTrip() {
        val list = listOf(
            Msg(true, "سلام؟", ts = 1L, book = "b1"),
            Msg(false, "پاسخ **پررنگ**", listOf(Source("b1", "کتاب", 12)), cached = true, ts = 2L),
            Msg(false, "خطا", error = true, ts = 3L),
        )
        assertEquals(list, ChatCodec.decode(ChatCodec.encode(list)))
    }

    @Test fun chatKeepsOnlyLatest() {
        val list = (1..ChatCodec.MAX + 50).map { Msg(it % 2 == 0, "پیام $it", ts = it.toLong()) }
        val back = ChatCodec.decode(ChatCodec.encode(list))
        assertEquals(ChatCodec.MAX, back.size)
        assertEquals("پیام ${ChatCodec.MAX + 50}", back.last().text)
    }

    @Test fun chatDecodeTolerant() {
        assertEquals(emptyList<Msg>(), ChatCodec.decode(null))
        assertEquals(emptyList<Msg>(), ChatCodec.decode(""))
        assertEquals(emptyList<Msg>(), ChatCodec.decode("{خراب"))
        // فایل قدیمی بدون فیلدهای ts و book هم باید خوانده شود
        assertEquals(listOf(Msg(true, "قدیمی")), ChatCodec.decode("""[{"user":true,"text":"قدیمی"}]"""))
    }

    @Test fun markdownBoldAndBullets() {
        val a = md("# عنوان\n- مورد **مهم**")
        assertEquals("عنوان\n•  مورد مهم", a.text)
        assertTrue(a.spanStyles.isNotEmpty())
    }

    @Test fun coverTitleDoesNotCutWords() {
        assertEquals("یوم الحسین", coverTitle("یوم الحسین، جلد اول"))
        assertEquals("احکام نورانی اسلام…", coverTitle("احکام نورانی اسلام (شرایع)، جلد ۱"))
    }

    @Test fun markdownCollapsesExtraBlankLines() = assertEquals("الف\n\nب", md("الف\n\n\n\nب\n").text)

    @Test fun shareTextHasQuestionAnswerAndSources() {
        val t = shareText("زکات؟", "**خلاصه:** نُه چیز", listOf(Source("b1", "شرایع", 142)))
        assertTrue(t.contains("زکات؟"))
        assertTrue(t.contains("خلاصه: نُه چیز"))
        assertTrue(!t.contains("**"))
        assertTrue(t.contains("شرایع، ص ۱۴۲"))
    }

    @Test fun historyRoundTripAndTrimKeepsFavorites() {
        val list = (1..QaCodec.MAX + 10).map { QaEntry(it.toLong(), "پ$it", "ج$it", fav = it <= 3) }
        val back = QaCodec.decode(QaCodec.encode(list))
        assertEquals(QaCodec.MAX, back.size)
        assertEquals(3, back.count { it.fav })
        assertEquals("پ${QaCodec.MAX + 10}", back.last().question)
        assertEquals(emptyList<QaEntry>(), QaCodec.decode("خراب"))
    }

    @Test fun filterHistoryByFavAndText() {
        val list = listOf(QaEntry(1, "تیمم چیست", "پاسخ", ts = 1), QaEntry(2, "زکات", "نه چیز", ts = 2, fav = true))
        assertEquals(listOf(2L), filterHistory(list, "", true).map { it.id })
        assertEquals(listOf(1L), filterHistory(list, "تیمم", false).map { it.id })
        assertEquals(listOf(2L, 1L), filterHistory(list, "", false).map { it.id })
    }

    @Test fun filterBooksNormalizesArabicLetters() {
        val books = listOf(Book("a", "یوم الحسین", "دکتر علاء سالم", 10), Book("b", "شرایع", "امام", 5))
        assertEquals(listOf("a"), filterBooks(books, "يوم", null, false) { false }.map { it.id })
        assertEquals(listOf("b"), filterBooks(books, "", "امام", false) { false }.map { it.id })
        assertEquals(listOf("b"), filterBooks(books, "", null, true) { it == "b" }.map { it.id })
    }

    @Test fun recentTurnsKeepsLastPairsSameBook() {
        val now = 10_000_000L
        val msgs = listOf(
            Msg(true, "س۱", ts = now - 100, book = null), Msg(false, "ج۱", ts = now - 90, book = null),
            Msg(true, "س۲", ts = now - 50, book = null), Msg(false, "خطا", error = true, ts = now - 40, book = null),
            Msg(true, "س۳", ts = now - 20, book = null), Msg(false, "ج۳ **پررنگ**", ts = now - 10, book = null),
        )
        val turns = recentTurns(msgs, null, now)
        assertEquals(listOf("س۱", "س۳"), turns.map { it.q })
        assertEquals("ج۳ پررنگ", turns.last().a)
    }

    @Test fun recentTurnsStopsOnOtherBookOrOld() {
        val now = 10_000_000L
        val msgs = listOf(
            Msg(true, "قدیمی", ts = 1, book = null), Msg(false, "ج", ts = 2, book = null),
            Msg(true, "دیگر", ts = now - 20, book = "b1"), Msg(false, "ج", ts = now - 10, book = "b1"),
        )
        assertTrue(recentTurns(msgs, null, now).isEmpty())
        assertEquals(1, recentTurns(msgs, "b1", now).size)
    }
}
