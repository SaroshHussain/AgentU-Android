package com.agentu.app.data.repository;

import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.data.model.DashboardSnapshot.Assignment;
import com.agentu.app.data.model.DashboardSnapshot.Job;
import com.agentu.app.data.model.DashboardSnapshot.Note;
import com.agentu.app.data.model.DashboardSnapshot.Note.DriveState;
import com.agentu.app.data.model.LectureMaterial;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;


public final class MockDashboardRepository implements DashboardRepository {
    private final Clock clock;
    private final List<Job> jobs;
    private final List<Assignment> assignments;
    private final List<Note> notes = new ArrayList<>();
    private Instant refreshedAt;

    public MockDashboardRepository(Clock clock) {
        this.clock = clock;
        Instant today = clock.instant();
        jobs = Arrays.asList(
                new Job("android", "Android Developer Intern", "TechNova", "Lahore · Hybrid", "Internship",
                        today.minus(2, ChronoUnit.HOURS),
                        "Join a mobile team for a 12-week internship building native screens, integrating REST APIs and testing releases.",
                        "Java and Android Studio\nXML layouts and RecyclerView\nGit and REST fundamentals",
                        "From: Campus Careers\nSubject: Android Developer Intern at TechNova\nSend a portfolio and a short project description to the university careers office.",
                        null),
                new Job("backend", "Backend Engineering Intern", "Northstar Labs", "Islamabad", "Internship",
                        today.minus(1, ChronoUnit.DAYS),
                        "Help maintain a student scheduling service and write tests for its API endpoints.",
                        "Java or Python\nSQL and REST\nUnit testing basics",
                        "From: Campus Careers\nSubject: Northstar Labs backend internship\nShortlisted students will complete a small coding exercise.",
                        null),
                new Job("qa", "Software Testing Intern", "Google", "Location varies", "Example internship",
                        today.minus(2, ChronoUnit.DAYS),
                        "Example listing for practice. Explore current opportunities on the employer careers site and see how mobile release teams test changes.",
                        "Test case design\nClear issue reporting\nBasic SQL",
                        "From: Campus Careers\nSubject: Practice exercise for a software testing internship\nPrepare a sample bug report and review current student opportunities.",
                        "https://www.google.com/about/careers/applications/"));
        assignments = Arrays.asList(
                new Assignment("mad-proposal", "MAD semester project proposal", DemoCatalog.MOBILE, today.plus(1, ChronoUnit.DAYS), false),
                new Assignment("uml", "UML behavioral diagrams", DemoCatalog.CONSTRUCTION, today.minus(1, ChronoUnit.DAYS), false),
                new Assignment("schema", "Normalize the enrollment schema", DemoCatalog.DATABASE, today.plus(4, ChronoUnit.DAYS), false),
                new Assignment("subnet", "Subnetting worksheet", DemoCatalog.NETWORKS, today.minus(2, ChronoUnit.DAYS), true));
        addNote("lifecycle-sample", DemoCatalog.MATERIALS.get(0), today.minus(3, ChronoUnit.HOURS), DriveState.DEMO_SAVED);
        addNote("database-sample", DemoCatalog.MATERIALS.get(2), today.minus(2, ChronoUnit.DAYS), DriveState.FAILED);
        addNote("greedy-sample", DemoCatalog.MATERIALS.get(4), today.minus(4, ChronoUnit.DAYS), DriveState.LOCAL);
    }

    @Override
    public DashboardSnapshot load() {
        return new DashboardSnapshot(jobs, assignments, notes, refreshedAt);
    }

    @Override
    public DashboardSnapshot refresh() {
        refreshedAt = clock.instant();
        return load();
    }

    @Override
    public List<String> courses() {
        return DemoCatalog.COURSES;
    }

    @Override
    public List<LectureMaterial> materials() {
        return DemoCatalog.MATERIALS;
    }

    @Override
    public String generateNote(String materialId) {
        Note note = DemoCatalog.createNote(materialId, clock.instant());
        if (note == null) {
            return null;
        }
        notes.add(note);
        return note.id;
    }

    @Override
    public boolean retryDriveSave(String noteId) {
        for (int i = 0; i < notes.size(); i++) {
            Note note = notes.get(i);
            if (note.id.equals(noteId) && note.driveState == DriveState.FAILED) {
                notes.set(i, new Note(note.id, note.title, note.course, note.sourceFile, note.createdAt,
                        note.content, DriveState.DEMO_SAVED, null));
                return true;
            }
        }
        return false;
    }

    private void addNote(String id, LectureMaterial material, Instant createdAt, DriveState driveState) {
        notes.add(new Note(id, material.topic, material.course, material.file, createdAt, material.content,
                driveState, null));
    }
}
