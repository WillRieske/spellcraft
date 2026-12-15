package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** Unit tests for {@link ResultCheck}: each reason alone, and the order when two apply. Inventing spec §2.6. */
class ResultCheckTest {
    /** A draft that passes every check. */
    private static final ResultCheck.Inputs GOOD = broken(Set.of());

    /**
     * A draft that passes every check except the given ones. When both POWER_NOT_TOOL and POWER_NOT_FOOD are given
     * the kind is TOOL, and when both NO_NAME and BAD_NAME are given the name is empty, so the earlier check is the
     * one that fails; likewise NAME_TAKEN, then BOOK_FULL, then PLAYER_FULL.
     */
    private static ResultCheck.Inputs broken(Set<Reason> reasons) {
        Kind kind = Kind.MELEE;
        if (reasons.contains(Reason.POWER_NOT_TOOL)) {
            kind = Kind.TOOL;
        } else if (reasons.contains(Reason.POWER_NOT_FOOD)) {
            kind = Kind.FOOD;
        }
        NameRule.Verdict name = NameRule.Verdict.OK;
        if (reasons.contains(Reason.NO_NAME)) {
            name = NameRule.Verdict.EMPTY;
        } else if (reasons.contains(Reason.BAD_NAME)) {
            name = NameRule.Verdict.NOT_ALLOWED;
        }
        BookRules.Room room = BookRules.Room.OK;
        if (reasons.contains(Reason.NAME_TAKEN)) {
            room = BookRules.Room.NAME_TAKEN;
        } else if (reasons.contains(Reason.BOOK_FULL)) {
            room = BookRules.Room.BOOK_FULL;
        } else if (reasons.contains(Reason.PLAYER_FULL)) {
            room = BookRules.Room.PLAYER_FULL;
        }
        return new ResultCheck.Inputs(
                !reasons.contains(Reason.NO_SHAPE),
                !reasons.contains(Reason.NO_POWER),
                reasons.contains(Reason.PART_IS_INVENTION),
                kind,
                false,
                false,
                !reasons.contains(Reason.BAD_DURABILITY),
                name,
                false,
                room,
                !reasons.contains(Reason.CANNOT_PAY));
    }

    /** Tests of {@link ResultCheck#first}. */
    @Nested
    class First {
        /**
         * When every check passes, first should give no reason.
         *
         * <p>Method under test: {@link ResultCheck#first}
         */
        @Test
        void isNoneWhenEverythingPasses() {
            assertThat(ResultCheck.first(GOOD)).isEqualTo(Reason.NONE);
        }

        /**
         * When exactly one check fails, first should give that check's reason.
         *
         * <p>Method under test: {@link ResultCheck#first}
         */
        @ParameterizedTest
        @EnumSource(
                value = Reason.class,
                mode = EnumSource.Mode.EXCLUDE,
                names = {"NONE", "MAKE_AGAIN", "NOT_SAVED", "NOT_READ", "NEWER_BOOK"})
        void givesEachReasonAlone(Reason reason) {
            assertThat(ResultCheck.first(broken(Set.of(reason)))).isEqualTo(reason);
        }

        /**
         * When the kind is melee, or the power part has the data its kind needs, first should find no fault with the
         * fit: the fit is checked only for tool and food.
         *
         * <p>Method under test: {@link ResultCheck#first}
         */
        @ParameterizedTest(name = "[{index}] {0}, tool data {1}, food data {2}")
        @CsvSource({"MELEE, false, false", "TOOL, true, false", "FOOD, false, true"})
        void checksTheFitOnlyForToolAndFood(Kind kind, boolean powerIsTool, boolean powerIsFood) {
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true,
                            true,
                            false,
                            kind,
                            powerIsTool,
                            powerIsFood,
                            true,
                            NameRule.Verdict.OK,
                            false,
                            BookRules.Room.OK,
                            true)))
                    .isEqualTo(Reason.NONE);
        }

        /**
         * When every check from one onward fails, first should give that one: each check comes before all the later
         * ones, in the order of spec §2.6 (the order the reasons are declared in).
         *
         * <p>Method under test: {@link ResultCheck#first}
         */
        @ParameterizedTest
        @EnumSource(
                value = Reason.class,
                mode = EnumSource.Mode.EXCLUDE,
                names = {"NONE", "MAKE_AGAIN", "NOT_SAVED", "NOT_READ", "NEWER_BOOK"})
        void givesTheEarliestWhenSeveralFail(Reason earliest) {
            assertThat(ResultCheck.first(broken(EnumSet.range(earliest, Reason.CANNOT_PAY))))
                    .isEqualTo(earliest);
        }

        /**
         * When the player is making their own invention again, first should skip the room checks and say so.
         *
         * <p>Method under test: {@link ResultCheck#first}
         */
        @Test
        void letsAPlayerMakeTheirOwnInventionAgain() {
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true,
                            true,
                            false,
                            Kind.MELEE,
                            false,
                            false,
                            true,
                            NameRule.Verdict.OK,
                            true,
                            BookRules.Room.NAME_TAKEN,
                            true)))
                    .isEqualTo(Reason.MAKE_AGAIN);
        }

        /**
         * When the player is making their own invention again and cannot pay, first should still say so.
         *
         * <p>Method under test: {@link ResultCheck#first}
         */
        @Test
        void asksWhetherThePlayerCanPayWhenMakingAgain() {
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true,
                            true,
                            false,
                            Kind.MELEE,
                            false,
                            false,
                            true,
                            NameRule.Verdict.OK,
                            true,
                            BookRules.Room.BOOK_FULL,
                            false)))
                    .isEqualTo(Reason.CANNOT_PAY);
        }
    }

    /** Tests of {@link Reason#ok()}. */
    @Nested
    class Ok {
        /**
         * When a reason is asked whether the result may be taken, only NONE and MAKE_AGAIN should say yes.
         *
         * <p>Method under test: {@link Reason#ok()}
         */
        @Test
        void isTrueOnlyForNoneAndMakeAgain() {
            assertThat(Reason.values()).filteredOn(Reason::ok).containsExactly(Reason.NONE, Reason.MAKE_AGAIN);
        }
    }
}
