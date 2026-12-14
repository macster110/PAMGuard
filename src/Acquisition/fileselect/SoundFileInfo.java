package Acquisition.fileselect;

import java.io.File;
import java.util.function.ToLongFunction;

import javax.sound.sampled.AudioFormat;

import org.apache.commons.io.FilenameUtils;

import PamUtils.PamCalendar;
import PamUtils.worker.filelist.WavFileType;

/**
 * Metadata for one sound file, shown in the file tables of the file and folder
 * selection dialogs. Reading it opens the file header, so it's done in the background.
 */
public class SoundFileInfo {

	public final WavFileType file;

	private volatile boolean loaded;

	private long startTime;

	private float duration;

	private float sampleRate;

	private int channels;

	private int bitDepth;

	private String error;

	public SoundFileInfo(WavFileType file) {
		this.file = file;
	}

	/**
	 * Read the metadata. Safe to call from a background thread.
	 * @param startTimeFunction gets the file start time (from the file name, using the
	 * acquisition's file date settings). May be null.
	 */
	public void load(ToLongFunction<File> startTimeFunction) {
		if (loaded) {
			return;
		}
		try {
			if (startTimeFunction != null) {
				startTime = startTimeFunction.applyAsLong(file);
			}
			AudioFormat format = file.getAudioInfo();
			if (format != null) {
				sampleRate = format.getSampleRate();
				channels = format.getChannels();
				bitDepth = format.getSampleSizeInBits();
				duration = file.getDurationInSeconds();
			}
			else {
				error = "Unreadable";
			}
		}
		catch (Exception e) {
			error = e.getMessage();
		}
		loaded = true;
	}

	public boolean isLoaded() {
		return loaded;
	}

	public String getName() {
		return file.getName();
	}

	/**
	 * @param root the selected folder the file was found in
	 * @return the sub folder the file is in, relative to root, or "" if directly in root.
	 */
	public String getSubFolder(String root) {
		String parent = file.getParent();
		if (root == null || parent == null || !parent.startsWith(root) || parent.length() <= root.length()) {
			return "";
		}
		String rel = parent.substring(root.length());
		while (rel.startsWith(File.separator)) {
			rel = rel.substring(1);
		}
		return rel;
	}

	public String getStartTimeString() {
		if (!loaded) return "...";
		return startTime > 0 ? PamCalendar.formatDBDateTime(startTime) : "-";
	}

	public long getStartTime() {
		return startTime;
	}

	public String getDurationString() {
		if (!loaded) return "...";
		if (error != null || duration <= 0) return "-";
		long secs = Math.round(duration);
		return String.format("%d:%02d:%02d", secs / 3600, (secs / 60) % 60, secs % 60);
	}

	public float getDuration() {
		return duration;
	}

	public String getSampleRateString() {
		if (!loaded) return "...";
		if (error != null || sampleRate <= 0) return "-";
		return String.format("%.0f", sampleRate);
	}

	public float getSampleRate() {
		return sampleRate;
	}

	public String getChannelsString() {
		if (!loaded) return "...";
		return channels > 0 ? Integer.toString(channels) : "-";
	}

	public int getChannels() {
		return channels;
	}

	public String getBitDepthString() {
		if (!loaded) return "...";
		return bitDepth > 0 ? Integer.toString(bitDepth) : "-";
	}

	public int getBitDepth() {
		return bitDepth;
	}

	public String getSizeString() {
		double mb = file.length() / 1024. / 1024.;
		return mb < 10 ? String.format("%.2f", mb) : String.format("%.0f", mb);
	}

	public double getSizeMB() {
		return file.length() / 1024. / 1024.;
	}

	public String getType() {
		return FilenameUtils.getExtension(file.getName()).toLowerCase();
	}

	public String getError() {
		return error;
	}
}
