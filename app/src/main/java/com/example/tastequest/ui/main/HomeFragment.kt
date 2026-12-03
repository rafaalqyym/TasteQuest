package com.example.tastequest.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.tastequest.R
import com.example.tastequest.databinding.FragmentHomeBinding
import com.example.tastequest.ui.food.FoodAdapter
import com.example.tastequest.ui.viewmodel.CollectionUiState
import com.example.tastequest.ui.viewmodel.FoodCollectionViewModel
import com.example.tastequest.util.ImageHelper
import com.example.tastequest.util.MotionUtils
import com.example.tastequest.util.TasteUtils
import java.util.Locale

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: FoodCollectionViewModel by activityViewModels()
    private lateinit var adapter: FoodAdapter
    private var hasAnimatedInitial = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = FoodAdapter { entry, sharedView ->
            (activity as? MainHost)?.openFoodDetail(entry.id, sharedView)
        }
        binding.homeRecentList.layoutManager = LinearLayoutManager(requireContext())
        binding.homeRecentList.adapter = adapter

        MotionUtils.applyPressScaleEffect(binding.homeSeeAllButton, targetScale = 0.95f, withHaptic = true)
        MotionUtils.applyPressScaleEffect(binding.homeAddFirstButton, targetScale = 0.95f, withHaptic = true)
        MotionUtils.applyPressScaleEffect(binding.homeStatTotalCard, targetScale = 0.96f, withHaptic = true)
        MotionUtils.applyPressScaleEffect(binding.homeStatRatingCard, targetScale = 0.96f, withHaptic = true)
        MotionUtils.applyPressScaleEffect(binding.homeRetryButton, targetScale = 0.95f, withHaptic = true)

        binding.homeStatTotalCard.setOnClickListener {
            (activity as? MainHost)?.navigateToHistory()
        }
        binding.homeStatRatingCard.setOnClickListener {
            MotionUtils.bounceView(binding.homeAvgRating, maxScale = 1.15f)
        }
        binding.homeSeeAllButton.setOnClickListener {
            (activity as? MainHost)?.navigateToHistory()
        }
        binding.homeAddFirstButton.setOnClickListener {
            (activity as? MainHost)?.openNewFoodEditor()
        }
        binding.homeRetryButton.setOnClickListener {
            viewModel.loadEntries(showLoading = true)
        }

        observeCollection()
    }

    private fun observeCollection() {
        viewModel.collectionState.observe(viewLifecycleOwner) { state ->
            val b = _binding ?: return@observe
            when (state) {
                CollectionUiState.Loading -> {
                    b.homeLoadingView.visibility = View.VISIBLE
                    b.homeErrorCard.visibility = View.GONE
                    b.homeFeaturedCard.visibility = View.GONE
                    b.homeRecentHeader.visibility = View.GONE
                    b.homeRecentList.visibility = View.GONE
                    b.homeEmptyCard.visibility = View.GONE
                }
                CollectionUiState.Error -> {
                    b.homeLoadingView.visibility = View.GONE
                    b.homeErrorCard.visibility = View.VISIBLE
                    b.homeFeaturedCard.visibility = View.GONE
                    b.homeRecentHeader.visibility = View.GONE
                    b.homeRecentList.visibility = View.GONE
                    b.homeEmptyCard.visibility = View.GONE
                }
                is CollectionUiState.Content -> {
                    b.homeLoadingView.visibility = View.GONE
                    b.homeErrorCard.visibility = View.GONE
                    b.homeRecentHeader.visibility = View.VISIBLE

                    b.homeGreeting.text = getString(R.string.home_greeting_format, state.accountName)
                    val entries = state.entries
                    val isEmpty = entries.isEmpty()

                    b.homeEmptyCard.visibility = if (isEmpty) View.VISIBLE else View.GONE
                    b.homeRecentList.visibility = if (isEmpty) View.GONE else View.VISIBLE
                    b.homeSeeAllButton.visibility = if (isEmpty) View.GONE else View.VISIBLE

                    if (!isEmpty) {
                        val avg = state.stats.averageRating.toFloat()
                        if (!hasAnimatedInitial) {
                            MotionUtils.animateCounter(b.homeTotalCount, entries.size, duration = 650L)
                            MotionUtils.animateFloatCounter(b.homeAvgRating, avg, prefix = "★ ", duration = 700L)
                        } else {
                            b.homeTotalCount.text = entries.size.toString()
                            b.homeAvgRating.text = String.format(Locale.US, "★ %.1f", avg)
                        }

                        val featured = entries.maxByOrNull { it.rating } ?: entries.first()
                        b.homeFeaturedCard.visibility = View.VISIBLE
                        b.homeFeaturedName.text = featured.foodName
                        b.homeFeaturedCategory.text = featured.category
                        b.homeFeaturedRating.text = String.format(Locale.US, "★ %d.0", featured.rating)
                        b.homeFeaturedPlace.text = featured.place.ifBlank {
                            getString(R.string.no_place_recorded)
                        }
                        b.homeFeaturedPrice.text = TasteUtils.formatRupiah(featured.price, "")
                        b.homeFeaturedPrice.visibility = if (featured.price > 0L) View.VISIBLE else View.GONE

                        ViewCompat.setTransitionName(b.homeFeaturedImage, "food_hero_image_${featured.id}")
                        ImageHelper.loadFoodPhoto(featured.photoUrl, b.homeFeaturedImage, reqSize = 720)
                        MotionUtils.applyPressScaleEffect(b.homeFeaturedCard, targetScale = 0.97f, withHaptic = true)
                        b.homeFeaturedCard.setOnClickListener {
                            (activity as? MainHost)?.openFoodDetail(featured.id, b.homeFeaturedImage)
                        }

                        adapter.submitList(entries.take(4))
                    } else {
                        b.homeTotalCount.text = "0"
                        b.homeAvgRating.text = "—"
                        b.homeFeaturedCard.visibility = View.GONE
                        adapter.submitList(emptyList())
                        MotionUtils.animateBreathing(b.homeEmptyIcon, maxScale = 1.08f, duration = 2000L)
                    }

                    if (!hasAnimatedInitial) {
                        hasAnimatedInitial = true
                        MotionUtils.staggerChildren(
                            b.homeContentContainer,
                            startDelay = 40L,
                            staggerMs = 45L,
                            duration = 420L,
                            distance = 28f
                        )
                        if (!isEmpty) {
                            b.homeRecentList.scheduleLayoutAnimation()
                            MotionUtils.animateBreathing(b.homeFeaturedBadge, maxScale = 1.04f, duration = 2200L)
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
