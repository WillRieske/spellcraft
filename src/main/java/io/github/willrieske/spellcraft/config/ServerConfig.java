package io.github.willrieske.spellcraft.config;

import com.mojang.logging.LogUtils;
import io.github.willrieske.spellcraft.spell.rules.MorphRank;
import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Server-side (per-world) settings. The durations are read at cast time; {@code maxTrailBlocks} is read each time a
 * flame is laid.
 *
 * <p>Functional spec §11.1.
 */
public final class ServerConfig {
    private static final int TICKS_PER_SECOND = 20;
    /** Keeps seconds × 20 well inside int range (≈11.5 days). */
    private static final int MAX_SECONDS = 1_000_000;
    /** Upper bound for one player's trail; keeps a config typo from holding millions of flames. */
    private static final int MAX_TRAIL_BLOCKS = 65_536;

    public static final ModConfigSpec.IntValue UPSIDE_DOWN_DURATION_SECONDS;
    public static final ModConfigSpec.IntValue TRAILING_DURATION_SECONDS;
    public static final ModConfigSpec.IntValue TRAILING_MAX_FLAMES;
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> TOP_TIER_CHANCE_PERCENT;
    /** The {@code evoking.teamMoves} setting: automatic triggers, or the J and K keys only. Functional spec §11.1. */
    public static final ModConfigSpec.EnumValue<TeamMoveMode> TEAM_MOVES;

    /** The most pages the book of inventions may hold (Inventing spec §8.2, §9). */
    public static final ModConfigSpec.IntValue MAX_INVENTIONS;

    /** The most pages one paying player may have in the book (Inventing spec §8.2, §9). */
    public static final ModConfigSpec.IntValue MAX_INVENTIONS_PER_PLAYER;

    /** How long a collected mob stands frozen, in seconds (Morph spec §2.5). */
    public static final ModConfigSpec.IntValue MORPH_FREEZE_SECONDS;

    /** How long turning into a mob takes, in seconds (Morph Part 3 spec D5). */
    public static final ModConfigSpec.IntValue MORPH_CHANGE_SECONDS;

    /** How long the smoke of changing back stays, in seconds (Morph Part 3 spec D5). */
    public static final ModConfigSpec.IntValue MORPH_SMOKE_SECONDS;

    /** The scores at which the ranks Nonbasic, Good, Great and CRAZY start (Morph Part 5 spec §3.1). */
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> MORPH_RANK_LIMITS;

    public static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("upsideDown");
        UPSIDE_DOWN_DURATION_SECONDS = builder.comment("How long Strength of Upside-Down lasts, in seconds.")
                .defineInRange("durationSeconds", 180, 1, MAX_SECONDS);
        builder.pop();
        builder.push("trailing");
        TRAILING_DURATION_SECONDS = builder.comment("How long Strength of Trailing lasts, in seconds.")
                .defineInRange("durationSeconds", 480, 1, MAX_SECONDS);
        TRAILING_MAX_FLAMES = builder.comment(
                        "The most flames one player's trail holds. Beyond it the oldest flames go out at once.")
                .defineInRange("maxTrailBlocks", 1024, 1, MAX_TRAIL_BLOCKS);
        builder.pop();
        builder.push("scribing");
        TOP_TIER_CHANCE_PERCENT = builder.comment(
                        "Chance (0-100) that scribing option 1, 2, 3 draws an extreme-tier spell. Exactly 3 values.")
                .defineList(
                        List.of("topTierChancePercent"),
                        () -> List.of(25, 50, 75),
                        () -> 50,
                        ServerConfig::isPercent,
                        ModConfigSpec.Range.of(3, 3));
        builder.pop();
        builder.push("evoking");
        TEAM_MOVES = builder.comment(
                        "AUTOMATIC: Bound Vexes start team moves (Shield, Multishot, Evader, Raid) by themselves. "
                                + "MANUAL: only the J key (pick) and the K key (start) start them.")
                .defineEnum("teamMoves", TeamMoveMode.AUTOMATIC);
        builder.pop();
        builder.push("inventing");
        MAX_INVENTIONS = builder.comment("The most pages the book of inventions may hold.")
                .defineInRange("maxInventions", 1000, 1, 2000);
        MAX_INVENTIONS_PER_PLAYER = builder.comment(
                        "The most pages one paying player may have in the book. Operators and creative players are"
                                + " exempt.")
                .defineInRange("maxInventionsPerPlayer", 50, 1, 2000);
        builder.pop();
        builder.push("morph");
        MORPH_FREEZE_SECONDS = builder.comment("How long a collected mob stands frozen, in seconds.")
                .defineInRange("freezeSeconds", 10, 1, 3600);
        MORPH_CHANGE_SECONDS = builder.comment("How long turning into a mob takes, in seconds.")
                .defineInRange("changeSeconds", 3, 1, 60);
        MORPH_SMOKE_SECONDS = builder.comment("How long the smoke of changing back stays, in seconds.")
                .defineInRange("smokeSeconds", 15, 1, 3600);
        // NeoForge does not check the size when it loads the file; morphRankLimits() does.
        MORPH_RANK_LIMITS = builder.comment(
                        "The scores at which the ranks Nonbasic, Good, Great and CRAZY start. Exactly 4 rising values."
                                + " A score is a kind's health points plus four times its attack damage.")
                .defineList(
                        List.of("rankLimits"),
                        () -> MorphRank.DEFAULT_LIMITS,
                        () -> 1,
                        value -> value instanceof Integer limit && limit > 0,
                        ModConfigSpec.Range.of(4, 4));
        builder.pop();
        SPEC = builder.build();
    }

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * The bad limits last warned about, so that a bad list is logged once however often it is read; null when none is
     * remembered. A good list clears it, so the same bad list in a later world is logged again. The empty list is a bad
     * list too: NeoForge accepts it.
     */
    private static volatile @Nullable List<Integer> warnedLimits;

    private ServerConfig() {}

    /** The most pages the book of inventions may hold. */
    public static int maxInventions() {
        return MAX_INVENTIONS.getAsInt();
    }

    /** The most pages one paying player may have in the book. */
    public static int maxInventionsPerPlayer() {
        return MAX_INVENTIONS_PER_PLAYER.getAsInt();
    }

    /** How long a collected mob stands frozen, in ticks. Morph spec §2.5. */
    public static int morphFreezeTicks() {
        return MORPH_FREEZE_SECONDS.getAsInt() * TICKS_PER_SECOND;
    }

    /** How long turning into a mob takes, in ticks. Morph Part 3 spec D5. */
    public static int morphChangeTicks() {
        return MORPH_CHANGE_SECONDS.getAsInt() * TICKS_PER_SECOND;
    }

    /** How long the smoke of changing back stays, in ticks. Morph Part 3 spec D5. */
    public static int morphSmokeTicks() {
        return MORPH_SMOKE_SECONDS.getAsInt() * TICKS_PER_SECOND;
    }

    /** The four rising rank limits, or the defaults when the configured ones do not rise. Morph Part 5 spec §3.1. */
    public static List<Integer> morphRankLimits() {
        List<Integer> limits = List.copyOf(MORPH_RANK_LIMITS.get());
        if (MorphRank.rising(limits)) {
            warnedLimits = null;
            return limits;
        }
        if (!limits.equals(warnedLimits)) {
            warnedLimits = limits;
            LOGGER.warn("morph.rankLimits {} are not 4 rising numbers; using {}", limits, MorphRank.DEFAULT_LIMITS);
        }
        return MorphRank.DEFAULT_LIMITS;
    }

    public static int upsideDownDurationTicks() {
        return UPSIDE_DOWN_DURATION_SECONDS.getAsInt() * TICKS_PER_SECOND;
    }

    public static int trailingDurationTicks() {
        return TRAILING_DURATION_SECONDS.getAsInt() * TICKS_PER_SECOND;
    }

    /** The most flames one player's trail holds (range-checked by NeoForge: 1-65536). */
    public static int trailingMaxFlames() {
        return TRAILING_MAX_FLAMES.getAsInt();
    }

    /** The configured chances, index = option (range-checked by NeoForge: exactly 3, each 0-100). */
    public static List<Integer> scribingTopTierChances() {
        return List.copyOf(TOP_TIER_CHANCE_PERCENT.get());
    }

    /** Whether the automatic team-move triggers run. */
    public static TeamMoveMode teamMoveMode() {
        return TEAM_MOVES.get();
    }

    private static boolean isPercent(Object value) {
        return value instanceof Integer percent && percent >= 0 && percent <= 100;
    }
}
