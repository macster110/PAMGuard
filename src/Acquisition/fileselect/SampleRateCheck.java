package Acquisition.fileselect;

import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;

/**
 * Checks whether a set of sound files all have the same sample rate and makes
 * a warning suggesting a Decimator module if they don't.
 */
public class SampleRateCheck {

	private SampleRateCheck() {
	}

	/**
	 * Count files by sample rate, using only files whose metadata has been read.
	 * @param infos file information
	 * @return number of files at each sample rate, in increasing rate.
	 */
	public static TreeMap<Float, Integer> countRates(Collection<SoundFileInfo> infos) {
		TreeMap<Float, Integer> rates = new TreeMap<>();
		for (SoundFileInfo f : infos) {
			if (f.isLoaded() && f.getSampleRate() > 0) {
				rates.merge(f.getSampleRate(), 1, Integer::sum);
			}
		}
		return rates;
	}

	/**
	 * Make a warning if there's more than one sample rate.
	 * @param rates number of files at each sample rate
	 * @param sampled true if the counts come from a sample of the files rather than all of them,
	 * in which case file counts aren't given.
	 * @return warning text, or null if there's only one sample rate.
	 */
	public static String makeWarning(Map<Float, Integer> rates, boolean sampled) {
		if (rates == null || rates.size() < 2) {
			return null;
		}
		StringBuilder sb = new StringBuilder("The sound files have different sample rates: ");
		boolean first = true;
		for (Map.Entry<Float, Integer> e : rates.entrySet()) {
			if (!first) sb.append(", ");
			first = false;
			sb.append(String.format("%.0f Hz", e.getKey()));
			if (!sampled) {
				sb.append(String.format(" (%d file%s)", e.getValue(), e.getValue() == 1 ? "" : "s"));
			}
		}
		sb.append(". Detectors and displays are set up for a single sample rate, so files at "
				+ "other rates may not be processed as expected. Consider adding a Decimator module "
				+ "after the Sound Acquisition to bring all the data to a common sample rate, and "
				+ "connecting the detectors to the Decimator.");
		return sb.toString();
	}
}
