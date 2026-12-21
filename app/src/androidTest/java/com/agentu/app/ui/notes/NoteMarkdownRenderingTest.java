package com.agentu.app.ui.notes;

import static androidx.test.platform.app.InstrumentationRegistry.getInstrumentation;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.text.Spanned;
import android.text.style.URLSpan;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import io.noties.markwon.Markwon;
import io.noties.markwon.ext.tables.TablePlugin;

@RunWith(AndroidJUnit4.class)
public class NoteMarkdownRenderingTest {
    @Test
    public void tableDisplaysItsHeadersAndRichCellText() {
        getInstrumentation().runOnMainSync(() -> {
            Context context = getInstrumentation().getTargetContext();
            LinearLayout section = new LinearLayout(context);
            Markwon markdown = Markwon.builder(context).usePlugin(TablePlugin.create(context)).build();

            NoteMarkdown.render(section, markdown, "Compare OS types:\n"
                    + "| Type | Description |\n"
                    + "| --- | --- |\n"
                    + "| **Batch** | [Processes queued jobs](https://example.test/batch) |");

            assertEquals("Compare OS types:", ((TextView) section.getChildAt(0)).getText().toString());
            HorizontalScrollView scroll = (HorizontalScrollView) section.getChildAt(1);
            TableLayout table = (TableLayout) scroll.getChildAt(0);
            TableRow header = (TableRow) table.getChildAt(0);
            TableRow row = (TableRow) table.getChildAt(1);
            assertEquals("Type", ((TextView) header.getChildAt(0)).getText().toString());
            assertEquals("Batch", ((TextView) row.getChildAt(0)).getText().toString());
            Spanned description = (Spanned) ((TextView) row.getChildAt(1)).getText();
            assertEquals("Processes queued jobs", description.toString());
            assertTrue(description.getSpans(0, description.length(), URLSpan.class).length > 0);
        });
    }
}
