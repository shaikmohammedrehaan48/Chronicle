package com.example

import com.example.util.TagEmojiMapper
import org.junit.Assert.assertEquals
import org.junit.Test

class TagEmojiMapperTest {

    @Test
    fun `emojiFor maps default categories case-insensitively`() {
        assertEquals("👤", TagEmojiMapper.emojiFor("Personal"))
        assertEquals("🏡", TagEmojiMapper.emojiFor(" family "))
        assertEquals("💸", TagEmojiMapper.emojiFor("Money"))
        assertEquals("💼", TagEmojiMapper.emojiFor("WORK"))
        assertEquals("❤️", TagEmojiMapper.emojiFor("Health"))
        assertEquals("📚", TagEmojiMapper.emojiFor("Study"))
        assertEquals("🎉", TagEmojiMapper.emojiFor("Fun"))
    }

    @Test
    fun `emojiFor returns fallback tag emoji for unknown custom names`() {
        assertEquals("🏷️", TagEmojiMapper.emojiFor("Project Chronos"))
        assertEquals("🏷️", TagEmojiMapper.emojiFor(""))
    }
}
