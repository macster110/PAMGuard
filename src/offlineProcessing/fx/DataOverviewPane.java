package offlineProcessing.fx;

import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

import PamController.PamController;
import PamUtils.PamCalendar;
import PamguardMVC.PamDataBlock;
import dataGram.DatagramImageData;
import dataGram.DatagramManager;
import dataMap.OfflineDataMap;
import dataMap.OfflineDataMapPoint;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.Tooltip;
import javafx.scene.image.PixelBuffer;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.input.ZoomEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;
import pamViewFX.PamGuiManagerFX;
import pamViewFX.fxGlyphs.PamGlyphDude;
import pamViewFX.fxNodes.PamBorderPane;
import pamViewFX.fxNodes.PamHBox;
import pamViewFX.fxNodes.PamVBox;
import pamViewFX.fxNodes.utilsFX.ColourArray;
import pamViewFX.fxNodes.utilsFX.ColourArray.ColourArrayType;

/**
 * A single, zoomable timeline of the whole data set for offline processing. It
 * shows where there are data (or the data counts or datagram of any one data
 * stream), the data which will be processed and the data currently loaded.
 * Users can drag on the timeline to add time chunks to process.
 *
 * @author Jamie Macaulay
 */
public class DataOverviewPane extends PamBorderPane {

	/**
	 * Name of the default stream, which shows where any data are.
	 */
	public static final String DATA_PRESENT = "Data present (all streams)";

	/**
	 * Minimum zoom span in millis.
	 */
	private static final long MIN_SPAN = 10000L;

	private static final double AXIS_HEIGHT = 34;

	private static final double PROCESS_STRIP_HEIGHT = 16;

	private static final double LABEL_HEIGHT = 16;

	/**
	 * Colour for the data that will be processed.
	 */
	private static final Color PROCESS_COLOUR = Color.web("#2f81f7");

	/**
	 * Colour for the data that are loaded.
	 */
	private static final Color LOADED_COLOUR = Color.web("#d29922");

	/**
	 * One data stream that can be shown.
	 */
	public static class TimelineStream {

		/**
		 * The stream name.
		 */
		public final String name;

		/**
		 * Segments of data. Each is start millis, end millis and the number of data
		 * units (or -1 to just show that there are data).
		 */
		public final List<long[]> segments;

		/**
		 * The data block, may be null.
		 */
		public final PamDataBlock dataBlock;

		/**
		 * The datagram manager if the stream has a datagram, otherwise null.
		 */
		public final DatagramManager datagramManager;

		public TimelineStream(String name, List<long[]> segments, PamDataBlock dataBlock,
				DatagramManager datagramManager) {
			this.name = name;
			this.segments = segments;
			this.dataBlock = dataBlock;
			this.datagramManager = datagramManager;
		}

		@Override
		public String toString() {
			return name;
		}
	}

	private ComboBox<TimelineStream> streamCombo;

	private Canvas canvas;

	private PamHBox toolBar;

	private Pane canvasHolder;

	private ScrollBar scrollBar;

	private Label mouseLabel;

	private Label chunkLabel;

	private final List<TimelineStream> streams = new ArrayList<>();

	/**
	 * Full extent of the data.
	 */
	private long dataStart = 0, dataEnd = 0;

	/**
	 * Visible part of the timeline.
	 */
	private long viewStart = 0, viewEnd = 0;

	/**
	 * Time ranges to process, set by the owner.
	 */
	private List<long[]> processRanges = new ArrayList<>();

	/**
	 * The loaded data, may be null.
	 */
	private long[] loadedRange;

	/**
	 * The user's time chunks.
	 */
	private final List<long[]> timeChunks = new ArrayList<>();

	/**
	 * Called when the user changes the time chunks.
	 */
	private Consumer<List<long[]>> onChunksChanged;

	/**
	 * Drag state for adding a time chunk.
	 */
	private double dragStartX = -1, dragEndX = -1;

	private double mouseX = -1;

	private boolean updatingScroll = false;

	private ContextMenu contextMenu;

	private Color foreground = Color.web("#c9d1d9");

	private Color background = Color.web("#0d1117");

	private final ColourArray datagramColours = ColourArray.createStandardColourArray(256, ColourArrayType.INFERNO);

	/**
	 * Cached datagram image so the datagram is not recalculated on every mouse move.
	 */
	private WritableImage datagramImage;

	private long[] datagramImageKey;

	public DataOverviewPane() {
		createPane();
	}

	private void createPane() {

		// controls at the top
		streamCombo = new ComboBox<>();
		streamCombo.setTooltip(new Tooltip("The data stream to show on the timeline. Streams with a datagram show "
				+ "the datagram, others show the number of data units per hour."));
		streamCombo.setOnAction((e) -> {
			datagramImage = null;
			repaint();
		});
		streamCombo.setMaxWidth(320);

		Button zoomIn = iconButton("mdi2m-magnify-plus-outline", "Zoom in");
		zoomIn.setOnAction((e) -> zoom(0.5, (viewStart + viewEnd) / 2));
		Button zoomOut = iconButton("mdi2m-magnify-minus-outline", "Zoom out");
		zoomOut.setOnAction((e) -> zoom(2, (viewStart + viewEnd) / 2));
		Button zoomAll = iconButton("mdi2a-arrow-expand-horizontal", "Show all data");
		zoomAll.setOnAction((e) -> showAll());
		Button zoomProcess = iconButton("mdi2t-target", "Zoom to the data that will be processed");
		zoomProcess.setOnAction((e) -> zoomToProcess());

		Button clearChunks = new Button("Clear chunks");
		clearChunks.setTooltip(new Tooltip("Remove all time chunks"));
		clearChunks.setOnAction((e) -> clearChunks());

		chunkLabel = new Label();

		Region spacer = new Region();
		PamHBox.setHgrow(spacer, Priority.ALWAYS);

		PamHBox topBox = toolBar = new PamHBox(new Label("Show"), streamCombo, zoomIn, zoomOut, zoomAll, zoomProcess,
				spacer, chunkLabel, clearChunks);
		topBox.setSpacing(5);
		topBox.setAlignment(Pos.CENTER_LEFT);
		topBox.setPadding(new Insets(0, 0, 5, 0));

		// the timeline
		canvas = new Canvas(800, 200);
		canvasHolder = new Pane(canvas);
		canvasHolder.setMinHeight(120);
		canvasHolder.setPrefHeight(220);
		canvasHolder.setMinWidth(200);
		canvas.widthProperty().bind(canvasHolder.widthProperty());
		canvas.heightProperty().bind(canvasHolder.heightProperty());
		canvas.widthProperty().addListener((obs, o, n) -> repaint());
		canvas.heightProperty().addListener((obs, o, n) -> repaint());
		canvas.setCursor(Cursor.CROSSHAIR);

		canvas.setOnScroll(this::scrolled);
		canvas.setOnZoom(this::zoomed);
		canvas.setOnMousePressed(this::mousePressed);
		canvas.setOnMouseDragged(this::mouseDragged);
		canvas.setOnMouseReleased(this::mouseReleased);
		canvas.setOnMouseMoved((e) -> {
			mouseX = e.getX();
			updateMouseLabel();
			repaint();
		});
		canvas.setOnMouseExited((e) -> {
			mouseX = -1;
			updateMouseLabel();
			repaint();
		});

		scrollBar = new ScrollBar();
		scrollBar.setOrientation(Orientation.HORIZONTAL);
		scrollBar.valueProperty().addListener((obs, o, n) -> {
			if (updatingScroll) {
				return;
			}
			long span = viewEnd - viewStart;
			viewStart = (long) n.doubleValue();
			viewEnd = viewStart + span;
			datagramImage = null;
			repaint();
		});

		mouseLabel = new Label(" ");
		Label help = new Label("Drag to add a time chunk. Scroll to zoom. Right click a chunk to remove it.");
		help.setStyle("-fx-opacity: 0.7;");
		Region spacer2 = new Region();
		PamHBox.setHgrow(spacer2, Priority.ALWAYS);
		PamHBox bottomBox = new PamHBox(mouseLabel, spacer2, help);
		bottomBox.setPadding(new Insets(3, 0, 0, 0));

		PamVBox centre = new PamVBox(canvasHolder, scrollBar, bottomBox);
		PamVBox.setVgrow(canvasHolder, Priority.ALWAYS);

		this.setTop(topBox);
		this.setCenter(centre);
		this.setPadding(new Insets(10));

		updateChunkLabel();

		sceneProperty().addListener((obs, o, n) -> {
			if (n != null) {
				n.windowProperty().addListener((obs2, o2, w) -> {
					if (w != null) {
						w.showingProperty().addListener((obs3, o3, showing) -> {
							if (showing) {
								readColours();
								repaint();
							}
						});
					}
				});
			}
		});
	}

	/**
	 * Add controls to the start of the tool bar above the timeline.
	 * 
	 * @param nodes - the controls.
	 */
	public void addToolBarNodes(javafx.scene.Node... nodes) {
		toolBar.getChildren().addAll(0, java.util.Arrays.asList(nodes));
	}

	private Button iconButton(String icon, String tip) {
		Button button = new Button();
		button.setGraphic(PamGlyphDude.createPamIcon(icon, PamGuiManagerFX.iconSize));
		button.setTooltip(new Tooltip(tip));
		return button;
	}

	/**
	 * Read the colours of the current theme so the timeline matches light and dark
	 * modes.
	 */
	private void readColours() {
		if (getScene() == null || !(getScene().getRoot() instanceof Region)) {
			return;
		}
		Background bg = ((Region) getScene().getRoot()).getBackground();
		if (bg != null && !bg.getFills().isEmpty() && bg.getFills().get(0).getFill() instanceof Color) {
			background = (Color) bg.getFills().get(0).getFill();
		}
		if (mouseLabel.getTextFill() instanceof Color) {
			foreground = (Color) mouseLabel.getTextFill();
		}
	}

	/**
	 * Find all the data streams which have a data map in the current configuration.
	 *
	 * @return the streams, with the "data present" stream first.
	 */
	public static List<TimelineStream> findStreams() {
		List<TimelineStream> found = new ArrayList<>();
		ArrayList<PamDataBlock> dataBlocks = PamController.getInstance().getDataBlocks();
		List<long[]> all = new ArrayList<>();
		if (dataBlocks != null) {
			for (PamDataBlock dataBlock : dataBlocks) {
				OfflineDataMap dataMap = dataBlock.getPrimaryDataMap();
				if (dataMap == null || dataMap.getNumMapPoints() == 0) {
					continue;
				}
				List<long[]> segments = new ArrayList<>();
				synchronized (dataMap) {
					Iterator<OfflineDataMapPoint> it = dataMap.getListIterator();
					while (it.hasNext()) {
						OfflineDataMapPoint pt = it.next();
						if (!isValidTime(pt.getStartTime()) || !isValidTime(pt.getEndTime())) {
							// spurious points (e.g. a data unit at time 0) would stretch the
							// timeline back to 1970.
							continue;
						}
						segments.add(new long[] { pt.getStartTime(), pt.getEndTime(), pt.getNDatas() });
					}
				}
				all.addAll(segments);
				DatagramManager datagramManager = null;
				OfflineDataMap datagramMap = dataBlock.getDatagrammedMap();
				if (datagramMap != null && datagramMap.getOfflineDataSource() != null) {
					datagramManager = datagramMap.getOfflineDataSource().getDatagramManager();
				}
				String name = dataBlock.getLongDataName();
				if (datagramManager != null) {
					name += " (datagram)";
				}
				found.add(new TimelineStream(name, segments, dataBlock, datagramManager));
			}
		}
		found.add(0, new TimelineStream(DATA_PRESENT, mergeSegments(all), null, null));
		return found;
	}

	/**
	 * Earliest time shown on the timeline, 1 Jan 1980. Data map points before this
	 * are taken to be spurious (often a data unit at time 0).
	 */
	public static final long MIN_VALID_TIME = 315532800000L;

	/**
	 * Check a time is a plausible data time, i.e. not before 1980.
	 * 
	 * @param timeMillis - the time in millis.
	 * @return true if the time can be shown.
	 */
	public static boolean isValidTime(long timeMillis) {
		return timeMillis >= MIN_VALID_TIME && timeMillis < Long.MAX_VALUE;
	}

	/**
	 * Merge overlapping segments into presence only segments.
	 *
	 * @param segments - the segments.
	 * @return merged segments with a count of -1.
	 */
	public static List<long[]> mergeSegments(List<long[]> segments) {
		List<long[]> sorted = new ArrayList<>(segments);
		sorted.sort((a, b) -> Long.compare(a[0], b[0]));
		List<long[]> merged = new ArrayList<>();
		long[] current = null;
		for (long[] s : sorted) {
			if (current != null && s[0] <= current[1]) {
				current[1] = Math.max(current[1], s[1]);
			} else {
				current = new long[] { s[0], s[1], -1 };
				merged.add(current);
			}
		}
		return merged;
	}

	/**
	 * Set the streams to show. The first is selected.
	 *
	 * @param newStreams - the streams.
	 */
	public void setStreams(List<TimelineStream> newStreams) {
		streams.clear();
		streams.addAll(newStreams);
		streamCombo.getItems().setAll(streams);
		if (!streams.isEmpty()) {
			streamCombo.getSelectionModel().select(0);
		}
		dataStart = Long.MAX_VALUE;
		dataEnd = Long.MIN_VALUE;
		for (TimelineStream s : streams) {
			for (long[] seg : s.segments) {
				if (!isValidTime(seg[0]) || !isValidTime(seg[1])) {
					continue;
				}
				dataStart = Math.min(dataStart, seg[0]);
				dataEnd = Math.max(dataEnd, seg[1]);
			}
		}
		if (dataStart >= dataEnd) {
			long now = System.currentTimeMillis();
			dataStart = now - 3600000L * 24;
			dataEnd = now;
		}
		showAll();
	}

	/**
	 * Select a stream by name.
	 *
	 * @param name - the stream name.
	 */
	public void selectStream(String name) {
		for (TimelineStream s : streams) {
			if (s.name.equals(name)) {
				streamCombo.getSelectionModel().select(s);
			}
		}
	}

	/**
	 * Set the data which will be processed and the loaded data.
	 *
	 * @param ranges - ranges to process (start and end millis).
	 * @param loaded - the loaded data range, or null.
	 */
	public void setProcessRanges(List<long[]> ranges, long[] loaded) {
		processRanges = new ArrayList<>();
		if (ranges != null) {
			for (long[] r : ranges) {
				// clip open ended ranges to the data.
				long s = Math.max(r[0], dataStart);
				long e = Math.min(r[1], dataEnd);
				if (e > s) {
					processRanges.add(new long[] { s, e });
				}
			}
		}
		loadedRange = loaded;
		repaint();
	}

	/**
	 * Set the time chunks.
	 *
	 * @param chunks - the chunks, may be null.
	 */
	public void setTimeChunks(List<long[]> chunks) {
		timeChunks.clear();
		if (chunks != null) {
			for (long[] c : chunks) {
				timeChunks.add(new long[] { c[0], c[1] });
			}
		}
		updateChunkLabel();
		repaint();
	}

	/**
	 * @return a copy of the time chunks, in time order.
	 */
	public ArrayList<long[]> getTimeChunks() {
		ArrayList<long[]> copy = new ArrayList<>();
		for (long[] c : timeChunks) {
			copy.add(new long[] { c[0], c[1] });
		}
		return copy;
	}

	/**
	 * Set a function called when the user adds or removes time chunks.
	 *
	 * @param onChunksChanged - called with the new chunks.
	 */
	public void setOnChunksChanged(Consumer<List<long[]>> onChunksChanged) {
		this.onChunksChanged = onChunksChanged;
	}

	private void chunksChanged() {
		updateChunkLabel();
		repaint();
		if (onChunksChanged != null) {
			onChunksChanged.accept(getTimeChunks());
		}
	}

	private void updateChunkLabel() {
		if (timeChunks.isEmpty()) {
			chunkLabel.setText("No time chunks");
			return;
		}
		long total = 0;
		for (long[] c : timeChunks) {
			total += c[1] - c[0];
		}
		chunkLabel.setText(String.format("%d time chunk%s, %s", timeChunks.size(), timeChunks.size() == 1 ? "" : "s",
				formatSpan(total)));
	}

	/**
	 * Add a time chunk, merging it with any chunks it overlaps.
	 */
	private void addChunk(long start, long end) {
		long[] chunk = new long[] { Math.min(start, end), Math.max(start, end) };
		List<long[]> keep = new ArrayList<>();
		for (long[] c : timeChunks) {
			if (c[1] < chunk[0] || c[0] > chunk[1]) {
				keep.add(c);
			} else {
				chunk[0] = Math.min(chunk[0], c[0]);
				chunk[1] = Math.max(chunk[1], c[1]);
			}
		}
		keep.add(chunk);
		keep.sort((a, b) -> Long.compare(a[0], b[0]));
		timeChunks.clear();
		timeChunks.addAll(keep);
		chunksChanged();
	}

	private void clearChunks() {
		if (timeChunks.isEmpty()) {
			return;
		}
		timeChunks.clear();
		chunksChanged();
	}

	private long[] findChunk(long time) {
		for (long[] c : timeChunks) {
			if (time >= c[0] && time <= c[1]) {
				return c;
			}
		}
		return null;
	}

	/*
	 * Zooming and scrolling.
	 */

	private void showAll() {
		long pad = Math.max((dataEnd - dataStart) / 50, 1000);
		setView(dataStart - pad, dataEnd + pad);
	}

	private void zoomToProcess() {
		List<long[]> ranges = processRanges;
		if (ranges.isEmpty()) {
			return;
		}
		long s = Long.MAX_VALUE, e = Long.MIN_VALUE;
		for (long[] r : ranges) {
			s = Math.min(s, r[0]);
			e = Math.max(e, r[1]);
		}
		long pad = Math.max((e - s) / 20, 1000);
		setView(s - pad, e + pad);
	}

	private void zoom(double factor, long centre) {
		long span = (long) ((viewEnd - viewStart) * factor);
		span = Math.max(span, MIN_SPAN);
		long fullSpan = (dataEnd - dataStart) * 2;
		span = Math.min(span, Math.max(fullSpan, MIN_SPAN));
		double frac = (double) (centre - viewStart) / Math.max(1, viewEnd - viewStart);
		long start = centre - (long) (frac * span);
		setView(start, start + span);
	}

	private void setView(long start, long end) {
		viewStart = start;
		viewEnd = Math.max(end, start + MIN_SPAN);
		datagramImage = null;
		updateScrollBar();
		repaint();
	}

	private void updateScrollBar() {
		updatingScroll = true;
		long span = viewEnd - viewStart;
		long pad = Math.max((dataEnd - dataStart) / 50, 1000);
		double min = Math.min(dataStart - pad, viewStart);
		double max = Math.max(dataEnd + pad - span, viewStart);
		scrollBar.setMin(min);
		scrollBar.setMax(Math.max(max, min + 1));
		scrollBar.setVisibleAmount(Math.max(1, span * (max - min) / Math.max(1, (max - min) + span)));
		scrollBar.setUnitIncrement(span / 10.);
		scrollBar.setBlockIncrement(span * 0.8);
		scrollBar.setValue(viewStart);
		updatingScroll = false;
	}

	private void scrolled(ScrollEvent e) {
		// horizontal swipes on a trackpad pan, vertical scrolling zooms.
		if (Math.abs(e.getDeltaX()) > Math.abs(e.getDeltaY())) {
			long shift = (long) (-e.getDeltaX() / canvas.getWidth() * (viewEnd - viewStart));
			setView(viewStart + shift, viewEnd + shift);
		} else if (e.getDeltaY() != 0) {
			double factor = Math.pow(1.2, -e.getDeltaY() / 40.);
			zoom(factor, xToTime(e.getX()));
		}
		e.consume();
	}

	private void zoomed(ZoomEvent e) {
		zoom(1. / e.getZoomFactor(), xToTime(e.getX()));
		e.consume();
	}

	/*
	 * Mouse handling for time chunks.
	 */

	private void mousePressed(MouseEvent e) {
		if (contextMenu != null) {
			contextMenu.hide();
		}
		if (e.getButton() == MouseButton.SECONDARY || e.isPopupTrigger()) {
			showChunkMenu(e);
			return;
		}
		if (e.getButton() == MouseButton.PRIMARY) {
			dragStartX = e.getX();
			dragEndX = e.getX();
		}
	}

	private void mouseDragged(MouseEvent e) {
		mouseX = e.getX();
		if (dragStartX >= 0) {
			dragEndX = Math.max(0, Math.min(canvas.getWidth(), e.getX()));
		}
		updateMouseLabel();
		repaint();
	}

	private void mouseReleased(MouseEvent e) {
		if (dragStartX >= 0 && Math.abs(dragEndX - dragStartX) > 3) {
			addChunk(xToTime(dragStartX), xToTime(dragEndX));
		}
		dragStartX = -1;
		dragEndX = -1;
		repaint();
	}

	private void showChunkMenu(MouseEvent e) {
		final long[] chunk = findChunk(xToTime(e.getX()));
		contextMenu = new ContextMenu();
		if (chunk != null) {
			MenuItem remove = new MenuItem("Remove this time chunk");
			remove.setOnAction((a) -> {
				timeChunks.remove(chunk);
				chunksChanged();
			});
			contextMenu.getItems().add(remove);
		}
		MenuItem clear = new MenuItem("Clear all time chunks");
		clear.setDisable(timeChunks.isEmpty());
		clear.setOnAction((a) -> clearChunks());
		contextMenu.getItems().add(clear);
		contextMenu.show(canvas, e.getScreenX(), e.getScreenY());
	}

	private void updateMouseLabel() {
		if (mouseX < 0) {
			mouseLabel.setText(" ");
			return;
		}
		if (dragStartX >= 0 && Math.abs(dragEndX - dragStartX) > 3) {
			long t1 = xToTime(Math.min(dragStartX, dragEndX));
			long t2 = xToTime(Math.max(dragStartX, dragEndX));
			mouseLabel.setText("New time chunk: " + PamCalendar.formatDateTime(t1) + " to "
					+ PamCalendar.formatDateTime(t2) + " (" + formatSpan(t2 - t1) + ")");
			return;
		}
		mouseLabel.setText(PamCalendar.formatDateTime(xToTime(mouseX)));
	}

	/*
	 * Coordinates.
	 */

	private double timeToX(long time) {
		return (double) (time - viewStart) / (viewEnd - viewStart) * canvas.getWidth();
	}

	private long xToTime(double x) {
		return viewStart + (long) (x / canvas.getWidth() * (viewEnd - viewStart));
	}

	/*
	 * Drawing.
	 */

	/**
	 * Repaint the timeline.
	 */
	public void repaint() {
		double w = canvas.getWidth();
		double h = canvas.getHeight();
		if (w <= 0 || h <= 0 || viewEnd <= viewStart) {
			return;
		}
		GraphicsContext g = canvas.getGraphicsContext2D();
		g.clearRect(0, 0, w, h);

		double dataTop = LABEL_HEIGHT;
		double dataBottom = h - AXIS_HEIGHT - PROCESS_STRIP_HEIGHT - 4;
		double stripTop = dataBottom + 4;
		double axisTop = stripTop + PROCESS_STRIP_HEIGHT;

		// the data panel background
		g.setFill(foreground.deriveColor(0, 1, 1, 0.06));
		g.fillRect(0, dataTop, w, dataBottom - dataTop);

		TimelineStream stream = streamCombo.getSelectionModel().getSelectedItem();
		if (stream != null) {
			if (stream.datagramManager != null && stream.dataBlock != null) {
				drawDatagram(g, stream, dataTop, dataBottom);
			} else {
				drawSegments(g, stream, dataTop, dataBottom);
			}
		}

		// shade the data which will not be processed.
		g.setFill(background.deriveColor(0, 1, 1, 0.55));
		double lastX = 0;
		for (long[] r : processRanges) {
			double x1 = Math.max(0, timeToX(r[0]));
			double x2 = Math.min(w, timeToX(r[1]));
			if (x1 > lastX) {
				g.fillRect(lastX, dataTop, x1 - lastX, dataBottom - dataTop);
			}
			lastX = Math.max(lastX, x2);
		}
		if (lastX < w) {
			g.fillRect(lastX, dataTop, w - lastX, dataBottom - dataTop);
		}

		// the data to process
		g.setFill(foreground.deriveColor(0, 1, 1, 0.08));
		g.fillRect(0, stripTop, w, PROCESS_STRIP_HEIGHT);
		for (long[] r : processRanges) {
			double x1 = Math.max(0, timeToX(r[0]));
			double x2 = Math.min(w, timeToX(r[1]));
			if (x2 < 0 || x1 > w) {
				continue;
			}
			g.setFill(PROCESS_COLOUR.deriveColor(0, 1, 1, 0.12));
			g.fillRect(x1, dataTop, Math.max(1, x2 - x1), dataBottom - dataTop);
			g.setStroke(PROCESS_COLOUR);
			g.setLineWidth(1);
			g.strokeLine(x1 + 0.5, dataTop, x1 + 0.5, dataBottom);
			g.strokeLine(x2 - 0.5, dataTop, x2 - 0.5, dataBottom);
			g.setFill(PROCESS_COLOUR);
			g.fillRect(x1, stripTop, Math.max(2, x2 - x1), PROCESS_STRIP_HEIGHT);
		}

		// the loaded data
		g.setFont(Font.font(11));
		g.setTextAlign(TextAlignment.LEFT);
		if (loadedRange != null && loadedRange[1] > loadedRange[0]) {
			double x1 = timeToX(loadedRange[0]);
			double x2 = timeToX(loadedRange[1]);
			if (x2 >= 0 && x1 <= w) {
				g.setStroke(LOADED_COLOUR);
				g.setLineWidth(2);
				g.setLineDashes(5, 3);
				g.strokeRect(x1, dataTop + 1, Math.max(2, x2 - x1), dataBottom - dataTop - 2);
				g.setLineDashes((double[]) null);
				g.setFill(LOADED_COLOUR);
				g.fillText("Loaded", Math.max(2, x1 + 2), dataTop - 4);
			}
		}

		// the drag to add a time chunk
		if (dragStartX >= 0 && Math.abs(dragEndX - dragStartX) > 3) {
			double x1 = Math.min(dragStartX, dragEndX);
			double x2 = Math.max(dragStartX, dragEndX);
			g.setFill(PROCESS_COLOUR.deriveColor(0, 1, 1, 0.3));
			g.fillRect(x1, dataTop, x2 - x1, axisTop - dataTop);
			g.setStroke(PROCESS_COLOUR);
			g.setLineWidth(1);
			g.strokeRect(x1 + 0.5, dataTop + 0.5, x2 - x1 - 1, axisTop - dataTop - 1);
		}

		// strip label
		g.setFill(Color.WHITE);
		g.setFont(Font.font(10));
		for (long[] r : processRanges) {
			double x1 = Math.max(0, timeToX(r[0]));
			double x2 = Math.min(w, timeToX(r[1]));
			if (x2 - x1 > 60) {
				g.setTextAlign(TextAlignment.CENTER);
				g.fillText("Process", (x1 + x2) / 2, stripTop + PROCESS_STRIP_HEIGHT - 4);
			}
		}

		drawAxis(g, axisTop, w);

		// mouse line
		if (mouseX >= 0) {
			g.setStroke(foreground.deriveColor(0, 1, 1, 0.5));
			g.setLineWidth(1);
			g.strokeLine(Math.round(mouseX) + 0.5, dataTop, Math.round(mouseX) + 0.5, axisTop);
		}

		// legend
		g.setFont(Font.font(11));
		g.setTextAlign(TextAlignment.RIGHT);
		double lx = w - 4;
		g.setFill(foreground.deriveColor(0, 1, 1, 0.8));
		String legend = legendText(stream);
		g.fillText(legend, lx, dataTop - 4);
	}

	private String legendText(TimelineStream stream) {
		if (stream == null) {
			return "";
		}
		String year = PamCalendar.formatDateTime2(viewStart, "yyyy", false) + ", times in UTC";
		if (stream.datagramManager != null) {
			return "Datagram.  " + year;
		}
		if (stream.segments.isEmpty() || stream.segments.get(0)[2] < 0) {
			return "Shaded where there are data.  " + year;
		}
		return "Data units per hour (log scale).  " + year;
	}

	/**
	 * Draw the stream as data segments, either shaded or with the height showing
	 * the data rate.
	 */
	private void drawSegments(GraphicsContext g, TimelineStream stream, double top, double bottom) {
		double w = canvas.getWidth();
		double maxRate = 0;
		boolean counts = false;
		for (long[] seg : stream.segments) {
			if (seg[2] >= 0) {
				counts = true;
				maxRate = Math.max(maxRate, rate(seg));
			}
		}
		double logMax = Math.log10(maxRate + 1);
		Color dataCol = foreground.interpolate(PROCESS_COLOUR, 0.25);
		for (long[] seg : stream.segments) {
			double x1 = timeToX(seg[0]);
			double x2 = timeToX(seg[1]);
			if (x2 < 0 || x1 > w) {
				continue;
			}
			double y = top;
			if (counts && logMax > 0) {
				double frac = Math.log10(rate(seg) + 1) / logMax;
				y = bottom - frac * (bottom - top);
			}
			g.setFill(dataCol.deriveColor(0, 1, 1, 0.75));
			g.fillRect(x1, y, Math.max(1, x2 - x1), bottom - y);
		}
	}

	private static double rate(long[] seg) {
		double hours = Math.max(1, seg[1] - seg[0]) / 3600000.;
		return Math.max(0, seg[2]) / hours;
	}

	/**
	 * Draw the datagram of a stream.
	 */
	private void drawDatagram(GraphicsContext g, TimelineStream stream, double top, double bottom) {
		double w = canvas.getWidth();
		long[] key = new long[] { viewStart, viewEnd, (long) w, stream.hashCode() };
		if (datagramImage == null || datagramImageKey == null || !java.util.Arrays.equals(key, datagramImageKey)) {
			datagramImage = null;
			datagramImageKey = key;
			try {
				DatagramImageData imageData = stream.datagramManager.getImageData(stream.dataBlock, Math.max(viewStart, dataStart),
						Math.min(viewEnd, dataEnd), (int) Math.min(w, 1000));
				double[] minMax = stream.datagramManager.getMinAndMax(stream.dataBlock, false);
				if (imageData != null && imageData.imageData != null && imageData.imageData.length > 0
						&& imageData.imageData[0].length > 0 && minMax != null) {
					datagramImage = makeDatagramImage(imageData, minMax);
					datagramImageKey = new long[] { viewStart, viewEnd, (long) w, stream.hashCode(),
							imageData.imageStartTime, imageData.imageEndTime };
				}
			} catch (Exception e) {
				e.printStackTrace();
			}
		}
		if (datagramImage == null) {
			// fall back to the data map
			drawSegments(g, stream, top, bottom);
			return;
		}
		double x1 = timeToX(datagramImageKey[4]);
		double x2 = timeToX(datagramImageKey[5]);
		g.drawImage(datagramImage, 0, 0, datagramImage.getWidth(), datagramImage.getHeight(), x1, top, x2 - x1,
				bottom - top);
	}

	private WritableImage makeDatagramImage(DatagramImageData imageData, double[] minMax) {
		double[][] data = imageData.imageData;
		int nX = data.length;
		int nY = data[0].length;
		double min = Math.log10(Math.max(minMax[0], 1e-10));
		double max = Math.log10(Math.max(minMax[1], 1e-10));
		if (max <= min) {
			max = min + 1;
		}
		IntBuffer buffer = IntBuffer.allocate(nX * nY);
		int[] pixels = buffer.array();
		int nCols = datagramColours.getNumbColours();
		for (int i = 0; i < nX; i++) {
			for (int j = 0; j < nY; j++) {
				double v = data[i][nY - j - 1];
				if (v <= 0) {
					continue;
				}
				double frac = (Math.log10(v) - min) / (max - min);
				int iCol = (int) Math.max(0, Math.min(nCols - 1, frac * (nCols - 1)));
				Color c = datagramColours.getColour(iCol);
				pixels[i + j * nX] = (255 << 24) | ((int) (c.getRed() * 255) << 16) | ((int) (c.getGreen() * 255) << 8)
						| (int) (c.getBlue() * 255);
			}
		}
		PixelBuffer<IntBuffer> pixelBuffer = new PixelBuffer<>(nX, nY, buffer, PixelFormat.getIntArgbPreInstance());
		return new WritableImage(pixelBuffer);
	}

	/**
	 * Steps for the time axis, in millis.
	 */
	private static final long[] AXIS_STEPS = { 1000L, 5000L, 10000L, 30000L, 60000L, 300000L, 600000L, 1800000L,
			3600000L, 3 * 3600000L, 6 * 3600000L, 12 * 3600000L, 86400000L, 2 * 86400000L, 7 * 86400000L,
			14 * 86400000L, 30 * 86400000L, 91 * 86400000L, 182 * 86400000L, 365 * 86400000L };

	private void drawAxis(GraphicsContext g, double top, double w) {
		g.setStroke(foreground.deriveColor(0, 1, 1, 0.6));
		g.setLineWidth(1);
		g.strokeLine(0, top + 0.5, w, top + 0.5);

		long span = viewEnd - viewStart;
		long step = AXIS_STEPS[AXIS_STEPS.length - 1];
		for (long s : AXIS_STEPS) {
			if (s * w / span >= 110) {
				step = s;
				break;
			}
		}
		String format;
		if (step < 60000L) {
			format = "HH:mm:ss";
		} else if (step < 86400000L) {
			format = "dd MMM HH:mm";
		} else {
			format = "dd MMM yyyy";
		}
		// two lines: the date and the time, when ticks are within a day.
		g.setFont(Font.font(11));
		g.setTextAlign(TextAlignment.CENTER);
		g.setFill(foreground.deriveColor(0, 1, 1, 0.85));
		long first = (viewStart / step) * step;
		for (long t = first; t <= viewEnd; t += step) {
			double x = timeToX(t);
			if (x < 0) {
				continue;
			}
			g.strokeLine(Math.round(x) + 0.5, top, Math.round(x) + 0.5, top + 5);
			String text = PamCalendar.formatDateTime2(t, format, false);
			double halfWidth = text.length() * 3.3;
			if (x - halfWidth < 0 || x + halfWidth > w) {
				continue;
			}
			g.fillText(text, x, top + 18);
		}
	}

	/**
	 * Format a time span in a short readable way.
	 */
	public static String formatSpan(long millis) {
		double hours = millis / 3600000.;
		if (hours >= 48) {
			return String.format("%.1f days", hours / 24);
		}
		if (hours >= 1) {
			return String.format("%.1f hours", hours);
		}
		return String.format("%.1f minutes", millis / 60000.);
	}

}
