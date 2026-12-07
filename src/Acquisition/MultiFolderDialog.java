package Acquisition;

import java.awt.BorderLayout;
import java.awt.Window;
import java.io.File;
import java.util.LinkedHashSet;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.border.TitledBorder;

import PamView.dialog.PamDialog;

/**
 * Dialog for selecting several folders of sound files, all of which are processed
 * by the {@link FolderInputSystem}. Opened from the right click menu of the folder
 * select button, so that the normal single folder selection stays simple.
 *
 */
public class MultiFolderDialog extends PamDialog {

	private static final long serialVersionUID = 1L;

	private DefaultListModel<String> listModel = new DefaultListModel<>();

	private JList<String> folderList;

	private JButton addButton, removeButton, clearButton;

	private JCheckBox subFolders;

	/**
	 * Result. Null if the dialog was cancelled.
	 */
	private MultiFolderResult result;

	private MultiFolderDialog(Window parentFrame) {
		super(parentFrame, "Select Multiple Folders", false);

		JPanel mainPanel = new JPanel(new BorderLayout(5, 5));
		mainPanel.setBorder(new TitledBorder("Sound file folders"));

		JLabel info = new JLabel("<html>All sound files in these folders are processed together, in time order.</html>");
		info.setBorder(BorderFactory.createEmptyBorder(0, 0, 5, 0));
		mainPanel.add(info, BorderLayout.NORTH);

		folderList = new JList<>(listModel);
		folderList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
		folderList.setVisibleRowCount(8);
		folderList.setPrototypeCellValue("/a/typical/path/to/a/folder/of/sound/files/deployment");
		folderList.addListSelectionListener((e) -> enableControls());
		mainPanel.add(new JScrollPane(folderList), BorderLayout.CENTER);

		JPanel buttons = new JPanel();
		buttons.setLayout(new BoxLayout(buttons, BoxLayout.Y_AXIS));
		buttons.add(addButton = new JButton("Add folders..."));
		addButton.setToolTipText("Add one or more folders to the list");
		addButton.addActionListener((e) -> addFolders());
		buttons.add(removeButton = new JButton("Remove"));
		removeButton.setToolTipText("Remove the highlighted folders from the list");
		removeButton.addActionListener((e) -> removeFolders());
		buttons.add(clearButton = new JButton("Clear"));
		clearButton.setToolTipText("Remove all folders from the list");
		clearButton.addActionListener((e) -> {
			listModel.clear();
			enableControls();
		});
		// make the buttons all the same width
		int w = addButton.getPreferredSize().width;
		for (JButton b : new JButton[] {addButton, removeButton, clearButton}) {
			b.setMaximumSize(new java.awt.Dimension(w, b.getPreferredSize().height));
			b.setAlignmentX(0f);
		}
		mainPanel.add(buttons, BorderLayout.EAST);

		mainPanel.add(subFolders = new JCheckBox("Include sub folders"), BorderLayout.SOUTH);
		subFolders.setToolTipText("Also process sound files in the sub folders of every folder in the list");

		setDialogComponent(mainPanel);
		setResizable(true);
	}

	/**
	 * Show the dialog.
	 * @param parent parent window
	 * @param currentSelection current selected files and folders. Only the folders are shown.
	 * @param includeSubFolders current state of the sub folders option
	 * @return the selected folders and sub folder option, or null if cancelled.
	 */
	public static MultiFolderResult showDialog(Window parent, String[] currentSelection, boolean includeSubFolders) {
		MultiFolderDialog dialog = new MultiFolderDialog(parent);
		dialog.setParams(currentSelection, includeSubFolders);
		dialog.setVisible(true);
		return dialog.result;
	}

	private void setParams(String[] currentSelection, boolean includeSubFolders) {
		listModel.clear();
		if (currentSelection != null) {
			for (String name : currentSelection) {
				if (name != null && new File(name).isDirectory()) {
					listModel.addElement(name);
				}
			}
		}
		subFolders.setSelected(includeSubFolders);
		enableControls();
		pack();
	}

	private void enableControls() {
		removeButton.setEnabled(folderList.getSelectedIndices().length > 0);
		clearButton.setEnabled(listModel.size() > 0);
	}

	private void addFolders() {
		JFileChooser fc = new JFileChooser();
		fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		fc.setMultiSelectionEnabled(true);
		fc.setDialogTitle("Add folders of sound files");
		if (listModel.size() > 0) {
			// start next to the last folder added, which is usually where the next one is.
			File last = new File(listModel.get(listModel.size()-1));
			if (last.getParentFile() != null) {
				fc.setCurrentDirectory(last.getParentFile());
			}
		}
		if (fc.showDialog(this, "Add") != JFileChooser.APPROVE_OPTION) {
			return;
		}
		File[] folders = fc.getSelectedFiles();
		if (folders == null || folders.length == 0) {
			File one = fc.getSelectedFile();
			if (one == null) {
				return;
			}
			folders = new File[] {one};
		}
		for (File f : folders) {
			String path = f.getAbsolutePath();
			if (!listModel.contains(path)) {
				listModel.addElement(path);
			}
		}
		enableControls();
	}

	private void removeFolders() {
		List<String> sel = folderList.getSelectedValuesList();
		for (String s : sel) {
			listModel.removeElement(s);
		}
		enableControls();
	}

	@Override
	public boolean getParams() {
		if (listModel.size() == 0) {
			return showWarning("Add at least one folder of sound files to the list");
		}
		LinkedHashSet<String> folders = new LinkedHashSet<>();
		for (int i = 0; i < listModel.size(); i++) {
			folders.add(listModel.get(i));
		}
		result = new MultiFolderResult(folders.toArray(new String[0]), subFolders.isSelected());
		return true;
	}

	@Override
	public void cancelButtonPressed() {
		result = null;
	}

	@Override
	public void restoreDefaultSettings() {
	}

	/**
	 * Folders and sub folder option chosen in the dialog.
	 */
	public static class MultiFolderResult {

		public final String[] folders;

		public final boolean subFolders;

		public MultiFolderResult(String[] folders, boolean subFolders) {
			this.folders = folders;
			this.subFolders = subFolders;
		}
	}
}
