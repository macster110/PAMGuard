package rawDeepLearningClassifier;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

import ai.djl.engine.Engine;

/**
 * WORKAROUND for a Deep Java Library (DJL) bug which stops the CUDA (GPU) build
 * of PyTorch loading on Windows. Remove this class, and the single call to it in
 * {@link TorchGpuInfo#getPyTorchEngine(String)}, once DJL is fixed.
 * <p>
 * <b>The bug.</b> DJL downloads the CUDA build of PyTorch to a cache folder (e.g.
 * {@code ~/.djl.ai/pytorch/2.7.1-cu128-win-x86_64}) and loads its DLLs in
 * alphabetical order with {@code System.load} (ai.djl.pytorch.jni.LibUtils, the
 * same in DJL 0.36 to 0.40). Windows does not look in a DLL's own folder for the
 * DLLs it depends on, so e.g. cublas64_12.dll fails with "Can't find dependent
 * libraries" because cublasLt64_12.dll, which comes after it alphabetically, is
 * not loaded yet. It only works if a CUDA toolkit with the same major version
 * (CUDA 12 for PyTorch 2.7.1) is on the PATH. DJL special cases the cuDNN 7 and
 * 8 DLLs but not the cuBLAS / cuDNN 9 DLLs PyTorch 2.7.1 uses. Linux is not
 * affected (the libraries find each other through their RPATH).
 * <p>
 * <b>The workaround.</b> Load every DLL in the folder in repeated passes,
 * retrying the ones which fail until a pass loads nothing new. Once a DLL is
 * loaded Windows resolves later dependencies on it by name, so this loads them
 * all whatever the order. DJL's own loading then succeeds because the DLLs are
 * already loaded.
 *
 * @author Jamie Macaulay
 */
public final class DJLWindowsCudaFix {

	private static boolean done = false;

	private DJLWindowsCudaFix() {
	}

	/**
	 * Preload the DLLs of the CUDA build of PyTorch on Windows. Does nothing on
	 * other operating systems, if a non CUDA build is forced with PYTORCH_FLAVOR,
	 * or if it has already run. Safe to call more than once.
	 *
	 * @param pytorchVersion - the PyTorch version, e.g. "2.7.1".
	 * @param flavorOverride - the PYTORCH_FLAVOR override, or null.
	 * @param logPrefix      - prefix for log messages.
	 */
	public static synchronized void preloadCudaLibraries(String pytorchVersion, String flavorOverride, String logPrefix) {
		if (done) {
			return;
		}
		done = true;
		try {
			String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
			if (!os.contains("win")) {
				return;
			}
			if (flavorOverride != null && !flavorOverride.startsWith("cu")) {
				return;
			}

			File cudaDir = findCudaDir(pytorchVersion, flavorOverride);
			if (cudaDir == null) {
				//Not downloaded yet. Let DJL download it - this first attempt loads the
				//engine if it can, or fails with the bug above but leaves the CUDA build
				//on disk. DJL keeps no state after a failed load, so it retries later.
				try {
					Engine.getEngine(TorchGpuInfo.PYTORCH_ENGINE);
					return; //it loaded - nothing to do.
				}
				catch (Throwable e) {
					cudaDir = findCudaDir(pytorchVersion, flavorOverride);
				}
				if (cudaDir == null) {
					return;
				}
			}
			loadInPasses(cudaDir, logPrefix);
		}
		catch (Throwable e) {
			System.err.println(logPrefix + ": could not preload the CUDA PyTorch libraries: " + e.getMessage());
		}
	}

	/**
	 * Find DJL's cache folder for the CUDA build of PyTorch.
	 *
	 * @return the folder or null if there is none.
	 */
	private static File findCudaDir(String pytorchVersion, String flavorOverride) {
		File cacheDir = ai.djl.util.Utils.getEngineCacheDir("pytorch").toFile();
		File[] dirs = cacheDir.listFiles(f -> f.isDirectory()
				&& f.getName().startsWith(pytorchVersion + "-cu") && f.getName().endsWith("-win-x86_64"));
		if (dirs == null || dirs.length == 0) {
			return null;
		}
		if (flavorOverride != null) {
			for (File d : dirs) {
				if (d.getName().contains("-" + flavorOverride + "-")) return d;
			}
			return null;
		}
		//the newest CUDA build if there are several.
		Arrays.sort(dirs);
		return dirs[dirs.length - 1];
	}

	/**
	 * Load every DLL in a folder, retrying the ones which fail until a pass loads
	 * nothing new.
	 */
	private static void loadInPasses(File dir, String logPrefix) {
		File[] files = dir.listFiles(f -> {
			String n = f.getName().toLowerCase(Locale.ROOT);
			//not DJL's own JNI library (DJL loads that itself) or the alternative nvrtc.
			return n.endsWith(".dll") && !n.contains("djl_torch") && !n.endsWith(".alt.dll");
		});
		if (files == null || files.length == 0) {
			return;
		}
		List<File> remaining = new ArrayList<>(Arrays.asList(files));
		int loaded = 0;
		boolean progress = true;
		while (progress && !remaining.isEmpty()) {
			progress = false;
			Iterator<File> it = remaining.iterator();
			while (it.hasNext()) {
				File f = it.next();
				try {
					System.load(f.getAbsolutePath());
					it.remove();
					loaded++;
					progress = true;
				}
				catch (Throwable e) {
					//a dependency is not loaded yet - try again on the next pass.
				}
			}
		}
		System.out.println(logPrefix + ": preloaded " + loaded + " of " + files.length
				+ " CUDA PyTorch libraries from " + dir + " (DJL Windows workaround)");
		if (!remaining.isEmpty()) {
			StringBuilder sb = new StringBuilder();
			for (File f : remaining) {
				if (sb.length() > 0) sb.append(", ");
				sb.append(f.getName());
			}
			System.err.println(logPrefix + ": could not load: " + sb);
		}
	}
}
