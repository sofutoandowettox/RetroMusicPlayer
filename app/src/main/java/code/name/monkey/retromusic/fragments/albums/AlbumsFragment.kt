/*
 * Copyright (c) 2020 Hemanth Savarla.
 *
 * Licensed under the GNU General Public License v3
 *
 * This is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or (at your option) any later version.
 *
 * This software is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 */
package code.name.monkey.retromusic.fragments.albums

import android.os.Bundle
import android.view.*
import androidx.core.os.bundleOf
import androidx.navigation.fragment.FragmentNavigatorExtras
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import code.name.monkey.retromusic.EXTRA_ALBUM_ID
import code.name.monkey.retromusic.FOLDER_ALBUM
import code.name.monkey.retromusic.model.Album
import code.name.monkey.retromusic.model.Song
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import android.widget.Toast
import code.name.monkey.retromusic.R
import code.name.monkey.retromusic.adapter.album.AlbumAdapter
import code.name.monkey.retromusic.extensions.setUpMediaRouteButton
import code.name.monkey.retromusic.fragments.GridStyle
import code.name.monkey.retromusic.fragments.ReloadType
import code.name.monkey.retromusic.fragments.base.AbsRecyclerViewCustomGridSizeFragment
import code.name.monkey.retromusic.helper.MusicPlayerRemote
import code.name.monkey.retromusic.interfaces.IAlbumClickListener
import code.name.monkey.retromusic.service.MusicService
import code.name.monkey.retromusic.util.PreferenceUtil
import code.name.monkey.retromusic.util.RetroUtil

class AlbumsFragment : AbsRecyclerViewCustomGridSizeFragment<AlbumAdapter, GridLayoutManager>(),
    IAlbumClickListener {

    private var grouping: Job? = null
    private val gridKey get() = "grid_${PreferenceUtil.albumsByFolder}"
    private var drag: ItemTouchHelper? = null
    private var arranging = false
    private var moved = false

    private fun arrange(enabled: Boolean) {
        adapter?.actionMode?.finish()
        arranging = enabled
        adapter?.arranging = enabled
        if (enabled) {
            grouping?.cancel()
            Toast.makeText(requireContext(), R.string.arrange_hint, Toast.LENGTH_LONG).show()
        } else {
            persistMoves()
            reloadAlbums()
        }
        requireActivity().invalidateOptionsMenu()
    }

    private fun persistMoves() {
        if (!moved) return
        adapter?.let { AlbumOrder.savePositions(it.dataSet, PreferenceUtil.albumsByFolder) }
        moved = false
    }

    private val dragCallback = object : ItemTouchHelper.SimpleCallback(
        ItemTouchHelper.UP or ItemTouchHelper.DOWN or ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT, 0
    ) {
        override fun isLongPressDragEnabled() = arranging
        override fun onSwiped(holder: RecyclerView.ViewHolder, direction: Int) = Unit

        override fun onMove(list: RecyclerView, source: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
            val current = adapter ?: return false
            val from = source.bindingAdapterPosition
            val to = target.bindingAdapterPosition
            if (!arranging || from !in current.dataSet.indices || to !in current.dataSet.indices) return false
            current.dataSet = current.dataSet.toMutableList().apply { add(to, removeAt(from)) }
            current.notifyItemMoved(from, to)
            moved = true
            return true
        }

        override fun clearView(list: RecyclerView, holder: RecyclerView.ViewHolder) {
            super.clearView(list, holder)
            persistMoves()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        drag = ItemTouchHelper(dragCallback).also { it.attachToRecyclerView(recyclerView) }
        libraryViewModel.getAlbums().observe(viewLifecycleOwner) {
            if (!PreferenceUtil.albumsByFolder) displayAlbums(it)
        }
        libraryViewModel.getSongs().observe(viewLifecycleOwner) {
            if (PreferenceUtil.albumsByFolder) showFolders(it)
        }
    }

    private fun showFolders(songs: List<Song>) = displayAlbums(emptyList(), songs)

    private fun displayAlbums(tagged: List<Album>, songs: List<Song>? = null) {
        if (arranging) return
        grouping?.cancel()
        val order = AlbumOrder.read(gridKey)
        grouping = viewLifecycleOwner.lifecycleScope.launch {
            val sorted = withContext(Dispatchers.Default) {
                val albums = songs?.groupBy { it.data.substringBeforeLast('/', "") }
                    ?.filterKeys { it.isNotEmpty() }
                    ?.map { (path, tracks) -> Album(-2L - tracks.minOf { it.id }, tracks, path) }
                    ?: tagged
                order.albums(albums, songs != null)
            }
            adapter?.swapDataSet(sorted)
        }
    }

    override fun onDestroyView() {
        persistMoves()
        drag?.attachToRecyclerView(null)
        drag = null
        arranging = false
        super.onDestroyView()
    }

    override val titleRes: Int
        get() = R.string.albums

    override val emptyMessage: Int
        get() = R.string.no_albums

    override val isShuffleVisible: Boolean
        get() = true

    override fun onShuffleClicked() {
        adapter?.dataSet?.takeIf { it.isNotEmpty() }?.let {
            MusicPlayerRemote.setShuffleMode(MusicService.SHUFFLE_MODE_NONE)
            MusicPlayerRemote.openQueue(
                queue = it.shuffled().flatMap { album -> album.songs },
                startPosition = 0,
                startPlaying = true
            )
        }
    }

    override fun createLayoutManager(): GridLayoutManager {
        return GridLayoutManager(requireActivity(), getGridSize())
    }

    override fun createAdapter(): AlbumAdapter {
        val dataSet = if (adapter == null) ArrayList() else adapter!!.dataSet
        return AlbumAdapter(
            requireActivity(),
            dataSet,
            itemLayoutRes(),
            this
        )
    }

    override fun setGridSize(gridSize: Int) {
        layoutManager?.spanCount = gridSize
        adapter?.notifyDataSetChanged()
    }

    override fun loadSortOrder(): String {
        return PreferenceUtil.albumSortOrder
    }

    override fun saveSortOrder(sortOrder: String) {
        PreferenceUtil.albumSortOrder = sortOrder
    }

    override fun loadGridSize(): Int {
        return PreferenceUtil.albumGridSize
    }

    override fun saveGridSize(gridColumns: Int) {
        PreferenceUtil.albumGridSize = gridColumns
    }

    override fun loadGridSizeLand(): Int {
        return PreferenceUtil.albumGridSizeLand
    }

    override fun saveGridSizeLand(gridColumns: Int) {
        PreferenceUtil.albumGridSizeLand = gridColumns
    }

    override fun setSortOrder(sortOrder: String) {
        if (PreferenceUtil.albumsByFolder) showFolders(libraryViewModel.getSongs().value.orEmpty())
        else libraryViewModel.forceReload(ReloadType.Albums)
    }

    override fun loadLayoutRes(): Int {
        return PreferenceUtil.albumGridStyle.layoutResId
    }

    override fun saveLayoutRes(layoutRes: Int) {
        PreferenceUtil.albumGridStyle = GridStyle.values().first { gridStyle ->
            gridStyle.layoutResId == layoutRes
        }
    }

    companion object {
        fun newInstance(): AlbumsFragment {
            return AlbumsFragment()
        }
    }

    override fun onAlbumClick(albumId: Long, view: View) {
        if (PreferenceUtil.albumsByFolder) {
            val path = adapter?.dataSet?.firstOrNull { it.id == albumId }?.folderPath ?: return
            findNavController().navigate(
                R.id.detailListFragment,
                bundleOf("type" to FOLDER_ALBUM, "folderPath" to path, "coverKey" to albumId.toString()),
                null, FragmentNavigatorExtras(view to albumId.toString())
            )
            return
        }
        findNavController().navigate(
            R.id.albumDetailsFragment,
            bundleOf(EXTRA_ALBUM_ID to albumId),
            null,
            FragmentNavigatorExtras(
                view to albumId.toString()
            )
        )
        reenterTransition = null
    }

    override fun onCreateMenu(menu: Menu, inflater: MenuInflater) {
        super.onCreateMenu(menu, inflater)
        menu.add(Menu.NONE, R.id.arrange_albums, Menu.NONE,
            if (arranging) R.string.done else R.string.arrange_albums
        ).setShowAsAction(if (arranging) MenuItem.SHOW_AS_ACTION_ALWAYS else MenuItem.SHOW_AS_ACTION_NEVER)
        if (arranging) {
            for (i in 0 until menu.size()) {
                val item = menu.getItem(i)
                item.isVisible = item.itemId == R.id.arrange_albums
            }
            return
        }
        menu.add(Menu.NONE, R.id.group_by_folder, Menu.NONE, R.string.group_by_folder).apply {
            isCheckable = true
            isChecked = PreferenceUtil.albumsByFolder
        }
        val gridSizeItem: MenuItem = menu.findItem(R.id.action_grid_size)
        if (RetroUtil.isLandscape) {
            gridSizeItem.setTitle(R.string.action_grid_size_land)
        }
        setUpGridSizeMenu(gridSizeItem.subMenu!!)
        val layoutItem = menu.findItem(R.id.action_layout_type)
        setupLayoutMenu(layoutItem.subMenu!!)
        AlbumOrder.read(gridKey).populate(menu.findItem(R.id.action_sort_order).subMenu!!, folders = PreferenceUtil.albumsByFolder)
        //Setting up cast button
        requireContext().setUpMediaRouteButton(menu)
    }

    private fun setupLayoutMenu(
        subMenu: SubMenu
    ) {
        when (itemLayoutRes()) {
            R.layout.item_card -> subMenu.findItem(R.id.action_layout_card).isChecked = true
            R.layout.item_grid -> subMenu.findItem(R.id.action_layout_normal).isChecked = true
            R.layout.item_card_color ->
                subMenu.findItem(R.id.action_layout_colored_card).isChecked = true
            R.layout.item_grid_circle ->
                subMenu.findItem(R.id.action_layout_circular).isChecked = true
            R.layout.image -> subMenu.findItem(R.id.action_layout_image).isChecked = true
            R.layout.item_image_gradient ->
                subMenu.findItem(R.id.action_layout_gradient_image).isChecked = true
        }
    }

    private fun setUpGridSizeMenu(
        gridSizeMenu: SubMenu
    ) {
        when (getGridSize()) {
            1 -> gridSizeMenu.findItem(R.id.action_grid_size_1).isChecked =
                true
            2 -> gridSizeMenu.findItem(R.id.action_grid_size_2).isChecked = true
            3 -> gridSizeMenu.findItem(R.id.action_grid_size_3).isChecked = true
            4 -> gridSizeMenu.findItem(R.id.action_grid_size_4).isChecked = true
            5 -> gridSizeMenu.findItem(R.id.action_grid_size_5).isChecked = true
            6 -> gridSizeMenu.findItem(R.id.action_grid_size_6).isChecked = true
            7 -> gridSizeMenu.findItem(R.id.action_grid_size_7).isChecked = true
            8 -> gridSizeMenu.findItem(R.id.action_grid_size_8).isChecked = true
        }
        val gridSize: Int = maxGridSize
        if (gridSize < 8) {
            gridSizeMenu.findItem(R.id.action_grid_size_8).isVisible = false
        }
        if (gridSize < 7) {
            gridSizeMenu.findItem(R.id.action_grid_size_7).isVisible = false
        }
        if (gridSize < 6) {
            gridSizeMenu.findItem(R.id.action_grid_size_6).isVisible = false
        }
        if (gridSize < 5) {
            gridSizeMenu.findItem(R.id.action_grid_size_5).isVisible = false
        }
        if (gridSize < 4) {
            gridSizeMenu.findItem(R.id.action_grid_size_4).isVisible = false
        }
        if (gridSize < 3) {
            gridSizeMenu.findItem(R.id.action_grid_size_3).isVisible = false
        }
    }

    override fun onMenuItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.arrange_albums) {
            arrange(!arranging)
            return true
        }
        AlbumOrder.selected(item)?.let { order ->
            AlbumOrder.save(gridKey, order)
            item.isChecked = true
            reloadAlbums()
            return true
        }
        if (item.itemId == R.id.group_by_folder) {
            adapter?.actionMode?.finish()
            grouping?.cancel()
            PreferenceUtil.albumsByFolder = !PreferenceUtil.albumsByFolder
            adapter?.swapDataSet(emptyList())
            requireActivity().invalidateOptionsMenu()
            reloadAlbums()
            return true
        }
        if (handleGridSizeMenuItem(item)) {
            return true
        }
        if (handleLayoutResType(item)) {
            return true
        }
        return super.onMenuItemSelected(item)
    }

    private fun handleLayoutResType(
        item: MenuItem
    ): Boolean {
        val layoutRes = when (item.itemId) {
            R.id.action_layout_normal -> R.layout.item_grid
            R.id.action_layout_card -> R.layout.item_card
            R.id.action_layout_colored_card -> R.layout.item_card_color
            R.id.action_layout_circular -> R.layout.item_grid_circle
            R.id.action_layout_image -> R.layout.image
            R.id.action_layout_gradient_image -> R.layout.item_image_gradient
            else -> PreferenceUtil.albumGridStyle.layoutResId
        }
        if (layoutRes != PreferenceUtil.albumGridStyle.layoutResId) {
            item.isChecked = true
            setAndSaveLayoutRes(layoutRes)
            return true
        }
        return false
    }

    private fun handleGridSizeMenuItem(
        item: MenuItem
    ): Boolean {
        val gridSize = when (item.itemId) {
            R.id.action_grid_size_1 -> 1
            R.id.action_grid_size_2 -> 2
            R.id.action_grid_size_3 -> 3
            R.id.action_grid_size_4 -> 4
            R.id.action_grid_size_5 -> 5
            R.id.action_grid_size_6 -> 6
            R.id.action_grid_size_7 -> 7
            R.id.action_grid_size_8 -> 8
            else -> 0
        }
        if (gridSize > 0) {
            item.isChecked = true
            setAndSaveGridSize(gridSize)
            return true
        }
        return false
    }

    override fun onResume() {
        super.onResume()
        reloadAlbums()
    }

    override fun onMediaStoreChanged() {
        reloadAlbums()
    }

    private fun reloadAlbums() {
        libraryViewModel.forceReload(if (PreferenceUtil.albumsByFolder) ReloadType.Songs else ReloadType.Albums)
    }

    override fun onPause() {
        persistMoves()
        super.onPause()
        adapter?.actionMode?.finish()
    }
}
