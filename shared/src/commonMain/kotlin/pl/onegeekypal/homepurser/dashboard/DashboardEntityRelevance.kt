package pl.onegeekypal.homepurser.dashboard

/** How prominently an entity belongs on generated pages. */
enum class DashboardEntityRelevance { Primary, Secondary, Diagnostic, Hidden }

/** Central relevance policy. Registry intent wins over domain recommendations. */
internal object DashboardEntityRelevancePolicy {
    fun classify(entity: ResolvedEntity): DashboardEntityRelevance {
        val registry = entity.registry
        if (registry?.disabled == true || registry?.disabledBy != null || registry?.hiddenBy != null ||
            entity.device?.disabled == true || entity.device?.disabledBy != null
        ) {
            return DashboardEntityRelevance.Hidden
        }
        if (registry?.entityCategory in setOf("diagnostic", "config")) return DashboardEntityRelevance.Diagnostic
        return when (domain(entity.state.entityId)) {
            "light", "switch", "input_boolean", "climate", "cover", "lock",
            "fan", "media_player", "vacuum", "camera",
            -> {
                DashboardEntityRelevance.Primary
            }

            "binary_sensor" -> {
                if (entity.state.attributes.text("device_class") in
                    setOf("smoke", "gas", "moisture", "safety")
                ) {
                    DashboardEntityRelevance.Primary
                } else {
                    DashboardEntityRelevance.Secondary
                }
            }

            else -> {
                DashboardEntityRelevance.Secondary
            }
        }
    }
}

/** Registry unique_id is integration-scoped. Length prefixes prevent separator collisions. */
internal fun ResolvedEntity.dynamicIdentity(): String =
    registry?.takeIf { it.uniqueId.isNotBlank() }?.let {
        "registry:" +
            listOf(
                domain(state.entityId),
                it.platform,
                it.configEntryId.orEmpty(),
                it.uniqueId,
            ).joinToString("") { part -> "${part.length}:$part" }
    } ?: "entity:${state.entityId}"
