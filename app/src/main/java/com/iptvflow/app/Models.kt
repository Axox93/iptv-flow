package com.iptvflow.app

import androidx.room.*
import java.text.Normalizer
import java.util.Locale

enum class Kind(val label: String) { TV("TV"), FILM("Films"), SERIES("Séries") }
@Entity data class Account(@PrimaryKey val id: String, val name: String, val server: String, val updated: Long = 0)
data class Credentials(val user: String, val password: String)
@Entity(primaryKeys = ["account", "kind", "id"], indices = [Index(value=["account", "kind", "visible"])])
data class Group(val account: String, val kind: String, val id: String, val name: String, val visible: Boolean = true)
@Entity(primaryKeys = ["account", "kind", "id"])
data class GroupPref(val account: String, val kind: String, val id: String, val alias: String? = null, val shown: Boolean? = null, val rank: Int = 0, val pinned: Boolean = false)
@Entity(primaryKeys = ["account", "kind"])
data class GroupRule(val account: String, val kind: String, val include: String = "", val exclude: String = "", val onlyMatches: Boolean = false)
data class GroupRow(val id: String, val name: String, val original: String, val visible: Boolean, val rank: Int, val pinned: Boolean)
@Entity(primaryKeys = ["account", "kind", "id"], indices = [Index(value=["account", "kind", "category"]), Index(value=["account", "kind", "title"])])
data class Content(val account: String, val kind: String, val id: String, val category: String, val title: String, val image: String = "", val extension: String = "mp4", val added: Long = 0, val year: Int = 0, val rating: Double = 0.0, val catchup: Int = 0)
@Fts4(contentEntity = ContentSearch::class)
@Entity(tableName = "search_fts")
data class SearchFts(val key: String, val title: String)
@Entity(tableName = "content_search") data class ContentSearch(@PrimaryKey(autoGenerate = true) @ColumnInfo(name="rowid") val row: Int = 0, val key: String, val title: String)
@Entity(primaryKeys = ["account", "kind", "id"])
data class Watch(val account: String, val kind: String, val id: String, val title: String, val image: String, val category: String, val position: Long = 0, val duration: Long = 0, val time: Long = System.currentTimeMillis(), val favorite: Boolean = false, val episode: String = "", val episodeTitle: String = "", val extension: String = "mp4", val watched: Boolean = false)
@Entity(primaryKeys=["account", "series", "episode"])
data class EpisodeProgress(val account: String, val series: String, val episode: String, val position: Long, val duration: Long, val watched: Boolean)
data class Episode(val id: String, val title: String, val season: Int, val number: Int, val extension: String, val duration: String, val plot: String, val image: String)
data class Detail(val plot: String = "", val genre: String = "", val year: String = "", val duration: String = "", val rating: String = "", val backdrop: String = "", val trailer: String = "", val episodes: List<Episode> = emptyList())
data class Programme(val title: String, val description: String, val start: Long, val end: Long, val archive: Boolean)
data class PlayRequest(val content: Content, val episode: Episode? = null, val resume: Long = 0, val catchup: Programme? = null, val preview: Boolean = false, val offlineId: String = "",val downloadedMedia: androidx.media3.common.MediaItem? = null)

object GroupFilter {
    fun fold(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD).replace("\\p{M}+".toRegex(), "").uppercase(Locale.ROOT)
    fun words(value: String) = value.split(',', ';', '\n').map { fold(it.trim()) }.filter { it.isNotEmpty() }
    fun visible(name: String, rule: GroupRule, override: Boolean?): Boolean {
        if (override != null) return override
        val text = fold(name)
        if (words(rule.exclude).any { it in text }) return false
        return !rule.onlyMatches || words(rule.include).isEmpty() || words(rule.include).any { it in text }
    }
    fun adult(name: String) = words("ADULT,XXX,PORN,EROTIC").any { it in fold(name) }
}
