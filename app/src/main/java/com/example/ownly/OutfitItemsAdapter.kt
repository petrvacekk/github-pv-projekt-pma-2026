package com.example.ownly

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.example.ownly.data.ClothingItem
import com.example.ownly.databinding.ItemOutfitClothingBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class OutfitItemsAdapter(
    private val scope: CoroutineScope,
    private val selectedIds: MutableSet<Long>? = null,
    private val onSelectionChanged: () -> Unit = {}
) : RecyclerView.Adapter<OutfitItemsAdapter.ItemViewHolder>() {
    private var items = emptyList<ClothingItem>()

    class ItemViewHolder(val binding: ItemOutfitClothingBinding) : RecyclerView.ViewHolder(binding.root) {
        var photoJob: Job? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ItemViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return ItemViewHolder(ItemOutfitClothingBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: ItemViewHolder, position: Int) {
        val item = items[position]
        val binding = holder.binding
        binding.itemName.text = item.name
        holder.photoJob?.cancel()
        PhotoStorage.showPlaceholder(binding.itemPhoto)
        holder.photoJob = scope.launch {
            PhotoStorage.showStoredPhoto(binding.itemPhoto, item.photoFileName, crop = true)
        }

        val checkbox = binding.itemSelected
        checkbox.isVisible = selectedIds != null
        if (selectedIds != null) {
            checkbox.setOnCheckedChangeListener(null)
            checkbox.isChecked = item.id in selectedIds
            binding.root.isActivated = checkbox.isChecked
            checkbox.contentDescription = item.name
            checkbox.setOnCheckedChangeListener { _, checked ->
                binding.root.isActivated = checked
                if (checked) selectedIds.add(item.id) else selectedIds.remove(item.id)
                onSelectionChanged()
            }
            binding.root.setOnClickListener { checkbox.toggle() }
        }
    }

    override fun onViewRecycled(holder: ItemViewHolder) {
        holder.photoJob?.cancel()
        super.onViewRecycled(holder)
    }

    override fun getItemCount() = items.size

    fun submitList(values: List<ClothingItem>) {
        items = values
        notifyDataSetChanged()
    }
}
