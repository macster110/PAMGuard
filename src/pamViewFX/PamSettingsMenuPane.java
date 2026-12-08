package pamViewFX;

import java.io.File;
import java.util.Optional;

import PamController.PamControlledUnit;
import PamController.PamController;
import PamController.PamControllerInterface;
import PamController.PamGUIManager;
import PamController.PamSettingManager;
import PamController.SettingsPane;
import PamController.StorageOptions;
import PamController.StorageParameters;
import PamController.soundMedium.GlobalMedium;
import PamController.soundMedium.GlobalMedium.SoundMedium;
import PamModel.PamModuleInfo;
import PamUtils.PamFileFilter;
import PamView.ColourScheme;
import PamView.PamColors;
import binaryFileStorage.BinaryStore;
import dataModelFX.connectionNodes.ModuleIconFactory;
import generalDatabase.DBControlUnit;
import helpFX.HelpManager;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Separator;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.text.TextAlignment;
import javafx.stage.FileChooser;
import javafx.stage.FileChooser.ExtensionFilter;
import pamViewFX.fxGlyphs.PamGlyphDude;
import pamViewFX.fxStyles.FXColourMode;
import pamViewFX.fxNodes.PamButton;
import pamViewFX.fxNodes.PamHBox;
import pamViewFX.fxNodes.PamVBox;
import pamViewFX.fxNodes.pamDialogFX.PamDialogFX;
import pamViewFX.fxNodes.pamDialogFX.PamSettingsDialogFX;
import pamViewFX.fxNodes.utilityPanes.PamToggleSwitch;
import pamViewFX.fxNodes.utilityPanes.SettingsDialog;
import pamViewFX.fxSettingsPanes.StorageOptionsPane;
import pamViewFX.fxStyles.PamStylesManagerFX;

/**
 * Pane which holds settings menu. All primary settings are accessed from this pane which sits in a hiding pane to the right 
 * of the main GUI. 
 * 
 * @author Jamie Macaulay
 *
 */
public class PamSettingsMenuPane extends PamVBox {

	// ── Icon constants ────────────────────────────────────────────────────────
	public static final String ICON_SAVE          = "mdi2c-content-save-outline";
	public static final String ICON_SAVE_AS       = "mdi2c-content-save-move-outline";
	public static final String ICON_GENERAL_SETTINGS = "mdi2c-cog";
	public static final String ICON_MODULE_SETTINGS  = "mdi2c-cogs";
	public static final String ICON_SOUND_MEDIUM  = "mdi2w-waves";
	public static final String ICON_DARK_MODE     = "mdi2w-weather-night";
	public static final String ICON_DATABASE      = "mdi2d-database";
	public static final String ICON_BINARY        = "mdi2f-file-table";
	public static final String ICON_STORAGE_MGR   = "mdi2d-database-cog";
	public static final String ICON_HELP          = "mdi2h-help-circle-outline";
	public static final String ICON_ABOUT         = "mdi2i-information-outline";
	public static final String ICON_WEBSITE       = "mdi2e-earth";
	public static final String ICON_BUG           = "mdi2b-bug";
	public static final String ICON_UPDATES       = "mdi2r-refresh";
	public static final String ICON_THEME         = "mdi2p-palette-outline";
	// ─────────────────────────────────────────────────────────────────────────

	/**
	 * Every item in the side bar is this tall, whether it is a button, a menu button
	 * or a row with a label and a control, so the items line up whatever the theme.
	 */
	public static final double ROW_HEIGHT = 40;

	/**
	 * Icons sit in a box this wide, so the text after them starts at the same x
	 * even though the glyphs themselves are different widths.
	 */
	public static final double ICON_BOX_WIDTH = 22;

	/**
	 * Padding and icon gap of the side bar items. Set inline because the theme
	 * sheets (e.g. pamSettingsFlatLaf.css) give .square-button-trans its own
	 * padding, which would otherwise win over setPadding().
	 */
	private static final String ITEM_STYLE = "-fx-alignment: center-left; -fx-padding: 0 10 0 10; -fx-graphic-text-gap: 8;";
	
	StorageOptionsPane storageOptionPane; 
	
	public String warning =  "	Changing to between air and water requires a PAMGuard restart\n"
			+ "	for some display changes to take effect. Settings such as\n"
			+ " sound speed, reciever sensitivity values and data unit amplitudes\n"
			+ " will be recalculated or set to new default values.\n"
			+ " <p>Data processing changes are ready to use immediately."; 
	
	public PamSettingsMenuPane(){
		
		this.setSpacing(0);
				
		this.setPrefWidth(270);
		
		this.setStyle("-fx-background-color: -fx-darkbackground");
		
		PamStylesManagerFX.getPamStylesManagerFX().styleNode(this, PamStylesManagerFX.STYLE_SLIDING);

		Label settingsLabel=new Label("Settings");
		settingsLabel.setPadding(new Insets(14,0,10,0));
		settingsLabel.setAlignment(Pos.CENTER);
		settingsLabel.setPrefWidth(Double.MAX_VALUE);
		settingsLabel.setTextAlignment(TextAlignment.LEFT);
		settingsLabel.setStyle("-fx-font-weight: bold;");

		PamButton saveConfig=new PamButton("Save");
		saveConfig.setOnAction((action)->{
			PamSettingManager.getInstance().saveSettings(null);
		});
		styleButton(saveConfig);
		saveConfig.setGraphic(createIcon(ICON_SAVE));
		
		PamButton saveConfigAs=new PamButton("Save as..."); 
		saveConfigAs.setOnAction((action)->{
			saveSettingsAs();
		});
		styleButton(saveConfigAs);
		saveConfigAs.setGraphic(createIcon(ICON_SAVE_AS));
		
		//Air or water mode
		ToggleButton toggleButton1 = new ToggleButton("Water");
		toggleButton1.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
		toggleButton1.setTooltip(new Tooltip(GlobalMedium.getToolTip(SoundMedium.Water))); 
		toggleButton1.setOnAction((action)->{
			if (PamController.getInstance().getGlobalMediumManager().getGlobalMediumParameters().currentMedium==SoundMedium.Water) return; //do nothing. 
				PamController.getInstance().getGlobalMediumManager().setCurrentMedium(SoundMedium.Water);
		});
		

	    ToggleButton toggleButton2 = new ToggleButton("Air");
	    toggleButton2.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
	    toggleButton2.setTooltip(new Tooltip(GlobalMedium.getToolTip(SoundMedium.Air))); 
	    toggleButton2.setOnAction((action)->{
			if (PamController.getInstance().getGlobalMediumManager().getGlobalMediumParameters().currentMedium==SoundMedium.Air) return; //do nothing. 
			PamController.getInstance().getGlobalMediumManager().setCurrentMedium(SoundMedium.Air);
		});

	    ToggleGroup toggleGroup = new ToggleGroup();
	    toggleButton1.setToggleGroup(toggleGroup);
	    toggleButton2.setToggleGroup(toggleGroup);
	    toggleGroup.selectToggle(toggleButton1);

	    Label mediumLabel = new Label("Sound Medium"); 
	    mediumLabel.setAlignment(Pos.CENTER_LEFT);
	    mediumLabel.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
	    mediumLabel.setGraphic(createIcon(ICON_SOUND_MEDIUM));

	    
	    PamHBox toggleButtonBox = new PamHBox(); 
	    toggleButtonBox.setAlignment(Pos.CENTER_RIGHT);
	    toggleButtonBox.setSpacing(5);
	    toggleButtonBox.getChildren().addAll(toggleButton1, toggleButton2); 
	    toggleButtonBox.setMaxWidth(Double.MAX_VALUE);
	    
	    PamHBox mediumToggleBox = createSettingRow(mediumLabel, toggleButtonBox);

		
		MenuButton generalSettings=new MenuButton("General Settings"); 
		generalSettings.setPopupSide(Side.RIGHT);
		styleButton(generalSettings);
		generalSettings.setGraphic(createIcon(ICON_GENERAL_SETTINGS));
		generalSettings.setTooltip(new Tooltip("Time, module ordering, import and export of settings, warnings and log files"));
		generalSettings.setOnShowing((e)->{
			generalSettings.getItems().clear();
			PamGuiActionsFX.createGeneralSettingsItems(generalSettings.getItems(), true);
		});
		//populate once so the menu button shows the popup the first time it is pressed. 
		PamGuiActionsFX.createGeneralSettingsItems(generalSettings.getItems(), true);
		
		MenuButton settings=new MenuButton("Module Settings"); 
		settings.setPopupSide(Side.RIGHT);
		settings.setGraphic(createIcon(ICON_MODULE_SETTINGS));
//		settings.setStyle("-fx-background-radius: 0;"
//				+ " -fx-border-color: transparent; -fx-padding: 0 0 0 0;");
		
		styleButton(settings);
		settings.showingProperty().addListener( (action)->{
			settings.getItems().removeAll(settings.getItems());
			int nUnits=PamController.getInstance().getNumControlledUnits();
			MenuItem menuItem;
			for (int i=0; i<nUnits ;i++){
				final int n=i; //need to make n final- OK since menu re-makes itself every time opened. 
				menuItem=new MenuItem(PamController.getInstance().getControlledUnit(i).getUnitName());
				
//				Node icon = ModuleIconFactory.getInstance().getModuleNode(PamController.getInstance().getControlledUnit(i).getPamModuleInfo().getClassName());
//				icon.setScaleX(0.25);
//				icon.setScaleY(0.25);
//				menuItem.setGraphic(icon);
				
				settings.getItems().add(menuItem);
				
				menuItem.setOnAction((event) -> { 
					openSettingsDialog( PamController.getInstance().getControlledUnit(n));
				});
			}
		});
			
		PamButton database=new PamButton("Database Storage..."); 
		database.setOnAction((action)->{
			//first, does the database exist?
			if (DBControlUnit.findDatabaseControl()==null){
				//no database exists...
				boolean addDb=PamDialogFX.showMessageDialog("No Database Module Found", "No database module has been added to the data model."
						+ " Would you like to add a database module now?");
				if (addDb){
					PamController.getInstance().addModule(PamModuleInfo.findModuleInfo("generalDatabase.DBControlUnit"), "Database"); 
					openSettingsDialog(DBControlUnit.findDatabaseControl());
				}
			}
			else {
				openSettingsDialog(DBControlUnit.findDatabaseControl());
			}
		}); 
		styleButton(database);
		database.setGraphic(createIcon(ICON_DATABASE));

		PamButton binaryStorage=new PamButton("Binary Storage..."); 
		binaryStorage.setOnAction((action)->{
			//first, does the binary storage module exist?
			//first, does the database exist?
			if (BinaryStore.findBinaryStoreControl()==null){
				//no database exists...
				boolean addDb=PamDialogFX.showMessageDialog("No Binary Storage Module Found", 
						"No binary storage module has been added to the data model."
						+ " Would you like to add a binary store now?");
				if (addDb){
					PamController.getInstance().addModule(PamModuleInfo.findModuleInfo("binaryFileStorage.BinaryStore"), "Binary Store"); 
					openSettingsDialog(BinaryStore.findBinaryStoreControl());
				}
			}
			else {
				openSettingsDialog(BinaryStore.findBinaryStoreControl());
			}
		}); 
		styleButton(binaryStorage);
		binaryStorage.setGraphic(createIcon(ICON_BINARY));

		PamButton storageManager=new PamButton("Storage Manager..."); 
		storageManager.setOnAction((action)->{
			if (storageOptionPane==null ) storageOptionPane=new StorageOptionsPane();
			storageOptionPane.setParams(StorageOptions.getInstance().getStorageParameters());
			Optional<?> optional=showDialog(storageOptionPane); 
			if (optional.isPresent() && optional.get()!=null){
				StorageOptions.getInstance().setStorageParameters((StorageParameters) optional.get());
			}
		});
		styleButton(storageManager);
		storageManager.setGraphic(createIcon(ICON_STORAGE_MGR));		
		
		PamButton help=new PamButton("Help...");
		styleButton(help);
		help.setGraphic(createIcon(ICON_HELP));
		help.setOnAction(e -> HelpManager.getInstance().openHelp());
		
		PamButton about=new PamButton("About..."); 
		styleButton(about);
		about.setOnAction(e -> PamGuiActionsFX.showAbout(getScene() == null ? null : getScene().getWindow()));
		about.setGraphic(createIcon(ICON_ABOUT));

		PamButton website=new PamButton("Website"); 
		styleButton(website);
		website.setOnAction(e -> PamGuiActionsFX.openWebsite());
		website.setGraphic(createIcon(ICON_WEBSITE));
		
		PamButton contact=new PamButton("Found a bug?"); 
		styleButton(contact);
		contact.setTooltip(new Tooltip("Contact and support"));
		contact.setOnAction(e -> PamGuiActionsFX.openContact());
		contact.setGraphic(createIcon(ICON_BUG));
		
		PamButton checkForUpdates=new PamButton("Check for updates"); 
		styleButton(checkForUpdates);
		checkForUpdates.setTooltip(new Tooltip("Open the PAMGuard releases page"));
		checkForUpdates.setOnAction(e -> PamGuiActionsFX.checkForUpdates());
		checkForUpdates.setGraphic(createIcon(ICON_UPDATES));

		// ---------- Colour scheme ----------
		// Light, Light/Dark, Dark or Night. The same choice is in General Settings.
		javafx.scene.control.ChoiceBox<FXColourMode> colourModeChoice = new javafx.scene.control.ChoiceBox<>();
		colourModeChoice.getItems().setAll(FXColourMode.values());
		colourModeChoice.setValue(FXColourMode.getCurrent());
		colourModeChoice.setTooltip(new Tooltip("Light, light displays with dark dialogs, dark, or red on black night mode"));
		colourModeChoice.setOnShowing(e -> colourModeChoice.setValue(FXColourMode.getCurrent()));
		colourModeChoice.valueProperty().addListener((obs, oldVal, mode) -> {
			if (mode != null && mode != FXColourMode.getCurrent()) {
				FXColourMode.setCurrent(mode);
			}
		});
		// keep the choice right if the mode is changed from the menu bar.
		FXColourMode.modeProperty().addListener((o, a, b) -> colourModeChoice.setValue(b));

		Label darkModeLabel = new Label("Colours");
		darkModeLabel.setAlignment(Pos.CENTER_LEFT);
		darkModeLabel.setGraphic(createIcon(PamGuiActionsFX.ICON_COLOUR_MODE));

		PamHBox darkModeToggleBox = new PamHBox();
		darkModeToggleBox.setAlignment(Pos.CENTER_RIGHT);
		darkModeToggleBox.setSpacing(5);
		darkModeToggleBox.getChildren().add(colourModeChoice);
		darkModeToggleBox.setMaxWidth(Double.MAX_VALUE);

		PamHBox darkModeBox = createSettingRow(darkModeLabel, darkModeToggleBox);
		// --------------------------------------

		// ---------- Theme ----------
		// FlatLaf (matches the Swing GUI) or AtlantaFX. Switches straight away.
		javafx.scene.control.ChoiceBox<PamStylesManagerFX.FXTheme> themeChoice = new javafx.scene.control.ChoiceBox<>();
		themeChoice.getItems().setAll(PamStylesManagerFX.FXTheme.values());
		themeChoice.setValue(PamStylesManagerFX.getFXTheme());
		themeChoice.setTooltip(new Tooltip("FlatLaf, which matches the Swing GUI, or the AtlantaFX theme. "
				+ "Changes straight away and is remembered next time PAMGuard starts"));
		themeChoice.valueProperty().addListener((obs, oldVal, theme) -> {
			if (theme != null && theme != PamStylesManagerFX.getFXTheme()) {
				PamStylesManagerFX.setFXTheme(theme);
			}
		});
		PamStylesManagerFX.themeProperty().addListener((o, a, b) -> themeChoice.setValue(b));

		Label themeLabel = new Label("Theme");
		themeLabel.setAlignment(Pos.CENTER_LEFT);
		themeLabel.setPadding(new Insets(0, 0, 0, 15));
		themeLabel.setGraphic(PamGlyphDude.createPamIcon(ICON_THEME, PamGuiManagerFX.iconSize));

		PamHBox themeChoiceBox = new PamHBox();
		themeChoiceBox.setAlignment(Pos.CENTER_RIGHT);
		themeChoiceBox.getChildren().add(themeChoice);
		themeChoiceBox.setMaxWidth(Double.MAX_VALUE);

		PamHBox themeBox = new PamHBox(themeLabel, themeChoiceBox);
		HBox.setHgrow(themeChoiceBox, Priority.ALWAYS);
		themeBox.setAlignment(Pos.CENTER_LEFT);
		themeBox.setSpacing(5);
		themeBox.setPadding(new Insets(0, 5, 5, 0));
		// --------------------------------------

		this.getChildren().addAll(settingsLabel, saveConfig, saveConfigAs, new Separator(), themeBox, darkModeBox, mediumToggleBox, generalSettings, settings, new Separator(),
				storageManager, database, binaryStorage, new Separator(), help, checkForUpdates, website, contact, about);

	}
	
	public Optional<?> showDialog(SettingsPane<?> settingsPane){
		PamSettingsDialogFX<?> settingsDialog=new PamSettingsDialogFX(settingsPane); 
		Optional<?> result=settingsDialog.showAndWait(); 
		return result;
	}
	
	public void styleButton(Labeled control){
		control.setAlignment(Pos.CENTER_LEFT);
		control.setStyle(ITEM_STYLE);
		control.getStyleClass().addAll("square-button-trans", "pam-side-bar-item");
		control.setMaxWidth(Double.MAX_VALUE);
		control.setPrefWidth(Double.MAX_VALUE);
		setRowHeight(control);
	}

	/**
	 * Make a side bar icon: the glyph centred in a fixed width box so that the
	 * text of every item starts at the same x.
	 * @param iconCode - the Ikonli icon code.
	 * @return the icon node.
	 */
	public static Node createIcon(String iconCode) {
		StackPane box = new StackPane(PamGlyphDude.createPamIcon(iconCode, PamGuiManagerFX.iconSize));
		box.setMinWidth(ICON_BOX_WIDTH);
		box.setPrefWidth(ICON_BOX_WIDTH);
		box.setMaxWidth(ICON_BOX_WIDTH);
		return box;
	}

	/**
	 * Make a side bar row with a label (with an icon) on the left and a control,
	 * such as a choice box or toggle buttons, on the right. The row is the same
	 * height as the buttons and its label lines up with their text and icons.
	 * @param label - the label, with its icon set by {@link #createIcon(String)}.
	 * @param control - the control, put on the right of the row.
	 * @return the row.
	 */
	public PamHBox createSettingRow(Labeled label, Region control) {
		label.setStyle(ITEM_STYLE);
		label.setMinWidth(Region.USE_PREF_SIZE);
		control.setMaxWidth(Double.MAX_VALUE);
		HBox.setHgrow(control, Priority.ALWAYS);
		PamHBox row = new PamHBox(label, control);
		row.setAlignment(Pos.CENTER_LEFT);
		row.setSpacing(5);
		row.setPadding(new Insets(0, 10, 0, 0));
		setRowHeight(row);
		return row;
	}

	private static void setRowHeight(Region region) {
		region.setMinHeight(ROW_HEIGHT);
		region.setPrefHeight(ROW_HEIGHT);
		region.setMaxHeight(ROW_HEIGHT);
	}
	
	/**
	 * Open the main settings dialog for a module. 
	 * @param controlledUnit - the controlled unit to open settings for. 
	 */
	private void openSettingsDialog(PamControlledUnit controlledUnit){
		PamGuiManagerFX.showModuleSettings(controlledUnit);
	}
	
	
	/**
	 * Save settings to a new psf file.
	 */
	public void saveSettingsAs() {
		PamGuiActionsFX.saveSettingsAs(this.getScene() == null ? null : this.getScene().getWindow());
	}
	
}
