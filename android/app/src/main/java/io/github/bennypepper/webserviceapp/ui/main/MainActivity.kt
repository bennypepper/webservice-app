package io.github.bennypepper.webserviceapp.ui.main

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isNotEmpty
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.github.bennypepper.webserviceapp.R
import io.github.bennypepper.webserviceapp.StudentRegistryApp
import io.github.bennypepper.webserviceapp.data.model.AppMode
import io.github.bennypepper.webserviceapp.data.model.Student
import io.github.bennypepper.webserviceapp.databinding.ActivityMainBinding
import io.github.bennypepper.webserviceapp.ui.common.ThemeHelper
import io.github.bennypepper.webserviceapp.ui.form.StudentFormActivity
import io.github.bennypepper.webserviceapp.ui.login.LoginActivity
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: StudentAdapter

    private val app by lazy { application as StudentRegistryApp }
    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory(app.repository)
    }

    private var renderedMajors: List<String> = emptyList()
    private var suppressChipCallback = false

    private val formLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            viewModel.loadStudents()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.setupEdgeToEdge(this)
        super.onCreate(savedInstanceState)

        if (!app.sessionPreferences.isLoggedIn) {
            navigateToLogin()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyWindowInsets()
        ThemeHelper.bindThemeToggleButton(this, binding.btnThemeToggle, app.sessionPreferences)

        setupModeBadge()
        setupRecyclerAndRefresh()
        setupSearchAndActions()
        observeState()

        if (savedInstanceState == null) {
            viewModel.loadStudents()
        }
    }

    private fun applyWindowInsets() {
        val baseHeaderTop = binding.headerContainer.paddingTop
        val baseRecyclerBottom = binding.recyclerView.paddingBottom
        val baseFabBottom = (binding.fabAdd.layoutParams as ViewGroup.MarginLayoutParams).bottomMargin

        ViewCompat.setOnApplyWindowInsetsListener(binding.coordinatorRoot) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.headerContainer.updatePadding(top = baseHeaderTop + bars.top)
            binding.recyclerView.updatePadding(bottom = baseRecyclerBottom + bars.bottom)
            binding.fabAdd.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                bottomMargin = baseFabBottom + bars.bottom
            }
            insets
        }
    }

    private fun setupModeBadge() {
        val isDemo = app.sessionPreferences.appMode == AppMode.DEMO
        binding.tvModeBadge.setText(if (isDemo) R.string.badge_demo else R.string.badge_server)
    }

    private fun setupRecyclerAndRefresh() {
        adapter = StudentAdapter { student -> openEditForm(student) }
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter

        binding.swipeRefresh.setColorSchemeColors(
            ContextCompat.getColor(this, R.color.brand_forest),
            ContextCompat.getColor(this, R.color.brand_gold)
        )
        binding.swipeRefresh.setOnRefreshListener { viewModel.loadStudents() }
    }

    private fun setupSearchAndActions() {
        binding.etSearch.doAfterTextChanged { editable ->
            val q = editable?.toString().orEmpty()
            binding.btnClearSearch.visibility = if (q.isNotEmpty()) View.VISIBLE else View.GONE
            if (q != viewModel.uiState.value.searchQuery) {
                viewModel.updateSearchQuery(q)
            }
        }

        binding.btnClearSearch.setOnClickListener {
            binding.etSearch.setText("")
        }

        binding.fabAdd.setOnClickListener {
            val intent = Intent(this, StudentFormActivity::class.java)
            formLauncher.launch(intent)
        }

        binding.btnLogout.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_logout_title)
                .setMessage(R.string.dialog_logout_message)
                .setPositiveButton(R.string.action_sign_out) { _, _ ->
                    viewModel.logout { navigateToLogin() }
                }
                .setNegativeButton(R.string.action_cancel, null)
                .show()
        }
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    if (state.sessionExpired) {
                        app.sessionPreferences.clearSession()
                        Toast.makeText(this@MainActivity, R.string.msg_session_expired, Toast.LENGTH_LONG).show()
                        navigateToLogin()
                        return@collect
                    }

                    binding.swipeRefresh.isRefreshing = state.isLoading
                    adapter.submitList(state.filteredStudents)

                    binding.tvSubtitle.text = if (state.hasActiveFilter) {
                        resources.getQuantityString(
                            R.plurals.main_count_filtered,
                            state.filteredStudents.size,
                            state.filteredStudents.size,
                            state.allStudents.size
                        )
                    } else {
                        resources.getQuantityString(
                            R.plurals.main_count_total,
                            state.allStudents.size,
                            state.allStudents.size
                        )
                    }

                    renderMajorChips(state.availableMajors, state.selectedMajor)
                    renderEmptyOrErrorState(state)
                }
            }
        }
    }

    private fun renderMajorChips(majors: List<String>, selectedMajor: String?) {
        if (majors != renderedMajors) {
            renderedMajors = majors
            suppressChipCallback = true
            binding.chipGroupMajors.removeAllViews()

            val allChip = createMajorChip(getString(R.string.chip_all_majors), null)
            binding.chipGroupMajors.addView(allChip)
            majors.forEach { major ->
                binding.chipGroupMajors.addView(createMajorChip(major, major))
            }
            suppressChipCallback = false
        }

        suppressChipCallback = true
        var matched = false
        for (i in 0 until binding.chipGroupMajors.childCount) {
            val chip = binding.chipGroupMajors.getChildAt(i) as? Chip ?: continue
            val chipMajor = chip.tag as? String
            val shouldCheck = (selectedMajor == null && chipMajor == null) ||
                (selectedMajor != null && selectedMajor.equals(chipMajor, ignoreCase = true))
            chip.isChecked = shouldCheck
            if (shouldCheck) matched = true
        }
        if (!matched && binding.chipGroupMajors.isNotEmpty()) {
            (binding.chipGroupMajors.getChildAt(0) as? Chip)?.isChecked = true
        }
        suppressChipCallback = false
    }

    private fun createMajorChip(label: String, majorValue: String?): Chip {
        val chip = Chip(this)
        chip.id = View.generateViewId()
        chip.text = label
        chip.tag = majorValue
        chip.isCheckable = true
        chip.isCheckedIconVisible = false
        chip.chipStrokeWidth = resources.displayMetrics.density
        chip.chipStrokeColor = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.surface_stroke))

        val states = arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf(-android.R.attr.state_checked)
        )
        chip.chipBackgroundColor = ColorStateList(
            states,
            intArrayOf(
                ContextCompat.getColor(this, R.color.chip_bg_selected),
                ContextCompat.getColor(this, R.color.chip_bg_unselected)
            )
        )
        chip.setTextColor(
            ColorStateList(
                states,
                intArrayOf(
                    ContextCompat.getColor(this, R.color.chip_text_selected),
                    ContextCompat.getColor(this, R.color.chip_text_unselected)
                )
            )
        )

        chip.setOnCheckedChangeListener { _, isChecked ->
            if (!suppressChipCallback && isChecked) {
                viewModel.selectMajor(majorValue)
            }
        }
        return chip
    }

    private fun renderEmptyOrErrorState(state: MainUiState) {
        val showEmpty = !state.isLoading && state.filteredStudents.isEmpty()
        binding.emptyState.visibility = if (showEmpty) View.VISIBLE else View.GONE
        if (!showEmpty) return

        when {
            state.errorMessage != null -> {
                binding.tvEmptyTitle.text = state.errorMessage
                binding.tvEmptySubtitle.setText(R.string.error_network_generic)
                binding.btnEmptyAction.setText(R.string.action_retry)
                binding.btnEmptyAction.visibility = View.VISIBLE
                binding.btnEmptyAction.setOnClickListener { viewModel.loadStudents() }
            }
            state.hasActiveFilter -> {
                binding.tvEmptyTitle.setText(R.string.empty_title_no_match)
                binding.tvEmptySubtitle.setText(R.string.empty_subtitle_no_match)
                binding.btnEmptyAction.setText(R.string.action_clear_filters)
                binding.btnEmptyAction.visibility = View.VISIBLE
                binding.btnEmptyAction.setOnClickListener {
                    binding.etSearch.setText("")
                    viewModel.clearFilters()
                }
            }
            else -> {
                binding.tvEmptyTitle.setText(R.string.empty_title_no_data)
                binding.tvEmptySubtitle.setText(R.string.empty_subtitle_no_data)
                binding.btnEmptyAction.visibility = View.GONE
            }
        }
    }

    private fun openEditForm(student: Student) {
        val intent = Intent(this, StudentFormActivity::class.java).apply {
            putExtra(StudentFormActivity.EXTRA_ID, student.id)
            putExtra(StudentFormActivity.EXTRA_NIM, student.nim)
            putExtra(StudentFormActivity.EXTRA_NAME, student.name)
            putExtra(StudentFormActivity.EXTRA_MAJOR, student.major)
            putExtra(StudentFormActivity.EXTRA_ADDRESS, student.address)
            putExtra(StudentFormActivity.EXTRA_PHOTO_URL, student.photoUrl)
        }
        formLauncher.launch(intent)
    }

    private fun navigateToLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
}
