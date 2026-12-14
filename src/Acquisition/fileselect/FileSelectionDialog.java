package Acquisition.fileselect;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.datatransfer.DataFlavor;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.ToLongFunction;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.TransferHandler;
import javax.swing.UIManager;
import javax.swing.border.TitledBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

import Acquisition.pamAudio.PamAudioFileFilter;
import PamUtils.worker.filelist.WavFileType;
import PamView.dialog.PamDialog;

/**
 * Dialog for choosing any combination of sound files and folders for the folder
 * input system. Files and folders can be added with the buttons or dragged in.
 * Clicking a folder shows a table of its sound files with their metadata, where
 * individual files can be deselected.
 */
public class FileSelectionDialog extends PamDialog {

	private static final long serialVersionUID = 1L;

	/**
	 * Selected files and folders, in the order they were added.
	 */
	private ArrayList<String> items = new ArrayList<>();

	/**
	 * Sound files found for each item. Missing while the item is still being searched.
	 */
	private HashMap<String, List<SoundFileInfo>> itemFiles = new HashMap<>();

	/**
	 * Files the user has deselected.
	 */
	private HashSet<String> excluded = new HashSet<>();

	private ItemTableModel itemModel = new ItemTableModel();

	private JTable itemTable;

	private FileTableModel fileModel = new FileTableModel();

	private JTable fileTable;

	private JButton addFiles, addFolders, removeButton, clearButton, selectAll, selectNone;

	private JCheckBox subFolders;

	private JLabel totalLabel, fileTableLabel, rateWarning;

	private JPanel filePanel;

	private ToLongFunction<File> startTimeFunction;

	/**
	 * Lists folders in the background, one at a time.
	 */
	private ExecutorService lister = Executors.newSingleThreadExecutor((r) -> {
		Thread t = new Thread(r, "Sound file listing");
		t.setDaemon(true);
		return t;
	});

	/**
	 * Incremented whenever all listings need redoing, so old results are ignored.
	 */
	private volatile int listGeneration;

	private MetadataWorker metadataWorker;

	/**
	 * The item whose files are shown in the file table.
	 */
	private String shownItem;

	private FileSelection result;

	private FileSelectionDialog(Window parentFrame, ToLongFunction<File> startTimeFunction) {
		super(parentFrame, "Sound Files and Folders", false);
		this.startTimeFunction = startTimeFunction;

		JPanel mainPanel = new JPanel(new BorderLayout(5, 5));

		// top: list of selected files and folders
		JPanel itemPanel = new JPanel(new BorderLayout(5, 5));
		itemPanel.setBorder(new TitledBorder("Selected files and folders"));
		JLabel info = new JLabel("<html>Everything in this list is processed together, in time order. "
				+ "Drag files or folders here, or use the buttons. Click a folder to see its sound files.</html>");
		info.setBorder(BorderFactory.createEmptyBorder(0, 2, 3, 2));
		itemPanel.add(info, BorderLayout.NORTH);

		itemTable = new JTable(itemModel);
		itemTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
		itemTable.setFillsViewportHeight(true);
		itemTable.getColumnModel().getColumn(0).setCellRenderer(new ItemPathRenderer());
		itemTable.getColumnModel().getColumn(1).setCellRenderer(new CountRenderer());
		itemTable.getColumnModel().getColumn(0).setPreferredWidth(520);
		itemTable.getColumnModel().getColumn(1).setPreferredWidth(110);
		itemTable.getColumnModel().getColumn(1).setMaxWidth(160);
		itemTable.getSelectionModel().addListSelectionListener((e) -> {
			if (!e.getValueIsAdjusting()) {
				itemSelectionChanged();
			}
		});
		JScrollPane itemScroll = new JScrollPane(itemTable);
		itemScroll.setPreferredSize(new Dimension(640, 150));
		FileDropHandler dropHandler = new FileDropHandler();
		itemTable.setTransferHandler(dropHandler);
		itemScroll.setTransferHandler(dropHandler);
		itemPanel.add(itemScroll, BorderLayout.CENTER);

		JPanel buttons = new JPanel();
		buttons.setLayout(new BoxLayout(buttons, BoxLayout.Y_AXIS));
		addFiles = makeButton(buttons, "Add files...", "Add one or more sound files");
		addFiles.addActionListener((e) -> addFiles());
		addFolders = makeButton(buttons, "Add folders...", "Add one or more folders of sound files");
		addFolders.addActionListener((e) -> addFolders());
		removeButton = makeButton(buttons, "Remove", "Remove the highlighted files and folders from the list");
		removeButton.addActionListener((e) -> removeItems());
		clearButton = makeButton(buttons, "Clear", "Remove everything from the list");
		clearButton.addActionListener((e) -> {
			items.clear();
			itemModel.fireTableDataChanged();
			itemSelectionChanged();
			updateTotals();
		});
		int w = 0;
		for (Component c : buttons.getComponents()) {
			w = Math.max(w, c.getPreferredSize().width);
		}
		for (Component c : buttons.getComponents()) {
			((JComponent) c).setMaximumSize(new Dimension(w, c.getPreferredSize().height));
		}
		itemPanel.add(buttons, BorderLayout.EAST);

		JPanel itemSouth = new JPanel(new BorderLayout());
		itemSouth.add(subFolders = new JCheckBox("Include sub folders"), BorderLayout.WEST);
		subFolders.setToolTipText("Also process the sound files in the sub folders of every selected folder");
		subFolders.addActionListener((e) -> relistAll());
		itemSouth.add(totalLabel = new JLabel(" ", SwingConstants.RIGHT), BorderLayout.EAST);
		rateWarning = new JLabel();
		rateWarning.setIcon(UIManager.getIcon("OptionPane.warningIcon") == null ? null :
			new ScaledIcon(UIManager.getIcon("OptionPane.warningIcon"), 16));
		rateWarning.setVisible(false);
		rateWarning.setBorder(BorderFactory.createEmptyBorder(3, 0, 0, 0));
		itemSouth.add(rateWarning, BorderLayout.SOUTH);
		itemPanel.add(itemSouth, BorderLayout.SOUTH);

		// bottom: sound files in the highlighted folder
		filePanel = new JPanel(new BorderLayout(5, 5));
		filePanel.setBorder(new TitledBorder("Sound files"));
		fileTable = new JTable(fileModel);
		fileTable.setAutoCreateRowSorter(false);
		TableRowSorter<FileTableModel> sorter = new TableRowSorter<>(fileModel);
		fileTable.setRowSorter(sorter);
		fileTable.setFillsViewportHeight(true);
		int[] widths = {40, 230, 90, 150, 70, 80, 60, 45, 70, 45};
		for (int i = 0; i < widths.length; i++) {
			fileTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
		}
		fileTable.getColumnModel().getColumn(0).setMaxWidth(50);
		DefaultTableCellRenderer right = new DefaultTableCellRenderer();
		right.setHorizontalAlignment(SwingConstants.RIGHT);
		for (int i = 4; i <= 8; i++) {
			fileTable.getColumnModel().getColumn(i).setCellRenderer(right);
		}
		JScrollPane fileScroll = new JScrollPane(fileTable);
		fileScroll.setPreferredSize(new Dimension(640, 220));
		filePanel.add(fileScroll, BorderLayout.CENTER);
		JPanel fileButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
		fileButtons.add(selectAll = new JButton("Select all"));
		selectAll.setToolTipText("Use every file in this list");
		selectAll.addActionListener((e) -> setAllShown(true));
		fileButtons.add(selectNone = new JButton("Select none"));
		selectNone.setToolTipText("Use none of the files in this list");
		selectNone.addActionListener((e) -> setAllShown(false));
		fileButtons.add(fileTableLabel = new JLabel(" "));
		filePanel.add(fileButtons, BorderLayout.SOUTH);

		JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, itemPanel, filePanel);
		split.setResizeWeight(0.4);
		split.setBorder(null);
		mainPanel.add(split, BorderLayout.CENTER);

		setDialogComponent(mainPanel);
		setResizable(true);
	}

	private JButton makeButton(JPanel panel, String text, String tip) {
		JButton b = new JButton(text);
		b.setToolTipText(tip);
		b.setAlignmentX(0f);
		panel.add(b);
		return b;
	}

	/**
	 * Show the dialog.
	 * @param parent parent window
	 * @param current current selection
	 * @param startTimeFunction function getting a file's start time, using the acquisition file
	 * date settings. May be null.
	 * @return new selection, or null if cancelled.
	 */
	public static FileSelection showDialog(Window parent, FileSelection current, ToLongFunction<File> startTimeFunction) {
		return showDialog(parent, current, startTimeFunction, null);
	}

	/**
	 * Show the dialog.
	 * @param parent parent window
	 * @param current current selection
	 * @param startTimeFunction function getting a file's start time. May be null.
	 * @param showItem file or folder whose sound files are shown first. May be null.
	 * @return new selection, or null if cancelled.
	 */
	public static FileSelection showDialog(Window parent, FileSelection current, ToLongFunction<File> startTimeFunction,
			String showItem) {
		FileSelectionDialog dialog = new FileSelectionDialog(parent, startTimeFunction);
		dialog.setParams(current);
		if (showItem != null && dialog.items.contains(showItem)) {
			int row = dialog.items.indexOf(showItem);
			dialog.itemTable.setRowSelectionInterval(row, row);
		}
		dialog.setVisible(true);
		dialog.shutdown();
		return dialog.result;
	}

	private void setParams(FileSelection current) {
		items.clear();
		excluded.clear();
		if (current != null) {
			if (current.items != null) {
				for (String s : current.items) {
					if (s != null && !items.contains(s)) {
						items.add(s);
					}
				}
			}
			if (current.excluded != null) {
				for (String s : current.excluded) {
					excluded.add(s);
				}
			}
			subFolders.setSelected(current.subFolders);
		}
		itemModel.fireTableDataChanged();
		relistAll();
		if (items.size() > 0) {
			itemTable.setRowSelectionInterval(0, 0);
		}
		itemSelectionChanged();
		pack();
		setLocationRelativeTo(getOwner());
	}

	private void shutdown() {
		listGeneration++;
		lister.shutdownNow();
		if (metadataWorker != null) {
			metadataWorker.cancel(true);
		}
	}

	/**
	 * Add files and folders, e.g. from the choosers or a drag and drop.
	 * @param files files and folders to add
	 */
	public void addPaths(List<File> files) {
		int first = -1;
		for (File f : files) {
			String path = f.getAbsolutePath();
			if (items.contains(path)) {
				continue;
			}
			items.add(path);
			if (first < 0) {
				first = items.size()-1;
			}
			listItem(path, listGeneration);
		}
		itemModel.fireTableDataChanged();
		if (first >= 0) {
			itemTable.setRowSelectionInterval(first, first);
		}
		updateTotals();
	}

	private File lastFolder() {
		if (items.isEmpty()) {
			return null;
		}
		File last = new File(items.get(items.size()-1));
		return last.getParentFile();
	}

	private void addFiles() {
		JFileChooser fc = new JFileChooser();
		fc.setFileSelectionMode(JFileChooser.FILES_ONLY);
		fc.setMultiSelectionEnabled(true);
		fc.setFileFilter(new PamAudioFileFilter());
		fc.setDialogTitle("Add sound files");
		if (lastFolder() != null) {
			fc.setCurrentDirectory(lastFolder());
		}
		if (fc.showDialog(this, "Add") == JFileChooser.APPROVE_OPTION) {
			addPaths(chosen(fc));
		}
	}

	private void addFolders() {
		JFileChooser fc = new JFileChooser();
		fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		fc.setMultiSelectionEnabled(true);
		fc.setDialogTitle("Add folders of sound files");
		if (lastFolder() != null) {
			fc.setCurrentDirectory(lastFolder());
		}
		if (fc.showDialog(this, "Add") == JFileChooser.APPROVE_OPTION) {
			addPaths(chosen(fc));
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
		int[] rows = itemTable.getSelectedRows();
		ArrayList<String> toGo = new ArrayList<>();
		for (int r : rows) {
			toGo.add(items.get(r));
		}
		items.removeAll(toGo);
		itemModel.fireTableDataChanged();
		itemSelectionChanged();
		updateTotals();
	}

	/**
	 * Search every item again, e.g. after the sub folder option changes.
	 */
	private void relistAll() {
		int gen = ++listGeneration;
		itemFiles.clear();
		for (String item : items) {
			listItem(item, gen);
		}
		itemModel.fireTableDataChanged();
		showItemFiles(shownItem);
		updateTotals();
	}

	private void listItem(String item, int gen) {
		boolean sub = subFolders.isSelected();
		lister.submit(() -> {
			if (gen != listGeneration) {
				return;
			}
			List<WavFileType> files;
			try {
				files = SoundFileLister.listSoundFiles(item, sub, () -> gen != listGeneration);
			}
			catch (Exception e) {
				System.err.println("Error listing sound files in " + item + ": " + e.getMessage());
				e.printStackTrace();
				files = new ArrayList<>();
			}
			ArrayList<SoundFileInfo> infos = new ArrayList<>(files.size());
			for (WavFileType f : files) {
				infos.add(new SoundFileInfo(f));
			}
			// read the first and last files so that differing sample rates between items show up.
			if (infos.size() > 0) {
				infos.get(0).load(startTimeFunction);
				infos.get(infos.size()-1).load(startTimeFunction);
			}
			SwingUtilities.invokeLater(() -> {
				if (gen != listGeneration) {
					return;
				}
				itemFiles.put(item, infos);
				itemModel.fireTableDataChanged();
				restoreItemSelection();
				if (item.equals(shownItem)) {
					showItemFiles(item);
				}
				updateTotals();
			});
		});
	}

	private void restoreItemSelection() {
		if (shownItem != null) {
			int row = items.indexOf(shownItem);
			if (row >= 0 && !itemTable.isRowSelected(row)) {
				itemTable.setRowSelectionInterval(row, row);
			}
		}
	}

	private void itemSelectionChanged() {
		int row = itemTable.getSelectedRow();
		String item = (row >= 0 && row < items.size()) ? items.get(row) : null;
		removeButton.setEnabled(itemTable.getSelectedRowCount() > 0);
		clearButton.setEnabled(items.size() > 0);
		if (item == null && shownItem != null && items.contains(shownItem)) {
			// table refresh can clear the selection temporarily, keep showing the same item.
			return;
		}
		showItemFiles(item);
	}

	/**
	 * Show the sound files of an item in the file table and start loading their metadata.
	 * @param item selected file or folder, or null to show nothing.
	 */
	private void showItemFiles(String item) {
		boolean changed = (item == null) ? shownItem != null : !item.equals(shownItem);
		shownItem = item;
		List<SoundFileInfo> files = item == null ? null : itemFiles.get(item);
		if (changed || fileModel.files != files) {
			fileModel.setFiles(item, files);
		}
		if (item == null) {
			((TitledBorder) filePanel.getBorder()).setTitle("Sound files (click a folder above to see its files)");
		}
		else {
			((TitledBorder) filePanel.getBorder()).setTitle("Sound files in " + item);
		}
		filePanel.repaint();
		updateFileLabel();
		if (metadataWorker != null) {
			metadataWorker.cancel(true);
			metadataWorker = null;
		}
		if (files != null && !files.isEmpty()) {
			metadataWorker = new MetadataWorker(files);
			metadataWorker.execute();
		}
	}

	private void setAllShown(boolean use) {
		if (fileModel.files == null) {
			return;
		}
		for (SoundFileInfo f : fileModel.files) {
			setUsed(f, use);
		}
		fileModel.fireTableDataChanged();
		itemModel.fireTableDataChanged();
		restoreItemSelection();
		updateFileLabel();
		updateTotals();
	}

	private void setUsed(SoundFileInfo f, boolean use) {
		if (use) {
			excluded.remove(f.file.getAbsolutePath());
		}
		else {
			excluded.add(f.file.getAbsolutePath());
		}
	}

	private boolean isUsed(SoundFileInfo f) {
		return !excluded.contains(f.file.getAbsolutePath());
	}

	private int countUsed(List<SoundFileInfo> files) {
		int n = 0;
		for (SoundFileInfo f : files) {
			if (isUsed(f)) n++;
		}
		return n;
	}

	private void updateFileLabel() {
		List<SoundFileInfo> files = fileModel.files;
		boolean has = files != null && !files.isEmpty();
		selectAll.setEnabled(has);
		selectNone.setEnabled(has);
		if (shownItem != null && files == null) {
			fileTableLabel.setText("Searching for sound files...");
		}
		else if (!has) {
			fileTableLabel.setText(shownItem == null ? " " : "No sound files found");
		}
		else {
			fileTableLabel.setText(String.format("%d of %d files selected", countUsed(files), files.size()));
		}
	}

	private void updateTotals() {
		int nFolders = 0, nFiles = 0, nSound = 0;
		boolean searching = false;
		for (String item : items) {
			if (new File(item).isDirectory()) nFolders++; else nFiles++;
			List<SoundFileInfo> files = itemFiles.get(item);
			if (files == null) {
				searching = true;
			}
			else {
				nSound += countUsed(files);
			}
		}
		if (items.isEmpty()) {
			totalLabel.setText("Nothing selected");
		}
		else {
			totalLabel.setText(String.format("Total: %s%d sound file%s from %s", searching ? "at least " : "",
					nSound, nSound == 1 ? "" : "s", describeCounts(nFolders, nFiles)));
		}
		clearButton.setEnabled(items.size() > 0);
		updateRateWarning();
	}

	/**
	 * Show a warning if the files read so far have more than one sample rate.
	 */
	private void updateRateWarning() {
		ArrayList<SoundFileInfo> all = new ArrayList<>();
		for (String item : items) {
			List<SoundFileInfo> files = itemFiles.get(item);
			if (files != null) {
				for (SoundFileInfo f : files) {
					if (isUsed(f)) all.add(f);
				}
			}
		}
		String warning = SampleRateCheck.makeWarning(SampleRateCheck.countRates(all), true);
		rateWarning.setVisible(warning != null);
		if (warning != null) {
			int colon = warning.indexOf(". ");
			rateWarning.setText("<html><body style='width: 560px'><b>" + warning.substring(0, colon+1) + "</b> Consider adding a Decimator "
					+ "module to bring all the data to a common sample rate.</body></html>");
			rateWarning.setToolTipText("<html><body style='width: 350px'>" + warning + "</body></html>");
		}
	}

	/**
	 * @return e.g. "3 folders and 2 files"
	 */
	public static String describeCounts(int nFolders, int nFiles) {
		String folders = String.format("%d folder%s", nFolders, nFolders == 1 ? "" : "s");
		String files = String.format("%d file%s", nFiles, nFiles == 1 ? "" : "s");
		if (nFiles == 0) return folders;
		if (nFolders == 0) return files;
		return folders + " and " + files;
	}

	@Override
	public boolean getParams() {
		if (items.isEmpty()) {
			return showWarning("Add at least one sound file or folder to the list");
		}
		LinkedHashSet<String> unique = new LinkedHashSet<>(items);
		String[] arr = unique.toArray(new String[0]);
		result = new FileSelection(arr, subFolders.isSelected(), SoundFileLister.pruneExcluded(excluded, unique));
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
	 * Loads file metadata in the background and refreshes the file table as it goes.
	 */
	private class MetadataWorker extends SwingWorker<Void, Integer> {

		private List<SoundFileInfo> files;

		MetadataWorker(List<SoundFileInfo> files) {
			this.files = files;
		}

		@Override
		protected Void doInBackground() throws Exception {
			for (int i = 0; i < files.size(); i++) {
				if (isCancelled()) {
					break;
				}
				SoundFileInfo f = files.get(i);
				if (!f.isLoaded()) {
					f.load(startTimeFunction);
					publish(i);
				}
			}
			return null;
		}

		@Override
		protected void process(List<Integer> rows) {
			if (isCancelled() || fileModel.files != files) {
				return;
			}
			int min = Integer.MAX_VALUE, max = -1;
			for (int r : rows) {
				min = Math.min(min, r);
				max = Math.max(max, r);
			}
			if (max >= 0) {
				fileModel.fireTableRowsUpdated(min, max);
				updateRateWarning();
			}
		}
	}

	/**
	 * Table of the selected files and folders.
	 */
	private class ItemTableModel extends AbstractTableModel {

		private static final long serialVersionUID = 1L;

		@Override
		public int getRowCount() {
			return items.size();
		}

		@Override
		public int getColumnCount() {
			return 2;
		}

		@Override
		public String getColumnName(int column) {
			return column == 0 ? "File or folder" : "Sound files";
		}

		@Override
		public Object getValueAt(int rowIndex, int columnIndex) {
			String item = items.get(rowIndex);
			if (columnIndex == 0) {
				return item;
			}
			List<SoundFileInfo> files = itemFiles.get(item);
			if (files == null) {
				return "searching...";
			}
			int used = countUsed(files);
			if (files.isEmpty()) {
				return "none";
			}
			if (used == files.size()) {
				return String.format("%,d", files.size());
			}
			return String.format("%,d of %,d", used, files.size());
		}
	}

	/**
	 * Table of the sound files in one selected item, with their metadata.
	 */
	private class FileTableModel extends AbstractTableModel {

		private static final long serialVersionUID = 1L;

		private String[] colNames = {"Use", "File name", "Sub folder", "Start time", "Duration",
				"Sample rate", "Channels", "Bits", "Size (MB)", "Type"};

		private List<SoundFileInfo> files;

		private String root;

		void setFiles(String root, List<SoundFileInfo> files) {
			this.root = root;
			this.files = files;
			fireTableDataChanged();
		}

		@Override
		public int getRowCount() {
			return files == null ? 0 : files.size();
		}

		@Override
		public int getColumnCount() {
			return colNames.length;
		}

		@Override
		public String getColumnName(int column) {
			return colNames[column];
		}

		@Override
		public Class<?> getColumnClass(int columnIndex) {
			return columnIndex == 0 ? Boolean.class : String.class;
		}

		@Override
		public boolean isCellEditable(int rowIndex, int columnIndex) {
			return columnIndex == 0;
		}

		@Override
		public void setValueAt(Object aValue, int rowIndex, int columnIndex) {
			if (columnIndex == 0 && files != null) {
				setUsed(files.get(rowIndex), (Boolean) aValue);
				fireTableRowsUpdated(rowIndex, rowIndex);
				itemModel.fireTableRowsUpdated(0, Math.max(0, items.size()-1));
				updateFileLabel();
				updateTotals();
			}
		}

		@Override
		public Object getValueAt(int rowIndex, int columnIndex) {
			SoundFileInfo f = files.get(rowIndex);
			switch (columnIndex) {
			case 0: return isUsed(f);
			case 1: return f.getName();
			case 2: return f.getSubFolder(root);
			case 3: return f.getStartTimeString();
			case 4: return f.getDurationString();
			case 5: return f.getSampleRateString();
			case 6: return f.getChannelsString();
			case 7: return f.getBitDepthString();
			case 8: return f.getSizeString();
			case 9: return f.getType();
			}
			return null;
		}
	}

	/**
	 * Shows a file or folder icon next to each selected item.
	 */
	private class ItemPathRenderer extends DefaultTableCellRenderer {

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
			setToolTipText(f.exists() ? path : path + " (not found)");
			return this;
		}
	}

	/**
	 * Right aligns counts and shows a warning when a folder has no sound files.
	 */
	private class CountRenderer extends DefaultTableCellRenderer {

		private static final long serialVersionUID = 1L;

		private Icon warnIcon = UIManager.getIcon("OptionPane.warningIcon");

		@Override
		public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
				boolean hasFocus, int row, int column) {
			super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
			setHorizontalAlignment(SwingConstants.RIGHT);
			boolean none = "none".equals(value);
			setIcon(none && warnIcon != null ? new ScaledIcon(warnIcon, 14) : null);
			setToolTipText(none ? "No sound files were found here" : null);
			return this;
		}
	}

	/**
	 * Draws an icon at a smaller size.
	 */
	private static class ScaledIcon implements Icon {

		private Icon icon;

		private int size;

		ScaledIcon(Icon icon, int size) {
			this.icon = icon;
			this.size = size;
		}

		@Override
		public void paintIcon(Component c, java.awt.Graphics g, int x, int y) {
			java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
			g2.translate(x, y);
			g2.scale((double) size / icon.getIconWidth(), (double) size / icon.getIconHeight());
			icon.paintIcon(c, g2, 0, 0);
			g2.dispose();
		}

		@Override
		public int getIconWidth() {
			return size;
		}

		@Override
		public int getIconHeight() {
			return size;
		}
	}

	/**
	 * Accepts files and folders dragged from the system file manager.
	 */
	private class FileDropHandler extends TransferHandler {

		private static final long serialVersionUID = 1L;

		@Override
		public boolean canImport(TransferSupport support) {
			return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
		}

		@SuppressWarnings("unchecked")
		@Override
		public boolean importData(TransferSupport support) {
			if (!canImport(support)) {
				return false;
			}
			try {
				List<File> files = (List<File>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
				addPaths(files);
				return true;
			}
			catch (Exception e) {
				e.printStackTrace();
				return false;
			}
		}
	}
}
