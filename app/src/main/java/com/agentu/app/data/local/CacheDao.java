package com.agentu.app.data.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface CacheDao {
    @Query("SELECT * FROM jobs ORDER BY receivedAt DESC, id")
    List<JobEntity> jobs();

    @Query("SELECT * FROM assignments ORDER BY dueAt, id")
    List<AssignmentEntity> assignments();

    @Query("SELECT * FROM notes ORDER BY createdAt DESC, id")
    List<NoteEntity> notes();

    @Query("SELECT * FROM cache_metadata WHERE id = 1")
    CacheMetadata metadata();

    @Insert void insertJobs(List<JobEntity> jobs);

    @Insert void insertAssignments(List<AssignmentEntity> assignments);

    @Insert void insertNotes(List<NoteEntity> notes);

    @Insert void insertNote(NoteEntity note);

    @Insert void insertMetadata(CacheMetadata metadata);

    @Query("UPDATE cache_metadata SET refreshedAt = :time WHERE id = 1")
    void markRefreshed(long time);

    @Query("UPDATE notes SET driveState = 'DEMO_SAVED' WHERE id = :id AND driveState = 'FAILED'")
    int retryDriveSave(String id);
}
