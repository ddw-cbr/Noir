package app.olauncher.ui

import androidx.core.os.bundleOf
import androidx.navigation.fragment.findNavController
import app.olauncher.R
import app.olauncher.data.Constants
import app.olauncher.data.FolderStore
import app.olauncher.helper.showInputDialog

/** Lists folders and creates new ones. */
class FoldersFragment : ListFragmentBase() {

    override fun render() {
        clear()
        val folders = FolderStore(requireContext()).getAll()
        setHeader(getString(R.string.folders), getString(R.string.folders_description))
        folders.forEach { folder ->
            addRow(binding.items, folder.name, folder.apps.size.toString()) { openFolder(folder.id) }
        }
        addAction(R.string.new_folder) {
            requireContext().showInputDialog(R.string.new_folder, R.string.folder_name, action = R.string.create) { name ->
                if (name.isBlank()) return@showInputDialog
                val folder = FolderStore(requireContext()).create(name)
                viewModel.getAppList()
                openFolder(folder.id)
            }
        }
    }

    private fun openFolder(id: String) {
        findNavController().navigate(R.id.action_foldersFragment_to_folderFragment, bundleOf(Constants.Key.FOLDER_ID to id))
    }
}
