package com.example.util

/**
 * Provides compact leading emojis for Chronicle tags so moods and categories live in one clean row.
 */
object TagEmojiMapper {
    fun emojiFor(categoryName: String): String = when (categoryName.trim().lowercase()) {
        "personal" -> "👤"
        "family" -> "🏡"
        "money", "finance", "expense", "income", "bills" -> "💸"
        "work", "job", "office" -> "💼"
        "health", "fitness", "wellness", "gym" -> "❤️"
        "study", "school", "learning", "reading" -> "📚"
        "fun", "hobby", "play", "hangout", "win" -> "🎉"
        "travel", "trip", "vacation" -> "✈️"
        "food", "dining", "groceries" -> "🍽️"
        "idea", "ideas" -> "💡"
        "calm", "peace" -> "😌"
        "focus", "focused" -> "🔥"
        else -> "🏷️"
    }
}
