package com.agentu.app.data.model;

public final class NoteContent {
    public final String overview;
    public final String concepts;
    public final String definitions;
    public final String example;
    public final String summary;

    public NoteContent(String overview, String concepts, String definitions, String example, String summary) {
        this.overview = overview;
        this.concepts = concepts;
        this.definitions = definitions;
        this.example = example;
        this.summary = summary;
    }
}
