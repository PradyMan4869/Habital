package com.habital.app.data.local

import androidx.room.TypeConverter
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class Converters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromIntList(value: List<Int>): String = json.encodeToString(value)

    @TypeConverter
    fun toIntList(value: String): List<Int> =
        if (value.isBlank()) {
            emptyList()
        } else {
            runCatching { json.decodeFromString<List<Int>>(value) }.getOrDefault(emptyList())
        }
}
