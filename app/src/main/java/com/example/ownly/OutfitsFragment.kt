package com.example.ownly

import android.database.sqlite.SQLiteException
import android.os.Bundle
import android.text.method.ScrollingMovementMethod
import android.view.View
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.addCallback
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.ownly.data.AppDatabase
import com.example.ownly.data.Outfit
import com.example.ownly.data.OutfitWithItems
import com.example.ownly.databinding.FragmentOutfitsBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class OutfitsFragment : Fragment(R.layout.fragment_outfits) {
    private var viewBinding: FragmentOutfitsBinding? = null
    private val binding get() = requireNotNull(viewBinding)
    private val database by lazy { AppDatabase.getDatabase(requireContext()) }
    private val selectedIds = mutableSetOf<Long>()
    private var currentId: Long? = null
    private var editing = false
    private var outfits = emptyList<OutfitWithItems>()
    private var confirmation: AlertDialog? = null
    private lateinit var backCallback: OnBackPressedCallback

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        viewBinding = FragmentOutfitsBinding.bind(view)
        currentId = savedInstanceState?.getLong("outfitId")?.takeIf { it != 0L }
        editing = savedInstanceState?.getBoolean("editing") == true
        selectedIds.clear()
        savedInstanceState?.getLongArray("selectedIds")?.let { selectedIds.addAll(it.toList()) }

        val scope = viewLifecycleOwner.lifecycleScope
        val outfitAdapter = OutfitAdapter(scope) { selected ->
            currentId = selected.outfit.id
            showScreen()
        }
        val form = binding.editor
        val selectionAdapter = OutfitItemsAdapter(scope, selectedIds) {
            form.selectionError.isVisible = false
        }
        val detailAdapter = OutfitItemsAdapter(scope)
        binding.outfitList.layoutManager = LinearLayoutManager(requireContext())
        binding.outfitList.adapter = outfitAdapter
        form.clothingList.layoutManager = LinearLayoutManager(requireContext())
        form.clothingList.adapter = selectionAdapter
        binding.detail.items.layoutManager = LinearLayoutManager(requireContext())
        binding.detail.items.adapter = detailAdapter
        binding.outfitsTitle.movementMethod = ScrollingMovementMethod.getInstance()

        ViewCompat.setOnApplyWindowInsetsListener(view) { root, insets ->
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())
            val position = IntArray(2)
            root.getLocationInWindow(position)
            val spaceBelow = root.rootView.height - position[1] - root.height
            val overlap = (keyboard.bottom - spaceBelow).coerceAtLeast(0)
            form.root.updatePadding(bottom = overlap)
            val availableHeight = (root.height - overlap) / resources.displayMetrics.density
            binding.outfitsTitle.isVisible = !editing || availableHeight >= 320
            insets
        }

        backCallback = requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            if (binding.editor.save.isEnabled) goBack()
        }
        binding.createOutfit.setOnClickListener { openForm(null) }
        form.outfitName.doAfterTextChanged { form.outfitNameField.error = null }
        form.cancel.setOnClickListener { goBack() }
        form.save.setOnClickListener { saveOutfit() }
        binding.detail.back.setOnClickListener { goBack() }
        showScreen()

        scope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    database.outfitDao().getAllOutfits().collect { result ->
                        outfits = result
                        outfitAdapter.submitList(result)
                        binding.emptyOutfits.isVisible = result.isEmpty()
                        if (currentId != null && result.none { it.outfit.id == currentId }) {
                            currentId = null
                            editing = false
                        }
                        showScreen()
                    }
                }
                launch {
                    database.clothingDao().getAllItems().collect { items ->
                        selectedIds.retainAll(items.map { it.id }.toSet())
                        selectionAdapter.submitList(items)
                        form.selectionLabel.setText(
                            if (items.isEmpty()) R.string.empty_wardrobe else R.string.select_clothing
                        )
                    }
                }
            }
        }
    }

    private fun showScreen() {
        val selected = outfits.firstOrNull { it.outfit.id == currentId }
        if (!editing && binding.editor.root.isVisible) {
            WindowCompat.getInsetsController(requireActivity().window, binding.root)
                .hide(WindowInsetsCompat.Type.ime())
        }
        binding.overview.isVisible = !editing && currentId == null
        binding.editor.root.isVisible = editing
        if (!editing) binding.outfitsTitle.isVisible = true
        binding.detail.root.isVisible = !editing && selected != null
        backCallback.isEnabled = editing || currentId != null
        val title = when {
            editing && currentId == null -> getString(R.string.create_outfit)
            editing -> getString(R.string.edit_outfit)
            selected != null -> selected.outfit.name
            else -> getString(R.string.my_outfits)
        }
        if (binding.outfitsTitle.text.toString() != title) {
            binding.outfitsTitle.text = title
            binding.outfitsTitle.scrollTo(0, 0)
        }
        if (!editing && selected != null) {
            val detail = binding.detail
            detail.outfitDescription.isVisible = !selected.outfit.description.isNullOrBlank()
            detail.outfitDescription.text = selected.outfit.description
            detail.detailHeader.scrollTo(0, 0)
            detail.items.isVisible = selected.items.isNotEmpty()
            detail.emptyOutfit.isVisible = selected.items.isEmpty()
            val total = selected.items.sumOf { it.purchasePriceInMinorUnits }
            detail.totalPrice.text = formatPrice(requireContext(), total)
            (detail.items.adapter as OutfitItemsAdapter).submitList(selected.items)
            detail.edit.setOnClickListener { openForm(selected) }
            detail.delete.setOnClickListener { confirmDelete(selected.outfit) }
        }
    }

    private fun openForm(selected: OutfitWithItems?) {
        val form = binding.editor
        selectedIds.clear()
        selected?.items?.forEach { selectedIds.add(it.id) }
        form.outfitName.setText(selected?.outfit?.name)
        form.description.setText(selected?.outfit?.description)
        form.selectionError.isVisible = false
        form.formHeader.scrollTo(0, 0)
        form.clothingList.adapter?.let { it.notifyItemRangeChanged(0, it.itemCount) }
        form.clothingList.scrollToPosition(0)
        editing = true
        showScreen()
    }

    private fun goBack() {
        if (!editing) currentId = null
        editing = false
        showScreen()
    }

    private fun saveOutfit() {
        val form = binding.editor
        val name = form.outfitName.text.toString().trim()
        form.outfitNameField.error = if (name.isEmpty()) getString(R.string.outfit_name_required) else null
        form.selectionError.isVisible = selectedIds.isEmpty()
        if (name.isEmpty() || selectedIds.isEmpty()) {
            if (name.isEmpty()) form.outfitName.requestFocus()
            else form.formHeader.post { form.formHeader.fullScroll(View.FOCUS_DOWN) }
            return
        }

        val outfit = Outfit(
            id = currentId ?: 0L,
            name = name,
            description = form.description.text.toString().trim().ifEmpty { null }
        )
        val ids = selectedIds.toList()
        writeOutfit {
            if (outfit.id == 0L) database.outfitDao().insertWithItems(outfit, ids)
            else database.outfitDao().updateWithItems(outfit, ids)
        }
    }

    private fun confirmDelete(outfit: Outfit) {
        confirmation = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.delete_outfit)
            .setMessage(getString(R.string.confirm_delete_outfit, outfit.name))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                writeOutfit { database.outfitDao().delete(outfit) }
            }
            .show()
    }

    private fun writeOutfit(operation: suspend () -> Unit) {
        val actions = listOf(
            binding.editor.save, binding.editor.cancel,
            binding.detail.edit, binding.detail.delete, binding.detail.back
        )
        actions.forEach { it.isEnabled = false }
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                operation()
                currentId = null
                editing = false
                showScreen()
            } catch (error: Exception) {
                if (error !is SQLiteException && error !is IllegalStateException) throw error
                Toast.makeText(requireContext(), R.string.outfit_write_failed, Toast.LENGTH_SHORT).show()
            } finally {
                actions.forEach { it.isEnabled = true }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        currentId?.let { outState.putLong("outfitId", it) }
        outState.putBoolean("editing", editing)
        outState.putLongArray("selectedIds", selectedIds.toLongArray())
    }

    override fun onDestroyView() {
        confirmation?.dismiss()
        confirmation = null
        outfits = emptyList()
        viewBinding = null
        super.onDestroyView()
    }
}
