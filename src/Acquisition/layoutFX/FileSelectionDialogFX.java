package Acquisition.layoutFX;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.ToLongFunction;

import org.controlsfx.control.ToggleSwitch;

import Acquisition.fileselect.FileSelection;
import Acquisition.fileselect.FileSelectionDialog;
import Acquisition.fileselect.SampleRateCheck;
import Acquisition.fileselect.SoundFileInfo;
import Acquisition.fileselect.SoundFileLister;
import Acquisition.pamAudio.PamAudioFileFilter;
import PamUtils.worker.filelist.WavFileType;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.control.cell.CheckBoxTableCell;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import pamViewFX.PamGuiManagerFX;
import pamViewFX.fxGlyphs.PamGlyphDude;
import pamViewFX.fxNodes.PamBorderPane;
import pamViewFX.fxNodes.PamButton;
import pamViewFX.fxNodes.PamHBox;
import pamViewFX.fxNodes.PamVBox;
import pamViewFX.fxNodes.pamDialogFX.PamDialogFX;

/**
 * JavaFX dialog for choosing any combination of sound files and folders for the
 * folder input system. The JavaFX equivalent of {@link FileSelectionDialog}: files
 * and folders can be added with the buttons or dragged in, and clicking a folder
 * shows its sound files with their metadata, where files can be deselected.
 */
public class FileSelectionDialogFX extends PamDialogFX<FileSelection> {

	private TableView<String> itemTable = new TableView<>();

	private TableView<FileRow> fileTable = new TableView<>();

	private HashMap<String, List<SoundFileInfo>> itemFiles = new HashMap<>();

	private HashSet<String> excluded = new HashSet<>();

	private PamButton addFiles, addFolder, removeButton, clearButton, selectAll, selectNone;

	private ToggleSwitch subFolders;

	private Label totalLabel, fileTableLabel, fileTableTitle, rateWarning;

	private ToLongFunction<File> startTimeFunction;

	private ExecutorService lister = Executors.newSingleThreadExecutor((r) -> {
		Thread t = new Thread(r, "Sound file listing FX");
		t.setDaemon(true);
		return t;
	});

	private volatile int listGeneration;

	private volatile int metadataGeneration;

	private String shownItem;

	private List<SoundFileInfo> shownFiles;

	private DirectoryChooser directoryChooser = new DirectoryChooser();

	private FileChooser fileChooser = new FileChooser();

	public FileSelectionDialogFX(Window owner, ToLongFunction<File> startTimeFunction) {
		super(owner, "Sound Files and Folders", StageStyle.DECORATED);
		this.startTimeFunction = startTimeFunction;

		// selected files and folders
		Label info = new Label("Everything in this list is processed together, in time order. "
				+ "Drag files or folders here, or use the buttons. Click a folder to see its sound files.");
		info.setWrapText(true);

		TableColumn<String, String> pathCol = new TableColumn<>("File or folder");
		pathCol.setCellValueFactory((c) -> new ReadOnlyObjectWrapper<>(c.getValue()));
		pathCol.setCellFactory((c) -> new TableCell<String, String>() {
			@Override
			protected void updateItem(String item, boolean empty) {
				super.updateItem(item, empty);
				if (empty || item == null) {
					setText(null);
					setGraphic(null);
					return;
				}
				setText(item);
				boolean dir = new File(item).isDirectory();
				setGraphic(PamGlyphDude.createPamIcon(dir ? "mdi2f-folder" : "mdi2f-file-music", PamGuiManagerFX.iconSize));
			}
		});
		pathCol.setPrefWidth(480);
		TableColumn<String, String> countCol = new TableColumn<>("Sound files");
		countCol.setCellValueFactory((c) -> new ReadOnlyObjectWrapper<>(describeCount(c.getValue())));
		countCol.setCellFactory((c) -> new TableCell<String, String>() {
			@Override
			protected void updateItem(String item, boolean empty) {
				super.updateItem(item, empty);
				setText(empty ? null : item);
				setGraphic(!empty && "none".equals(item) ?
						PamGlyphDude.createPamIcon("mdi2a-alert", PamGuiManagerFX.iconSize) : null);
				setStyle("-fx-alignment: CENTER-RIGHT;");
			}
		});
		countCol.setPrefWidth(110);
		itemTable.getColumns().add(pathCol);
		itemTable.getColumns().add(countCol);
		itemTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
		itemTable.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
		itemTable.setPrefHeight(160);
		itemTable.setPlaceholder(new Label("Drag sound files or folders here, or use the buttons"));
		itemTable.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> {
			if (n != null) {
				showItemFiles(n);
			}
			enableControls();
		});
		itemTable.setOnDragOver((e) -> {
			if (e.getDragboard().hasFiles()) {
				e.acceptTransferModes(TransferMode.COPY_OR_MOVE);
			}
			e.consume();
		});
		itemTable.setOnDragDropped((e) -> {
			boolean ok = false;
			if (e.getDragboard().hasFiles()) {
				addPaths(e.getDragboard().getFiles());
				ok = true;
			}
			e.setDropCompleted(ok);
			e.consume();
		});

		addFiles = makeButton("Add files...", "mdi2f-file-plus", "Add one or more sound files");
		addFiles.setOnAction((a) -> addFiles());
		addFolder = makeButton("Add folder...", "mdi2f-folder-plus", "Add a folder of sound files");
		addFolder.setOnAction((a) -> addFolder());
		removeButton = makeButton("Remove", "mdi2m-minus", "Remove the highlighted files and folders");
		removeButton.setOnAction((a) -> {
			List<String> sel = new ArrayList<>(itemTable.getSelectionModel().getSelectedItems());
			itemTable.getItems().removeAll(sel);
			if (sel.contains(shownItem)) {
				showItemFiles(null);
			}
			updateTotals();
		});
		clearButton = makeButton("Clear", "mdi2d-delete-outline", "Remove everything from the list");
		clearButton.setOnAction((a) -> {
			itemTable.getItems().clear();
			showItemFiles(null);
			updateTotals();
		});
		PamVBox buttons = new PamVBox(addFiles, addFolder, removeButton, clearButton);
		buttons.setSpacing(5);

		PamHBox itemBox = new PamHBox(itemTable, buttons);
		itemBox.setSpacing(5);
		HBox.setHgrow(itemTable, Priority.ALWAYS);

		subFolders = new ToggleSwitch();
		subFolders.setMaxWidth(30);
		subFolders.selectedProperty().addListener((obs, o, n) -> relistAll());
		Region spacer = new Region();
		HBox.setHgrow(spacer, Priority.ALWAYS);
		PamHBox subBox = new PamHBox(subFolders, new Label("Include sub folders"), spacer, totalLabel = new Label());
		subBox.setSpacing(5);

		rateWarning = new Label();
		rateWarning.setWrapText(true);
		rateWarning.setGraphic(PamGlyphDude.createPamIcon("mdi2a-alert", PamGuiManagerFX.iconSize));
		rateWarning.setVisible(false);
		rateWarning.setManaged(false);

		PamVBox top = new PamVBox(info, itemBox, subBox, rateWarning);
		top.setSpacing(5);
		VBoxGrow(itemBox);

		// sound files in the highlighted item
		fileTableTitle = new Label("Sound files (click a folder above to see its files)");
		PamGuiManagerFX.titleFont2style(fileTableTitle);
		makeFileColumns();
		fileTable.setEditable(true);
		fileTable.setPrefHeight(240);
		fileTable.setPlaceholder(new Label(""));
		selectAll = new PamButton("Select all");
		selectAll.setOnAction((a) -> setAllShown(true));
		selectNone = new PamButton("Select none");
		selectNone.setOnAction((a) -> setAllShown(false));
		selectAll.setTooltip(new Tooltip("Use every file in this list"));
		selectNone.setTooltip(new Tooltip("Use none of the files in this list"));
		PamHBox fileButtons = new PamHBox(selectAll, selectNone, fileTableLabel = new Label());
		fileButtons.setSpacing(5);
		fileButtons.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
		PamVBox bottom = new PamVBox(fileTableTitle, fileTable, fileButtons);
		bottom.setSpacing(5);
		VBoxGrow(fileTable);

		SplitPane split = new SplitPane(top, bottom);
		split.setOrientation(Orientation.VERTICAL);
		split.setDividerPositions(0.45);

		PamBorderPane holder = new PamBorderPane(split);
		holder.setPadding(new Insets(5));
		holder.setPrefSize(820, 620);
		setContent(holder);
		setResizable(true);

		setOnHidden((e) -> {
			listGeneration++;
			metadataGeneration++;
			lister.shutdownNow();
		});
	}

	private static void VBoxGrow(javafx.scene.Node node) {
		javafx.scene.layout.VBox.setVgrow(node, Priority.ALWAYS);
	}

	private PamButton makeButton(String text, String icon, String tip) {
		PamButton b = new PamButton(text);
		b.setGraphic(PamGlyphDude.createPamIcon(icon, PamGuiManagerFX.iconSize));
		b.setTooltip(new Tooltip(tip));
		b.setMaxWidth(Double.MAX_VALUE);
		b.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
		return b;
	}

	private void makeFileColumns() {
		TableColumn<FileRow, Boolean> useCol = new TableColumn<>("Use");
		useCol.setCellValueFactory((c) -> c.getValue().use);
		useCol.setCellFactory(CheckBoxTableCell.forTableColumn(useCol));
		useCol.setEditable(true);
		useCol.setPrefWidth(45);
		fileTable.getColumns().add(useCol);
		addStringColumn("File name", 220, (r) -> r.info.getName());
		addStringColumn("Sub folder", 90, (r) -> r.info.getSubFolder(shownItem));
		addStringColumn("Start time", 150, (r) -> r.info.getStartTimeString());
		addStringColumn("Duration", 70, (r) -> r.info.getDurationString());
		addStringColumn("Sample rate", 85, (r) -> r.info.getSampleRateString());
		addStringColumn("Channels", 65, (r) -> r.info.getChannelsString());
		addStringColumn("Bits", 45, (r) -> r.info.getBitDepthString());
		addStringColumn("Size (MB)", 70, (r) -> r.info.getSizeString());
		addStringColumn("Type", 45, (r) -> r.info.getType());
	}

	private void addStringColumn(String name, double width, java.util.function.Function<FileRow, String> value) {
		TableColumn<FileRow, String> col = new TableColumn<>(name);
		col.setCellValueFactory((c) -> new SimpleStringProperty(value.apply(c.getValue())));
		col.setPrefWidth(width);
		col.setEditable(false);
		fileTable.getColumns().add(col);
	}

	/**
	 * Set the file or folder whose sound files are shown when the dialog opens.
	 * Call before showDialog.
	 * @param showItem file or folder, or null for the first one.
	 */
	public void setShowItem(String showItem) {
		this.showItem = showItem;
	}

	private String showItem;

	@Override
	public void setParams(FileSelection input) {
		itemTable.getItems().clear();
		excluded.clear();
		if (input != null) {
			if (input.items != null) {
				for (String s : input.items) {
					if (s != null && !itemTable.getItems().contains(s)) {
						itemTable.getItems().add(s);
					}
				}
			}
			if (input.excluded != null) {
				for (String s : input.excluded) {
					excluded.add(s);
				}
			}
			subFolders.setSelected(input.subFolders);
		}
		relistAll();
		if (showItem != null && itemTable.getItems().contains(showItem)) {
			itemTable.getSelectionModel().select(showItem);
		}
		else if (!itemTable.getItems().isEmpty()) {
			itemTable.getSelectionModel().select(0);
		}
		enableControls();
	}

	@Override
	public FileSelection getParams() {
		if (itemTable.getItems().isEmpty()) {
			return null;
		}
		LinkedHashSet<String> unique = new LinkedHashSet<>(itemTable.getItems());
		return new FileSelection(unique.toArray(new String[0]), subFolders.isSelected(),
				SoundFileLister.pruneExcluded(excluded, unique));
	}

	@Override
	public void showParamsWarning() {
		PamDialogFX.showWarning(null, "Sound Files and Folders", "Add at least one sound file or folder to the list");
	}

	private void addPaths(List<File> files) {
		String first = null;
		for (File f : files) {
			String path = f.getAbsolutePath();
			if (itemTable.getItems().contains(path)) {
				continue;
			}
			itemTable.getItems().add(path);
			if (first == null) first = path;
			listItem(path, listGeneration);
		}
		if (first != null) {
			itemTable.getSelectionModel().clearSelection();
			itemTable.getSelectionModel().select(first);
		}
		updateTotals();
	}

	private File lastFolder() {
		List<String> items = itemTable.getItems();
		if (items.isEmpty()) return null;
		File p = new File(items.get(items.size()-1)).getParentFile();
		return (p != null && p.isDirectory()) ? p : null;
	}

	private void addFiles() {
		fileChooser.setTitle("Add sound files");
		fileChooser.getExtensionFilters().clear();
		PamAudioFileFilter filter = new PamAudioFileFilter();
		ArrayList<String> exts = new ArrayList<>();
		for (String ext : filter.getFileExtensions()) {
			exts.add("*" + ext);
		}
		fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Sound files", exts));
		if (lastFolder() != null) {
			fileChooser.setInitialDirectory(lastFolder());
		}
		List<File> files = fileChooser.showOpenMultipleDialog(getOwner());
		if (files != null) {
			addPaths(files);
		}
	}

	private void addFolder() {
		directoryChooser.setTitle("Add a folder of sound files");
		if (lastFolder() != null) {
			directoryChooser.setInitialDirectory(lastFolder());
		}
		File folder = directoryChooser.showDialog(getOwner());
		if (folder != null) {
			addPaths(List.of(folder));
		}
	}

	private void relistAll() {
		int gen = ++listGeneration;
		itemFiles.clear();
		for (String item : itemTable.getItems()) {
			listItem(item, gen);
		}
		itemTable.refresh();
		showItemFiles(shownItem);
		updateTotals();
	}

	private void listItem(String item, int gen) {
		boolean sub = subFolders.isSelected();
		lister.submit(() -> {
			if (gen != listGeneration) return;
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
			if (!infos.isEmpty()) {
				infos.get(0).load(startTimeFunction);
				infos.get(infos.size()-1).load(startTimeFunction);
			}
			Platform.runLater(() -> {
				if (gen != listGeneration) return;
				itemFiles.put(item, infos);
				itemTable.refresh();
				if (item.equals(shownItem)) {
					showItemFiles(item);
				}
				updateTotals();
			});
		});
	}

	private String describeCount(String item) {
		List<SoundFileInfo> files = itemFiles.get(item);
		if (files == null) return "searching...";
		if (files.isEmpty()) return "none";
		int used = countUsed(files);
		if (used == files.size()) return String.format("%,d", files.size());
		return String.format("%,d of %,d", used, files.size());
	}

	private int countUsed(List<SoundFileInfo> files) {
		int n = 0;
		for (SoundFileInfo f : files) {
			if (!excluded.contains(f.file.getAbsolutePath())) n++;
		}
		return n;
	}

	private void showItemFiles(String item) {
		shownItem = item;
		List<SoundFileInfo> files = item == null ? null : itemFiles.get(item);
		int gen = ++metadataGeneration;
		if (files != shownFiles || files == null) {
			shownFiles = files;
			ArrayList<FileRow> rows = new ArrayList<>();
			if (files != null) {
				for (SoundFileInfo f : files) {
					rows.add(new FileRow(f));
				}
			}
			fileTable.getItems().setAll(rows);
		}
		fileTableTitle.setText(item == null ? "Sound files (click a folder above to see its files)" : "Sound files in " + item);
		updateFileLabel();
		if (files != null && !files.isEmpty()) {
			Thread t = new Thread(() -> loadMetadata(files, gen), "Sound file metadata");
			t.setDaemon(true);
			t.start();
		}
	}

	private void loadMetadata(List<SoundFileInfo> files, int gen) {
		long lastRefresh = System.currentTimeMillis();
		for (SoundFileInfo f : files) {
			if (gen != metadataGeneration) return;
			f.load(startTimeFunction);
			if (System.currentTimeMillis() - lastRefresh > 250) {
				lastRefresh = System.currentTimeMillis();
				Platform.runLater(() -> {
					if (gen == metadataGeneration) {
						fileTable.refresh();
						updateRateWarning();
					}
				});
			}
		}
		Platform.runLater(() -> {
			if (gen == metadataGeneration) {
				fileTable.refresh();
				updateRateWarning();
			}
		});
	}

	private void setAllShown(boolean use) {
		for (FileRow r : fileTable.getItems()) {
			r.use.set(use);
		}
	}

	private void enableControls() {
		removeButton.setDisable(itemTable.getSelectionModel().getSelectedItems().isEmpty());
		clearButton.setDisable(itemTable.getItems().isEmpty());
	}

	private void updateFileLabel() {
		boolean has = shownFiles != null && !shownFiles.isEmpty();
		selectAll.setDisable(!has);
		selectNone.setDisable(!has);
		if (shownItem != null && shownFiles == null) {
			fileTableLabel.setText("Searching for sound files...");
		}
		else if (!has) {
			fileTableLabel.setText(shownItem == null ? "" : "No sound files found");
		}
		else {
			fileTableLabel.setText(String.format("%d of %d files selected", countUsed(shownFiles), shownFiles.size()));
		}
	}

	private void updateTotals() {
		int nFolders = 0, nFiles = 0, nSound = 0;
		boolean searching = false;
		for (String item : itemTable.getItems()) {
			if (new File(item).isDirectory()) nFolders++; else nFiles++;
			List<SoundFileInfo> files = itemFiles.get(item);
			if (files == null) searching = true;
			else nSound += countUsed(files);
		}
		if (itemTable.getItems().isEmpty()) {
			totalLabel.setText("Nothing selected");
		}
		else {
			totalLabel.setText(String.format("Total: %s%d sound file%s from %s", searching ? "at least " : "",
					nSound, nSound == 1 ? "" : "s", FileSelectionDialog.describeCounts(nFolders, nFiles)));
		}
		enableControls();
		updateRateWarning();
	}

	private void updateRateWarning() {
		ArrayList<SoundFileInfo> all = new ArrayList<>();
		for (String item : itemTable.getItems()) {
			List<SoundFileInfo> files = itemFiles.get(item);
			if (files != null) {
				for (SoundFileInfo f : files) {
					if (!excluded.contains(f.file.getAbsolutePath())) all.add(f);
				}
			}
		}
		String warning = SampleRateCheck.makeWarning(SampleRateCheck.countRates(all), true);
		rateWarning.setVisible(warning != null);
		rateWarning.setManaged(warning != null);
		if (warning != null) {
			int dot = warning.indexOf(". ");
			rateWarning.setText(warning.substring(0, dot+1) + " Consider adding a Decimator module to bring all "
					+ "the data to a common sample rate.");
			rateWarning.setTooltip(new Tooltip(warning));
			rateWarning.getTooltip().setWrapText(true);
			rateWarning.getTooltip().setMaxWidth(400);
		}
	}

	/**
	 * A row in the sound file table.
	 */
	private class FileRow {

		final SoundFileInfo info;

		final BooleanProperty use;

		FileRow(SoundFileInfo info) {
			this.info = info;
			use = new SimpleBooleanProperty(!excluded.contains(info.file.getAbsolutePath()));
			use.addListener((obs, o, n) -> {
				if (n) {
					excluded.remove(info.file.getAbsolutePath());
				}
				else {
					excluded.add(info.file.getAbsolutePath());
				}
				itemTable.refresh();
				updateFileLabel();
				updateTotals();
			});
		}
	}
}
