---
name: database
description: >
  The local SQLite database of Messages⁻: where the version lives, how
  to add a migration, what must survive an update, backup and restore. Read
  before changing a table, a column or the backup.
---

# Database

- Raw `SQLiteOpenHelper` in `data/Db.kt`; `DB_VERSION` is in `data/Repository.kt`.
- `onCreate` builds the current schema; `onUpgrade` walks every step with `if (oldVersion < N)`. Both must end in the same schema: a new column goes into the `CREATE TABLE` and into its upgrade step (guard with `hasColumn` when a step can meet a database that already has it).
- Never a destructive migration. Messages, settings, rules and blocked numbers survive every update. A removed feature's data is cleaned up in a step that says why (see v37, and v42's `dropUnusedSchema`: the `conversation_notifications` table, the starred index, unread `participants` columns and rows, `sender_cleanup.skip_trash`).
- SQLite can't drop a column of a table other tables point at with a foreign key: `conversations.category` and `messages.starred` stay, unused. Leave them alone.
- Current version: 43.
- Never change a version a build already took to the user's phone: raise it again.
- Every new version comes with a JUnit test of its step or of the pure logic it relies on, and the SQL is checked once against a real SQLite (`python3 -c 'import sqlite3 …'` is enough).
- Repository work runs on the single `dbExecutor` (`runOnIo`, `runOnIoAsync`); `runOnIo` runs inline when already on it. Call `notifyChanged()` after a write so lists and widgets refresh.
- Backup and restore (`Repository` restore, `BackupSchema`) copy every user table. A new table or column must be read from a backup that has it and defaulted for an older backup (`backupHasTable`, `backupHasColumn`).
- **Archived cleanup messages are trashed rows:** `deleted_at > 0` with `cleanup_archived = 1` (v38). Every "hide trashed" query hides them for free. `FolderRows.TRASHED_WHERE` keeps them out of Trash, `ARCHIVED_SELECT` shows them under **Archive > Messages**, and `RetentionPolicy` never empties them. Restoring a message (`setMessageDeleted`) and a backup restore reset `cleanup_archived` to 0.
