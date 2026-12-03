package io.github.itsmikefan.profit.data

import androidx.room.TypeConverter
import org.json.JSONArray
import java.time.LocalDate

class Converters {
    @TypeConverter
    fun fromList(value: List<String>): String = JSONArray(value).toString()

    @TypeConverter
    fun toList(value: String): List<String> = JSONArray(value).let { a -> List(a.length()) { a.getString(it) } }

    @TypeConverter
    fun fromIntList(value: List<Int>): String = JSONArray(value).toString()

    @TypeConverter
    fun toIntList(value: String): List<Int> = JSONArray(value).let { a -> List(a.length()) { a.getInt(it) } }

    @TypeConverter
    fun fromDate(value: LocalDate): String = value.toString()

    @TypeConverter
    fun toDate(value: String): LocalDate = LocalDate.parse(value)
}
