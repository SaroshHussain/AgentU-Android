package com.agentu.app.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.agentu.app.R;
import com.agentu.app.data.model.DashboardSnapshot.Note;
import com.agentu.app.databinding.RowAgentResultBinding;
import com.agentu.app.utils.AgentUi;

import java.util.function.Consumer;

public final class NotesAdapter extends ListAdapter<Note, NotesAdapter.Holder> {
    private static final DiffUtil.ItemCallback<Note> DIFF = new DiffUtil.ItemCallback<Note>() {
        @Override
        public boolean areItemsTheSame(@NonNull Note oldItem, @NonNull Note newItem) {
            return oldItem.id.equals(newItem.id);
        }

        @Override
        public boolean areContentsTheSame(@NonNull Note oldItem, @NonNull Note newItem) {
            return oldItem.title.equals(newItem.title) && oldItem.course.equals(newItem.course)
                    && oldItem.sourceFile.equals(newItem.sourceFile) && oldItem.createdAt.equals(newItem.createdAt)
                    && oldItem.driveState.equals(newItem.driveState);
        }
    };
    private final Consumer<String> onClick;
    private final boolean remote;

    public NotesAdapter(Consumer<String> onClick, boolean remote) {
        super(DIFF);
        this.onClick = onClick;
        this.remote = remote;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(RowAgentResultBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.bind(getItem(position));
    }

    public final class Holder extends RecyclerView.ViewHolder {
        private final RowAgentResultBinding row;

        Holder(RowAgentResultBinding row) {
            super(row.getRoot());
            this.row = row;
        }

        void bind(Note item) {
            Context context = row.getRoot().getContext();
            row.eyebrow.setText(AgentUi.driveLabel(item.driveState, remote));
            row.itemTitle.setText(item.title);
            row.itemSubtitle.setText(context.getString(R.string.preview_detail, item.course, item.sourceFile));
            row.itemDetail.setText(context.getString(R.string.note_date, AgentUi.dateTime(item.createdAt)));
            row.getRoot().setOnClickListener(view -> onClick.accept(item.id));
        }
    }
}
