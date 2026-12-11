package com.agentu.app.ui.notes;

import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.agentu.app.MainActivity;
import com.agentu.app.R;
import com.agentu.app.data.model.LectureMaterial;
import com.agentu.app.databinding.FragmentGenerateNotesBinding;
import com.agentu.app.databinding.RowGeneratorMaterialBinding;
import com.agentu.app.utils.AgentUi;
import com.agentu.app.viewmodel.DashboardViewModel;
import com.agentu.app.viewmodel.DashboardViewModel.Generation;

import java.util.List;
import java.util.stream.Collectors;

public final class GenerateNotesFragment extends Fragment {
    private static final String COURSE = "course";
    private static final String MATERIAL = "material";
    private static final String OPEN_RESULT = "open_result";

    private String course = "";
    private String materialId = "";
    private boolean openResult;
    private DashboardViewModel model;

    public GenerateNotesFragment() {
        super(R.layout.fragment_generate_notes);
    }

    @Override
    public void onCreate(@Nullable Bundle savedState) {
        super.onCreate(savedState);
        if (savedState != null) {
            course = savedState.getString(COURSE, "");
            materialId = savedState.getString(MATERIAL, "");
            openResult = savedState.getBoolean(OPEN_RESULT);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString(COURSE, course);
        outState.putString(MATERIAL, materialId);
        outState.putBoolean(OPEN_RESULT, openResult);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedState) {
        FragmentGenerateNotesBinding binding = FragmentGenerateNotesBinding.bind(view);
        MainActivity activity = (MainActivity) requireActivity();
        model = new ViewModelProvider(activity).get(DashboardViewModel.class);
        if (savedState == null && course.isEmpty()) {
            model.clearGenerationResult();
        }
        ViewCompat.setAccessibilityHeading(binding.headline, true);
        binding.generationBack.setOnClickListener(button -> activity.getOnBackPressedDispatcher().onBackPressed());
        binding.materialSource.setText(model.isRemote() ? R.string.generator_from_classroom : R.string.generator_from_demo);

        bindCourses(binding);
        model.dashboard().observe(getViewLifecycleOwner(), snapshot -> bindCourses(binding));
        model.generation().observe(getViewLifecycleOwner(), generation -> {
            if (generation != null && !generation.running && generation.noteId == null) {
                openResult = false;
            }
            render(binding, generation);
            openGeneratedNote(generation);
        });
        binding.generate.setOnClickListener(button -> {
            Generation generation = model.generation().getValue();
            if (generation != null && generation.noteId != null) {
                activity.openDetail(NotesViewerFragment.create(generation.noteId));
                return;
            }
            LectureMaterial material = selectedMaterial();
            if (material == null || !material.isSupported() || isRunning(generation)) {
                return;
            }
            openResult = true;
            model.generate(material);
            binding.progressCard.post(() -> {
                if (binding.progressCard.isShown()) {
                    binding.progressCard.requestRectangleOnScreen(
                            new Rect(0, 0, binding.progressCard.getWidth(), binding.progressCard.getHeight()));
                }
            });
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (model != null) {
            openGeneratedNote(model.generation().getValue());
        }
    }

    private void openGeneratedNote(@Nullable Generation generation) {
        if (openResult && isResumed() && generation != null && generation.noteId != null
                && !getParentFragmentManager().isStateSaved()) {
            openResult = false;
            ((MainActivity) requireActivity()).openDetail(NotesViewerFragment.create(generation.noteId));
        }
    }

    private void bindCourses(FragmentGenerateNotesBinding binding) {
        List<String> courses = model.courses();
        AgentUi.dropdown(binding.course, courses);
        binding.course.setText(course, false);
        binding.course.setOnItemClickListener((parent, item, position, rowId) -> {
            course = courses.get(position);
            materialId = "";
            openResult = false;
            model.clearGenerationResult();
            render(binding, model.generation().getValue());
        });
        render(binding, model.generation().getValue());
    }

    private List<LectureMaterial> courseMaterials() {
        return model.materials().stream().filter(item -> item.course.equals(course)).collect(Collectors.toList());
    }

    @Nullable
    private LectureMaterial selectedMaterial() {
        if (!model.courses().contains(course)) {
            return null;
        }
        return courseMaterials().stream().filter(item -> item.id.equals(materialId)).findFirst().orElse(null);
    }

    private void render(FragmentGenerateNotesBinding binding, @Nullable Generation generation) {
        boolean validCourse = model.courses().contains(course);
        List<LectureMaterial> materials = courseMaterials();
        LectureMaterial selected = selectedMaterial();
        boolean running = isRunning(generation);
        boolean failed = generation != null && !running && generation.noteId == null;
        boolean complete = generation != null && generation.noteId != null;
        boolean supported = selected != null && selected.isSupported();

        binding.courseField.setEnabled(!running && !model.courses().isEmpty());
        binding.materialRows.removeAllViews();
        for (LectureMaterial item : materials) {
            addMaterial(binding, item, selected != null && item.id.equals(selected.id), running);
        }
        binding.materialEmpty.setVisibility(materials.isEmpty() ? View.VISIBLE : View.GONE);
        binding.materialEmpty.setText(validCourse ? R.string.generator_no_materials : R.string.generator_pick_course);
        tintStep(binding.courseStep, true);
        tintStep(binding.materialStep, validCourse || running || complete);
        tintStep(binding.generateStep, running || complete);

        binding.previewCard.setVisibility(selected == null ? View.GONE : View.VISIBLE);
        binding.previewStatus.setText(supported ? R.string.generator_ready : R.string.generator_unsupported);
        binding.previewStatus.setTextColor(color(supported ? R.color.home_forest : R.color.home_red_ink));
        binding.previewText.setText(supported ? R.string.generator_preview_explanation : R.string.unsupported_lecture);
        binding.progressCard.setVisibility(running ? View.VISIBLE : View.GONE);
        binding.progressMessage.setText(model.isRemote() ? R.string.generating_notes_live : R.string.generating_notes);
        binding.feedback.setVisibility(failed ? View.VISIBLE : View.GONE);
        binding.generate.setEnabled(!running && (complete || supported));
        binding.generate.setText(complete ? R.string.view_notes : failed ? R.string.retry_generation : R.string.generate_notes);
    }

    private void addMaterial(FragmentGenerateNotesBinding binding, LectureMaterial material, boolean selected, boolean running) {
        RowGeneratorMaterialBinding row = RowGeneratorMaterialBinding.inflate(
                getLayoutInflater(), binding.materialRows, false);
        boolean pdf = "PDF".equals(material.type);
        row.fileName.setText(material.file);
        row.fileType.setText(material.type);
        row.fileChoice.setChecked(selected);
        row.fileIcon.setImageResource(pdf ? R.drawable.ic_assignment_pdf : R.drawable.ic_notes);
        row.fileIcon.setBackgroundTintList(ColorStateList.valueOf(color(selected ? R.color.white : R.color.home_pale)));
        row.fileIcon.setImageTintList(ColorStateList.valueOf(color(pdf ? R.color.home_red_ink : R.color.home_forest)));
        row.getRoot().setSelected(selected);
        row.getRoot().setStrokeColor(color(selected ? R.color.home_forest : R.color.home_border));
        row.getRoot().setCardBackgroundColor(color(selected ? R.color.home_sage : R.color.white));
        row.getRoot().setEnabled(!running);
        row.getRoot().setOnClickListener(button -> {
            if (!isRunning(model.generation().getValue()) && model.courses().contains(course)) {
                materialId = material.id;
                openResult = false;
                model.clearGenerationResult();
                render(binding, model.generation().getValue());
            }
        });
        binding.materialRows.addView(row.getRoot());
    }

    private boolean isRunning(@Nullable Generation generation) {
        return generation != null && generation.running;
    }

    private void tintStep(View step, boolean active) {
        step.setBackgroundTintList(ColorStateList.valueOf(color(active ? R.color.home_forest : R.color.home_sage)));
    }

    private int color(int id) {
        return ContextCompat.getColor(requireContext(), id);
    }
}
