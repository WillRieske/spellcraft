package io.github.willrieske.spellcraft.client.morph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Box;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link KindFits}: every row names parts that exist in the baked model of every layer its renderer can use.
 * No tester has seen the numbers in play; stills of some kinds were taken (docs/pictures.md). Morph Part 4 spec §6.
 */
class KindFitsTest {
    private static final float PIXEL_TOLERANCE = 0.001F;
    private static final float DEFAULT_CHEST_SHARE = 0.7F;

    private static void assertBox(Box actual, float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        assertThat(new float[] {actual.minX(), actual.minY(), actual.minZ(), actual.maxX(), actual.maxY(), actual.maxZ()
                })
                .containsExactly(new float[] {minX, minY, minZ, maxX, maxY, maxZ}, within(PIXEL_TOLERANCE));
    }

    private static KindFits.Outfit outfit(KindFits.Row kind, ModelLayerLocation layer, boolean woolly) {
        return KindFits.outfit(kind, BakedModels.anchors(layer), woolly);
    }

    private static KindFits.Outfit outfit(KindFits.Row kind, ModelLayerLocation layer) {
        return outfit(kind, layer, false);
    }

    /** The outfit a kind with no row gets: the measured head, body, share and mouth. */
    private static void assertMeasured(KindFits.Outfit outfit, GearAnchors anchors) {
        GearAnchors.Anchor head = anchors.head();
        GearAnchors.Anchor body = anchors.body();
        GearAnchors.Anchor whole = anchors.whole();
        GearAnchors.Anchor expectedHead = head != null ? head : body != null ? body : whole;
        GearAnchors.Anchor expectedChest = body != null ? body : whole;
        assertThat(outfit.head()).isEqualTo(expectedHead);
        assertThat(outfit.chest()).isEqualTo(expectedChest);
        assertThat(outfit.legs()).isEqualTo(expectedChest);
        assertThat(outfit.mouth()).isEqualTo(expectedHead);
        assertThat(outfit.chestShare()).isEqualTo(DEFAULT_CHEST_SHARE);
        assertThat(outfit.rightHead()).isNull();
        assertThat(outfit.leftHead()).isNull();
    }

    @Nested
    class Table {
        /**
         * When the table of rows is read, should it hold exactly the kinds with a row, by registry path, and nothing
         * else (the magma cube and the sulfur cube have no row).
         *
         * <p>Method under test: {@link KindFits#table}
         */
        @Test
        void holdsExactlyTheKindsWithARow() {
            // Arrange & Act
            Map<String, KindFits.Row> table = KindFits.table();

            // Assert
            assertThat(table)
                    .containsExactlyInAnyOrderEntriesOf(Map.ofEntries(
                            Map.entry("ender_dragon", KindFits.Row.ENDER_DRAGON),
                            Map.entry("wither", KindFits.Row.WITHER),
                            Map.entry("wolf", KindFits.Row.WOLF),
                            Map.entry("sheep", KindFits.Row.SHEEP),
                            Map.entry("slime", KindFits.Row.SLIME),
                            Map.entry("shulker", KindFits.Row.SHULKER),
                            Map.entry("guardian", KindFits.Row.GUARDIAN),
                            Map.entry("elder_guardian", KindFits.Row.GUARDIAN),
                            Map.entry("horse", KindFits.Row.HORSE),
                            Map.entry("donkey", KindFits.Row.HORSE),
                            Map.entry("mule", KindFits.Row.HORSE),
                            Map.entry("skeleton_horse", KindFits.Row.HORSE),
                            Map.entry("zombie_horse", KindFits.Row.HORSE),
                            Map.entry("camel", KindFits.Row.LONG_NECK),
                            Map.entry("camel_husk", KindFits.Row.LONG_NECK),
                            Map.entry("llama", KindFits.Row.LONG_NECK),
                            Map.entry("trader_llama", KindFits.Row.LONG_NECK),
                            Map.entry("nautilus", KindFits.Row.NAUTILUS),
                            Map.entry("zombie_nautilus", KindFits.Row.NAUTILUS),
                            Map.entry("goat", KindFits.Row.GOAT),
                            Map.entry("creaking", KindFits.Row.CREAKING),
                            Map.entry("copper_golem", KindFits.Row.COPPER_GOLEM)));
        }
    }

    @Nested
    class Outfit {
        /**
         * When the ender dragon is fitted, should the head be the skull without the snout, the chestplate and the
         * leggings the body without the back plates, and the held item hang under the jaw's tip and move with it.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void theDragonHasItsHandBoxes() {
            // Arrange & Act
            KindFits.Outfit outfit = outfit(KindFits.Row.ENDER_DRAGON, ModelLayers.ENDER_DRAGON);

            // Assert
            assertThat(outfit.head().path()).containsExactly("head");
            assertBox(outfit.head().box(), -8, -8, -10, 8, 8, 6);
            assertThat(outfit.chest().path()).containsExactly("body");
            assertBox(outfit.chest().box(), -12, -16, -16, 12, 8, 48);
            assertThat(outfit.chest().mayLie()).isTrue();
            assertThat(outfit.legs()).isEqualTo(outfit.chest());
            assertThat(outfit.mouth().path()).containsExactly("head", "jaw");
            assertBox(outfit.mouth().box(), -6, 0, -20, 6, 4.5F, 0);
        }

        /**
         * When the wither is fitted, on the model and on its armor model, should the three heads be {@code
         * center_head}, {@code right_head} and {@code left_head} and the body the {@code ribcage}.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void theWitherHasThreeHeadsAndARibcage() {
            for (ModelLayerLocation layer : List.of(ModelLayers.WITHER, ModelLayers.WITHER_ARMOR)) {
                // Arrange & Act
                KindFits.Outfit outfit = outfit(KindFits.Row.WITHER, layer);

                // Assert
                assertThat(outfit.head().path()).as(layer.toString()).containsExactly("center_head");
                assertThat(outfit.rightHead()).as(layer.toString()).isNotNull();
                assertThat(outfit.rightHead().path()).containsExactly("right_head");
                assertThat(outfit.leftHead()).as(layer.toString()).isNotNull();
                assertThat(outfit.leftHead().path()).containsExactly("left_head");
                assertThat(outfit.chest().path()).containsExactly("ribcage");
                assertThat(outfit.legs().path()).containsExactly("ribcage");
                assertThat(outfit.mouth()).isEqualTo(outfit.head());
                assertThat(outfit.chestShare()).isEqualTo(DEFAULT_CHEST_SHARE);
            }
        }

        /**
         * When an adult wolf is fitted, should the chestplate cover all of {@code upper_body}, the leggings the
         * {@code body}, and the helmet the head without the snout and the ears.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void anAdultWolfWearsTheChestplateOnItsUpperBody() {
            for (ModelLayerLocation layer : List.of(ModelLayers.WOLF, ModelLayers.WOLF_ARMOR)) {
                // Arrange & Act
                KindFits.Outfit outfit = outfit(KindFits.Row.WOLF, layer);

                // Assert
                assertThat(outfit.chest().path()).as(layer.toString()).containsExactly("upper_body");
                assertThat(outfit.chestShare()).isEqualTo(1.0F);
                assertThat(outfit.legs().path()).containsExactly("body");
                assertThat(outfit.head().path()).containsExactly("head", "real_head");
                assertBox(outfit.head().box(), -2, -3, -2, 4, 3, 2);
            }
        }

        /**
         * When a baby wolf is fitted, should the helmet cover the head without the snout, and everything else be
         * measured, with the usual share: it has no {@code upper_body}.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aBabyWolfIsMeasuredButForItsHelmet() {
            // Arrange
            GearAnchors anchors = BakedModels.anchors(ModelLayers.WOLF_BABY);

            // Act
            KindFits.Outfit outfit = KindFits.outfit(KindFits.Row.WOLF, anchors, false);

            // Assert
            assertThat(anchors.part("upper_body")).isNull();
            assertThat(outfit.head().path()).isEqualTo(anchors.head().path());
            assertBox(outfit.head().box(), -3, -3.25F, -3, 3, 1.75F, 2);
            assertThat(outfit.chest()).isEqualTo(anchors.body());
            assertThat(outfit.legs()).isEqualTo(anchors.body());
            assertThat(outfit.mouth()).isEqualTo(anchors.head());
            assertThat(outfit.chestShare()).isEqualTo(DEFAULT_CHEST_SHARE);
        }

        /**
         * When a sheep with wool is fitted, should the body be grown by the wool's 1.75 and the head by 0.6, and the
         * held item stay at the measured head.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aWoollySheepIsGrownByItsWool() {
            // Arrange
            GearAnchors anchors = BakedModels.anchors(ModelLayers.SHEEP);

            // Act
            KindFits.Outfit outfit = KindFits.outfit(KindFits.Row.SHEEP, anchors, true);

            // Assert
            assertThat(outfit.head().path()).isEqualTo(anchors.head().path());
            assertThat(outfit.head().box()).isEqualTo(anchors.head().box().grown(0.6F));
            assertThat(outfit.chest().box()).isEqualTo(anchors.body().box().grown(1.75F));
            assertThat(outfit.legs()).isEqualTo(outfit.chest());
            assertThat(outfit.chest().mayLie()).isEqualTo(anchors.body().mayLie());
            assertThat(outfit.mouth()).isEqualTo(anchors.head());
        }

        /**
         * When a shorn sheep and a baby sheep are fitted, should they get the measured anchors: a baby's wool layer
         * draws the baby model itself.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aShornSheepAndABabySheepAreMeasured() {
            for (ModelLayerLocation layer : List.of(ModelLayers.SHEEP, ModelLayers.SHEEP_BABY)) {
                // Arrange
                GearAnchors anchors = BakedModels.anchors(layer);

                // Act
                KindFits.Outfit outfit = KindFits.outfit(KindFits.Row.SHEEP, anchors, false);

                // Assert
                assertMeasured(outfit, anchors);
            }
        }

        /**
         * When a slime is fitted, should every piece go on the outer jelly's box in the root's space, so armor is not
         * inside the jelly, and the item at half its height and in front, where the armor does not cover it.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aSlimeWearsEverythingOnTheOuterJelly() {
            // Arrange & Act
            KindFits.Outfit outfit = outfit(KindFits.Row.SLIME, ModelLayers.SLIME);

            // Assert
            assertThat(outfit.head().path()).isEmpty();
            assertBox(outfit.head().box(), -4, 16, -4, 4, 24, 4);
            assertThat(outfit.mouth().path()).isEmpty();
            assertBox(outfit.mouth().box(), -4, 16, -5.75F, 4, 20, 4);
            assertThat(outfit.chest()).isEqualTo(outfit.head());
            assertThat(outfit.legs()).isEqualTo(outfit.head());
        }

        /**
         * When a magma cube is fitted (it has no row), should every piece go over its whole box: it has no outer cube.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aMagmaCubeWearsEverythingOverItsWholeBox() {
            // Arrange
            GearAnchors anchors = BakedModels.anchors(ModelLayers.MAGMA_CUBE);

            // Act
            KindFits.Outfit outfit = KindFits.outfit(KindFits.Row.NONE, anchors, false);

            // Assert
            assertThat(outfit.head()).isEqualTo(anchors.whole());
            assertThat(outfit.chest()).isEqualTo(anchors.whole());
            assertThat(outfit.legs()).isEqualTo(anchors.whole());
        }

        /**
         * When a sulfur cube is fitted (it has no row), grown or small, should every piece go on the outer cube, which
         * is the box of the renderer's own model and holds the inner layer's cube: the default already is right.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aSulfurCubeWearsEverythingOnItsOuterCube() {
            // Arrange
            List<ModelLayerLocation[]> pairs = List.of(
                    new ModelLayerLocation[] {ModelLayers.SULFUR_CUBE, ModelLayers.SULFUR_CUBE_INNER},
                    new ModelLayerLocation[] {ModelLayers.SULFUR_CUBE_SMALL, ModelLayers.SULFUR_CUBE_SMALL_INNER});
            for (ModelLayerLocation[] pair : pairs) {
                // Act
                KindFits.Outfit outfit = outfit(KindFits.Row.NONE, pair[0]);
                Box inner = BakedModels.anchors(pair[1]).whole().box();

                // Assert
                Box outer = outfit.head().box();
                assertThat(outfit.chest()).as(pair[0].toString()).isEqualTo(outfit.head());
                assertThat(outfit.legs()).isEqualTo(outfit.head());
                assertThat(outer.union(inner))
                        .as("the outer cube holds the inner one")
                        .isEqualTo(outer);
                assertThat(outer.maxX() - outer.minX()).isGreaterThan(inner.maxX() - inner.minX());
            }
            assertBox(outfit(KindFits.Row.NONE, ModelLayers.SULFUR_CUBE).head().box(), -9, -9, -9, 9, 9, 9);
            assertBox(
                    outfit(KindFits.Row.NONE, ModelLayers.SULFUR_CUBE_SMALL)
                            .head()
                            .box(),
                    -5,
                    -5,
                    -5,
                    5,
                    5,
                    5);
        }

        /**
         * When a shulker is fitted, should the helmet and the held item go on the {@code lid}: its head is hidden in
         * the shell, so a held item there could not be seen.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aShulkerWearsTheHelmetOnItsLid() {
            // Arrange & Act
            KindFits.Outfit outfit = outfit(KindFits.Row.SHULKER, ModelLayers.SHULKER);

            // Assert
            assertThat(outfit.head().path()).containsExactly("lid");
            assertBox(outfit.head().box(), -8, -16, -8, 8, -4, 8);
            assertThat(outfit.mouth()).isEqualTo(outfit.head());
        }

        /**
         * When a grown horse of any kind is fitted, should the held item hang under the tip of the snout, which is a
         * part of its own, as wide as the head, and everything else be measured.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aHorseHoldsItsItemAtTheTipOfItsSnout() {
            for (ModelLayerLocation layer : List.of(
                    ModelLayers.HORSE,
                    ModelLayers.DONKEY,
                    ModelLayers.MULE,
                    ModelLayers.SKELETON_HORSE,
                    ModelLayers.ZOMBIE_HORSE)) {
                // Arrange
                GearAnchors anchors = BakedModels.anchors(layer);

                // Act
                KindFits.Outfit outfit = KindFits.outfit(KindFits.Row.HORSE, anchors, false);

                // Assert
                assertThat(outfit.mouth().path()).as(layer.toString()).containsExactly("head_parts", "head");
                assertBox(outfit.mouth().box(), -3, -11, -7, 3, -6, 5);
                assertThat(outfit.head()).isEqualTo(anchors.head());
                assertThat(outfit.chest()).isEqualTo(anchors.body());
            }
        }

        /**
         * When a baby horse of any kind is fitted, should the helmet cover as much of the back of the head as the head
         * is wide, and not the snout, which is in the same cube, and everything else be measured.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aBabyHorseWearsItsHelmetBehindItsSnout() {
            for (ModelLayerLocation layer : List.of(
                    ModelLayers.HORSE_BABY,
                    ModelLayers.DONKEY_BABY,
                    ModelLayers.MULE_BABY,
                    ModelLayers.SKELETON_HORSE_BABY,
                    ModelLayers.ZOMBIE_HORSE_BABY)) {
                // Arrange
                GearAnchors anchors = BakedModels.anchors(layer);

                Box head = anchors.head().box();

                // Act
                KindFits.Outfit outfit = KindFits.outfit(KindFits.Row.HORSE, anchors, false);

                // Assert
                Box helmet = outfit.head().box();
                assertThat(helmet.maxZ() - helmet.minZ()).as(layer.toString()).isEqualTo(6, within(PIXEL_TOLERANCE));
                assertThat(helmet.maxZ()).isEqualTo(head.maxZ());
                assertThat(helmet.minZ()).as("behind the snout's tip").isGreaterThan(head.minZ() + 2);
                assertThat(outfit.mouth()).isEqualTo(anchors.head());
                assertThat(outfit.chest()).isEqualTo(anchors.body());
            }
        }

        /**
         * When a grown goat is fitted, should the helmet go on the back of the skull and the held item at its tip, and
         * not on the head part, which holds only the ears and the beard; a kid should keep the measured head.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aGoatIsFittedOnItsSkull() {
            // Arrange & Act
            KindFits.Outfit grown = outfit(KindFits.Row.GOAT, ModelLayers.GOAT);
            KindFits.Outfit kid = outfit(KindFits.Row.GOAT, ModelLayers.GOAT_BABY);

            // Assert
            assertThat(grown.head().path()).containsExactly("head", "nose");
            assertBox(grown.head().box(), -3, -4, -3, 2, 3, 2);
            assertThat(grown.mouth().path()).containsExactly("head", "nose");
            assertBox(grown.mouth().box(), -3, -4, -9.5F, 2, -2, 2);
            assertMeasured(kid, BakedModels.anchors(ModelLayers.GOAT_BABY));
        }

        /**
         * When a creaking or a copper golem is fitted, should the helmet go on the skull, without the branches and the
         * lightning rod that are in the same part.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aHeadWithBranchesOrARodIsFittedOnTheSkull() {
            assertBox(outfit(KindFits.Row.CREAKING, ModelLayers.CREAKING).head().box(), -3, -13, -3, 3, 0, 3);
            assertBox(
                    outfit(KindFits.Row.COPPER_GOLEM, ModelLayers.COPPER_GOLEM)
                            .head()
                            .box(),
                    -4,
                    -5,
                    -5,
                    4,
                    0,
                    5);
        }

        /**
         * When a camel or a llama is fitted, grown or baby, should the helmet and the held item go on the skull, the
         * snout and what is behind it, and not on the head part's whole box, which holds the neck too.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aLongNeckedMobIsFittedOnItsSkull() {
            // Arrange
            Map<ModelLayerLocation, Box> skulls = Map.of(
                    ModelLayers.CAMEL, new Box(-3.5F, -21, -21, 3.5F, -16, -8),
                    ModelLayers.CAMEL_BABY, new Box(-2.5F, -12, -10.5F, 2.5F, -8, -2.5F),
                    ModelLayers.LLAMA, new Box(-4, -19, -10, 4, -10, 0),
                    ModelLayers.TRADER_LLAMA, new Box(-4, -19, -10, 4, -10, 0),
                    ModelLayers.LLAMA_BABY, new Box(-3, -11, -7, 3, -4, 0),
                    ModelLayers.TRADER_LLAMA_BABY, new Box(-3, -11, -7, 3, -4, 0));
            skulls.forEach((layer, skull) -> {
                GearAnchors anchors = BakedModels.anchors(layer);

                // Act
                KindFits.Outfit outfit = KindFits.outfit(KindFits.Row.LONG_NECK, anchors, false);

                // Assert
                assertThat(outfit.head().path())
                        .as(layer.toString())
                        .isEqualTo(anchors.head().path());
                assertBox(
                        outfit.head().box(),
                        skull.minX(),
                        skull.minY(),
                        skull.minZ(),
                        skull.maxX(),
                        skull.maxY(),
                        skull.maxZ());
                assertThat(outfit.mouth()).isEqualTo(outfit.head());
                assertThat(outfit.chest()).isEqualTo(anchors.body());
            });
        }

        /**
         * When a nautilus is fitted, grown, baby or zombie, should the held item sit between the lips' outer ends,
         * at the back, and not at the body's front edge, which is inside the shell.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aNautilusHoldsItsItemAtItsMouth() {
            for (ModelLayerLocation layer :
                    List.of(ModelLayers.NAUTILUS, ModelLayers.NAUTILUS_BABY, ModelLayers.ZOMBIE_NAUTILUS)) {
                // Arrange
                GearAnchors anchors = BakedModels.anchors(layer);
                Box lip = anchors.part("lower_mouth").box();

                // Act
                KindFits.Outfit outfit = KindFits.outfit(KindFits.Row.NAUTILUS, anchors, false);

                // Assert
                assertThat(outfit.mouth().path()).as(layer.toString()).containsExactly("root", "body", "lower_mouth");
                assertBox(outfit.mouth().box(), lip.minX(), lip.minY(), lip.maxZ(), lip.maxX(), lip.minY(), lip.maxZ());
                assertThat(outfit.chest()).isEqualTo(anchors.body());
            }
        }

        /**
         * When a guardian and an elder guardian are fitted, should every piece go on the {@code head}, which is the
         * whole fish without its spikes and tail.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aGuardianWearsEverythingOnItsHead() {
            // Arrange
            List<Object[]> kinds = List.of(
                    new Object[] {KindFits.Row.GUARDIAN, ModelLayers.GUARDIAN},
                    new Object[] {KindFits.Row.GUARDIAN, ModelLayers.ELDER_GUARDIAN});
            for (Object[] kind : kinds) {
                ModelLayerLocation layer = (ModelLayerLocation) kind[1];

                // Act
                KindFits.Outfit outfit = outfit((KindFits.Row) kind[0], layer);

                // Assert
                assertThat(outfit.head().path()).as(layer.toString()).containsExactly("head");
                assertThat(outfit.chest()).isEqualTo(outfit.head());
                assertThat(outfit.legs()).isEqualTo(outfit.head());
                assertThat(outfit.head()).isEqualTo(BakedModels.anchors(layer).head());
                if (layer.equals(ModelLayers.GUARDIAN)) {
                    assertBox(outfit.head().box(), -8, 8, -8, 8, 24, 8);
                }
            }
        }

        /**
         * When a bee is fitted, should its helmet sit on its body: it has no head.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aBeeWearsTheHelmetOnItsBody() {
            // Arrange
            GearAnchors anchors = BakedModels.anchors(ModelLayers.BEE);

            // Act
            KindFits.Outfit outfit = KindFits.outfit(KindFits.Row.NONE, anchors, false);

            // Assert
            assertThat(outfit.head()).isEqualTo(anchors.body());
            assertMeasured(outfit, anchors);
        }

        /**
         * When a kind with no row is fitted (a silverfish with neither head nor body, a cow of each kind and age, a
         * phantom, a dolphin, an enderman), should it get the measured anchors and a chest share of 0.7.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aKindWithNoRowGetsTheMeasuredAnchors() {
            // Arrange
            List<Object[]> kinds = List.of(
                    new Object[] {KindFits.Row.NONE, ModelLayers.SILVERFISH},
                    new Object[] {KindFits.Row.NONE, ModelLayers.COW},
                    new Object[] {KindFits.Row.NONE, ModelLayers.COW_BABY},
                    new Object[] {KindFits.Row.NONE, ModelLayers.COLD_COW},
                    new Object[] {KindFits.Row.NONE, ModelLayers.COLD_COW_BABY},
                    new Object[] {KindFits.Row.NONE, ModelLayers.WARM_COW},
                    new Object[] {KindFits.Row.NONE, ModelLayers.WARM_COW_BABY},
                    new Object[] {KindFits.Row.NONE, ModelLayers.PHANTOM},
                    new Object[] {KindFits.Row.NONE, ModelLayers.DOLPHIN},
                    new Object[] {KindFits.Row.NONE, ModelLayers.ENDERMAN});
            List<String> failures = new ArrayList<>();

            for (Object[] kind : kinds) {
                // Act
                ModelLayerLocation layer = (ModelLayerLocation) kind[1];
                GearAnchors anchors = BakedModels.anchors(layer);
                KindFits.Outfit outfit = KindFits.outfit((KindFits.Row) kind[0], anchors, false);

                // Assert
                try {
                    assertMeasured(outfit, anchors);
                } catch (AssertionError e) {
                    failures.add(layer + ": " + e.getMessage());
                }
            }
            assertThat(failures).isEmpty();
        }

        /**
         * When a kind with a row meets a model that lacks the row's part (a dragon outfit asked of a model with no
         * {@code head} or {@code body}), should it fall back to the measured anchors and not throw.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void aRowWhosePartIsMissingFallsBackToTheMeasuredAnchors() {
            // Arrange
            GearAnchors anchors = BakedModels.anchors(ModelLayers.SILVERFISH);

            // Act
            List<KindFits.Outfit> outfits = List.of(
                    KindFits.outfit(KindFits.Row.ENDER_DRAGON, anchors, false),
                    KindFits.outfit(KindFits.Row.WITHER, anchors, false),
                    KindFits.outfit(KindFits.Row.SHULKER, anchors, false),
                    KindFits.outfit(KindFits.Row.GUARDIAN, anchors, false),
                    KindFits.outfit(KindFits.Row.SHEEP, anchors, true));

            // Assert
            for (KindFits.Outfit outfit : outfits) {
                assertThat(outfit.chest().path()).isEmpty();
                assertThat(outfit.head().path()).isEmpty();
            }
        }
    }
}
