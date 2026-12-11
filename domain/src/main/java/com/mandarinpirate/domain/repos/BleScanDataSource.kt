package com.mandarinpirate.domain.repos

import com.mandarinpirate.domain.ScanStatus
import kotlinx.coroutines.flow.Flow

interface BleScanDataSource {
    /** Scans for PineTime watches only. */
    fun observePineTimeScan(): Flow<ScanStatus>
}