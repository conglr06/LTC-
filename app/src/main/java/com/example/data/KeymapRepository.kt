package com.example.data

import com.example.model.CanvasAspect
import com.example.model.GameApp
import com.example.model.KeymapScheme
import com.example.model.MacroRecord
import com.example.model.SchemeBackdrop
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class KeymapRepository(private val dao: KeymapDao) {

    val schemes: Flow<List<KeymapScheme>> = dao.observeSchemes().map { entities ->
        entities.map { it.toDomain() }
    }

    val macros: Flow<List<MacroRecord>> = dao.observeMacros().map { entities ->
        entities.map { it.toDomain() }
    }

    val games: Flow<List<GameApp>> = dao.observeGames().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun ensureSeeded() {
        if (dao.countSchemes() == 0) {
            dao.upsertSchemes(DefaultPresets.createDefaultSchemes().map { it.toEntity() })
        }
        if (dao.countMacros() == 0) {
            dao.upsertMacros(DefaultPresets.createDefaultMacros().map { it.toEntity() })
        }
    }

    suspend fun getSchemeById(id: String): KeymapScheme? = dao.getSchemeById(id)?.toDomain()

    suspend fun saveScheme(scheme: KeymapScheme) {
        dao.upsertScheme(scheme.toEntity())
    }

    suspend fun setActiveScheme(id: String) {
        dao.setActiveScheme(id)
    }

    suspend fun deleteScheme(id: String) {
        dao.deleteSchemeById(id)
    }

    suspend fun saveMacro(macro: MacroRecord) {
        dao.upsertMacro(macro.toEntity())
    }

    suspend fun deleteMacro(id: String) {
        dao.deleteMacroById(id)
    }

    suspend fun getGameByPackage(pkg: String): GameApp? = dao.getGameByPackage(pkg)?.toDomain()

    suspend fun saveGame(game: GameApp) {
        dao.upsertGame(game.toEntity())
    }

    suspend fun deleteGame(packageName: String) {
        dao.deleteGameByPackage(packageName)
    }

    private fun SchemeEntity.toDomain(): KeymapScheme = KeymapScheme(
        id = id,
        name = name,
        gameGenre = gameGenre,
        description = description,
        backdrop = runCatching { SchemeBackdrop.valueOf(backdrop) }.getOrDefault(SchemeBackdrop.FPS_ARENA),
        customBackdropUri = customBackdropUri,
        aspect = runCatching { CanvasAspect.valueOf(aspect) }.getOrDefault(CanvasAspect.LANDSCAPE_16_9),
        overlayOpacity = overlayOpacity,
        showOverlayControls = showOverlayControls,
        isActive = isActive,
        updatedAt = updatedAt,
        controls = KeymapJsonCodec.decodeControls(controlsJson)
    )

    private fun KeymapScheme.toEntity(): SchemeEntity = SchemeEntity(
        id = id,
        name = name,
        gameGenre = gameGenre,
        description = description,
        backdrop = backdrop.name,
        customBackdropUri = customBackdropUri,
        aspect = aspect.name,
        overlayOpacity = overlayOpacity,
        showOverlayControls = showOverlayControls,
        isActive = isActive,
        updatedAt = updatedAt,
        controlsJson = KeymapJsonCodec.encodeControls(controls)
    )

    private fun MacroEntity.toDomain(): MacroRecord = MacroRecord(
        id = id,
        name = name,
        triggerKey = triggerKey,
        repeatCount = repeatCount,
        infiniteLoop = infiniteLoop,
        speedMultiplier = speedMultiplier,
        intervalMs = intervalMs,
        stopOnLoop = stopOnLoop,
        steps = KeymapJsonCodec.decodeMacroSteps(stepsJson),
        createdAt = createdAt
    )

    private fun MacroRecord.toEntity(): MacroEntity = MacroEntity(
        id = id,
        name = name,
        triggerKey = triggerKey,
        repeatCount = repeatCount,
        infiniteLoop = infiniteLoop,
        speedMultiplier = speedMultiplier,
        intervalMs = intervalMs,
        stopOnLoop = stopOnLoop,
        stepsJson = KeymapJsonCodec.encodeMacroSteps(steps),
        createdAt = createdAt
    )

    private fun GameAppEntity.toDomain(): GameApp = GameApp(
        packageName = packageName,
        displayName = displayName,
        linkedSchemeId = linkedSchemeId,
        lastLaunchedAt = lastLaunchedAt,
        addedAt = addedAt
    )

    private fun GameApp.toEntity(): GameAppEntity = GameAppEntity(
        packageName = packageName,
        displayName = displayName,
        linkedSchemeId = linkedSchemeId,
        lastLaunchedAt = lastLaunchedAt,
        addedAt = addedAt
    )
}
