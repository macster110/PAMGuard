package pamViewFX.fxNodes.utilsFX;

import java.util.WeakHashMap;

import javafx.scene.Parent;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.effect.Effect;
import javafx.scene.effect.GaussianBlur;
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
	 * The effect each root had before it was frosted.
	 */
	private static final WeakHashMap<Parent, Effect> oldEffects = new WeakHashMap<>();

	/**
	 * Frost a window behind a dialog while the dialog shows.
	 * 
	 * @param dialog - the dialog window.
	 * @param owner  - the window to frost. If null, the dialog's owner or else the
	 *               main PAMGuard window is used.
	 */
	public static void frostWhileShowing(Window dialog, Window owner) {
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
	 * Frost a node.
	 * 
	 * @param root - the node.
	 */
	public static void frost(Parent root) {
		int n = frostCount.getOrDefault(root, 0);
		if (n == 0) {
			oldEffects.put(root, root.getEffect());
			ColorAdjust dim = new ColorAdjust();
			dim.setBrightness(-0.25);
			dim.setSaturation(-0.3);
			GaussianBlur blur = new GaussianBlur(8);
			blur.setInput(dim);
			root.setEffect(blur);
		}
		frostCount.put(root, n + 1);
	}

	/**
	 * Remove the frost from a node.
	 * 
	 * @param root - the node.
	 */
	public static void unfrost(Parent root) {
		int n = frostCount.getOrDefault(root, 0);
		if (n <= 1) {
			frostCount.remove(root);
			root.setEffect(oldEffects.remove(root));
		} else {
			frostCount.put(root, n - 1);
		}
	}
}
