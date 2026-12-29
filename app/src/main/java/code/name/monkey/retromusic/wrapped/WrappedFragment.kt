package code.name.monkey.retromusic.wrapped

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import code.name.monkey.retromusic.R
import code.name.monkey.retromusic.databinding.FragmentWrappedBinding
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import kotlinx.coroutines.*
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Calendar.*
import java.util.Locale
import com.google.android.material.R as Material

class WrappedFragment : Fragment(R.layout.fragment_wrapped) {
    private val model by viewModel<WrappedViewModel>()
    private var request: Job? = null
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun color(attr: Int) = MaterialColors.getColor(requireView(), attr)
    private fun format(pattern: String, date: Calendar) =
        SimpleDateFormat(pattern, Locale.getDefault()).format(date.time)
    private fun duration(ms: Long) = if (ms >= 3600000)
        getString(R.string.wrapped_duration, ms / 3600000, ms / 60000 % 60)
    else getString(R.string.wrapped_short, ms / 60000, ms / 1000 % 60)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ui = FragmentWrappedBinding.bind(view)
        ui.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                var playing = model.active
                while (isActive) {
                    delay(10000)
                    val active = model.active
                    if ((playing || active) && !ui.next.isEnabled && ui.scroll.scrollY == 0) {
                        reload(ui, false)
                    }
                    playing = active
                }
            }
        }
        ui.period.check(model.period)
        ui.period.addOnButtonCheckedListener { _, id, checked ->
            if (checked) {
                model.period = id
                reload(ui)
            }
        }
        ui.previous.setOnClickListener { model.anchor = model.shift(-1); reload(ui) }
        ui.next.setOnClickListener {
            model.anchor = minOf(model.shift(1), getInstance())
            reload(ui)
        }
        ui.date.setOnClickListener { model.anchor = getInstance(); reload(ui) }
    }

    override fun onResume() {
        super.onResume()
        reload(FragmentWrappedBinding.bind(requireView()), false)
    }

    private fun reload(ui: FragmentWrappedBinding, reset: Boolean = true) {
        request?.cancel()
        if (reset) {
            model.limit = 30
            model.skipsOnly = false
            ui.scroll.scrollTo(0, 0)
        }
        val start = model.start
        ui.date.text = when (model.period) {
            R.id.week -> format("dd MMM", start) + " – " + format("dd MMM yyyy", model.shift(1).apply { add(DATE, -1) })
            R.id.month -> format("LLLL yyyy", start)
            R.id.year -> format("yyyy", start)
            else -> format("dd MMM yyyy", start)
        }
        ui.date.contentDescription = ui.date.text.toString() + " · " + getString(R.string.wrapped_today)
        ui.next.isEnabled = model.shift(1).dayKey() <= getInstance().dayKey()
        ui.next.alpha = if (ui.next.isEnabled) 1f else .3f
        request = viewLifecycleOwner.lifecycleScope.launch {
            try {
                val data = model.load()
                ui.content.removeAllViews()
                render(ui, data)
            } catch (e: android.database.SQLException) {
                ui.content.removeAllViews()
                ui.content.label(getString(R.string.wrapped_error))
            }
        }
    }

    private fun shape(tint: Int, radius: Int) = GradientDrawable().apply {
        setColor(tint)
        cornerRadius = dp(radius).toFloat()
    }

    private fun LinearLayout.panel(tint: Int = Material.attr.colorSurfaceContainerHigh) =
        LinearLayout(context).also {
            it.orientation = LinearLayout.VERTICAL
            it.background = shape(color(tint), 28)
            it.setPadding(dp(18), dp(14), dp(18), dp(14))
            addView(it, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        }

    private fun LinearLayout.label(value: String, size: Int = 15, ink: Int = Material.attr.colorOnSurface) {
        addView(TextView(context).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color(ink))
            if (size >= 19) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(5), 0, dp(5))
        })
    }

    private fun LinearLayout.button(title: Int, action: () -> Unit) {
        addView(MaterialButton(context).apply {
            setText(title)
            isAllCaps = false
            setOnClickListener { action() }
        })
    }

    private val headings = listOf(R.string.wrapped_tracks, R.string.wrapped_artists, R.string.wrapped_albums)

    private fun render(ui: FragmentWrappedBinding, data: Report) = with(ui.content) {
        val year = model.period == R.id.year
        val total = data.days.values.sum()
        val primary = Material.attr.colorOnPrimaryContainer
        val summary = panel(Material.attr.colorPrimaryContainer).apply {
            if (year) brand(primary)
            label(getString(if (year) R.string.wrapped_annual else R.string.wrapped_time), 19, primary)
            label(duration(total), 34, primary)
            label(getString(R.string.wrapped_totals, data.plays, data.skips,
                data.skips * 100 / maxOf(1, data.plays)), 14, primary)
            if (year) label(getString(R.string.wrapped_days, data.days.size), 16, primary)
        }
        if (total == 0L) {
            label(getString(R.string.wrapped_empty))
            return@with
        }
        if (year) {
            button(R.string.wrapped_share) { share(summary) }
            val ink = Material.attr.colorOnTertiaryContainer
            val favorites = panel(Material.attr.colorTertiaryContainer).apply {
                brand(ink)
                label(getString(R.string.wrapped_favorites), 26, ink)
                data.tops.forEachIndexed { index, ranks ->
                    label(getString(headings[index]), 13, ink)
                    label(ranks.first().label, 19, ink)
                }
            }
            button(R.string.wrapped_share) { share(favorites) }
        }
        if (model.period != R.id.day) calendar(ui, data.days)
        label(getString(R.string.wrapped_info), 13)
        data.tops.forEachIndexed { index, ranks ->
            panel().apply {
                label(getString(headings[index]), 21)
                ranks.forEachIndexed { i, rank ->
                    label("${i + 1}   ${rank.label}  ·  ${duration(rank.millis)}")
                    val bar = View(context).apply {
                        background = shape(color(androidx.appcompat.R.attr.colorPrimary), 4)
                        pivotX = 0f
                        scaleX = rank.millis.toFloat() / ranks.first().millis
                    }
                    addView(bar, LinearLayout.LayoutParams(-1, dp(5)).apply {
                        bottomMargin = dp(6)
                    })
                }
            }
        }
        label(getString(R.string.wrapped_history), 23)
        if (data.skips > 0) button(if (model.skipsOnly) R.string.wrapped_all else R.string.wrapped_skips) {
            model.skipsOnly = !model.skipsOnly
            model.limit = 30
            reload(ui, false)
        }
        val clock = SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault())
        data.history.take(model.limit).forEach { entry ->
            panel().apply {
                label(entry.title, 19)
                label(entry.artist)
                val skip = if (entry.skipped) " · " + getString(R.string.wrapped_skip) else ""
                label(clock.format(java.util.Date(entry.start)) + " · " + duration(entry.millis) + skip,
                    13, androidx.appcompat.R.attr.colorPrimary)
            }
        }
        if (data.history.size > model.limit) button(R.string.wrapped_more) {
            model.limit += 30
            reload(ui, false)
        }
    }

    private fun LinearLayout.brand(ink: Int) {
        val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        val text = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            label(getString(R.string.wrapped_title), 16, ink)
            label(model.start.get(YEAR).toString(), 40, ink)
        }
        row.addView(text, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(ImageView(context).apply { setImageResource(R.drawable.expressive_record) }, dp(112), dp(102))
        addView(row)
        val waveform = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        for (height in listOf(7,12,16,24,17,10,5,11,26,38,28,21,10,6,12,20,16,10,6,15,28,20,8,7,17,24,34,19,10,6,12,20,9,5)) {
            waveform.addView(View(context).apply {
                background = shape(color(ink), 6)
                alpha = if (height > 18) 1f else .55f
            }, LinearLayout.LayoutParams(0, dp(height), 1f).apply { marginEnd = dp(3) })
        }
        addView(waveform, -1, dp(52))
    }

    private fun calendar(ui: FragmentWrappedBinding, days: Map<Int, Long>) = with(ui.content) {
        label(getString(R.string.wrapped_calendar), 21)
        val months = model.period == R.id.year
        val columns = if (months) 3 else 7
        val values = if (months) days.entries.groupBy { it.key / 100 }
            .mapValues { (_, entries) -> entries.sumOf { it.value } } else days
        val peak = values.values.maxOrNull() ?: 1L
        val date = model.start
        val stop = model.shift(1)
        val offset = if (months) 0 else (date.get(DAY_OF_WEEK) + 5) % 7
        if (!months) date.add(DATE, -offset)
        val grid = GridLayout(context).apply { columnCount = columns }
        addView(grid)
        fun cell(title: String, height: Int): TextView = TextView(context).apply {
            text = title
            gravity = Gravity.CENTER
            setTextColor(color(Material.attr.colorOnSurface))
            grid.addView(this, GridLayout.LayoutParams().apply {
                width = 0
                this.height = dp(height)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(2), dp(2), dp(2), dp(2))
            })
        }
        if (!months) {
            val weekday = date.clone() as Calendar
            repeat(7) { cell(format("EE", weekday), 24); weekday.add(DATE, 1) }
        }
        repeat(offset) { cell("", 40) }
        date.add(DATE, offset)
        while (date.before(stop)) {
            val day = date.clone() as Calendar
            val time = values[if (months) day.dayKey() / 100 else day.dayKey()] ?: 0L
            val title = format(if (months) "LLL" else "d", day)
            cell(title, 40).apply {
                val base = color(Material.attr.colorSurfaceContainerHigh)
                val tint = MaterialColors.layer(base, color(androidx.appcompat.R.attr.colorPrimary),
                    if (time == 0L) 0f else .15f + .35f * time / peak)
                background = shape(tint, if (time == peak) 20 else 10)
                contentDescription = title + " " + duration(time)
                if (day.dayKey() <= getInstance().dayKey()) setOnClickListener {
                    model.anchor = day
                    ui.period.check(if (months) R.id.month else R.id.day)
                }
            }
            date.add(if (months) MONTH else DATE, 1)
        }
    }

    private fun share(card: View) {
        val context = requireContext()
        val scale = minOf(1080f / card.width, 2400f / card.height)
        val image = Bitmap.createBitmap((card.width * scale).toInt(), (card.height * scale).toInt(), Bitmap.Config.ARGB_8888)
        card.draw(Canvas(image).apply { scale(scale, scale) })
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val uri = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "wrapped").apply { mkdirs() }
                    val cutoff = System.currentTimeMillis() - 86400000L
                    dir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
                    val file = File.createTempFile("RetroWrapped-", ".png", dir)
                    file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    FileProvider.getUriForFile(context, context.packageName, file)
                }
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }, getString(R.string.wrapped_share)))
            } catch (e: java.io.IOException) {
                Toast.makeText(context, R.string.wrapped_error, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
