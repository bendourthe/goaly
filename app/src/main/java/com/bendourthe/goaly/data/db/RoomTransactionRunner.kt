package com.bendourthe.goaly.data.db

import androidx.room.withTransaction
import com.bendourthe.goaly.domain.repository.TransactionRunner

/** Runs a block of repository writes inside one Room transaction. */
class RoomTransactionRunner(private val database: GoalyDatabase) : TransactionRunner {
    override suspend fun <T> inTransaction(block: suspend () -> T): T = database.withTransaction { block() }
}
