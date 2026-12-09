package rawDeepLearningClassifier;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.json.JSONObject;

import PamController.PamguardVersionInfo;

/**
 * Checks whether a deep learning model needs a newer version of PAMGuard than
 * the one that is running.
 * <p>
 * A model's JSON metadata can contain an optional field giving the earliest
 * version of PAMGuard the model works with, e.g.
 *
 * <pre>
 * "pamguard_version": "2.03.01"
 * </pre>
 *
 * The misspelling "pamgaurd_version" is also accepted. The version should be a
 * string. The field is looked for at the top level of the JSON and one level
 * down (e.g. inside "framework_info"). If the field is absent the model is
 * treated as compatible.
 * <p>
 * The metadata is read straight from the model file (models are zip archives -
 * .zip, .ktpb, .kgu and PyTorch files are all zips) without loading the model,
 * so an incompatible model is never passed to the deep learning engine.
 *
 * @author Jamie Macaulay
 */
public class DLModelVersionCheck {

	/**
	 * The JSON field holding the minimum PAMGuard version.
	 */
	public static final String PAMGUARD_VERSION_FIELD = "pamguard_version";

	/**
	 * Common misspelling of {@link #PAMGUARD_VERSION_FIELD}, also accepted.
	 */
	public static final String PAMGUARD_VERSION_FIELD_ALT = "pamgaurd_version";

	/**
	 * Don't try to parse zip entries larger than this as metadata.
	 */
	private static final long MAX_METADATA_SIZE = 5 * 1024 * 1024;

	/**
	 * The minimum version required by the last model which failed the check. Used
	 * to make the warning message more informative.
	 */
	private static volatile String lastRequiredVersion = null;

	/**
	 * Get the minimum PAMGuard version required by the last model that failed
	 * {@link #isModelCompatible(File)}.
	 *
	 * @return the required version, or null.
	 */
	public static String getLastRequiredVersion() {
		return lastRequiredVersion;
	}

	/**
	 * Check whether a model can be loaded by this version of PAMGuard.
	 *
	 * @param modelFile - the model file.
	 * @return true if the model has no minimum version or the minimum version is
	 *         not newer than the running PAMGuard. Also true if the file cannot be
	 *         read - other checks will deal with that.
	 */
	public static boolean isModelCompatible(File modelFile) {
		String required = getRequiredPamguardVersion(modelFile);
		if (required == null) {
			return true;
		}
		boolean ok = isVersionSufficient(PamguardVersionInfo.version, required);
		if (!ok) {
			lastRequiredVersion = required;
			System.err.println("DLModelVersionCheck: the model " + modelFile.getName() + " needs PAMGuard " + required
					+ " or later. This is PAMGuard " + PamguardVersionInfo.version);
		}
		return ok;
	}

	/**
	 * Get the minimum PAMGuard version from a model's metadata.
	 *
	 * @param modelFile - the model file. This can be a zip archive containing JSON
	 *                  metadata or a JSON metadata file.
	 * @return the minimum version string, or null if there is none.
	 */
	public static String getRequiredPamguardVersion(File modelFile) {
		if (modelFile == null || !modelFile.isFile()) {
			return null;
		}
		try {
			if (isZipFile(modelFile)) {
				return getVersionFromZip(modelFile);
			}
			if (modelFile.length() <= MAX_METADATA_SIZE) {
				String text = new String(Files.readAllBytes(modelFile.toPath()), StandardCharsets.UTF_8);
				return getVersionFromJSON(text);
			}
		} catch (Exception e) {
			System.err.println("DLModelVersionCheck: could not read metadata from " + modelFile + ": " + e.getMessage());
		}
		return null;
	}

	/**
	 * Look through the entries in a zip archive for JSON metadata with a version
	 * field.
	 */
	private static String getVersionFromZip(File zip) throws IOException {
		try (ZipFile zipFile = new ZipFile(zip)) {
			Enumeration<? extends ZipEntry> entries = zipFile.entries();
			while (entries.hasMoreElements()) {
				ZipEntry entry = entries.nextElement();
				if (entry.isDirectory() || !isMetadataEntry(entry)) {
					continue;
				}
				try (InputStream in = zipFile.getInputStream(entry)) {
					String version = getVersionFromJSON(readText(in));
					if (version != null) {
						return version;
					}
				} catch (Exception e) {
					// not JSON - ignore
				}
			}
		}
		return null;
	}

	/**
	 * Check whether a zip entry could be JSON metadata.
	 */
	private static boolean isMetadataEntry(ZipEntry entry) {
		long size = entry.getSize();
		if (size > MAX_METADATA_SIZE) {
			return false;
		}
		String name = entry.getName().toLowerCase();
		if (name.startsWith("__macosx/") || name.contains("/._") || name.startsWith("._")) {
			return false;
		}
		// .pdtf - PAMGuard zip models, .json - Ketos/Koogu etc., /extra/ - metadata
		// stored inside a PyTorch (TorchScript) model.
		return name.endsWith(".pdtf") || name.endsWith(".json") || name.endsWith(".pgdl") || name.contains("/extra/");
	}

	private static String readText(InputStream in) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buf = new byte[8192];
		int n;
		while ((n = in.read(buf)) > 0) {
			out.write(buf, 0, n);
			if (out.size() > MAX_METADATA_SIZE) {
				throw new IOException("Metadata too large");
			}
		}
		return out.toString(StandardCharsets.UTF_8.name());
	}

	/**
	 * Get the version field from a JSON string.
	 *
	 * @param jsonString - the JSON string.
	 * @return the version or null if the string is not JSON or has no version
	 *         field.
	 */
	public static String getVersionFromJSON(String jsonString) {
		if (jsonString == null) {
			return null;
		}
		jsonString = jsonString.trim();
		if (!jsonString.startsWith("{")) {
			return null;
		}
		try {
			return findVersion(new JSONObject(jsonString), 0);
		} catch (Exception e) {
			return null;
		}
	}

	private static String findVersion(JSONObject object, int depth) {
		for (String field : new String[] { PAMGUARD_VERSION_FIELD, PAMGUARD_VERSION_FIELD_ALT }) {
			if (object.has(field) && !object.isNull(field)) {
				String version = object.get(field).toString().trim();
				if (!version.isEmpty()) {
					return version;
				}
			}
		}
		if (depth >= 1) {
			return null;
		}
		for (String key : object.keySet()) {
			Object child = object.opt(key);
			if (child instanceof JSONObject) {
				String version = findVersion((JSONObject) child, depth + 1);
				if (version != null) {
					return version;
				}
			}
		}
		return null;
	}

	/**
	 * Check whether a PAMGuard version is at least a required version. Versions
	 * are compared part by part (split on '.'), each part by its number and then by
	 * any letters that follow it, so "2.02.19af" is newer than "2.02.19" and
	 * older than "2.03". A leading "v" is ignored.
	 *
	 * @param current  - the version of PAMGuard that is running.
	 * @param required - the minimum version required.
	 * @return true if current is the same as or newer than required.
	 */
	public static boolean isVersionSufficient(String current, String required) {
		return compareVersions(current, required) >= 0;
	}

	/**
	 * Compare two PAMGuard version strings.
	 *
	 * @return negative if a is older than b, 0 if the same and positive if a is
	 *         newer.
	 */
	public static int compareVersions(String a, String b) {
		String[] pa = cleanVersion(a).split("\\.");
		String[] pb = cleanVersion(b).split("\\.");
		int n = Math.max(pa.length, pb.length);
		for (int i = 0; i < n; i++) {
			String sa = i < pa.length ? pa[i] : "";
			String sb = i < pb.length ? pb[i] : "";
			int c = comparePart(sa, sb);
			if (c != 0) {
				return c;
			}
		}
		return 0;
	}

	private static String cleanVersion(String v) {
		if (v == null) {
			return "";
		}
		v = v.trim();
		if (v.startsWith("v") || v.startsWith("V")) {
			v = v.substring(1);
		}
		return v;
	}

	private static int comparePart(String a, String b) {
		int ia = 0;
		while (ia < a.length() && Character.isDigit(a.charAt(ia)))
			ia++;
		int ib = 0;
		while (ib < b.length() && Character.isDigit(b.charAt(ib)))
			ib++;
		long na = ia == 0 ? 0 : Long.parseLong(a.substring(0, Math.min(ia, 18)));
		long nb = ib == 0 ? 0 : Long.parseLong(b.substring(0, Math.min(ib, 18)));
		if (na != nb) {
			return Long.compare(na, nb);
		}
		return a.substring(ia).toLowerCase().compareTo(b.substring(ib).toLowerCase());
	}

	/**
	 * Check whether a file is a zip archive by reading its first bytes.
	 */
	private static boolean isZipFile(File file) {
		try (FileInputStream in = new FileInputStream(file)) {
			byte[] sig = new byte[4];
			if (in.read(sig) != 4) {
				return false;
			}
			return sig[0] == 'P' && sig[1] == 'K' && sig[2] == 3 && sig[3] == 4;
		} catch (IOException e) {
			return false;
		}
	}

}
