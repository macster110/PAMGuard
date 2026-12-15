package Acquisition.fileselect;

/**
 * A selection of sound files and folders for the folder input system: the files
 * and folders picked, whether to search sub folders, and any sound files inside
 * those folders which the user has deselected.
 */
public class FileSelection {

	/**
	 * Absolute paths of the selected files and folders.
	 */
	public final String[] items;

	/**
	 * True to search the sub folders of each selected folder.
	 */
	public final boolean subFolders;

	/**
	 * Absolute paths of sound files inside the selected folders which are not to be
	 * processed. May be null.
	 */
	public final String[] excluded;

	public FileSelection(String[] items, boolean subFolders, String[] excluded) {
		this.items = items;
		this.subFolders = subFolders;
		this.excluded = excluded;
	}
}
