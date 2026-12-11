package com.agentu.app.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.agentu.app.R;
import com.agentu.app.data.model.DashboardSnapshot.Assignment;
import com.agentu.app.data.model.DeadlineStatus;
import com.agentu.app.adapter.AssignmentAdapter.AssignmentRow;
import com.agentu.app.databinding.RowAgentResultBinding;
import com.agentu.app.utils.AgentUi;

public final class AssignmentAdapter extends ListAdapter<AssignmentRow, AssignmentAdapter.Holder> {
    private static final DiffUtil.ItemCallback<AssignmentRow> DIFF = new DiffUtil.ItemCallback<AssignmentRow>() {
        @Override
        public boolean areItemsTheSame(@NonNull AssignmentRow oldItem, @NonNull AssignmentRow newItem) {
            return oldItem.assignment.id.equals(newItem.assignment.id);
        }

        @Override
        public boolean areContentsTheSame(@NonNull AssignmentRow oldItem, @NonNull AssignmentRow newItem) {
            return oldItem.status.equals(newItem.status)
                    && oldItem.assignment.title.equals(newItem.assignment.title)
                    && oldItem.assignment.course.equals(newItem.assignment.course)
                    && java.util.Objects.equals(oldItem.assignment.dueAt, newItem.assignment.dueAt);
        }
    };

    private final java.util.function.Consumer<String> openDetails;

    public AssignmentAdapter(java.util.function.Consumer<String> openDetails) {
        super(DIFF);
        this.openDetails = openDetails;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(RowAgentResultBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        AssignmentRow item = getItem(position);
        holder.bind(item);
        holder.itemView.setOnClickListener(view -> openDetails.accept(item.assignment.id));
    }

    public static final class AssignmentRow {
        public final Assignment assignment;
        public final DeadlineStatus status;

        public AssignmentRow(Assignment assignment, DeadlineStatus status) {
            this.assignment = assignment;
            this.status = status;
        }
    }

    private static int statusColor(DeadlineStatus status) {
        switch (status) {
            case OVERDUE: return R.color.deadline_red_text;
            case DUE_SOON: return R.color.amber_ink;
            case SUBMITTED: return R.color.green_ink;
            default: return R.color.primary_deep;
        }
    }

    public static final class Holder extends RecyclerView.ViewHolder {
        private final RowAgentResultBinding row;

        Holder(RowAgentResultBinding row) {
            super(row.getRoot());
            this.row = row;
        }

        void bind(AssignmentRow item) {
            Context context = row.getRoot().getContext();
            row.eyebrow.setText(AgentUi.statusLabel(item.status));
            row.eyebrow.setTextColor(androidx.core.content.ContextCompat.getColor(context, statusColor(item.status)));
            row.itemTitle.setText(item.assignment.title);
            row.itemSubtitle.setText(item.assignment.course);
            row.itemDetail.setText(item.assignment.dueAt == null ? context.getString(R.string.no_deadline)
                    : context.getString(R.string.assignment_due, AgentUi.dateTime(item.assignment.dueAt)));
        }
    }
}
