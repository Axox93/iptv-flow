package com.iptvflow.app

import androidx.room.*
import androidx.paging.PagingSource
import kotlinx.coroutines.flow.Flow

@Dao interface FlowDao {
    @Query("SELECT * FROM Account ORDER BY name") fun accounts(): Flow<List<Account>>
    @Query("SELECT * FROM Account") suspend fun accountList(): List<Account>
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun putAccount(value: Account)
    @Query("DELETE FROM Account WHERE id=:id") suspend fun deleteAccount(id: String)
    @Query("SELECT * FROM `Group` WHERE account=:a AND kind=:k") suspend fun groups(a: String, k: String): List<Group>
    @Query("SELECT g.id, COALESCE(p.alias,g.name) AS name, g.name AS original, g.visible, COALESCE(p.`rank`,0) AS `rank`, COALESCE(p.pinned,0) AS pinned FROM `Group` g LEFT JOIN GroupPref p ON p.account=g.account AND p.kind=g.kind AND p.id=g.id WHERE g.account=:a AND g.kind=:k ORDER BY pinned DESC, `rank`, name COLLATE NOCASE") fun groupRows(a: String, k: String): Flow<List<GroupRow>>
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun putGroups(values: List<Group>)
    @Query("DELETE FROM `Group` WHERE account=:a AND kind=:k") suspend fun deleteGroups(a: String,k: String)
    @Query("DELETE FROM `Group` WHERE account=:a AND kind=:k AND id IN (:ids)") suspend fun deleteGroupIds(a: String,k: String,ids: List<String>)
    @Query("SELECT * FROM GroupPref WHERE account=:a AND kind=:k") suspend fun prefs(a: String,k: String): List<GroupPref>
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun putPref(value: GroupPref)
    @Query("SELECT * FROM GroupRule WHERE account=:a AND kind=:k LIMIT 1") suspend fun rule(a: String,k: String): GroupRule?
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun putRule(value: GroupRule)
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun putContent(values: List<Content>)
    @Query("DELETE FROM Content WHERE account=:a AND kind=:k") suspend fun deleteContent(a: String,k: String)
    @Query("SELECT * FROM Content WHERE account=:a AND kind=:k") suspend fun catalog(a: String,k: String): List<Content>
    @Query("DELETE FROM Content WHERE account=:a AND kind=:k AND id IN (:ids)") suspend fun deleteContentIds(a: String,k: String,ids: List<String>)
    @Query("SELECT c.* FROM Content c JOIN `Group` g ON c.account=g.account AND c.kind=g.kind AND c.category=g.id WHERE c.account=:a AND c.kind=:k AND g.visible=1 AND (:category='' OR c.category=:category) AND (:query='' OR c.title LIKE '%' || :query || '%' ESCAPE '\\') ORDER BY CASE WHEN :sort='alpha' THEN c.title END COLLATE NOCASE ASC, CASE WHEN :sort='year' THEN c.year WHEN :sort='rating' THEN c.rating ELSE c.added END DESC, c.id") fun page(a: String,k: String,category: String,query: String,sort: String): PagingSource<Int,Content>
    @Query("SELECT c.* FROM Content c JOIN `Group` g ON c.account=g.account AND c.kind=g.kind AND c.category=g.id WHERE c.account=:a AND g.visible=1 AND c.title LIKE '%' || :q || '%' ESCAPE '\\' ORDER BY c.title LIMIT 150") suspend fun search(a: String,q: String): List<Content>
    @Query("SELECT c.* FROM Content c JOIN content_search s ON s.key=c.account || ':' || c.kind || ':' || c.id JOIN search_fts f ON f.rowid=s.rowid JOIN `Group` g ON g.account=c.account AND g.kind=c.kind AND g.id=c.category WHERE c.account=:a AND g.visible=1 AND f.title MATCH :q LIMIT 150") suspend fun indexedSearch(a: String,q: String): List<Content>
    @Query("SELECT * FROM Content WHERE account=:a AND kind=:k AND id=:id LIMIT 1") suspend fun content(a: String,k: String,id: String): Content?
    @Query("SELECT * FROM Content WHERE account=:a AND kind='TV' AND category=:g ORDER BY title") suspend fun channels(a: String,g: String): List<Content>
    @Query("DELETE FROM content_search WHERE `key` LIKE :prefix || '%' ESCAPE '\\'") suspend fun clearIndex(prefix: String)
    @Insert suspend fun putSearch(values: List<ContentSearch>)
    @Query("DELETE FROM content_search WHERE `key` IN (:keys)") suspend fun deleteSearchKeys(keys: List<String>)
    @Query("SELECT w.* FROM Watch w JOIN `Group` g ON g.account=w.account AND g.kind=w.kind AND g.id=w.category WHERE w.account=:a AND g.visible=1 ORDER BY w.time DESC") fun watches(a: String): Flow<List<Watch>>
    @Query("SELECT * FROM Watch WHERE account=:a AND kind=:k AND id=:id LIMIT 1") suspend fun watch(a: String,k: String,id: String): Watch?
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun putWatch(value: Watch)
    @Query("UPDATE Watch SET time=0, position=0, duration=0, watched=0, episode='', episodeTitle='' WHERE account=:a AND (:id='' OR id=:id) AND (:k='' OR kind=:k)") suspend fun clearHistory(a: String,id: String="",k: String="")
    @Query("DELETE FROM EpisodeProgress WHERE account=:a AND (:id='' OR series=:id)") suspend fun clearEpisodes(a: String,id: String="")
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun putEpisode(value: EpisodeProgress)
    @Query("SELECT * FROM EpisodeProgress WHERE account=:a AND series=:s") fun episodes(a: String,s: String): Flow<List<EpisodeProgress>>
    @Query("DELETE FROM GroupPref WHERE account=:a") suspend fun deletePrefs(a: String)
    @Query("DELETE FROM GroupRule WHERE account=:a") suspend fun deleteRules(a: String)
    @Query("DELETE FROM Watch WHERE account=:a") suspend fun deleteWatches(a: String)
}
@Database(entities=[Account::class,Group::class,GroupPref::class,GroupRule::class,Content::class,Watch::class,EpisodeProgress::class,ContentSearch::class,SearchFts::class],version=1,exportSchema=false)
abstract class FlowDatabase: RoomDatabase() { abstract fun dao(): FlowDao }
