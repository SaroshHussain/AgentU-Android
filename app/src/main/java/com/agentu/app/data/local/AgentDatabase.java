package com.agentu.app.data.local;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {JobEntity.class, AssignmentEntity.class, NoteEntity.class, CacheMetadata.class}, version = 1)
public abstract class AgentDatabase extends RoomDatabase {
    private static AgentDatabase instance;

    public abstract CacheDao cache();

    public static synchronized AgentDatabase get(Context context) {
        if (instance == null) {
            instance = Room.databaseBuilder(context.getApplicationContext(), AgentDatabase.class, "agentu.db").build();
        }
        return instance;
    }
}
