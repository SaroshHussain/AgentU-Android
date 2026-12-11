package com.agentu.app.ui.jobs;

import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BulletSpan;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.agentu.app.R;
import com.agentu.app.data.model.DashboardSnapshot.Job;
import com.agentu.app.databinding.FragmentOpportunityDetailsBinding;
import com.agentu.app.ui.main.AgentDetails;
import com.agentu.app.utils.AgentUi;
import com.agentu.app.viewmodel.DashboardViewModel;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.agentu.app.utils.HoverAlertDialogBuilder;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class JobDetailsFragment extends Fragment {
    private static final Pattern REQUIREMENTS = Pattern.compile(
            "(?im)^\\h*(?:extracted requirements|requirements|qualifications)\\h*(?::\\h*|$)");
    private static final Pattern NEXT_SECTION = Pattern.compile(
            "(?im)^\\h*(?:skills|relevant skills|benefits|responsibilities|overview|application|how to apply)\\h*(?::|$)");
    private static final Pattern PERIOD = Pattern.compile("(?i)\\b(?:spring|summer|fall|autumn|winter)\\s+20\\d{2}\\b");
    private static final Pattern DURATION = Pattern.compile(
            "(?im)(?:^\\h*duration\\h*:\\h*(\\d{1,3}[ -](?:weeks?|months?|years?))\\b"
                    + "|\\b(\\d{1,3}[ -](?:weeks?|months?|years?))\\s+(?:internship|placement|contract|program(?:me)?)\\b)");
    private static final Pattern PAYMENT = Pattern.compile(
            "(?im)^\\h*(?:(?:payment|compensation)\\h*:\\h*)?(paid|unpaid)(?:\\h+(?:internship|placement|position|role))?\\h*$");
    private static final Pattern SUBJECT = Pattern.compile("(?im)^subject:\\h*(.+)$");
    private static final Pattern FROM = Pattern.compile("(?im)^from:\\h*(.+)$");
    private static final Pattern EMAIL_ADDRESS = Pattern.compile("(?i)[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}");
    private static final Pattern LIST_PREFIX = Pattern.compile("^(?:[•*–-]\\s+|\\d+[.)]\\s+)");

    public JobDetailsFragment() {
        super(R.layout.fragment_opportunity_details);
    }

    public static JobDetailsFragment create(String id) {
        return AgentDetails.arguments(new JobDetailsFragment(), id);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedState) {
        FragmentOpportunityDetailsBinding binding = FragmentOpportunityDetailsBinding.bind(view);
        DashboardViewModel model = new ViewModelProvider(requireActivity()).get(DashboardViewModel.class);
        ViewCompat.setAccessibilityHeading(binding.detailHeading, true);
        ViewCompat.setAccessibilityHeading(binding.opportunityTitle, true);
        ViewCompat.setAccessibilityHeading(binding.opportunityOverviewHeading, true);
        ViewCompat.setAccessibilityHeading(binding.opportunityRequirementsHeading, true);
        ViewCompat.setAccessibilityHeading(binding.opportunitySkillsHeading, true);
        binding.detailBack.setOnClickListener(button -> requireActivity().getOnBackPressedDispatcher().onBackPressed());

        String jobId = AgentDetails.id(this);
        model.dashboard().observe(getViewLifecycleOwner(), snapshot -> {
            Job job = snapshot.jobs.stream().filter(item -> item.id.equals(jobId)).findFirst().orElse(null);
            render(binding, job, model.isRemote());
        });
    }

    private void render(FragmentOpportunityDetailsBinding binding, @Nullable Job job, boolean remote) {
        boolean available = job != null;
        binding.opportunityMissing.setVisibility(available ? View.GONE : View.VISIBLE);
        binding.opportunityBody.setVisibility(available ? View.VISIBLE : View.GONE);
        binding.applyNow.setEnabled(available);
        binding.viewOriginalEmail.setEnabled(job != null && !value(job.email).isEmpty());
        if (!available) {
            return;
        }

        String summary = value(job.summary);
        String mail = value(job.email);
        binding.companyIcon.setImageResource(companyIcon(job.title));
        binding.companyName.setText(job.company);
        String period = match(PERIOD, job.type + "\n" + summary, 0);
        String location = value(job.location);
        String metadata = period.isEmpty() || location.toLowerCase(Locale.ROOT).contains(period.toLowerCase(Locale.ROOT))
                ? location : join(location, period);
        binding.companyMetadata.setText(metadata);
        binding.companyMetadata.setVisibility(metadata.isEmpty() ? View.GONE : View.VISIBLE);
        binding.opportunityTitle.setText(job.title);
        bindEmploymentBadges(binding.employmentBadges, job.type, summary, mail);

        Matcher heading = REQUIREMENTS.matcher(summary);
        boolean hasRequirementsInSummary = heading.find();
        String overview = hasRequirementsInSummary ? summary.substring(0, heading.start()).trim() : summary;
        binding.opportunityOverview.setText(overview.isEmpty() ? getString(R.string.opportunity_overview_missing) : overview);
        String requirements = hasRequirementsInSummary ? sectionAfter(heading, summary) : "";
        if (requirements.isEmpty()) {
            Matcher emailHeading = REQUIREMENTS.matcher(mail);
            if (emailHeading.find()) {
                requirements = sectionAfter(emailHeading, mail);
            }
        }
        binding.opportunityRequirements.setText(requirements.isEmpty()
                ? getString(R.string.opportunity_requirements_missing) : bullets(requirements));
        bindSkillBadges(binding, job.skills);
        bindEmail(binding, job, mail, remote);
        binding.applyNow.setOnClickListener(button -> AgentUi.openHttps(requireContext(), job.applyUrl,
                remote ? R.string.opportunity_apply_missing : R.string.no_application_link));
    }

    private void bindEmploymentBadges(ChipGroup group, String type, String summary, String mail) {
        String details = value(type) + "\n" + summary + "\n" + mail;
        Matcher durationMatcher = DURATION.matcher(details);
        String duration = "";
        if (durationMatcher.find()) {
            String label = durationMatcher.group(1) != null ? durationMatcher.group(1) : durationMatcher.group(2);
            String[] parts = label.toLowerCase(Locale.ROOT).split("[ -]", 2);
            int count = Integer.parseInt(parts[0]);
            int units = parts[1].startsWith("week") ? R.plurals.opportunity_weeks
                    : parts[1].startsWith("month") ? R.plurals.opportunity_months : R.plurals.opportunity_years;
            duration = getResources().getQuantityString(units, count, count);
        }
        String payment = match(PAYMENT, details, 1);
        String paymentLabel = payment.isEmpty() ? "" : getString("paid".equalsIgnoreCase(payment)
                ? R.string.opportunity_paid : R.string.opportunity_unpaid);
        group.removeAllViews();
        addBadge(group, value(type));
        addBadge(group, join(duration, paymentLabel));
        group.setVisibility(group.getChildCount() == 0 ? View.GONE : View.VISIBLE);
    }

    private void bindSkillBadges(FragmentOpportunityDetailsBinding binding, @Nullable String text) {
        Set<String> skills = new LinkedHashSet<>();
        for (String raw : value(text).split("\\R+|[;,•]")) {
            String skill = cleanItem(raw);
            if (!skill.isEmpty()) {
                skills.add(skill);
            }
        }
        binding.skillBadges.removeAllViews();
        for (String skill : skills) {
            addBadge(binding.skillBadges, skill);
        }
        binding.skillBadges.setVisibility(skills.isEmpty() ? View.GONE : View.VISIBLE);
        binding.skillsMissing.setVisibility(skills.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void addBadge(ChipGroup group, String label) {
        if (!label.isEmpty()) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.view_opportunity_badge, group, false);
            chip.setText(label);
            group.addView(chip);
        }
    }

    private void bindEmail(FragmentOpportunityDetailsBinding binding, Job job, String mail, boolean remote) {
        int title = remote ? R.string.original_email_live : R.string.original_email;
        boolean hasEmail = !mail.isEmpty();
        String subject = match(SUBJECT, mail, 1);
        String from = match(FROM, mail, 1);
        String address = match(EMAIL_ADDRESS, from, 0);
        String received = job.receivedAt == null ? "" : getString(R.string.demo_email_date, AgentUi.dateTime(job.receivedAt));
        String metadata = join(received, address.isEmpty() ? from : address);
        binding.emailSubject.setText(!hasEmail ? getString(R.string.opportunity_email_missing)
                : subject.isEmpty() ? getString(title) : subject);
        binding.emailMetadata.setText(metadata);
        binding.emailMetadata.setVisibility(metadata.isEmpty() ? View.GONE : View.VISIBLE);
        View.OnClickListener showEmail = hasEmail ? button -> new HoverAlertDialogBuilder(requireContext())
                .setTitle(title).setMessage(mail).setPositiveButton(R.string.ok, null).show() : null;
        binding.originalEmailCard.setOnClickListener(showEmail);
        binding.originalEmailCard.setClickable(hasEmail);
        binding.originalEmailCard.setFocusable(hasEmail);
        binding.viewOriginalEmail.setOnClickListener(showEmail);
        binding.viewOriginalEmail.setAlpha(hasEmail ? 1f : .55f);
    }

    private CharSequence bullets(String text) {
        SpannableStringBuilder bullets = new SpannableStringBuilder();
        int gap = getResources().getDimensionPixelSize(R.dimen.home_gap);
        for (String raw : text.split("\\R+|(?=•)")) {
            String item = cleanItem(raw);
            if (item.isEmpty()) {
                continue;
            }
            int start = bullets.length();
            bullets.append(item).append('\n');
            bullets.setSpan(new BulletSpan(gap), start, bullets.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (bullets.length() == 0) {
            return getString(R.string.opportunity_requirements_missing);
        }
        bullets.delete(bullets.length() - 1, bullets.length());
        return bullets;
    }

    private static String sectionAfter(Matcher heading, String text) {
        String body = text.substring(heading.end()).trim();
        Matcher next = NEXT_SECTION.matcher(body);
        return next.find() ? body.substring(0, next.start()).trim() : body;
    }

    private static String cleanItem(String text) {
        return LIST_PREFIX.matcher(text.trim()).replaceFirst("").trim();
    }

    private static String match(Pattern pattern, String text, int group) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? value(matcher.group(group)) : "";
    }

    private static String join(String... fields) {
        return Stream.of(fields).map(JobDetailsFragment::value).filter(item -> !item.isEmpty())
                .collect(Collectors.joining(" · "));
    }

    private static String value(@Nullable String text) {
        return text == null ? "" : text.trim();
    }

    private static int companyIcon(String title) {
        String role = value(title).toLowerCase(Locale.ROOT);
        if (role.contains("research")) {
            return R.drawable.ic_job_research;
        }
        if (role.contains("design")) {
            return R.drawable.ic_job_design;
        }
        if (role.contains("developer") || role.contains("engineer") || role.contains("software")) {
            return R.drawable.ic_job_code;
        }
        return R.drawable.ic_jobs;
    }
}
