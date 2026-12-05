package com.mandarinpirate.domain.models

sealed interface BondResult {
    /** The pairing has just succeeded. */
    data object Bonded : BondResult

    /** The watch had been paired before. */
    data object AlreadyBonded : BondResult

    /** Wrong code, refusal, timeout, missing permission or a stack error. */
    data object Failed : BondResult
}
