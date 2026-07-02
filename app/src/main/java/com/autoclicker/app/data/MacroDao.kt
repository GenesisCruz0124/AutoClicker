package com.autoclicker.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface MacroDao {

    @Transaction
    @Query("SELECT * FROM macros ORDER BY name COLLATE NOCASE ASC")
    fun observeMacros(): Flow<List<MacroWithSteps>>

    @Transaction
    @Query("SELECT * FROM macros WHERE id = :id")
    suspend fun getMacro(id: Long): MacroWithSteps?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMacro(macro: MacroEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSteps(steps: List<MacroStepEntity>)

    @Query("DELETE FROM macro_steps WHERE macroId = :macroId")
    suspend fun deleteStepsFor(macroId: Long)

    @Query("DELETE FROM macros WHERE id = :macroId")
    suspend fun deleteMacro(macroId: Long)

    /**
     * Inserts or updates a macro and replaces all of its steps atomically.
     * Returns the macro's id (freshly generated when [macro] had id 0).
     */
    @Transaction
    suspend fun upsertMacroWithSteps(macro: MacroEntity, steps: List<MacroStepEntity>): Long {
        val macroId = insertMacro(macro)
        deleteStepsFor(macroId)
        insertSteps(steps.map { it.copy(id = 0, macroId = macroId) })
        return macroId
    }
}
