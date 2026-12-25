package io.github.willrieske.spellcraft.pictures;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

/** The developer-only mod that takes the documentation's pictures ({@code gradlew runPictures}). */
@Mod(value = PicturesMod.MODID, dist = Dist.CLIENT)
public final class PicturesMod {
    /** The mod's id. */
    public static final String MODID = "spellcraft_pictures";
}
