package com.agentu.app.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.agentu.app.data.model.DashboardSnapshot.Assignment;

import java.time.Instant;

@Entity(tableName = "assignments")
public final class AssignmentEntity {
    @PrimaryKey @NonNull public String id = "";
    public String title;
    public String course;
    public Long dueAt;
    public boolean submitted;

    public static AssignmentEntity from(Assignment item) {
        AssignmentEntity row = new AssignmentEntity();
        row.id = item.id;
        row.title = item.title;
        row.course = item.course;
        row.dueAt = item.dueAt == null ? null : item.dueAt.toEpochMilli();
        row.submitted = item.submitted;
        return row;
    }

    public Assignment toModel() {
        return new Assignment(id,
                title,
                course,
                dueAt == null ? null : Instant.ofEpochMilli(dueAt),
                submitted);
    }
}
