package com.agentu.app.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.agentu.app.R;
import com.agentu.app.data.model.DashboardSnapshot.Job;
import com.agentu.app.databinding.RowAgentResultBinding;

import java.util.function.Consumer;

public final class JobAdapter extends ListAdapter<Job, JobAdapter.Holder> {
    private static final DiffUtil.ItemCallback<Job> DIFF = new DiffUtil.ItemCallback<Job>() {
        @Override
        public boolean areItemsTheSame(@NonNull Job oldItem, @NonNull Job newItem) {
            return oldItem.id.equals(newItem.id);
        }

        @Override
        public boolean areContentsTheSame(@NonNull Job oldItem, @NonNull Job newItem) {
            return oldItem.title.equals(newItem.title) && oldItem.company.equals(newItem.company)
                    && oldItem.location.equals(newItem.location) && oldItem.type.equals(newItem.type)
                    && oldItem.summary.equals(newItem.summary) && oldItem.skills.equals(newItem.skills);
        }
    };
    private final Consumer<String> onClick;

    public JobAdapter(Consumer<String> onClick) {
        super(DIFF);
        this.onClick = onClick;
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

        void bind(Job item) {
            Context context = row.getRoot().getContext();
            row.eyebrow.setText(item.type);
            row.itemTitle.setText(item.title);
            row.itemSubtitle.setText(context.getString(R.string.preview_detail, item.company, item.location));
            row.itemDetail.setText(context.getString(R.string.job_card_detail, item.summary, item.skills));
            row.getRoot().setOnClickListener(view -> onClick.accept(item.id));
        }
    }
}
