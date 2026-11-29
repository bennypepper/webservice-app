package io.github.bennypepper.webserviceapp.ui.form

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumptech.glide.Glide
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.github.bennypepper.webserviceapp.R
import io.github.bennypepper.webserviceapp.StudentRegistryApp
import io.github.bennypepper.webserviceapp.data.model.StudentInitials
import io.github.bennypepper.webserviceapp.data.model.ValidationError
import io.github.bennypepper.webserviceapp.databinding.ActivityStudentFormBinding
import io.github.bennypepper.webserviceapp.ui.common.ThemeHelper
import io.github.bennypepper.webserviceapp.ui.login.LoginActivity
import kotlinx.coroutines.launch

class StudentFormActivity : AppCompatActivity() {

    private lateinit var binding: ActivityStudentFormBinding

    private val app by lazy { application as StudentRegistryApp }
    private val viewModel: StudentFormViewModel by viewModels {
        StudentFormViewModel.Factory(app.repository)
    }

    private var editingId: Long? = null
    private var existingPhotoUrl: String = ""
    private var pickedPhotoUri: Uri? = null
    private var removeExistingPhoto: Boolean = false

    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedPhotoUri = uri
            removeExistingPhoto = false
            renderPhotoPreview()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.setupEdgeToEdge(this)
        super.onCreate(savedInstanceState)

        binding = ActivityStudentFormBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyWindowInsets()
        setupMajorSuggestions()
        populateInitialState()
        setupListeners()
        observeState()
    }

    private fun applyWindowInsets() {
        val baseHeaderTop = binding.formHeader.paddingTop
        val baseScrollBottom = binding.formScroll.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.formRoot) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            binding.formHeader.updatePadding(top = baseHeaderTop + bars.top)
            binding.formScroll.updatePadding(bottom = baseScrollBottom + bars.bottom)
            insets
        }
    }

    private fun setupMajorSuggestions() {
        val majors = resources.getStringArray(R.array.major_suggestions)
        val adapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, majors)
        binding.etMajor.setAdapter(adapter)
    }

    private fun populateInitialState() {
        val idExtra = intent.getLongExtra(EXTRA_ID, -1L)
        if (idExtra > 0L) {
            editingId = idExtra
            binding.tvFormTitle.setText(R.string.form_title_edit)
            binding.tvFormSubtitle.setText(R.string.form_subtitle_edit)
            binding.btnSave.setText(R.string.action_update_student)
            binding.btnDelete.visibility = View.VISIBLE

            binding.etNim.setText(intent.getStringExtra(EXTRA_NIM).orEmpty())
            binding.etName.setText(intent.getStringExtra(EXTRA_NAME).orEmpty())
            binding.etMajor.setText(intent.getStringExtra(EXTRA_MAJOR).orEmpty(), false)
            binding.etAddress.setText(intent.getStringExtra(EXTRA_ADDRESS).orEmpty())
            existingPhotoUrl = intent.getStringExtra(EXTRA_PHOTO_URL).orEmpty()
        } else {
            editingId = null
            binding.tvFormTitle.setText(R.string.form_title_add)
            binding.tvFormSubtitle.setText(R.string.form_subtitle_add)
            binding.btnSave.setText(R.string.action_save_student)
            binding.btnDelete.visibility = View.GONE
        }

        updateInitialsPreview(binding.etName.text?.toString().orEmpty())
        renderPhotoPreview()
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener { finish() }
        binding.btnCancel.setOnClickListener { finish() }

        binding.etName.doAfterTextChanged { text ->
            binding.tilName.error = null
            updateInitialsPreview(text?.toString().orEmpty())
        }
        binding.etNim.doAfterTextChanged { binding.tilNim.error = null }
        binding.etMajor.doAfterTextChanged { binding.tilMajor.error = null }
        binding.etAddress.doAfterTextChanged { binding.tilAddress.error = null }

        binding.btnChoosePhoto.setOnClickListener {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        binding.btnRemovePhoto.setOnClickListener {
            pickedPhotoUri = null
            removeExistingPhoto = true
            renderPhotoPreview()
        }

        binding.btnSave.setOnClickListener {
            viewModel.saveStudent(
                editingId = editingId,
                nim = binding.etNim.text?.toString().orEmpty(),
                name = binding.etName.text?.toString().orEmpty(),
                major = binding.etMajor.text?.toString().orEmpty(),
                address = binding.etAddress.text?.toString().orEmpty(),
                pickedPhotoUri = pickedPhotoUri,
                removeExistingPhoto = removeExistingPhoto
            )
        }

        binding.btnDelete.setOnClickListener {
            val id = editingId ?: return@setOnClickListener
            val name = binding.etName.text?.toString().orEmpty().ifBlank { "-" }
            val nim = binding.etNim.text?.toString().orEmpty().ifBlank { "-" }
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_delete_title)
                .setMessage(getString(R.string.dialog_delete_message, name, nim))
                .setPositiveButton(R.string.action_delete_student) { _, _ ->
                    viewModel.deleteStudent(id)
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
                        Toast.makeText(this@StudentFormActivity, R.string.msg_session_expired, Toast.LENGTH_LONG).show()
                        val intent = Intent(this@StudentFormActivity, LoginActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                        startActivity(intent)
                        finish()
                        return@collect
                    }

                    binding.progressBar.visibility = if (state.isSubmitting) View.VISIBLE else View.GONE
                    binding.btnSave.isEnabled = !state.isSubmitting
                    binding.btnDelete.isEnabled = !state.isSubmitting
                    binding.btnChoosePhoto.isEnabled = !state.isSubmitting

                    binding.tilNim.error = when {
                        state.isDuplicateNim -> getString(R.string.error_duplicate_nim)
                        state.validation.nimError == ValidationError.NIM_REQUIRED -> getString(R.string.error_nim_required)
                        state.validation.nimError == ValidationError.NIM_INVALID -> getString(R.string.error_nim_invalid)
                        else -> null
                    }
                    binding.tilName.error = when (state.validation.nameError) {
                        ValidationError.NAME_REQUIRED -> getString(R.string.error_name_required)
                        ValidationError.NAME_TOO_LONG -> getString(R.string.error_name_too_long)
                        else -> null
                    }
                    binding.tilMajor.error = when (state.validation.majorError) {
                        ValidationError.MAJOR_REQUIRED -> getString(R.string.error_major_required)
                        ValidationError.MAJOR_TOO_LONG -> getString(R.string.error_major_too_long)
                        else -> null
                    }
                    binding.tilAddress.error = when (state.validation.addressError) {
                        ValidationError.ADDRESS_REQUIRED -> getString(R.string.error_address_required)
                        ValidationError.ADDRESS_TOO_LONG -> getString(R.string.error_address_too_long)
                        else -> null
                    }

                    state.errorMessage?.let { msg ->
                        if (!state.isDuplicateNim) {
                            Toast.makeText(this@StudentFormActivity, msg, Toast.LENGTH_LONG).show()
                        }
                        viewModel.clearTransientError()
                    }

                    state.successType?.let { type ->
                        val msgRes = when (type) {
                            FormSuccessType.ADDED -> R.string.msg_student_added
                            FormSuccessType.UPDATED -> R.string.msg_student_updated
                            FormSuccessType.DELETED -> R.string.msg_student_deleted
                        }
                        Toast.makeText(this@StudentFormActivity, msgRes, Toast.LENGTH_SHORT).show()
                        setResult(RESULT_OK)
                        finish()
                    }
                }
            }
        }
    }

    private fun updateInitialsPreview(name: String) {
        binding.tvPhotoInitials.text = StudentInitials.fromName(name)
    }

    private fun renderPhotoPreview() {
        val activeSource: Any? = when {
            pickedPhotoUri != null -> pickedPhotoUri
            !removeExistingPhoto && existingPhotoUrl.isNotBlank() -> existingPhotoUrl
            else -> null
        }

        if (activeSource != null) {
            binding.ivPhotoPreview.visibility = View.VISIBLE
            binding.tvPhotoInitials.visibility = View.INVISIBLE
            binding.btnChoosePhoto.setText(R.string.action_change_photo)
            binding.btnRemovePhoto.visibility = View.VISIBLE
            Glide.with(this)
                .load(activeSource)
                .centerCrop()
                .into(binding.ivPhotoPreview)
        } else {
            Glide.with(this).clear(binding.ivPhotoPreview)
            binding.ivPhotoPreview.visibility = View.GONE
            binding.tvPhotoInitials.visibility = View.VISIBLE
            binding.btnChoosePhoto.setText(R.string.action_choose_photo)
            binding.btnRemovePhoto.visibility = View.GONE
        }
    }

    companion object {
        const val EXTRA_ID = "extra_id"
        const val EXTRA_NIM = "extra_nim"
        const val EXTRA_NAME = "extra_name"
        const val EXTRA_MAJOR = "extra_major"
        const val EXTRA_ADDRESS = "extra_address"
        const val EXTRA_PHOTO_URL = "extra_photo_url"
    }
}
