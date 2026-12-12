package com.example.upk.core.domain.tutorial

/**
 * Strongly typed identity key for a value shared across segments in a tutorial flow session.
 * Uses reference equality so keys with identical names and different types never collide.
 */
class TutorialSessionKey<T : Any>(
    val name: String,
    val defaultValue: T? = null,
) {
    init {
        require(name.isNotBlank()) { "TutorialSessionKey name must not be blank" }
    }

    override fun toString(): String = "TutorialSessionKey($name)"
}

/**
 * Immutable snapshot of the shared sandbox state owned by a tutorial flow coordinator.
 */
class TutorialSessionSnapshot private constructor(
    private val values: Map<TutorialSessionKey<*>, Any>,
) {
    val isEmpty: Boolean
        get() = values.isEmpty()

    val size: Int
        get() = values.size

    @Suppress("UNCHECKED_CAST")
    operator fun <T : Any> get(key: TutorialSessionKey<T>): T? =
        (values[key] as? T) ?: key.defaultValue

    fun <T : Any> getOrDefault(
        key: TutorialSessionKey<T>,
        fallback: T,
    ): T = get(key) ?: fallback

    operator fun contains(key: TutorialSessionKey<*>): Boolean = key in values

    fun <T : Any> withValue(
        key: TutorialSessionKey<T>,
        value: T,
    ): TutorialSessionSnapshot = TutorialSessionSnapshot(values + (key to value))

    fun withoutValue(key: TutorialSessionKey<*>): TutorialSessionSnapshot =
        if (key in values) TutorialSessionSnapshot(values - key) else this

    override fun equals(other: Any?): Boolean =
        this === other || (other is TutorialSessionSnapshot && values == other.values)

    override fun hashCode(): Int = values.hashCode()

    override fun toString(): String = "TutorialSessionSnapshot($values)"

    companion object {
        val Empty: TutorialSessionSnapshot = TutorialSessionSnapshot(emptyMap())
    }
}
