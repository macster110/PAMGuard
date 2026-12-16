package rawDeepLearningClassifier.layoutFX;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.util.Duration;
import pamViewFX.PamGuiManagerFX;
import pamViewFX.fxGlyphs.PamGlyphDude;
import pamViewFX.fxNodes.PamButton;
import pamViewFX.fxNodes.PamVBox;
import pamViewFX.fxNodes.popOver.PamPopOver;
import rawDeepLearningClassifier.TorchGpuInfo;

/**
 * A small "chip" button shared by the deep learning modules (the deep learning
 * classifier and Deep Whistle) which shows the compute device setup: the bundled
 * PyTorch version, the compatible CUDA version, the installed CUDA toolkit, the
 * GPUs found and the device models are expected to run on.
 * <p>
 * Hovering shows the summary in a tooltip; clicking opens it in a pop over where
 * it can be copied, with advice on using a GPU. The summary is worked out on a
 * background thread (it runs external commands such as nvidia-smi) each time it
 * is shown, so it reflects the engine once a model has been loaded.
 *
 * @author Jamie Macaulay
 */
public class DLDeviceButton extends PamButton {

	private static final String TITLE = "Deep learning compute device";

	/**
	 * True on a Mac, where NVIDIA GPUs and CUDA do not apply, so are not mentioned.
	 */
	private static final boolean MAC = System.getProperty("os.name", "").toLowerCase().contains("mac");

	private static final String CHECKING = MAC ? "Checking PyTorch and GPU..." : "Checking PyTorch, CUDA and GPU...";

	private static final String ADVICE = MAC
			? "On Apple Silicon Macs PyTorch models run on the Apple GPU (MPS), falling back to the CPU "
			+ "if a model cannot run on the GPU. Intel Macs use the CPU."
			: "Only NVIDIA GPUs are supported on Windows and Linux. To use one, "
			+ "install a CUDA toolkit at least as new as the compatible CUDA version and make sure its bin "
			+ "folder is on the PATH. Run nvidia-smi to see the newest CUDA version your driver supports. "
			+ "Set the environment variable PYTORCH_FLAVOR=cpu to always use the CPU.";

	private static final String NORMAL_STYLE = "-fx-background-color: transparent; "
			+ "-fx-border-color: transparent; -fx-padding: 2; -fx-background-radius: 4;";

	private static final String HOVER_STYLE = "-fx-background-color: rgba(128,128,128,0.3); "
			+ "-fx-border-color: transparent; -fx-padding: 2; -fx-background-radius: 4;";

	private final Tooltip tooltip;

	/**
	 * The last summary worked out, shown straight away while it is refreshed.
	 */
	private volatile String lastSummary = null;

	/**
	 * The loaded model, if any. Whether a GPU can be used depends on the model's
	 * engine (PyTorch, TensorFlow...), so when set the summary describes it.
	 */
	private volatile ai.djl.Model model = null;

	public DLDeviceButton() {
		super();
		setGraphic(PamGlyphDude.createPamIcon("mdi2c-chip", PamGuiManagerFX.iconSize));
		getStyleClass().add("icon-button"); //keeps the button small
		//no border or background, so it reads as an information button rather than an action.
		//A grey highlight shows on hover; translucent so it suits light and dark schemes.
		setStyle(NORMAL_STYLE);
		hoverProperty().addListener((obs, was, hover) -> setStyle(hover ? HOVER_STYLE : NORMAL_STYLE));

		//use the tooltip's own text so the theme's tooltip colours apply.
		tooltip = new Tooltip(TITLE + "\n" + CHECKING);
		tooltip.setShowDuration(Duration.seconds(60));
		tooltip.setShowDelay(Duration.millis(300));
		tooltip.setOnShowing(e -> refresh(text -> tooltip.setText(TITLE + "\n" + text)));
		setTooltip(tooltip);

		setOnAction(e -> showPopOver());

		//work out the summary once up front so the first hover is quick.
		refresh(text -> tooltip.setText(TITLE + "\n" + text));
	}

	/**
	 * Interface to receive the summary text on the FX thread.
	 */
	private interface SummaryConsumer {
		void accept(String text);
	}

	/**
	 * Work out the summary on a background thread and pass it to the consumer on
	 * the FX thread.
	 */
	private void refresh(SummaryConsumer consumer) {
		Thread t = new Thread(() -> {
			String summary;
			try {
				summary = buildSummary(model);
			}
			catch (Throwable ex) {
				summary = "Could not read the PyTorch / GPU information: " + ex.getMessage();
			}
			lastSummary = summary;
			final String s = summary;
			Platform.runLater(() -> consumer.accept(s));
		}, "Deep learning device check");
		t.setDaemon(true);
		t.start();
	}

	/**
	 * Set the loaded model so the summary shows the engine and device it uses.
	 *
	 * @param model - the Deep Java Library model, or null for the general
	 *              PyTorch summary.
	 */
	public void setModel(ai.djl.Model model) {
		this.model = model;
		lastSummary = null;
		refresh(text -> tooltip.setText(TITLE + "\n" + text));
	}

	/**
	 * The summary for a model: its engine and the device it runs on, followed by
	 * the PyTorch / CUDA / GPU summary for PyTorch models, or the GPUs found for
	 * other engines.
	 *
	 * @param model - the model or null.
	 * @return the summary text.
	 */
	private static String buildSummary(ai.djl.Model model) {
		if (model == null) {
			return TorchGpuInfo.getSummary();
		}
		StringBuilder sb = new StringBuilder();
		String engineName = "unknown";
		try {
			ai.djl.engine.Engine engine = model.getNDManager().getEngine();
			engineName = engine.getEngineName();
			sb.append("Model engine: ").append(engineName).append(" ").append(engine.getVersion()).append("\n");
			ai.djl.Device device = model.getNDManager().getDevice();
			sb.append("Model running on: ").append(describeDevice(device)).append("\n");
		}
		catch (Throwable e) {
			sb.append("Model engine: could not be read (").append(e.getMessage()).append(")\n");
		}
		if (TorchGpuInfo.PYTORCH_ENGINE.equals(engineName)) {
			sb.append("\n").append(TorchGpuInfo.getSummary());
		}
		else {
			java.util.List<TorchGpuInfo.GpuDevice> gpus = TorchGpuInfo.getGPUs();
			if (gpus.isEmpty()) {
				sb.append("GPU: none detected\n");
			}
			for (TorchGpuInfo.GpuDevice g : gpus) {
				sb.append("GPU: ").append(g.name).append("\n");
			}
		}
		return sb.toString().trim();
	}

	/**
	 * @return a readable description of a DJL device.
	 */
	private static String describeDevice(ai.djl.Device device) {
		if (device == null) return "unknown";
		String type = device.getDeviceType();
		if ("mps".equals(type)) return "Apple GPU (MPS)";
		if (device.isGpu()) return "NVIDIA GPU (CUDA) " + device.getDeviceId();
		if ("cpu".equals(type)) return "CPU";
		return device.toString();
	}

	/**
	 * Show the summary in a pop over so it can be read and copied.
	 */
	private void showPopOver() {
		PamVBox content = new PamVBox();
		content.setSpacing(8);
		content.setPadding(new Insets(10));
		content.setMaxWidth(440);

		Label title = new Label(TITLE);
		PamGuiManagerFX.titleFont2style(title);

		TextArea text = new TextArea(lastSummary == null ? CHECKING : lastSummary);
		text.setEditable(false);
		text.setWrapText(true);
		text.setPrefRowCount(9);
		text.setPrefColumnCount(42);

		Label advice = new Label(ADVICE);
		advice.setWrapText(true);
		advice.setMaxWidth(420);

		content.getChildren().addAll(title, text, advice);

		refresh(s -> text.setText(s));

		PamPopOver popOver = new PamPopOver(content);
		popOver.setResizeAbility(false);
		popOver.setDetachable(false);
		//the pop over window picks up the dialog's style sheets; the FlatLaf sheets
		//colour its body to match the light / dark scheme (see pamFlatLafLight.css).
		popOver.show(this);
	}
}
