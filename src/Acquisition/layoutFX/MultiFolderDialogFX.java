package Acquisition.layoutFX;

import java.io.File;
import java.util.LinkedHashSet;
import java.util.List;

import org.controlsfx.control.ToggleSwitch;

import Acquisition.MultiFolderDialog.MultiFolderResult;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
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
 * JavaFX dialog for selecting several folders of sound files, all of which are
 * processed by the folder input system. The JavaFX equivalent of
 * {@link Acquisition.MultiFolderDialog}.
 */
public class MultiFolderDialogFX extends PamDialogFX<MultiFolderResult> {

	private ListView<String> folderList = new ListView<>();

	private PamButton addButton, removeButton, clearButton;

	private ToggleSwitch subFolders;

	private DirectoryChooser directoryChooser = new DirectoryChooser();

	public MultiFolderDialogFX(Window owner) {
		super(owner, "Select Multiple Folders", StageStyle.DECORATED);

		PamVBox vBox = new PamVBox();
		vBox.setSpacing(5);

		Label info = new Label("All sound files in these folders are processed together, in time order.");
		info.setWrapText(true);

		folderList.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
		folderList.setPrefSize(450, 200);
		folderList.getSelectionModel().getSelectedItems().addListener(
				(javafx.collections.ListChangeListener<String>) c -> enableControls());

		addButton = new PamButton("Add folder...");
		addButton.setGraphic(PamGlyphDude.createPamIcon("mdi2f-folder-plus", PamGuiManagerFX.iconSize));
		addButton.setTooltip(new Tooltip("Add a folder to the list"));
		addButton.setOnAction((a) -> addFolder());
		removeButton = new PamButton("Remove");
		removeButton.setGraphic(PamGlyphDude.createPamIcon("mdi2m-minus", PamGuiManagerFX.iconSize));
		removeButton.setTooltip(new Tooltip("Remove the highlighted folders from the list"));
		removeButton.setOnAction((a) -> {
			List<String> sel = List.copyOf(folderList.getSelectionModel().getSelectedItems());
			folderList.getItems().removeAll(sel);
			enableControls();
		});
		clearButton = new PamButton("Clear");
		clearButton.setTooltip(new Tooltip("Remove all folders from the list"));
		clearButton.setOnAction((a) -> {
			folderList.getItems().clear();
			enableControls();
		});
		for (PamButton b : new PamButton[] {addButton, removeButton, clearButton}) {
			b.setMaxWidth(Double.MAX_VALUE);
		}
		VBox buttons = new PamVBox(addButton, removeButton, clearButton);
		buttons.setSpacing(5);

		PamHBox listBox = new PamHBox(folderList, buttons);
		listBox.setSpacing(5);
		PamHBox.setHgrow(folderList, Priority.ALWAYS);

		subFolders = new ToggleSwitch();
		subFolders.setMaxWidth(30);
		PamHBox subFolderBox = new PamHBox(subFolders, new Label("Include sub folders"));
		subFolderBox.setSpacing(5);

		vBox.getChildren().addAll(info, listBox, subFolderBox);
		PamBorderPane holder = new PamBorderPane(vBox);
		holder.setPadding(new javafx.geometry.Insets(5));
		setContent(holder);
		setResizable(true);
	}

	private void addFolder() {
		directoryChooser.setTitle("Add a folder of sound files");
		if (folderList.getItems().size() > 0) {
			File last = new File(folderList.getItems().get(folderList.getItems().size()-1));
			if (last.getParentFile() != null && last.getParentFile().isDirectory()) {
				directoryChooser.setInitialDirectory(last.getParentFile());
			}
		}
		File folder = directoryChooser.showDialog(getOwner());
		if (folder == null) {
			return;
		}
		String path = folder.getAbsolutePath();
		if (!folderList.getItems().contains(path)) {
			folderList.getItems().add(path);
		}
		enableControls();
	}

	private void enableControls() {
		removeButton.setDisable(folderList.getSelectionModel().getSelectedItems().isEmpty());
		clearButton.setDisable(folderList.getItems().isEmpty());
	}

	@Override
	public void setParams(MultiFolderResult input) {
		folderList.getItems().clear();
		if (input != null) {
			if (input.folders != null) {
				for (String name : input.folders) {
					if (name != null && new File(name).isDirectory() && !folderList.getItems().contains(name)) {
						folderList.getItems().add(name);
					}
				}
			}
			subFolders.setSelected(input.subFolders);
		}
		enableControls();
	}

	@Override
	public MultiFolderResult getParams() {
		if (folderList.getItems().isEmpty()) {
			return null;
		}
		LinkedHashSet<String> folders = new LinkedHashSet<>(folderList.getItems());
		return new MultiFolderResult(folders.toArray(new String[0]), subFolders.isSelected());
	}

	@Override
	public void showParamsWarning() {
		PamDialogFX.showWarning(null, "Select Multiple Folders", "Add at least one folder of sound files to the list");
	}
}
