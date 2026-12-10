package com.agentu.app.data.local;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "cache_metadata")
public final class CacheMetadata {
    @PrimaryKey public int id = 1;
    public Long refreshedAt;
}
