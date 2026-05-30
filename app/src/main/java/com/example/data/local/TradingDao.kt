package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TradingDao {

    // --- Account Info ---
    @Query("SELECT * FROM account_info WHERE id = 1 LIMIT 1")
    fun getAccountInfo(): Flow<AccountInfoEntity?>

    @Query("SELECT * FROM account_info WHERE id = 1 LIMIT 1")
    suspend fun getAccountInfoSync(): AccountInfoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAccountInfo(accountInfo: AccountInfoEntity)

    // --- Active Positions ---
    @Query("SELECT * FROM trade_positions ORDER BY timestamp DESC")
    fun getActivePositions(): Flow<List<TradePositionEntity>>

    @Query("SELECT * FROM trade_positions ORDER BY timestamp DESC")
    suspend fun getActivePositionsSync(): List<TradePositionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPosition(position: TradePositionEntity): Long

    @Update
    suspend fun updatePosition(position: TradePositionEntity)

    @Delete
    suspend fun deletePosition(position: TradePositionEntity)

    @Query("DELETE FROM trade_positions WHERE id = :positionId")
    suspend fun deletePositionById(positionId: Int)

    // --- Trade History ---
    @Query("SELECT * FROM trade_history ORDER BY exitTime DESC")
    fun getTradeHistory(): Flow<List<TradeHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(historyEntry: TradeHistoryEntity)

    @Query("DELETE FROM trade_history")
    suspend fun clearHistory()

    // --- Autopilot Configuration ---
    @Query("SELECT * FROM autopilot_configs WHERE id = 1 LIMIT 1")
    fun getAutopilotConfig(): Flow<AutopilotConfigEntity?>

    @Query("SELECT * FROM autopilot_configs WHERE id = 1 LIMIT 1")
    suspend fun getAutopilotConfigSync(): AutopilotConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAutopilotConfig(config: AutopilotConfigEntity)
}
