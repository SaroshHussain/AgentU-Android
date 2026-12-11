package com.agentu.app.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.agentu.app.R;
import com.agentu.app.data.model.DashboardSnapshot.Job;
import com.agentu.app.databinding.RowJobMatchBinding;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.function.Consumer;

public final class JobAdapter extends ListAdapter<Job, JobAdapter.Holder> {
    private static final DiffUtil.ItemCallback<Job> DIFF = new DiffUtil.ItemCallback<Job>() {
        @Override
        public boolean areItemsTheSame(@NonNull Job oldItem, @NonNull Job newItem) {
            return oldItem.id.equals(newItem.id);
        }

        @Override
        public boolean areContentsTheSame(@NonNull Job oldItem, @NonNull Job newItem) {
            return Objects.equals(oldItem.title, newItem.title) && Objects.equals(oldItem.company, newItem.company)
                    && Objects.equals(oldItem.location, newItem.location) && Objects.equals(oldItem.type, newItem.type)
                    && Objects.equals(oldItem.email, newItem.email) && Objects.equals(oldItem.receivedAt, newItem.receivedAt);
        }
    };
    private final Consumer<String> onClick;

    private final boolean remote;

    public JobAdapter(Consumer<String> onClick, boolean remote) {
        super(DIFF);
        this.onClick = onClick;
        this.remote = remote;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(RowJobMatchBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.bind(getItem(position));
    }

    public final class Holder extends RecyclerView.ViewHolder {
        private final RowJobMatchBinding row;

        Holder(RowJobMatchBinding row) {
            super(row.getRoot());
            this.row = row;
        }

        void bind(Job item) {
            Context context = row.getRoot().getContext();
            row.roleIcon.setImageResource(roleIcon(item.title));
            row.itemTitle.setText(item.title);
            row.company.setText(join(item.company, item.location, item.type));
            boolean hasEmail = item.email != null && !item.email.isEmpty();
            String date = receivedDate(context, item);
            String source = hasEmail ? context.getString(remote ? R.string.jobs_gmail : R.string.jobs_demo_email) : "";
            String metadata = hasEmail ? join(source, date)
                    : date.isEmpty() ? "" : context.getString(R.string.jobs_received, date);
            row.metadata.setText(metadata);
            row.metadata.setVisibility(metadata.isEmpty() ? View.GONE : View.VISIBLE);
            row.metadata.setCompoundDrawablesRelativeWithIntrinsicBounds(hasEmail ? R.drawable.ic_job_source : 0, 0, 0, 0);
            row.getRoot().setOnClickListener(view -> onClick.accept(item.id));
        }
    }

    private static String join(String... fields) {
        return Stream.of(fields).filter(value -> value != null && !value.trim().isEmpty())
                .collect(Collectors.joining(" · "));
    }

    private static String receivedDate(Context context, Job job) {
        if (job.receivedAt == null) {
            return "";
        }
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zone);
        LocalDate received = job.receivedAt.atZone(zone).toLocalDate();
        if (received.equals(today)) {
            return context.getString(R.string.jobs_today);
        }
        if (received.equals(today.minusDays(1))) {
            return context.getString(R.string.jobs_yesterday);
        }
        return received.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()));
    }

    private static int roleIcon(String title) {
        String role = title == null ? "" : title.toLowerCase(Locale.ROOT);
        if (role.contains("research") || role.contains("scientist")) {
            return R.drawable.ic_job_research;
        }
        if (role.contains("design") || role.contains("ux") || role.contains("ui/")) {
            return R.drawable.ic_job_design;
        }
        if (role.contains("front-end") || role.contains("frontend") || role.contains("front end")) {
            return R.drawable.ic_job_terminal;
        }
        if (role.contains("engineer") || role.contains("developer") || role.contains("programmer")
                || role.contains("software") || role.contains("android")) {
            return R.drawable.ic_job_code;
        }
        return R.drawable.ic_jobs;
    }
}
