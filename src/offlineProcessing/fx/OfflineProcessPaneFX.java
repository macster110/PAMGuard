package offlineProcessing.fx;

import java.util.ArrayList;
import java.util.List;

import PamController.PamConfiguration;
import PamController.PamController;
import PamUtils.PamCalendar;
import PamguardMVC.PamDataBlock;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import pamViewFX.fxNodes.utilityPanes.PamToggleSwitch;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import offlineProcessing.OfflineTask;
import offlineProcessing.OfflineTaskGroup;
import offlineProcessing.TaskActivity;
import offlineProcessing.TaskGroupParams;
import offlineProcessing.TaskMonitor;
import offlineProcessing.TaskMonitorData;
import offlineProcessing.TaskStatus;

/**
 * A JavaFX pane for offline reprocessing that shows all available offline
 * tasks from all modules in a single unified pane. Tasks are displayed
 * grouped by their existing {@link OfflineTaskGroup} so that the existing
 * processing infrastructure is reused directly.
 * <p>
 * The user can select tasks across multiple task groups. Groups that have
 * at least one selected task will be run sequentially when the user presses
 * Start.
 * <p>
 * Can be used either as a standalone dialog (via {@link #showDialog(Window)})
 * or as an embeddable pane (via {@link #createContentPane()}) for use inside
 * a hiding pane or similar container.
 * 
 * @author Jamie Macaulay
 */
public class OfflineProcessPaneFX {

	/**
	 * The stage for dialog mode (null when used as embedded pane).
	 */
	private Stage stage;

	/**
	 * Container for the task group panels.
	 */
	private VBox taskGroupContainer;

	/**
	 * Data selection combo box (Loaded Data, All Data, New Data, Select Data).
	 */
	private ComboBox<String> dataSelectionCombo;

	/**
	 * Delete old data check box.
	 */
	private PamToggleSwitch deleteOldDataCheck;

	/**
	 * Notes text area.
	 */
	private TextArea notesArea;

	/**
	 * Start time text field for specific time period selection.
	 */
	private TextField startTimeField;

	/**
	 * End time text field for specific time period selection.
	 */
	private TextField endTimeField;

	/**
	 * Container for date selection controls (shown/hidden based on combo
	 * selection).
	 */
	private VBox dateSelectionPane;

	/**
	 * Status label.
	 */
	private Label statusLabel;

	/**
	 * Current file / info label.
	 */
	private Label currentFileLabel;

	/**
	 * Progress bar for progress through loaded data.
	 */
	private ProgressBar loadedProgress;

	/**
	 * Progress bar for overall / global progress.
	 */
	private ProgressBar globalProgress;

	/**
	 * Start button.
	 */
	private Button startButton;

	/**
	 * Close / stop button.
	 */
	private Button closeButton;

	/**
	 * List of task group UI entries, each wrapping an existing OfflineTaskGroup.
	 */
	private List<TaskGroupEntry> taskGroupEntries = new ArrayList<>();

	/**
	 * Current processing status.
	 */
	private volatile TaskStatus currentStatus = TaskStatus.IDLE;

	/**
	 * The task group currently being processed (if any).
	 */
	private OfflineTaskGroup runningTaskGroup;

	/**
	 * Index of the currently running group in the sequential processing queue.
	 */
	private int currentRunIndex = 0;

	/**
	 * Optional callback invoked when the user closes or finishes processing.
	 * Used when the pane is embedded (e.g. in a hiding pane) rather than
	 * shown as a dialog.
	 */
	private Runnable onCloseCallback;

	/**
	 * Index of the time chunks option in the data selection combo box.
	 */
	private static final int TIME_CHUNKS = TaskGroupParams.PROCESS_TME_CHUNKS;

	/**
	 * Time chunks to process when the time chunks option is selected.
	 */
	private ArrayList<long[]> timeChunks = new ArrayList<>();

	/**
	 * Says what time chunks will be processed.
	 */
	private Label timeChunkLabel;

	/**
	 * Window holding the data timeline, created when first shown.
	 */
	private Stage timelineStage;

	/**
	 * The data timeline.
	 */
	private DataOverviewPane timelinePane;

	/**
	 * Data selection combo box in the timeline window, kept in step with the one in
	 * this pane.
	 */
	private ComboBox<String> timelineDataCombo;

	/**
	 * Show the offline processing dialog as a standalone window.
	 * 
	 * @param owner the owner window (can be null).
	 */
	public static void showDialog(Window owner) {
		OfflineProcessPaneFX pane = new OfflineProcessPaneFX();
		pane.createAndShow(owner);
	}

	/**
	 * Create the content pane for embedding in another container (e.g. a
	 * hiding pane). The returned Node contains all the controls.
	 * Call {@link #setOnClose(Runnable)} before or after to receive close
	 * notifications.
	 * 
	 * @return the content node.
	 */
	public Node createContentPane() {
		Node content = buildContent();
		populateTasks();
		enableControls();
		return content;
	}

	/**
	 * Set a callback to be invoked when the user presses Close or processing
	 * completes/stops.
	 * 
	 * @param onClose the callback.
	 */
	public void setOnClose(Runnable onClose) {
		this.onCloseCallback = onClose;
	}

	/**
	 * Create and show the dialog (standalone mode).
	 */
	private void createAndShow(Window owner) {
		stage = new Stage();
		stage.initModality(Modality.WINDOW_MODAL);
		if (owner != null) {
			stage.initOwner(owner);
		}
		stage.setTitle("Offline Reprocessing");

		Node content = buildContent();

		ScrollPane scrollPane = new ScrollPane(content);
		scrollPane.setFitToWidth(true);
		scrollPane.setFitToHeight(false);

		Scene scene = new Scene(scrollPane, 550, 700);
		stage.setScene(scene);
		stage.setResizable(true);

		populateTasks();
		enableControls();

		stage.show();
	}

	/**
	 * Build the content VBox containing all sections.
	 */
	private Node buildContent() {
		VBox root = new VBox(10);
		root.setPadding(new Insets(10));

		root.getChildren().add(createDataOptionsPane());
		root.getChildren().add(createTasksPane());
		root.getChildren().add(createNotesPane());
		// progress is shown in the loading bar at the top of the window.
		createProgressPane();
		root.getChildren().add(createButtonPane());

		ScrollPane scrollPane = new ScrollPane(root);
		scrollPane.setFitToWidth(true);
		scrollPane.setFitToHeight(true);

		return scrollPane;
	}

	/**
	 * A small information icon which explains the data options when the mouse is
	 * over it.
	 */
	private Node createDataInfoIcon() {
		Label info = new Label();
		info.setGraphic(pamViewFX.fxGlyphs.PamGlyphDude.createPamIcon("mdi2i-information-outline", pamViewFX.PamGuiManagerFX.iconSize));
		Tooltip tip = new Tooltip(
				"Loaded Data: process only the data currently loaded in the viewer.\n"
				+ "All Data: process all data in the project.\n"
				+ "New Data: process data after the end of the last completed run.\n"
				+ "Select Data: process data between a start and end time.\n"
				+ "Time Chunks: process data in time chunks added on the timeline.");
		tip.setShowDelay(javafx.util.Duration.millis(100));
		tip.setShowDuration(javafx.util.Duration.INDEFINITE);
		info.setTooltip(tip);
		return info;
	}

	/**
	 * Create the data options pane (data selection combo, delete old data, date
	 * fields).
	 */
	private VBox createDataOptionsPane() {
		VBox content = new VBox(5);
		content.setPadding(new Insets(5));

		HBox dataSelRow = new HBox(10);
		dataSelRow.setAlignment(Pos.CENTER_LEFT);
		dataSelectionCombo = new ComboBox<>();
		dataSelectionCombo.getItems().addAll("Loaded Data", "All Data",
				"New Data", "Select Data", "Time Chunks");
		dataSelectionCombo.getSelectionModel().select(0);
		dataSelectionCombo.setOnAction(e -> onDataSelectionChanged());
		HBox.setHgrow(dataSelectionCombo, Priority.ALWAYS);
		dataSelectionCombo.setMaxWidth(Double.MAX_VALUE);
		Button timelineButton = new Button();
		timelineButton.setGraphic(pamViewFX.fxGlyphs.PamGlyphDude.createPamIcon("mdi2c-chart-timeline-variant", pamViewFX.PamGuiManagerFX.iconSize));
		timelineButton.setTooltip(new Tooltip("Show a timeline of all the data and the data which will be processed. "
				+ "Drag on the timeline to add time chunks to process."));
		timelineButton.setOnAction(e -> showTimeline());
		dataSelRow.getChildren().addAll(dataSelectionCombo, timelineButton, createDataInfoIcon());
		content.getChildren().add(dataSelRow);

		// Date selection pane (for "Select Data" option).
		dateSelectionPane = new VBox(5);
		dateSelectionPane.setPadding(new Insets(5, 0, 0, 0));

		GridPane dateGrid = new GridPane();
		dateGrid.setHgap(10);
		dateGrid.setVgap(5);
		dateGrid.add(new Label("Start time:"), 0, 0);
		startTimeField = new TextField();
		startTimeField.setPrefColumnCount(20);
		dateGrid.add(startTimeField, 1, 0);
		dateGrid.add(new Label("End time:"), 0, 1);
		endTimeField = new TextField();
		endTimeField.setPrefColumnCount(20);
		dateGrid.add(endTimeField, 1, 1);
		dateSelectionPane.getChildren().add(dateGrid);
		dateSelectionPane.setVisible(false);
		dateSelectionPane.setManaged(false);
		content.getChildren().add(dateSelectionPane);
		startTimeField.textProperty().addListener((obs, o, n) -> updateTimeline());
		endTimeField.textProperty().addListener((obs, o, n) -> updateTimeline());

		// Time chunk summary (for the "Time Chunks" option).
		timeChunkLabel = new Label();
		timeChunkLabel.setWrapText(true);
		timeChunkLabel.setVisible(false);
		timeChunkLabel.setManaged(false);
		content.getChildren().add(timeChunkLabel);

		deleteOldDataCheck = new PamToggleSwitch("Delete old database entries");
		deleteOldDataCheck.setTooltip(new Tooltip(
				"Delete old data entries in the corresponding database table\n"
						+ "(Binary file data will always be overwritten)"));
		content.getChildren().add(deleteOldDataCheck);

		VBox titledPane = section("Data Options", content);
		return titledPane;
	}

	/**
	 * Handle changes to the data selection combo box.
	 */
	private void onDataSelectionChanged() {
		int sel = dataSelectionCombo.getSelectionModel().getSelectedIndex();
		boolean showDates = (sel == TaskGroupParams.PROCESS_SPECIFICPERIOD);
		dateSelectionPane.setVisible(showDates);
		dateSelectionPane.setManaged(showDates);
		boolean showChunks = (sel == TIME_CHUNKS);
		timeChunkLabel.setVisible(showChunks);
		timeChunkLabel.setManaged(showChunks);
		updateTimeChunkLabel();
		if (timelineDataCombo != null && timelineDataCombo.getSelectionModel().getSelectedIndex() != sel) {
			timelineDataCombo.getSelectionModel().select(sel);
		}
		updateTimeline();
	}

	/**
	 * Say how many time chunks there are.
	 */
	private void updateTimeChunkLabel() {
		if (timeChunkLabel == null) {
			return;
		}
		if (timeChunks.isEmpty()) {
			timeChunkLabel.setText("No time chunks. Open the timeline and drag on it to add time chunks.");
			timeChunkLabel.setTooltip(null);
			return;
		}
		long total = 0;
		for (long[] c : timeChunks) {
			total += c[1] - c[0];
		}
		timeChunkLabel.setText(String.format("%d time chunk%s, %s in total", timeChunks.size(),
				timeChunks.size() == 1 ? "" : "s", DataOverviewPane.formatSpan(total)));
		StringBuilder tip = new StringBuilder();
		for (long[] c : timeChunks) {
			if (tip.length() > 0) {
				tip.append("\n");
			}
			tip.append(PamCalendar.formatDateTime(c[0])).append(" to ").append(PamCalendar.formatDateTime(c[1]));
		}
		timeChunkLabel.setTooltip(new Tooltip(tip.toString()));
	}

	/**
	 * Show the timeline of the data, creating the window the first time.
	 */
	private void showTimeline() {
		if (timelineStage == null) {
			timelinePane = new DataOverviewPane();
			timelinePane.setOnChunksChanged((chunks) -> {
				timeChunks = new ArrayList<>(chunks);
				if (dataSelectionCombo.getSelectionModel().getSelectedIndex() != TIME_CHUNKS) {
					dataSelectionCombo.getSelectionModel().select(TIME_CHUNKS);
				}
				onDataSelectionChanged();
			});

			timelineDataCombo = new ComboBox<>(dataSelectionCombo.getItems());
			timelineDataCombo.setTooltip(new Tooltip("The data to process"));
			timelineDataCombo.getSelectionModel().select(dataSelectionCombo.getSelectionModel().getSelectedIndex());
			timelineDataCombo.setOnAction((e) -> {
				int sel = timelineDataCombo.getSelectionModel().getSelectedIndex();
				if (sel >= 0 && sel != dataSelectionCombo.getSelectionModel().getSelectedIndex()) {
					dataSelectionCombo.getSelectionModel().select(sel);
					onDataSelectionChanged();
				}
			});
			Region gap = new Region();
			gap.setMinWidth(15);
			timelinePane.addToolBarNodes(new Label("Process"), timelineDataCombo, gap);

			Scene scene = new Scene(timelinePane, 1100, 320);
			try {
				scene.getStylesheets().addAll(pamViewFX.PamGuiManagerFX.getInstance().getPamDialogCSS());
			}
			catch (Exception e) {
				e.printStackTrace();
			}
			timelineStage = new Stage();
			timelineStage.setTitle("Offline processing data");
			Window owner = null;
			if (stage != null) {
				owner = stage;
			}
			else if (dataSelectionCombo.getScene() != null) {
				owner = dataSelectionCombo.getScene().getWindow();
			}
			if (owner != null) {
				timelineStage.initOwner(owner);
			}
			timelineStage.setScene(scene);
			pamViewFX.fxNodes.utilsFX.FrostUtilsFX.frostWhileShowing(timelineStage, owner);
		}
		timelinePane.setStreams(DataOverviewPane.findStreams());
		timelinePane.setTimeChunks(timeChunks);
		updateTimeline();
		timelineStage.show();
		timelineStage.toFront();
	}

	/**
	 * @return the timeline pane, or null if it has not been shown.
	 */
	public DataOverviewPane getTimelinePane() {
		return timelinePane;
	}

	/**
	 * Show the data which will be processed on the timeline.
	 */
	private void updateTimeline() {
		if (timelinePane == null) {
			return;
		}
		int choice = dataSelectionCombo.getSelectionModel().getSelectedIndex();
		List<long[]> ranges = new ArrayList<>();
		long[] loaded = null;
		for (TaskGroupEntry entry : taskGroupEntries) {
			PamDataBlock primary = entry.taskGroup.getPrimaryDataBlock();
			if (primary == null) {
				continue;
			}
			long loadedStart = primary.getCurrentViewDataStart();
			long loadedEnd = primary.getCurrentViewDataEnd();
			if (loaded == null && loadedEnd > loadedStart) {
				loaded = new long[] {loadedStart, loadedEnd};
			}
			long mapStart = Long.MIN_VALUE;
			long mapEnd = Long.MAX_VALUE;
			dataMap.OfflineDataMap dataMap = primary.getPrimaryDataMap();
			if (dataMap != null && dataMap.getNumMapPoints() > 0) {
				mapStart = dataMap.getFirstDataTime();
				mapEnd = dataMap.getLastDataTime();
			}
			switch (choice) {
			case TaskGroupParams.PROCESS_LOADED:
				ranges.add(new long[] {loadedStart, loadedEnd});
				break;
			case TaskGroupParams.PROCESS_ALL:
				ranges.add(new long[] {mapStart, mapEnd});
				break;
			case TaskGroupParams.PROCESS_NEW:
				long newStart = entry.taskGroup.getNewDataStartTime();
				ranges.add(new long[] {newStart, mapEnd});
				break;
			default:
				break;
			}
		}
		if (choice == TaskGroupParams.PROCESS_SPECIFICPERIOD) {
			long start = PamCalendar.msFromDateString(startTimeField.getText());
			long end = PamCalendar.msFromDateString(endTimeField.getText());
			if (start >= 0 && end > start) {
				ranges.add(new long[] {start, end});
			}
		}
		else if (choice == TIME_CHUNKS) {
			ranges.addAll(timeChunks);
		}
		timelinePane.setProcessRanges(DataOverviewPane.mergeSegments(ranges), loaded);
		timelinePane.setTimeChunks(timeChunks);
	}

	/**
	 * Create the tasks pane which will contain all task groups.
	 */
	private VBox createTasksPane() {
		taskGroupContainer = new VBox(5);
		taskGroupContainer.setPadding(new Insets(5));

		VBox titledPane = section("Tasks", taskGroupContainer);
		return titledPane;
	}

	/**
	 * Create the notes pane.
	 */
	private VBox createNotesPane() {
		notesArea = new TextArea();
		notesArea.setPrefRowCount(2);
		notesArea.setPromptText(
				"Notes to add to database record of completed tasks");
		notesArea.setWrapText(true);

		VBox titledPane = section("Notes", notesArea);
		return titledPane;
	}

	/**
	 * Create the progress pane.
	 */
	private VBox createProgressPane() {
		VBox content = new VBox(5);
		content.setPadding(new Insets(5));

		statusLabel = new Label(" ");
		currentFileLabel = new Label(" ");

		GridPane progressGrid = new GridPane();
		progressGrid.setHgap(10);
		progressGrid.setVgap(5);

		progressGrid.add(new Label("File:"), 0, 0);
		loadedProgress = new ProgressBar(0);
		loadedProgress.setMaxWidth(Double.MAX_VALUE);
		GridPane.setHgrow(loadedProgress, Priority.ALWAYS);
		progressGrid.add(loadedProgress, 1, 0);

		progressGrid.add(new Label("All Data:"), 0, 1);
		globalProgress = new ProgressBar(0);
		globalProgress.setMaxWidth(Double.MAX_VALUE);
		GridPane.setHgrow(globalProgress, Priority.ALWAYS);
		progressGrid.add(globalProgress, 1, 1);

		content.getChildren().addAll(statusLabel, currentFileLabel,
				progressGrid);

		VBox titledPane = section("Progress", content);
		return titledPane;
	}

	/**
	 * Create the button pane with Start and Close buttons.
	 */
	private HBox createButtonPane() {
		HBox buttonBox = new HBox(10);
		buttonBox.setAlignment(Pos.CENTER_RIGHT);
		buttonBox.setPadding(new Insets(5, 0, 0, 0));

		startButton = new Button("Start");
		startButton.getStyleClass().add("accent");
		startButton.setDefaultButton(true);
		startButton.setOnAction(e -> startProcessing());

		closeButton = new Button("Close");
		closeButton.setOnAction(e -> closeOrStop());

		buttonBox.getChildren().addAll(startButton, closeButton);
		return buttonBox;
	}

	/**
	 * Populate the task list from all existing offline task groups across all
	 * modules. Each existing {@link OfflineTaskGroup} becomes a collapsible
	 * section with check boxes for each of its tasks.
	 */
	private void populateTasks() {
		taskGroupContainer.getChildren().clear();
		taskGroupEntries.clear();

		PamConfiguration config = PamController.getInstance()
				.getPamConfiguration();
		ArrayList<OfflineTaskGroup> allGroups = config
				.getAllOfflineTaskGroups();

		if (allGroups == null || allGroups.isEmpty()) {
			taskGroupContainer.getChildren()
					.add(new Label("No offline tasks available."));
			return;
		}

		for (OfflineTaskGroup taskGroup : allGroups) {
			if (taskGroup.getNTasks() == 0) {
				continue;
			}

			// Build a descriptive label for this group.
			PamDataBlock primaryBlock = taskGroup.getPrimaryDataBlock();
			String groupLabel = taskGroup.getUnitName();
			if (primaryBlock != null) {
				groupLabel += " (" + primaryBlock.getDataName() + ")";
			}

			// Create UI entry for this group.
			TaskGroupEntry groupEntry = new TaskGroupEntry(taskGroup,
					groupLabel);
			taskGroupEntries.add(groupEntry);
			taskGroupContainer.getChildren().add(groupEntry.getNode());
		}

		if (taskGroupEntries.isEmpty()) {
			taskGroupContainer.getChildren()
					.add(new Label("No offline tasks available."));
		}
		// start with any time chunks already set for a task group.
		for (TaskGroupEntry entry : taskGroupEntries) {
			ArrayList<long[]> chunks = entry.taskGroup.getTaskGroupParams().timeChunks;
			if (chunks != null && !chunks.isEmpty()) {
				timeChunks = new ArrayList<>();
				for (long[] c : chunks) {
					timeChunks.add(new long[] {c[0], c[1]});
				}
				break;
			}
		}
		updateTimeChunkLabel();
	}

	/**
	 * Enable or disable controls based on the current status.
	 */
	private void enableControls() {
		boolean notRunning = currentStatus != TaskStatus.RUNNING;

		dataSelectionCombo.setDisable(!notRunning);
		deleteOldDataCheck.setDisable(!notRunning);
		notesArea.setDisable(!notRunning);
		startTimeField.setDisable(!notRunning);
		endTimeField.setDisable(!notRunning);

		// Count selected tasks and update check box / button states.
		int selectedCount = 0;
		for (TaskGroupEntry entry : taskGroupEntries) {
			for (TaskCheckBoxEntry cbEntry : entry.taskCheckBoxes) {
				cbEntry.checkBox.setDisable(
						!notRunning || !cbEntry.task.canRun());
				if (!cbEntry.task.canRun()) {
					cbEntry.checkBox.setSelected(false);
				}
				if (cbEntry.settingsButton != null) {
					cbEntry.settingsButton.setDisable(!notRunning);
				}
				if (cbEntry.checkBox.isSelected()
						&& cbEntry.task.canRun()) {
					selectedCount++;
				}
			}
		}

		startButton.setDisable(selectedCount == 0 || !notRunning);
		closeButton.setText(notRunning ? "Close" : "Stop!");
	}

	/**
	 * Read parameters from the dialog, apply them to each task group, validate,
	 * and return true if valid.
	 */
	private boolean getParams() {
		int dataChoice = dataSelectionCombo.getSelectionModel()
				.getSelectedIndex();
		boolean deleteOld = deleteOldDataCheck.isSelected();
		String note = notesArea.getText();

		if (note == null || note.trim().isEmpty()) {
			showWarning("Task note",
					"You must enter a note about what you are doing.");
			return false;
		}

		long startTime = 0;
		long endTime = Long.MAX_VALUE;

		if (dataChoice == TaskGroupParams.PROCESS_SPECIFICPERIOD) {
			startTime = PamCalendar
					.msFromDateString(startTimeField.getText());
			endTime = PamCalendar
					.msFromDateString(endTimeField.getText());
			if (startTime < 0) {
				showWarning("Start value invalid",
						"The start time is invalid.");
				return false;
			}
			if (endTime < 0) {
				showWarning("End value invalid",
						"The end time is invalid.");
				return false;
			}
			if (startTime == endTime) {
				showWarning("Error in start and end value",
						"The start time is the same as the end time.");
				return false;
			}
		}

		if (dataChoice == TIME_CHUNKS && timeChunks.isEmpty()) {
			showWarning("No time chunks",
					"There are no time chunks to process. Open the timeline and drag on it to add time chunks.");
			return false;
		}

		// Apply parameters to each existing task group.
		for (TaskGroupEntry entry : taskGroupEntries) {
			TaskGroupParams params = entry.taskGroup.getTaskGroupParams();
			params.dataChoice = dataChoice;
			params.deleteOld = deleteOld;
			params.taskNote = note;

			if (dataChoice == TaskGroupParams.PROCESS_SPECIFICPERIOD) {
				params.startRedoDataTime = startTime;
				params.endRedoDataTime = endTime;
			}
			if (dataChoice == TIME_CHUNKS) {
				params.timeChunks = new ArrayList<>();
				for (long[] c : timeChunks) {
					params.timeChunks.add(new long[] {c[0], c[1]});
				}
			}

			// Set task selection based on check boxes.
			for (int i = 0; i < entry.taskCheckBoxes.size(); i++) {
				TaskCheckBoxEntry cbEntry = entry.taskCheckBoxes.get(i);
				cbEntry.task.setDoRun(cbEntry.checkBox.isSelected());
				params.setTaskSelection(i,
						cbEntry.checkBox.isSelected());
			}
		}

		return true;
	}

	/**
	 * Start processing all task groups that have at least one selected task.
	 * Groups are run sequentially.
	 */
	private void startProcessing() {
		if (!getParams()) {
			return;
		}

		// Collect task groups that have at least one selected task.
		List<TaskGroupEntry> groupsToRun = new ArrayList<>();
		for (TaskGroupEntry entry : taskGroupEntries) {
			boolean hasSelected = false;
			for (TaskCheckBoxEntry cbEntry : entry.taskCheckBoxes) {
				if (cbEntry.checkBox.isSelected()
						&& cbEntry.task.canRun()) {
					hasSelected = true;
					break;
				}
			}
			if (hasSelected) {
				groupsToRun.add(entry);
			}
		}

		if (groupsToRun.isEmpty()) {
			return;
		}

		currentStatus = TaskStatus.RUNNING;
		enableControls();
		currentRunIndex = 0;

		// Run groups sequentially.
		runNextGroup(groupsToRun);
	}

	/**
	 * Run the next task group in the queue.
	 * 
	 * @param groupsToRun the list of groups to process.
	 */
	private void runNextGroup(List<TaskGroupEntry> groupsToRun) {
		if (currentRunIndex >= groupsToRun.size()) {
			// All done.
			currentStatus = TaskStatus.COMPLETE;
			Platform.runLater(() -> {
				statusLabel.setText("All tasks complete");
				globalProgress.setProgress(1.0);
				loadedProgress.setProgress(1.0);
				enableControls();
				sendLoadProgress(true);
			});
			return;
		}

		TaskGroupEntry entry = groupsToRun.get(currentRunIndex);
		runningTaskGroup = entry.taskGroup;

		// Update status to show which group is running.
		Platform.runLater(() -> {
			statusLabel.setText("Running: " + entry.label + " ("
					+ (currentRunIndex + 1) + " of "
					+ groupsToRun.size() + ")");
		});

		// Set up a monitor to receive progress updates.
		entry.taskGroup
				.setTaskMonitor(new FXTaskMonitor(groupsToRun));

		// Run the tasks. This starts processing in a SwingWorker
		// background thread. The FXTaskMonitor will receive callbacks
		// and chain to the next group on completion.
		entry.taskGroup.runTasks();
	}

	/**
	 * Close the pane or stop current processing.
	 */
	private void closeOrStop() {
		if (currentStatus == TaskStatus.RUNNING) {
			if (runningTaskGroup != null) {
				runningTaskGroup.killTasks();
			}
			currentStatus = TaskStatus.INTERRUPTED;
			enableControls();
		} else {
			// Close: either close the dialog or invoke the callback.
			if (timelineStage != null) {
				timelineStage.close();
			}
			if (stage != null) {
				stage.close();
			}
			if (onCloseCallback != null) {
				onCloseCallback.run();
			}
		}
	}

	/**
	 * Show a simple warning alert.
	 */
	private void showWarning(String title, String message) {
		Alert alert = new Alert(Alert.AlertType.WARNING);
		alert.setTitle(title);
		alert.setHeaderText(null);
		alert.setContentText(message);
		if (stage != null) {
			alert.initOwner(stage);
		}
		alert.showAndWait();
	}

	// =========================================================================
	// Inner classes
	// =========================================================================

	/**
	 * TaskMonitor implementation that updates the JavaFX progress UI from
	 * the SwingWorker callbacks (forwarded via Platform.runLater) and chains
	 * to the next task group when the current one completes.
	 */
	private class FXTaskMonitor implements TaskMonitor {

		private final List<TaskGroupEntry> groupsToRun;

		public FXTaskMonitor(List<TaskGroupEntry> groupsToRun) {
			this.groupsToRun = groupsToRun;
		}

		@Override
		public void setTaskStatus(TaskMonitorData taskMonitorData) {
			Platform.runLater(() -> {
				updateProgressUI(taskMonitorData);
				sendLoadProgress(taskMonitorData.taskStatus == TaskStatus.CRASHED
						|| taskMonitorData.taskStatus == TaskStatus.INTERRUPTED);

				if (taskMonitorData.taskStatus == TaskStatus.COMPLETE
						|| taskMonitorData.taskStatus == TaskStatus.CRASHED
						|| taskMonitorData.taskStatus == TaskStatus.INTERRUPTED) {
					onGroupFinished(taskMonitorData.taskStatus);
				}
			});
		}

		/**
		 * Update the progress UI elements from the monitor data.
		 */
		private void updateProgressUI(TaskMonitorData data) {
			String statusText = data.taskStatus.toString();
			if (data.taskActivity != null) {
				statusText += ", " + data.taskActivity.toString();
			}
			statusLabel.setText(statusText);

			if (data.fileOrStatus != null
					&& !data.fileOrStatus.isEmpty()) {
				currentFileLabel.setText(data.fileOrStatus);
			} else {
				currentFileLabel.setText(" ");
			}

			int maxProg = Math.max(1, data.progMaximum);

			switch (data.taskActivity) {
			case LINKING:
			case LOADING:
				globalProgress.setProgress(
						(double) data.progValue / maxProg);
				loadedProgress.setProgress(-1); // indeterminate
				break;
			case PROCESSING:
				loadedProgress.setProgress(
						(double) data.progValue / maxProg);
				break;
			case SAVING:
				break;
			case IDLE:
				loadedProgress.setProgress(0);
				break;
			default:
				break;
			}

			switch (data.taskStatus) {
			case COMPLETE:
				globalProgress.setProgress(1.0);
				loadedProgress.setProgress(1.0);
				break;
			case STARTING:
				globalProgress.setProgress(0);
				loadedProgress.setProgress(0);
				break;
			default:
				break;
			}
		}

		/**
		 * Called when the current group finishes. Chains to the next group
		 * or finalises.
		 */
		private void onGroupFinished(TaskStatus status) {
			if (status == TaskStatus.INTERRUPTED
					|| status == TaskStatus.CRASHED) {
				currentStatus = status;
				enableControls();
				return;
			}

			currentRunIndex++;
			if (currentRunIndex < groupsToRun.size()) {
				// Run the next group.
				runNextGroup(groupsToRun);
			} else {
				currentStatus = TaskStatus.COMPLETE;
				statusLabel.setText("All tasks complete");
				enableControls();
				sendLoadProgress(true);
			}
		}
	}

	/**
	 * Represents a single OfflineTaskGroup in the UI, including check boxes
	 * for each of its tasks.
	 */
	private class TaskGroupEntry {

		final OfflineTaskGroup taskGroup;
		final String label;
		final List<TaskCheckBoxEntry> taskCheckBoxes = new ArrayList<>();
		private final Node node;

		TaskGroupEntry(OfflineTaskGroup taskGroup, String label) {
			this.taskGroup = taskGroup;
			this.label = label;
			this.node = createNode();
		}

		Node getNode() {
			return node;
		}

		/**
		 * Create the UI node for this task group: a collapsible
		 * heading and a check box row for each task.
		 */
		private Node createNode() {
			VBox content = new VBox(3);
			content.setPadding(new Insets(2));

			int nTasks = taskGroup.getNTasks();
			for (int i = 0; i < nTasks; i++) {
				OfflineTask task = taskGroup.getTask(i);

				HBox row = new HBox(8);
				row.setAlignment(Pos.CENTER_LEFT);

				PamToggleSwitch cb = new PamToggleSwitch(task.getName());
				cb.setSelected(task.isDoRun());
				cb.setDisable(!task.canRun());

				// Build a tooltip with module info and run status.
				String tooltipText = task.getLongName();
				if (!task.canRun()) {
					String why = task.whyNot();
					if (why != null && !why.isEmpty()) {
						tooltipText = why;
					}
				}
				cb.setTooltip(new Tooltip(tooltipText));

				// Update doRun when check box changes.
				cb.selectedProperty().addListener(
						(obs, oldVal, newVal) -> {
							task.setDoRun(newVal);
							enableControls();
						});

				TaskCheckBoxEntry cbEntry = new TaskCheckBoxEntry(
						task, cb);

				if (task.hasSettings()) {
					Button settingsBtn = new Button();
					settingsBtn.setGraphic(pamViewFX.fxGlyphs.PamGlyphDude.createPamIcon("mdi2c-cog", pamViewFX.PamGuiManagerFX.iconSize));
					settingsBtn.setTooltip(new Tooltip(
							"Settings for " + task.getName()));
					settingsBtn.setOnAction(e -> {
						callTaskSettings(task, settingsBtn);
					});
					cbEntry.settingsButton = settingsBtn;
					Region spacer = new Region();
					HBox.setHgrow(spacer, Priority.ALWAYS);
					row.getChildren().addAll(cb, spacer, settingsBtn);
				} else {
					row.getChildren().add(cb);
				}

				taskCheckBoxes.add(cbEntry);
				content.getChildren().add(row);
			}

			// a smaller heading than the sections, as these sit inside the Tasks section. 
			Label groupLabel = new Label(label);
			groupLabel.setStyle("-fx-font-weight: bold;");
			VBox titledPane = new VBox(3, groupLabel, content);
			return titledPane;
		}
	}

	/**
	 * Open the settings of a task. Tasks with JavaFX settings open them here. Others open their 
	 * standard (Swing) settings dialog, which must be shown on the Swing thread and not the JavaFX 
	 * thread, otherwise the GUI locks up (on macOS both toolkits share the main thread). 
	 * @param task - the task. 
	 * @param button - the settings button. 
	 */
	private void callTaskSettings(OfflineTask task, Button button) {
		boolean fx = false;
		try {
			fx = task.callSettingsFX();
		}
		catch (Exception ex) {
			ex.printStackTrace();
		}
		if (fx) {
			return;
		}
		javax.swing.SwingUtilities.invokeLater(() -> {
			try {
				task.callSettings(null, new java.awt.Point(0,0));
			}
			catch (Exception ex) {
				ex.printStackTrace();
			}
		});
	}

	private static final String LOAD_TASK_NAME = "Offline processing";

	/**
	 * Show the processing progress in the loading bar at the top of the PAMGuard
	 * window, the same place as the progress of data loading.
	 * @param done - true when processing has finished, so the bar is removed.
	 */
	private void sendLoadProgress(boolean done) {
		pamViewFX.PamGuiManagerFX gui = pamViewFX.PamGuiManagerFX.getInstance();
		if (gui == null) {
			return;
		}
		final double all = globalProgress.getProgress();
		final double file = loadedProgress.getProgress();
		final String status = statusLabel.getText();
		final String fileText = currentFileLabel.getText();
		pamViewFX.pamTask.PamTaskUpdate update = new pamViewFX.pamTask.PamTaskUpdate() {
			@Override
			public String getName() {
				return LOAD_TASK_NAME;
			}

			@Override
			public double getProgress() {
				return all;
			}

			@Override
			public double getProgress2() {
				return file;
			}

			@Override
			public String getProgressString() {
				return status;
			}

			@Override
			public String getProgressString2() {
				return fileText == null ? "" : fileText.trim();
			}
		};
		update.setDualProgressUpdate(true);
		update.setStatus(done ? pamViewFX.pamTask.PamTaskUpdate.STATUS_DONE : pamViewFX.pamTask.PamTaskUpdate.STATUS_ANALYSING_FILES);
		gui.notifyLoadProgress(update);
	}

	/**
	 * Associates a task with its UI check box and optional settings button.
	 */
	private static class TaskCheckBoxEntry {
		final OfflineTask task;
		final PamToggleSwitch checkBox;
		Button settingsButton;

		TaskCheckBoxEntry(OfflineTask task, PamToggleSwitch checkBox) {
			this.task = task;
			this.checkBox = checkBox;
		}
	}

	/**
	 * A section of the pane: a bold title above its content, the same layout as
	 * the other settings panes (rather than a titled pane). 
	 * @param title - the section title.
	 * @param content - the content of the section.
	 * @return the section. 
	 */
	private static VBox section(String title, Node content) {
		Label label = new Label(title);
		pamViewFX.PamGuiManagerFX.titleFont2style(label);
		VBox box = new VBox(5, label, content);
		VBox.setMargin(content, new Insets(0, 0, 0, 5));
		return box;
	}

}
