package io.github.eightbrows.appwatch.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * データベースの移行（版 1 → 今の版）を確かめる。版 1 は最初の正式版（20261116-R04）の形。
 *
 * 版 1 のデータベースは、リポジトリの app/schemas の 1.json（テストの資料に入る）に書かれた作り方の通りに作り、行を入れる。
 * それを今のアプリと同じ作り方（Room）で開くと、Room が移行（AutoMigration）を行い、
 * 開く時に表の形が今の版と同じかを確かめる（違えば例外で落ちる）。その後、中身が残ることと、足した列の初期値を見る。
 *
 * 注：Room の移行のテスト用の部品（room-testing の MigrationTestHelper）は、アプリが使っている kotlinx-serialization の版
 * （1.7.3）と、その部品が必要とする版（1.8.1）が合わずに動かないため、使っていない（ステップ35のレポートで相談）。
 */
@RunWith(AndroidJUnit4::class)
class MigrationInstrumentedTest {

    private val dbName = "migration-test.db"
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setUp() {
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    /** app/schemas の JSON（版 [version]）に書かれた作り方で、空のデータベースを作る。 */
    private fun createFromSchema(version: Int): SQLiteDatabase {
        val text = InstrumentationRegistry.getInstrumentation().context.assets
            .open("io.github.eightbrows.appwatch.data.db.AppWatchDatabase/$version.json")
            .bufferedReader().use { it.readText() }
        val database = JSONObject(text).getJSONObject("database")
        val db = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(dbName), null)
        val entities = database.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val table = entity.getString("tableName")
            db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
            val indices = entity.optJSONArray("indices") ?: continue
            for (j in 0 until indices.length()) {
                db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
        }
        // Room が版を見分けるための表（版 1 の印）
        val setup = database.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
        db.version = version
        return db
    }

    @Test
    fun 版1から今の版に移行しても記録が残る() {
        createFromSchema(1).apply {
            execSQL(
                "INSERT INTO dataset (id, name, kind, device_id, device_model, os_version, sdk_int, app_version, created_at) " +
                    "VALUES ('local-1', 'Pixel', 'LOCAL', 'local-1', 'Pixel', '14', 34, '20261116-R04', 1000)",
            )
            execSQL(
                "INSERT INTO baseline_app (dataset_id, package_name, captured_at, name, version_name, version_code, kind, source, " +
                    "installer_package, initiating_package, is_enabled, warnings, signer_sha256, first_install_time, last_update_time) " +
                    "VALUES ('local-1', 'com.example.a', 1000, 'A', '1.0', 1, 'USER_INSTALLED', 'GOOGLE_PLAY', " +
                    "'com.android.vending', NULL, 1, '', 'aa', 500, 600)",
            )
            execSQL(
                "INSERT INTO app_current (dataset_id, package_name, name, version_name, version_code, kind, source, installer_package, " +
                    "initiating_package, is_enabled, warnings, signer_sha256, first_install_time, last_update_time, is_present, " +
                    "first_seen_at, added_at, removed_at, reinstalled_at, signature_changed_at, updated_at) " +
                    "VALUES ('local-1', 'com.example.a', 'A', '1.0', 1, 'USER_INSTALLED', 'GOOGLE_PLAY', 'com.android.vending', NULL, " +
                    "1, '', 'aa', 500, 600, 0, 1000, NULL, 2000, NULL, NULL, 2000)",
            )
            execSQL(
                "INSERT INTO app_event (dataset_id, occurred_at, type, package_name, name, version_name, version_code, " +
                    "old_version_name, old_version_code, source, is_reinstall, old_status, new_status, reason, old_admin_memo, " +
                    "new_admin_memo, old_reinstalled_at, old_signature_changed_at, old_pre_registered, old_provisional_name, " +
                    "new_provisional_name, operation_id) " +
                    "VALUES ('local-1', 2000, 'REMOVED', 'com.example.a', 'A', '1.0', 1, NULL, NULL, 'GOOGLE_PLAY', 0, NULL, NULL, " +
                    "NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL)",
            )
            execSQL(
                "INSERT INTO app_policy (dataset_id, package_name, review_status, admin_memo, is_pre_registered, provisional_name, " +
                    "status_reason, updated_at) VALUES ('local-1', 'com.example.a', 'CAUTION', 'メモ', 0, NULL, 'ADMIN', 1500)",
            )
            execSQL("INSERT INTO scan_daily (dataset_id, date, count, last_at) VALUES ('local-1', '2026-11-16', 3, 2000)")
            close()
        }

        // 今のアプリと同じ作り方で開く（移行と、表の形の確かめが走る）
        val room = Room.databaseBuilder(context, AppWatchDatabase::class.java, dbName).build()
        val db = room.openHelper.writableDatabase
        try {
            assertEquals(CURRENT_VERSION, db.version)
            fun count(table: String): Int = db.query("SELECT COUNT(*) FROM $table").use { it.moveToFirst(); it.getInt(0) }
            listOf("dataset", "baseline_app", "app_current", "app_event", "app_policy", "scan_daily").forEach { table ->
                assertEquals(table, 1, count(table))
            }
            db.query("SELECT name, removed_at, quick_removed, removed_from FROM app_current WHERE package_name = 'com.example.a'").use { c ->
                c.moveToFirst()
                assertEquals("A", c.getString(0))
                assertEquals(2000L, c.getLong(1))
                // 足した列：入れてすぐ消したではない（0）、幅はなし
                assertEquals(0, c.getInt(2))
                assertTrue(c.isNull(3))
            }
            db.query("SELECT type, occurred_at, occurred_from FROM app_event").use { c ->
                c.moveToFirst()
                assertEquals("REMOVED", c.getString(0))
                assertEquals(2000L, c.getLong(1))
                assertTrue(c.isNull(2))
            }
            db.query("SELECT review_status, admin_memo FROM app_policy").use { c ->
                c.moveToFirst()
                assertEquals("CAUTION", c.getString(0))
                assertEquals("メモ", c.getString(1))
            }
        } finally {
            room.close()
        }
    }

    @Test
    fun 知らない変化の種類を読んでも落ちず_その他として読む() {
        createFromSchema(1).apply {
            execSQL(
                "INSERT INTO dataset (id, name, kind, device_id, device_model, os_version, sdk_int, app_version, created_at) " +
                    "VALUES ('local-1', 'Pixel', 'LOCAL', 'local-1', 'Pixel', '14', 34, 'x', 1000)",
            )
            execSQL(
                "INSERT INTO app_event (dataset_id, occurred_at, type, package_name, name, is_reinstall, reason) " +
                    "VALUES ('local-1', 2000, 'FUTURE_TYPE', 'com.example.a', 'A', 0, 'FUTURE_REASON')",
            )
            close()
        }
        val room = Room.databaseBuilder(context, AppWatchDatabase::class.java, dbName).build()
        try {
            val events = kotlinx.coroutines.runBlocking { room.appRecordDao().observeEventsFor("local-1", "com.example.a").first() }
            assertEquals(io.github.eightbrows.appwatch.data.record.ChangeType.UNKNOWN, events.single().type)
            assertEquals(null, events.single().reason)
        } finally {
            room.close()
        }
    }

    private companion object {
        /** 今のデータベースの版（AppWatchDatabase の version と同じ） */
        const val CURRENT_VERSION = 2
    }
}
