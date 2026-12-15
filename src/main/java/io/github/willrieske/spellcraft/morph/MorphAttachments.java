package io.github.willrieske.spellcraft.morph;

import com.mojang.serialization.Codec;
import io.github.willrieske.spellcraft.Spellcraft;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Entity data Morph keeps (Morph spec §13). */
public final class MorphAttachments {
    /** The register of these attachment types; the mod constructor adds it to the mod event bus. */
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Spellcraft.MODID);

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

    private MorphAttachments() {}
}
