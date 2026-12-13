package com.agentu.app.ui.notes;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.parser.Parser;
import org.junit.Test;

import java.util.Collections;

public class NoteMarkdownTest {
    private final Parser parser = Parser.builder()
            .extensions(Collections.singletonList(TablesExtension.create()))
            .build();

    @Test
    public void restoresTableAfterProseInAnOlderSnapshot() {
        String note = "Compare these terms:\n| Term | Meaning |\n| --- | --- |\n| API | Interface |";
        assertTrue(NoteMarkdown.hasTable(parser.parse(NoteMarkdown.restoreTableBoundaries(note))));
    }

    @Test
    public void leavesFencedExamplesAsCode() {
        String note = "```text\nExample:\n| Term | Meaning |\n| --- | --- |\n```";
        assertFalse(NoteMarkdown.hasTable(parser.parse(NoteMarkdown.restoreTableBoundaries(note))));
    }
}
