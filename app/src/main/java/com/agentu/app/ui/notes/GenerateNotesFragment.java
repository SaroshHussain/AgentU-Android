package com.agentu.app.ui.notes;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.agentu.app.MainActivity;
import com.agentu.app.R;
import com.agentu.app.data.model.LectureMaterial;
import com.agentu.app.databinding.FragmentGenerateNotesBinding;
import com.agentu.app.utils.AgentUi;
import com.agentu.app.viewmodel.DashboardViewModel;

import java.util.List;
import java.util.stream.Collectors;

public final class GenerateNotesFragment extends Fragment {
    private static final String COURSE = "course";
    private static final String MATERIAL = "material";

    private String course = "";
    private String materialId = "";

    public GenerateNotesFragment() {
        super(R.layout.fragment_generate_notes);
    }

    @Override
    public void onCreate(@Nullable Bundle savedState) {
        super.onCreate(savedState);
        if (savedState != null) {
            course = savedState.getString(COURSE, "");
            materialId = savedState.getString(MATERIAL, "");
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString(COURSE, course);
        outState.putString(MATERIAL, materialId);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedState) {
        FragmentGenerateNotesBinding binding = FragmentGenerateNotesBinding.bind(view);
        MainActivity activity = (MainActivity) requireActivity();
        DashboardViewModel model = new ViewModelProvider(activity).get(DashboardViewModel.class);
        if (savedState == null && course.isEmpty()) {
            model.clearGenerationResult();
        }
        ViewCompat.setAccessibilityHeading(binding.headline, true);
        binding.toolbar.setNavigationOnClickListener(button -> activity.getOnBackPressedDispatcher().onBackPressed());
        List<String> courses = model.courses();
        AgentUi.dropdown(binding.course, courses);
        binding.course.setText(course, false);
        binding.course.setOnItemClickListener((parent, item, position, rowId) -> {
            course = courses.get(position);
            materialId = "";
            model.clearGenerationResult();
            configureMaterials(binding, model);
        });
        configureMaterials(binding, model);
        model.generation().observe(getViewLifecycleOwner(), generation -> render(binding, model, generation));
        binding.generate.setOnClickListener(button -> model.generate(selected(model)));
        binding.viewNotes.setOnClickListener(button -> {
            DashboardViewModel.Generation generation = model.generation().getValue();
            if (generation != null && generation.noteId != null) {
                activity.openDetail(NotesViewerFragment.create(generation.noteId));
            }
        });
    }

    private void configureMaterials(FragmentGenerateNotesBinding binding, DashboardViewModel model) {
        List<LectureMaterial> materials = model.materials().stream()
                .filter(item -> item.course.equals(course)).collect(Collectors.toList());
        AgentUi.dropdown(binding.material, materials.stream().map(item -> item.file).collect(Collectors.toList()));
        LectureMaterial selected = selected(model);
        binding.material.setText(selected == null ? "" : selected.file, false);
        binding.material.setOnItemClickListener((parent, item, position, rowId) -> {
            materialId = materials.get(position).id;
            model.clearGenerationResult();
            render(binding, model, model.generation().getValue());
        });
        render(binding, model, model.generation().getValue());
    }

    private LectureMaterial selected(DashboardViewModel model) {
        return model.materials().stream().filter(item -> item.id.equals(materialId) && item.course.equals(course))
                .findFirst().orElse(null);
    }

    private void render(FragmentGenerateNotesBinding binding, DashboardViewModel model,
            @Nullable DashboardViewModel.Generation generation) {
        LectureMaterial material = selected(model);
        boolean unsupported = material != null && !material.isSupported();
        boolean running = generation != null && generation.running;
        boolean failed = generation != null && !running && generation.noteId == null;
        boolean complete = generation != null && generation.noteId != null;
        binding.courseField.setEnabled(!running);
        binding.materialField.setEnabled(!course.isEmpty() && !running);
        binding.materialField.setError(unsupported ? getString(R.string.unsupported_lecture) : null);
        binding.format.setVisibility(material == null ? View.GONE : View.VISIBLE);
        if (material != null) {
            binding.format.setText(getString(R.string.lecture_format, material.type));
        }
        binding.generate.setEnabled(material != null && !unsupported && !running && !complete);
        binding.generate.setText(failed ? R.string.retry_generation : R.string.generate_notes);
        binding.progress.setVisibility(running ? View.VISIBLE : View.GONE);
        binding.feedback.setVisibility(generation == null ? View.GONE : View.VISIBLE);
        if (generation != null) {
            binding.feedback.setText(running ? (model.isRemote() ? R.string.generating_notes_live : R.string.generating_notes)
                    : failed ? R.string.generation_failed
                    : (model.isRemote() ? R.string.generation_success_live : R.string.generation_success));
        }
        binding.viewNotes.setVisibility(complete ? View.VISIBLE : View.GONE);
    }
}
