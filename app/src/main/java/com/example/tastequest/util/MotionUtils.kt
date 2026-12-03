package com.example.tastequest.util

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import com.google.android.material.progressindicator.LinearProgressIndicator
import java.util.Locale

object MotionUtils {

    val emphasizedDecelerate: PathInterpolator by lazy {
        PathInterpolator(0.05f, 0.7f, 0.1f, 1.0f)
    }

    val emphasizedAccelerate: PathInterpolator by lazy {
        PathInterpolator(0.3f, 0.0f, 0.8f, 0.15f)
    }

    fun hapticTap(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun hapticConfirm(view: View) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(constant)
    }

    /**
     * Gives tactile touch feedback by scaling the view down smoothly when pressed
     * and springing back smoothly upon release or cancel.
     */
    @SuppressLint("ClickableViewAccessibility")
    fun applyPressScaleEffect(view: View, targetScale: Float = 0.96f, withHaptic: Boolean = false) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(targetScale)
                        .scaleY(targetScale)
                        .setDuration(110)
                        .setInterpolator(emphasizedDecelerate)
                        .start()
                    if (withHaptic) {
                        hapticTap(v)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(1.0f)
                        .scaleY(1.0f)
                        .setDuration(220)
                        .setInterpolator(OvershootInterpolator(1.8f))
                        .start()
                }
            }
            false
        }
    }

    /**
     * Performs a lively pop/bounce scale pulse, ideal for star selections,
     * bookmarks, and interactive feedback.
     */
    fun bounceView(view: View, maxScale: Float = 1.28f, duration: Long = 240) {
        view.animate().cancel()
        view.animate()
            .scaleX(maxScale)
            .scaleY(maxScale)
            .setDuration(duration / 2)
            .setInterpolator(emphasizedDecelerate)
            .withEndAction {
                view.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .setDuration((duration * 0.7f).toLong())
                    .setInterpolator(OvershootInterpolator(2.2f))
                    .start()
            }
            .start()
    }

    /**
     * Cascading wave bounce across a sequence of views (e.g., 1..N selected stars).
     */
    fun cascadeBounce(views: List<View>, delayBetween: Long = 38L, maxScale: Float = 1.32f) {
        views.forEachIndexed { index, view ->
            view.postDelayed({
                bounceView(view, maxScale = maxScale, duration = 220L)
            }, index * delayBetween)
        }
    }

    /**
     * Cross-fades or smoothly reveals a view.
     */
    fun revealFadeIn(view: View, duration: Long = 300) {
        view.animate().cancel()
        view.alpha = 0f
        view.visibility = View.VISIBLE
        view.animate()
            .alpha(1f)
            .setDuration(duration)
            .setInterpolator(emphasizedDecelerate)
            .start()
    }

    /**
     * Staggered entrance animation for child views of a container.
     * Each child slides up and fades in with an increasing delay.
     */
    fun staggerChildren(
        parent: ViewGroup,
        startDelay: Long = 40,
        staggerMs: Long = 45,
        duration: Long = 420,
        distance: Float = 28f
    ) {
        var visibleIndex = 0
        for (i in 0 until parent.childCount) {
            val child = parent.getChildAt(i)
            if (child.visibility == View.GONE) continue
            child.animate().cancel()
            child.alpha = 0f
            child.translationY = distance
            child.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(duration)
                .setStartDelay(startDelay + visibleIndex * staggerMs)
                .setInterpolator(emphasizedDecelerate)
                .start()
            visibleIndex++
        }
    }

    /**
     * Slide in from bottom with a smooth emphasized decelerate curve.
     */
    fun slideUpReveal(view: View, delay: Long = 0, duration: Long = 420, distance: Float = 48f) {
        view.animate().cancel()
        view.alpha = 0f
        view.translationY = distance
        view.visibility = View.VISIBLE
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(duration)
            .setStartDelay(delay)
            .setInterpolator(emphasizedDecelerate)
            .start()
    }

    /**
     * Animated counter that smoothly counts up an integer in a TextView.
     */
    fun animateCounter(
        textView: TextView,
        targetValue: Int,
        prefix: String = "",
        suffix: String = "",
        duration: Long = 700
    ) {
        if (targetValue <= 0) {
            textView.text = "$prefix$targetValue$suffix"
            return
        }
        val animator = ValueAnimator.ofInt(0, targetValue)
        animator.duration = duration
        animator.interpolator = emphasizedDecelerate
        animator.addUpdateListener { anim ->
            textView.text = "$prefix${anim.animatedValue}$suffix"
        }
        animator.start()
    }

    /**
     * Animated float counter for ratings (e.g., "★ 4.8").
     */
    fun animateFloatCounter(
        textView: TextView,
        targetValue: Float,
        prefix: String = "",
        suffix: String = "",
        duration: Long = 750L
    ) {
        val animator = ValueAnimator.ofFloat(0f, targetValue)
        animator.duration = duration
        animator.interpolator = emphasizedDecelerate
        animator.addUpdateListener { anim ->
            val value = anim.animatedValue as Float
            textView.text = String.format(Locale.US, "%s%.1f%s", prefix, value, suffix)
        }
        animator.start()
    }

    /**
     * Animated Rupiah counter for total spent.
     */
    fun animateRupiahCounter(
        textView: TextView,
        targetAmount: Long,
        formatter: (Long) -> String,
        duration: Long = 800L
    ) {
        if (targetAmount <= 0L) {
            textView.text = formatter(0L)
            return
        }
        val animator = ValueAnimator.ofFloat(0f, targetAmount.toFloat())
        animator.duration = duration
        animator.interpolator = emphasizedDecelerate
        animator.addUpdateListener { anim ->
            val current = (anim.animatedValue as Float).toLong()
            textView.text = formatter(current)
        }
        animator.start()
    }

    /**
     * Smoothly animates a LinearProgressIndicator from 0 to targetProgress.
     */
    fun animateProgress(
        indicator: LinearProgressIndicator,
        targetProgress: Int,
        delay: Long = 0L,
        duration: Long = 650L
    ) {
        indicator.progress = 0
        val animator = ObjectAnimator.ofInt(indicator, "progress", 0, targetProgress)
        animator.duration = duration
        animator.startDelay = delay
        animator.interpolator = emphasizedDecelerate
        animator.start()
    }

    /**
     * Smoothly crossfades text changes in a TextView.
     */
    fun crossfadeText(textView: TextView, newText: CharSequence, duration: Long = 150L) {
        if (textView.text.toString() == newText.toString()) return
        textView.animate().cancel()
        textView.animate()
            .alpha(0f)
            .translationY(-4f)
            .setDuration(duration / 2)
            .withEndAction {
                textView.text = newText
                textView.translationY = 6f
                textView.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(duration)
                    .setInterpolator(emphasizedDecelerate)
                    .start()
            }
            .start()
    }

    /**
     * Gentle horizontal shake for validation error feedback.
     */
    fun shakeView(view: View) {
        val density = view.resources.displayMetrics.density
        val delta = 8f * density
        val animator = ObjectAnimator.ofFloat(
            view,
            View.TRANSLATION_X,
            0f, -delta, delta, -delta * 0.7f, delta * 0.7f, -delta * 0.3f, 0f
        )
        animator.duration = 420L
        animator.interpolator = AccelerateDecelerateInterpolator()
        animator.start()
    }

    /**
     * Scale-in entrance from a smaller state with overshoot.
     */
    fun scaleInBounce(view: View, delay: Long = 0, duration: Long = 480) {
        view.animate().cancel()
        view.scaleX = 0.78f
        view.scaleY = 0.78f
        view.alpha = 0f
        view.visibility = View.VISIBLE
        view.animate()
            .scaleX(1f)
            .scaleY(1f)
            .alpha(1f)
            .setDuration(duration)
            .setStartDelay(delay)
            .setInterpolator(OvershootInterpolator(1.4f))
            .start()
    }

    /**
     * Premium card elevation animation on touch.
     */
    @SuppressLint("ClickableViewAccessibility")
    fun applyElevationTouchEffect(view: View, normalElevation: Float = 4f, pressedElevation: Float = 12f) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(0.97f)
                        .scaleY(0.97f)
                        .translationZ(pressedElevation)
                        .setDuration(120)
                        .setInterpolator(emphasizedDecelerate)
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .translationZ(normalElevation)
                        .setDuration(220)
                        .setInterpolator(OvershootInterpolator(1.5f))
                        .start()
                }
            }
            false
        }
    }

    /**
     * Shimmer-like pulse effect for empty state illustrations.
     */
    fun pulseForever(view: View, minAlpha: Float = 0.65f, duration: Long = 1600) {
        val pulseAnim = ObjectAnimator.ofFloat(view, View.ALPHA, 1f, minAlpha, 1f)
        pulseAnim.duration = duration
        pulseAnim.repeatCount = ValueAnimator.INFINITE
        pulseAnim.interpolator = AccelerateDecelerateInterpolator()
        pulseAnim.start()
    }

    /**
     * Subtle breathing scale for accent badges or empty illustrations.
     */
    fun animateBreathing(view: View, maxScale: Float = 1.06f, duration: Long = 1800L) {
        val sx = ObjectAnimator.ofFloat(view, View.SCALE_X, 1f, maxScale, 1f).apply {
            repeatCount = ValueAnimator.INFINITE
        }
        val sy = ObjectAnimator.ofFloat(view, View.SCALE_Y, 1f, maxScale, 1f).apply {
            repeatCount = ValueAnimator.INFINITE
        }
        AnimatorSet().apply {
            playTogether(sx, sy)
            this.duration = duration
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    /**
     * Rotate and fade in — for decorative elements.
     */
    fun rotateReveal(view: View, fromDegrees: Float = -15f, delay: Long = 0, duration: Long = 600) {
        view.animate().cancel()
        view.alpha = 0f
        view.rotation = fromDegrees
        view.animate()
            .alpha(1f)
            .rotation(0f)
            .setDuration(duration)
            .setStartDelay(delay)
            .setInterpolator(OvershootInterpolator(1.2f))
            .start()
    }

    /**
     * Sequential reveal for a list of views.
     */
    fun sequentialReveal(views: List<View>, delayBetween: Long = 65, duration: Long = 380) {
        views.forEachIndexed { index, view ->
            slideUpReveal(view, delay = index * delayBetween, duration = duration, distance = 36f)
        }
    }

    /**
     * Parallax hero scroll + smooth sticky header fade-in for NestedScrollView.
     */
    fun attachParallaxHeader(
        scrollView: NestedScrollView,
        heroImage: View,
        heroOverlayGroup: View?,
        stickyBar: View,
        triggerOffsetPx: Float
    ) {
        scrollView.setOnScrollChangeListener(
            NestedScrollView.OnScrollChangeListener { _, _, scrollY, _, _ ->
                val clamped = scrollY.toFloat().coerceAtLeast(0f)
                // Parallax image moves at 42% speed
                heroImage.translationY = clamped * 0.42f
                val progress = (clamped / triggerOffsetPx).coerceIn(0f, 1f)
                heroOverlayGroup?.alpha = 1f - (progress * 1.25f).coerceIn(0f, 1f)

                if (progress > 0.65f) {
                    val barAlpha = ((progress - 0.65f) / 0.35f).coerceIn(0f, 1f)
                    if (stickyBar.visibility != View.VISIBLE) {
                        stickyBar.visibility = View.VISIBLE
                    }
                    stickyBar.alpha = barAlpha
                } else {
                    if (stickyBar.visibility == View.VISIBLE) {
                        stickyBar.alpha = 0f
                        stickyBar.visibility = View.INVISIBLE
                    }
                }
            }
        )
    }
}
