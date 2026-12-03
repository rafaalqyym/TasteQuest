package com.example.tastequest.ui.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.example.tastequest.R
import com.example.tastequest.data.TasteServiceLocator
import com.example.tastequest.databinding.DialogProfilePhotoPickerBinding
import com.example.tastequest.databinding.FragmentProfileBinding
import com.example.tastequest.ui.viewmodel.CollectionUiState
import com.example.tastequest.ui.viewmodel.FoodCollectionViewModel
import com.example.tastequest.util.ImageHelper
import com.example.tastequest.util.MotionUtils
import com.example.tastequest.util.NotificationHelper
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.io.File
import java.util.Locale

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: FoodCollectionViewModel by activityViewModels()
    private var hasAnimatedInitial = false
    private var currentAccountName = ""
    private var pendingTestNotification = false
    private var pendingCameraFile: File? = null
    private var currentProfilePhotoUrl: String? = null

    private val pickGalleryLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val ctx = context ?: return@registerForActivityResult
            val savedPath = ImageHelper.persistImageFromUri(ctx, uri)
            if (savedPath != null) {
                processAndSaveProfilePhoto(savedPath)
            } else {
                Toast.makeText(ctx, R.string.photo_load_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val requestCameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            openCameraCapture()
        } else {
            context?.let {
                Toast.makeText(it, R.string.camera_permission_denied, Toast.LENGTH_LONG).show()
            }
        }
    }

    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        val ctx = context
        if (success && file != null && ctx != null) {
            val savedPath = ImageHelper.persistImageFromFile(ctx, file)
            file.delete()
            if (savedPath != null) {
                processAndSaveProfilePhoto(savedPath)
            } else {
                Toast.makeText(ctx, R.string.photo_camera_failed, Toast.LENGTH_SHORT).show()
            }
        } else {
            file?.delete()
        }
        pendingCameraFile = null
    }

    private val requestNotificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val ctx = context ?: return@registerForActivityResult
        val b = _binding ?: return@registerForActivityResult
        if (granted) {
            if (pendingTestNotification) {
                pendingTestNotification = false
                NotificationHelper.showReminderNotification(ctx)
            } else {
                TasteServiceLocator.getSessionManager(ctx).isDailyReminderEnabled = true
                NotificationHelper.scheduleDailyReminder(ctx)
                Toast.makeText(ctx, R.string.reminder_enabled_toast, Toast.LENGTH_SHORT).show()
            }
        } else {
            pendingTestNotification = false
            TasteServiceLocator.getSessionManager(ctx).isDailyReminderEnabled = false
            b.profileReminderSwitch.isChecked = false
            Toast.makeText(ctx, R.string.notification_permission_denied, Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        MotionUtils.applyPressScaleEffect(binding.profileAvatarContainer, targetScale = 0.94f, withHaptic = true)
        MotionUtils.applyPressScaleEffect(binding.profileEditNameButton, targetScale = 0.96f, withHaptic = true)
        MotionUtils.applyPressScaleEffect(binding.profileSignOutButton, targetScale = 0.96f, withHaptic = true)
        MotionUtils.applyPressScaleEffect(binding.profileTestNotificationButton, targetScale = 0.96f, withHaptic = true)

        binding.profileAvatarContainer.setOnClickListener {
            MotionUtils.hapticTap(it)
            MotionUtils.bounceView(it, maxScale = 1.08f)
            showProfilePhotoPickerDialog()
        }
        binding.profileEditNameButton.setOnClickListener { showEditNameDialog() }
        binding.profileSignOutButton.setOnClickListener { confirmSignOut() }

        setupPreferences()
        observeProfileData()
    }

    private fun setupPreferences() {
        val ctx = requireContext()
        val session = TasteServiceLocator.getSessionManager(ctx)

        binding.profileDarkModeSwitch.setOnCheckedChangeListener(null)
        binding.profileDarkModeSwitch.isChecked = session.isDarkModeEnabled
        binding.profileDarkModeSwitch.setOnCheckedChangeListener { buttonView, isChecked ->
            MotionUtils.hapticTap(buttonView)
            if (session.isDarkModeEnabled != isChecked) {
                session.isDarkModeEnabled = isChecked
            }
        }

        binding.profileReminderSwitch.setOnCheckedChangeListener(null)
        binding.profileReminderSwitch.isChecked = session.isDailyReminderEnabled
        binding.profileReminderSwitch.setOnCheckedChangeListener { buttonView, isChecked ->
            MotionUtils.hapticTap(buttonView)
            if (isChecked) {
                if (NotificationHelper.hasNotificationPermission(ctx)) {
                    session.isDailyReminderEnabled = true
                    NotificationHelper.scheduleDailyReminder(ctx)
                    Toast.makeText(ctx, R.string.reminder_enabled_toast, Toast.LENGTH_SHORT).show()
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pendingTestNotification = false
                    requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                session.isDailyReminderEnabled = false
                NotificationHelper.cancelDailyReminder(ctx)
                Toast.makeText(ctx, R.string.reminder_disabled_toast, Toast.LENGTH_SHORT).show()
            }
        }

        binding.profileTestNotificationButton.setOnClickListener {
            if (NotificationHelper.hasNotificationPermission(ctx)) {
                MotionUtils.hapticConfirm(it)
                NotificationHelper.showReminderNotification(ctx)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pendingTestNotification = true
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun observeProfileData() {
        viewModel.collectionState.observe(viewLifecycleOwner) { state ->
            val b = _binding ?: return@observe
            if (state !is CollectionUiState.Content) return@observe

            currentAccountName = state.accountName
            currentProfilePhotoUrl = state.profilePhotoUrl
            val entries = state.entries

            b.profileName.text = state.accountName
            b.profileEmail.text = state.userEmail

            val photoUrl = state.profilePhotoUrl
            if (!photoUrl.isNullOrBlank()) {
                b.profileAvatarImage.visibility = View.VISIBLE
                b.profileAvatarInitial.visibility = View.GONE
                ImageHelper.loadFoodPhoto(photoUrl, b.profileAvatarImage, reqSize = 240)
            } else {
                b.profileAvatarImage.visibility = View.GONE
                b.profileAvatarInitial.visibility = View.VISIBLE
                b.profileAvatarInitial.text =
                    state.accountName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "T"
            }

            if (!hasAnimatedInitial) {
                hasAnimatedInitial = true
                MotionUtils.staggerChildren(
                    b.profileContentContainer,
                    startDelay = 40L,
                    staggerMs = 50L,
                    duration = 420L,
                    distance = 28f
                )
                MotionUtils.scaleInBounce(b.profileAvatarContainer, delay = 100L, duration = 480L)
                MotionUtils.animateCounter(b.profileTotalNotes, entries.size, duration = 650L)
                if (entries.isEmpty()) {
                    b.profileAvgRating.text = "—"
                } else {
                    MotionUtils.animateFloatCounter(
                        b.profileAvgRating,
                        state.stats.averageRating.toFloat(),
                        prefix = "★ ",
                        duration = 700L
                    )
                }
            } else {
                b.profileTotalNotes.text = entries.size.toString()
                b.profileAvgRating.text = if (entries.isEmpty()) {
                    "—"
                } else {
                    String.format(Locale.US, "★ %.1f", state.stats.averageRating)
                }
            }
        }
    }

    private fun showProfilePhotoPickerDialog() {
        val ctx = context ?: return
        val dialog = BottomSheetDialog(ctx)
        val dialogBinding = DialogProfilePhotoPickerBinding.inflate(layoutInflater)
        dialog.setContentView(dialogBinding.root)

        if (!currentProfilePhotoUrl.isNullOrBlank()) {
            dialogBinding.btnOptionRemovePhoto.visibility = View.VISIBLE
        } else {
            dialogBinding.btnOptionRemovePhoto.visibility = View.GONE
        }

        dialogBinding.btnOptionCamera.setOnClickListener {
            dialog.dismiss()
            checkCameraPermissionAndCapture()
        }

        dialogBinding.btnOptionGallery.setOnClickListener {
            dialog.dismiss()
            pickGalleryLauncher.launch("image/*")
        }

        dialogBinding.btnOptionRemovePhoto.setOnClickListener {
            dialog.dismiss()
            viewModel.updateProfilePhoto(null) { ok ->
                if (ok && _binding != null) {
                    Toast.makeText(ctx, "Foto profil dihapus", Toast.LENGTH_SHORT).show()
                    MotionUtils.bounceView(binding.profileAvatarContainer, maxScale = 1.08f)
                    MotionUtils.hapticConfirm(binding.profileAvatarContainer)
                }
            }
        }

        dialog.show()
    }

    private fun checkCameraPermissionAndCapture() {
        val ctx = requireContext()
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            openCameraCapture()
        } else {
            requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun openCameraCapture() {
        val ctx = context ?: return
        val (file, uri) = ImageHelper.createCameraTempFile(ctx)
        pendingCameraFile = file
        takePictureLauncher.launch(uri)
    }

    private fun processAndSaveProfilePhoto(savedPath: String) {
        val ctx = context ?: return
        val session = TasteServiceLocator.getSessionManager(ctx)
        val userId = session.currentUserId.orEmpty()

        Toast.makeText(ctx, "Mengunggah foto profil...", Toast.LENGTH_SHORT).show()
        ImageHelper.uploadPhotoToFirebaseStorage(savedPath, userId) { cloudUrl ->
            val finalUrl = cloudUrl ?: savedPath
            activity?.runOnUiThread {
                viewModel.updateProfilePhoto(finalUrl) { ok ->
                    if (ok && _binding != null) {
                        Toast.makeText(ctx, "Foto profil berhasil diperbarui!", Toast.LENGTH_SHORT).show()
                        MotionUtils.bounceView(binding.profileAvatarContainer, maxScale = 1.08f)
                        MotionUtils.hapticConfirm(binding.profileAvatarContainer)
                    }
                }
            }
        }
    }

    private fun showEditNameDialog() {
        val ctx = requireContext()
        val padding = (20 * resources.displayMetrics.density).toInt()
        val container = FrameLayout(ctx).apply { setPadding(padding, padding / 2, padding, 0) }
        val inputLayout = TextInputLayout(ctx).apply {
            hint = getString(R.string.full_name_hint)
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
        }
        val editText = TextInputEditText(ctx).apply {
            setText(currentAccountName)
            setSelection(currentAccountName.length)
        }
        inputLayout.addView(editText)
        container.addView(inputLayout)

        MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.edit_name_title)
            .setView(container)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                val newName = editText.text?.toString().orEmpty().trim()
                if (newName.isNotEmpty()) {
                    viewModel.updateAccountName(newName) { ok ->
                        if (ok && _binding != null) {
                            MotionUtils.bounceView(binding.profileName, maxScale = 1.08f)
                            MotionUtils.hapticConfirm(binding.profileName)
                        }
                    }
                } else {
                    Toast.makeText(ctx, R.string.profile_name_empty, Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun confirmSignOut() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.sign_out_confirm_title)
            .setMessage(R.string.sign_out_confirm_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.sign_out) { _, _ ->
                (activity as? MainHost)?.signOut()
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
