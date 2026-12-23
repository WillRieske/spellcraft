package io.github.willrieske.spellcraft.effect;

/**
 * Marks an effect that milk and totems leave alone; only death and {@code /effect clear} remove it. 26.4 NeoForge
 * has no cure API (docs/api-notes.md §10), so {@code ClearAllStatusEffectsConsumeEffectMixin} honours this. A death
 * removes it like any effect; an effect that must outlive a death gives itself back on respawn, as Morphation does
 * through {@code MorphationDeath} (Morph spec §1.5, §12).
 */
public interface CureImmune {}
