package Acquisition.fileselect;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.function.BooleanSupplier;

import Acquisition.pamAudio.PamAudioFileFilter;
import PamUtils.worker.filelist.FileListData;
import PamUtils.worker.filelist.WavFileType;

/**
 * Lists the sound files in a selected file or folder in the same way as the
 * folder input system does, for the file and folder selection dialogs.
 */
public class SoundFileLister {

	private SoundFileLister() {
	}

	/**
	 * List the sound files for one selected item.
	 * @param item a sound file or a folder
	 * @param subFolders true to search sub folders
	 * @param cancelled returns true if the search should stop early. May be null.
	 * @return sound files, sorted by path. Empty if there are none.
	 */
	public static List<WavFileType> listSoundFiles(String item, boolean subFolders, BooleanSupplier cancelled) {
		ArrayList<WavFileType> files = new ArrayList<>();
		if (item == null) {
			return files;
		}
		PamAudioFileFilter filter = new PamAudioFileFilter();
		filter.setAcceptFolders(true);
		File f = new File(item);
		if (f.isDirectory()) {
			addFolder(f, filter, subFolders, files, cancelled);
		}
		else if (f.isFile() && !f.isHidden() && filter.accept(f)) {
			files.add(new WavFileType(f));
		}
		files.sort(Comparator.comparing(File::getAbsolutePath));
		return files;
	}

	private static void addFolder(File folder, PamAudioFileFilter filter, boolean subFolders,
			List<WavFileType> files, BooleanSupplier cancelled) {
		if (cancelled != null && cancelled.getAsBoolean()) {
			return;
		}
		File[] list = folder.listFiles(filter);
		if (list == null) {
			return;
		}
		ArrayList<WavFileType> here = new ArrayList<>();
		for (File f : list) {
			if (f.isHidden()) {
				continue;
			}
			if (f.isDirectory()) {
				if (subFolders) {
					addFolder(f, filter, subFolders, files, cancelled);
				}
			}
			else {
				here.add(new WavFileType(f));
			}
		}
		// same duplicate removal (e.g. wav and sud copies of one recording) as the folder input
		@SuppressWarnings("unchecked")
		List<WavFileType> unique = (List<WavFileType>) FileListData.filterDuplicateFiles(here, "wav");
		files.addAll(unique);
	}

	/**
	 * Is a file inside (or equal to) one of the selected items?
	 * @param path absolute path of a file
	 * @param items selected files and folders
	 * @return true if the file is one of the items or is inside one of the folders.
	 */
	public static boolean isInSelection(String path, Collection<String> items) {
		for (String item : items) {
			if (item == null) {
				continue;
			}
			if (path.equals(item) || path.startsWith(item.endsWith(File.separator) ? item : item + File.separator)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Keep only the excluded files which are still inside the selection.
	 * @param excluded excluded file paths
	 * @param items selected files and folders
	 * @return excluded files still in the selection, or null if none.
	 */
	public static String[] pruneExcluded(Collection<String> excluded, Collection<String> items) {
		HashSet<String> kept = new HashSet<>();
		for (String e : excluded) {
			if (e != null && isInSelection(e, items)) {
				kept.add(e);
			}
		}
		if (kept.isEmpty()) {
			return null;
		}
		String[] arr = kept.toArray(new String[0]);
		java.util.Arrays.sort(arr);
		return arr;
	}
}
