package com.agentu.app.ui.notes;

import android.content.Context;
import android.graphics.Typeface;
import android.text.method.LinkMovementMethod;
import android.view.Gravity;
import android.view.ViewGroup.LayoutParams;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.agentu.app.R;

import org.commonmark.ext.gfm.tables.TableBlock;
import org.commonmark.node.Document;
import org.commonmark.node.Node;

import java.util.regex.Pattern;

import io.noties.markwon.Markwon;
import io.noties.markwon.ext.tables.Table;

final class NoteMarkdown {
    private static final Pattern DELIMITER = Pattern.compile(
            "^\\|?\\s*:?-+:?\\s*(?:\\|\\s*:?-+:?\\s*)*\\|?$");
    private static final Pattern FENCE = Pattern.compile("^ {0,3}(`{3,}|~{3,})(.*)$");

    private NoteMarkdown() {}

    static void render(LinearLayout section, Markwon markdown, String text) {
        render(section, markdown, markdown.parse(restoreTableBoundaries(text)));
    }

    static void render(LinearLayout section, Markwon markdown, Node document) {
        section.removeAllViews();
        Document prose = new Document();
        Markwon cellRenderer = null;
        for (Node block = document.getFirstChild(); block != null; ) {
            Node next = block.getNext();
            if (block instanceof TableBlock) {
                addProse(section, markdown, prose);
                prose = new Document();
                if (cellRenderer == null) {
                    // TablePlugin moves cell text into its row spans. Standalone cells need inline rendering.
                    cellRenderer = Markwon.create(section.getContext());
                }
                addTable(section, Table.parse(cellRenderer, (TableBlock) block));
            } else {
                prose.appendChild(block);
            }
            block = next;
        }
        addProse(section, markdown, prose);
    }

    static boolean hasTable(Node document) {
        for (Node block = document.getFirstChild(); block != null; block = block.getNext()) {
            if (block instanceof TableBlock) {
                return true;
            }
        }
        return false;
    }

    // Older snapshots collapse blank lines between paragraphs and Markdown tables.
    static String restoreTableBoundaries(String text) {
        String[] lines = text.split("\\R", -1);
        StringBuilder result = new StringBuilder(text.length());
        String fence = "";
        boolean inPipeTable = false;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            var marker = FENCE.matcher(line);
            if (marker.matches()) {
                String run = marker.group(1);
                if (fence.isEmpty()) {
                    fence = run;
                } else if (run.startsWith(fence) && marker.group(2).isBlank()) {
                    fence = "";
                }
            }
            boolean startsTable = fence.isEmpty() && i + 1 < lines.length && line.trim().contains("|")
                    && lines[i + 1].contains("|") && DELIMITER.matcher(lines[i + 1].trim()).matches();
            if (i > 0) {
                result.append('\n');
                if ((startsTable && !lines[i - 1].isBlank())
                        || (inPipeTable && !line.isBlank() && !line.contains("|"))) {
                    result.append('\n');
                }
            }
            if (startsTable) {
                String header = line.trim();
                inPipeTable = header.startsWith("|") && header.endsWith("|");
            } else if (!line.contains("|") || !fence.isEmpty()) {
                inPipeTable = false;
            }
            result.append(line);
        }
        return result.toString();
    }

    private static void addProse(LinearLayout section, Markwon markdown, Document prose) {
        if (prose.getFirstChild() != null) {
            TextView text = body(section.getContext());
            markdown.setParsedMarkdown(text, markdown.render(prose));
            section.addView(text);
        }
    }

    private static void addTable(LinearLayout section, Table table) {
        Context context = section.getContext();
        int padding = context.getResources().getDimensionPixelSize(R.dimen.viewer_table_cell_padding);
        int border = context.getResources().getDimensionPixelSize(R.dimen.viewer_table_border_width);
        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.setFillViewport(true);
        TableLayout grid = new TableLayout(context);
        grid.setStretchAllColumns(true);
        grid.setBackgroundColor(ContextCompat.getColor(context, R.color.home_border));
        grid.setPadding(border, border, 0, 0);
        scroll.addView(grid, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        section.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        int rowIndex = 0;
        for (Table.Row row : table.rows()) {
            TableRow cells = new TableRow(context);
            int background = row.header() ? R.color.home_sage
                    : rowIndex % 2 == 0 ? R.color.home_pale : R.color.white;
            rowIndex++;
            for (Table.Column column : row.columns()) {
                TextView cell = body(context);
                cell.setMinEms(5);
                cell.setMaxEms(15);
                cell.setPadding(padding, padding, padding, padding);
                cell.setBackgroundColor(ContextCompat.getColor(context, background));
                cell.setGravity(Gravity.TOP | (column.alignment() == Table.Alignment.CENTER
                        ? Gravity.CENTER_HORIZONTAL : column.alignment() == Table.Alignment.RIGHT
                        ? Gravity.END : Gravity.START));
                if (row.header()) {
                    cell.setTypeface(cell.getTypeface(), Typeface.BOLD);
                    ViewCompat.setAccessibilityHeading(cell, true);
                }
                cell.setText(column.content());
                TableRow.LayoutParams params = new TableRow.LayoutParams(
                        LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT);
                params.setMargins(0, 0, border, border);
                cells.addView(cell, params);
            }
            grid.addView(cells);
        }
    }

    private static TextView body(Context context) {
        TextView view = new TextView(context);
        view.setTextAppearance(R.style.AgentU_Viewer_Body);
        view.setMovementMethod(LinkMovementMethod.getInstance());
        return view;
    }
}
