package com.kira.kdownloader.media;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assume.assumeTrue;

@RunWith(AndroidJUnit4.class)
public class MediaStoreWriterAndroidTest {
    /** The media index can keep a name reserved for a file that was deleted outside Android. */
    @Test public void savesWhenTheIndexStillListsADeletedFileWithTheSameName() throws Exception {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q);
        Context context = ApplicationProvider.getApplicationContext();
        String name = "publish-again-" + System.currentTimeMillis() + ".mp4";
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        values.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4");
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/KDownloader");
        Uri stale = context.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        File source = new File(context.getCacheDir(), name);
        Uri saved = null;
        try {
            assertNotNull(stale);
            try (FileOutputStream output = new FileOutputStream(source)) {
                output.write(new byte[]{0, 0, 0, 20, 102, 116, 121, 112});
            }
            saved = MediaStoreWriter.publish(context, source);
            assertNotNull(MediaUris.readable(context, saved, false));
        } finally {
            source.delete();
            if (saved != null) context.getContentResolver().delete(saved, null, null);
            if (stale != null) context.getContentResolver().delete(stale, null, null);
        }
    }
}
