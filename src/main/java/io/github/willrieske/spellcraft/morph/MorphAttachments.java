package io.github.willrieske.spellcraft.morph;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.spell.rules.MorphFreeze;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Entity data Morph keeps (Morph spec §13). */
public final class MorphAttachments {
    /** The register of these attachment types; the mod constructor adds it to the mod event bus. */
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Spellcraft.MODID);

    /**
     * Present (and true) on a mob that is a player's shell; never stored as false. Saved, so a shell loaded with its
     * rider is a shell again, and synced to every client that tracks the mob, so the client steers it and draws it as
     * a shell. Read it with {@code hasData}, through {@link Shells#isShell}. Morph spec §13 (Shell marker).
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> SHELL = ATTACHMENT_TYPES.register(
            "shell",
            () -> AttachmentType.builder(() -> Boolean.TRUE)
                    .serialize(Codec.BOOL.fieldOf("shell"))
                    .sync(ByteBufCodecs.BOOL)
                    .build());

    /**
     * Set on a player who dies with Morphation, so the respawned player gets it back. Saved, so a player who logs out
     * on the death screen still gets it on respawn; never copied on death (the Clone handler reads it from the dead
     * player). Morph spec §1.5, §12.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> MORPHATION_AT_DEATH =
            ATTACHMENT_TYPES.register(
                    "morphation_at_death",
                    () -> AttachmentType.builder(() -> Boolean.FALSE)
                            .serialize(Codec.BOOL.fieldOf("morphation_at_death"))
                            .build());

    /**
     * A player's library. Saved, copied on death as raw data (no decode), never synced through the attachment sync:
     * that would send it to every player who sees its owner (docs/api-notes.md §29, Attachment sync). It goes to its
     * owner through {@code MorphNetwork}'s payload. Morph spec §1.9, §13.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<MorphLibrary>> LIBRARY =
            ATTACHMENT_TYPES.register(
                    "library",
                    () -> AttachmentType.builder(() -> new MorphLibrary())
                            .serialize(MorphLibrary.SERIALIZER)
                            .copyOnDeath()
                            .copyHandler(MorphLibrary.COPY)
                            .build());

    /** How a frozen marker is saved. */
    private static final Codec<MorphFreeze.State> FROZEN_CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    Codec.LONG.fieldOf("ends_at").forGetter(MorphFreeze.State::endsAt),
                    Codec.BOOL.fieldOf("set_no_ai").forGetter(MorphFreeze.State::setNoAi))
            .apply(instance, MorphFreeze.State::new));

    /**
     * On a collected mob while it is frozen: when the freeze ends and whether Morph set the no-AI flag. Saved, so a
     * freeze outlives a save and load; copied to the new mob of a conversion by {@code Freezes}. Morph spec §13
     * (Frozen marker).
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<MorphFreeze.State>> FROZEN =
            ATTACHMENT_TYPES.register(
                    "frozen",
                    () -> AttachmentType.builder(() -> new MorphFreeze.State(0L, false))
                            .serialize(FROZEN_CODEC.fieldOf("frozen"))
                            .build());

    /**
     * A player's last collect, for the rainbow words. Not saved. Synced: its updates go to the player only; the first
     * sight of the player sends it to a tracker too, which does no harm (it holds nothing private, and a client reads
     * only its own player's value). Morph spec §13 (Just acquired).
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<JustAcquired>> JUST_ACQUIRED =
            ATTACHMENT_TYPES.register(
                    "just_acquired",
                    () -> AttachmentType.builder(() -> JustAcquired.NONE)
                            .sync((holder, player) -> holder.equals(player), JustAcquired.STREAM_CODEC)
                            .build());

    /**
     * A morphed player's state: the kind and the change that runs, if any. Saved, not synced (the client reads the kind
     * of the shell its player sits in), never copied on death. It has no default: read it with {@code getExistingData}.
     * Morph Part 3 spec §4.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<MorphState>> MORPH_STATE =
            ATTACHMENT_TYPES.register(
                    "morph_state",
                    () -> AttachmentType.<MorphState>builder(() -> {
                                throw new IllegalStateException(
                                        "morph_state has no default; read it with getExistingData");
                            })
                            .serialize(MorphState.CODEC)
                            .build());

    /**
     * A player's three extra stacks (two helmets, matching armor). Saved, copied on death (what the drops did not take:
     * {@code keepInventory}, or drops another mod canceled), never synced: the owner's client gets them as menu slots.
     * Attachments are replaced as whole objects on load and on a respawn, so never keep the object. Read it with
     * {@code getExistingData} where it must not be created. Morph Part 4 spec D1.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ExtraGear>> EXTRA_GEAR =
            ATTACHMENT_TYPES.register(
                    "extra_gear",
                    () -> AttachmentType.builder(() -> new ExtraGear())
                            .serialize(ExtraGear.MAP_CODEC, gear -> !gear.isEmpty())
                            .copyOnDeath()
                            .build());

    /**
     * How a flying or swimming shell moves right now: whether it flies, its velocity, the double-jump's timer. It exists
     * only on the side that simulates the shell; never saved, never synced. An attachment and not a static map, because in
     * singleplayer the client and the server share static fields. Morph Movement spec §10, §11.4.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ShellMotion.State>> SHELL_MOTION =
            ATTACHMENT_TYPES.register(
                    "shell_motion",
                    () -> AttachmentType.builder(() -> new ShellMotion.State()).build());

    private MorphAttachments() {}
}
