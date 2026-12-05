package io.github.eightbrows.appwatch.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import io.github.eightbrows.appwatch.data.record.ChangeType
import io.github.eightbrows.appwatch.data.record.StatusChangeReason
import io.github.eightbrows.appwatch.model.AppWarning

/**
 * アプリのデータベース（仕様書『ファイルとデータの決まり』）。
 * スキーマは app/schemas に JSON で書き出す（版ごとの JSON をリポジトリに入れる）。
 * 表を変えるときはバージョンを上げ、移行を書くこと。列や表を足すだけなら AutoMigration でよい。
 * 記録を消して作り直す動き（fallbackToDestructiveMigration など）は使わない（記録を残すため）。
 * 移行は端末上のテスト（MigrationTestHelper）で確かめる。
 *
 * 版の歴史：
 * - 1：最初の正式版（20261116-R04）
 * - 2：入れてすぐ消したアプリ（app_current.quick_removed・removed_from、app_event.occurred_from）を足した
 */
@Database(
    entities = [
        DatasetEntity::class,
        BaselineAppEntity::class,
        AppCurrentEntity::class,
        AppEventEntity::class,
        AppPolicyEntity::class,
        ScanDailyEntity::class,
    ],
    version = 2,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
    ],
)
@TypeConverters(Converters::class)
abstract class AppWatchDatabase : RoomDatabase() {
    abstract fun datasetDao(): DatasetDao
    abstract fun appRecordDao(): AppRecordDao
    abstract fun policyDao(): PolicyDao
    abstract fun scanDailyDao(): ScanDailyDao
    abstract fun transferDao(): TransferDao

    companion object {
        const val FILE_NAME = "appwatch.db"

        fun create(context: Context): AppWatchDatabase =
            Room.databaseBuilder(context.applicationContext, AppWatchDatabase::class.java, FILE_NAME).build()
    }
}

/** 列挙型以外で、そのまま保存できない型の変換。 */
class Converters {
    @TypeConverter
    fun warningsToString(warnings: Set<AppWarning>): String = warnings.map { it.name }.sorted().joinToString(",")

    @TypeConverter
    fun stringToWarnings(value: String): Set<AppWarning> =
        value.split(',').filter { it.isNotBlank() }
            .mapNotNullTo(LinkedHashSet()) { name -> AppWarning.entries.firstOrNull { it.name == name } }

    @TypeConverter
    fun stringListToString(values: List<String>): String = values.joinToString(",")

    @TypeConverter
    fun stringToStringList(value: String): List<String> = value.split(',').filter { it.isNotBlank() }

    // 変化の種類と理由は、知らない値（新しい版のアプリが書いたもの）を読んでも落ちないようにする。
    // 種類は「その他の変化」（UNKNOWN）、理由は「なし」として読む。

    @TypeConverter
    fun changeTypeToString(type: ChangeType): String = type.name

    @TypeConverter
    fun stringToChangeType(value: String): ChangeType = ChangeType.fromName(value)

    @TypeConverter
    fun reasonToString(reason: StatusChangeReason?): String? = reason?.name

    @TypeConverter
    fun stringToReason(value: String?): StatusChangeReason? = StatusChangeReason.entries.firstOrNull { it.name == value }
}
