package app.olauncher.ui

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.core.os.bundleOf
import androidx.navigation.fragment.findNavController
import app.olauncher.R
import app.olauncher.data.AppModel
import app.olauncher.data.Constants
import app.olauncher.data.Folder
import app.olauncher.data.FolderStore
import app.olauncher.helper.dpToPx
import app.olauncher.helper.getUserHandleFromString
import app.olauncher.helper.showChoiceDialog
import app.olauncher.helper.showInputDialog
import app.olauncher.helper.showToast

/** An open folder: its apps listed like the home screen. */
class FolderFragment : ListFragmentBase() {

    private lateinit var store: FolderStore
    private var folderId: String = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        store = FolderStore(requireContext())
        folderId = arguments?.getString(Constants.Key.FOLDER_ID).orEmpty()
        binding.title.setOnLongClickListener {
            showFolderMenu()
            true
        }
    }

    override fun render() {
        val folder = store.get(folderId)
        if (folder == null) {
            findNavController().popBackStack()
            return
        }
        clear()
        val gravity = prefs.homeAlignment
        binding.title.gravity = gravity
        setHeader(folder.name, if (folder.apps.isEmpty()) getString(R.string.folder_empty) else null)
        binding.subtitle.gravity = gravity

        folder.apps.forEachIndexed { index, app ->
            binding.items.addView(text(app.label, large = true).apply {
                this.gravity = gravity
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                setPadding(0, resources.getDimensionPixelSize(R.dimen.home_app_padding_vertical), 0,
                    resources.getDimensionPixelSize(R.dimen.home_app_padding_vertical))
                setOnClickListener { launch(folder, index) }
                setOnLongClickListener {
                    showAppMenu(folder, index)
                    true
                }
            })
        }
        addAction(R.string.add_app) {
            findNavController().navigate(
                R.id.action_folderFragment_to_appListFragment,
                bundleOf(Constants.Key.FLAG to Constants.FLAG_ADD_TO_FOLDER, Constants.Key.FOLDER_ID to folderId)
            )
            viewModel.getAppList(includeHiddenApps = true)
        }
        binding.actions.getChildAt(0)?.let { (it as? android.widget.TextView)?.gravity = gravity }
        binding.actions.setPadding(0, 8.dpToPx(), 0, 0)
    }

    private fun launch(folder: Folder, index: Int) {
        val app = folder.apps.getOrNull(index) ?: return
        val user = getUserHandleFromString(requireContext(), app.user)
        val model = if (app.isShortcut) AppModel.PinnedShortcut(
            appLabel = app.label, key = null, appPackage = app.packageName,
            shortcutId = app.shortcutId, user = user,
        ) else AppModel.App(
            appLabel = app.label, key = null, appPackage = app.packageName,
            activityClassName = app.activityClassName, user = user,
        )
        viewModel.selectedApp(model, Constants.FLAG_LAUNCH_APP)
        findNavController().popBackStack(R.id.mainFragment, false)
    }

    private fun showAppMenu(folder: Folder, index: Int) {
        requireContext().showChoiceDialog(
            R.string.app,
            listOf(getString(R.string.move_up), getString(R.string.move_down), getString(R.string.remove_from_folder))
        ) { choice ->
            when (choice) {
                0 -> store.moveApp(folder.id, index, -1)
                1 -> store.moveApp(folder.id, index, 1)
                2 -> store.removeApp(folder.id, index)
            }
            render()
        }
    }

    private fun showFolderMenu() {
        val folder = store.get(folderId) ?: return
        requireContext().showChoiceDialog(
            R.string.folder,
            listOf(getString(R.string.rename), getString(R.string.delete_folder))
        ) { choice ->
            when (choice) {
                0 -> requireContext().showInputDialog(R.string.rename, R.string.folder_name, folder.name) { name ->
                    if (name.isNotBlank()) {
                        store.rename(folder.id, name)
                        viewModel.refreshHome(false)
                        render()
                    }
                }

                1 -> {
                    store.delete(folder.id)
                    requireContext().showToast(R.string.folder_deleted)
                    viewModel.refreshHome(false)
                    findNavController().popBackStack()
                }
            }
        }
    }
}
