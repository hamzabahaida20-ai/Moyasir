package ma.juris.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

/** قاعدة البيانات القانونية (legal.db): منفصلة تماماً عن بيانات المستخدم، ويمكن استبدال محتواها بالتحديث. */

@Entity(tableName = "laws")
data class LawEntity(
    @PrimaryKey val id: String,
    val title: String,
    val shortName: String,
    val articleLabel: String,
    val sortOrder: Int,
    val officialNumber: String = "",
    val issueDate: String = "",
    val publicationDate: String = "",
    val effectiveDate: String = "",
    val amendments: String = "",
    val source: String = "",
    val sourceUrl: String = "",
    val lastVerified: String = "",
    val version: String = "",
    val isSample: Boolean = false,
    val articleCount: Int = 0,
)

@Entity(
    tableName = "articles",
    indices = [Index(value = ["lawId", "ordinal"]), Index(value = ["lawId", "numberKey"])],
)
data class ArticleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lawId: String,
    val ordinal: Int,
    val number: String,
    val numberKey: String,
    val heading: String,
    val text: String,
    val searchText: String,
)

data class ArticleHead(
    val id: Long,
    val ordinal: Int,
    val number: String,
    val numberKey: String,
    val heading: String,
    /** أول الكلمات من نص المادة لعرضها في قائمة المواد */
    val preview: String = "",
)

/** صف بحث خفيف: بلا نص المادة الكامل، لتقليل الذاكرة والنسخ من مؤشر قاعدة البيانات. */
data class SearchRow(
    val id: Long,
    val lawId: String,
    val ordinal: Int,
    val number: String,
    val searchText: String,
)

data class TextRow(val id: Long, val text: String)

@Entity(tableName = "questions", indices = [Index(value = ["lawId"])])
data class QuestionEntity(
    @PrimaryKey val id: String,
    val lawId: String,
    val articleNumber: String,
    val stem: String,
    val optionsJson: String,
    val correctJson: String,
    val explanation: String,
)

@Entity(tableName = "updates")
data class UpdateItemEntity(
    @PrimaryKey val id: String,
    val lawId: String,
    val title: String,
    val summary: String,
    /** نافذ | مشروع قانون | نقاش عمومي | اجتهاد قضائي */
    val status: String,
    val sourceName: String,
    val sourceUrl: String,
    val date: String,
)

@Dao
interface LawDao {
    @Query("SELECT * FROM laws ORDER BY sortOrder, title")
    fun observeLaws(): Flow<List<LawEntity>>

    @Query("SELECT * FROM laws ORDER BY sortOrder, title")
    suspend fun getLaws(): List<LawEntity>

    @Query("SELECT * FROM laws WHERE id = :id")
    suspend fun getLaw(id: String): LawEntity?

    @Query("SELECT * FROM laws WHERE id = :id")
    fun observeLaw(id: String): Flow<LawEntity?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLawsIgnore(laws: List<LawEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLaw(law: LawEntity)

    @Query("DELETE FROM laws WHERE id = :id")
    suspend fun deleteLaw(id: String)

    @Query("UPDATE laws SET articleCount = :n WHERE id = :id")
    suspend fun setCount(id: String, n: Int)
}

@Dao
interface ArticleDao {
    @Query("SELECT * FROM articles WHERE lawId = :lawId ORDER BY ordinal")
    suspend fun getArticles(lawId: String): List<ArticleEntity>

    @Query("SELECT number FROM articles WHERE lawId = :lawId ORDER BY ordinal")
    suspend fun numbers(lawId: String): List<String>

    @Query("SELECT id, ordinal, number, numberKey, heading, replace(substr(text, 1, 100), char(10), ' ') AS preview FROM articles WHERE lawId = :lawId ORDER BY ordinal")
    fun observeHeads(lawId: String): Flow<List<ArticleHead>>

    @Query("SELECT * FROM articles WHERE lawId = :lawId AND numberKey = :key LIMIT 1")
    suspend fun getByKey(lawId: String, key: String): ArticleEntity?

    @Query(
        "SELECT * FROM articles WHERE (:lawId = '' OR lawId = :lawId) " +
            "AND (numberKey = :key OR numberKey LIKE :key || ' %') ORDER BY lawId, ordinal LIMIT 100"
    )
    suspend fun searchNumber(lawId: String, key: String): List<ArticleEntity>

    /** مادة واحدة بحسب موضعها (يستعملها القارئ لتحميل الصفحة الظاهرة فقط بدل القانون كله). */
    @Query("SELECT * FROM articles WHERE lawId = :lawId AND ordinal = :ordinal LIMIT 1")
    suspend fun getByOrdinal(lawId: String, ordinal: Int): ArticleEntity?

    /** رؤوس المواد (بلا النص الكامل) دفعة واحدة. */
    @Query("SELECT id, ordinal, number, numberKey, heading, replace(substr(text, 1, 100), char(10), ' ') AS preview FROM articles WHERE lawId = :lawId ORDER BY ordinal")
    suspend fun getHeads(lawId: String): List<ArticleHead>

    @RawQuery
    suspend fun searchRows(query: SupportSQLiteQuery): List<SearchRow>

    @RawQuery
    suspend fun textRows(query: SupportSQLiteQuery): List<TextRow>

    @RawQuery
    suspend fun searchRaw(query: SupportSQLiteQuery): List<ArticleEntity>

    @Query("DELETE FROM articles WHERE lawId = :lawId")
    suspend fun deleteByLaw(lawId: String)

    @Insert
    suspend fun insertAll(list: List<ArticleEntity>)
}

@Dao
interface QuestionDao {
    @Query("SELECT * FROM questions WHERE (:lawId = 'all' OR lawId = :lawId)")
    suspend fun forLaw(lawId: String): List<QuestionEntity>

    @Query("DELETE FROM questions WHERE lawId = :lawId")
    suspend fun deleteByLaw(lawId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<QuestionEntity>)
}

@Dao
interface UpdateDao {
    @Query("SELECT * FROM updates ORDER BY date DESC")
    fun observeAll(): Flow<List<UpdateItemEntity>>

    @Query("DELETE FROM updates")
    suspend fun clear()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<UpdateItemEntity>)
}

@Database(
    entities = [LawEntity::class, ArticleEntity::class, QuestionEntity::class, UpdateItemEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class LegalDatabase : RoomDatabase() {
    abstract fun laws(): LawDao
    abstract fun articles(): ArticleDao
    abstract fun questions(): QuestionDao
    abstract fun updates(): UpdateDao
}
