package com.example.tastequest.ui.food

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.tastequest.R
import com.example.tastequest.databinding.ItemFoodEntryBinding
import com.example.tastequest.model.FoodEntry
import com.example.tastequest.util.ImageHelper
import com.example.tastequest.util.MotionUtils
import com.example.tastequest.util.TasteUtils
import java.util.Locale

class FoodAdapter(
    private val onClick: (FoodEntry, View) -> Unit
) : ListAdapter<FoodEntry, FoodAdapter.Holder>(DiffCallback) {

    inner class Holder(private val binding: ItemFoodEntryBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(entry: FoodEntry) {
            val ctx = binding.root.context
            binding.foodName.text = entry.foodName
            binding.foodCategory.text = entry.category

            // Unique transition name per item for silky shared-element navigation
            ViewCompat.setTransitionName(binding.foodImage, "food_hero_image_${entry.id}")

            // Category badge color tinting for editorial personality
            val (bgColor, textColor) = when (entry.category) {
                "Makanan" -> Pair(R.color.cat_makanan_bg, R.color.cat_makanan_text)
                "Minuman" -> Pair(R.color.cat_minuman_bg, R.color.cat_minuman_text)
                "Camilan" -> Pair(R.color.cat_camilan_bg, R.color.cat_camilan_text)
                "Dessert" -> Pair(R.color.cat_dessert_bg, R.color.cat_dessert_text)
                else -> Pair(R.color.cat_lainnya_bg, R.color.cat_lainnya_text)
            }
            binding.foodCategory.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(ctx, bgColor)
            )
            binding.foodCategory.setTextColor(ContextCompat.getColor(ctx, textColor))

            binding.foodPlace.text = entry.place.ifBlank {
                ctx.getString(R.string.no_place_recorded)
            }
            binding.foodRating.text = String.format(Locale.US, "%.1f", entry.rating.toFloat())
            binding.foodDate.text = TasteUtils.formatDateDisplay(entry.dateTried)

            // Price badge
            if (entry.price > 0L) {
                binding.foodPrice.visibility = View.VISIBLE
                binding.foodPrice.text = TasteUtils.formatRupiah(entry.price)
            } else {
                binding.foodPrice.visibility = View.GONE
            }

            // Notes preview snippet
            if (entry.notes.isNotBlank()) {
                binding.foodNotes.visibility = View.VISIBLE
                binding.foodNotes.text = "“${entry.notes.trim()}”"
            } else {
                binding.foodNotes.visibility = View.GONE
            }

            ImageHelper.loadFoodPhoto(entry.photoUrl, binding.foodImage, reqSize = 480)

            MotionUtils.applyPressScaleEffect(binding.foodCard, targetScale = 0.97f, withHaptic = true)
            binding.foodCard.setOnClickListener {
                onClick(entry, binding.foodImage)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemFoodEntryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(getItem(position))
    }

    private object DiffCallback : DiffUtil.ItemCallback<FoodEntry>() {
        override fun areItemsTheSame(oldItem: FoodEntry, newItem: FoodEntry): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: FoodEntry, newItem: FoodEntry): Boolean =
            oldItem == newItem
    }
}
