package com.kira.kdownloader.data;

import androidx.lifecycle.LiveData;
import androidx.annotation.Nullable;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    LiveData<List<DownloadEntity>> observeAll();

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    List<DownloadEntity> getAllSync();

    @Insert long insert(DownloadEntity entity);

    @Query("UPDATE downloads SET status = :status, fileUri = :fileUri WHERE id = :id")
    void updateStatusAndUri(long id, DownloadStatus status, @Nullable String fileUri);

    @Query("UPDATE downloads SET fileUri = :fileUri WHERE id = :id")
    void updateFileUri(long id, @Nullable String fileUri);

    @Query("UPDATE downloads SET status = 'FAILED' WHERE status = 'RUNNING' AND createdAt < :time")
    void failRunningBefore(long time);

    @Nullable @Query("SELECT * FROM downloads WHERE id = :id") DownloadEntity getById(long id);
    @Query("SELECT fileUri FROM downloads WHERE fileUri IS NOT NULL") List<String> getAllFileUris();
    @Query("DELETE FROM downloads WHERE id = :id") void deleteById(long id);
    @Query("DELETE FROM downloads") void clearAll();
}
