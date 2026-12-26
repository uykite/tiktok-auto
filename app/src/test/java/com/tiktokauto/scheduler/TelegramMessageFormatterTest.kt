package com.tiktokauto.scheduler

import com.tiktokauto.scheduler.network.TelegramMessageFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramMessageFormatterTest {

    @Test
    fun combineCopyText_handlesAllEmptyCases() {
        assertEquals("", TelegramMessageFormatter.combineCopyText("   ", ""))
        assertEquals("#fyp #test", TelegramMessageFormatter.combineCopyText("", "#fyp #test"))
        assertEquals("Привет мир", TelegramMessageFormatter.combineCopyText("Привет мир", "  "))
        assertEquals("Привет мир\n\n#fyp #test", TelegramMessageFormatter.combineCopyText("Привет мир", "#fyp #test"))
    }

    @Test
    fun formatSuccessMessage_escapesHtmlAndUsesPreBlock() {
        val html = TelegramMessageFormatter.formatSuccessMessage(
            accountName = "my_acc",
            groupTag = "Авто & Юмор",
            caption = "Цена < 100$ & супер!",
            hashtags = "#cars #fyp",
            soundNote = "Track <X>",
            fileName = "clip_01.mp4",
            isDryRun = false
        )

        assertTrue(html.contains("@my_acc"))
        assertTrue(html.contains("Авто &amp; Юмор"))
        assertTrue(html.contains("<pre>Цена &lt; 100$ &amp; супер!\n\n#cars #fyp</pre>"))
        assertTrue(html.contains("Track &lt;X&gt;"))
        assertFalse(html.contains("[ТЕСТ]"))
    }

    @Test
    fun formatErrorMessage_containsAccountAndReason() {
        val html = TelegramMessageFormatter.formatErrorMessage(
            accountName = "@demo",
            groupTag = "Ниша",
            fileName = "video.mp4",
            errorMessage = "Token <expired>"
        )

        assertTrue(html.contains("@demo"))
        assertTrue(html.contains("Token &lt;expired&gt;"))
    }
}
