package pamViewFX.fxNodes.utilsFX;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.effect.Effect;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;
import javafx.stage.Window;
import pamViewFX.PamGuiManagerFX;

/**
 * Frosts (blurs and dims) the window behind a dialog while the dialog is open,
 * so the user can see the dialog is on top of the main UI.
 * 
 * @author Jamie Macaulay
 */
public class FrostUtilsFX {

	/**
	 * How many dialogs are frosting each window root, so nested dialogs don't
	 * remove the frost too early.
	 */
	private static final WeakHashMap<Parent, Integer> frostCount = new WeakHashMap<>();

	/**
	 * The effects the children of each root had before it was frosted.
	 */
	private static final WeakHashMap<Parent, Map<Node, Effect>> oldEffects = new WeakHashMap<>();

	/**
	 * The clip each root had before it was frosted.
	 */
	private static final WeakHashMap<Parent, Node> oldClips = new WeakHashMap<>();

	/**
	 * Frost a window behind a dialog while the dialog shows.
	 * 
	 * @param dialog - the dialog window.
	 * @param owner  - the window to frost. If null, the dialog's owner or else the
	 *               main PAMGuard window is used.
	 */
	public static void frostWhileShowing(Window dialog, Window owner) {
		if (!isFrostSupported()) {
			return;
		}
		dialog.showingProperty().addListener((obs, wasShowing, showing) -> {
			Window target = owner;
			if (target == null && dialog instanceof javafx.stage.Stage) {
				target = ((javafx.stage.Stage) dialog).getOwner();
			}
			if (target == null && PamGuiManagerFX.getInstance() != null) {
				target = PamGuiManagerFX.getInstance().getMainScene();
			}
			if (target == null || target == dialog || target.getScene() == null) {
				return;
			}
			if (showing) {
				frost(target.getScene().getRoot());
			} else {
				unfrost(target.getScene().getRoot());
			}
		});
	}

	/**
	 * Check whether frosting can be used. It's on everywhere: the main window
	 * shrinking on Linux when a dialog opened was a JavaFX bug with modal dialogs
	 * (JDK-8332222, fixed in JavaFX 24), not the frost. Set the system property
	 * pamguard.frost to false to turn it off.
	 * 
	 * @return true if windows can be frosted.
	 */
	public static boolean isFrostSupported() {
		String prop = System.getProperty("pamguard.frost");
		if (prop != null) {
			return Boolean.parseBoolean(prop);
		}
		return true;
	}

	/**
	 * Frost a window's root node. The effect goes on the root's children, and the
	 * root is clipped to its own size, so the blur never makes the content larger
	 * than the window (a blur on the root itself grows its bounds, which can make
	 * the window resize on some Linux window managers).
	 * 
	 * @param root - the root node.
	 */
	public static void frost(Parent root) {
		int n = frostCount.getOrDefault(root, 0);
		if (n == 0) {
			ColorAdjust dim = new ColorAdjust();
			dim.setBrightness(-0.25);
			dim.setSaturation(-0.3);
			GaussianBlur blur = new GaussianBlur(8);
			blur.setInput(dim);
			List<Node> children = new ArrayList<>(root.getChildrenUnmodifiable());
			Map<Node, Effect> old = new HashMap<>();
			for (Node child : children) {
				old.put(child, child.getEffect());
				child.setEffect(blur);
			}
			oldEffects.put(root, old);
			oldClips.put(root, root.getClip());
			if (root instanceof Region) {
				Region region = (Region) root;
				Rectangle clip = new Rectangle();
				clip.widthProperty().bind(region.widthProperty());
				clip.heightProperty().bind(region.heightProperty());
				root.setClip(clip);
			}
		}
		frostCount.put(root, n + 1);
	}

	/**
	 * Remove the frost from a window's root node.
	 * 
	 * @param root - the root node.
	 */
	public static void unfrost(Parent root) {
		int n = frostCount.getOrDefault(root, 0);
		if (n <= 1) {
			frostCount.remove(root);
			Map<Node, Effect> old = oldEffects.remove(root);
			if (old != null) {
				for (Map.Entry<Node, Effect> entry : old.entrySet()) {
					entry.getKey().setEffect(entry.getValue());
				}
			}
			if (oldClips.containsKey(root)) {
				root.setClip(oldClips.remove(root));
			}
		} else {
			frostCount.put(root, n - 1);
		}
	}
}
