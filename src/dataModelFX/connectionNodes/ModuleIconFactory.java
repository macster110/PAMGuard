package dataModelFX.connectionNodes;

import dataModelFX.DataModelStyle;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import pamViewFX.fxGlyphs.PamGlyphDude;
import pamViewFX.fxGlyphs.PamSVGIcon;

/**
 * Handles module icons in PAMGuard.
 * <br>
 * This has two functions
 * 1) It keeps in JavaFX stuff out of the PamModel and in the GUI
 * 2) It means nodes can be created easily and copied for several GUI components. 
 * <br>
 * @author Jamie Macaulay
 *
 */
public class ModuleIconFactory {

	private static ModuleIconFactory instance; 

	private static int fontSize=20;

	/**
	 * Enum for module icons. 
	 * @author Jamie
	 *
	 */
	public enum ModuleIcon {
		DATAMAP, NMEA, GPS, MAP, SOUND_AQ, SOUND_OUTPUT, FFT, FILTER, CLICK, CLICK_TRAIN, RECORDER, WHISTLE_MOAN,
		NOISE_BAND, NOISE_FILT, DATABASE, BINARY, TIME_DISPLAY, DETECTION_DISPLAY, ARRAY, DEEP_LEARNING, MATCHED_CLICK_CLASSIFIER,
		DECIMATOR, CPOD, TETHYS, ISHMAEL_ENERGY, ISHMAEL_SPEC_CORR, ISHMAEL_MATCHED_FILTER, ISHMAEL_LOCATOR, DEEP_WHISTLE, CLIP_GENERATOR, CLIP_DISPLAY, LTSA
	}

	/**
	 * Get the icon for a pamcontrolled unit. 
	 * @param icon - the enum of the controlled unit
	 * @return the icon for the controlled unit
	 */
	public  Node getModuleNode(ModuleIcon icon){
		long time1 = System.currentTimeMillis();
		Node iconNode =null;
		
		switch (icon){
		case ARRAY:
//			return new ImageView(new Image(getClass().getResourceAsStream("/Resources/modules/array_manager.png")));
			iconNode = getSVGIcon("/Resources/modules/Array Icon2.svg",Color.BLACK, 3);
			break;
		case BINARY:
//			return PamGlyphDude.createModuleGlyph(OctIcon.FILE_BINARY); 
			iconNode = PamGlyphDude.createModuleIcon("mdi2f-file-star-outline"); 
			break;
		case CLICK:
//			return new ImageView(new Image(getClass().getResourceAsStream("/Resources/modules/click.png")));
			iconNode = getSVGIcon("/Resources/modules/Click Detector Icon.svg", Color.BLACK, 2);
			break;
		case CLICK_TRAIN:
//			return new ImageView(new Image(getClass().getResourceAsStream("/Resources/modules/clicktrain.png")));
			iconNode = getSVGIcon("/Resources/modules/clicktrain.svg",Color.BLACK, 2);
			break;
		case DATABASE:
//			return PamGlyphDude.createModuleGlyph(FontAwesomeIcon.DATABASE);
			iconNode = PamGlyphDude.createModuleIcon("mdi2d-database");
			break;
		case DATAMAP:
			iconNode = new ImageView(new Image(getClass().getResourceAsStream("/Resources/modules/dataMap.png")));
			break;
		case FFT:
//			return new ImageView(new Image(getClass().getResourceAsStream("/Resources/modules/fft.png")));
			iconNode = getSVGIcon("/Resources/modules/fft.svg",Color.BLACK, 2);
			break;
		case FILTER:
//			return new ImageView(new Image(getClass().getResourceAsStream("/Resources/modules/filters.png")));
			iconNode = getSVGIcon("/Resources/modules/filters.svg",Color.BLACK, 2);
			break;
		case GPS:
//			return PamGlyphDude.createModuleGlyph(MaterialIcon.GPS_FIXED); 
			iconNode = PamGlyphDude.createModuleIcon("mdi2c-crosshairs-gps"); 
			break;
		case MAP:
//			return PamGlyphDude.createModuleGlyph(MaterialIcon.MAP);
			iconNode = PamGlyphDude.createModuleIcon("mdi2m-map");
			break;
		case NMEA:
			iconNode = createNMEASymbol();
			break;
		case NOISE_BAND:
			iconNode = getSVGIcon("/Resources/modules/noise_band_monitor.svg", Color.BLACK, 2);

			break;
		case NOISE_FILT:
			iconNode = new ImageView(new Image(getClass().getResourceAsStream("/Resources/modules/filterdNoiseMeasurement.png")));
			break;
		case RECORDER:
			iconNode = new ImageView(new Image(getClass().getResourceAsStream("/Resources/modules/recorder.png")));
			break;
		case SOUND_AQ:
			iconNode = getSVGIcon("/Resources/modules/noun_Soundwave_1786340.svg");
			break;
		case MATCHED_CLICK_CLASSIFIER:
			iconNode = getSVGIcon("/Resources/modules/matched_click_classifier.svg",Color.BLACK, 2);
			break;
			//return new ImageView(new Image(getClass().getResourceAsStream("/Resources/modules/aquisition.png")));
		case SOUND_OUTPUT:
//			return PamGlyphDude.createModuleGlyph(MaterialDesignIcon.HEADPHONES); 
			iconNode = PamGlyphDude.createModuleIcon("mdi2h-headphones"); 
			break;
//return new ImageView(new Image(getClass().getResourceAsStream("/Resources/modules/playback.png")));
		case WHISTLE_MOAN:
			// a spectrogram with an upsweep, a sinusoidal whistle and a low moan. 
			iconNode = getSVGIcon("/Resources/modules/whistle_moan.svg");
			break;
		case TIME_DISPLAY:
			iconNode = new ImageView(new Image(getClass().getResourceAsStream("/Resources/modules/timeDisplay.png"))); 
			break;
		case DETECTION_DISPLAY: 
			iconNode = new ImageView(new Image(getClass().getResourceAsStream("/Resources/modules/detectionDisplay.png")));
			break;
		case DEEP_LEARNING:
			//System.out.println("------GET THE SVG ICON FOR DEEP LEARNING--------");
			iconNode = getSVGIcon("/Resources/modules/noun_Deep Learning_2486374.svg"); 
			break;
		case DECIMATOR:
			iconNode = getSVGIcon("/Resources/modules/decimator.svg"); 
			break;
		case CPOD:
			//CPOD and FPOD data are read from the loggers' SD cards. 
			iconNode = PamGlyphDude.createModuleIcon("mdi2s-sd"); 
			break;
		case LTSA:
			// a long term spectrogram: bands of energy over a long time. 
			iconNode = getSVGIcon("/Resources/modules/ltsa.svg"); 
			break;
		case ISHMAEL_ENERGY:
			iconNode = getSVGIcon("/Resources/modules/ishmael_energy_sum.svg"); 
			break;
		case ISHMAEL_SPEC_CORR:
			iconNode = getSVGIcon("/Resources/modules/ishmael_spec_corr.svg"); 
			break;
		case ISHMAEL_MATCHED_FILTER:
			iconNode = getSVGIcon("/Resources/modules/ishmael_matched_filter.svg"); 
			break;
		case DEEP_WHISTLE:
			// a small neural network whose output is clean whistle contours. 
			iconNode = getSVGIcon("/Resources/modules/deep_whistle.svg"); 
			break;
		case CLIP_GENERATOR:
			iconNode = PamGlyphDude.createModuleIcon("mdi2c-content-cut"); 
			break;
		case CLIP_DISPLAY:
			iconNode = PamGlyphDude.createModuleIcon("mdi2v-view-grid-outline"); 
			break;
		case ISHMAEL_LOCATOR:
			iconNode = PamGlyphDude.createModuleIcon("mdi2m-map-marker-radius-outline"); 
			break;
		case TETHYS:
			iconNode = PamGlyphDude.createModuleIcon("file-codemeta"); 
			break;
		default:
			break;
		}
		
		long time2 = System.currentTimeMillis();
		return nightStyle(iconNode);
	}; 

	/**
	 * Colour of the module icons in night mode. 
	 */
	public static final Color NIGHT_ICON_COLOUR = Color.rgb(200, 35, 35);

	/**
	 * Colour of the module boxes in night mode. 
	 */
	public static final Color NIGHT_MODULE_COLOUR = Color.rgb(32, 26, 26);

	/**
	 * Get the background colour for a module box, which is dark in night mode. 
	 * @param normal - the colour in the other modes.
	 * @return the colour to use now. 
	 */
	public static Color getModuleColour(Color normal) {
		return pamViewFX.fxStyles.FXColourMode.getCurrent() == pamViewFX.fxStyles.FXColourMode.NIGHT ? NIGHT_MODULE_COLOUR : normal; 
	}

	/**
	 * Make an icon red in night mode, whatever it is made of (SVG, glyph or image), 
	 * and keep it in step when the colour mode changes. 
	 * @param iconNode - the icon.
	 * @return the same icon. 
	 */
	public static Node nightStyle(Node iconNode) {
		if (iconNode == null) {
			return null;
		}
		applyNightEffect(iconNode, pamViewFX.fxStyles.FXColourMode.getCurrent());
		pamViewFX.fxStyles.FXColourMode.modeProperty().addListener((obs, oldVal, newVal) -> applyNightEffect(iconNode, newVal));
		// the red covers just the icon, so redo it if the icon changes size. 
		iconNode.layoutBoundsProperty().addListener((obs, oldVal, newVal) -> applyNightEffect(iconNode, pamViewFX.fxStyles.FXColourMode.getCurrent()));
		return iconNode;
	}

	private static void applyNightEffect(Node iconNode, pamViewFX.fxStyles.FXColourMode mode) {
		if (mode == pamViewFX.fxStyles.FXColourMode.NIGHT) {
			/*
			 * Paint red wherever the icon is drawn, keeping its shape and transparency. The 
			 * red must only cover the icon: a bigger area makes the icon's bounds bigger, so 
			 * it takes mouse clicks far from the module. 
			 */
			javafx.geometry.Bounds b = iconNode.getLayoutBounds();
			javafx.scene.effect.ColorInput red = new javafx.scene.effect.ColorInput(b.getMinX(), b.getMinY(), 
					Math.max(1, b.getWidth()), Math.max(1, b.getHeight()), NIGHT_ICON_COLOUR);
			iconNode.setEffect(new javafx.scene.effect.Blend(javafx.scene.effect.BlendMode.SRC_ATOP, null, red));
		}
		else {
			iconNode.setEffect(null);
		}
	}
	
	/**
	 * Get an SVG icon.
	 * @param resourcePath - the path from the src folder
	 * @return a node for the SVG icon. 
	 */
	private Node getSVGIcon(String resourcePath) {
		return getSVGIcon( resourcePath, Color.BLACK, 1);
	}

	

	/**
	 * Get an SVG icon.
	 * @param resourcePath - the path from the src folder
	 * @return a node for the SVG icon. 
	 */
	private Node getSVGIcon(String resourcePath, Color colour, double lineWidth) {
		try {
			
			PamSVGIcon iconMaker= new PamSVGIcon(); 
			PamSVGIcon svgsprite = iconMaker.create(getClass().getResource(resourcePath).toURI().toURL(), colour, lineWidth);
//			svgsprite.getSpriteNode().setStyle("-fx-text-color: black");				
//			svgsprite.getSpriteNode().setStyle("-fx-fill: black");
			svgsprite.setFitHeight(DataModelStyle.iconSize-10);
			svgsprite.setFitWidth(DataModelStyle.iconSize-10);
		
			return svgsprite.getSpriteNode(); 
		}
		catch (Exception e) {
			e.printStackTrace();
		}
		return null; 
	}


	/**
	 * The NMEA icon: a blank file with a smaller location pin inside it. 
	 */
	private Node createNMEASymbol(){
		int size = (int) pamViewFX.fxNodes.connectionPane.StandardConnectionNode.DEFUALT_PREF_WIDTH;
		Node pin = PamGlyphDude.createPamIcon("mdi2m-map-marker", Color.BLACK, (int) (size * 0.42));
		// the file's corner fold is top right, so sit the pin a little below the middle. 
		pin.setTranslateY(size * 0.06);
		StackPane stackPane=new StackPane();
		stackPane.getChildren().addAll(PamGlyphDude.createModuleIcon("mdi2f-file-outline"), pin);
		return stackPane;
	}

	/**
	 * Get instance of the ModuleFactory.
	 * @return
	 */
	public static ModuleIconFactory getInstance(){
		if (instance==null){
			instance=new ModuleIconFactory(); 
		}
		return instance; 
	}

	/**
	 * Get the icon for a pam controlled unit. 
	 * @param icon - the class name string of the controlled unit. 
	 * @return the icon for the controlled unit
	 */
	public Node getModuleNode(String className) {
		ModuleIcon icon = getModuleIcon(className); 
		// a generic icon for modules which don't have their own, rather than a blank box. 
		if (icon==null) return nightStyle(PamGlyphDude.createModuleIcon("mdi2p-puzzle-outline")); 
		else return getModuleNode(icon); 
	}

	/**
	 * Get the module icon for a module class. 
	 * @param className - the class name. 
	 * @return the module icon enum
	 */
	public ModuleIcon getModuleIcon(String className) {
		ModuleIcon icon = null; 
		switch (className) {
		case "Acquisition.AcquisitionControl":
			icon=ModuleIcon.SOUND_AQ; 
			break; 
		case "NMEA.NMEAControl":
			icon=ModuleIcon.NMEA;
			break;
		case "GPS.GPSControl":
			icon=ModuleIcon.GPS;
			break;
		case "Map.MapController":
			icon=ModuleIcon.MAP;
			break;
		case "ltsa.LtsaControl":
			icon=ModuleIcon.LTSA;
			break;
		case "SoundRecorder.RecorderControl":
			icon=ModuleIcon.RECORDER;
			break;
		case "noiseOneBand.OneBandControl":
			icon=ModuleIcon.NOISE_FILT;
			break;
		case "ArrayManager":
			icon=ModuleIcon.ARRAY; 
			break; 
		case "fftManager.PamFFTControl":
			icon=ModuleIcon.FFT; 
			break; 
		case "Filters.FilterControl":
			icon=ModuleIcon.FILTER; 
			break; 
		case "binaryFileStorage.BinaryStore":
			icon=ModuleIcon.BINARY; 
			break; 
		case "generalDatabase.DBControlUnit":
			icon=ModuleIcon.DATABASE; 
			break; 
		case "whistlesAndMoans.WhistleMoanControl":
			icon=ModuleIcon.WHISTLE_MOAN; 
			break; 
		case "clickDetector.ClickControl":
			icon=ModuleIcon.CLICK; 
			break; 
		case "clickTrainDetector.ClickTrainControl":
			icon=ModuleIcon.CLICK_TRAIN; 
			break; 
		case "dataPlotsFX.TDDisplayController":
			icon=ModuleIcon.TIME_DISPLAY; 
			break; 
		case "detectionPlotFX.DetectionDisplayControl":
		case "detectionPlotFX.DetectionDisplayControl2":
			icon=ModuleIcon.DETECTION_DISPLAY; 
			break; 
		case "dataMap.DataMapControl":
			icon=ModuleIcon.DATAMAP; 
			break; 
		case "soundPlayback.PlaybackControl":
			icon=ModuleIcon.SOUND_OUTPUT; 
			break; 
		case "rawDeepLearningClassifier.DLControl":
			icon=ModuleIcon.DEEP_LEARNING; 
			break; 
		case "matchedTemplateClassifer.MTClassifierControl":
			icon=ModuleIcon.MATCHED_CLICK_CLASSIFIER; 
			break; 
		case "decimator.DecimatorControl":
			icon=ModuleIcon.DECIMATOR; 
			break; 
		case "noiseBandMonitor.NoiseBandControl":
			icon=ModuleIcon.NOISE_BAND; 
			break; 
		case "cpod.CPODControl2":
			icon=ModuleIcon.CPOD; 
			break; 
		case "IshmaelDetector.EnergySumControl":
			icon=ModuleIcon.ISHMAEL_ENERGY; 
			break; 
		case "IshmaelDetector.SgramCorrControl":
			icon=ModuleIcon.ISHMAEL_SPEC_CORR; 
			break; 
		case "IshmaelDetector.MatchFiltControl":
			icon=ModuleIcon.ISHMAEL_MATCHED_FILTER; 
			break; 
		case "deepWhistle.DeepWhistleControl":
			icon=ModuleIcon.DEEP_WHISTLE;
			break;
		case "clipgenerator.ClipControl":
			icon=ModuleIcon.CLIP_GENERATOR; 
			break; 
		case "clipDisplayFX.ClipDisplayControlFX":
			icon=ModuleIcon.CLIP_DISPLAY; 
			break; 
		case "IshmaelLocator.IshLocControl":
			icon=ModuleIcon.ISHMAEL_LOCATOR; 
			break; 
		case "Meta Data":
			icon = ModuleIcon.TETHYS;
			break;
		}

		return icon;
	}

}
