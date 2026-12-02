package must.kdroiders.hustlehub.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import must.kdroiders.hustlehub.ui.features.bookmarks.data.local.dao.BookmarkDao
import must.kdroiders.hustlehub.ui.features.bookmarks.data.local.entity.BookmarkEntity
import must.kdroiders.hustlehub.ui.features.chat.data.local.dao.ConversationDao
import must.kdroiders.hustlehub.ui.features.chat.data.local.dao.MessageDao
import must.kdroiders.hustlehub.ui.features.chat.data.local.entity.ConversationEntity
import must.kdroiders.hustlehub.ui.features.chat.data.local.entity.MessageEntity
import must.kdroiders.hustlehub.ui.features.map.data.local.dao.MapPinDao
import must.kdroiders.hustlehub.ui.features.map.data.local.entity.MapPinEntity
import must.kdroiders.hustlehub.ui.features.miniapp.data.local.dao.MiniAppDao
import must.kdroiders.hustlehub.ui.features.miniapp.data.local.entity.MiniAppLocalEntity
import must.kdroiders.hustlehub.ui.features.notification.data.local.dao.NotificationDao
import must.kdroiders.hustlehub.ui.features.notification.data.local.entity.NotificationEntity
import must.kdroiders.hustlehub.ui.features.profile.data.local.dao.UserDao
import must.kdroiders.hustlehub.ui.features.profile.data.local.entity.UserEntity
import must.kdroiders.hustlehub.ui.features.service.data.local.dao.ReviewDao
import must.kdroiders.hustlehub.ui.features.service.data.local.dao.ServiceDao
import must.kdroiders.hustlehub.ui.features.service.data.local.entity.ReviewEntity
import must.kdroiders.hustlehub.ui.features.service.data.local.entity.ServiceEntity

@Database(
    entities = [
        ServiceEntity::class,
        ConversationEntity::class,
        MessageEntity::class,
        UserEntity::class,
        NotificationEntity::class,
        ReviewEntity::class,
        MapPinEntity::class,
        BookmarkEntity::class,
        MiniAppLocalEntity::class,
    ],
    version = 13,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun serviceDao(): ServiceDao

    abstract fun conversationDao(): ConversationDao

    abstract fun messageDao(): MessageDao

    abstract fun userDao(): UserDao

    abstract fun notificationDao(): NotificationDao

    abstract fun reviewDao(): ReviewDao

    abstract fun mapPinDao(): MapPinDao

    abstract fun bookmarkDao(): BookmarkDao

    abstract fun miniAppDao(): MiniAppDao

    companion object {
        val MIGRATION_4_5 =
            object : Migration(4, 5) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE messages ADD COLUMN isEncrypted INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("ALTER TABLE messages ADD COLUMN iv TEXT DEFAULT NULL")
                    db.execSQL("ALTER TABLE messages ADD COLUMN authTag TEXT DEFAULT NULL")
                }
            }

        val MIGRATION_5_6 =
            object : Migration(5, 6) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `users` (
                            `id` TEXT NOT NULL,
                            `uuid` TEXT NOT NULL,
                            `name` TEXT NOT NULL,
                            `email` TEXT NOT NULL,
                            `role` TEXT NOT NULL,
                            `profilePhotoUrl` TEXT NOT NULL,
                            `bio` TEXT,
                            `phone` TEXT,
                            `rating` REAL NOT NULL,
                            `reviewCount` INTEGER NOT NULL,
                            `isVerifiedPro` INTEGER NOT NULL,
                            `allowCalls` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent(),
                    )

                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `notifications` (
                            `id` TEXT NOT NULL,
                            `userId` TEXT NOT NULL,
                            `type` TEXT NOT NULL,
                            `title` TEXT NOT NULL,
                            `body` TEXT NOT NULL,
                            `dataJson` TEXT,
                            `isRead` INTEGER NOT NULL,
                            `sentAt` TEXT NOT NULL,
                            `cachedAt` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent(),
                    )

                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `reviews` (
                            `id` TEXT NOT NULL,
                            `serviceId` TEXT NOT NULL,
                            `providerId` TEXT NOT NULL,
                            `customerId` TEXT NOT NULL,
                            `customerName` TEXT NOT NULL,
                            `customerAvatarUrl` TEXT NOT NULL,
                            `rating` INTEGER NOT NULL,
                            `comment` TEXT,
                            `isAnonymous` INTEGER NOT NULL,
                            `createdAt` INTEGER NOT NULL,
                            `cachedAt` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent(),
                    )

                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `map_pins` (
                            `serviceId` TEXT NOT NULL,
                            `providerId` TEXT NOT NULL,
                            `providerName` TEXT NOT NULL,
                            `providerPhotoUrl` TEXT,
                            `serviceTitle` TEXT NOT NULL,
                            `category` TEXT NOT NULL,
                            `availability` TEXT NOT NULL,
                            `averageRating` REAL NOT NULL,
                            `lat` REAL NOT NULL,
                            `lng` REAL NOT NULL,
                            `distanceMeters` REAL,
                            `cachedAt` INTEGER NOT NULL,
                            PRIMARY KEY(`serviceId`)
                        )
                        """.trimIndent(),
                    )
                }
            }

        val MIGRATION_6_7 =
            object : Migration(6, 7) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE conversations ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
                }
            }

        val MIGRATION_7_8 =
            object : Migration(7, 8) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `bookmarks` (
                            `serviceId` TEXT NOT NULL,
                            `title` TEXT NOT NULL,
                            `category` TEXT NOT NULL,
                            `priceRange` TEXT NOT NULL,
                            `rating` REAL NOT NULL,
                            `imageUrl` TEXT,
                            `bookmarkedAt` INTEGER NOT NULL,
                            PRIMARY KEY(`serviceId`)
                        )
                        """.trimIndent(),
                    )
                }
            }
        val MIGRATION_8_9 =
            object : Migration(8, 9) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE reviews ADD COLUMN isVerified INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("ALTER TABLE reviews ADD COLUMN providerReply TEXT DEFAULT NULL")
                    db.execSQL("ALTER TABLE reviews ADD COLUMN providerRepliedAt INTEGER DEFAULT NULL")
                }
            }
        val MIGRATION_9_10 =
            object : Migration(9, 10) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE reviews ADD COLUMN updatedAt INTEGER DEFAULT NULL")
                }
            }
        val MIGRATION_10_11 =
            object : Migration(10, 11) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE cached_services ADD COLUMN providerIsVerifiedPro INTEGER NOT NULL DEFAULT 0")
                }
            }
        val MIGRATION_11_12 =
            object : Migration(11, 12) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE map_pins ADD COLUMN isPro INTEGER NOT NULL DEFAULT 0")
                }
            }
        val MIGRATION_12_13 =
            object : Migration(12, 13) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `mini_apps` (
                            `appId` TEXT NOT NULL,
                            `title` TEXT NOT NULL,
                            `description` TEXT NOT NULL,
                            `entryUrl` TEXT NOT NULL,
                            `iconUrl` TEXT,
                            `coverPhotoUrl` TEXT,
                            `category` TEXT NOT NULL,
                            `status` TEXT NOT NULL,
                            `createdAt` TEXT NOT NULL,
                            PRIMARY KEY(`appId`)
                        )
                        """.trimIndent(),
                    )
                }
            }
    }
}
