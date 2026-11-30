/*
 * File: app/src/main/java/com/jwilke/projecttask/DatabaseHelper.java
 * Date: 2026-11-30 02:48 EST
 * Author: Jeffrey A. Wilke
 * Package: com.jwilke.projecttask
 * Description: SQLiteOpenHelper managing dynamic projects, dynamic development stages, tasks, and CSV/DB exports.
 */
package com.jwilke.projecttask;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class DatabaseHelper extends SQLiteOpenHelper {

    public static final String DB_NAME = "project_task.db";
    public static final int DB_VERSION = 1;

    public static class IdNameItem {
        public long id;
        public String name;
        public int sortOrder;
        public boolean isClosed;

        public IdNameItem(long id, String name) {
            this.id = id;
            this.name = name;
        }

        public IdNameItem(long id, String name, int sortOrder, boolean isClosed) {
            this.id = id;
            this.name = name;
            this.sortOrder = sortOrder;
            this.isClosed = isClosed;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE projects (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT NOT NULL UNIQUE COLLATE NOCASE, " +
                "created_at TEXT NOT NULL)");

        db.execSQL("CREATE TABLE stages (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT NOT NULL UNIQUE COLLATE NOCASE, " +
                "sort_order INTEGER NOT NULL DEFAULT 0, " +
                "is_closed INTEGER NOT NULL DEFAULT 0)");

        db.execSQL("CREATE TABLE tasks (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "project_id INTEGER NOT NULL, " +
                "stage_id INTEGER NOT NULL, " +
                "description TEXT NOT NULL, " +
                "created_at TEXT NOT NULL, " +
                "updated_at TEXT NOT NULL, " +
                "FOREIGN KEY(project_id) REFERENCES projects(id) ON DELETE RESTRICT, " +
                "FOREIGN KEY(stage_id) REFERENCES stages(id) ON DELETE RESTRICT)");

        db.execSQL("CREATE INDEX idx_tasks_project ON tasks(project_id)");
        db.execSQL("CREATE INDEX idx_tasks_stage ON tasks(stage_id)");

        seedDefaults(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Reserved for future schema migrations
    }

    private void seedDefaults(SQLiteDatabase db) {
        String now = getCurrentTimestamp();
        String[] defaultProjects = new String[]{
                "Stuffatory",
                "CookieJar",
                "Pocket Workstation",
                "Eternal Light"
        };
        for (String proj : defaultProjects) {
            ContentValues cv = new ContentValues();
            cv.put("name", proj);
            cv.put("created_at", now);
            db.insert("projects", null, cv);
        }

        insertDefaultStage(db, "Idea / Feature", 1, false);
        insertDefaultStage(db, "Bug / Fix", 2, false);
        insertDefaultStage(db, "In Progress", 3, false);
        insertDefaultStage(db, "Testing", 4, false);
        insertDefaultStage(db, "Done", 5, true);
    }

    private void insertDefaultStage(SQLiteDatabase db, String name, int order, boolean isClosed) {
        ContentValues cv = new ContentValues();
        cv.put("name", name);
        cv.put("sort_order", order);
        cv.put("is_closed", isClosed ? 1 : 0);
        db.insert("stages", null, cv);
    }

    public static String getCurrentTimestamp() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
    }

    // ==================== PROJECT CRUD ====================

    public List<IdNameItem> getAllProjects() {
        List<IdNameItem> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT id, name FROM projects ORDER BY name COLLATE NOCASE ASC", null);
        try {
            while (c.moveToNext()) {
                list.add(new IdNameItem(c.getLong(0), c.getString(1)));
            }
        } finally {
            c.close();
        }
        return list;
    }

    public long addProject(String name) {
        if (name == null || name.trim().isEmpty()) {
            return -1;
        }
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("name", name.trim());
        cv.put("created_at", getCurrentTimestamp());
        return db.insert("projects", null, cv);
    }

    public boolean renameProject(long projectId, String newName) {
        if (newName == null || newName.trim().isEmpty()) {
            return false;
        }
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("name", newName.trim());
        try {
            return db.update("projects", cv, "id = ?", new String[]{String.valueOf(projectId)}) > 0;
        } catch (Exception e) {
            return false;
        }
    }

    public String deleteProject(long projectId) {
        SQLiteDatabase db = getWritableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM tasks WHERE project_id = ?",
                new String[]{String.valueOf(projectId)});
        int count = 0;
        try {
            if (c.moveToFirst()) {
                count = c.getInt(0);
            }
        } finally {
            c.close();
        }
        if (count > 0) {
            return "Cannot delete: " + count + " task(s) are still assigned to this project.";
        }
        int deleted = db.delete("projects", "id = ?", new String[]{String.valueOf(projectId)});
        return deleted > 0 ? null : "Unable to delete project.";
    }

    // ==================== STAGE CRUD ====================

    public List<IdNameItem> getAllStages() {
        List<IdNameItem> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT id, name, sort_order, is_closed FROM stages ORDER BY sort_order ASC, id ASC", null);
        try {
            while (c.moveToNext()) {
                list.add(new IdNameItem(
                        c.getLong(0),
                        c.getString(1),
                        c.getInt(2),
                        c.getInt(3) == 1
                ));
            }
        } finally {
            c.close();
        }
        return list;
    }

    public long addStage(String name, boolean isClosed) {
        if (name == null || name.trim().isEmpty()) {
            return -1;
        }
        SQLiteDatabase db = getWritableDatabase();
        int nextOrder = 1;
        Cursor c = db.rawQuery("SELECT COALESCE(MAX(sort_order), 0) + 1 FROM stages", null);
        try {
            if (c.moveToFirst()) {
                nextOrder = c.getInt(0);
            }
        } finally {
            c.close();
        }
        ContentValues cv = new ContentValues();
        cv.put("name", name.trim());
        cv.put("sort_order", nextOrder);
        cv.put("is_closed", isClosed ? 1 : 0);
        return db.insert("stages", null, cv);
    }

    public boolean updateStage(long stageId, String newName, boolean isClosed) {
        if (newName == null || newName.trim().isEmpty()) {
            return false;
        }
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("name", newName.trim());
        cv.put("is_closed", isClosed ? 1 : 0);
        try {
            return db.update("stages", cv, "id = ?", new String[]{String.valueOf(stageId)}) > 0;
        } catch (Exception e) {
            return false;
        }
    }

    public String deleteStage(long stageId) {
        SQLiteDatabase db = getWritableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM tasks WHERE stage_id = ?",
                new String[]{String.valueOf(stageId)});
        int count = 0;
        try {
            if (c.moveToFirst()) {
                count = c.getInt(0);
            }
        } finally {
            c.close();
        }
        if (count > 0) {
            return "Cannot delete: " + count + " task(s) are currently in this stage.";
        }
        int deleted = db.delete("stages", "id = ?", new String[]{String.valueOf(stageId)});
        return deleted > 0 ? null : "Unable to delete stage.";
    }

    public IdNameItem getNextStage(long currentStageId) {
        List<IdNameItem> stages = getAllStages();
        if (stages.isEmpty()) {
            return null;
        }
        for (int i = 0; i < stages.size(); i++) {
            if (stages.get(i).id == currentStageId) {
                return stages.get((i + 1) % stages.size());
            }
        }
        return stages.get(0);
    }

    // ==================== TASK CRUD & QUERIES ====================

    public long addTask(long projectId, long stageId, String description, String timestamp) {
        String formattedDesc = UiHelper.formatTaskDescription(description);
        if (formattedDesc.isEmpty()) {
            return -1;
        }
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("project_id", projectId);
        cv.put("stage_id", stageId);
        cv.put("description", formattedDesc);
        cv.put("created_at", timestamp);
        cv.put("updated_at", timestamp);
        return db.insert("tasks", null, cv);
    }

    public boolean updateTask(long taskId, long projectId, long stageId, String description, String updatedAt) {
        String formattedDesc = UiHelper.formatTaskDescription(description);
        if (formattedDesc.isEmpty()) {
            return false;
        }
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("project_id", projectId);
        cv.put("stage_id", stageId);
        cv.put("description", formattedDesc);
        cv.put("updated_at", updatedAt);
        return db.update("tasks", cv, "id = ?", new String[]{String.valueOf(taskId)}) > 0;
    }

    public boolean updateTaskStage(long taskId, long stageId, String updatedAt) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("stage_id", stageId);
        cv.put("updated_at", updatedAt);
        return db.update("tasks", cv, "id = ?", new String[]{String.valueOf(taskId)}) > 0;
    }

    public boolean deleteTask(long taskId) {
        SQLiteDatabase db = getWritableDatabase();
        return db.delete("tasks", "id = ?", new String[]{String.valueOf(taskId)}) > 0;
    }

    public List<TaskItem> queryTasks(long projectIdFilter, long stageIdFilter, boolean openOnly, String keyword) {
        List<TaskItem> results = new ArrayList<>();
        StringBuilder sql = new StringBuilder();
        sql.append("SELECT t.id, t.project_id, p.name, t.stage_id, s.name, s.is_closed, ")
           .append("t.description, t.created_at, t.updated_at ")
           .append("FROM tasks t ")
           .append("INNER JOIN projects p ON t.project_id = p.id ")
           .append("INNER JOIN stages s ON t.stage_id = s.id ")
           .append("WHERE 1=1 ");

        List<String> args = new ArrayList<>();

        if (projectIdFilter > 0) {
            sql.append("AND t.project_id = ? ");
            args.add(String.valueOf(projectIdFilter));
        }
        if (stageIdFilter > 0) {
            sql.append("AND t.stage_id = ? ");
            args.add(String.valueOf(stageIdFilter));
        }
        if (openOnly) {
            sql.append("AND s.is_closed = 0 ");
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append("AND (t.description LIKE ? OR p.name LIKE ? OR s.name LIKE ?) ");
            String pattern = "%" + keyword.trim() + "%";
            args.add(pattern);
            args.add(pattern);
            args.add(pattern);
        }

        sql.append("ORDER BY t.id DESC");

        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(sql.toString(), args.toArray(new String[0]));
        try {
            while (c.moveToNext()) {
                results.add(new TaskItem(
                        c.getLong(0),
                        c.getLong(1),
                        c.getString(2),
                        c.getLong(3),
                        c.getString(4),
                        c.getInt(5) == 1,
                        c.getString(6),
                        c.getString(7),
                        c.getString(8)
                ));
            }
        } finally {
            c.close();
        }
        return results;
    }

    public List<TaskItem> getRecentTasks(int limit) {
        List<TaskItem> results = new ArrayList<>();
        String sql = "SELECT t.id, t.project_id, p.name, t.stage_id, s.name, s.is_closed, " +
                "t.description, t.created_at, t.updated_at " +
                "FROM tasks t " +
                "INNER JOIN projects p ON t.project_id = p.id " +
                "INNER JOIN stages s ON t.stage_id = s.id " +
                "ORDER BY t.id DESC LIMIT ?";

        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(sql, new String[]{String.valueOf(limit)});
        try {
            while (c.moveToNext()) {
                results.add(new TaskItem(
                        c.getLong(0),
                        c.getLong(1),
                        c.getString(2),
                        c.getLong(3),
                        c.getString(4),
                        c.getInt(5) == 1,
                        c.getString(6),
                        c.getString(7),
                        c.getString(8)
                ));
            }
        } finally {
            c.close();
        }
        return results;
    }

    public int getTotalOpenTaskCount() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM tasks t INNER JOIN stages s ON t.stage_id = s.id WHERE s.is_closed = 0",
                null
        );
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    public int getOpenTaskCountForProject(long projectId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM tasks t INNER JOIN stages s ON t.stage_id = s.id " +
                        "WHERE t.project_id = ? AND s.is_closed = 0",
                new String[]{String.valueOf(projectId)}
        );
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    // ==================== BACKUP EXPORTS ====================

    public String exportToCsv(Context context) {
        List<TaskItem> all = queryTasks(-1, -1, false, null);
        StringBuilder csv = new StringBuilder();
        csv.append("ID,Project,Stage,Status,Description,Created_At,Updated_At\n");
        for (TaskItem t : all) {
            csv.append(t.id).append(",")
               .append(escapeCsv(t.projectName)).append(",")
               .append(escapeCsv(t.stageName)).append(",")
               .append(t.isClosed ? "Closed" : "Open").append(",")
               .append(escapeCsv(t.description)).append(",")
               .append(escapeCsv(t.createdAt)).append(",")
               .append(escapeCsv(t.updatedAt)).append("\n");
        }
        byte[] data = csv.toString().getBytes(StandardCharsets.UTF_8);
        return writeExportFile(context, "ProjectTask_Backup.csv", "text/csv", data);
    }

    public String exportDatabaseCopy(Context context) {
        File dbFile = context.getDatabasePath(DB_NAME);
        if (!dbFile.exists()) {
            return "Database file not found.";
        }
        try (FileInputStream fis = new FileInputStream(dbFile)) {
            byte[] buffer = new byte[(int) dbFile.length()];
            int read = fis.read(buffer);
            if (read <= 0) {
                return "Database is empty.";
            }
            return writeExportFile(context, "ProjectTask_Copy.db", "application/octet-stream", buffer);
        } catch (Exception e) {
            return "DB export failed: " + e.getMessage();
        }
    }

    private String writeExportFile(Context context, String fileName, String mimeType, byte[] bytes) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
                values.put(MediaStore.MediaColumns.MIME_TYPE, mimeType);
                values.put(MediaStore.MediaColumns.RELATIVE_PATH,
                        Environment.DIRECTORY_DOCUMENTS + "/ProjectTask");

                Uri uri = context.getContentResolver().insert(
                        MediaStore.Files.getContentUri("external"), values);
                if (uri == null) {
                    return "Failed to create export entry.";
                }
                try (OutputStream os = context.getContentResolver().openOutputStream(uri)) {
                    if (os != null) {
                        os.write(bytes);
                    }
                }
                return "Saved to Documents/ProjectTask/" + fileName;
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_DOCUMENTS), "ProjectTask");
                if (!dir.exists() && !dir.mkdirs()) {
                    return "Could not create Documents/ProjectTask folder.";
                }
                File outFile = new File(dir, fileName);
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    fos.write(bytes);
                }
                return "Saved to " + outFile.getAbsolutePath();
            }
        } catch (Exception e) {
            return "Export error: " + e.getMessage();
        }
    }

    private String escapeCsv(String val) {
        if (val == null) {
            return "\"\"";
        }
        String escaped = val.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
