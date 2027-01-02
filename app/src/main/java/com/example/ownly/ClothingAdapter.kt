package com.example.ownly

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.ownly.data.ClothingItem
import com.example.ownly.databinding.ItemClothingBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.math.BigDecimal

class ClothingAdapter(
    private val scope: CoroutineScope,
    private val onItemClick: (ClothingItem) -> Unit
) : ListAdapter<ClothingItem, ClothingAdapter.ClothingViewHolder>(ClothingDiff) {

    class ClothingViewHolder(val binding: ItemClothingBinding) :
        RecyclerView.ViewHolder(binding.root) {
        var photoJob: Job? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ClothingViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val binding = ItemClothingBinding.inflate(inflater, parent, false)
        return ClothingViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ClothingViewHolder, position: Int) {
        val item = getItem(position)
        val binding = holder.binding
        holder.photoJob?.cancel()
        holder.photoJob = scope.launch {
            PhotoStorage.showStoredPhoto(binding.itemPhoto, item.photoFileName, crop = true)
        }
        binding.itemName.text = item.name
        binding.itemPrice.text = formatPrice(binding.root.context, item.purchasePriceInMinorUnits)
        binding.root.setOnClickListener { onItemClick(item) }
    }

    override fun onViewRecycled(holder: ClothingViewHolder) {
        holder.photoJob?.cancel()
        PhotoStorage.showPlaceholder(holder.binding.itemPhoto)
        super.onViewRecycled(holder)
    }
}

internal object ClothingDiff : DiffUtil.ItemCallback<ClothingItem>() {
    override fun areItemsTheSame(old: ClothingItem, new: ClothingItem) = old.id == new.id
    override fun areContentsTheSame(old: ClothingItem, new: ClothingItem) = old == new
}

fun formatPrice(context: Context, minorUnits: Long): String {
    val crowns = BigDecimal.valueOf(minorUnits, 2).toPlainString().replace('.', ',')
    return context.getString(R.string.price_czk, crowns)
}
