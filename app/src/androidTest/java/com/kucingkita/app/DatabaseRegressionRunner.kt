package com.kucingkita.app

import android.app.Activity
import android.app.Instrumentation
import android.database.sqlite.SQLiteConstraintException
import android.os.Bundle
import androidx.room.Room
import com.kucingkita.app.data.AppDb
import com.kucingkita.app.data.CatRepository
import com.kucingkita.app.data.FeedEvent
import com.kucingkita.app.data.FeedParticipant
import com.kucingkita.app.data.Spot
import com.kucingkita.app.data.StrayCat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class DatabaseRegressionRunner : Instrumentation() {
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    override fun onStart() {
        val result = Bundle()
        val status = try {
            runBlocking { groupFeedingRollsBackAsOneTransaction() }
            result.putString("stream", "\nGroup feeding transaction regression passed.\n")
            Activity.RESULT_OK
        } catch (failure: Throwable) {
            result.putString("stream", "\n" + failure.stackTraceToString())
            Activity.RESULT_CANCELED
        }
        finish(status, result)
    }

    private suspend fun groupFeedingRollsBackAsOneTransaction() {
        val db = Room.inMemoryDatabaseBuilder(targetContext, AppDb::class.java).build()
        try {
            val repo = CatRepository(db)
            val spot = repo.add(Spot(name = "Test spot"))
            val stray = repo.add(StrayCat(name = "Test stray"))
            val event = FeedEvent(timeMillis = 1, spotId = spot, water = true, cleaned = true)
            val participant = FeedParticipant(feedId = 0, strayId = stray, eating = true)
            val sql = db.openHelper.writableDatabase
            sql.execSQL(
                "CREATE TRIGGER reject_clean BEFORE INSERT ON spot_logs WHEN NEW.type = 'clean' " +
                    "BEGIN SELECT RAISE(ABORT, 'test rollback'); END",
            )
            val failure = runCatching { repo.addFeed(event, listOf(participant)) }.exceptionOrNull()
            check(failure is SQLiteConstraintException) { "Expected trigger failure, got " + failure }
            check(repo.feedEvents().first().isEmpty())
            check(repo.allParticipants().first().isEmpty())
            check(repo.allSpotLogs().first().isEmpty())

            sql.execSQL("DROP TRIGGER reject_clean")
            val id = repo.addFeed(event, listOf(participant))
            check(repo.feedEvents().first().single() == event.copy(id = id))
            val saved = repo.allParticipants().first().single()
            check(saved.feedId == id && saved.strayId == stray && saved.eating)
            check(repo.allSpotLogs().first().map { it.type }.sorted() == listOf("clean", "water"))
        } finally {
            db.close()
        }
    }
}
