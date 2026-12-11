package com.mxoffline.player.core.database

import androidx.room.TypeConverter
import com.mxoffline.player.core.model.MediaType
import com.mxoffline.player.core.model.OrientationMode
import com.mxoffline.player.core.model.SubtitleFormat
import com.mxoffline.player.core.model.SubtitleSource
import com.mxoffline.player.core.model.ThemeMode

class Converters {
    @TypeConverter
    fun fromMediaType(value: MediaType): String = value.name

    @TypeConverter
    fun toMediaType(value: String): MediaType = MediaType.valueOf(value)

    @TypeConverter
    fun fromSubtitleFormat(value: SubtitleFormat): String = value.name

    @TypeConverter
    fun toSubtitleFormat(value: String): SubtitleFormat = SubtitleFormat.valueOf(value)

    @TypeConverter
    fun fromSubtitleSource(value: SubtitleSource): String = value.name

    @TypeConverter
    fun toSubtitleSource(value: String): SubtitleSource = SubtitleSource.valueOf(value)

    @TypeConverter
    fun fromThemeMode(value: ThemeMode): String = value.name

    @TypeConverter
    fun toThemeMode(value: String): ThemeMode = ThemeMode.valueOf(value)

    @TypeConverter
    fun fromOrientationMode(value: OrientationMode): String = value.name

    @TypeConverter
    fun toOrientationMode(value: String): OrientationMode = OrientationMode.valueOf(value)
}
