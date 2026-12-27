package com.example.ownly

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.example.ownly.data.OutfitWithItems
import com.example.ownly.databinding.ItemOutfitBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class OutfitAdapter(
    private val scope: CoroutineScope,
    private val onClick: (OutfitWithItems) -> Unit
) : RecyclerView.Adapter<OutfitAdapter.OutfitViewHolder>() {
    private var outfits = emptyList<OutfitWithItems>()

    class OutfitViewHolder(val binding: ItemOutfitBinding) : RecyclerView.ViewHolder(binding.root) {
        val previews = listOf(binding.preview1, binding.preview2, binding.preview3)
        var photoJob: Job? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OutfitViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return OutfitViewHolder(ItemOutfitBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: OutfitViewHolder, position: Int) {
        val outfit = outfits[position]
        val binding = holder.binding
        val count = outfit.items.size
        binding.outfitName.text = outfit.outfit.name
        binding.itemCount.text = binding.root.resources.getQuantityString(
            R.plurals.category_item_count, count, count
        )
        binding.root.setOnClickListener { onClick(outfit) }

        holder.photoJob?.cancel()
        binding.previews.isVisible = count > 0
        holder.previews.forEachIndexed { index, image ->
            PhotoStorage.showPlaceholder(image)
            image.isVisible = index < count
        }
        val previews = outfit.items.sortedByDescending { it.photoFileName != null }.take(3)
        holder.photoJob = scope.launch {
            for ((image, item) in holder.previews.zip(previews)) {
                PhotoStorage.showStoredPhoto(image, item.photoFileName, crop = true)
                if (item.photoFileName != null) {
                    image.contentDescription = image.context.getString(R.string.outfit_photo, item.name)
                }
            }
        }
    }

    override fun onViewRecycled(holder: OutfitViewHolder) {
        holder.photoJob?.cancel()
        super.onViewRecycled(holder)
    }

    override fun getItemCount() = outfits.size

    fun submitList(values: List<OutfitWithItems>) {
        outfits = values
        notifyDataSetChanged()
    }
}
