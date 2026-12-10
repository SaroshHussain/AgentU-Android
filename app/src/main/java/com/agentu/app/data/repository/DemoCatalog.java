package com.agentu.app.data.repository;

import com.agentu.app.data.model.DashboardSnapshot.Note;
import com.agentu.app.data.model.LectureMaterial;
import com.agentu.app.data.model.NoteContent;

import java.time.Instant;
import java.util.UUID;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

final class DemoCatalog {
    static final String MOBILE = "Mobile Application Development";
    static final String CONSTRUCTION = "Software Construction and Development";
    static final String DATABASE = "Database Systems";
    static final String NETWORKS = "Computer Networks";
    static final String ALGORITHMS = "Design and Analysis of Algorithms";

    static final List<String> COURSES = Collections.unmodifiableList(
            Arrays.asList(MOBILE, CONSTRUCTION, DATABASE, NETWORKS, ALGORITHMS));
    static final List<LectureMaterial> MATERIALS = Collections.unmodifiableList(Arrays.asList(
            new LectureMaterial("lifecycle", MOBILE, "Lecture_04_Activity_Lifecycle.pdf", "PDF",
                    "Android Activity Lifecycle", new NoteContent(
                    "Android calls lifecycle methods as an Activity becomes visible, interactive or stops.",
                    "Inflate views in onCreate. Start observers when the screen becomes visible. Release view references when they are destroyed.",
                    "Configuration change: a change such as rotation that can recreate an Activity.",
                    "Rotate a job screen with a search query. A ViewModel keeps state and the new view binds to it.",
                    "Observe using the correct lifecycle owner and keep durable state outside view objects.")),
            new LectureMaterial("uml", CONSTRUCTION, "Lecture_06_Sequence_Diagrams.pptx", "PPTX",
                    "UML Sequence Diagrams", new NoteContent(
                    "Sequence diagrams show the order of messages between participants in a use case.",
                    "Read lifelines top to bottom. Use alt fragments for alternatives and loop fragments for repetition.",
                    "Lifeline: the vertical timeline of a participant. Guard: a condition that controls a fragment.",
                    "In a login diagram, place success and invalid credentials in separate alt branches after validation.",
                    "Model observable interactions and explicitly document failure paths.")),
            new LectureMaterial("normalization", DATABASE, "Lecture_05_Normalization.pptx", "PPTX",
                    "Database Normalization", new NoteContent(
                    "Normalization reduces redundancy by organizing attributes around their dependencies.",
                    "1NF removes repeating groups. 2NF removes partial dependencies. 3NF addresses transitive dependencies.",
                    "Functional dependency: given one attribute set, another attribute set is determined.",
                    "Move course titles out of Enrollment into Course so a rename updates a single row.",
                    "Choose lossless decompositions and check which dependencies remain enforceable.")),
            new LectureMaterial("subnetting", NETWORKS, "Lecture_03_Subnetting.pdf", "PDF",
                    "IPv4 Subnetting", new NoteContent(
                    "Subnetting divides an address block into smaller networks using a prefix.",
                    "For /26, 26 bits identify the network and six bits identify hosts.",
                    "CIDR prefix: the number of leading network bits. Broadcast address: the last address in an IPv4 subnet.",
                    "Split 192.168.1.0/24 into four /26 blocks starting at .0, .64, .128 and .192.",
                    "Calculate prefix length and check block boundaries before assigning addresses.")),
            new LectureMaterial("greedy", ALGORITHMS, "Lecture_07_Greedy.pdf", "PDF", "Greedy Algorithms",
                    new NoteContent("Greedy algorithms choose a locally best option at each step.",
                    "A greedy choice must be safe. Exchange arguments show a choice can appear in an optimum.",
                    "Optimal substructure: an optimal solution contains optimal solutions to subproblems.",
                    "For interval scheduling, pick the activity with the earliest finish time, then repeat.",
                    "Prove the choice rule before assuming a greedy solution is optimal.")),
            new LectureMaterial("archive", MOBILE, "Android_Lab_Assets.zip", "ZIP", "Lab assets", null),
            new LectureMaterial("locked", NETWORKS, "Lecture_04_Routing_Locked.pdf", "PDF", "Routing", null)));

    static Note createNote(String materialId, Instant createdAt) {
        for (LectureMaterial material : MATERIALS) {
            if (material.id.equals(materialId) && material.isSupported() && material.content != null) {
                return new Note(UUID.randomUUID().toString(), material.topic, material.course, material.file,
                        createdAt, material.content, Note.DriveState.LOCAL, null);
            }
        }
        return null;
    }

    private DemoCatalog() {
    }
}
