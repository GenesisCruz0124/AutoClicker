package com.autoclicker.app.data

import androidx.room.TypeConverter
import com.autoclicker.app.model.EngineMode
import com.autoclicker.app.model.StepType

/** Room converters for the app's enums. Stored as their stable names. */
class Converters {
    @TypeConverter
    fun engineModeToString(mode: EngineMode): String = mode.name

    @TypeConverter
    fun stringToEngineMode(value: String): EngineMode =
        runCatching { EngineMode.valueOf(value) }.getOrDefault(EngineMode.DEFAULT)

    @TypeConverter
    fun stepTypeToString(type: StepType): String = type.name

    @TypeConverter
    fun stringToStepType(value: String): StepType =
        runCatching { StepType.valueOf(value) }.getOrDefault(StepType.TAP)
}
