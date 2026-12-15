package com.agentu.app.data.repository;

import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.data.model.LectureMaterial;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public interface DashboardRepository {
    DashboardSnapshot load();
    DashboardSnapshot refresh();

    default DashboardSnapshot reloadSnapshot() {
        return load();
    }

    default DashboardSnapshot refreshJobs() {
        return refresh();
    }

    List<String> courses();

    default List<String> activeCourses() {
        return courses();
    }

    default Map<String, String> courseFolders() {
        Map<String, String> folders = new LinkedHashMap<>();
        courses().forEach(name -> folders.put(name, name));
        return folders;
    }
    default Map<String, String> enrolledCourseFolders() {
        return courseFolders();
    }

    List<LectureMaterial> materials();
    String generateNote(String materialId);
    boolean retryDriveSave(String noteId);
}
