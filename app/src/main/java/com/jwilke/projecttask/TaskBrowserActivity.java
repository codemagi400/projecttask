/*
 * File: app/src/main/java/com/jwilke/projecttask/TaskBrowserActivity.java
 * Date: 2026-11-30 02:48 EST
 * Author: Jeffrey A. Wilke
 * Package: com.jwilke.projecttask
 * Description: Secondary screen to search tasks, filter by dynamic Project/Stage/Open status, advance stages in one tap, update task text/stage with sentence & grammar formatting, and export CSV/DB backups.
 */
package com.jwilke.projecttask;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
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

public class TaskBrowserActivity extends Activity {

    private DatabaseHelper dbHelper;

    private EditText etSearchTasks;
    private Spinner spinnerFilterProject;
    private Spinner spinnerFilterStage;
    private CheckBox cbOpenOnly;
    private TextView tvResultSummary;
    private ListView lvTasks;

    private List<DatabaseHelper.IdNameItem> filterProjects = new ArrayList<>();
    private List<DatabaseHelper.IdNameItem> filterStages = new ArrayList<>();
    private List<DatabaseHelper.IdNameItem> rawProjects = new ArrayList<>();
    private List<DatabaseHelper.IdNameItem> rawStages = new ArrayList<>();
    private List<TaskItem> displayedTasks = new ArrayList<>();

    private boolean isInitializingFilters = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_task_browser);

        UiHelper.applySystemBarInsets(findViewById(R.id.rootBrowser), 12);

        dbHelper = new DatabaseHelper(this);

        bindViews();
        applyCardStyling();

        long initialProjectId = getIntent().getLongExtra("initial_project_id", -1);
        loadFilterSpinners(initialProjectId);

        isInitializingFilters = false;
        runFilteredQuery();
    }

    private void bindViews() {
        etSearchTasks = findViewById(R.id.etSearchTasks);
        spinnerFilterProject = findViewById(R.id.spinnerFilterProject);
        spinnerFilterStage = findViewById(R.id.spinnerFilterStage);
        cbOpenOnly = findViewById(R.id.cbOpenOnly);
        tvResultSummary = findViewById(R.id.tvResultSummary);
        lvTasks = findViewById(R.id.lvTasks);

        Button btnBack = findViewById(R.id.btnBack);
        Button btnClearSearch = findViewById(R.id.btnClearSearch);
        Button btnResetFilters = findViewById(R.id.btnResetFilters);
        Button btnExportCsv = findViewById(R.id.btnExportCsv);
        Button btnExportDb = findViewById(R.id.btnExportDb);

        btnBack.setOnClickListener(v -> finish());

        btnClearSearch.setOnClickListener(v -> {
            etSearchTasks.setText("");
            runFilteredQuery();
        });

        btnResetFilters.setOnClickListener(v -> {
            isInitializingFilters = true;
            etSearchTasks.setText("");
            spinnerFilterProject.setSelection(0);
            spinnerFilterStage.setSelection(0);
            cbOpenOnly.setChecked(true);
            isInitializingFilters = false;
            runFilteredQuery();
        });

        btnExportCsv.setOnClickListener(v -> {
            String msg = dbHelper.exportToCsv(this);
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        });

        btnExportDb.setOnClickListener(v -> {
            String msg = dbHelper.exportDatabaseCopy(this);
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        });

        etSearchTasks.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!isInitializingFilters) {
                    runFilteredQuery();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        AdapterView.OnItemSelectedListener filterListener = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (!isInitializingFilters) {
                    runFilteredQuery();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        };

        spinnerFilterProject.setOnItemSelectedListener(filterListener);
        spinnerFilterStage.setOnItemSelectedListener(filterListener);

        cbOpenOnly.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!isInitializingFilters) {
                runFilteredQuery();
            }
        });

        lvTasks.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < displayedTasks.size()) {
                showEditTaskDialog(displayedTasks.get(position));
            }
        });
    }

    private void applyCardStyling() {
        float r12 = UiHelper.dp(this, 12);
        float r8 = UiHelper.dp(this, 8);
        int stroke = UiHelper.dp(this, 1);

        LinearLayout cardFilter = findViewById(R.id.cardFilter);
        cardFilter.setBackground(UiHelper.roundedBox(
                Color.parseColor("#FFFFFF"),
                Color.parseColor("#CBD5E1"),
                stroke,
                r12
        ));

        etSearchTasks.setBackground(UiHelper.roundedBox(
                Color.parseColor("#F8FAFC"),
                Color.parseColor("#94A3B8"),
                stroke,
                r8
        ));
    }

    private void loadFilterSpinners(long preselectProjectId) {
        rawProjects = dbHelper.getAllProjects();
        filterProjects.clear();
        filterProjects.add(new DatabaseHelper.IdNameItem(-1, "All Projects"));
        filterProjects.addAll(rawProjects);

        ArrayAdapter<DatabaseHelper.IdNameItem> projAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, filterProjects);
        projAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerFilterProject.setAdapter(projAdapter);

        if (preselectProjectId > 0) {
            for (int i = 0; i < filterProjects.size(); i++) {
                if (filterProjects.get(i).id == preselectProjectId) {
                    spinnerFilterProject.setSelection(i);
                    break;
                }
            }
        }

        rawStages = dbHelper.getAllStages();
        filterStages.clear();
        filterStages.add(new DatabaseHelper.IdNameItem(-1, "All Stages"));
        filterStages.addAll(rawStages);

        ArrayAdapter<DatabaseHelper.IdNameItem> stageAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, filterStages);
        stageAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerFilterStage.setAdapter(stageAdapter);
    }

    private void runFilteredQuery() {
        long projectId = -1;
        String projectLabel = "All Projects";
        int pPos = spinnerFilterProject.getSelectedItemPosition();
        if (pPos >= 0 && pPos < filterProjects.size()) {
            projectId = filterProjects.get(pPos).id;
            projectLabel = filterProjects.get(pPos).name;
        }

        long stageId = -1;
        String stageLabel = "All Stages";
        int sPos = spinnerFilterStage.getSelectedItemPosition();
        if (sPos >= 0 && sPos < filterStages.size()) {
            stageId = filterStages.get(sPos).id;
            stageLabel = filterStages.get(sPos).name;
        }

        boolean openOnly = cbOpenOnly.isChecked();
        String keyword = etSearchTasks.getText().toString();

        displayedTasks = dbHelper.queryTasks(projectId, stageId, openOnly, keyword);
        lvTasks.setAdapter(new BrowserTaskAdapter(displayedTasks));

        String stateText = openOnly ? "open" : "total";
        tvResultSummary.setText("Showing " + displayedTasks.size() + " " + stateText +
                " task(s)  •  " + projectLabel + "  •  " + stageLabel);
    }

    private void showEditTaskDialog(final TaskItem task) {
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
                this, android.R.layout.simple_spinner_item, rawProjects);
        projAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spEditProject.setAdapter(projAdapter);
        for (int i = 0; i < rawProjects.size(); i++) {
            if (rawProjects.get(i).id == task.projectId) {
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
                this, android.R.layout.simple_spinner_item, rawStages);
        stageAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spEditStage.setAdapter(stageAdapter);
        for (int i = 0; i < rawStages.size(); i++) {
            if (rawStages.get(i).id == task.stageId) {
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
                .setPositiveButton("Save Changes", (dialog, which) -> {
                    String updatedDesc = etEditDesc.getText().toString().trim();
                    if (updatedDesc.isEmpty()) {
                        Toast.makeText(this, "Description cannot be empty.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String formattedDesc = UiHelper.formatTaskDescription(updatedDesc);

                    DatabaseHelper.IdNameItem selProj =
                            (DatabaseHelper.IdNameItem) spEditProject.getSelectedItem();
                    DatabaseHelper.IdNameItem selStage =
                            (DatabaseHelper.IdNameItem) spEditStage.getSelectedItem();
                    String now = DatabaseHelper.getCurrentTimestamp();

                    if (dbHelper.updateTask(task.id, selProj.id, selStage.id, formattedDesc, now)) {
                        runFilteredQuery();
                        Toast.makeText(this, "Task updated.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("Delete", (dialog, which) -> {
                    new AlertDialog.Builder(this)
                            .setTitle("Delete Task?")
                            .setMessage("Permanently delete this task?\n\n\"" + task.description + "\"")
                            .setPositiveButton("Delete", (d2, w2) -> {
                                if (dbHelper.deleteTask(task.id)) {
                                    runFilteredQuery();
                                    Toast.makeText(this, "Task deleted.", Toast.LENGTH_SHORT).show();
                                }
                            })
                            .setNegativeButton("Keep", null)
                            .show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private class BrowserTaskAdapter extends ArrayAdapter<TaskItem> {

        BrowserTaskAdapter(List<TaskItem> items) {
            super(TaskBrowserActivity.this, R.layout.item_task, items);
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View row = convertView;
            if (row == null) {
                row = LayoutInflater.from(getContext()).inflate(R.layout.item_task, parent, false);
            }
            final TaskItem item = getItem(position);
            if (item == null) {
                return row;
            }

            LinearLayout card = row.findViewById(R.id.itemCardContainer);
            TextView tvProject = row.findViewById(R.id.tvItemProject);
            TextView tvStage = row.findViewById(R.id.tvItemStage);
            TextView tvDesc = row.findViewById(R.id.tvItemDescription);
            TextView tvTime = row.findViewById(R.id.tvItemTimestamps);

            card.setBackground(UiHelper.roundedBox(
                    Color.parseColor("#FFFFFF"),
                    Color.parseColor("#CBD5E1"),
                    UiHelper.dp(getContext(), 1),
                    UiHelper.dp(getContext(), 10)
            ));

            tvProject.setText(item.projectName);
            tvProject.setBackground(UiHelper.roundedBox(
                    Color.parseColor("#E2E8F0"),
                    0,
                    0,
                    UiHelper.dp(getContext(), 6)
            ));

            tvStage.setText(item.stageName + " ↻");
            tvStage.setBackground(UiHelper.roundedBox(
                    UiHelper.getStageBadgeColor(item.stageName, item.isClosed),
                    0,
                    0,
                    UiHelper.dp(getContext(), 6)
            ));

            tvStage.setOnClickListener(v -> {
                DatabaseHelper.IdNameItem next = dbHelper.getNextStage(item.stageId);
                if (next != null) {
                    String now = DatabaseHelper.getCurrentTimestamp();
                    if (dbHelper.updateTaskStage(item.id, next.id, now)) {
                        runFilteredQuery();
                        Toast.makeText(TaskBrowserActivity.this,
                                "Moved to stage: " + next.name, Toast.LENGTH_SHORT).show();
                    }
                }
            });

            tvDesc.setText(item.description);
            if (item.createdAt.equals(item.updatedAt)) {
                tvTime.setText("Created: " + item.createdAt);
            } else {
                tvTime.setText("Created: " + item.createdAt + "  |  Updated: " + item.updatedAt);
            }

            return row;
        }
    }
}
