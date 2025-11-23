package com.eculoganalysis.tool.ui.base

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.eculoganalysis.tool.R
import com.eculoganalysis.tool.databinding.FragmentAnalysisBinding
import com.eculoganalysis.tool.model.AnalysisBundle
import com.eculoganalysis.tool.model.SmoothingConfig
import com.eculoganalysis.tool.ui.AnalysisViewModel
import com.eculoganalysis.tool.ui.adapters.DisplayEvent
import com.eculoganalysis.tool.ui.adapters.EventTableAdapter
import com.eculoganalysis.tool.ui.charts.ChartHelper
import com.eculoganalysis.tool.ui.charts.ChartSeriesConfig
import com.eculoganalysis.tool.ui.charts.ChartSyncGroup
import com.eculoganalysis.tool.util.Smoothing
import com.google.android.material.materialswitch.MaterialSwitch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

abstract class BaseAnalysisFragment : Fragment(R.layout.fragment_analysis) {

    private var _binding: FragmentAnalysisBinding? = null
    protected val binding get() = _binding!!

    protected val viewModel: AnalysisViewModel by activityViewModels()
    private val adapter = EventTableAdapter { onEventSelected(it) }

    private var eventCache: List<DisplayEvent> = emptyList()
    private var searchQuery: String = ""
    private lateinit var chartSyncGroup: ChartSyncGroup

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentAnalysisBinding.bind(view)
        binding.eventsRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.eventsRecyclerView.adapter = adapter
        val charts = listOf(binding.chartPrimary, binding.chartSecondary, binding.chartTertiary)
        charts.forEach { ChartHelper.prepare(it) }
        chartSyncGroup = ChartSyncGroup(charts)
        binding.extraToggle.isVisible = false
        binding.extraToggle.setOnCheckedChangeListener { _, isChecked -> onExtraToggleChanged(isChecked) }
        binding.searchInput.doAfterTextChanged {
            searchQuery = it?.toString().orEmpty()
            applyEventFilter()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            combine(viewModel.analysisBundle, viewModel.smoothingConfig) { bundle, smoothing ->
                bundle to smoothing
            }.collectLatest { (bundle, smoothing) ->
                if (bundle == null) {
                    showEmptyState()
                } else {
                    renderAnalysis(bundle, smoothing)
                }
            }
        }
    }

    protected abstract fun renderAnalysis(bundle: AnalysisBundle, smoothingConfig: SmoothingConfig)

    protected open fun showEmptyState() {
        updateSummary(
            title = getString(R.string.app_name),
            subtitle = getString(R.string.message_no_data),
            primary = "—" to "—",
            secondary = "—" to "—",
            tertiary = "—" to "—",
            quaternary = "—" to "—"
        )
        renderPrimaryChart(emptyList())
        renderSecondaryChart(emptyList())
        renderTertiaryChart(emptyList())
        submitEvents(emptyList())
    }

    protected open fun onExtraToggleChanged(enabled: Boolean) = Unit

    protected open fun onEventSelected(event: DisplayEvent) {
        zoomToEvent(event.time, event.duration)
    }

    protected fun updateSummary(
        title: String,
        subtitle: String,
        primary: Pair<String, String>,
        secondary: Pair<String, String>,
        tertiary: Pair<String, String>,
        quaternary: Pair<String, String>
    ) {
        binding.summaryTitle.text = title
        binding.summarySubtitle.text = subtitle
        binding.statPrimaryLabel.text = primary.first
        binding.statPrimaryValue.text = primary.second
        binding.statSecondaryLabel.text = secondary.first
        binding.statSecondaryValue.text = secondary.second
        binding.statTertiaryLabel.text = tertiary.first
        binding.statTertiaryValue.text = tertiary.second
        binding.statQuaternaryLabel.text = quaternary.first
        binding.statQuaternaryValue.text = quaternary.second
    }

    protected fun renderPrimaryChart(series: List<ChartSeriesConfig>) {
        ChartHelper.plot(binding.chartPrimary, series)
    }

    protected fun renderSecondaryChart(series: List<ChartSeriesConfig>) {
        ChartHelper.plot(binding.chartSecondary, series)
    }

    protected fun renderTertiaryChart(series: List<ChartSeriesConfig>) {
        ChartHelper.plot(binding.chartTertiary, series)
    }

    protected fun smoothSeries(series: List<Pair<Double, Double>>, config: SmoothingConfig): List<Pair<Double, Double>> =
        Smoothing.apply(series, config.windowSize, config.enabled)

    protected fun submitEvents(events: List<DisplayEvent>) {
        eventCache = events
        applyEventFilter()
    }

    private fun applyEventFilter() {
        val filtered = eventCache.filter {
            searchQuery.isBlank() ||
                it.title.contains(searchQuery, ignoreCase = true) ||
                it.subtitle.contains(searchQuery, ignoreCase = true) ||
                it.details.contains(searchQuery, ignoreCase = true)
        }
        adapter.submitList(filtered)
    }

    protected fun zoomToEvent(time: Double, duration: Double) {
        val start = time - 3.0
        val end = time + duration + 3.0
        chartSyncGroup.zoomToRange(start, end)
    }

    protected fun resetCharts() {
        chartSyncGroup.resetAll()
    }

    fun resetZoom() {
        resetCharts()
    }

    protected fun extraToggle(): MaterialSwitch = binding.extraToggle

    override fun onDestroyView() {
        super.onDestroyView()
        if (::chartSyncGroup.isInitialized) {
            chartSyncGroup.dispose()
        }
        _binding = null
    }
}

