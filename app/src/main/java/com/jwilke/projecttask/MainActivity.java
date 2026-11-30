/*
 * File: app/src/main/java/com/jwilke/projecttask/MainActivity.java
 * Date: 2026-11-30 02:48 EST
 * Author: Jeffrey A. Wilke
 * Package: com.jwilke.projecttask
 * Description: Primary task capture screen with live timestamps, dynamic Project/Stage creation & management, voice dictation, sentence/grammar formatting, and recent task preview.
 */
package com.jwilke.projecttask;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognizerIntent;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int REQ_VOICE_INPUT = 1001;
    private static final String PREFS_NAME = "ProjectTaskPrefs";
    private static final String KEY_LAST_PROJECT_ID = "last_project_id";
    private static final String KEY_LAST_STAGE_ID = "last_stage_id";

    private DatabaseHelper dbHelper;
    private SharedPreferences prefs;

    private TextView tvHeaderStats;
    private TextView tvLiveTimestamp;
    private Spinner spinnerProject;
    private Spinner spinnerStage;
    private EditText etTaskDescription;
    private ListView lvRecentTasks;

    private List<DatabaseHelper.IdNameItem> projectList = new ArrayList<>();
    private List<DatabaseHelper.IdNameItem> stageList = new ArrayList<>();
    private List<TaskItem> recentTaskList = new ArrayList<>();

    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final Runnable clockRunnable = new Runnable() {
        @Override
        public void run() {
            if (tvLiveTimestamp != null) {
                tvLiveTimestamp.setText("Timestamp: " + DatabaseHelper.getCurrentTimestamp());
            }
            clockHandler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        UiHelper.applySystemBarInsets(findViewById(R.id.rootMain), 12);

        dbHelper = new DatabaseHelper(this);
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        bindViews();
        applyCardStyling();
        loadSpinners(
                prefs.getLong(KEY_LAST_PROJECT_ID, -1),
                prefs.getLong(KEY_LAST_STAGE_ID, -1)
        );
        refreshRecentAndStats();
    }

    @Override
    protected void onResume() {
        super.onResume();
        clockHandler.post(clockRunnable);
        long currentProjId = getSelectedProjectId();
        long currentStageId = getSelectedStageId();
        loadSpinners(currentProjId, currentStageId);
        refreshRecentAndStats();
    }

    @Override
    protected void onPause() {
        super.onPause();
        clockHandler.removeCallbacks(clockRunnable);
    }

    private void bindViews() {
        tvHeaderStats = findViewById(R.id.tvHeaderStats);
        tvLiveTimestamp = findViewById(R.id.tvLiveTimestamp);
        spinnerProject = findViewById(R.id.spinnerProject);
        spinnerStage = findViewById(R.id.spinnerStage);
        etTaskDescription = findViewById(R.id.etTaskDescription);
        lvRecentTasks = findViewById(R.id.lvRecentTasks);

        Button btnAddProject = findViewById(R.id.btnAddProject);
        Button btnManageProjects = findViewById(R.id.btnManageProjects);
        Button btnAddStage = findViewById(R.id.btnAddStage);
        Button btnManageStages = findViewById(R.id.btnManageStages);
        Button btnVoiceTask = findViewById(R.id.btnVoiceTask);
        Button btnSaveTask = findViewById(R.id.btnSaveTask);
        Button btnOpenBrowser = findViewById(R.id.btnOpenBrowser);

        etTaskDescription.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                String current = etTaskDescription.getText().toString();
                if (!current.trim().isEmpty()) {
                    String formatted = UiHelper.formatTaskDescription(current);
                    if (!formatted.equals(current)) {
                        etTaskDescription.setText(formatted);
                    }
                }
            }
        });

        spinnerProject.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < projectList.size()) {
                    long projId = projectList.get(position).id;
                    prefs.edit().putLong(KEY_LAST_PROJECT_ID, projId).apply();
                    updateStatsBanner();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        spinnerStage.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < stageList.size()) {
                    long stageId = stageList.get(position).id;
                    prefs.edit().putLong(KEY_LAST_STAGE_ID, stageId).apply();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        btnAddProject.setOnClickListener(v -> showAddProjectDialog());
        btnManageProjects.setOnClickListener(v -> showManageProjectsDialog());
        btnAddStage.setOnClickListener(v -> showAddStageDialog());
        btnManageStages.setOnClickListener(v -> showManageStagesDialog());
        btnVoiceTask.setOnClickListener(v -> launchVoiceInput());
        btnSaveTask.setOnClickListener(v -> saveNewTask());

        btnOpenBrowser.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, TaskBrowserActivity.class);
            intent.putExtra("initial_project_id", getSelectedProjectId());
            startActivity(intent);
        });

        lvRecentTasks.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < recentTaskList.size()) {
                showQuickEditTaskDialog(recentTaskList.get(position));
            }
        });
    }

    private void applyCardStyling() {
        float r12 = UiHelper.dp(this, 12);
        float r8 = UiHelper.dp(this, 8);
        int stroke = UiHelper.dp(this, 1);

        LinearLayout cardHeader = findViewById(R.id.cardHeader);
        LinearLayout cardEntry = findViewById(R.id.cardEntry);
        LinearLayout cardRecent = findViewById(R.id.cardRecent);

        cardHeader.setBackground(UiHelper.roundedBox(
                Color.parseColor("#1E293B"),
                Color.parseColor("#334155"),
                stroke,
                r12
        ));
        cardEntry.setBackground(UiHelper.roundedBox(
                Color.parseColor("#FFFFFF"),
                Color.parseColor("#CBD5E1"),
                stroke,
                r12
        ));
        cardRecent.setBackground(UiHelper.roundedBox(
                Color.parseColor("#FFFFFF"),
                Color.parseColor("#CBD5E1"),
                stroke,
                r12
        ));

        etTaskDescription.setBackground(UiHelper.roundedBox(
                Color.parseColor("#F8FAFC"),
                Color.parseColor("#94A3B8"),
                stroke,
                r8
        ));
    }

    private void loadSpinners(long selectProjectId, long selectStageId) {
        projectList = dbHelper.getAllProjects();
        ArrayAdapter<DatabaseHelper.IdNameItem> projAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, projectList);
        projAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerProject.setAdapter(projAdapter);

        if (selectProjectId > 0) {
            for (int i = 0; i < projectList.size(); i++) {
                if (projectList.get(i).id == selectProjectId) {
                    spinnerProject.setSelection(i);
                    break;
                }
            }
        }

        stageList = dbHelper.getAllStages();
        ArrayAdapter<DatabaseHelper.IdNameItem> stageAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, stageList);
        stageAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerStage.setAdapter(stageAdapter);

        if (selectStageId > 0) {
            for (int i = 0; i < stageList.size(); i++) {
                if (stageList.get(i).id == selectStageId) {
                    spinnerStage.setSelection(i);
                    break;
                }
            }
        }
    }

    private long getSelectedProjectId() {
        int pos = spinnerProject.getSelectedItemPosition();
        if (pos >= 0 && pos < projectList.size()) {
            return projectList.get(pos).id;
        }
        return -1;
    }

    private String getSelectedProjectName() {
        int pos = spinnerProject.getSelectedItemPosition();
        if (pos >= 0 && pos < projectList.size()) {
            return projectList.get(pos).name;
        }
        return "";
    }

    private long getSelectedStageId() {
        int pos = spinnerStage.getSelectedItemPosition();
        if (pos >= 0 && pos < stageList.size()) {
            return stageList.get(pos).id;
        }
        return -1;
    }

    private void saveNewTask() {
        long projectId = getSelectedProjectId();
        long stageId = getSelectedStageId();
        String rawDesc = etTaskDescription.getText().toString().trim();

        if (projectId <= 0) {
            Toast.makeText(this, "Please create or select a Project first.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (stageId <= 0) {
            Toast.makeText(this, "Please create or select a Stage first.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (rawDesc.isEmpty()) {
            etTaskDescription.setError("Enter a bug, feature, or task note");
            etTaskDescription.requestFocus();
            return;
        }

        String formattedDesc = UiHelper.formatTaskDescription(rawDesc);
        String timestamp = DatabaseHelper.getCurrentTimestamp();

        long insertedId = dbHelper.addTask(projectId, stageId, formattedDesc, timestamp);
        if (insertedId != -1) {
            etTaskDescription.setText("");
            refreshRecentAndStats();
            Toast.makeText(this, "Task logged (" + timestamp + ")", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Error saving task.", Toast.LENGTH_SHORT).show();
        }
    }

    private void refreshRecentAndStats() {
        updateStatsBanner();
        recentTaskList = dbHelper.getRecentTasks(6);
        RecentTaskAdapter adapter = new RecentTaskAdapter(recentTaskList);
        lvRecentTasks.setAdapter(adapter);
    }

    private void updateStatsBanner() {
        int totalOpen = dbHelper.getTotalOpenTaskCount();
        long selProjId = getSelectedProjectId();
        String selProjName = getSelectedProjectName();
        if (selProjId > 0) {
            int projOpen = dbHelper.getOpenTaskCountForProject(selProjId);
            tvHeaderStats.setText("Total Open: " + totalOpen + "  |  " + selProjName + " Open: " + projOpen);
        } else {
            tvHeaderStats.setText("Total Open Tasks: " + totalOpen);
        }
    }

    // ==================== DYNAMIC PROJECT DIALOGS ====================

    private void showAddProjectDialog() {
        final EditText input = new EditText(this);
        input.setHint("e.g., Stuffatory, WeatherWidget...");
        int pad = UiHelper.dp(this, 16);
        input.setPadding(pad, pad, pad, pad);

        new AlertDialog.Builder(this)
                .setTitle("New Project")
                .setMessage("Enter a name for the project:")
                .setView(input)
                .setPositiveButton("Add", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(this, "Project name cannot be empty.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    long newId = dbHelper.addProject(name);
                    if (newId != -1) {
                        loadSpinners(newId, getSelectedStageId());
                        updateStatsBanner();
                        Toast.makeText(this, "Added project: " + name, Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Project already exists.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showManageProjectsDialog() {
        if (projectList.isEmpty()) {
            Toast.makeText(this, "No projects to manage.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[projectList.size()];
        for (int i = 0; i < projectList.size(); i++) {
            names[i] = projectList.get(i).name;
        }

        new AlertDialog.Builder(this)
                .setTitle("Manage Projects (Tap to Edit/Delete)")
                .setItems(names, (dialog, which) -> {
                    DatabaseHelper.IdNameItem target = projectList.get(which);
                    showEditOrDeleteProjectDialog(target);
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showEditOrDeleteProjectDialog(final DatabaseHelper.IdNameItem project) {
        final EditText input = new EditText(this);
        input.setText(project.name);
        input.setSelection(project.name.length());
        int pad = UiHelper.dp(this, 16);
        input.setPadding(pad, pad, pad, pad);

        new AlertDialog.Builder(this)
                .setTitle("Edit Project")
                .setView(input)
                .setPositiveButton("Rename", (dialog, which) -> {
                    String updated = input.getText().toString().trim();
                    if (dbHelper.renameProject(project.id, updated)) {
                        loadSpinners(project.id, getSelectedStageId());
                        refreshRecentAndStats();
                        Toast.makeText(this, "Project renamed.", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Invalid or duplicate name.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("Delete", (dialog, which) -> {
                    String error = dbHelper.deleteProject(project.id);
                    if (error == null) {
                        loadSpinners(-1, getSelectedStageId());
                        refreshRecentAndStats();
                        Toast.makeText(this, "Project deleted.", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, error, Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ==================== DYNAMIC STAGE DIALOGS ====================

    private void showAddStageDialog() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 16);
        container.setPadding(pad, pad, pad, pad);

        final EditText input = new EditText(this);
        input.setHint("e.g., Code Review, Blocked, Deployed...");
        container.addView(input);

        final CheckBox cbClosed = new CheckBox(this);
        cbClosed.setText("Mark tasks in this stage as Closed / Done");
        cbClosed.setPadding(0, UiHelper.dp(this, 8), 0, 0);
        container.addView(cbClosed);

        new AlertDialog.Builder(this)
                .setTitle("New Development Stage")
                .setView(container)
                .setPositiveButton("Add Stage", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(this, "Stage name cannot be empty.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    long newId = dbHelper.addStage(name, cbClosed.isChecked());
                    if (newId != -1) {
                        loadSpinners(getSelectedProjectId(), newId);
                        Toast.makeText(this, "Added stage: " + name, Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Stage already exists.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showManageStagesDialog() {
        if (stageList.isEmpty()) {
            Toast.makeText(this, "No stages to manage.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[stageList.size()];
        for (int i = 0; i < stageList.size(); i++) {
            DatabaseHelper.IdNameItem s = stageList.get(i);
            labels[i] = s.name + (s.isClosed ? "  [Closed State]" : "  [Open State]");
        }

        new AlertDialog.Builder(this)
                .setTitle("Manage Stages (Tap to Edit/Delete)")
                .setItems(labels, (dialog, which) -> {
                    showEditOrDeleteStageDialog(stageList.get(which));
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showEditOrDeleteStageDialog(final DatabaseHelper.IdNameItem stage) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 16);
        container.setPadding(pad, pad, pad, pad);

        final EditText input = new EditText(this);
        input.setText(stage.name);
        input.setSelection(stage.name.length());
        container.addView(input);

        final CheckBox cbClosed = new CheckBox(this);
        cbClosed.setText("Counts as Closed / Done");
        cbClosed.setChecked(stage.isClosed);
        cbClosed.setPadding(0, UiHelper.dp(this, 8), 0, 0);
        container.addView(cbClosed);

        new AlertDialog.Builder(this)
                .setTitle("Edit Development Stage")
                .setView(container)
                .setPositiveButton("Save", (dialog, which) -> {
                    String updated = input.getText().toString().trim();
                    if (dbHelper.updateStage(stage.id, updated, cbClosed.isChecked())) {
                        loadSpinners(getSelectedProjectId(), stage.id);
                        refreshRecentAndStats();
                        Toast.makeText(this, "Stage updated.", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Invalid or duplicate stage name.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("Delete", (dialog, which) -> {
                    String error = dbHelper.deleteStage(stage.id);
                    if (error == null) {
                        loadSpinners(getSelectedProjectId(), -1);
                        refreshRecentAndStats();
                        Toast.makeText(this, "Stage deleted.", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, error, Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ==================== QUICK EDIT DIALOG ON RECENT LIST ====================

    private void showQuickEditTaskDialog(final TaskItem task) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 16);
        layout.setPadding(pad, pad, pad, pad);

        TextView tvMeta = new TextView(this);
        tvMeta.setText("Created: " + task.createdAt + "\nUpdated: " + task.updatedAt);
        tvMeta.setTextSize(12);
        tvMeta.setTextColor(Color.parseColor("#64748B"));
        tvMeta.setPadding(0, 0, 0, UiHelper.dp(this, 10));
        layout.addView(tvMeta);

        TextView lblProj = new TextView(this);
        lblProj.setText("Project:");
        lblProj.setTextSize(12);
        layout.addView(lblProj);

        final Spinner spEditProject = new Spinner(this);
        ArrayAdapter<DatabaseHelper.IdNameItem> projAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, projectList);
        projAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spEditProject.setAdapter(projAdapter);
        for (int i = 0; i < projectList.size(); i++) {
            if (projectList.get(i).id == task.projectId) {
                spEditProject.setSelection(i);
                break;
            }
        }
        layout.addView(spEditProject);

        TextView lblStage = new TextView(this);
        lblStage.setText("Stage of Development:");
        lblStage.setTextSize(12);
        lblStage.setPadding(0, UiHelper.dp(this, 8), 0, 0);
        layout.addView(lblStage);

        final Spinner spEditStage = new Spinner(this);
        ArrayAdapter<DatabaseHelper.IdNameItem> stageAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, stageList);
        stageAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spEditStage.setAdapter(stageAdapter);
        for (int i = 0; i < stageList.size(); i++) {
            if (stageList.get(i).id == task.stageId) {
                spEditStage.setSelection(i);
                break;
            }
        }
        layout.addView(spEditStage);

        TextView lblDesc = new TextView(this);
        lblDesc.setText("Task / Bug Description:");
        lblDesc.setTextSize(12);
        lblDesc.setPadding(0, UiHelper.dp(this, 8), 0, 0);
        layout.addView(lblDesc);

        final EditText etEditDesc = new EditText(this);
        etEditDesc.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT);
        etEditDesc.setText(task.description);
        etEditDesc.setSelection(task.description.length());
        etEditDesc.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                String current = etEditDesc.getText().toString();
                if (!current.trim().isEmpty()) {
                    etEditDesc.setText(UiHelper.formatTaskDescription(current));
                }
            }
        });
        layout.addView(etEditDesc);

        new AlertDialog.Builder(this)
                .setTitle("Update Task #" + task.id)
                .setView(layout)
                .setPositiveButton("Update", (dialog, which) -> {
                    String newDesc = etEditDesc.getText().toString().trim();
                    if (newDesc.isEmpty()) {
                        Toast.makeText(this, "Description cannot be empty.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    DatabaseHelper.IdNameItem selProj =
                            (DatabaseHelper.IdNameItem) spEditProject.getSelectedItem();
                    DatabaseHelper.IdNameItem selStage =
                            (DatabaseHelper.IdNameItem) spEditStage.getSelectedItem();
                    String now = DatabaseHelper.getCurrentTimestamp();

                    if (dbHelper.updateTask(task.id, selProj.id, selStage.id,
                            UiHelper.formatTaskDescription(newDesc), now)) {
                        refreshRecentAndStats();
                        Toast.makeText(this, "Task updated.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("Delete", (dialog, which) -> {
                    if (dbHelper.deleteTask(task.id)) {
                        refreshRecentAndStats();
                        Toast.makeText(this, "Task deleted.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ==================== VOICE DICTATION ====================

    private void launchVoiceInput() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak bug or feature task...");
        try {
            startActivityForResult(intent, REQ_VOICE_INPUT);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Speech recognition not available on this device.",
                    Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_VOICE_INPUT && resultCode == RESULT_OK && data != null) {
            ArrayList<String> matches = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (matches != null && !matches.isEmpty()) {
                String existing = etTaskDescription.getText().toString().trim();
                String spoken = matches.get(0);
                String combined = existing.isEmpty() ? spoken : (existing + " " + spoken);
                String formatted = UiHelper.formatTaskDescription(combined);
                etTaskDescription.setText(formatted);
                etTaskDescription.setSelection(etTaskDescription.getText().length());
            }
        }
    }

    // ==================== RECENT LIST ADAPTER ====================

    private class RecentTaskAdapter extends ArrayAdapter<TaskItem> {

        RecentTaskAdapter(List<TaskItem> items) {
            super(MainActivity.this, R.layout.item_task, items);
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View row = convertView;
            if (row == null) {
                row = LayoutInflater.from(getContext()).inflate(R.layout.item_task, parent, false);
            }
            TaskItem item = getItem(position);
            if (item == null) {
                return row;
            }

            LinearLayout card = row.findViewById(R.id.itemCardContainer);
            TextView tvProject = row.findViewById(R.id.tvItemProject);
            TextView tvStage = row.findViewById(R.id.tvItemStage);
            TextView tvDesc = row.findViewById(R.id.tvItemDescription);
            TextView tvTime = row.findViewById(R.id.tvItemTimestamps);

            card.setBackground(UiHelper.roundedBox(
                    Color.parseColor("#F8FAFC"),
                    Color.parseColor("#E2E8F0"),
                    UiHelper.dp(getContext(), 1),
                    UiHelper.dp(getContext(), 8)
            ));

            tvProject.setText(item.projectName);
            tvProject.setBackground(UiHelper.roundedBox(
                    Color.parseColor("#E2E8F0"),
                    0,
                    0,
                    UiHelper.dp(getContext(), 6)
            ));

            tvStage.setText(item.stageName);
            tvStage.setBackground(UiHelper.roundedBox(
                    UiHelper.getStageBadgeColor(item.stageName, item.isClosed),
                    0,
                    0,
                    UiHelper.dp(getContext(), 6)
            ));

            tvDesc.setText(item.description);
            tvTime.setText("Logged: " + item.createdAt);

            return row;
        }
    }
}
