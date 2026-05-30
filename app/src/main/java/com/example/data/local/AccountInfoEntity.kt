package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "account_info")
data class AccountInfoEntity(
    @PrimaryKey val id: Int = 1, // Single-row configuration row
    val isSimulation: Boolean = true, // Default to High-Fidelity Simulation Mode
    val balance: Double = 10000.00, // Initial simulator capital or real equity
    val equity: Double = 10000.00,
    val leverage: Double = 500.0,
    val mtBroker: String = "Deriv Limited",
    val mtServer: String = "Deriv-Demo",
    val mtLoginId: String = "20268541",
    val mtPasswordState: String = "DemoPassword123", // Encrypted dummy password state
    val apiEndpointUrl: String = "https://api.metaapi.cloud" // Custom MT4/5 Rest gateway
)
