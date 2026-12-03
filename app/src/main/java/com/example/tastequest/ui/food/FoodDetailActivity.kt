package com.example.tastequest.ui.food

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.transition.ChangeBounds
import android.transition.ChangeImageTransform
import android.transition.ChangeTransform
import android.transition.TransitionSet
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityOptionsCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.tastequest.R
import com.example.tastequest.data.TasteServiceLocator
import com.example.tastequest.databinding.ActivityFoodDetailBinding
import com.example.tastequest.model.FoodEntry
import com.example.tastequest.util.ImageHelper
import com.example.tastequest.util.MotionUtils
import com.example.tastequest.util.TasteUtils
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Locale

class FoodDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFoodDetailBinding
    private val repository by lazy { TasteServiceLocator.getRepository(this) }
    private val session by lazy { TasteServiceLocator.getSessionManager(this) }
    private var entryId: Long = 0L
    private var currentEntry: FoodEntry? = null
    private var hasAnimatedEntrance = false

    private val detailStars: List<ImageView> by lazy {
        listOf(
            binding.detailStar1,
            binding.detailStar2,
            binding.detailStar3,
            binding.detailStar4,
            binding.detailStar5
        )
    }

    private val editLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            setResult(RESULT_OK)
            bindEntry(animateDetails = true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Configure smooth shared element transition
        window.sharedElementEnterTransition = TransitionSet().apply {
            addTransition(ChangeBounds())
            addTransition(ChangeTransform())
            addTransition(ChangeImageTransform())
            duration = 380L
            interpolator = MotionUtils.emphasizedDecelerate
        }
        window.sharedElementReturnTransition = TransitionSet().apply {
            addTransition(ChangeBounds())
            addTransition(ChangeTransform())
            addTransition(ChangeImageTransform())
            duration = 320L
            interpolator = MotionUtils.emphasizedAccelerate
        }

        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityFoodDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        entryId = intent.getLongExtra(EXTRA_ENTRY_ID, 0L)
        val transitionName = "food_hero_image_$entryId"
        ViewCompat.setTransitionName(binding.detailImage, transitionName)

        // Apply insets cleanly so hero image bleeds behind status bar while controls stay clear
        ViewCompat.setOnApplyWindowInsetsListener(binding.detailRoot) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val topParams = binding.detailTopControls.layoutParams as ViewGroup.MarginLayoutParams
            topParams.topMargin = bars.top
            binding.detailTopControls.layoutParams = topParams

            binding.detailStickyBar.setPadding(
                binding.detailStickyBar.paddingLeft,
                bars.top + (14 * resources.displayMetrics.density).toInt(),
                binding.detailStickyBar.paddingRight,
                binding.detailStickyBar.paddingBottom
            )

            binding.detailBottomBar.setPadding(
                binding.detailBottomBar.paddingLeft,
                binding.detailBottomBar.paddingTop,
                binding.detailBottomBar.paddingRight,
                bars.bottom + (14 * resources.displayMetrics.density).toInt()
            )
            insets
        }

        // Parallax hero + sticky bar reveal
        val triggerOffsetPx = 220f * resources.displayMetrics.density
        MotionUtils.attachParallaxHeader(
            scrollView = binding.detailScrollView,
            heroImage = binding.detailImage,
            heroOverlayGroup = binding.detailHeroBadges,
            stickyBar = binding.detailStickyBar,
            triggerOffsetPx = triggerOffsetPx
        )

        MotionUtils.applyPressScaleEffect(binding.detailBackButton, targetScale = 0.90f, withHaptic = true)
        MotionUtils.applyPressScaleEffect(binding.detailEditButton, targetScale = 0.96f, withHaptic = true)
        MotionUtils.applyPressScaleEffect(binding.detailDeleteButton, targetScale = 0.96f, withHaptic = true)

        binding.detailBackButton.setOnClickListener {
            supportFinishAfterTransition()
        }
        binding.detailEditButton.setOnClickListener {
            currentEntry?.let { entry ->
                val options = ActivityOptionsCompat.makeCustomAnimation(
                    this,
                    R.anim.modal_slide_up_enter,
                    R.anim.modal_slide_up_exit
                )
                editLauncher.launch(FoodEditorActivity.createIntent(this, entry.id), options)
            }
        }
        binding.detailDeleteButton.setOnClickListener { confirmDelete() }

        bindEntry(animateDetails = savedInstanceState == null)
    }

    private fun bindEntry(animateDetails: Boolean) {
        val userId = session.currentUserId.orEmpty()
        val entry = repository.getEntryById(entryId, userId)
        if (entry == null) {
            finish()
            return
        }
        currentEntry = entry
        ImageHelper.loadFoodPhoto(entry.photoUrl, binding.detailImage, reqSize = 1000)

        val (bgColor, textColor) = when (entry.category) {
            "Makanan" -> Pair(R.color.cat_makanan_bg, R.color.cat_makanan_text)
            "Minuman" -> Pair(R.color.cat_minuman_bg, R.color.cat_minuman_text)
            "Camilan" -> Pair(R.color.cat_camilan_bg, R.color.cat_camilan_text)
            "Dessert" -> Pair(R.color.cat_dessert_bg, R.color.cat_dessert_text)
            else -> Pair(R.color.cat_lainnya_bg, R.color.cat_lainnya_text)
        }
        binding.detailCategory.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(this, bgColor)
        )
        binding.detailCategory.setTextColor(ContextCompat.getColor(this, textColor))
        binding.detailCategory.text = entry.category

        binding.detailRating.text = String.format(Locale.US, "%.1f / 5.0", entry.rating.toFloat())
        binding.detailFoodName.text = entry.foodName
        binding.detailStickyTitle.text = entry.foodName
        binding.detailRatingSentiment.text = TasteUtils.ratingDescription(entry.rating)

        val starGold = ContextCompat.getColor(this, R.color.star_gold)
        val starMuted = ContextCompat.getColor(this, R.color.border_medium)
        val filledStars = mutableListOf<ImageView>()
        detailStars.forEachIndexed { index, starView ->
            val filled = index < entry.rating
            starView.setImageResource(
                if (filled) R.drawable.ic_star_filled else R.drawable.ic_star_outline
            )
            starView.imageTintList = ColorStateList.valueOf(if (filled) starGold else starMuted)
            if (filled) filledStars.add(starView)
        }

        binding.detailDate.text = TasteUtils.formatDateDisplay(entry.dateTried)
        binding.detailPlace.text = entry.place.ifBlank { getString(R.string.no_place_recorded) }
        binding.detailPrice.text = TasteUtils.formatRupiah(
            entry.price,
            getString(R.string.no_price_recorded)
        )
        binding.detailNotes.text = entry.notes.ifBlank { getString(R.string.no_notes_yet) }

        if (animateDetails && !hasAnimatedEntrance) {
            hasAnimatedEntrance = true
            MotionUtils.sequentialReveal(
                listOf(
                    binding.detailFoodName,
                    binding.detailStarSection,
                    binding.detailMetaCard,
                    binding.detailNotesCard
                ),
                delayBetween = 70L,
                duration = 420L
            )
            MotionUtils.slideUpReveal(
                binding.detailHeroBadges,
                delay = 80L,
                duration = 380L,
                distance = 24f
            )
            MotionUtils.slideUpReveal(
                binding.detailBottomBar,
                delay = 140L,
                duration = 380L,
                distance = 40f
            )
            binding.detailStarRow.postDelayed({
                MotionUtils.cascadeBounce(filledStars, delayBetween = 45L, maxScale = 1.28f)
            }, 260L)
        } else if (animateDetails) {
            MotionUtils.cascadeBounce(filledStars, delayBetween = 40L, maxScale = 1.25f)
        }
    }

    private fun confirmDelete() {
        val entry = currentEntry ?: return
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_confirm_title)
            .setMessage(getString(R.string.delete_confirm_message, entry.foodName))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete_action, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {
                    val deleted = runCatching {
                        repository.deleteEntry(entry.id, session.currentUserId.orEmpty())
                    }.getOrDefault(false)

                    dialog.dismiss()
                    if (deleted) {
                        MotionUtils.hapticConfirm(binding.detailRoot)
                        setResult(RESULT_OK)
                        finish()
                    } else {
                        Toast.makeText(this, R.string.delete_failed, Toast.LENGTH_SHORT).show()
                    }
                }
        }
        dialog.show()
    }

    companion object {
        private const val EXTRA_ENTRY_ID = "extra_entry_id"

        fun createIntent(context: Context, entryId: Long): Intent =
            Intent(context, FoodDetailActivity::class.java).putExtra(EXTRA_ENTRY_ID, entryId)
    }
}
