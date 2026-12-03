package com.example.tastequest.ui.splash

import android.content.Intent
import android.os.Bundle
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.tastequest.MainActivity
import com.example.tastequest.data.TasteServiceLocator
import com.example.tastequest.databinding.ActivitySplashBinding
import com.example.tastequest.ui.auth.AuthActivity
import com.example.tastequest.util.MotionUtils

class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding
    private var navigated = false

    private val navigateRunnable = Runnable {
        if (!navigated && !isFinishing) {
            navigated = true
            val session = TasteServiceLocator.getSessionManager(this)
            val destination = if (session.isLoggedIn()) {
                MainActivity::class.java
            } else {
                AuthActivity::class.java
            }
            val options = androidx.core.app.ActivityOptionsCompat.makeCustomAnimation(
                this,
                com.example.tastequest.R.anim.activity_open_enter,
                android.R.anim.fade_out
            )
            startActivity(Intent(this, destination), options.toBundle())
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.splashRoot) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        // Start everything invisible
        binding.splashRoot.alpha = 0f

        // Phase 1: Fade in the entire scene
        binding.splashRoot.animate()
            .alpha(1f)
            .setDuration(400L)
            .start()

        // Phase 2: Logo bounce-in with overshoot
        binding.splashLogoCard.scaleX = 0.5f
        binding.splashLogoCard.scaleY = 0.5f
        binding.splashLogoCard.alpha = 0f
        binding.splashLogoCard.animate()
            .scaleX(1.0f)
            .scaleY(1.0f)
            .alpha(1f)
            .setDuration(700L)
            .setStartDelay(200L)
            .setInterpolator(OvershootInterpolator(1.6f))
            .start()

        // Phase 3: Glow ring expands
        binding.splashGlowRing.scaleX = 0.4f
        binding.splashGlowRing.scaleY = 0.4f
        binding.splashGlowRing.alpha = 0f
        binding.splashGlowRing.animate()
            .scaleX(1.0f)
            .scaleY(1.0f)
            .alpha(0.2f)
            .setDuration(900L)
            .setStartDelay(300L)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .start()

        // Phase 4: Title slides up
        MotionUtils.slideUpReveal(binding.splashTitle, delay = 500L, duration = 500L)

        // Phase 5: Tagline slides up
        MotionUtils.slideUpReveal(binding.splashTagline, delay = 650L, duration = 450L)

        // Phase 6: Divider expands
        binding.splashDivider.scaleX = 0f
        binding.splashDivider.alpha = 0f
        binding.splashDivider.animate()
            .scaleX(1f)
            .alpha(1f)
            .setDuration(400L)
            .setStartDelay(800L)
            .start()

        // Phase 7: Subtitle fades in
        MotionUtils.slideUpReveal(binding.splashSubtitle, delay = 900L, duration = 400L, distance = 20f)

        // Phase 8: Bottom branding fades in
        MotionUtils.slideUpReveal(binding.splashBottomBrand, delay = 1050L, duration = 350L, distance = 15f)

        // Navigate after all animations complete
        binding.splashRoot.postDelayed(navigateRunnable, 2200L)
    }

    override fun onDestroy() {
        binding.splashRoot.removeCallbacks(navigateRunnable)
        super.onDestroy()
    }
}
