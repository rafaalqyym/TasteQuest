package com.example.tastequest

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityOptionsCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.example.tastequest.data.TasteServiceLocator
import com.example.tastequest.databinding.ActivityMainBinding
import com.example.tastequest.ui.auth.AuthActivity
import com.example.tastequest.ui.food.FoodDetailActivity
import com.example.tastequest.ui.food.FoodEditorActivity
import com.example.tastequest.ui.main.HistoryFragment
import com.example.tastequest.ui.main.HomeFragment
import com.example.tastequest.ui.main.MainHost
import com.example.tastequest.ui.main.ProfileFragment
import com.example.tastequest.ui.main.StatsFragment
import com.example.tastequest.ui.viewmodel.FoodCollectionViewModel
import com.example.tastequest.util.MotionUtils

class MainActivity : AppCompatActivity(), MainHost {

    private lateinit var binding: ActivityMainBinding
    private val session by lazy { TasteServiceLocator.getSessionManager(this) }
    private val collectionViewModel: FoodCollectionViewModel by viewModels()
    private var selectedNavId: Int = R.id.nav_home

    private val entryActivityLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            collectionViewModel.loadEntries(showLoading = false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!session.isLoggedIn()) {
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        MotionUtils.applyPressScaleEffect(binding.addFoodButton, targetScale = 0.94f, withHaptic = true)
        binding.addFoodButton.setOnClickListener {
            MotionUtils.bounceView(binding.addFoodButton, maxScale = 1.05f, duration = 180L)
            openNewFoodEditor()
        }

        MotionUtils.applyPressScaleEffect(binding.mainEmblemCard, targetScale = 0.92f, withHaptic = true)
        binding.mainEmblemCard.setOnClickListener {
            binding.mainEmblemIcon.animate()
                .rotationBy(360f)
                .setDuration(550L)
                .setInterpolator(MotionUtils.emphasizedDecelerate)
                .start()
        }

        selectedNavId = savedInstanceState?.getInt(KEY_SELECTED_TAB) ?: R.id.nav_home

        binding.bottomNavigation.setOnItemSelectedListener { item ->
            if (selectedNavId != item.itemId) {
                val previousId = selectedNavId
                selectedNavId = item.itemId
                MotionUtils.hapticTap(binding.bottomNavigation)
                showTab(item.itemId, previousId)
                binding.bottomNavigation.findViewById<View>(item.itemId)?.let { itemView ->
                    MotionUtils.bounceView(itemView, maxScale = 1.08f, duration = 200L)
                }
            }
            true
        }

        if (savedInstanceState == null) {
            binding.bottomNavigation.selectedItemId = R.id.nav_home
            showTab(R.id.nav_home, null)
            MotionUtils.slideUpReveal(binding.mainAppBar, delay = 40L, duration = 380L, distance = 20f)
        } else {
            binding.bottomNavigation.selectedItemId = selectedNavId
        }
    }

    override fun onResume() {
        super.onResume()
        if (session.isLoggedIn()) {
            collectionViewModel.loadEntries(showLoading = false)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_SELECTED_TAB, selectedNavId)
    }

    private fun tabOrder(navId: Int): Int = when (navId) {
        R.id.nav_home -> 0
        R.id.nav_history -> 1
        R.id.nav_stats -> 2
        R.id.nav_profile -> 3
        else -> 0
    }

    private fun showTab(navId: Int, previousNavId: Int?) {
        val tag = "tab_$navId"
        val fm = supportFragmentManager
        val transaction = fm.beginTransaction()
            .setReorderingAllowed(true)

        if (previousNavId != null) {
            val movingForward = tabOrder(navId) >= tabOrder(previousNavId)
            if (movingForward) {
                transaction.setCustomAnimations(
                    R.anim.tab_slide_left_enter,
                    R.anim.tab_slide_left_exit
                )
            } else {
                transaction.setCustomAnimations(
                    R.anim.tab_slide_right_enter,
                    R.anim.tab_slide_right_exit
                )
            }
        } else {
            transaction.setCustomAnimations(
                R.anim.activity_open_enter,
                R.anim.activity_open_exit
            )
        }

        val targetFragment = fm.findFragmentByTag(tag)
        fm.fragments
            .filter { it.isVisible && it !== targetFragment }
            .forEach(transaction::hide)

        if (targetFragment != null) {
            transaction.show(targetFragment)
        } else {
            val newFragment: Fragment = when (navId) {
                R.id.nav_history -> HistoryFragment()
                R.id.nav_stats -> StatsFragment()
                R.id.nav_profile -> ProfileFragment()
                else -> HomeFragment()
            }
            transaction.add(R.id.fragmentContainer, newFragment, tag)
        }
        transaction.commitAllowingStateLoss()
    }

    override fun openNewFoodEditor() {
        val intent = FoodEditorActivity.createIntent(this)
        val options = ActivityOptionsCompat.makeCustomAnimation(
            this,
            R.anim.modal_slide_up_enter,
            R.anim.modal_slide_up_exit
        )
        entryActivityLauncher.launch(intent, options)
    }

    override fun openFoodDetail(entryId: Long, sharedView: View?) {
        val intent = FoodDetailActivity.createIntent(this, entryId)
        if (sharedView != null && ViewCompat.getTransitionName(sharedView) != null) {
            val options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                this,
                sharedView,
                ViewCompat.getTransitionName(sharedView)!!
            )
            entryActivityLauncher.launch(intent, options)
        } else {
            val options = ActivityOptionsCompat.makeCustomAnimation(
                this,
                R.anim.activity_open_enter,
                R.anim.activity_open_exit
            )
            entryActivityLauncher.launch(intent, options)
        }
    }

    override fun navigateToHistory() {
        selectedNavId = R.id.nav_history
        binding.bottomNavigation.selectedItemId = R.id.nav_history
    }

    override fun signOut() {
        session.clear()
        val intent = Intent(this, AuthActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val options = ActivityOptionsCompat.makeCustomAnimation(
            this,
            R.anim.activity_open_enter,
            R.anim.activity_close_exit
        )
        startActivity(intent, options.toBundle())
        finish()
    }

    companion object {
        private const val KEY_SELECTED_TAB = "selected_tab"
    }
}
