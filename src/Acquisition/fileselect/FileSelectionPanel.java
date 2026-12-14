package Acquisition.fileselect;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;
import javax.swing.UIManager;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import org.kordamp.ikonli.materialdesign2.MaterialDesignD;
import org.kordamp.ikonli.materialdesign2.MaterialDesignF;

import Acquisition.FolderInputSystem;
import Acquisition.pamAudio.PamAudioFileFilter;
import PamUtils.worker.filelist.WavFileType;
import PamView.component.PamFontIcon;
import PamView.component.PamSettingsIconButton;

/**
 * Compact table of the selected sound files and folders for the Sound Acquisition
 * dialog, with small icon buttons to add files, add folders, remove and clear.
 * Right clicking the table or buttons (or double clicking a row) opens the full
 * {@link FileSelectionDialog}, which shows the files in each folder.
 */
public class FileSelectionPanel {

	private FolderInputSystem folderInputSystem;

	private JPanel mainPanel;

	private ItemModel itemModel = new ItemModel();

	private JTable itemTable;

	private JButton addFiles, addFolders, removeButton;

	private String[] items = new String[0];

	/**
	 * Files used per item and files found per item (including deselected ones).
	 */
	private int[] nUsed = new int[0], nTotal = new int[0];

	/**
	 * True while a new file list is being made, so counts aren't known yet.
	 */
	private boolean searching;

	private static final String ADVANCED_TIP = "Right click for advanced options, including seeing and deselecting individual files";

	public FileSelectionPanel(FolderInputSystem folderInputSystem) {
		this.folderInputSystem = folderInputSystem;

		mainPanel = new JPanel(new BorderLayout(3, 0));

		itemTable = new JTable(itemModel);
		itemTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
		itemTable.setFillsViewportHeight(true);
		itemTable.setTableHeader(null);
		itemTable.setShowGrid(false);
		itemTable.getColumnModel().getColumn(0).setCellRenderer(new PathRenderer());
		itemTable.getColumnModel().getColumn(1).setCellRenderer(new CountRenderer());
		itemTable.getColumnModel().getColumn(1).setPreferredWidth(60);
		itemTable.getColumnModel().getColumn(1).setMaxWidth(90);
		itemTable.getColumnModel().getColumn(0).setPreferredWidth(240);
		itemTable.getSelectionModel().addListSelectionListener((e) -> enableControls());
		itemTable.setToolTipText(ADVANCED_TIP);

		JScrollPane scroll = new JScrollPane(itemTable);
		int rowH = itemTable.getRowHeight();
		scroll.setPreferredSize(new Dimension(260, rowH * 4 + 6));
		mainPanel.add(scroll, BorderLayout.CENTER);

		FileDropHandler drop = new FileDropHandler();
		itemTable.setTransferHandler(drop);
		scroll.setTransferHandler(drop);

		int size = PamSettingsIconButton.SMALL_SIZE;
		JPanel buttons = new JPanel(new GridLayout(3, 1, 0, 2));
		addFiles = makeButton(buttons, PamFontIcon.of(MaterialDesignF.FILE_PLUS, size), "Add sound files");
		addFiles.addActionListener((e) -> addFiles());
		addFolders = makeButton(buttons, PamFontIcon.of(MaterialDesignF.FOLDER_PLUS, size), "Add folders of sound files");
		addFolders.addActionListener((e) -> addFolders());
		removeButton = new JButton(PamFontIcon.of(MaterialDesignD.DELETE_OUTLINE, size));
		removeButton.setDisabledIcon(PamFontIcon.of(MaterialDesignD.DELETE_OUTLINE, size, PamFontIcon.IconColour.DISABLED));
		removeButton.setToolTipText("<html>Remove the highlighted files and folders<br><i>Right click to clear the whole list</i></html>");
		removeButton.setMargin(new java.awt.Insets(2, 2, 2, 2));
		buttons.add(removeButton);
		removeButton.addActionListener((e) -> removeItems());
		// Delete / Backspace on the table removes the highlighted rows too.
		itemTable.getInputMap(JComponent.WHEN_FOCUSED).put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_DELETE, 0), "removeItems");
		itemTable.getInputMap(JComponent.WHEN_FOCUSED).put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_BACK_SPACE, 0), "removeItems");
		itemTable.getActionMap().put("removeItems", new javax.swing.AbstractAction() {
			private static final long serialVersionUID = 1L;
			@Override
			public void actionPerformed(java.awt.event.ActionEvent e) {
				removeItems();
			}
		});
		JPanel buttonHolder = new JPanel(new BorderLayout());
		buttonHolder.add(buttons, BorderLayout.NORTH);
		mainPanel.add(buttonHolder, BorderLayout.EAST);

		// right click anywhere on the table or buttons for the advanced dialog
		MouseAdapter popup = new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				maybePopup(e);
			}
			@Override
			public void mouseReleased(MouseEvent e) {
				maybePopup(e);
			}
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && e.getComponent() == itemTable) {
					int row = itemTable.rowAtPoint(e.getPoint());
					if (row >= 0 && row < items.length) {
						folderInputSystem.showFileSelectionDialog(items[row]);
					}
				}
			}
		};
		for (JComponent c : new JComponent[] {itemTable, scroll, scroll.getViewport(), addFiles, addFolders, removeButton}) {
			c.addMouseListener(popup);
		}
		enableControls();
	}

	private JButton makeButton(JPanel panel, Icon icon, String tip) {
		JButton b = new JButton(icon);
		b.setToolTipText("<html>" + tip + "<br><i>" + ADVANCED_TIP + "</i></html>");
		b.setMargin(new java.awt.Insets(2, 2, 2, 2));
		panel.add(b);
		return b;
	}

	private boolean popupShowing;

	private void maybePopup(MouseEvent e) {
		if (!e.isPopupTrigger() || popupShowing) {
			return;
		}
		String item = null;
		if (e.getComponent() == itemTable) {
			int row = itemTable.rowAtPoint(e.getPoint());
			if (row >= 0 && row < items.length) {
				item = items[row];
				if (!itemTable.isRowSelected(row)) {
					itemTable.setRowSelectionInterval(row, row);
				}
			}
		}
		final String showItem = item;
		JPopupMenu menu = new JPopupMenu();
		boolean onTable = e.getComponent() != addFiles && e.getComponent() != addFolders && e.getComponent() != removeButton;
		if (onTable && itemTable.getSelectedRowCount() > 0) {
			JMenuItem rem = new JMenuItem("Remove highlighted");
			rem.addActionListener((a) -> removeItems());
			menu.add(rem);
		}
		if (onTable || e.getComponent() == removeButton) {
			JMenuItem clear = new JMenuItem("Clear all");
			clear.setToolTipText("Remove every file and folder from the list");
			clear.setEnabled(items.length > 0);
			clear.addActionListener((a) -> folderInputSystem.clearSelection());
			menu.add(clear);
			menu.addSeparator();
		}
		JMenuItem mi = new JMenuItem(showItem == null || !new File(showItem).isDirectory() ?
				"Advanced file selection..." : "Show and select files in this folder...");
		mi.setToolTipText("Open the Sound Files and Folders dialog to see the files in each folder, with their "
				+ "metadata, and deselect any you don't want to process");
		mi.addActionListener((a) -> folderInputSystem.showFileSelectionDialog(showItem));
		menu.add(mi);
		popupShowing = true;
		menu.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
			@Override
			public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent pe) {}
			@Override
			public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent pe) {
				popupShowing = false;
			}
			@Override
			public void popupMenuCanceled(javax.swing.event.PopupMenuEvent pe) {
				popupShowing = false;
			}
		});
		menu.show(e.getComponent(), e.getX(), e.getY());
	}

	public JComponent getComponent() {
		return mainPanel;
	}

	/**
	 * Called when a new search for files starts, so the counts show as unknown.
	 */
	public void setSearching() {
		searching = true;
		updateItems();
	}

	/**
	 * Update the table from the current selection and file list.
	 */
	public void refresh() {
		searching = false;
		updateItems();
	}

	private void updateItems() {
		String[] sel = folderInputSystem.getFolderInputParameters().getSelectedFiles();
		items = sel == null ? new String[0] : sel.clone();
		nUsed = new int[items.length];
		nTotal = new int[items.length];
		List<WavFileType> files = folderInputSystem.getFileList();
		if (files != null) {
			for (WavFileType f : files) {
				int i = itemIndex(f.getAbsolutePath());
				if (i >= 0) {
					nUsed[i]++;
					nTotal[i]++;
				}
			}
		}
		HashSet<String> excl = folderInputSystem.getFolderInputParameters().getExcludedFileSet();
		for (String e : excl) {
			int i = itemIndex(e);
			if (i >= 0) {
				nTotal[i]++;
			}
		}
		itemModel.fireTableDataChanged();
		enableControls();
	}

	private int itemIndex(String path) {
		for (int i = 0; i < items.length; i++) {
			if (items[i] != null && SoundFileLister.isInSelection(path, List.of(items[i]))) {
				return i;
			}
		}
		return -1;
	}

	private void enableControls() {
		// only enabled with something highlighted, which shows what the button acts on.
		removeButton.setEnabled(itemTable.getSelectedRowCount() > 0);
	}

	private File lastFolder() {
		if (items.length == 0) return null;
		return new File(items[items.length-1]).getParentFile();
	}

	private void addFiles() {
		JFileChooser fc = new JFileChooser();
		fc.setFileSelectionMode(JFileChooser.FILES_ONLY);
		fc.setMultiSelectionEnabled(true);
		fc.setFileFilter(new PamAudioFileFilter());
		fc.setDialogTitle("Add sound files");
		if (lastFolder() != null) fc.setCurrentDirectory(lastFolder());
		if (fc.showDialog(mainPanel, "Add") == JFileChooser.APPROVE_OPTION) {
			folderInputSystem.addToSelection(chosen(fc));
		}
	}

	private void addFolders() {
		JFileChooser fc = new JFileChooser();
		fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		fc.setMultiSelectionEnabled(true);
		fc.setDialogTitle("Add folders of sound files");
		if (lastFolder() != null) fc.setCurrentDirectory(lastFolder());
		if (fc.showDialog(mainPanel, "Add") == JFileChooser.APPROVE_OPTION) {
			folderInputSystem.addToSelection(chosen(fc));
		}
	}

	private List<File> chosen(JFileChooser fc) {
		ArrayList<File> list = new ArrayList<>();
		File[] files = fc.getSelectedFiles();
		if (files != null && files.length > 0) {
			for (File f : files) list.add(f);
		}
		else if (fc.getSelectedFile() != null) {
			list.add(fc.getSelectedFile());
		}
		return list;
	}

	private void removeItems() {
		ArrayList<String> toGo = new ArrayList<>();
		for (int r : itemTable.getSelectedRows()) {
			if (r < items.length) toGo.add(items[r]);
		}
		folderInputSystem.removeFromSelection(toGo);
	}

	private class ItemModel extends AbstractTableModel {

		private static final long serialVersionUID = 1L;

		@Override
		public int getRowCount() {
			return items.length;
		}

		@Override
		public int getColumnCount() {
			return 2;
		}

		@Override
		public Object getValueAt(int row, int col) {
			if (col == 0) return items[row];
			if (searching) return "...";
			if (nTotal[row] == 0) return "none";
			if (nUsed[row] == nTotal[row]) return String.format("%,d", nTotal[row]);
			return String.format("%,d of %,d", nUsed[row], nTotal[row]);
		}
	}

	private class PathRenderer extends DefaultTableCellRenderer {

		private static final long serialVersionUID = 1L;

		private Icon folderIcon = UIManager.getIcon("FileView.directoryIcon");

		private Icon fileIcon = UIManager.getIcon("FileView.fileIcon");

		@Override
		public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
				boolean hasFocus, int row, int column) {
			super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
			String path = (String) value;
			File f = new File(path);
			setIcon(f.isDirectory() ? folderIcon : fileIcon);
			setToolTipText("<html>" + path + (f.exists() ? "" : " (not found)") + "<br><i>" + ADVANCED_TIP + "</i></html>");
			return this;
		}
	}

	private class CountRenderer extends DefaultTableCellRenderer {

		private static final long serialVersionUID = 1L;

		@Override
		public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
				boolean hasFocus, int row, int column) {
			super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
			setHorizontalAlignment(SwingConstants.RIGHT);
			boolean none = "none".equals(value);
			setForeground(none && !isSelected ? java.awt.Color.RED : (isSelected ? table.getSelectionForeground() : table.getForeground()));
			setToolTipText(none ? "No sound files were found here" : "Sound files used");
			return this;
		}
	}

	private class FileDropHandler extends TransferHandler {

		private static final long serialVersionUID = 1L;

		@Override
		public boolean canImport(TransferSupport support) {
			return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
		}

		@SuppressWarnings("unchecked")
		@Override
		public boolean importData(TransferSupport support) {
			if (!canImport(support)) return false;
			try {
				List<File> files = (List<File>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
				folderInputSystem.addToSelection(files);
				return true;
			}
			catch (Exception e) {
				e.printStackTrace();
				return false;
			}
		}
	}
}
