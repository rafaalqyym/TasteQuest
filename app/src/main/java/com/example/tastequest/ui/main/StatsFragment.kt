package com.example.tastequest.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.tastequest.R
import com.example.tastequest.databinding.FragmentStatsBinding
import com.example.tastequest.databinding.ItemCategoryStatBinding
import com.example.tastequest.ui.food.FoodAdapter
import com.example.tastequest.ui.viewmodel.CollectionUiState
import com.example.tastequest.ui.viewmodel.FoodCollectionViewModel
import com.example.tastequest.util.MotionUtils
import com.example.tastequest.util.TasteUtils
import java.util.Locale

class StatsFragment : Fragment() {

    private var _binding: FragmentStatsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: FoodCollectionViewModel by activityViewModels()
    private lateinit var topRatedAdapter: FoodAdapter
    private var hasAnimatedInitial = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentStatsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        topRatedAdapter = FoodAdapter { entry, sharedView ->
            (activity as? MainHost)?.openFoodDetail(entry.id, sharedView)
        }
        binding.statsTopRatedList.layoutManager = LinearLayoutManager(requireContext())
        binding.statsTopRatedList.adapter = topRatedAdapter

        MotionUtils.applyPressScaleEffect(binding.statsRetryButton, targetScale = 0.95f, withHaptic = true)
        binding.statsRetryButton.setOnClickListener {
            viewModel.loadEntries(showLoading = true)
        }

        observeStats()
    }

    private fun observeStats() {
        viewModel.collectionState.observe(viewLifecycleOwner) { state ->
            val b = _binding ?: return@observe
            val ctx = context ?: return@observe
            when (state) {
                CollectionUiState.Loading -> {
                    b.statsLoadingView.visibility = View.VISIBLE
                    b.statsErrorCard.visibility = View.GONE
                    b.statsHeroCard.visibility = View.GONE
                    b.statsSecondaryRow.visibility = View.GONE
                    b.statsBreakdownCard.visibility = View.GONE
                    b.statsTopHeader.visibility = View.GONE
                    b.statsTopRatedList.visibility = View.GONE
                    b.statsEmptyText.visibility = View.GONE
                }
                CollectionUiState.Error -> {
                    b.statsLoadingView.visibility = View.GONE
                    b.statsErrorCard.visibility = View.VISIBLE
                    b.statsHeroCard.visibility = View.GONE
                    b.statsSecondaryRow.visibility = View.GONE
                    b.statsBreakdownCard.visibility = View.GONE
                    b.statsTopHeader.visibility = View.GONE
                    b.statsTopRatedList.visibility = View.GONE
                    b.statsEmptyText.visibility = View.GONE
                }
                is CollectionUiState.Content -> {
                    b.statsLoadingView.visibility = View.GONE
                    b.statsErrorCard.visibility = View.GONE
                    b.statsHeroCard.visibility = View.VISIBLE
                    b.statsSecondaryRow.visibility = View.VISIBLE
                    b.statsTopHeader.visibility = View.VISIBLE

                    val stats = state.stats
                    val zeroRupiah = getString(R.string.stats_zero_rupiah)

                    if (!hasAnimatedInitial && stats.totalCount > 0) {
                        MotionUtils.animateCounter(b.statsTotalCount, stats.totalCount, duration = 700L)
                        MotionUtils.animateFloatCounter(
                            b.statsAvgRating,
                            stats.averageRating.toFloat(),
                            prefix = "★ ",
                            duration = 750L
                        )
                        MotionUtils.animateRupiahCounter(
                            b.statsTotalSpent,
                            stats.totalSpent,
                            formatter = { amount -> TasteUtils.formatRupiah(amount, zeroRupiah) },
                            duration = 800L
                        )
                    } else {
                        b.statsTotalCount.text = stats.totalCount.toString()
                        b.statsAvgRating.text = if (stats.totalCount == 0) {
                            "—"
                        } else {
                            String.format(Locale.US, "★ %.1f", stats.averageRating)
                        }
                        b.statsTotalSpent.text = TasteUtils.formatRupiah(stats.totalSpent, zeroRupiah)
                    }

                    b.statsFavoriteCategory.text = stats.favoriteCategory
                        ?: getString(R.string.stats_none_yet)

                    b.statsBreakdownContainer.removeAllViews()
                    if (stats.categoryBreakdown.isEmpty()) {
                        b.statsBreakdownCard.visibility = View.GONE
                        b.statsEmptyText.visibility = View.VISIBLE
                        b.statsTopRatedList.visibility = View.GONE
                    } else {
                        b.statsBreakdownCard.visibility = View.VISIBLE
                        b.statsEmptyText.visibility = View.GONE
                        b.statsTopRatedList.visibility = View.VISIBLE

                        val inflater = LayoutInflater.from(ctx)
                        stats.categoryBreakdown.forEachIndexed { index, catStat ->
                            val rowBinding = ItemCategoryStatBinding.inflate(
                                inflater,
                                b.statsBreakdownContainer,
                                false
                            )
                            rowBinding.categoryName.text = catStat.category
                            rowBinding.categorySummary.text = getString(
                                R.string.stats_category_summary_format,
                                catStat.count,
                                catStat.averageRating
                            )
                            val progress = (catStat.averageRating / 5f * 100f)
                                .toInt()
                                .coerceIn(0, 100)

                            val indicatorColor = when (catStat.category) {
                                "Makanan" -> R.color.terracotta
                                "Minuman" -> R.color.olive_green
                                "Camilan" -> R.color.mustard_gold
                                "Dessert" -> R.color.cat_dessert_text
                                else -> R.color.text_secondary
                            }
                            rowBinding.categoryProgress.setIndicatorColor(
                                ContextCompat.getColor(ctx, indicatorColor)
                            )

                            b.statsBreakdownContainer.addView(rowBinding.root)
                            MotionUtils.animateProgress(
                                rowBinding.categoryProgress,
                                progress,
                                delay = 140L + (index * 70L),
                                duration = 700L
                            )
                        }
                        b.statsTopRatedList.scheduleLayoutAnimation()
                    }

                    topRatedAdapter.submitList(stats.topRated)

                    if (!hasAnimatedInitial) {
                        hasAnimatedInitial = true
                        MotionUtils.staggerChildren(
                            b.statsContentContainer,
                            startDelay = 40L,
                            staggerMs = 50L,
                            duration = 420L,
                            distance = 28f
                        )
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
