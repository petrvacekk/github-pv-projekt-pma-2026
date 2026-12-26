package com.example.ownly

import android.database.sqlite.SQLiteException
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SearchView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.widget.doAfterTextChanged
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.ownly.data.AppDatabase
import com.example.ownly.data.ClothingItem
import com.example.ownly.databinding.DialogClothingDetailBinding
import com.example.ownly.databinding.DialogClothingItemBinding
import com.example.ownly.databinding.FragmentWardrobeBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.math.BigDecimal

class WardrobeFragment : Fragment(R.layout.fragment_wardrobe) {
    private val selectedCategory = MutableStateFlow<String?>(null)
    private val searchQuery = MutableStateFlow("")
    private var showingList = false
    private lateinit var categoryLabels: Map<String, Int>
    private lateinit var categoryKeys: List<String>
    private val clothingDao by lazy { AppDatabase.getDatabase(requireContext()).clothingDao() }
    private var itemsJob: Job? = null
    private var activeDialog: AlertDialog? = null
    private var onPhotoSelected: ((Uri) -> Unit)? = null
    private val photoPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onPhotoSelected?.invoke(uri)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentWardrobeBinding.bind(view)
        ViewCompat.setAccessibilityHeading(binding.wardrobeTitle, true)
        val clothingAdapter = ClothingAdapter(viewLifecycleOwner.lifecycleScope) { item ->
            binding.wardrobeControls.searchWardrobe.clearFocus()
            showItemDetail(item)
        }
        binding.clothingList.layoutManager = LinearLayoutManager(requireContext())
        binding.clothingList.adapter = clothingAdapter
        showingList = savedInstanceState?.getBoolean(SHOWING_LIST) ?: false
        selectedCategory.value = savedInstanceState?.getString(SELECTED_CATEGORY)
        searchQuery.value = savedInstanceState?.getString(SEARCH_QUERY).orEmpty()

        val backCallback = requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            showingList = false
            showSelection(binding, clothingAdapter)
            isEnabled = false
        }
        backCallback.isEnabled = showingList
        binding.wardrobeControls.backToCategories.setOnClickListener { backCallback.handleOnBackPressed() }

        val categoryButtons = listOf(
            binding.categoryTShirts to R.string.category_t_shirts,
            binding.categoryPants to R.string.category_pants,
            binding.categoryHoodies to R.string.category_hoodies,
            binding.categoryJackets to R.string.category_jackets,
            binding.categoryShoes to R.string.category_shoes,
            binding.categoryAccessories to R.string.category_accessories
        )
        categoryLabels = categoryButtons.associate { (_, label) ->
            resources.getResourceEntryName(label) to label
        }
        categoryKeys = categoryLabels.keys.toList()

        fun openList(category: String?) {
            showingList = true
            selectedCategory.value = category
            searchQuery.value = ""
            showSelection(binding, clothingAdapter)
            backCallback.isEnabled = true
        }

        binding.allItems.setOnClickListener { openList(null) }
        for ((button, label) in categoryButtons) {
            button.setOnClickListener { openList(resources.getResourceEntryName(label)) }
        }

        binding.wardrobeControls.categoryFilter.adapter = categoryAdapter(R.string.all_categories)
        binding.wardrobeControls.categoryFilter.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                selectedCategory.value = categoryKeys.getOrNull(position - 1)
            }

            override fun onNothingSelected(parent: AdapterView<*>) = Unit
        }
        binding.wardrobeControls.searchWardrobe.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextChange(newText: String): Boolean {
                searchQuery.value = newText
                return true
            }

            override fun onQueryTextSubmit(query: String): Boolean {
                binding.wardrobeControls.searchWardrobe.clearFocus()
                return true
            }
        })
        binding.wardrobeControls.addItem.setOnClickListener {
            binding.wardrobeControls.searchWardrobe.clearFocus()
            showItemForm(selectedCategory.value, item = null)
        }
        showSelection(binding, clothingAdapter)
    }

    private fun categoryAdapter(@StringRes firstLabel: Int): ArrayAdapter<String> {
        val labels = listOf(getString(firstLabel)) + categoryLabels.values.map { getString(it) }
        return ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, labels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(SHOWING_LIST, showingList)
        outState.putString(SELECTED_CATEGORY, selectedCategory.value)
        outState.putString(SEARCH_QUERY, searchQuery.value)
    }

    private fun showSelection(binding: FragmentWardrobeBinding, clothingAdapter: ClothingAdapter) {
        binding.categoryGrid.isVisible = !showingList
        binding.categoryDetail.isVisible = showingList
        binding.wardrobeControls.searchWardrobe.clearFocus()
        itemsJob?.cancel()
        if (!showingList) {
            binding.wardrobeTitle.setText(R.string.my_wardrobe)
            return
        }

        binding.wardrobeControls.categoryFilter.setSelection(categoryKeys.indexOf(selectedCategory.value) + 1)
        binding.wardrobeControls.searchWardrobe.setQuery(searchQuery.value, false)
        clothingAdapter.submitList(emptyList())
        binding.emptyItems.isVisible = false

        itemsJob = viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(searchQuery, selectedCategory) { query, category -> query.trim() to category }
                    .collectLatest { (query, category) ->
                        binding.wardrobeTitle.setText(categoryLabels[category] ?: R.string.all_items)
                        clothingDao.searchItems(query, category).collectLatest { items ->
                            clothingAdapter.submitList(items)
                            if (items.isEmpty()) {
                                val hasItems = query.isNotEmpty() && clothingDao.countItems(category) > 0
                                binding.emptyItems.setText(
                                    if (hasItems) R.string.no_matching_items else R.string.no_items_yet
                                )
                            }
                            binding.emptyItems.isVisible = items.isEmpty()
                        }
                    }
            }
        }
    }

    private fun showItemDetail(item: ClothingItem) {
        val detail = DialogClothingDetailBinding.inflate(layoutInflater)
        ViewCompat.setAccessibilityHeading(detail.itemName, true)
        detail.itemName.text = item.name
        detail.itemCategory.text = categoryLabels[item.category]?.let { getString(it) } ?: item.category
        detail.itemDescription.text = item.description.ifBlank { getString(R.string.no_description) }
        detail.itemPrice.text = formatPrice(requireContext(), item.purchasePriceInMinorUnits)

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setView(detail.root)
            .setPositiveButton(R.string.edit) { _, _ -> showItemForm(item.category, item) }
            .setNeutralButton(R.string.delete) { _, _ -> confirmDelete(item) }
            .setNegativeButton(R.string.close, null)
            .show()
        val photoJob = viewLifecycleOwner.lifecycleScope.launch {
            PhotoStorage.showStoredPhoto(detail.itemPhoto, item.photoFileName)
        }
        styleDeleteButton(dialog, AlertDialog.BUTTON_NEUTRAL)
        trackDialog(dialog) { photoJob.cancel() }
    }

    private fun showItemForm(category: String?, item: ClothingItem?) {
        val form = DialogClothingItemBinding.inflate(layoutInflater)
        if (category == null) {
            form.itemCategory.isVisible = true
            form.itemCategory.adapter = categoryAdapter(R.string.select_category)
            form.itemCategory.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                    if (position > 0) form.categoryError.isVisible = false
                }

                override fun onNothingSelected(parent: AdapterView<*>) = Unit
            }
        }
        form.itemName.doAfterTextChanged { form.nameField.error = null }
        form.itemPrice.doAfterTextChanged { form.priceField.error = null }
        if (item != null) {
            form.itemName.setText(item.name)
            form.itemDescription.setText(item.description)
            form.itemPrice.setText(BigDecimal.valueOf(item.purchasePriceInMinorUnits, 2).toPlainString())
        }

        val builder = MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (item == null) R.string.add_item else R.string.edit_item)
            .setView(form.root)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.save_item, null)
        if (item != null) {
            builder.setNeutralButton(R.string.delete) { _, _ -> confirmDelete(item) }
        }
        val dialog = builder.show()
        val saveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        if (item != null) styleDeleteButton(dialog, AlertDialog.BUTTON_NEUTRAL)
        var storedFileName = item?.photoFileName
        var selectedUri: Uri? = null
        var photoJob = viewLifecycleOwner.lifecycleScope.launch {
            PhotoStorage.showStoredPhoto(form.itemPhoto, storedFileName)
        }

        fun updatePhotoButtons() {
            val hasPhoto = selectedUri != null || storedFileName != null
            form.choosePhoto.setText(if (hasPhoto) R.string.change_photo else R.string.choose_photo)
            form.removePhoto.isVisible = hasPhoto
        }

        updatePhotoButtons()
        form.choosePhoto.setOnClickListener { photoPicker.launch("image/*") }
        onPhotoSelected = { uri ->
            saveButton.isEnabled = false
            form.choosePhoto.isEnabled = false
            form.removePhoto.isEnabled = false
            photoJob?.cancel()
            photoJob = viewLifecycleOwner.lifecycleScope.launch {
                if (PhotoStorage.showPreview(form.itemPhoto, uri)) {
                    selectedUri = uri
                    updatePhotoButtons()
                } else {
                    Toast.makeText(requireContext(), R.string.photo_error, Toast.LENGTH_SHORT).show()
                    if (selectedUri == null) PhotoStorage.showStoredPhoto(form.itemPhoto, storedFileName)
                }
                saveButton.isEnabled = true
                form.choosePhoto.isEnabled = true
                form.removePhoto.isEnabled = true
            }
        }
        form.removePhoto.setOnClickListener {
            photoJob?.cancel()
            selectedUri = null
            storedFileName = null
            PhotoStorage.showPlaceholder(form.itemPhoto)
            updatePhotoButtons()
        }
        trackDialog(dialog) {
            photoJob?.cancel()
            onPhotoSelected = null
        }
        saveButton.setOnClickListener {
            val name = form.itemName.text.toString().trim()
            val price = parsePrice(form.itemPrice.text.toString())
            form.nameField.error = if (name.isBlank()) getString(R.string.item_name_required) else null
            form.priceField.error = if (price == null) getString(R.string.invalid_item_price) else null
            val itemCategory = category ?: categoryKeys.getOrNull(form.itemCategory.selectedItemPosition - 1)
            form.categoryError.isVisible = itemCategory == null
            if (name.isBlank() || price == null || itemCategory == null) return@setOnClickListener

            val editedItem = ClothingItem(
                id = item?.id ?: 0L,
                name = name,
                category = itemCategory,
                description = form.itemDescription.text.toString().trim(),
                purchasePriceInMinorUnits = price,
                photoFileName = storedFileName
            )
            val uri = selectedUri
            writeItem(dialog) {
                saveItem(editedItem, uri, item?.photoFileName)
            }
        }
    }

    private suspend fun saveItem(item: ClothingItem, uri: Uri?, oldFileName: String?) {
        val context = requireContext().applicationContext
        val newFileName = uri?.let { PhotoStorage.save(context, it) }
        val updated = item.copy(photoFileName = newFileName ?: item.photoFileName)
        var written = false
        try {
            if (updated.id == 0L) {
                clothingDao.insert(updated)
            } else if (clothingDao.update(updated) != 1) {
                throw SQLiteException("Item no longer exists")
            }
            written = true
        } finally {
            if (!written) PhotoStorage.delete(context, newFileName)
        }
        if (oldFileName != updated.photoFileName) PhotoStorage.delete(context, oldFileName)
    }

    private fun parsePrice(input: String): Long? {
        val price = input.trim().replace(',', '.')
        if (price.isEmpty()) return 0L
        if (!PRICE_PATTERN.matches(price)) return null
        return try {
            price.toBigDecimal().movePointRight(2).longValueExact()
        } catch (_: ArithmeticException) {
            null
        }
    }

    private fun confirmDelete(item: ClothingItem) {
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.delete_item)
            .setMessage(getString(R.string.confirm_delete_item, item.name))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.delete_item, null)
            .show()
        styleDeleteButton(dialog, AlertDialog.BUTTON_POSITIVE)
        trackDialog(dialog)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            writeItem(dialog) {
                val context = requireContext().applicationContext
                if (clothingDao.delete(item) == 1) PhotoStorage.delete(context, item.photoFileName)
            }
        }
    }

    private fun styleDeleteButton(dialog: AlertDialog, button: Int) {
        val action = dialog.getButton(button)
        val errorColor = ContextCompat.getColor(requireContext(), R.color.ownly_error)
        if (button == AlertDialog.BUTTON_POSITIVE) {
            action.backgroundTintList = android.content.res.ColorStateList.valueOf(errorColor)
            action.setTextColor(ContextCompat.getColor(requireContext(), R.color.ownly_surface))
        } else {
            action.setTextColor(errorColor)
        }
    }

    private fun trackDialog(dialog: AlertDialog, onDismiss: () -> Unit = {}) {
        activeDialog = dialog
        dialog.setOnDismissListener {
            onDismiss()
            if (activeDialog === dialog) activeDialog = null
        }
    }

    private fun writeItem(dialog: AlertDialog, operation: suspend () -> Unit) {
        val buttons = listOf(
            dialog.getButton(AlertDialog.BUTTON_POSITIVE),
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE),
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
        )
        buttons.forEach { it?.isEnabled = false }
        dialog.setCancelable(false)
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                // Finish the file and database changes together even if the view is destroyed.
                withContext(NonCancellable) { operation() }
                ensureActive()
                dialog.dismiss()
            } catch (error: Exception) {
                ensureActive()
                val message = when (error) {
                    is SQLiteException -> R.string.item_write_failed
                    is IOException, is SecurityException, is IllegalArgumentException -> R.string.photo_save_error
                    else -> throw error
                }
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                buttons.forEach { it?.isEnabled = true }
                dialog.setCancelable(true)
            }
        }
    }

    override fun onDestroyView() {
        onPhotoSelected = null
        activeDialog?.dismiss()
        activeDialog = null
        itemsJob = null
        super.onDestroyView()
    }

    private companion object {
        const val SHOWING_LIST = "showing_list"
        const val SEARCH_QUERY = "search_query"
        const val SELECTED_CATEGORY = "selected_category"
        val PRICE_PATTERN = Regex("[0-9]+(?:[.][0-9]{1,2})?")
    }
}
