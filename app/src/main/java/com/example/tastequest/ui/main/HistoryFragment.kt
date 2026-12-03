package com.example.tastequest.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.appcompat.widget.SearchView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.example.tastequest.R
import com.example.tastequest.databinding.FragmentHistoryBinding
import com.example.tastequest.model.FoodCategories
import com.example.tastequest.model.FoodEntry
import com.example.tastequest.model.SortMode
import com.example.tastequest.ui.food.FoodAdapter
import com.example.tastequest.ui.viewmodel.CollectionUiState
import com.example.tastequest.ui.viewmodel.FoodCollectionViewModel
import com.example.tastequest.util.MotionUtils
import com.google.android.material.chip.Chip

class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!
    private val viewModel: FoodCollectionViewModel by activityViewModels()
    private lateinit var adapter: FoodAdapter

    private var hasAnimatedInitial = false
    private var totalEntryCount = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = FoodAdapter { entry, sharedView ->
            (activity as? MainHost)?.openFoodDetail(entry.id, sharedView)
        }
        binding.historyRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.historyRecyclerView.adapter = adapter

        MotionUtils.applyPressScaleEffect(binding.historySortButton, targetScale = 0.94f, withHaptic = true)
        MotionUtils.applyPressScaleEffect(binding.historyRetryButton, targetScale = 0.95f, withHaptic = true)

        binding.historyRetryButton.setOnClickListener {
            viewModel.loadEntries(showLoading = true)
        }

        setupCategoryChips()
        setupSortButton()
        setupSearch()
        observeState()
    }

    private fun setupCategoryChips() {
        binding.historyCategoryChips.removeAllViews()
        val ctx = requireContext()
        val selectedCategory = viewModel.selectedCategory
        FoodCategories.FILTER_ITEMS.forEach { category ->
            val chip = Chip(
                ctx,
                null,
                com.google.android.material.R.attr.chipStyle
            ).apply {
                id = View.generateViewId()
                text = category
                isCheckable = true
                isCheckedIconVisible = false
                setChipBackgroundColorResource(R.color.chip_bg_selector)
                setTextColor(resources.getColorStateList(R.color.chip_text_selector, ctx.theme))
                chipStrokeWidth = resources.displayMetrics.density
                setChipStrokeColorResource(R.color.border_medium)
                isChecked = category == selectedCategory
                setOnClickListener {
                    MotionUtils.hapticTap(this)
                    MotionUtils.bounceView(this, maxScale = 1.15f)
                    viewModel.selectedCategory = category
                }
            }
            binding.historyCategoryChips.addView(chip)
        }
    }

    private fun setupSortButton() {
        updateSortLabel(animate = false)
        binding.historySortButton.setOnClickListener {
            MotionUtils.bounceView(it, maxScale = 1.10f)
            val nextMode = if (viewModel.sortMode == SortMode.LATEST) {
                SortMode.HIGHEST_RATING
            } else {
                SortMode.LATEST
            }
            viewModel.sortMode = nextMode
            updateSortLabel(animate = true)
        }
    }

    private fun updateSortLabel(animate: Boolean) {
        val label = getString(
            if (viewModel.sortMode == SortMode.LATEST) R.string.sort_latest else R.string.sort_highest
        )
        if (animate) {
            MotionUtils.crossfadeText(binding.historySortButton, label)
        } else {
            binding.historySortButton.text = label
        }
    }

    private fun setupSearch() {
        val ctx = requireContext()
        val searchEditText = binding.historySearchView.findViewById<EditText>(
            androidx.appcompat.R.id.search_src_text
        )
        searchEditText?.setTextColor(ContextCompat.getColor(ctx, R.color.dark_cocoa))
        searchEditText?.setHintTextColor(ContextCompat.getColor(ctx, R.color.text_muted))
        searchEditText?.textSize = 14f

        val savedQuery = viewModel.searchQuery
        if (savedQuery.isNotEmpty()) {
            binding.historySearchView.setQuery(savedQuery, false)
        }

        binding.historySearchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                viewModel.searchQuery = query.orEmpty()
                binding.historySearchView.clearFocus()
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                viewModel.searchQuery = newText.orEmpty()
                return true
            }
        })
    }

    private fun observeState() {
        viewModel.collectionState.observe(viewLifecycleOwner) { state ->
            val b = _binding ?: return@observe
            when (state) {
                CollectionUiState.Loading -> {
                    b.historyLoadingView.visibility = View.VISIBLE
                    b.historyErrorCard.visibility = View.GONE
                    b.historyEmptyCard.visibility = View.GONE
                    b.historyRecyclerView.visibility = View.GONE
                }
                CollectionUiState.Error -> {
                    b.historyLoadingView.visibility = View.GONE
                    b.historyErrorCard.visibility = View.VISIBLE
                    b.historyEmptyCard.visibility = View.GONE
                    b.historyRecyclerView.visibility = View.GONE
                }
                is CollectionUiState.Content -> {
                    b.historyLoadingView.visibility = View.GONE
                    b.historyErrorCard.visibility = View.GONE
                    totalEntryCount = state.entries.size
                    viewModel.filteredEntries.value?.let { renderFilteredList(it) }
                }
            }
        }

        viewModel.filteredEntries.observe(viewLifecycleOwner) { filtered ->
            if (viewModel.collectionState.value is CollectionUiState.Content) {
                renderFilteredList(filtered)
            }
        }
    }

    private fun renderFilteredList(filtered: List<FoodEntry>) {
        val b = _binding ?: return
        b.historyCountBadge.text = getString(R.string.history_count_label, filtered.size)

        TransitionManager.beginDelayedTransition(
            b.historyListContainer,
            AutoTransition().apply {
                duration = 220L
                interpolator = MotionUtils.emphasizedDecelerate
            }
        )

        adapter.submitList(filtered) {
            if (!hasAnimatedInitial && filtered.isNotEmpty()) {
                b.historyRecyclerView.scheduleLayoutAnimation()
            }
        }

        val isEmpty = filtered.isEmpty()
        b.historyEmptyCard.visibility = if (isEmpty) View.VISIBLE else View.GONE
        b.historyRecyclerView.visibility = if (isEmpty) View.GONE else View.VISIBLE

        if (isEmpty) {
            if (totalEntryCount == 0) {
                b.historyEmptyTitle.setText(R.string.empty_home_title)
                b.historyEmptySubtitle.setText(R.string.empty_home_subtitle)
            } else {
                b.historyEmptyTitle.setText(R.string.empty_search_title)
                b.historyEmptySubtitle.setText(R.string.empty_search_subtitle)
            }
            MotionUtils.animateBreathing(b.historyEmptyIcon, maxScale = 1.07f, duration = 2000L)
        }

        if (!hasAnimatedInitial) {
            hasAnimatedInitial = true
            MotionUtils.staggerChildren(
                b.historyRoot,
                startDelay = 30L,
                staggerMs = 45L,
                duration = 400L,
                distance = 22f
            )
            if (!isEmpty) {
                b.historyRecyclerView.scheduleLayoutAnimation()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
