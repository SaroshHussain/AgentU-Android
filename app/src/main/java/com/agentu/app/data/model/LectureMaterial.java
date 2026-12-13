package com.agentu.app.data.model;

public final class LectureMaterial {
    public final String id;
    public final String course;
    public final String courseId;
    public final String lectureKey;
    public final String file;
    public final String type;
    public final String topic;
    public final NoteContent content;

    public LectureMaterial(String id, String course, String file, String type, String topic, NoteContent content) {
        this(id, course, course, topic, file, type, topic, content);
    }

    public LectureMaterial(String id, String courseId, String course, String lectureKey, String file, String type,
            String topic, NoteContent content) {
        this.courseId = courseId;
        this.lectureKey = lectureKey;
        this.id = id;
        this.course = course;
        this.file = file;
        this.type = type;
        this.topic = topic;
        this.content = content;
    }

    public boolean isSupported() {
        return "PDF".equals(type) || "PPTX".equals(type) || "DOCX".equals(type)
                || "XLSX".equals(type) || "Text".equals(type);
    }
}
