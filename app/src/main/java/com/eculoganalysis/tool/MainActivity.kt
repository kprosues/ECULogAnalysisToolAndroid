package com.eculoganalysis.tool

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Menu
import android.view.MenuItem
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.eculoganalysis.tool.ui.base.BaseAnalysisFragment
import com.eculoganalysis.tool.databinding.ActivityMainBinding
import com.eculoganalysis.tool.model.ProcessingState
import com.eculoganalysis.tool.model.SelectedFileInfo
import com.eculoganalysis.tool.ui.AnalysisViewModel
import com.eculoganalysis.tool.util.FormatUtils
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.flow.collectLatest
import kotlin.collections.buildList

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: AnalysisViewModel by viewModels()
    private var smoothingMenuItem: MenuItem? = null
    private val hideProgressMessageRunnable = Runnable { updateProgressMessage(null) }

    private val csvMimeTypes = arrayOf(
        "text/csv",
        "text/comma-separated-values",
        "application/csv",
        "application/vnd.ms-excel",
        "text/plain",
        "*/*"
    )

    private val openDocumentLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            uri?.let { handleDocument(it) }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        
        // Apply window insets to toolbar to avoid status bar overlap
        ViewCompat.setOnApplyWindowInsetsListener(binding.toolbar) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = systemBars.top)
            insets
        }
        
        val navHostFragment =
            supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController
        binding.bottomNavigation.setupWithNavController(navController)

        lifecycleScope.launchWhenStarted {
            viewModel.processingState.collectLatest { state ->
                renderProcessingState(state)
            }
        }

        lifecycleScope.launchWhenStarted {
            viewModel.smoothingConfig.collectLatest {
                updateSmoothingMenuItem(it.enabled)
            }
        }

        lifecycleScope.launchWhenStarted {
            viewModel.selectedFileInfo.collectLatest { info ->
                updateToolbarSubtitle(info)
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        smoothingMenuItem = menu.findItem(R.id.action_toggle_smoothing)
        updateSmoothingMenuItem(viewModel.smoothingConfig.value.enabled)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean =
        when (item.itemId) {
            R.id.action_open_log -> {
                openDocumentLauncher.launch(csvMimeTypes)
                true
            }
            R.id.action_toggle_smoothing -> {
                viewModel.toggleSmoothing()
                true
            }
            R.id.action_reset_zoom -> {
                resetZoom()
                true
            }

            else -> super.onOptionsItemSelected(item)
        }

    private fun resetZoom() {
        val navHostFragment =
            supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as? NavHostFragment
        val currentFragment = navHostFragment?.childFragmentManager?.fragments?.firstOrNull()
        if (currentFragment is BaseAnalysisFragment) {
            currentFragment.resetZoom()
        }
    }

    private fun handleDocument(uri: Uri) {
        val fileInfo = resolveFileInfo(uri)
        if (!isCsvFile(uri, fileInfo)) {
            Snackbar.make(
                binding.root,
                getString(R.string.error_invalid_file_type),
                Snackbar.LENGTH_LONG
            ).show()
            return
        }

        if (fileInfo != null) {
            viewModel.updateSelectedFileInfo(fileInfo)
            showFileLoadedSnackbar(fileInfo)
            if (fileInfo.sizeBytes > LARGE_FILE_WARNING_BYTES) {
                showLargeFileWarning(fileInfo.sizeBytes)
            }
        } else {
            viewModel.updateSelectedFileInfo(null)
        }

        try {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
        }
        viewModel.loadLog(uri)
    }

    private fun resolveFileInfo(uri: Uri): SelectedFileInfo? {
        var displayName: String? = null
        var sizeBytes = -1L
        val projection = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    displayName = cursor.getString(nameIndex)
                }
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    sizeBytes = cursor.getLong(sizeIndex)
                }
            }
        }
        if (displayName == null) {
            displayName = uri.path?.substringAfterLast("/")
        }
        return displayName?.let { SelectedFileInfo(it, sizeBytes) }
    }

    private fun isCsvFile(uri: Uri, fileInfo: SelectedFileInfo?): Boolean {
        val displayNames = buildList {
            fileInfo?.displayName?.let { add(it) }
            uri.path?.substringAfterLast("/")?.let { add(it) }
        }
        val nameMatches = displayNames.any { it.endsWith(".csv", ignoreCase = true) }
        if (nameMatches) return true
        val mimeType = contentResolver.getType(uri)
        val mimeMatches = mimeType?.let {
            it.contains("csv", ignoreCase = true) ||
                it.equals("text/plain", ignoreCase = true) ||
                it.equals("application/vnd.ms-excel", ignoreCase = true)
        } == true
        return mimeMatches
    }

    private fun renderProcessingState(state: ProcessingState) {
        when (state) {
            is ProcessingState.Idle -> {
                updateProgressMessage(null)
            }
            is ProcessingState.Parsing -> {
                updateProgressMessage(state.message)
            }

            is ProcessingState.Analyzing -> {
                updateProgressMessage(state.message)
            }

            is ProcessingState.Complete -> {
                updateProgressMessage(getString(R.string.label_progress_complete))
                binding.progressMessage.removeCallbacks(hideProgressMessageRunnable)
                binding.progressMessage.postDelayed(hideProgressMessageRunnable, 1500)
                Snackbar.make(binding.root, getString(R.string.label_progress_complete), Snackbar.LENGTH_SHORT).show()
            }

            is ProcessingState.Error -> {
                updateProgressMessage(null)
                Snackbar.make(binding.root, state.throwable.message ?: "Error loading file", Snackbar.LENGTH_LONG).show()
            }
        }
    }

    private fun updateSmoothingMenuItem(enabled: Boolean) {
        smoothingMenuItem?.isChecked = enabled
        val titleRes = if (enabled) R.string.label_disable_smoothing else R.string.label_enable_smoothing
        smoothingMenuItem?.title = getString(titleRes)
    }

    private fun updateToolbarSubtitle(info: SelectedFileInfo?) {
        if (info == null) {
            binding.toolbar.subtitle = getString(R.string.label_unknown_file)
            return
        }
        val sizeText = if (info.sizeBytes > 0) {
            FormatUtils.fileSize(info.sizeBytes)
        } else {
            getString(R.string.label_unknown_size)
        }
        binding.toolbar.subtitle = getString(R.string.label_toolbar_file_info, info.displayName, sizeText)
    }

    private fun showFileLoadedSnackbar(info: SelectedFileInfo) {
        val sizeText = if (info.sizeBytes > 0) {
            FormatUtils.fileSize(info.sizeBytes)
        } else {
            getString(R.string.label_unknown_size)
        }
        Snackbar.make(
            binding.root,
            getString(R.string.label_file_loaded, info.displayName, sizeText),
            Snackbar.LENGTH_SHORT
        ).show()
    }

    private fun showLargeFileWarning(sizeBytes: Long) {
        Snackbar.make(
            binding.root,
            getString(R.string.warning_large_file, FormatUtils.fileSize(sizeBytes)),
            Snackbar.LENGTH_LONG
        ).show()
    }

    private fun updateProgressMessage(message: String?) {
        binding.progressMessage.removeCallbacks(hideProgressMessageRunnable)
        if (message.isNullOrBlank()) {
            binding.progressMessage.isVisible = false
        } else {
            binding.progressMessage.isVisible = true
            binding.progressMessage.text = message
        }
    }

    companion object {
        private const val LARGE_FILE_WARNING_BYTES = 50L * 1024 * 1024
    }
}

