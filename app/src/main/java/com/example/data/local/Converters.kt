package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.EntryType
import com.example.data.model.MoneyDirection
import com.example.data.model.RecurrenceRule

class Converters {
    @TypeConverter
    fun fromEntryType(type: EntryType): String = type.name

    @TypeConverter
    fun toEntryType(value: String): EntryType =
        EntryType.entries.firstOrNull { it.name == value } ?: EntryType.NOTE

    @TypeConverter
    fun fromMoneyDirection(direction: MoneyDirection?): String? = direction?.name

    @TypeConverter
    fun toMoneyDirection(value: String?): MoneyDirection? =
        value?.let { name -> MoneyDirection.entries.firstOrNull { it.name == name } }

    @TypeConverter
    fun fromRecurrenceRule(rule: RecurrenceRule): String = rule.name

    @TypeConverter
    fun toRecurrenceRule(value: String?): RecurrenceRule =
        RecurrenceRule.entries.firstOrNull { it.name == value } ?: RecurrenceRule.NONE
}
