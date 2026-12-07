package com.androsaver.visualizer

internal object VisualizerSelection {
    /**
     * Effects removed upstream and the effect a saved selection moves to instead.
     * psysuals 3.24 removed Mycelium; its saved selections start on Yantra.
     */
    val REPLACED: Map<String, String> = mapOf("Mycelium" to "Yantra")

    fun enabled(stored:Set<String>?,known:Set<String>?,all:Set<String>):Set<String> {
        val migrated = stored?.mapTo(LinkedHashSet()) { REPLACED[it] ?: it }
        return if(migrated.isNullOrEmpty()) all else ((migrated + (all-(known?:all))).intersect(all)).ifEmpty { all }
    }

    fun initialIndex(mode: String, enabled: List<Int>): Int =
        if (mode == "random") enabled.randomOrNull() ?: 0 else enabled.firstOrNull() ?: 0
}
