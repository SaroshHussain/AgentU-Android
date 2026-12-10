package com.agentu.app.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.agentu.app.data.model.DashboardSnapshot.Job;

import java.time.Instant;

@Entity(tableName = "jobs")
public final class JobEntity {
    @PrimaryKey @NonNull public String id = "";
    public String title;
    public String company;
    public String location;
    public String type;
    public String summary;
    public String skills;
    public String email;
    public String applyUrl;
    public long receivedAt;

    public static JobEntity from(Job item) {
        JobEntity row = new JobEntity();
        row.id = item.id;
        row.title = item.title;
        row.company = item.company;
        row.location = item.location;
        row.type = item.type;
        row.summary = item.summary;
        row.skills = item.skills;
        row.email = item.email;
        row.applyUrl = item.applyUrl;
        row.receivedAt = item.receivedAt.toEpochMilli();
        return row;
    }

    public Job toModel() {
        return new Job(id,
                title,
                company,
                location,
                type,
                Instant.ofEpochMilli(receivedAt),
                summary,
                skills,
                email,
                applyUrl);
    }
}
