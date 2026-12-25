![ProjectTask — Offline SQLite Bug & Feature Tracker](assets/github-banner.jpg)

# ProjectTask

**Offline-first Android bug and feature tracker built in pure Java, XML, and SQLite — with zero external dependencies.**

ProjectTask (`com.jwilke.projecttask`) was built to ditch paper notes during live Android app testing. Full task managers add too much setup and clutter when you just need to log a bug, tag the project and stage, and keep testing.

---

## Features

- **Fast Task Capture (`MainActivity`)**: Auto-timestamps every entry (`YYYY-MM-DD HH:mm:ss`), displays live open-task counts (total and per-project), and persists your last-selected **Project** and **Stage** via `SharedPreferences`.
- **Voice Dictation & Grammar Cleanup**: Built-in speech-to-text input (`RecognizerIntent`) paired with `UiHelper.formatTaskDescription()` to normalize spacing, capitalize standalone `i`, restore common contractions, fix `a`/`an`, deduplicate repeated words, and ensure terminal punctuation while preserving camelCase identifiers and file extensions (`.java`, `.xml`, `.db`, `.csv`).
- **100% Dynamic Projects & Stages**: Add, rename, mark stages as **Closed / Done**, or delete unused entries directly from `+` and `⚙` buttons next to each dropdown. Foreign-key constraints (`ON DELETE RESTRICT`) prevent accidental deletion of active projects or stages.
- **Multi-Filter Search & Update (`TaskBrowserActivity`)**: Filter simultaneously by **Keyword**, **Project**, **Stage**, and **Open Tasks Only**. Tap any **Stage Badge** (`↻`) to advance a task to the next stage in one tap, or tap the card to edit the description, reassign the project/stage, or delete it.
- **One-Tap Backups**: Export `ProjectTask_Backup.csv` or `ProjectTask_Copy.db` directly to `Documents/ProjectTask/` using Android Scoped Storage (`MediaStore.Files`) with no extra storage permissions required.
- **Android 15+ Ready (`targetSdk 36`)**: Handles edge-to-edge system bar insets cleanly via `UiHelper.applySystemBarInsets()` using `OnApplyWindowInsetsListener`.

---

## Architecture & Source Map

| Component | Path | Responsibility |
|---|---|---|
| **Manifest** | `app/src/main/AndroidManifest.xml` | Declares `com.jwilke.projecttask`, `Theme.Material.Light.NoActionBar`, `MainActivity`, and `TaskBrowserActivity`. |
| **MainActivity** | `app/src/main/java/com/jwilke/projecttask/MainActivity.java` | Task capture UI, 1-second live clock handler, dynamic Project/Stage CRUD dialogs, voice dictation, and 6-row recent feed. |
| **TaskBrowserActivity** | `app/src/main/java/com/jwilke/projecttask/TaskBrowserActivity.java` | Multi-criteria search/filter controller, 1-tap stage cycler, task edit/delete dialog, and CSV/DB export triggers. |
| **DatabaseHelper** | `app/src/main/java/com/jwilke/projecttask/DatabaseHelper.java` | `SQLiteOpenHelper` managing `project_task.db` (v1), `PRAGMA foreign_keys = ON`, seed data, parameterized `INNER JOIN` queries, and `MediaStore` exports. |
| **TaskItem** | `app/src/main/java/com/jwilke/projecttask/TaskItem.java` | Data model representing a joined task, project, and stage record. |
| **UiHelper** | `app/src/main/java/com/jwilke/projecttask/UiHelper.java` | Programmatic `GradientDrawable` cards/pills, semantic/hash stage badge colors, system bar inset listener, and `formatTaskDescription()`. |
| **Layouts** | `app/src/main/res/layout/` | `activity_main.xml`, `activity_task_browser.xml`, and `item_task.xml`. |

---

## SQLite Database Schema (`project_task.db`, v1)

Foreign-key enforcement is enabled on every connection in `DatabaseHelper.onConfigure()`.

```sql
CREATE TABLE projects (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL UNIQUE COLLATE NOCASE,
    created_at TEXT NOT NULL
);

CREATE TABLE stages (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL UNIQUE COLLATE NOCASE,
    sort_order INTEGER NOT NULL DEFAULT 0,
    is_closed INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE tasks (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    project_id INTEGER NOT NULL,
    stage_id INTEGER NOT NULL,
    description TEXT NOT NULL,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    FOREIGN KEY(project_id) REFERENCES projects(id) ON DELETE RESTRICT,
    FOREIGN KEY(stage_id) REFERENCES stages(id) ON DELETE RESTRICT
);
```

**Default Seed Data (on first launch):**
- **Projects:** `Stuffatory`, `CookieJar`, `Pocket Workstation`, `Eternal Light`
- **Stages:** `Idea / Feature` (open), `Bug / Fix` (open), `In Progress` (open), `Testing` (open), `Done` (`is_closed = 1`)

---

## CodeAssist Setup

ProjectTask is structured for frictionless copy-and-paste assembly inside **CodeAssist** on Android:

1. Create a new **Empty Activity (Java)** project with package name `com.jwilke.projecttask`.
2. Replace `app/src/main/AndroidManifest.xml` with the ProjectTask manifest.
3. Add `UiHelper.java`, `TaskItem.java`, `DatabaseHelper.java`, `MainActivity.java`, and `TaskBrowserActivity.java` under `app/src/main/java/com/jwilke/projecttask/`.
4. Add `activity_main.xml`, `activity_task_browser.xml`, and `item_task.xml` under `app/src/main/res/layout/`.
5. Run **Clean Project** once so `R.id` indexes all layout IDs before building and running.

---

## Author

**Jeffrey A. Wilke** — [@codemagi400](https://github.com/codemagi400)