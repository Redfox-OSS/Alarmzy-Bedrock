package dev.redfox.alarmzy.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dev.redfox.alarmzy.data.local.converter.Converters
import dev.redfox.alarmzy.data.local.dao.AlarmDao
import dev.redfox.alarmzy.data.local.dao.GroupDao
import dev.redfox.alarmzy.data.local.entity.AlarmEntity
import dev.redfox.alarmzy.data.local.entity.GroupEntity

@Database(
    entities = [AlarmEntity::class, GroupEntity::class],
    version = 5,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AlarmzyDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
    abstract fun groupDao(): GroupDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `groups` ADD COLUMN `color` TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `groups` ADD COLUMN `icon` TEXT DEFAULT NULL")
            }
        }

        /** Group-specific ringtone. Existing groups get NULL = keep following Settings. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `groups` ADD COLUMN `ringtoneUri` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `groups` ADD COLUMN `ringtoneName` TEXT DEFAULT NULL")
            }
        }

        /** Alarms for one chosen date. Existing alarms get NULL = no date. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `alarms` ADD COLUMN `date` TEXT DEFAULT NULL")
            }
        }
    }
}
