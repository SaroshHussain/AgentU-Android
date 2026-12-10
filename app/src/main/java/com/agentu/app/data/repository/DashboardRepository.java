package com.agentu.app.data.repository;

import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.data.model.LectureMaterial;

import java.util.List;

public interface DashboardRepository {
    DashboardSnapshot load();
    DashboardSnapshot refresh();

    default DashboardSnapshot refreshJobs() {
        return refresh();
    }

    List<String> courses();
    List<LectureMaterial> materials();
    String generateNote(String materialId);
    boolean retryDriveSave(String noteId);
}
