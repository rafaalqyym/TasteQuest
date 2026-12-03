package com.example.tastequest.ui.food

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.ImageButton
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.example.tastequest.R
import com.example.tastequest.data.TasteServiceLocator
import com.example.tastequest.databinding.ActivityFoodEditorBinding
import com.example.tastequest.model.FoodCategories
import com.example.tastequest.model.FoodEntry
import com.example.tastequest.util.FoodValidationResult
import com.example.tastequest.util.ImageHelper
import com.example.tastequest.util.MotionUtils
import com.example.tastequest.util.TasteUtils
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class FoodEditorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFoodEditorBinding
    private val repository by lazy { TasteServiceLocator.getRepository(this) }
    private val session by lazy { TasteServiceLocator.getSessionManager(this) }

    private var existingEntry: FoodEntry? = null
    private var selectedPhotoPath: String = ""
    private var selectedRating: Int = 5
    private var selectedCategory: String = FoodCategories.ITEMS.first()
    private var selectedDateIso: String = TasteUtils.todayIsoDate()
    private var pendingCameraFile: File? = null
    private var lastProgress: Int = -1

    private val starButtons: List<ImageButton> by lazy {
        listOf(binding.star1, binding.star2, binding.star3, binding.star4, binding.star5)
    }

    private val pickGalleryLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val savedPath = ImageHelper.persistImageFromUri(this, uri)
            if (savedPath != null) {
                selectedPhotoPath = savedPath
                updatePhotoPreview(animateReveal = true)
            } else {
                Toast.makeText(this, R.string.photo_load_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val requestCameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) openCameraCapture()
        else Toast.makeText(this, R.string.camera_permission_denied, Toast.LENGTH_LONG).show()
    }

    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null) {
            val savedPath = ImageHelper.persistImageFromFile(this, file)
            file.delete()
            if (savedPath != null) {
                selectedPhotoPath = savedPath
                updatePhotoPreview(animateReveal = true)
            } else {
                Toast.makeText(this, R.string.photo_camera_failed, Toast.LENGTH_SHORT).show()
            }
        } else {
            file?.delete()
        }
        pendingCameraFile = null
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overridePendingTransition(R.anim.modal_slide_up_enter, R.anim.modal_slide_up_exit)
        binding = ActivityFoodEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.editorRoot) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val entryId = intent.getLongExtra(EXTRA_ENTRY_ID, 0L)
        val userId = session.currentUserId.orEmpty()
        existingEntry = if (entryId > 0L) repository.getEntryById(entryId, userId) else null

        if (savedInstanceState != null) {
            selectedPhotoPath = savedInstanceState.getString(KEY_PHOTO, "")
            selectedRating = savedInstanceState.getInt(KEY_RATING, 5)
            selectedCategory = savedInstanceState.getString(KEY_CATEGORY, FoodCategories.ITEMS.first())
            selectedDateIso = savedInstanceState.getString(KEY_DATE, TasteUtils.todayIsoDate())
            savedInstanceState.getString(KEY_CAMERA_PATH)?.let { pendingCameraFile = File(it) }
        } else {
            existingEntry?.let { entry ->
                selectedPhotoPath = entry.photoUrl
                selectedRating = entry.rating.coerceIn(1, 5)
                selectedCategory = entry.category
                selectedDateIso = entry.dateTried
                binding.editorFoodName.setText(entry.foodName)
                if (entry.price > 0L) {
                    binding.editorPrice.setText(entry.price.toString())
                }
                binding.editorPlace.setText(entry.place)
                binding.editorNotes.setText(entry.notes)
            }
        }

        binding.editorTitle.setText(
            if (existingEntry == null) R.string.new_note_title else R.string.edit_note_title
        )
        binding.editorBackButton.setOnClickListener { finish() }

        MotionUtils.applyPressScaleEffect(binding.editorBackCard, targetScale = 0.90f, withHaptic = true)
        MotionUtils.applyPressScaleEffect(binding.editorSaveButton, targetScale = 0.97f, withHaptic = true)
        MotionUtils.applyPressScaleEffect(binding.editorGalleryButton, targetScale = 0.96f, withHaptic = true)
        MotionUtils.applyPressScaleEffect(binding.editorCameraButton, targetScale = 0.96f, withHaptic = true)
        MotionUtils.applyPressScaleEffect(binding.editorDateButton, targetScale = 0.98f, withHaptic = true)
        MotionUtils.applyPressScaleEffect(binding.editorPhotoContainer, targetScale = 0.98f, withHaptic = true)

        setupCategoryChips()
        setupStarRating()
        setupDatePicker()
        setupPhotoActions()
        setupCompletionWatchers()
        updatePhotoPreview(animateReveal = false)
        updateCompletionProgress(animate = false)

        if (savedInstanceState == null) {
            MotionUtils.staggerChildren(
                binding.editorFormContainer,
                startDelay = 60L,
                staggerMs = 42L,
                duration = 400L,
                distance = 26f
            )
            MotionUtils.slideUpReveal(
                binding.editorBottomBar,
                delay = 140L,
                duration = 380L,
                distance = 36f
            )
        }

        binding.editorSaveButton.setOnClickListener { saveNote() }
    }

    @Suppress("DEPRECATION")
    override fun finish() {
        super.finish()
        overridePendingTransition(R.anim.modal_slide_down_enter, R.anim.modal_slide_down_exit)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_PHOTO, selectedPhotoPath)
        outState.putInt(KEY_RATING, selectedRating)
        outState.putString(KEY_CATEGORY, selectedCategory)
        outState.putString(KEY_DATE, selectedDateIso)
        pendingCameraFile?.absolutePath?.let { outState.putString(KEY_CAMERA_PATH, it) }
    }

    private fun setupCategoryChips() {
        binding.editorCategoryChips.removeAllViews()
        FoodCategories.ITEMS.forEach { category ->
            val chip = Chip(
                this,
                null,
                com.google.android.material.R.attr.chipStyle
            ).apply {
                id = View.generateViewId()
                text = category
                isCheckable = true
                isCheckedIconVisible = false
                setChipBackgroundColorResource(R.color.chip_bg_selector)
                setTextColor(resources.getColorStateList(R.color.chip_text_selector, theme))
                chipStrokeWidth = resources.displayMetrics.density
                setChipStrokeColorResource(R.color.border_medium)
                isChecked = category == selectedCategory
                setOnClickListener {
                    MotionUtils.hapticTap(this)
                    MotionUtils.bounceView(this, maxScale = 1.15f)
                    selectedCategory = category
                }
            }
            binding.editorCategoryChips.addView(chip)
        }
    }

    private fun setupStarRating() {
        starButtons.forEachIndexed { index, button ->
            val starValue = index + 1
            button.setOnClickListener {
                MotionUtils.hapticTap(button)
                selectedRating = starValue
                renderStars(animateWave = true)
            }
        }
        renderStars(animateWave = false)
    }

    private fun renderStars(animateWave: Boolean) {
        val starGold = ContextCompat.getColor(this, R.color.star_gold)
        val starMuted = ContextCompat.getColor(this, R.color.border_medium)

        val filledStars = mutableListOf<View>()
        starButtons.forEachIndexed { index, button ->
            val isFilled = index < selectedRating
            button.setImageResource(
                if (isFilled) R.drawable.ic_star_filled else R.drawable.ic_star_outline
            )
            button.imageTintList = ColorStateList.valueOf(if (isFilled) starGold else starMuted)
            if (isFilled) filledStars.add(button)
        }

        if (animateWave) {
            MotionUtils.cascadeBounce(filledStars, delayBetween = 36L, maxScale = 1.32f)
        }

        val (pillBg, pillText) = when (selectedRating) {
            1, 2 -> Pair(R.color.danger_soft, R.color.danger)
            3 -> Pair(R.color.olive_green_soft, R.color.olive_green)
            else -> Pair(R.color.mustard_gold_soft, R.color.terracotta_dark)
        }
        binding.editorRatingLabel.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(this, pillBg)
        )
        binding.editorRatingLabel.setTextColor(ContextCompat.getColor(this, pillText))

        val labelText = "$selectedRating/5 • ${TasteUtils.ratingDescription(selectedRating)}"
        if (animateWave) {
            MotionUtils.crossfadeText(binding.editorRatingLabel, labelText)
        } else {
            binding.editorRatingLabel.text = labelText
        }
    }

    private fun setupDatePicker() {
        binding.editorDateButton.text = TasteUtils.formatDateDisplay(selectedDateIso)
        binding.editorDateButton.setOnClickListener {
            val calendar = Calendar.getInstance()
            try {
                SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(selectedDateIso)?.let { date ->
                    calendar.time = date
                }
            } catch (_: Exception) {
            }
            DatePickerDialog(
                this,
                { _, year, month, dayOfMonth ->
                    selectedDateIso = String.format(
                        Locale.ROOT,
                        "%04d-%02d-%02d",
                        year,
                        month + 1,
                        dayOfMonth
                    )
                    MotionUtils.crossfadeText(
                        binding.editorDateButton,
                        TasteUtils.formatDateDisplay(selectedDateIso)
                    )
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            ).show()
        }
    }

    private fun setupPhotoActions() {
        binding.editorPhotoContainer.setOnClickListener {
            showPhotoSourceChooser()
        }
        binding.editorGalleryButton.setOnClickListener {
            pickGalleryLauncher.launch("image/*")
        }
        binding.editorCameraButton.setOnClickListener {
            launchCameraCapture()
        }
        binding.editorRemovePhotoButton.setOnClickListener {
            MotionUtils.hapticTap(it)
            selectedPhotoPath = ""
            updatePhotoPreview(animateReveal = true)
        }
    }

    private fun showPhotoSourceChooser() {
        val options = arrayOf(
            getString(R.string.choose_gallery),
            getString(R.string.take_photo)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.photo_picker_title)
            .setItems(options) { _, which ->
                if (which == 0) {
                    pickGalleryLauncher.launch("image/*")
                } else {
                    launchCameraCapture()
                }
            }
            .show()
    }

    private fun launchCameraCapture() {
        requestCameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
    }

    private fun openCameraCapture() {
        runCatching { ImageHelper.createCameraTempFile(this) }
            .onSuccess { (tempFile, tempUri) ->
                pendingCameraFile = tempFile
                takePictureLauncher.launch(tempUri)
            }
            .onFailure {
                Toast.makeText(this, R.string.camera_unavailable, Toast.LENGTH_SHORT).show()
            }
    }

    private fun updatePhotoPreview(animateReveal: Boolean) {
        val hasPhoto = selectedPhotoPath.isNotBlank()
        ImageHelper.loadFoodPhoto(selectedPhotoPath, binding.editorPhotoPreview, reqSize = 720)

        TransitionManager.beginDelayedTransition(
            binding.editorPhotoCard,
            AutoTransition().apply {
                duration = 240L
                interpolator = MotionUtils.emphasizedDecelerate
            }
        )

        binding.editorPhotoOverlayHint.visibility = if (hasPhoto) View.GONE else View.VISIBLE
        binding.editorRemovePhotoButton.visibility = if (hasPhoto) View.VISIBLE else View.GONE

        val statusText = getString(if (hasPhoto) R.string.photo_selected else R.string.photo_not_selected)
        if (animateReveal) {
            MotionUtils.crossfadeText(binding.editorPhotoStatus, statusText)
            if (hasPhoto) {
                MotionUtils.scaleInBounce(binding.editorPhotoPreview, delay = 0L, duration = 380L)
            }
        } else {
            binding.editorPhotoStatus.text = statusText
        }

        updateCompletionProgress(animate = animateReveal)
    }

    private fun setupCompletionWatchers() {
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                updateCompletionProgress(animate = true)
            }
            override fun afterTextChanged(s: Editable?) = Unit
        }
        binding.editorFoodName.addTextChangedListener(watcher)
        binding.editorPrice.addTextChangedListener(watcher)
        binding.editorPlace.addTextChangedListener(watcher)
        binding.editorNotes.addTextChangedListener(watcher)
    }

    private fun updateCompletionProgress(animate: Boolean) {
        var score = 20 // Base for category + rating + date preselected
        if (binding.editorFoodName.text?.toString()?.trim()?.isNotEmpty() == true) score += 25
        if (selectedPhotoPath.isNotBlank()) score += 20
        if (binding.editorPlace.text?.toString()?.trim()?.isNotEmpty() == true) score += 15
        if (binding.editorPrice.text?.toString()?.trim()?.isNotEmpty() == true) score += 10
        if (binding.editorNotes.text?.toString()?.trim()?.isNotEmpty() == true) score += 10

        val clamped = score.coerceIn(0, 100)
        if (clamped == lastProgress) return
        lastProgress = clamped

        binding.editorCompletionPercent.text = "$clamped%"
        if (animate) {
            binding.editorCompletionProgress.setProgressCompat(clamped, true)
        } else {
            binding.editorCompletionProgress.progress = clamped
        }
    }

    private fun saveNote() {
        binding.editorNameLayout.error = null
        binding.editorPriceLayout.error = null

        val foodName = binding.editorFoodName.text?.toString().orEmpty().trim()
        val priceText = binding.editorPrice.text?.toString().orEmpty().trim()

        when (val validation = TasteUtils.validateFoodInput(foodName, priceText, selectedRating)) {
            is FoodValidationResult.InvalidName -> {
                binding.editorNameLayout.error = validation.message
                MotionUtils.shakeView(binding.editorNameLayout)
                binding.editorScrollView.smoothScrollTo(0, binding.editorNameLayout.top)
                binding.editorFoodName.requestFocus()
                return
            }
            is FoodValidationResult.InvalidPrice -> {
                binding.editorPriceLayout.error = validation.message
                MotionUtils.shakeView(binding.editorPriceLayout)
                binding.editorScrollView.smoothScrollTo(0, binding.editorPriceLayout.top)
                binding.editorPrice.requestFocus()
                return
            }
            is FoodValidationResult.InvalidRating -> {
                MotionUtils.shakeView(binding.editorRatingCard)
                Toast.makeText(this, validation.message, Toast.LENGTH_SHORT).show()
                return
            }
            FoodValidationResult.Valid -> Unit
        }

        MotionUtils.hapticConfirm(binding.editorSaveButton)
        val priceValue = priceText.toLongOrNull() ?: 0L
        val entry = FoodEntry(
            id = existingEntry?.id ?: 0L,
            userId = session.currentUserId.orEmpty(),
            foodName = foodName,
            category = selectedCategory,
            price = priceValue,
            place = binding.editorPlace.text?.toString().orEmpty().trim(),
            rating = selectedRating,
            notes = binding.editorNotes.text?.toString().orEmpty().trim(),
            photoUrl = selectedPhotoPath,
            dateTried = selectedDateIso,
            createdAt = existingEntry?.createdAt ?: System.currentTimeMillis()
        )
        repository.saveEntry(entry)
        setResult(RESULT_OK)
        finish()
    }

    companion object {
        private const val EXTRA_ENTRY_ID = "extra_entry_id"
        private const val KEY_PHOTO = "key_photo"
        private const val KEY_RATING = "key_rating"
        private const val KEY_CATEGORY = "key_category"
        private const val KEY_DATE = "key_date"
        private const val KEY_CAMERA_PATH = "key_camera_path"

        fun createIntent(context: Context, entryId: Long? = null): Intent =
            Intent(context, FoodEditorActivity::class.java).apply {
                if (entryId != null && entryId > 0L) {
                    putExtra(EXTRA_ENTRY_ID, entryId)
                }
            }
    }
}
