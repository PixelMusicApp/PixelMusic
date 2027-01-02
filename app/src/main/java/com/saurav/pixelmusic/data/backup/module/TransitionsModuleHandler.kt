package com.saurav.pixelmusic.data.backup.module

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import com.saurav.pixelmusic.data.backup.model.BackupSection
import com.saurav.pixelmusic.data.database.PlaylistTransition
import com.saurav.pixelmusic.data.database.PlaylistTransitionDao
import com.saurav.pixelmusic.data.database.TransitionDao
import com.saurav.pixelmusic.data.database.TransitionRuleEntity
import com.saurav.pixelmusic.di.BackupGson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransitionsModuleHandler @Inject constructor(
    private val transitionDao: TransitionDao,
    private val playlistTransitionDao: PlaylistTransitionDao,
    @BackupGson private val gson: Gson
) : BackupModuleHandler {

    private data class TransitionsBackupPayload(
        val rules: List<TransitionRuleEntity> = emptyList(),
        val playlistTransitions: List<PlaylistTransition> = emptyList()
    )

    override val section = BackupSection.TRANSITIONS

    override suspend fun export(): String = withContext(Dispatchers.IO) {
        val payload = TransitionsBackupPayload(
            rules = transitionDao.getAllRulesOnce(),
            playlistTransitions = playlistTransitionDao.getAllOnce()
        )
        gson.toJson(payload)
    }

    override suspend fun countEntries(): Int = withContext(Dispatchers.IO) {
        transitionDao.getAllRulesOnce().size + playlistTransitionDao.getAllOnce().size
    }

    override suspend fun snapshot(): String = export()

    override suspend fun restore(payload: String) = withContext(Dispatchers.IO) {
        val root = JsonParser.parseString(payload)
        if (root.isJsonArray) {
            val type = TypeToken.getParameterized(List::class.java, TransitionRuleEntity::class.java).type
            val rules: List<TransitionRuleEntity> = gson.fromJson(root, type) ?: emptyList()
            transitionDao.replaceAllRules(rules)
        } else if (root.isJsonObject) {
            val decoded = gson.fromJson(root, TransitionsBackupPayload::class.java) ?: TransitionsBackupPayload()
            transitionDao.replaceAllRules(decoded.rules)
            playlistTransitionDao.replaceAll(decoded.playlistTransitions)
        }
    }

    override suspend fun rollback(snapshot: String) = restore(snapshot)
}
