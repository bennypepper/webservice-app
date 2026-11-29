package io.github.bennypepper.webserviceapp.ui.login

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.github.bennypepper.webserviceapp.R
import io.github.bennypepper.webserviceapp.StudentRegistryApp
import io.github.bennypepper.webserviceapp.data.model.AppMode
import io.github.bennypepper.webserviceapp.data.model.ServerUrlValidator
import io.github.bennypepper.webserviceapp.databinding.ActivityLoginBinding
import io.github.bennypepper.webserviceapp.databinding.DialogServerUrlBinding
import io.github.bennypepper.webserviceapp.ui.common.ThemeHelper
import io.github.bennypepper.webserviceapp.ui.main.MainActivity
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding

    private val app by lazy { application as StudentRegistryApp }
    private val viewModel: LoginViewModel by viewModels {
        LoginViewModel.Factory(app.repository, app.sessionPreferences.appMode)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.setupEdgeToEdge(this)
        super.onCreate(savedInstanceState)

        // Resume active session cleanly without forcing repeated logins.
        if (app.sessionPreferences.isLoggedIn) {
            navigateToMain()
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyWindowInsets()
        ThemeHelper.bindThemeToggleButton(this, binding.btnThemeToggle, app.sessionPreferences)

        setupListeners()
        observeState()
        refreshServerUrlLabel()
    }

    private fun applyWindowInsets() {
        val baseTop = binding.heroBanner.paddingTop
        val baseBottom = binding.loginScroll.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            binding.heroBanner.updatePadding(top = baseTop + bars.top)
            binding.loginScroll.updatePadding(bottom = baseBottom + bars.bottom)
            insets
        }
    }

    private fun setupListeners() {
        val initialCheck = if (viewModel.uiState.value.mode == AppMode.SERVER) {
            R.id.btnModeServer
        } else {
            R.id.btnModeDemo
        }
        binding.modeToggleGroup.check(initialCheck)

        binding.modeToggleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val mode = if (checkedId == R.id.btnModeServer) AppMode.SERVER else AppMode.DEMO
            app.sessionPreferences.appMode = mode
            viewModel.setMode(mode)
        }

        binding.btnEnterDemo.setOnClickListener {
            app.repository.enterDemoMode()
            Toast.makeText(this, R.string.msg_demo_started, Toast.LENGTH_SHORT).show()
            navigateToMain()
        }

        binding.btnLogin.setOnClickListener {
            val user = binding.etUsername.text?.toString().orEmpty()
            val pass = binding.etPassword.text?.toString().orEmpty()
            viewModel.signInToServer(user, pass)
        }

        binding.btnServerSettings.setOnClickListener { showServerUrlDialog() }
        binding.btnConfigureServerInline.setOnClickListener { showServerUrlDialog() }
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    val isServer = state.mode == AppMode.SERVER
                    binding.demoPanel.visibility = if (isServer) View.GONE else View.VISIBLE
                    binding.serverPanel.visibility = if (isServer) View.VISIBLE else View.GONE

                    binding.progressBar.visibility = if (state.isLoading) View.VISIBLE else View.GONE
                    binding.btnLogin.isEnabled = !state.isLoading
                    binding.btnEnterDemo.isEnabled = !state.isLoading

                    state.errorMessage?.let { msg ->
                        val text = if (msg == "EMPTY_CREDENTIALS") {
                            getString(R.string.error_login_required)
                        } else {
                            msg
                        }
                        Toast.makeText(this@LoginActivity, text, Toast.LENGTH_LONG).show()
                        viewModel.clearError()
                    }

                    if (state.loginSucceeded) {
                        Toast.makeText(this@LoginActivity, R.string.msg_login_success, Toast.LENGTH_SHORT).show()
                        navigateToMain()
                    }
                }
            }
        }
    }

    private fun showServerUrlDialog() {
        val dialogBinding = DialogServerUrlBinding.inflate(layoutInflater)
        dialogBinding.etServerUrl.setText(app.sessionPreferences.serverUrl)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_server_title)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.action_save, null)
            .setNegativeButton(R.string.action_cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val raw = dialogBinding.etServerUrl.text?.toString().orEmpty()
                val normalized = ServerUrlValidator.normalizeOrNull(raw)
                if (normalized == null) {
                    dialogBinding.tilServerUrl.error = getString(R.string.error_invalid_server_url)
                } else {
                    dialogBinding.tilServerUrl.error = null
                    app.sessionPreferences.serverUrl = normalized
                    refreshServerUrlLabel()
                    Toast.makeText(this, R.string.server_url_saved, Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                }
            }
        }
        dialog.show()
    }

    private fun refreshServerUrlLabel() {
        binding.tvServerUrl.text = getString(R.string.server_url_label, app.sessionPreferences.serverUrl)
    }

    private fun navigateToMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
