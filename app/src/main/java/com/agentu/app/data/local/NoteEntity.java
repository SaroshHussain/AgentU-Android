package com.agentu.app.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.agentu.app.data.model.DashboardSnapshot.Note;
import com.agentu.app.data.model.NoteContent;

import java.time.Instant;

@Entity(tableName = "notes")
public final class NoteEntity {
    @PrimaryKey @NonNull public String id = "";
    public String title;
    public String course;
    public String sourceFile;
    public String driveState;
    public String driveUrl;
    public String overview;
    public String concepts;
    public String definitions;
    public String example;
    public String summary;
    public long createdAt;

    public static NoteEntity from(Note item) {
        NoteEntity row = new NoteEntity();
        row.id = item.id;
        row.title = item.title;
        row.course = item.course;
        row.sourceFile = item.sourceFile;
        row.driveState = item.driveState.name();
        row.driveUrl = item.driveUrl;
        row.overview = item.content.overview;
        row.concepts = item.content.concepts;
        row.definitions = item.content.definitions;
        row.example = item.content.example;
        row.summary = item.content.summary;
        row.createdAt = item.createdAt.toEpochMilli();
        return row;
    }

    public Note toModel() {
        return new Note(id,
                title,
                course,
                sourceFile,
                Instant.ofEpochMilli(createdAt),
                new NoteContent(overview, concepts, definitions, example, summary),
                Note.DriveState.valueOf(driveState),
                driveUrl);
    }
}
