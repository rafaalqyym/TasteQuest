package com.example.tastequest.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityOptionsCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.example.tastequest.MainActivity
import com.example.tastequest.R
import com.example.tastequest.databinding.ActivityAuthBinding
import com.example.tastequest.ui.viewmodel.AuthUiState
import com.example.tastequest.ui.viewmodel.AuthViewModel
import com.example.tastequest.util.MotionUtils

class AuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAuthBinding
    private val viewModel: AuthViewModel by viewModels()
    private var isRegisterMode = false

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (viewModel.isLoggedIn()) {
            openMain()
            return
        }
        overridePendingTransition(R.anim.activity_open_enter, R.anim.activity_open_exit)
        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.authRoot) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        isRegisterMode = savedInstanceState?.getBoolean(KEY_REGISTER_MODE) ?: false
        applyMode(animate = false)

        MotionUtils.applyPressScaleEffect(binding.authSubmit, targetScale = 0.96f, withHaptic = true)
        MotionUtils.applyPressScaleEffect(binding.authToggle, targetScale = 0.96f, withHaptic = true)

        if (savedInstanceState == null) {
            MotionUtils.sequentialReveal(
                listOf(
                    binding.authSubtitle,
                    binding.authEmailLayout,
                    binding.authPasswordLayout,
                    binding.authSubmit,
                    binding.authToggle
                ),
                delayBetween = 55L,
                duration = 380L
            )
        }

        observeAuthState()

        binding.authSubmit.setOnClickListener {
            clearErrors()
            viewModel.submit(
                isRegisterMode = isRegisterMode,
                rawName = binding.authName.text?.toString().orEmpty(),
                rawEmail = binding.authEmail.text?.toString().orEmpty(),
                password = binding.authPassword.text?.toString().orEmpty()
            )
        }
        binding.authToggle.setOnClickListener {
            isRegisterMode = !isRegisterMode
            clearErrors()
            viewModel.clearError()
            applyMode(animate = true)
        }
    }

    private fun observeAuthState() {
        viewModel.uiState.observe(this) { state ->
            val isLoading = state is AuthUiState.Loading
            binding.authLoadingRow.visibility = if (isLoading) View.VISIBLE else View.GONE
            binding.authSubmit.isEnabled = !isLoading
            binding.authToggle.isEnabled = !isLoading
            binding.authName.isEnabled = !isLoading
            binding.authEmail.isEnabled = !isLoading
            binding.authPassword.isEnabled = !isLoading

            when (state) {
                AuthUiState.Idle -> {
                    binding.authErrorCard.visibility = View.GONE
                }
                AuthUiState.Loading -> {
                    binding.authErrorCard.visibility = View.GONE
                }
                AuthUiState.Success -> {
                    MotionUtils.hapticConfirm(binding.authSubmit)
                    openMain()
                }
                is AuthUiState.NameError -> {
                    binding.authNameLayout.error = getString(state.messageRes)
                    MotionUtils.shakeView(binding.authNameLayout)
                    binding.authName.requestFocus()
                }
                is AuthUiState.EmailError -> {
                    binding.authEmailLayout.error = getString(state.messageRes)
                    MotionUtils.shakeView(binding.authEmailLayout)
                    binding.authEmail.requestFocus()
                }
                is AuthUiState.PasswordError -> {
                    binding.authPasswordLayout.error = getString(state.messageRes)
                    MotionUtils.shakeView(binding.authPasswordLayout)
                    binding.authPassword.requestFocus()
                }
                is AuthUiState.BannerError -> {
                    binding.authErrorText.text = getString(state.messageRes)
                    binding.authErrorCard.visibility = View.VISIBLE
                    MotionUtils.shakeView(binding.authErrorCard)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun finish() {
        super.finish()
        overridePendingTransition(R.anim.activity_close_enter, R.anim.activity_close_exit)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_REGISTER_MODE, isRegisterMode)
    }

    private fun applyMode(animate: Boolean) {
        if (animate) {
            TransitionManager.beginDelayedTransition(
                binding.authRoot,
                AutoTransition().apply {
                    duration = 280L
                    interpolator = MotionUtils.emphasizedDecelerate
                }
            )
        }
        binding.authNameLayout.visibility = if (isRegisterMode) View.VISIBLE else View.GONE
        val subtitleText = getString(
            if (isRegisterMode) R.string.auth_welcome_register else R.string.auth_welcome_login
        )
        val submitText = getString(
            if (isRegisterMode) R.string.create_account else R.string.sign_in
        )
        if (animate) {
            MotionUtils.crossfadeText(binding.authSubtitle, subtitleText)
            MotionUtils.crossfadeText(binding.authSubmit, submitText)
        } else {
            binding.authSubtitle.text = subtitleText
            binding.authSubmit.text = submitText
        }
        binding.authToggle.setText(
            if (isRegisterMode) R.string.switch_to_sign_in else R.string.switch_to_sign_up
        )
    }

    private fun clearErrors() {
        binding.authNameLayout.error = null
        binding.authEmailLayout.error = null
        binding.authPasswordLayout.error = null
        binding.authErrorCard.visibility = View.GONE
    }

    private fun openMain() {
        val options = ActivityOptionsCompat.makeCustomAnimation(
            this,
            R.anim.activity_open_enter,
            R.anim.activity_open_exit
        )
        startActivity(Intent(this, MainActivity::class.java), options.toBundle())
        finish()
    }

    companion object {
        private const val KEY_REGISTER_MODE = "register_mode"
    }
}
