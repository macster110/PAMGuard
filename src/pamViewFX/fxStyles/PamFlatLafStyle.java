package pamViewFX.fxStyles;

import java.util.ArrayList;

import javafx.application.Application;

/*
 *  PAMGUARD - Passive Acoustic Monitoring GUARDianship.
 * To assist in the Detection Classification and Localisation
 * of marine mammals (cetaceans).
 *
 * Copyright (C) 2006
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 2
 * of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */

/**
 * Style for the JavaFX GUI which matches the FlatLaf look and feel of the Swing
 * GUI. It is built from the same FlatLaf style sheets that {@link PamDefaultStyle}
 * uses for JavaFX panes inside the Swing GUI (pamFlatLafLight.css,
 * pamFlatLafDark.css, pamFlatLafNight.css and pamSettingsFlatLaf.css), plus a few
 * JavaFX GUI only sheets on top (pamFlatLafFX*.css, pamSettingsFlatLafFX*.css)
 * for the parts of the JavaFX GUI the Swing GUI doesn't have. Those sheets are
 * only ever added by this class, so the Swing GUI is unchanged.
 * <p>
 * The base style of every window (the user agent style sheet) is the standard
 * JavaFX Modena style, which the FlatLaf sheets are written on top of.
 * <p>
 * Follows {@link FXColourMode} in the same way as {@link PamAtlantaStyle}: the
 * displays follow the colour scheme, and the dialogs and sliding settings panes
 * are dark except in the Light mode. Which of the two styles the JavaFX GUI uses
 * is set by {@link PamStylesManagerFX#getFXTheme()}.
 *
 * @author Jamie Macaulay
 */
public class PamFlatLafStyle extends PamDefaultStyle {

	/**
	 * The FlatLaf Light sheet. Always the base, also for the dark schemes, which
	 * are overrides of it.
	 */
	protected String flatLafLightCSS = "/Resources/css/pamFlatLafLight.css";

	/**
	 * JavaFX GUI additions to the FlatLaf sheets: the PAMGuard colour names and
	 * the furniture of the JavaFX GUI (hiding pane buttons, pop overs, the
	 * acoustic scroller, the module tool tips...).
	 */
	protected String flatLafFXCSS = "/Resources/css/pamFlatLafFX.css";

	/**
	 * Dark scheme values for {@link #flatLafFXCSS}.
	 */
	protected String flatLafFXDarkCSS = "/Resources/css/pamFlatLafFXDark.css";

	/**
	 * Night scheme values for {@link #flatLafFXCSS}.
	 */
	protected String flatLafFXNightCSS = "/Resources/css/pamFlatLafFXNight.css";

	/**
	 * JavaFX GUI additions to the sliding settings pane sheet.
	 */
	protected String slidingFXCSS = "/Resources/css/pamSettingsFlatLafFX.css";

	/**
	 * Makes the sliding settings panes light, for the Light colour mode.
	 */
	protected String slidingFXLightCSS = "/Resources/css/pamSettingsFlatLafFXLight.css";

	public PamFlatLafStyle() {
		// the JavaFX GUI is always FlatLaf, whatever Swing look and feel is set.
		super.guiCSS = flatLafLightCSS;
		super.dialogCSS = flatLafLightCSS;
	}

	/**
	 * Add the sheets for a light or dark main style: the FlatLaf base sheet, the
	 * dark and night overrides if needed, and the JavaFX GUI additions.
	 *
	 * @param cssStyles list to add to
	 * @param dark      true for the dark (Dark or Night) style
	 */
	private void addMainSheets(ArrayList<String> cssStyles, boolean dark) {
		boolean night = isNightScheme();
		addSheet(cssStyles, flatLafLightCSS);
		if (dark) {
			addSheet(cssStyles, darkOverrideCSS);
			if (night) {
				addSheet(cssStyles, nightOverrideCSS);
			}
		}
		addSheet(cssStyles, flatLafFXCSS);
		if (dark) {
			addSheet(cssStyles, flatLafFXDarkCSS);
			if (night) {
				addSheet(cssStyles, flatLafFXNightCSS);
			}
		}
	}

	/**
	 * The displays follow the colour scheme: light for Light and Light/Dark, dark
	 * for Dark and Night.
	 */
	@Override
	public ArrayList<String> getGUICSS() {
		ArrayList<String> cssStyles = new ArrayList<String>();
		addMainSheets(cssStyles, isDarkScheme());
		return cssStyles;
	}

	/**
	 * Dialogs are dark, except in the Light colour mode.
	 */
	@Override
	public ArrayList<String> getDialogCSS() {
		ArrayList<String> cssStyles = new ArrayList<String>();
		addMainSheets(cssStyles, !FXColourMode.isAllLight());
		return cssStyles;
	}

	/**
	 * The sliding panes are dark, as in the Swing GUI (see
	 * {@link PamDefaultStyle#getSlidingDialogCSS()}), except in the Light colour
	 * mode.
	 */
	@Override
	public ArrayList<String> getSlidingDialogCSS() {
		ArrayList<String> cssStyles;
		if (FXColourMode.isAllLight()) {
			cssStyles = new ArrayList<String>();
			addSheet(cssStyles, flatLafLightCSS);
			addSheet(cssStyles, slidingDialogCSS);
			addSheet(cssStyles, slidingFXLightCSS);
		}
		else {
			cssStyles = super.getSlidingDialogCSS();
		}
		addSheet(cssStyles, slidingFXCSS);
		return cssStyles;
	}

	/**
	 * Windows which add no style sheets of their own (e.g. plain alerts) get the
	 * dialog style, so they aren't drawn in the plain Modena look.
	 */
	@Override
	public ArrayList<String> getUnstyledWindowStylesheets() {
		return getDialogCSS();
	}

	/**
	 * The FlatLaf sheets are written on top of the standard JavaFX Modena style.
	 */
	@Override
	public String getUserAgentStylesheet() {
		return Application.STYLESHEET_MODENA;
	}

}
