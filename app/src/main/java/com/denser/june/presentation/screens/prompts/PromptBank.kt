package com.denser.june.presentation.screens.prompts

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class PromptTopic(
    val id: String,
    val emoji: String,
    val name: String,
    val questions: List<String>,
)

@Serializable
private data class PromptFile(val topics: List<PromptTopic>)

data class Prompt(val topic: PromptTopic, val text: String)

/**
 * Guided-writing questions by topic, read from assets/prompts/<language>.json.
 * Spanish and English are bundled; any other language falls back to English.
 */
object PromptBank {
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = mutableMapOf<String, List<PromptTopic>>()

    fun language(context: Context): String {
        val lang = context.resources.configuration.locales[0]?.language ?: "en"
        return if (lang == "es") "es" else "en"
    }

    fun topics(context: Context): List<PromptTopic> {
        val lang = language(context)
        synchronized(cache) {
            cache[lang]?.let { return it }
            val loaded = runCatching {
                context.assets.open("prompts/$lang.json").bufferedReader().use { reader ->
                    json.decodeFromString(PromptFile.serializer(), reader.readText()).topics
                }
            }.getOrDefault(emptyList())
            cache[lang] = loaded
            return loaded
        }
    }

    fun topic(context: Context, id: String): PromptTopic? = topics(context).firstOrNull { it.id == id }

    /** A random question, preferring ones not in [exclude] (already answered or just shown). */
    fun random(context: Context, topicId: String? = null, exclude: Set<String> = emptySet()): Prompt? {
        val pool = topics(context)
            .filter { topicId == null || it.id == topicId }
            .flatMap { topic -> topic.questions.map { Prompt(topic, it) } }
        if (pool.isEmpty()) return null
        return pool.filter { it.text !in exclude }.randomOrNull() ?: pool.random()
    }
}
