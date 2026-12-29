package code.name.monkey.retromusic.wrapped

import androidx.lifecycle.ViewModel
import code.name.monkey.retromusic.R
import java.util.Calendar
import java.util.Calendar.*

internal class WrappedViewModel(private val log: ListeningLog) : ViewModel() {
    val active get() = log.active
    var period = R.id.month
    var anchor: Calendar = getInstance()
    var limit = 30
    var skipsOnly = false

    val start: Calendar get() = (anchor.clone() as Calendar).apply {
        when (period) {
            R.id.week -> add(DATE, -((get(DAY_OF_WEEK) + 5) % 7))
            R.id.month -> set(DATE, 1)
            R.id.year -> set(DAY_OF_YEAR, 1)
        }
    }

    fun shift(amount: Int) = start.apply {
        when (period) {
            R.id.year -> add(YEAR, amount)
            R.id.month -> add(MONTH, amount)
            R.id.week -> add(DATE, amount * 7)
            else -> add(DATE, amount)
        }
    }

    suspend fun load(): Report {
        val end = shift(1).apply { add(DATE, -1) }
        return log.report(start.dayKey(), end.dayKey(), limit + 1, skipsOnly)
    }
}
