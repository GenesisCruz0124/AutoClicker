package com.autoclicker.app.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.autoclicker.app.model.EngineMode
import com.autoclicker.app.model.StepType

@Entity(tableName = "macros")
data class MacroEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val loopCount: Int,
    val loopDelayMs: Long,
    val engineMode: EngineMode
)

@Entity(
    tableName = "macro_steps",
    foreignKeys = [
        ForeignKey(
            entity = MacroEntity::class,
            parentColumns = ["id"],
            childColumns = ["macroId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("macroId")]
)
data class MacroStepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val macroId: Long,
    /** Ordering of the step within its macro. */
    val position: Int,
    val type: StepType,
    val x: Int,
    val y: Int,
    val endX: Int,
    val endY: Int,
    val durationMs: Long,
    val repeatCount: Int,
    val repeatIntervalMs: Long,
    val postDelayMs: Long
)

/** A macro together with its ordered steps, populated by Room. */
data class MacroWithSteps(
    @Embedded val macro: MacroEntity,
    @Relation(parentColumn = "id", entityColumn = "macroId")
    val steps: List<MacroStepEntity>
)
