package net.runelite.client.plugins.mobile;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import net.runelite.client.RuneLite;

/**
 * Mirrors screenshots saved inside private app storage into Android's shared Pictures/RuneLite
 * collection so they appear immediately in Photos/Gallery without needing desktop folder access.
 */
public final class ScreenshotGallery
{
	private static final String TAG = "ScreenshotGallery";
	private static volatile Context appContext;

	private ScreenshotGallery() {}

	public static void attach(Context context)
	{
		appContext = context.getApplicationContext();
	}

	static void export(File screenshotFile)
	{
		Context ctx = appContext;
		if (ctx == null || screenshotFile == null || !screenshotFile.isFile())
		{
			return;
		}

		String relativeSubdir = relativeSubdir(screenshotFile);
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
		{
			exportViaMediaStore(ctx, screenshotFile, relativeSubdir);
		}
		else
		{
			exportLegacy(ctx, screenshotFile, relativeSubdir);
		}
	}

	private static String relativeSubdir(File screenshotFile)
	{
		try
		{
			String rootPath = RuneLite.SCREENSHOT_DIR.getCanonicalPath();
			File parent = screenshotFile.getParentFile();
			if (parent == null)
			{
				return "";
			}
			String parentPath = parent.getCanonicalPath();
			if (parentPath.equals(rootPath))
			{
				return "";
			}
			String prefix = rootPath + File.separator;
			if (parentPath.startsWith(prefix))
			{
				return parentPath.substring(prefix.length()).replace('\\', '/');
			}
		}
		catch (IOException ignored)
		{
			// Fall back to the top-level RuneLite album.
		}
		return "";
	}

	private static void exportViaMediaStore(Context ctx, File screenshotFile, String relativeSubdir)
	{
		ContentResolver resolver = ctx.getContentResolver();
		String relativePath = Environment.DIRECTORY_PICTURES + "/RuneLite"
			+ (relativeSubdir.isEmpty() ? "" : "/" + relativeSubdir);

		ContentValues values = new ContentValues();
		values.put(MediaStore.Images.Media.DISPLAY_NAME, screenshotFile.getName());
		values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
		values.put(MediaStore.Images.Media.RELATIVE_PATH, relativePath);
		values.put(MediaStore.Images.Media.IS_PENDING, 1);

		Uri collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
		Uri itemUri = null;
		try
		{
			itemUri = resolver.insert(collection, values);
			if (itemUri == null)
			{
				Log.w(TAG, "MediaStore insert returned null for " + screenshotFile.getName());
				return;
			}
			try (InputStream in = new FileInputStream(screenshotFile);
				OutputStream out = resolver.openOutputStream(itemUri))
			{
				if (out == null)
				{
					throw new IOException("Could not open MediaStore output stream");
				}
				copy(in, out);
			}

			ContentValues publish = new ContentValues();
			publish.put(MediaStore.Images.Media.IS_PENDING, 0);
			resolver.update(itemUri, publish, null, null);
			Log.i(TAG, "Exported screenshot to Gallery: " + relativePath + "/" + screenshotFile.getName());
		}
		catch (Throwable t)
		{
			Log.w(TAG, "Failed to export screenshot to MediaStore", t);
			if (itemUri != null)
			{
				try
				{
					resolver.delete(itemUri, null, null);
				}
				catch (Throwable ignored)
				{
					// Best-effort cleanup of pending row.
				}
			}
		}
	}

	@SuppressWarnings("deprecation")
	private static void exportLegacy(Context ctx, File screenshotFile, String relativeSubdir)
	{
		if (ctx.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED)
		{
			return;
		}
		try
		{
			File pictures = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
			File targetDir = relativeSubdir.isEmpty()
				? new File(pictures, "RuneLite")
				: new File(new File(pictures, "RuneLite"), relativeSubdir);
			if (!targetDir.exists() && !targetDir.mkdirs())
			{
				Log.w(TAG, "Could not create legacy screenshot directory: " + targetDir);
				return;
			}
			File outFile = new File(targetDir, screenshotFile.getName());
			try (InputStream in = new FileInputStream(screenshotFile);
				OutputStream out = new FileOutputStream(outFile))
			{
				copy(in, out);
			}
			MediaScannerConnection.scanFile(ctx, new String[]{outFile.getAbsolutePath()}, new String[]{"image/png"}, null);
			Log.i(TAG, "Exported screenshot to Gallery: " + outFile.getAbsolutePath());
		}
		catch (Throwable t)
		{
			Log.w(TAG, "Failed to export screenshot on legacy storage", t);
		}
	}

	private static void copy(InputStream in, OutputStream out) throws IOException
	{
		byte[] buf = new byte[16 * 1024];
		int n;
		while ((n = in.read(buf)) != -1)
		{
			out.write(buf, 0, n);
		}
	}
}
