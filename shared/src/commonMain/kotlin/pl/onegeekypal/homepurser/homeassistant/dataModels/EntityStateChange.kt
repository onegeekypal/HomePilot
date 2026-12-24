package pl.onegeekypal.homepurser.homeassistant.dataModels

sealed interface EntityStateChange {
    data class Upsert(
        val state: EntityState,
    ) : EntityStateChange

    data class Remove(
        val entityId: String,
    ) : EntityStateChange
}
