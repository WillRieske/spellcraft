package io.github.willrieske.spellcraft.client.morph;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import net.minecraft.client.model.monster.illager.IllagerModel;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.DolphinCarryingItemLayer;
import net.minecraft.client.renderer.entity.layers.FoxHeldItemLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.PandaHoldsItemLayer;
import net.minecraft.client.renderer.entity.layers.WitchItemLayer;
import net.minecraft.client.renderer.entity.state.EvokerRenderState;
import net.minecraft.client.renderer.entity.state.IllagerRenderState;
import net.minecraft.client.renderer.entity.state.IllusionerRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.PandaRenderState;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Tests for {@link HeldRule}. Morph Part 4 spec §6 ("Held items"). */
class HeldRuleTest {
    /** A hand layer of an illager's renderer: vanilla builds it as an anonymous subclass that hides the item at times. */
    private static final class IllagerHandLayer
            extends ItemInHandLayer<IllagerRenderState, IllagerModel<IllagerRenderState>> {
        IllagerHandLayer() {
            super(null);
        }
    }

    @Nested
    class Of {
        /**
         * When a renderer's layers hold a layer that always draws the held item, should the rule be {@code VANILLA},
         * whatever else is there and whether or not the model has arms.
         *
         * <p>Method under test: {@link HeldRule#of}
         */
        @Test
        void alwaysDrawingLayersGiveVanilla() {
            // Arrange
            List<Class<?>> alwaysDrawing = List.of(
                    ItemInHandLayer.class,
                    FoxHeldItemLayer.class,
                    DolphinCarryingItemLayer.class,
                    WitchItemLayer.class,
                    CrossedArmsItemLayer.class);

            for (Class<?> layer : alwaysDrawing) {
                // Act
                HeldRule withArms = HeldRule.of(List.of(CustomHeadLayer.class, layer), true);
                HeldRule withoutArms = HeldRule.of(List.of(layer), false);

                // Assert
                assertThat(withArms).as(layer.getSimpleName()).isEqualTo(HeldRule.VANILLA);
                assertThat(withoutArms).as(layer.getSimpleName()).isEqualTo(HeldRule.VANILLA);
            }
        }

        /**
         * When a renderer's hand layer is a subclass of vanilla's (the illagers hide the item at times), or is the
         * panda's layer, should the rule be {@code HIDDEN_AT_TIMES}.
         *
         * <p>Method under test: {@link HeldRule#of}
         */
        @Test
        void subclassedHandLayerAndPandaLayerGiveHiddenAtTimes() {
            // Arrange & Act
            HeldRule illager = HeldRule.of(List.of(CustomHeadLayer.class, IllagerHandLayer.class), true);
            HeldRule panda = HeldRule.of(List.of(PandaHoldsItemLayer.class), false);

            // Assert
            assertThat(illager).isEqualTo(HeldRule.HIDDEN_AT_TIMES);
            assertThat(panda).isEqualTo(HeldRule.HIDDEN_AT_TIMES);
        }

        /**
         * When a renderer has no layer that holds items and its model has arms, should the rule be {@code ARMS}.
         *
         * <p>Method under test: {@link HeldRule#of}
         */
        @Test
        void noHandLayerAndAnArmedModelGivesArms() {
            // Arrange & Act
            HeldRule rule = HeldRule.of(List.of(CustomHeadLayer.class), true);

            // Assert
            assertThat(rule).isEqualTo(HeldRule.ARMS);
        }

        /**
         * When a renderer has no layer that holds items and its model has no arms, should the rule be {@code MOUTH},
         * with layers or without any.
         *
         * <p>Method under test: {@link HeldRule#of}
         */
        @Test
        void noHandLayerAndAnUnarmedModelGivesMouth() {
            // Arrange & Act
            HeldRule withLayer = HeldRule.of(List.of(CustomHeadLayer.class), false);
            HeldRule noLayers = HeldRule.of(List.of(), false);

            // Assert
            assertThat(withLayer).isEqualTo(HeldRule.MOUTH);
            assertThat(noLayers).isEqualTo(HeldRule.MOUTH);
        }
    }

    @Nested
    class HiddenNow {
        /**
         * When a vindicator's state is aggressive, should vanilla be drawing the item; when not, hidden.
         *
         * <p>Method under test: {@link HeldRule#hiddenNow}
         */
        @Test
        void aVindicatorHidesItWhileNotAggressive() {
            // Arrange
            IllagerRenderState calm = new IllagerRenderState();
            IllagerRenderState angry = new IllagerRenderState();
            angry.isAggressive = true;

            // Act & Assert
            assertThat(HeldRule.hiddenNow(calm)).isTrue();
            assertThat(HeldRule.hiddenNow(angry)).isFalse();
        }

        /**
         * When an evoker's state is casting, should vanilla be drawing the item; when not, hidden, and aggression
         * does not change it.
         *
         * <p>Method under test: {@link HeldRule#hiddenNow}
         */
        @Test
        void anEvokerHidesItWhileNotCasting() {
            // Arrange
            EvokerRenderState idle = new EvokerRenderState();
            idle.isAggressive = true;
            EvokerRenderState casting = new EvokerRenderState();
            casting.isCastingSpell = true;

            // Act & Assert
            assertThat(HeldRule.hiddenNow(idle)).isTrue();
            assertThat(HeldRule.hiddenNow(casting)).isFalse();
        }

        /**
         * When an illusioner's state is casting or aggressive, should vanilla be drawing the item; when neither,
         * hidden.
         *
         * <p>Method under test: {@link HeldRule#hiddenNow}
         */
        @Test
        void anIllusionerHidesItWhileNeitherCastingNorAggressive() {
            // Arrange
            IllusionerRenderState neither = new IllusionerRenderState();
            IllusionerRenderState casting = new IllusionerRenderState();
            casting.isCastingSpell = true;
            IllusionerRenderState aggressive = new IllusionerRenderState();
            aggressive.isAggressive = true;

            // Act & Assert
            assertThat(HeldRule.hiddenNow(neither)).isTrue();
            assertThat(HeldRule.hiddenNow(casting)).isFalse();
            assertThat(HeldRule.hiddenNow(aggressive)).isFalse();
        }

        /**
         * When a panda's state is sitting and not scared, should vanilla be drawing the item; any other panda hides
         * it.
         *
         * <p>Method under test: {@link HeldRule#hiddenNow}
         */
        @Test
        void aPandaHidesItUnlessSittingAndNotScared() {
            // Arrange
            PandaRenderState standing = new PandaRenderState();
            PandaRenderState sitting = new PandaRenderState();
            sitting.isSitting = true;
            PandaRenderState sittingScared = new PandaRenderState();
            sittingScared.isSitting = true;
            sittingScared.isScared = true;

            // Act & Assert
            assertThat(HeldRule.hiddenNow(standing)).isTrue();
            assertThat(HeldRule.hiddenNow(sitting)).isFalse();
            assertThat(HeldRule.hiddenNow(sittingScared)).isTrue();
        }

        /**
         * When the state is of a kind whose renderer never hides the item, should the answer be false, so nothing
         * extra is drawn.
         *
         * <p>Method under test: {@link HeldRule#hiddenNow}
         */
        @Test
        void anyOtherStateIsNeverHidden() {
            // Arrange
            LivingEntityRenderState plain = new LivingEntityRenderState();

            // Act & Assert
            assertThat(HeldRule.hiddenNow(plain)).isFalse();
        }
    }
}
