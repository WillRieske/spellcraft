# NeoForge API notes (26.3.0.23-beta, with the changes of 26.4.1.5-beta in §33)

**§1-§32 were verified on 26.3 and quote its line numbers. §33 says what 26.4.1 changed; where they disagree, §33 wins.
§34 to §36 were verified on 26.4.1 and quote its line numbers.**

Verified against the decompiled sources (`build/mc-src`, unpacked from
`build/moddev/artifacts/minecraft-patched-26.3.0.23-beta-sources.jar`; NeoForge classes from
`build/nf-src`, unpacked from the Gradle-cache `neoforge-26.3.0.23-beta-sources.jar`) on 2026-09-28.
Re-verify after any NeoForge/Minecraft bump: each fact below is a premise of the Upside-Down design.

Paths are relative to `build/mc-src` (vanilla, patched) or `build/nf-src` (NeoForge).

## 1. Camera roll hook (Tasks 5, 8)

Verified.

- `net/minecraft/client/Camera.java:270-271` posts
  `new ViewportEvent.ComputeCameraAngles(this, partialTicks, entity.getViewYRot(partialTicks), entity.getViewXRot(partialTicks), 0)`.
- `Camera.java:273`: `this.setRotation(cameraSetup.getYaw(), cameraSetup.getPitch(), cameraSetup.getRoll());`
- `Camera.java:357-364`: `setRotation(float yRot, float xRot, float roll)` calls
  `this.rotation.rotationYXZ(PI - yRot*k, -xRot*k, -roll*k)` (line 361), then `FORWARDS.rotate`,
  `UP.rotate(this.rotation, this.up)` (363) and `LEFT.rotate` (lines 362-364). So roll also rotates `UP` and `LEFT`.
- `Camera.java:353-354`: the 2-arg `setRotation(yRot, xRot)` is deprecated and forwards roll 0.
- F5-front (mirrored): `Camera.java:284` `this.setRotation(this.yRot + 180.0F, -this.xRot, -this.roll);`
  Front view negates the roll, so `turn`/strafe compensation is exact only at 0 and 180 degrees there.
  **Accepted limitation.**
- Event class: `net/neoforged/neoforge/client/event/ViewportEvent.java:240` `ComputeCameraAngles`;
  ctor line 246 `(Camera, float renderPartialTicks, float yaw, float pitch, float roll)`; `getPartialTick()` at line 64.

Roll-axis derivation (Task 5's property test relies on it): with `r` = roll, the screen's right axis is
`(cos r, -sin r)` and up axis is `(sin r, cos r)` in the unrolled frame. A mouse delta `(dx, dy)` therefore
moves the gaze by `(dx*cos r - dy*sin r, dx*sin r + dy*cos r) = (dx', dy')`; `dy'` is fed to `turn` unchanged.

## 2. Minecart exception (Task 8)

Verified. `Camera.java:259-268`: the branch for `Minecart` passenger with `NewMinecartBehavior`
(`cartHasPosRotLerp()`) calls 2-arg `setRotation` (line 267) and `getCartLerpPosition` (268) and does **not**
post the event. The event is posted only in the `else` branch (line 269 onward). Roll is not applied
while riding a new-behavior minecart with lerp active.

## 3. Sound listener (no code needed)

Verified. `net/minecraft/client/sounds/SoundEngine.java:520`:
`new ListenerTransform(camera.position(), new Vec3(camera.forwardVector()), new Vec3(camera.upVector()))`.
`Camera.upVector()` is at `Camera.java:495`, so roll reaches stereo with no code.

## 4. Mouse (Task 6, Mixin)

Verified. `net/minecraft/client/MouseHandler.java`:

- line 350: `var event = net.neoforged.neoforge.client.ClientHooks.getTurnPlayerValues(sensitivity, smoothCamera);`
  (only sensitivity / cinematic mode; a Mixin is required).
- line 375 (inside `if (this.minecraft.player != null)`):
  `this.minecraft.player.turn(this.minecraft.options.invertMouseX().get() ? -xo : xo, this.minecraft.options.invertMouseY().get() ? -yo : yo);`
  The `LocalPlayer.turn(DD)V` invoke is the Mixin target (`@Redirect`/`@WrapOperation` on that call, `require = 1`).
  Arguments are the invert-adjusted `xo`, `yo` expressions above.

## 5. Movement input (Task 9)

Verified.

- `net/minecraft/client/player/ClientInput.java:10` `public Input keyPresses = Input.EMPTY;`
  line 11 `protected Vec2 moveVector = Vec2.ZERO;`
- `KeyboardInput.java:27` `this.keyPresses = new Input(...)` and `:38` `this.moveVector = new Vec2(leftImpulse, forwardImpulse).normalized();`
  Both reassigned in `tick()` every tick, so edits never accumulate.
- `net/minecraft/client/player/LocalPlayer.java:812-813`: `this.input.tick();` then
  `net.neoforged.neoforge.client.ClientHooks.onMovementInputUpdate(this, this.input);`
  (`ClientHooks.java:474-475` posts `MovementInputUpdateEvent(player, input)`; event class at
  `net/neoforged/neoforge/client/event/MovementInputUpdateEvent.java:24`, `getInput()` line 36).
- `moveVector` is `protected` in `ClientInput`: open it with the access transformer per plan Task 9 Step 2
  (`public net.minecraft.client.player.ClientInput moveVector` in `META-INF/accesstransformer.cfg`).
  Do not add a Mixin accessor.
- `keyPresses` is public and its type is a record: `net/minecraft/world/entity/player/Input.java:6`
  `public record Input(boolean forward, boolean backward, boolean left, boolean right, boolean jump, boolean shift, boolean sprint)`,
  so replace `keyPresses` whole with a new `Input`.

## 6. GameTest API (Task 7) - API shape

Recorded with one difference from the plan text: `TestData` is generic. Task 7 uses `new TestData<>(...)`
(diamond), so the plan's existing code compiles unchanged.

- `net/minecraft/gametest/framework/TestData.java:15` `public record TestData<EnvironmentType>(...)`.
- `TestData.java:51` `public TestData(EnvironmentType environment, Identifier structure, int maxTicks, int setupTicks, boolean required)`
  (also line 47 with a trailing `Rotation`). For instances the type argument is
  `Holder<TestEnvironmentDefinition<?>>`.
- `FunctionGameTestInstance.java:22`
  `public FunctionGameTestInstance(ResourceKey<Consumer<GameTestHelper>> function, TestData<Holder<TestEnvironmentDefinition<?>>> info)`.
- `net/minecraft/core/registries/BuiltInRegistries.java:368`
  `public static final Registry<Consumer<GameTestHelper>> TEST_FUNCTION`.
- NeoForge `net/neoforged/neoforge/event/RegisterGameTestsEvent.java:39,43` `registerEnvironment(Identifier, ...)` returns
  `Holder<TestEnvironmentDefinition<?>>`; `:49` `registerTest(Identifier, Function<TestData<Holder<...>>, GameTestInstance>, TestData<Holder<...>>)`;
  `:53` `registerTest(Identifier, GameTestInstance)`.
- `GameTestHelper.java` (in mc-src): `makeMockServerPlayerInLevel()` line 398, `assertValueEqual(N, N, String|Component)` lines 1095/1099,
  `assertFalse(boolean, String|Component)` lines 1115/1119.

## 7. Item / effect API (Tasks 8, 10) - API shape

Verified as planned.

- `net/minecraft/world/item/Item.java:226` `public InteractionResult use(Level level, Player player, InteractionHand hand)`.
- `ItemCooldowns.java:54` `public void addCooldown(ItemStack item, int time)` (also `:58` by `Identifier` cooldown group).
- `net/minecraft/world/effect/MobEffect.java:56` `protected MobEffect(MobEffectCategory category, int color)`
  (also `:65`, `:75` with particle args). Subclass to construct.
- `MobEffectInstance.java:65` `public MobEffectInstance(Holder<MobEffect>, int duration, int amplifier, boolean ambient, boolean visible, boolean showIcon)`.
- Cooldown gate: `ServerPlayerGameMode.java:352-359` `useItem` returns `InteractionResult.PASS` when
  `player.getCooldowns().isOnCooldown(itemStack)` (`ItemCooldowns.java:17`), before `itemStack.use` (`:366`) runs. So
  `Item.use` never sees a cast during a cooldown; the mod needs no cooldown check of its own. GameTests must go
  through `player.gameMode.useItem` to exercise the gate; calling `Item.use` directly bypasses it.
- Milk: there is no `MilkBucketItem` class; milk is `Items.MILK_BUCKET` (`Items.java:1978-1980`) using
  `DataComponents.CONSUMABLE` = `Consumables.MILK_BUCKET`.
- Task 7's call `Items.MILK_BUCKET.finishUsingItem(new ItemStack(Items.MILK_BUCKET), helper.getLevel(), player)`
  works in 26.3, provided the level is a server level (`helper.getLevel()` is):
  `Item.java:251-254` `finishUsingItem` reads `DataComponents.CONSUMABLE` and returns `consumable.onConsume(level, entity, itemStack)`;
  `Consumable.java:86-88` runs each on-consume effect when `!level.isClientSide()`;
  `Consumables.java:65` `MILK_BUCKET = defaultDrink().onConsume(ClearAllStatusEffectsConsumeEffect.INSTANCE).build()`;
  `consume_effects/ClearAllStatusEffectsConsumeEffect.java:21-22` `apply` returns `user.removeAllEffects()`
  (`LivingEntity.java:1000`, which returns false on the client). The `ServerPlayer` branch
  (`Consumable.java:80-83`) only awards stats and triggers criteria.

## 8. Identity (Task 9/10)

Verified. `net/minecraft/world/entity/Entity.java:435-436`:
`public boolean equals(Object obj) { return obj instanceof Entity entity ? entity.getId() == this.getId() : false; }`
Player-identity checks need `==` with a `ReferenceEquality` suppression (plus a comment why).

## 9. Mixin coverage (Task 10)

Client Mixins are not exercised headlessly (runData does not load `MouseHandler`, checked 2026-09-28).
`require = 1` makes a missing target fail at client startup; the playtest (`runClient`) is the check.

Evidence: with `systemProperty 'mixin.debug.export', 'true'` temporarily added to `neoForge.runs.data`,
`./gradlew runData` succeeded (Mixin ran with `Env=CLIENT`), then

```text
$ find . -path "*/.mixin.out/*" -name "MouseHandler.class" -not -path "./build/*"
(no output)
```

The `build.gradle` change was reverted.

`compatibilityLevel`: `JAVA_25` in `spellcraft.mixins.json` is accepted by Mixin 0.8.7 (debug log:
"Compatibility level JAVA_25 specified by spellcraft.mixins.json is higher than the maximum level supported by
this version of mixin (JAVA_13). Compatibility level set to JAVA_25"), so no fallback to `JAVA_21` was needed.
`com.llamalad7.mixinextras` (0.5.5, bundled with NeoForge) resolves.

## 10. Effect cures: there is no cure API in 26.3 (Infinity task)

Verified 2026-09-29. `build/nf-src` has no `EffectCure`/`EffectCures`/`fillEffectCures`.

- Milk: `Consumables.MILK_BUCKET` → `ClearAllStatusEffectsConsumeEffect`
  (`world/item/consume_effects/ClearAllStatusEffectsConsumeEffect.java`, `apply` returns `user.removeAllEffects()`).
- Totem: `world/item/component/DeathProtection.java:25-27` `TOTEM_OF_UNDYING` includes
  `new ClearAllStatusEffectsConsumeEffect()`; applied from `LivingEntity.checkTotemDeathProtection` (`:1465`).
- `/effect clear`: `server/commands/EffectCommands.java:211` `removeAllEffects()`; `:224` `removeEffect(holder)`.
- `LivingEntity.removeAllEffects` (`:1000-1017`) posts `MobEffectEvent.Remove` per effect; the event has no cause.
- So "immune to milk and totem, removable by command" = a Mixin on `ClearAllStatusEffectsConsumeEffect.apply`
  wrapping the `LivingEntity.removeAllEffects()Z` call.

## 11. Abilities and the creative inventory (Infinity task)

- `Player.hasInfiniteMaterials()` (`world/entity/player/Player.java:1360`) is `abilities.instabuild`.
- `ServerGamePacketListenerImpl.handleSetCreativeModeSlot` (`:2128-2152`) accepts the slot only if
  `player.hasInfiniteMaterials()`; `inventoryMenu` slot 36 = hotbar 0.
- `InventoryScreen.init`/`containerTick` (`client/gui/screens/inventory/InventoryScreen.java:37-60`) swap to
  `CreativeModeInventoryScreen` when `hasInfiniteMaterials()`: no client code needed.
- `GameType.updatePlayerAbilities` (`world/level/GameType.java:68-86`): survival/adventure → `mayfly`,
  `instabuild`, `invulnerable`, `flying` all false; creative → first three true; spectator → mayfly, invulnerable,
  flying true.
- `ServerPlayer.onUpdateAbilities` (`:1859`) sends `ClientboundPlayerAbilitiesPacket`; `setGameMode` (`:1870`)
  rewrites abilities; `gameMode()` (`:1897`).

## 12. Death and respawn (Infinity task)

- `ServerPlayer.die` (`:928`): `CommonHooks.onLivingDeath` (`:930`, `LivingDeathEvent`, cancellable) runs before
  `dropAllDeathLoot` (`:968`).
- `Player.dropEquipment` (`:567-575`): only if `!KEEP_INVENTORY`: `destroyVanishingCursedItems()` (by
  `EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP`) then `inventory.dropAll()`.
- XP: `Player.java:1674`, and `isAlwaysExperienceDropper` → orbs drop on death.
- `ServerPlayer.restoreFrom(old, restoreAll)` (`:1720-1767`): `setGameModeForPlayer(old mode)` resets abilities
  (`:1723`); inventory transferred only with `KEEP_INVENTORY` or spectator (`:1739`); fires
  `PlayerEvent.Clone(new, old, wasDeath = !restoreAll)` at `:1767`.
- `PlayerList.respawn(ServerPlayer, boolean keepAllPlayerData, Entity.RemovalReason)` (`server/players/PlayerList.java:402`).
- `Inventory`: `INVENTORY_SIZE = 36`, `getSelectionSize() = 9`, `SLOT_OFFHAND = 40`, armor 36-39, body 41,
  saddle 42 (`world/entity/player/Inventory.java:31-50`).
- Game rules: `world/level/gamerules/GameRules.java` `get(GameRule)` (`:124`), `set(GameRule, T, MinecraftServer)` (`:133`);
  `GameRules.KEEP_INVENTORY`.

## 13. Data attachments (Infinity task)

- `attachment/AttachmentType.java`: `builder(Supplier)` (`:109`), `Builder.serialize(MapCodec)` (`:198`),
  `copyOnDeath()` (`:237`, not used). Register in `NeoForgeRegistries.ATTACHMENT_TYPES`.
- `IAttachmentHolder`: `getData(Supplier)`, `setData(Supplier, T)`, `removeData(Supplier)`.

## 14. GameTest players (all tasks)

- `GameTestHelper.makeMockServerPlayerInLevel()` (`:397-409`) returns a `ServerPlayer` whose `gameMode()` is
  hard-coded to `CREATIVE`. Our `MockPlayers.inLevel(helper, GameType)` copies its connection setup
  (`CommonListenerCookie.createInitial`, `Connection(PacketFlow.SERVERBOUND)`, `EmbeddedChannel`,
  `PlayerList.placeNewPlayer`) without the override, then calls `setGameMode`.
- `ServerPlayer.teleportTo(ServerLevel, x, y, z, Set<Relative>, yRot, xRot, resetCamera)` (`:1824`).
- A mock player is invulnerable (damage and `kill()` do nothing) until `connection.markClientLoaded()`:
  `ServerPlayer.isInvulnerableTo` (`:1375`) is true while `!connection.hasClientLoaded()`. `MockPlayers.inLevel`
  calls it. After a dimension change also call `player.hasChangedDimension()` (clears `isChangingDimension`,
  same check) and `markClientLoaded()` again before killing.
- `PlayerList.respawn(dead, false, RemovalReason.KILLED)` works for mock players and fires `PlayerEvent.Clone`
  (Infinity death GameTests G2-G6, G10, G11 use it; no fallback needed).

## 15. Enchanting table (scribing task)

- `world/inventory/EnchantmentMenu.java`: private `enchantSlots` (`:34`), `access`, `enchantmentSeed`; public
  `costs`, `enchantClue`, `levelClue`, all synced by `DataSlot.shared` (`:72-82`).
- `slotsChanged(Container)` (`:85-131`): non-enchantable items take the `else` branch, which zeroes the costs.
  This runs on both sides; the client's `access` is `ContainerLevelAccess.NULL`.
- `clickMenuButton(Player, int)` (`:135-181`): checks lapis (`currency.getCount() < buttonId + 1`) and levels,
  waived by `hasInfiniteMaterials()`, then does all work in one `this.access.execute(BiConsumer)` call.
  The client calls it first (`EnchantmentScreen.mouseClicked`, `:84`) and sends the click only if it returns true.
- `EnchantmentScreen.java:114`: the option looks disabled when `enchantClue[i] == -1` (NeoForge patch).
  The tooltip is built in `extractRenderState` (`:152-205`) and set with
  `GuiGraphicsExtractor.setComponentTooltipForNextFrame(Font, List, int, int)`, which keeps the first
  tooltip per frame (`client/gui/GuiGraphicsExtractor.java:1173`).
- `AbstractContainerScreen.topPos` is `protected` (`:50`), but NeoForge patches in a public `getTopPos()` (`:624`): use that, no access transformer.

## 16. Config lists and randomness (scribing task)

- `ModConfigSpec.Builder.defineList(List<String> path, Supplier<List<? extends T>>, Supplier<T>, Predicate<Object>, Range<Integer> sizeRange)` (`common/ModConfigSpec.java:621`); `Range.of(int, int)` (`:1014`).
- `util/RandomSource.java:10` does not extend `java.util.random.RandomGenerator`, so the pure core takes a `Dice`.

## 17. Scroll effects (framework task)

- `ParticleTypes.LARGE_SMOKE` (`core/particles/ParticleTypes.java:105`), `SoundEvents.FIRE_EXTINGUISH` (`sounds/SoundEvents.java:636`).
- `ServerLevel.sendParticles(T, x, y, z, count, xDist, yDist, zDist, speed)` (`:1355`);
  `Level.playSound(@Nullable Entity, x, y, z, SoundEvent, SoundSource, volume, pitch)` (`:434`).
- `Player.sendOverlayMessage(Component)` (`:1414`) writes to the action bar.

## 18. Fire blocks, level attachments and allies (Trailing task)

Verified 2026-11-04 against the same unpacked sources.

- `world/level/block/BaseFireBlock.java`: ctor `:32` `(BlockBehaviour.Properties, float fireDamage)`;
  `entityInside(BlockState, Level, BlockPos, Entity, InsideBlockEffectApplier, boolean isPrecise)` `:128-132`
  applies `CLEAR_FREEZE`, `FIRE_IGNITE`, then
  `runAfter(FIRE_IGNITE, e -> e.hurt(e.level().damageSources().inFire(), this.fireDamage))` (`:131`);
  `fireIgnite(Entity)` `:134` skips `fireImmune()` entities (`Entity.java:1614`); `onPlace` `:150-165`, whose whole
  body is guarded by `!oldState.is(state.getBlock())`, calls `PortalShape.findEmptyPortalShape` (through
  `EventHooks.onTrySpawnPortal`, `:154`) in the Overworld/Nether (**lights portals**) and then removes the block if
  `!canSurvive`. A subclass that must not light portals overrides `onPlace`, keeping that guard and the
  `!canSurvive` → `removeBlock(pos, false)` tail.
- `SoulFireBlock.java`: `canSurvive` `:32-34` requires `BlockTags.SOUL_FIRE_BASE_BLOCKS` below (`canSurviveOnBlock`
  `:36`), so vanilla soul fire cannot sit on ordinary ground; `updateShape` `:18-29` returns air when it can't
  survive. Fire damage 2.0 (`:14`).
- `Blocks.java:1368-1379` `SOUL_FIRE` properties: `mapColor(COLOR_LIGHT_BLUE)`, `replaceable()`, `noCollision()`,
  `instabreak()`, `lightLevel(state -> 10)`, `sound(SoundType.WOOL)`, `pushReaction(PushReaction.POPPED)`.
- TNT by fire: the only path from a fire block is `FireBlock.java:235` `oldState.onCaughtFire(...)` inside the
  fire's scheduled tick (`checkBurnOut`). TNT's other ignition paths involve no fire block: redstone
  (`TntBlock.java:46,54` `hasNeighborSignal`), breaking unstable TNT (`:62`), flint and steel or a fire charge
  (`:109`) and burning projectiles (`:134`). A fire block with no scheduled tick never ignites TNT and never
  spreads; a burning arrow shot by a mob standing in a flame still can, as in vanilla.
- `BlockTags.FIRE` users (`grep -rn "BlockTags.FIRE\b" build/mc-src`): `NodeEvaluator.java:99` (mobs path
  around it), `AbstractThrownPotion.java:124` (water bottles extinguish), `FallingBlock.java:60`,
  `PortalShape.java:167`, `Cushion.java:130`, `ShearsItem.java:54`, `PistonBaseBlock.java:284`,
  `SculkVeinBlock.java:164`, `VanillaBlockTagsProvider.java:212,246` (also in `DRAGON_TRANSPARENT`).
- Render layer: `client/renderer/chunk/ChunkSectionLayer.java:31-37` `byTransparency(Transparency)` and
  `client/resources/model/geometry/BakedQuad.java:99` pick the layer from the texture's transparency. There is no
  `ItemBlockRenderTypes` or `render_type` field in 26.3 (`grep -rn render_type build/mc-src build/nf-src` → none),
  so a block that reuses `minecraft:block/soul_fire_*` models renders cutout with no client code.
- Level attachments: `world/level/Level.java:94` `Level extends net.neoforged.neoforge.attachment.AttachmentHolder`;
  `ServerLevel.java:318` calls `LevelAttachmentsSavedData.init(this)`; `LevelAttachmentsSavedData.java:62-65`
  `isDirty()` returns `true` ("Always re-save"), so an attachment value mutated in place is saved on every world
  save. `IAttachmentHolder.java:46` `getData(Supplier<AttachmentType<T>>)` creates the default on first read.
  `AttachmentType.java:210` `Builder.serialize(MapCodec<T>, Predicate<? super T> shouldSerialize)` skips saving
  values the predicate rejects (used so an empty ledger is not written for every level).
- Ticks: `event/tick/LevelTickEvent.java:61` `Post` (per level, `getLevel()` `:41` returns `Level`);
  `event/tick/PlayerTickEvent.java:52` `Post`. `PlayerEvent.java:480` `PlayerLoggedOutEvent`;
  `event/server/ServerStoppedEvent.java` (game bus) for clearing server-wide static state.
- Allies: `Entity.java:2879-2885` `isAlliedTo(Entity)` is `final`: `this == other || considersEntityAsAlly(other)
  || other.considersEntityAsAlly(this)` (false for `null`), and `considersEntityAsAlly` is the team check
  (`isAlliedTo(other.getTeam())`; the `isAlliedTo(Team)` overload is at `:2887`);
  `TamableAnimal.java:209-222` overrides it: a tamed animal considers its root owner (and the owner's allies) allies.
  `TamableAnimal.getTeam()` (`:192-206`) also returns the owner's team, so a pet of a teamed owner is allied through
  the team path too; a pet test must use an owner with no team to exercise the tame path.
- Entity state: `Entity.java:737` `onGround()`, `:2774` `isPassenger()`, `:3866` `blockPosition()`, `:696`
  `setOnGround(boolean)`, `:2504` `startRiding(Entity, boolean force, boolean sendEventAndTriggers)`,
  `:660` `igniteForSeconds(float)`, `:676` `getRemainingFireTicks()`; `Player.java:1721` `isSpectator()`.
  `ServerPlayer.java:1866` `level()` returns `ServerLevel`. `Level.java:689` `isLoaded(BlockPos)`.
- Test entry points: `BlockBehaviour.BlockStateBase` `entityInside(Level, BlockPos, Entity, InsideBlockEffectApplier,
  boolean)` `:773` and `randomTick(ServerLevel, BlockPos, RandomSource)` `:769` are public;
  `InsideBlockEffectApplier.StepBasedCollector` (`world/entity/InsideBlockEffectApplier.java:32`) collects the
  effects and `applyAndClear(Entity)` runs them. `BlockBehaviour.BlockStateBase.canBeReplaced()` `:840` (no-arg)
  reads the `replaceable` property; `isFaceSturdy(BlockGetter, BlockPos, Direction)` `:893`.
- Registration: `DeferredRegister.Blocks.registerBlock(String, Function<Properties, B>, Supplier<Properties>)`
  (`registries/DeferredRegister.java:433`) sets the block id on the properties.
- GameTest helpers used: `TamableAnimal.tame(Player)` `:170`; `Scoreboard.addPlayerTeam(String)` `:249`,
  `addPlayerToTeam(String, PlayerTeam)` `:272`, `removePlayerTeam(PlayerTeam)` `:262`;
  `GameTestHelper.assertValueEqual(N, N, String)` `:1095`; `Vec3.atBottomCenterOf(Vec3i)` `:61`.
- Chunk loading (stale flames, fix passes 2 and 3): `Level.java:369-376` `getBlockState` calls `getChunk(x, z)`
  (`:208-210`), which is `getChunk(x, z, ChunkStatus.FULL)` and so `LevelReader.java:133-135`
  `getChunk(x, z, status, true)`: **reading a block in an unloaded chunk loads (or generates) it synchronously**;
  `ServerChunkCache.java:144-178` schedules the load and `managedBlock`s the server thread until it is done (`:169`),
  and `Level.java:213-219` throws if that load fails. **`isLoaded` means "ticketed", not "ready"**: `Level.java:689-693`
  `isLoaded(BlockPos)` is `isInValidBounds(pos)` and then `getChunkSource().hasChunk(chunkX, chunkZ)`, and
  `ServerChunkCache.java:262-267` `hasChunk` only checks that the visible chunk holder's ticket level has reached FULL
  (`chunkAbsent`, `:258-260`). That is true as soon as the ticket is added, while the load may still be running, and a
  block read then waits for it. `ServerChunkCache.java:180-210` `getChunkNow(chunkX, chunkZ)` (`@Nullable LevelChunk`,
  declared on `ChunkSource.java:16`) is the readiness test: a lookup in the 4-entry cache and the chunk holder that
  returns the chunk only at FULL status (`getChunkIfPresent(ChunkStatus.FULL)`, `:201`), or NeoForge's
  `currentlyLoading` chunk while it is being promoted on the server thread (`:200`, set in
  `ChunkStatusTasks.java:202-215`), and `null` otherwise; it never loads or waits, and returns `null` off the server
  thread (`:182-184`). `ServerLevel.java:1245` `getChunkSource()` returns `ServerChunkCache`. Code that must neither
  load nor wait for a chunk checks `getChunkNow(...) != null` before any `getBlockState`/`setBlock`/`removeBlock`;
  `BlockPos.getX(long)`/`getZ(long)` (`core/BlockPos.java:69,77`) and `SectionPos.blockToSectionCoord(int)`
  (`core/SectionPos.java:81`) give the chunk coordinates from a packed position. Tests that prove nothing was loaded
  still assert `isLoaded` is false (the stronger claim: not even ticketed).
- Build limits: `Level.java:182-184` `isInValidBounds(BlockPos)` is build height plus the horizontal chunk limit;
  `getBlockState` returns `VOID_AIR` outside it (`:370-372`, which passes `isAir()`) and `setBlock` returns `false`
  (`:223-226`; `LevelWriter.java:16-17` the 3-argument overload returns the same boolean).
- `Codec.optionalFieldOf(name, default)` (DataFixerUpper 10.0.21 sources, `com/mojang/serialization/Codec.java:274`,
  `:303-308`; not in `build/mc-src`: unzip `datafixerupper-10.0.21-sources.jar` from the Gradle cache): decoding a
  missing field yields the default (`codecs/OptionalFieldCodec.java:30-33`), so a save written before the field
  existed still loads; encoding a value **equal to the default omits the field** (`Objects.equals(a, defaultValue)
  ? Optional.empty()`). It is not lenient: a present but malformed field fails the decode. `RecordCodecBuilder.mapCodec`
  (`codecs/RecordCodecBuilder.java:75`) builds the `MapCodec` that `AttachmentType.Builder.serialize` takes.
- Attachment saving (G27): `AttachmentHolder.java:120-137` `serializeAttachments(ValueOutput)` is public and final;
  for each serializable attachment it writes `tag.child(<type id>)` and `discard`s that key when the serializer
  returns false. `AttachmentType.java:210-227`: the `serialize(MapCodec, Predicate)` serializer returns false when
  the predicate rejects the value, else `output.store(codec, value)` (the map codec's fields go straight into the
  child). `LevelAttachmentsSavedData.java:46-48` saves a level through `TagValueOutput.createWithContext(reporter,
  registryAccess)` (`world/level/storage/TagValueOutput.java:27`) and `buildResult()` (`:159`), the same calls a
  test can make on `ServerLevel` (it inherits `serializeAttachments` from `Level`).
- **NeoForge loads the chunk an entity moves into**: `Entity.java:3983-3986` (end of `setPosRaw`, "Neo: ensure
  target chunk is loaded") calls `level.getChunk(x >> 4, z >> 4)` for any server entity that is added to its level
  and not removed. Every move goes through it (`setPos` `:486`, `teleportSetPosition` `:3298-3300`, and so
  `ServerPlayer.teleport` `ServerPlayer.java:1176-1197` within a level), so teleporting a player to a far spot loads
  that spot's chunk. A test that needs a player standing in an unloaded chunk uses a `discard()`ed player.
  `Entity.setOnGround` `:696-699` runs `checkSupportingBlock`, whose collision lookup does not load chunks.
- Ally overrides that matter to a team-less entity and a player (for the `isSpared` fast path):
  `TamableAnimal.java:209-222` (an `OwnableEntity`, `:34`) and `Allay.java:160-163` (`isLikedPlayer`, the
  `LIKED_PLAYER` brain memory, `MemoryModuleType.java:136`). `AbstractIllager.java:31-38` allies only
  `#illager_friends` (illagers) and `Evoker.java:81-99` its vexes. `Team.isAlliedTo(null)` is false
  (`world/scores/Team.java:17-19`). `EntityGetter.java:113-122` `getPlayerByUUID` scans the level's player list.
- Test entry points (fix pass 2): `BlockBehaviour.BlockStateBase.tick(ServerLevel, BlockPos, RandomSource)` `:765` is
  public; `PlayerEvent.PlayerLoggedOutEvent(Player)` (`PlayerEvent.java:481`) and `ServerStoppedEvent(MinecraftServer)`
  (`event/server/ServerStoppedEvent.java:18`) have public constructors; `GameTestHelper.runAfterDelay(long,
  Runnable)` `:964`, `getBlockState(BlockPos)` `:111` (relative); `CompoundTag.contains(String)` `:293`,
  `getCompoundOrEmpty(String)` `:373`; `ProblemReporter.DISCARDING` (`util/ProblemReporter.java:19`). The GameTest
  server uses `WorldPresets.FLAT_ALL_DIMENSIONS` (`GameTestServer.java:127`), so it has a Nether.

## 19. Evoker spells, synced effect particles, keys, packets and enum extensions (Evoking task)

Verified 2026-11-06 against the same unpacked sources, plus FML `loader-12.0.0-sources.jar` unpacked to
`build/fml-src`.

- Evoker timings: `monster/illager/Evoker.java` `EvokerAttackSpellGoal.getCastingTime` 40, `getCastingInterval` 100
  (`:135-142`); `EvokerSummonSpellGoal` 100 / 340 (`:244-251`); warmup `SpellcasterIllager.java`
  `SpellcasterUseSpellGoal.getCastWarmupTime` 20 (`:219-221`); `start()` sets `spellCastingTickCount = getCastingTime()`
  and plays the prepare sound (`:196-206`) and sets `nextAttackTickCount = tickCount + getCastingInterval()` (`:199`,
  so the interval counts from the press); `canUse` (`:185`) refuses while `isCastingSpell()` or before
  `nextAttackTickCount`; `tick()` performs when the warmup hits 0 and plays `getCastingSoundEvent`
  (`:209-215`). Fang placement: `Evoker.createSpellEntity` (`:176-204`) walks down from `BlockPos.containing(x, maxY,
  z)` while `y >= floor(minY) - 1` until the block below `isFaceSturdy(UP)`, adds the cell's collision-shape top, and
  spawns `new EvokerFangs(level, x, y + topOffset, z, angle, delayTicks, evoker)`; `minY = min(target.y, evoker.y)`,
  `maxY = max(...) + 1` (`:147-149`); the line pattern's delay is the block index (`:161-173`). Vex summon
  (`:254-275`): `offset(-2 + random(5), 1, -2 + random(5))` (`:259`), `EntityTypes.VEX.create(level, MOB_SUMMONED)`,
  `snapTo(pos, 0, 0)`, `finalizeSpawn(level, difficultyAt(pos), MOB_SUMMONED, null)`, `setOwner(this)`,
  `setBoundOrigin(pos)`, `setLimitedLife(20 * (30 + random(90)))`, team join, `addFreshEntityWithPassengers`.
- Casting particles: `SpellcasterIllager.tick` (`:81-115`): `bodyAngle = yBodyRot·π/180 + cos(tickCount·0.6662)·0.25`,
  hands at `(x ± cos·0.6·scale, y + 1.8·scale, z ± sin·0.6·scale)`, `ColorParticleOption.create(ENTITY_EFFECT, r, g, b)`;
  colors `SUMMON_VEX(0.7, 0.7, 0.8)`, `FANGS(0.4, 0.3, 0.35)` (`:124-125`). Arm pose: `IllagerModel.java:128-136`
  SPELLCASTING: `xRot = cos(ageInTicks·0.6662)·0.25`, `rightArm.zRot = 3π/4`, `leftArm.zRot = −3π/4`.
- `EvokerFangs.java`: ctor `(Level, x, y, z, rotationRadians, warmupDelayTicks, LivingEntity owner)` (`:35-41`);
  the bite at `warmupDelayTicks == -8` over `getBoundingBox().inflate(0.2, 0, 0.2)` (`:87-91`); `dealDamageTo`
  skips the owner and `owner.isAlliedTo(entity)`, hurts with `indirectMagic(this, owner)` for 6 (`:104-120`);
  reads `Warmup` (`:58`) and saves it (`:64`). So a fang's damage source has `getDirectEntity()` = the fangs and `getEntity()` = the owner.
- `Vex.java`: `setOwner(Mob)` (`:177`) cannot take a player; target goals = `HurtByTargetGoal(Raider)`,
  `VexCopyOwnerTargetGoal`, `NearestAttackableTargetGoal<Player>` (`:93-95`); `setLimitedLife` (`:181`),
  `setBoundOrigin` (`:149`), `getBoundOrigin` (`:145`); saves `life_ticks` while limited (`:128-130`) and `owner`
  through `EntityReference.store` (`:132`); `Vex` is an `OwnableEntity` whose `considersEntityAsAlly` is **not**
  overridden (only `Evoker.considersEntityAsAlly` knows its vexes, `Evoker.java:81-99`). `Mob.goalSelector` and
  `targetSelector` are public (`Mob.java:135-136`); `GoalSelector.removeAllGoals(Predicate)` (`:32`),
  `getAvailableGoals()` (`:109`), `WrappedGoal.getGoal()` (`:84`).
- Targeting: `NearestAttackableTargetGoal(Mob, Class<T>, boolean mustSee, TargetingConditions.Selector)` (`:25`)
  builds `forCombat().range(getFollowDistance())` **at construction** (`:40`), and `TargetGoal.getFollowDistance`
  is the `FOLLOW_RANGE` attribute (`:74-76`): set the attribute before adding the goal.
  `TargetingConditions.test` (`:59-96`): `canBeSeenByAnyone`, the selector, `targeter.canAttack(target)`
  (`LivingEntity.java:974-976` → `canBeSeenAsEnemy` = `!isInvulnerable() && canBeSeenByAnyone()`, `:978-984`;
  `Player.java:745-746` adds `!abilities.invulnerable`, so creative and spectator players are never enemies),
  `isAlliedTo`, range, line of sight. Nothing there checks `attackable()`: `ArmorStand.attackable()` is false
  (`:622-624`) and the vindicator's goal adds `target.attackable()` to its selector (`Vindicator.java:209`).
- Effect sync: `LivingEntity.DATA_EFFECT_PARTICLES` is `private static final EntityDataAccessor<List<ParticleOptions>>`
  (`:188`); `updateSynchronizedMobEffectParticles` (`:923-932`) fills it with the particle options of every effect the
  `EffectParticleModificationEvent` leaves visible (default `effect.isVisible()`, `EffectParticleModificationEvent.java:32`);
  the client spawns one of them at a random body position with chance 1/4 per tick (`:892-900`). Effects themselves
  reach only the entity's own client (`ServerPlayer.java:1783,1795`), passengers (`LivingEntity.java:1127`) and
  pairing (`PlayerList.java:488-492`), so the synced particle list is the only vanilla channel that tells other clients
  about an effect. `MobEffect(MobEffectCategory, int color, Function<MobEffectInstance, ParticleOptions>)`
  (`MobEffect.java:75`) is NeoForge's lazy particle constructor. `MobEffectInstance(effect, duration, amplifier,
  ambient, visible, showIcon)` (`:65`); the HUD draws only `showIcon()` effects (`Hud.java:552`); the inventory list
  filters through `IClientMobEffectExtensions.isVisibleInInventory` (`ClientHooks.java:589-591`), registered with
  `RegisterClientExtensionsEvent.registerMobEffect(extensions, Holder<MobEffect>...)` (`:86`).
- Particles: `SimpleParticleType(boolean overrideLimiter)` is public (`:11`);
  `RegisterParticleProvidersEvent.registerSpecial(ParticleType<T>, ParticleProvider<T>)` (`:49`), whose provider may
  return `null`; `ParticleResources.reload` loads only the `particles/*.json` it lists (`:214-231`), so a special
  type needs no json. `ColorParticleOption.create(ParticleType<ColorParticleOption>, float, float, float)` (`:52`).
- Keys: 26.3 key codes are SDL scancodes: `InputConstants.KEY_F = 9`, `KEY_V = 25` (`InputConstants.java:46,62`);
  `Options.java:676` binds swap-offhand to 9 (F) and `:736` `key.debug.dumpVersion` to 25 (V, an F3 chord).
  `KeyMapping(String, IKeyConflictContext, InputConstants.Type, int, Category)` (`KeyMapping.java:122`);
  `same(KeyMapping)` (`:244`), `consumeClick()` (`:201`); `Category(Identifier)` is a public record whose
  `label()` key is `id.toLanguageKey("key.category")` (`:333-334`); `RegisterKeyMappingsEvent.register` (`:42`) and
  `registerCategory` (`:49`). `Minecraft.tick` fires `ClientTickEvent.Pre` (`:1837`) before `handleKeybinds()`
  (`:1865`), which drains `keySwapOffhand.consumeClick()` (`:2000`): clicks consumed in `Pre` never swap.
- Packets: `RegisterPayloadHandlersEvent.registrar(String)` (`:40`), `PayloadRegistrar.playToServer(Type,
  StreamCodec, IPayloadHandler)` (`:60`), handlers run on the main thread by default (`:29`);
  `NeoForgeStreamCodecs.enumCodec(Class)` (`:62`); `ClientPacketDistributor.sendToServer` (`:22`);
  `CustomPacketPayload.Type(Identifier)` (`:79`); `IPayloadContext.player()`. `RegisterPayloadHandlersEvent`,
  `RegisterKeyMappingsEvent`, `RegisterParticleProvidersEvent`, `RegisterClientExtensionsEvent` and
  `RegisterRenderStateModifiersEvent` all implement `IModBusEvent`, as `RegisterGameTestsEvent` does, so a plain
  `@EventBusSubscriber(modid = …)` class receives them (`SpellcraftGameTests` already relies on this).
- Render: `AvatarRenderer.extractRenderState` sets `state.leftArmPose`/`rightArmPose` (`:174-178`), then the registered
  modifiers run: `EntityRenderer.createRenderState` calls `extractRenderState` (`EntityRenderer.java:163`) and then
  `RenderStateExtensions.onUpdateEntityRenderState` (`:165`);
  `RegisterRenderStateModifiersEvent.registerAvatarEntityModifier` (`:101`) registers an
  `AvatarRenderStateModifier` (`accept(T extends Avatar & ClientAvatarEntity, AvatarRenderState)`,
  `AvatarRenderStateModifier.java:16`); `Avatar extends LivingEntity`. `ArmedEntityRenderState.rightArmPose`/`leftArmPose` are public (`:17,20`);
  `EntityRenderState.ageInTicks` (`:22`). `HumanoidModel.poseRightArm/poseLeftArm` route an unknown pose to
  `ArmPose.applyTransform` (`:385,433`), which calls the NeoForge `IArmPoseTransformer(HumanoidModel<?>,
  HumanoidRenderState, HumanoidArm)` (`:543`); `rightArm`/`leftArm` are public (`:76-77`). `ArmPose` is an
  `IExtensibleEnum` with the private constructor `(boolean twoHanded, boolean affectsOffhandPose,
  IArmPoseTransformer)` (`:527`): FML enum extension (`build/fml-src/.../enumextension/EnumPrototype.java:42-104`)
  reads `META-INF/enumextensions.json` entries `{enum, name, constructor, parameters: {class, field}}`, the `name`
  must start with the mod id (`:49`), the `field` is an `EnumProxy`; `EnumProxy.getValue()` forces the enum class to load (which applies the
  extension) and throws an NPE ("Enum not initialized ...") only if `enumextensions.json` did not point a
  `parameters.field` at this proxy (`EnumProxy.java:38-47`), and the file is named by `enumExtensions=` in `neoforge.mods.toml` (`FMLLoader.java:707`).
- Allies: `Entity.isAlliedTo(Entity)` is final (`:2879`); `OwnableEntity.getOwnerReference()` and
  `EntityReference.getUUID()` (`:51`); entities are attachment holders (`Entity.java:162-163`) and save them
  (`serializeAttachments` `:2176`, `deserializeAttachments` `:2246`); `IAttachmentHolder.hasData(Supplier)`,
  `getExistingData(Supplier)`, `getData(Supplier)`, `setData(Supplier, T)`.
- Events: `EntityJoinLevelEvent` is posted for every entity added to a server level, freshly spawned or loaded from
  disk (`PersistentEntitySectionManager.java:75`, with `loadedFromDisk()`); `LivingIncomingDamageEvent` is posted
  from `LivingEntity.hurtServer` (`:1237`) and is cancellable; `PlayerTickEvent.Post` (`:52`).
- Misc: `DerivedLevelData.getGameTime` delegates to the overworld's (`:23-24`), so game time is global;
  `Player.sendOverlayMessage` (`:1414`); `EntityGetter.getEntitiesOfClass(Class, AABB, Predicate)` (`:23`);
  `SoundEvents.EVOKER_CAST_SPELL`, `EVOKER_PREPARE_ATTACK`, `EVOKER_PREPARE_SUMMON` (`:608,613,614`);
  `Entity.snapTo(BlockPos, float, float)` (`:1839`); `Attributes.FOLLOW_RANGE` (`:51`), `AttributeInstance.setBaseValue`
  (`:45`); `Entity.save(ValueOutput)` (`:2116`), `load(ValueInput)` (`:2203`); `TagValueOutput.createWithContext`
  (`:27`), `buildResult` (`:159`); `TagValueInput.create(ProblemReporter, HolderLookup.Provider, CompoundTag)` (`:40`);
  `CompoundTag.getIntOr` (`:321`), `store(String, Codec, T)` (`:508`); `UUIDUtil.CODEC` (`:23`).
- GameTests: `TestData` has 12 fields (`:15-27`): `environment, dimension, structure, maxTicks, setupTicks, required,
  rotation, manualOnly, maxAttempts, requiredSuccesses, skyAccess, padding` (padding 0…128). The grid spawner spaces
  tests by `getTestBounds()` (`StructureGridSpawner.java:65-67`), which `TestInstanceBlockEntity.getTestBounds`
  inflates by the padding (`:97-99`); `StructureUtils.clearSpaceForStructure` turns the **whole padded box** to air
  (`clearBlock`, `:119-130`: stone only below the box), so a padded test stands over a pit and lays its own floor.
  The GameTest server world is flat (`GameTestServer.java:127`, §18) and has a Nether; a player reaches it with
  `ServerPlayer.teleportTo(ServerLevel, x, y, z, Set<Relative>, yRot, xRot, boolean)`, which returns `boolean`
  (`:1824`), and `server.getLevel(Level.NETHER)` (`MinecraftServer.java:1205`).
- Mock players are not given a player tick: `ServerPlayer.tick()` (`ServerPlayer.java:598-637`) never calls
  `super.tick()` (the only `super.tick()` in the file is in `doTick()`, `:668` with the call at `:671`), and the only
  caller of `doTick()` is `ServerGamePacketListenerImpl.tickPlayer()` (`:322`, call at `:327`), itself called only from
  `ServerGamePacketListenerImpl.tick()` (`:301`, call at `:307`), which `Connection.tick()`
  (`Connection.java:361-364`) reaches through `TickablePacketListener.tick()`, and `ServerConnectionListener` calls per
  connection (`ServerConnectionListener.java:181`), so it runs only for connections the server tracks. A
  `MockPlayers.inLevel` player is therefore not ticked like a real one: `PlayerTickEvent` does not fire for it and its
  mob effects do not count down. Its `tickCount` DOES advance, one per tick: `placeNewPlayer` puts it in the level's
  entity tick list, and `ServerLevel.tickNonPassenger` (`:857`) calls `entity.commonTick()` (`:863`), which does
  `tickCount++` (`Entity.java:535`), then `entity.tick()` (`:864`), which is `ServerPlayer.tick()` without
  `super.tick()`. GameTests step the caster by hand (`FangGameTests.step`).
- `ClientTickEvent.Post` fires while the game is paused (`Minecraft.java:1941-1942`, not guarded by `pause`), but the
  level tick (`tickEntities` `:1876`, `tickBlockEntities` `:1878`, inside `if (!this.pause)` `:1872`) and the particle
  engine (`particleEngine.tick()` `:1925`, inside `if (!this.pause && ...)` `:1924`) do not run then, so a `Post`
  handler must check `Minecraft.isPaused()` itself.
- `RegisterClientExtensionsEvent.registerMobEffect(IClientMobEffectExtensions, Holder<MobEffect>...)` is
  `@SafeVarargs` (`:85-86`).
- `runData` initializes the client subscriber classes and parses the config specs, and now `HumanoidModel.ArmPose`
  too, through `EvokingArmPoseCheck` (client datagen, `GatherDataEvent.Client`): it initializes `ArmPose` and checks
  that `SPELLCRAFT_EVOKING` is `EvokingArmPose.PROXY`'s value, two-handed, and does not affect the offhand pose. Without
  the check a class literal would not initialize `ArmPose`, and the extension would first apply at the first humanoid
  render.
- Enum-extension faults come in three cases: a syntax error, wrong prefix or missing file in `enumextensions.json` fails
  at launch on every dist; a wrong constructor descriptor fails in `runData` (the class literal in `EvokingArmPose`'s
  initializer loads and transforms `ArmPose`); a wrong `field`, `class` or argument list fails in `ArmPose.<clinit>` at
  the first humanoid render state, which `runData` now reaches through the check.
- Under `/tick freeze` the client particle engine does not tick but players do, so `CastingParticles` skips its hand
  particles when `!level.tickRateManager().runsNormally()`.
- `EntityType.canSpawn(Level)` (`EntityType.java:339`) is false on Peaceful for types not allowed there, and `create`
  returns null then (`:348`): a vex cannot be created on Peaceful. **Superseded by §31:** a Bound Vex is a `CREATURE`
  without `notInPeaceful()`, so V works on Peaceful.
- `TargetGoal.canContinueToUse` (`TargetGoal.java:37-72`) never re-checks the selector (it checks `canAttack`, the
  team, the follow range and, with `mustSee`, line of sight, then re-sets the target; §21), so an anonymous subclass is
  needed to drop a target that became an ally.
- `ServerPlayer.canHarmPlayer` (`:1047`) adds the `pvp` game rule (`isPvpAllowed`, `:1051`) on top of
  `Player.canHarmPlayer`'s team check (`Player.java:749`).
- A vex's hit names the vex as the causing entity (`Mob.doHurtTarget`, `Mob.java:1415-1422`, damage source from
  `weaponItem.getDamageSource(this)`), so the PvP gate in `ServerPlayer.hurtServer` (`:1036`, which tests `source.getEntity()
  instanceof Player`) never applies to it.
- `ServerLevel.isPositionEntityTicking(BlockPos)` (`ServerLevel.java:1937`) reads the chunk's entity-ticking state
  without loading anything.
- `MinecraftServer.setDifficulty(Difficulty, boolean ignoreLock)` (`MinecraftServer.java:1308`) works from a GameTest and
  needs its own batch, since the difficulty is global.
- `EntityTypes.VEX` is built `.fireImmune()` (`EntityTypes.java:1059`), so a vex never burns: test the Trail flame
  on a vex through `TrailFires.isSpared`, not through fire ticks.
- The GameTest framework encases every structure in a barrier shell from min-1 to max
  (`TestInstanceBlockEntity.java:383-394`, called from `GameTestInfo.java:75`). It blocks `hasLineOfSight` (COLLIDER clip, `LivingEntity.java:3446-3458`), so a
  targeting test keeps both entities inside the box or both outside it.

## 20. Evoking II, Part 1: fang footprints, chase, golem mercy (Evoking II Part 1 task)

Verified 2026-11-07 against the same unpacked sources. Paths relative to `build/mc-src` or `build/nf-src`.

- Key: `InputConstants.KEY_Y = 28` (`com/mojang/blaze3d/platform/InputConstants.java:65`); no `new KeyMapping(` line in
  `Options.java` binds 28 (checked for the spec). `KEY_F = 9` (`:46`) stays swap-offhand's.
- Fang bite tick: `EvokerFangs.tick` (`world/entity/projectile/EvokerFangs.java:85-97`) runs `--warmupDelayTicks < 0`
  once per server tick, bites when the counter is `-8`, over `getBoundingBox().inflate(0.2, 0.0, 0.2)`, and
  discards itself when `lifeTicks` (22) runs out: a fang placed with `delayTicks 0` bites on its 8th tick and dies of
  age on its 23rd, 15 ticks after the bite. `ServerLevel.tickNonPassenger` runs `entity.commonTick()`
  (`Entity.java:525-536`, `tickCount++` at `:535`; `Entity.tick` → `baseTick` never touches `tickCount`), then
  `entity.tick()`, then posts `EntityTickEvent.Post` (`server/level/ServerLevel.java:863-865`), so on the fang's
  Nth `tick()` the public `tickCount` (`Entity.java:255`) is N when `Post` fires: 8 on the bite tick. A fang added
  during a tick is not ticked until the next one (`EntityTickList` iterates a snapshot). GameTests run after every
  level has ticked (`MinecraftServer.java:1145`).
- `EntityTickEvent.Post` (`nf-src/.../event/tick/EntityTickEvent.java:51`) fires for every entity, as above.
  `EntityLeaveLevelEvent(Entity, Level)` (`nf-src/.../event/entity/EntityLeaveLevelEvent.java:22-33`) is posted from
  the entity callbacks' `onTrackingEnd` (`ServerLevel.java:2079`, the post at `:2108`): for a discarded fang it comes
  through `PersistentEntitySectionManager.onRemove` (`:466-468`), and it also fires when the entity's chunk stops
  being accessible with no removal (`:143-146`). `Level.getEntity(UUID)` (`world/level/Level.java:846`);
  `Entity.distanceTo(Entity)` (`Entity.java:1888`); `Entity.isRemoved()`; `Entity.getBoundingBox()` is final
  (`:3582`) and `AABB.minX/maxX/minZ/maxZ` are public finals (`world/phys/AABB.java:16-21`).
- Damage pipeline: `LivingEntity.hurtServer` (`world/entity/LivingEntity.java:1223`) → `actuallyHurt` (`:1290`) fires
  `LivingDamageEvent.Pre` after the armor and magic reductions (`:2035-2043`; killing the entity in `Pre` throws) and
  applies `getNewDamage()` to health (`setHealth` is skipped when it is 0, `:2056-2060`); **then**
  `resolveMobResponsibleForDamage` (`:1298`, body `:1431-1437`) calls `setLastHurtByMob(source.getEntity())` for
  any living causer not tagged `NO_ANGER`, and `resolvePlayerResponsibleForDamage` (`:1299`, `:1439-1450`) records
  the player or a tame animal's owner; then `LivingDamageEvent.Post` (`:1355`), which fires even when the damage was
  clamped to 0 (`hurtServer` has no `damage <= 0` early return, `:1223-1358`). So anger cleared in `Pre` is re-set;
  clear it in `Post`. The hurt cooldown is `damageCooldownTime` (`:242`, set `:1288/:1292`, compared `:1272`):
  while it runs, a hit no larger than `lastHurt` returns false before any event. `Entity.invulnerableTime` is a
  different field that `hurtServer` never sets.
  `LivingDamageEvent.Pre`: `getSource()`, `getNewDamage()`, `setNewDamage(float)` (non-negative,
  `DamageContainer.java:91-93`) (`nf-src/.../living/LivingDamageEvent.java:48-83`); `Post`: `getSource()`,
  `getOriginalDamage()`, `getInflictedDamage()`, `getHealthDamage()` (`:97-160`).
  `DamageSource.getEntity()` (`world/damagesource/DamageSource.java:61`) is the causing entity: the owner for
  `indirectMagic(fangs, owner)` (`DamageSources.java:243`), the mob for `mobAttack(LivingEntity)` (`:195`; a vex's
  and a wolf's hits go through `Mob.doHurtTarget`, `Mob.java:1422`), the player for `playerAttack`.
  `OwnableEntity.getOwner()` returns `@Nullable LivingEntity` (`world/entity/OwnableEntity.java:13`).
- `HurtByTargetGoal.canUse` (`world/entity/ai/goal/target/HurtByTargetGoal.java:33-36`) needs `getLastHurtByMob() !=
  null` and a new `getLastHurtByMobTimestamp()`; `LivingEntity.setLastHurtByMob` (`:668-671`) sets both.
- Anger: `NeutralMob.isAngryAt(LivingEntity, ServerLevel)` (`world/entity/NeutralMob.java:95-106`) = `canAttack(entity)`
  and (universal anger, or the persistent anger target matches); `stopBeingAngry()` (`:136-141`) =
  `setLastHurtByMob(null)`, `setPersistentAngerTarget(null)`, `setTarget(null)`, `setPersistentAngerEndTime(-1L)`;
  `updatePersistentAnger(level, true)` (`:58-89`) copies `getTarget()` into the persistent target each tick.
- `IronGolem` (`world/entity/animal/golem/IronGolem.java:53`, `implements NeutralMob`, no armor attribute `:93-99`, not
  fire immune, `EntityTypes.java:590-592`): target goals (`:76-84`) `DefendVillageTargetGoal` 1, `HurtByTargetGoal` 2,
  players via `isAngryAt` 3, `Mob` that is `Enemy && !Creeper` 3; `doPush` (`:107-114`) targets a pushing `Enemy` 1
  time in 20; `aiStep` (`:116-130`) runs `updatePersistentAnger(level, true)` every tick, **also with AI off**
  (`setNoAi` skips goals and movement, not `aiStep`); `canAttack` (`:138-144`) is false for players when
  player-created and false for creepers; `MAX_HEALTH` 100 (`:95`); `hurtServer` (`:209-217`) plays the crack sound;
  `Crackiness.GOLEM` thresholds are 0.75, 0.5, 0.25 with `fraction < threshold` (`Crackiness.java:6,19-25`), so a
  golem at exactly 25 of 100 shows medium cracks, not the heaviest; `mobInteract` heals 25 with an ingot (`:262-277`);
  `setPersistentAngerTarget` (`:176`), `startPersistentAngerTimer` (`:161`), `isPlayerCreated` (`:289`), `getTarget()`
  from `Mob`. Builder `.sized(1.4F, 2.7F)` (`EntityTypes.java:591`).
- `Mob.setTarget` (`world/entity/Mob.java:257-263`) posts `LivingChangeTargetEvent` (cancellable,
  `nf-src/.../living/LivingChangeTargetEvent.java:33`) with `MOB_TARGET`; when cancelled the old target stays.
  `getNewAboutToBeSetTarget()` (`:51`).
- Classes: `AbstractVillager` (`world/entity/npc/villager/AbstractVillager.java:55`, abstract, extends `AgeableMob`;
  `Villager` `:99` and `npc/wanderingtrader/WanderingTrader.java` extend it; `ZombieVillager` extends `Zombie`,
  `ZombieVillager.java:61`, not `AbstractVillager`), `animal/wolf/Wolf.java`, `monster/Ravager.java` (`.sized(1.95F,
  2.2F)`, `EntityTypes.java:868`), villager and trader `.sized(0.6F, 1.95F)` (`:1068`, `:1081`).
- `EntityReference.of(T)` (`world/entity/EntityReference.java:43`) builds the reference `setPersistentAngerTarget` takes.
- GameTest server: default difficulty Normal (`GameTestServer.java:113`), so `canAttack(player)` holds; a finished
  batch's entities are not cleared (`StructureGridSpawner(..., clearOnBatch = false)`, `GameTestServer.java:338`) and
  the next batch starts the same tick (`GameTestRunner.java:107-115`), so a test must never count global state that
  another batch's leftover fangs can change.

## 21. Evoking II, Part 2: the Bound Vex (entity type, goals, teleports) (Evoking II Part 2 task)

Verified 2026-11-08 against the same unpacked sources (`build/mc-src`, `build/nf-src`).

- **Superseded by §31:** `BoundVex` no longer extends `Vex`; it extends `TamableAnimal`. What follows describes what
  `Vex` itself holds, and §31 says where each part lives now.
- `Vex` (`monster/Vex.java`): `public class Vex extends Monster implements TraceableEntity, OwnableEntity` (`:47`), one
  constructor `Vex(EntityType<? extends Vex>, Level)` (`:57`) whose body (`:58-61`) calls `super` and then assigns
  `this.moveControl = new VexMoveControl<>(this)` (`:59`), so a subclass inherits the move control. `createAttributes()`
  (`:98`) is `Monster.createMonsterAttributes()` plus `MAX_HEALTH` 14 and `ATTACK_DAMAGE` 4. `registerGoals` (`:86-96`):
  goalSelector `0 FloatGoal`, `4 VexChargeAttackGoal`, `8 VexRandomMoveGoal`, `9 LookAtPlayerGoal(this, Player.class,
  3.0F, 1.0F)`, `10 LookAtPlayerGoal(this, Mob.class, 8.0F)` (no `RandomLookAroundGoal`); targetSelector `1
  HurtByTargetGoal(this, Raider.class).setAlertOthers()`, `2 VexCopyOwnerTargetGoal`, `3
  NearestAttackableTargetGoal<>(this, Player.class, true)`. **All four inner classes are `private class`**
  (`VexChargeAttackGoal :222`, `VexCopyOwnerTargetGoal :280`, `VexMoveControl :299`, `VexRandomMoveGoal :329`): a
  subclass in another package can neither construct nor extend them; `BoundVex` keeps its own copies of the charge and
  wander goals and skips `super.registerGoals()`. `tick()` (`:74-83`): `noPhysics = true; super.tick(); noPhysics =
  false; setNoGravity(true)`, then the life countdown only while the private `hasLimitedLife` is set, so a vex that
  never gets `setLimitedLife` lives on. `boundOrigin` (`:53`) through `setBoundOrigin`/`getBoundOrigin` (`:145-152`);
  `isCharging`/`setIsCharging` (`:169-175`); `finalizeSpawn` (`:207`) gives the iron sword
  (`populateDefaultEquipmentSlots`, `:217-220`); `getAmbientSound` is `VEX_AMBIENT` (`:187`). `Vex` overrides none of
  `removeWhenFarAway`, `checkDespawn`, `requiresCustomPersistence`; `Mob.removeWhenFarAway(double)` is public and true
  (`Mob.java:702`), `Mob.requiresCustomPersistence()` is public (`:706`, declared in `Mob`, not `Entity`).
  `Mob.RANDOM_SPAWN_BONUS_ID` is `protected static` (`Mob.java:122`); `finalizeSpawn` adds that random `FOLLOW_RANGE`
  modifier (`:1120-1125`), so a subclass removes it by that name without redeclaring it.
- Peaceful (**superseded by §31**: a Bound Vex is no longer built with `notInPeaceful()`): `Mob.checkDespawn`
  (`Mob.java:711-741`) discards a mob whose type is not `isAllowedInPeaceful()`
  (`:715-716`, `EntityType.java:501`), set by `EntityType.Builder.notInPeaceful()` (`:653`);
  `EntityType.canSpawn(Level)` (`:339`) and `create` (`:348`) refuse on Peaceful for the same flag. Vanilla's `VEX` is
  built (`EntityTypes.java:1056-1066`) `EntityType.Builder.of(Vex::new, MobCategory.MONSTER).fireImmune().sized(0.4F,
  0.8F).eyeHeight(0.51875F).passengerAttachments(0.7375F).ridingOffset(0.04F).clientTrackingRange(8).notInPeaceful()`
  (no `updateInterval`: the default 3).
- Registration: `DeferredRegister.createEntities(modid)` (`nf-src/.../registries/DeferredRegister.java:184`) →
  `DeferredRegister.Entities.registerEntityType(String, EntityType.EntityFactory<E>, MobCategory,
  UnaryOperator<EntityType.Builder<E>>)` (`:824`), which builds with a `ResourceKey` itself;
  `EntityFactory<T>.create(EntityType<T>, Level)` (`EntityType.java:713-716`). `EntityAttributeCreationEvent` is a
  mod-bus event (`nf-src/.../event/entity/EntityAttributeCreationEvent.java:23`) with `put(EntityType<? extends
  LivingEntity>, AttributeSupplier)` (`:30`); `AttributeSupplier.Builder.build()`.
- Renderer: `EntityRenderersEvent.RegisterRenderers.registerEntityRenderer(EntityType<? extends T>,
  EntityRendererProvider<T>)` (`nf-src/.../client/event/EntityRenderersEvent.java:103`, mod bus); `VexRenderer extends
  MobRenderer<Vex, VexRenderState, VexModel>` (`client/renderer/entity/VexRenderer.java:15`, not final, constructor
  `(EntityRendererProvider.Context)` `:19`), so `registerEntityRenderer(ModEntities.BOUND_VEX.get(), VexRenderer::new)`
  compiles with `T = Vex`. `extractRenderState` copies `isCharging()` into the render state (`:36-39`), and
  `getTextureLocation` picks the charging texture from it. `VexModel` has no arm swing.
- Synced data: `SynchedEntityData.defineId(Class<? extends SyncedDataHolder>, EntityDataSerializer<T>)` (`:30`),
  `EntityDataSerializers.BOOLEAN` (`:89`); `Entity.defineSynchedData(SynchedEntityData.Builder)` (`:428`, `Vex`
  overrides at `:103-106` and must be called through `super`); `Builder.define(accessor, value)`. Save:
  `addAdditionalSaveData(ValueOutput)` / `readAdditionalSaveData(ValueInput)` (`Entity.java:2288-2290`);
  `ValueOutput.putBoolean` (`:17`), `ValueInput.getBooleanOr` (`:29`).
- Interaction: `Mob.interact(Player, InteractionHand, Vec3)` (`Mob.java:1160`) is the public entry (name tag and spawn
  egg first, then `Entity.interact`, then `mobInteract`); `Mob.mobInteract(Player, InteractionHand)` is **protected**
  (`:1214`) and runs on both sides. `InteractionResult` is a sealed interface (`InteractionResult.java:11-16`):
  `SUCCESS` (client-predicted swing), `SUCCESS_SERVER` (the server sends the swing), `CONSUME`, `FAIL`, `PASS`,
  `TRY_WITH_EMPTY_HAND`; `interact` treats a result as handled when `consumesAction()` (`Mob.java:1165,1174`). On the
  client, `Minecraft.startUseItem` (`Minecraft.java:1760-1825`) stops at the first `InteractionResult.Success` and
  otherwise goes on to the next hand, so a client-side `PASS` for the main hand lets the off-hand item be used (a pearl
  thrown, a shield raised). `IronGolem.mobInteract` (`:262-278`) heals `25.0F`, plays `IRON_GOLEM_REPAIR` at pitch
  `1 + (r1 - r2) * 0.2` and returns `SUCCESS`.
  Part 3 changed the click rule (§22 and the Part 3 spec §3): sneak + empty hand toggles stay, the plain empty hand
  takes the weapon back, a gear item is given.
- Teleport: `Entity.teleport(TeleportTransition)` (`Entity.java:3177`) returns the entity to use afterwards, or null
  when NeoForge's `EntityTravelToDimensionEvent` is cancelled (`CommonHooks.onTravelToDimension`,
  `nf-src/.../common/CommonHooks.java:841-845`, posted from `Entity.teleport` `:3178` **and** `ServerPlayer.teleport`
  `ServerPlayer.java:1177`, before the move, for **every** teleport, same dimension included: `ServerPlayer.teleport`
  returns early for a same-dimension move at `:1190`, after the post). Same dimension returns `this` (`:3192`);
  **cross-dimension creates a new entity** with `getType().create(newLevel, DIMENSION_TRAVEL)`, calls
  `newEntity.restoreFrom(this)` (save and load: NBT fields and serialized attachments survive, synced data and plain
  fields do not, goals are rebuilt by the constructor) and removes the old one (`:3209-3243`).
  `TeleportTransition(ServerLevel, Vec3 pos, Vec3 speed, float yRot, float xRot, PostTeleportTransition)`
  (`TeleportTransition.java:28`), `TeleportTransition.DO_NOTHING` (`:24`). `PlayerEvent.PlayerChangedDimensionEvent`
  (`nf-src/.../event/entity/player/PlayerEvent.java:517`; game bus) has `getFrom()`, `getTo()` (`:527,531`) and
  `getEntity()`, posted at the end of `ServerPlayer.teleport` (`ServerPlayer.java:1236`) only when the dimension
  changed. `EntityTravelToDimensionEvent` (`nf-src/.../event/entity/EntityTravelToDimensionEvent.java:24`) has
  `getEntity()` and `getDimension()` (`:32`). Entities by UUID: `ServerLevel.getEntities()` (`:1875`, a
  `LevelEntityGetter<Entity>`) `.get(UUID)`.
- Creeper, golem, wolf: `Creeper.getSwellDir()` (`:195`) is the synced swell direction: `-1` by default
  (`defineSynchedData`, `Creeper.java:100`), `1` while `SwellGoal` runs (`SwellGoal.java:43-50`) or once ignited
  (`tick`, `:129-131`); a NoAI creeper stays at `-1` until a test calls `setSwellDir(1)` (`:199`; `ignite()` `:265`).
  The fuse length is the `Fuse` short tag (`:109,118`, default 30). `IronGolem.getAttackAnimationTick()` (`:237`,
  public) counts down from 10 after a hit; `handleEntityEvent((byte) 4)` sets it to 10 on either side (`:224-227`).
  `TamableAnimal.isTame()` (`:115`), `isOrderedToSit()` (`:238`), `isOwnedBy(LivingEntity)` (`:183`), `tame(Player)`
  (`:170`), `setOrderedToSit(boolean)` (`:242`). `Wolf.wantsToAttack(LivingEntity target, LivingEntity owner)`
  (`animal/wolf/Wolf.java:641-651`) is false for creepers, ghasts, armor stands, the owner's own tamed wolves, players
  the owner may not harm (`canHarmPlayer`), tamed horses and tamed animals. `Mob.swing(InteractionHand, SwingAnimation)`
  (`Mob.java:1529`; there is no `swing(InteractionHand)` in 26.3), `SwingAnimation.DEFAULT`
  (`world/item/component/SwingAnimation.java:11-12`). `LivingEntity.heal(float)` (`:1197`), `getMaxHealth()` (`:2083`).
  `SoundEvents.IRON_GOLEM_REPAIR` (`:894`), `VEX_AMBIENT` (`:1673`), `VEX_CHARGE` (`:1674`).
- Looking: `Entity.getLookAngle()` (`Entity.java:2676-2678`) is `calculateViewVector(getXRot(), getYRot())`, the
  **body** yaw; `LivingEntity` does not override it. The **head** vectors are `Entity.getHeadLookAngle()` (`:2684`,
  `getYHeadRot()`) and `getViewVector(float)` (`:1986`, through `getViewYRot`, which `LivingEntity` overrides to the
  head yaw, `:3462`). A golem winding up a swing turns its head toward its target before its body follows, so "the golem
  faces the vex" reads `getHeadLookAngle()`, and a test turns the golem with `setYHeadRot`.
- The goal clock: `Mob.serverAiStep` (`Mob.java:750-764`) runs the full `targetSelector.tick()` and
  `goalSelector.tick()` (the only place a goal's `canUse` is asked) only when `tickCount + getId()` is even (or
  `tickCount <= 1`); on odd values it only ticks the running goals (`tickRunningGoals(false)`). So `canUse` is asked
  every second tick, on a parity set by the entity id, and a `tickCount % 10 == 0` gate never opens for a mob with an
  odd id. A gate on `(tickCount + getId()) % 10 == 0` always lands on a full tick, once every 10 ticks, for any id
  (`BoundVex.scanDue`).
- Goals: `Goal` (`ai/goal/Goal.java`): `canUse()` abstract (`:12`), `canContinueToUse()` defaults to `canUse()` (`:14`),
  `requiresUpdateEveryTick()` false (`:28`), `setFlags(EnumSet<Flag>)` (`:35`), `reducedTickDelay(int)` (`:53`,
  `ceil(ticks / 2)`), `Flag {MOVE, LOOK, JUMP, TARGET}`. `TargetGoal(Mob, boolean mustSee)` (`:26`).
  **`TargetGoal.start()` (`:76-81`) does not set the target**: it only zeroes the reach cache and the unseen counter.
  Vanilla's subclasses set it in their own `start()` (`NearestAttackableTargetGoal.java:74-77`,
  `HurtByTargetGoal.java:60-69`: `mob.setTarget(...)` then `super.start()`), so a custom `TargetGoal` must call
  `mob.setTarget(...)` itself in `start()`. `TargetGoal.stop()` (`:83-87`) sets the target to null.
  `TargetGoal.canContinueToUse()` (`:37-72`) takes `mob.getTarget()` (falling back to the private `targetMob`), drops it
  on `!mob.canAttack(target)`, on a shared team, beyond `FOLLOW_RANGE` (`getFollowDistance()`) and, with `mustSee`,
  after `unseenMemoryTicks` (60) without line of sight, and **ends with `mob.setTarget(target)`**, so it re-sets the
  target on every full tick. A goal that overrides `canContinueToUse` chooses whether to keep those checks: the Bound
  Vex grudge and ally goals (no sight rule) use `BoundVex.keepsTarget` alone and do not call `super`; the patrol goal
  calls `keepsTarget` and then `super` for the sight rule. A `setTarget` override must therefore tell a re-set of the
  same target from a new one. `NearestAttackableTargetGoal(Mob, Class<T>, boolean mustSee,
  TargetingConditions.Selector)` (`:25`) uses a random interval of 10 → `reducedTickDelay` 5 → `canUse` (`:44-51`) goes
  on only when `random.nextInt(5) == 0`; the six-argument constructor `(Mob, Class<T>, int randomInterval, boolean
  mustSee, boolean mustReach, Selector)` (`:33-40`) with `randomInterval` 1 makes the roll always pass (`nextInt(1) ==
  0`). Protected `getTargetSearchArea(double)` (`:53`), `findTarget()` (`:57`), protected fields `targetConditions`,
  `target` (`:16-19`). `TargetingConditions.Selector.test(LivingEntity target, ServerLevel level)` (`:99-100`, **target
  first**). `Mob.goalSelector` and `targetSelector` are `public final` (`Mob.java:135-136`); `GoalSelector.addGoal(int,
  Goal)` (`:28`), `removeAllGoals(Predicate<Goal>)` (`:32-40`, tests the inner `Goal`, not the `WrappedGoal`),
  `getAvailableGoals()` (`:109`, the `WrappedGoal`s: `getGoal()`, `getPriority()`, `isRunning()`). `Mob.getTarget()`
  returns null for a target `canAttack` refuses (a creative or spectator player, an invulnerable mob). `MoveControl<T
  extends Mob>` is generic (`ai/control/MoveControl.java:15`); `Mob.getMoveControl()` returns the raw type
  (`Mob.java:214`), `hasWanted()` (`:32`), `setWantedPosition(double, double, double, double)` (`:40`), `setWait()`
  (`:165`). `Mob.doHurtTarget(ServerLevel, Entity)` (`:1415`), `Mob.getLookControl()` (`:210`),
  `LookControl.setLookAt(double, double, double, float, float)` (`:38`).
- Memories: `LivingEntity.getLastHurtByMob()` (`:638`), `getLastHurtByMobTimestamp()` (`:651`, the victim's `tickCount`
  at the hit), `setLastHurtByMob` (`:668`), `getLastHurtMob()` (`:673`), `getLastHurtMobTimestamp()` (`:677`),
  `setLastHurtMob(Entity)` (`:681`). `LivingEntity.tick` forgets `lastHurtByMob` when it dies or after 100 ticks
  (`:513-519`), but forgets `lastHurtMob` only when it dies (`:509-511`): a "fresh memory" rule needs its own age check.
- Queries: `ServerLevel.getEntities(EntityTypeTest<Entity, T>, Predicate<? super T>)` → `List<? extends T>` (`:941`, the
  whole level); `EntityType<T>` is an `EntityTypeTest<Entity, T>` (`EntityType.java:54`);
  `MinecraftServer.getAllLevels()` → `Iterable<ServerLevel>` (`:1213`); `EntityGetter.getEntitiesOfClass(Class<T>, AABB,
  Predicate<? super T>)` (`:23`) returns entities whose **bounding box intersects** the `AABB`, not whose position is
  inside it. `AABB.contains(double, double, double)` (`AABB.java:264-266`) is half-open (`min <= x < max`). So a
  "position inside the closed guard box" check filters the query's result through `GuardArea.contains`
  (`BoundVex.inGuardArea`). `Enemy` is a marker interface every `Monster` implements (`Monster.java:30`), neutral ones
  (endermen, zombified piglins) and Bound Vexes included. `AABB(Vec3, Vec3)` (`:36`), `inflate(double, double, double)`
  (`:190`); `LevelReader.isEmptyBlock(BlockPos)` (`:90`, air only); `Entity.teleportTo(double, double, double)`
  (`:3477`, same level, keeps the velocity) and `getRandom()` (`:4261`).
- GameTests: `GameTestHelper.spawn(EntityType<E>, BlockPos)` (`:161`) creates with `EntitySpawnReason.STRUCTURE`, calls
  `setPersistenceRequired()` and **not** `finalizeSpawn` (no iron sword) (`GameTestEntityBuilder.java:44-67`);
  `spawn(type, pos, EntitySpawnReason)` (`:181`) does call it. `helper.getEntities(EntityType<T>)` (`:660`). A `Creeper`
  with `setSwellDir(1)` and a large `Fuse` hisses without exploding until the swell counts up to `maxSwell`.
- The End exit (the credits) and the respawn path: `EndPortalBlock.entityInside` (`EndPortalBlock.java:56-57`) sends a
  player in the End who has not seen the credits through `ServerPlayer.showEndCredits`, **not** through a portal
  teleport. The client's `PERFORM_RESPAWN` then calls `PlayerList.respawn(player, true, CHANGED_DIMENSION)`
  (`ServerGamePacketListenerImpl.java:1993-1996`), the same method a death respawn uses with `false`. That path posts
  neither `EntityTravelToDimensionEvent` nor `PlayerChangedDimensionEvent`. `PlayerList.respawn` (`PlayerList.java:402-482`)
  works out the destination (`:403`), removes the **old** player from its level (`:405`), posts
  `PlayerRespawnPositionEvent` with the old player (`:408`, `EventHooks.firePlayerRespawnPositionEvent` `:929`), builds
  the new player in the event's level (`:411-432`) and posts `PlayerEvent.PlayerRespawnEvent` for it (`:455`,
  `EventHooks.firePlayerRespawnEvent` `:939`). `PlayerRespawnPositionEvent` (`nf-src/.../event/entity/player/`) is
  not cancellable, has `getTeleportTransition()` (the destination, `newLevel()` included) and `isFromEndFight()`
  (`:108`, true exactly when `keepAllPlayerData` is: the End exit); its `getEntity()` is the old player, which after
  `removePlayerImmediately` still returns its old `level()` and position. `PlayerEvent.PlayerRespawnEvent.isEndConquered()`
  (`PlayerEvent.java:506`) is the same flag on the new player, whose level is the destination and whose position is set.
  A listener that must see another listener's change of destination uses `EventPriority.LOWEST`.
- Cross-dimension order (`Entity.teleportCrossDimension`, `Entity.java:3209-3243`): `getType().create(newLevel, ...)`
  (`:3223`), `newEntity.restoreFrom(this)` (`:3229`, a save-and-load: the new copy has **no arrival position yet**, only
  the old one's saved coordinates), `removeAfterChangingDimensions()` (`:3230`), `teleportSetPosition` (`:3231`, the
  arrival position), then `newLevel.addDuringTeleport(newEntity)` (`:3232`), which calls `onAddedToLevel()`
  (`ServerLevel.java:1036`; also called on every chunk load, so a one-shot flag set in `restoreFrom` tells an arrival
  from a load). So "where it arrives" is readable in `onAddedToLevel`, never in `restoreFrom`. A `LivingChangeTargetEvent`
  listener is added with `NeoForge.EVENT_BUS.addListener(Class, Consumer)` and removed with `unregister(consumer)`.

## 22. Evoking II, Part 3: gear, drops, blocking, the armor layer (Evoking II Part 3 task)

Verified 2026-11-09 against the unpacked sources (`build/mc-src`). Paths are under `net/minecraft/` unless noted.

- Interaction: `Mob.interact` (`Mob.java:1160-1183`) runs the name tag and spawn egg first, then
  `Entity.interact`, then `mobInteract`. The client sends the interact packet with
  `player.isShiftKeyDown()` (`MultiPlayerGameMode.java:488-491`); sneaking does not skip an entity
  interaction. `Minecraft.startUseItem` (`Minecraft.java:1775-1789`) returns at the first
  `InteractionResult.Success` from `gameMode.interact`; on anything else it goes on to the item's own
  use and to the off hand.
- Vex move control: `Vex.VexMoveControl.tick` (`Vex.java:304-327`) stops (operation `WAIT`, velocity
  halved) when the wanted position is nearer than `getBoundingBox().getSize()` (the mean of the three
  sides, about 0.53 for a 0.4 x 0.8 vex); otherwise it adds `speedModifier * 0.05` per tick toward it
  (the direction is normalized).
- Follow range: `NearestAttackableTargetGoal` builds its range from `FOLLOW_RANGE` at construction
  (§19) and `TargetGoal.canContinueToUse` reads the attribute live (§21); attributes are loaded by
  `LivingEntity.readAdditionalSaveData` (`LivingEntity.java:826-829`), so a subclass that resets a base
  value does it after `super`.
- Drops: `LivingEntity.dropAllDeathLoot` (`LivingEntity.java:1589-1603`) calls `dropCustomDeathLoot`
  only when `shouldDropLoot` (`:606`, the `mob_drops` game rule, and not a baby). `Mob.dropCustomDeathLoot`
  (`Mob.java:920-947`) drops each slot with a nonzero `dropChances` entry; a slot marked by
  `setGuaranteedDrop` (`Mob.java:621`, chance `2.0F`; `DropChances.isPreserved` is "chance above 1") is
  "preserved": it drops whoever the killer was, undamaged (no durability loss), unless the item has
  `PREVENT_EQUIPMENT_DROP` (Curse of Vanishing). A non-preserved slot drops only when killed by a player,
  with random wear. The drop is `spawnAtLocation(ServerLevel, ItemStack)` (`Entity.java:2296`) and the
  slot is then emptied. `Vex.populateDefaultEquipmentSlots` (`Vex.java:217-220`) sets the main hand's
  chance to 0 at spawn. `drop_chances` is saved (`Mob.java:388-389`).
- Peaceful: `Mob.checkDespawn` (`Mob.java:711-716`) asks NeoForge's `checkMobDespawn` hook first, then
  `discard()`s a mob whose type is not allowed in Peaceful: no death, no drops. **Superseded for Bound Vexes by §31:**
  they stay on Peaceful, and `BoundVex.checkDespawn` no longer drops gear.
- Armor wear: `LivingEntity.hurtArmor` and `hurtHelmet` are empty (`LivingEntity.java:1957-1961`);
  only `Player`, `Wolf` and `Horse` override them, so a mob's worn armor is never damaged.
- Weapon wear: `Mob.doHurtTarget` (`Mob.java:1415-1436`) reads `getWeaponItem()` (the main hand,
  `LivingEntity.java:2316`), applies its enchantments, and calls `weaponItem.hurtEnemy`. That call costs
  no durability in 26.3: `ItemStack.hurtEnemy` (`ItemStack.java:577`) only runs `Item.hurtEnemy`
  (empty, `Item.java:287`) and awards a stat to a player. The wear is in `ItemStack.postHurtEnemy`
  (`ItemStack.java:591`, `hurtAndBreak(weapon.itemDamagePerAttack())`), which only `Player.attack`
  calls (`Player.itemAttackInteraction`, `Player.java:1153`). So a mob's weapon is not worn by vanilla; `BoundVex.doHurtTarget`'s
  restore is a guard (a modded `hurtEnemy`, a later vanilla change), and the test's control wears a
  sword through `postHurtEnemy`.
- Blocking: `LivingEntity.applyItemBlocking` (`LivingEntity.java:1378-1422`) needs
  `getItemBlockingWith()` (`:3768`; null unless `isUsingItem()`), which a mob never has. Its geometry: no
  block for a piercing arrow; otherwise the flat view vector `calculateViewVector(0, getYHeadRot())`
  against the flattened, normalized vector from `position()` to `source.getSourcePosition()`
  (`DamageSource.java:106`), `angle = acos(dot)`, passed to `BlocksAttacks.resolveBlockedDamage`.
  `DamageTypeTags.BYPASSES_SHIELD` exists (`DamageTypeTags.java:10`). A shield is any stack with
  `DataComponents.BLOCKS_ATTACKS` (`DataComponents.java:213`).
- View vector: `Entity.calculateViewVector(float xRot, float yRot)` is `public static Vec3`
  (`Entity.java:2010`); degrees in, x = `sin(-yRot) * cos(xRot)`, y = `-sin(xRot)`,
  z = `cos(-yRot) * cos(xRot)`.
- Projectiles: `ProjectileUtil.getMobArrow(LivingEntity, ItemStack projectile, float power,
  @Nullable ItemStack firedFromWeapon)` (`ProjectileUtil.java:273`; an `ArrowItem` projectile is used, any
  other item becomes `Items.ARROW`; it calls `setBaseDamageFromMob(power)`, `AbstractArrow.java:712`);
  `AbstractArrow.pickup` is a public field, default `DISALLOWED` (`AbstractArrow.java:71`);
  `ThrownSplashPotion(Level, LivingEntity owner, ItemStack)` (`ThrownSplashPotion.java:27`) and
  `ThrownLingeringPotion(Level, LivingEntity, ItemStack)` (`ThrownLingeringPotion.java:20`).
- Items: `ItemStack.consumeAndReturn(int amount, @Nullable LivingEntity owner)` (`ItemStack.java:1211`) is
  `copyWithCount(amount)` followed by `consume(amount, owner)` (`:1205`), and `consume` shrinks only when
  `owner == null || !owner.hasInfiniteMaterials()`. `LivingEntity.hasInfiniteMaterials` is false
  (`LivingEntity.java:4210`); `Player` returns `abilities.instabuild` (`Player.java:1360`). So for a
  creative player the stack is left alone and the call still returns a copy (a free duplicate); for a
  survival player, or `null`, the stack shrinks. A caller that must not duplicate for a creative player
  checks `hasInfiniteMaterials()` itself. `ItemStack.matches(ItemStack, ItemStack)` is
  `public static boolean` (`ItemStack.java:654`): same instance, or same count and
  `isSameItemSameComponents`; it is not an instance method.
- Dropping: `Player.drop` has no two-argument form; it is `drop(ItemStack, boolean thrownFromHand,
  net.minecraft.util.Prediction)` (`Player.java:2154`, public, fires NeoForge's toss event; `Prediction`
  is `PREDICTED` or `SERVER_ONLY`). `LivingEntity.drop` has the same signature (`LivingEntity.java:803`),
  swings the main hand, and returns null for an empty stack or on the client.
  `LivingEntity.createItemStackToDrop(ItemStack, boolean randomly, boolean thrownFromHand)` (`:3560`) is
  public.
- Attack damage of a stack: `DataComponents.ATTRIBUTE_MODIFIERS` (`DataComponents.java:158`) holds an
  `ItemAttributeModifiers` record (`modifiers()`: a `List<ItemAttributeModifiers.Entry>`), each
  `Entry(Holder<Attribute> attribute, AttributeModifier modifier, EquipmentSlotGroup slot, Display display)`
  (`ItemAttributeModifiers.java:298`). The slot test is `entry.slot().test(EquipmentSlot)`
  (`EquipmentSlotGroup.java:64`; the `MAINHAND` group matches `EquipmentSlot.MAINHAND`, and `ANY` and
  `HAND` match it too). `ItemAttributeModifiers.compute(Holder<Attribute>, double base, EquipmentSlot)`
  (`:87-103`) folds the matching entries (`ADD_VALUE`, `ADD_MULTIPLIED_BASE`, `ADD_MULTIPLIED_TOTAL`) over
  a base value. `AttributeModifier` is `record(Identifier id, double amount, Operation operation)`. A
  vanilla sword's entry is an `ADD_VALUE` bonus on `Attributes.ATTACK_DAMAGE` for the main hand (the
  player's base of 1 is not in it). `ItemStack.forEachModifier(EquipmentSlot, BiConsumer<Holder<Attribute>,
  AttributeModifier>)` (`ItemStack.java:1126`) goes through NeoForge's modifier events and adds enchantment
  modifiers; prefer it over reading the component directly.
- Potion effects of a stack: `DataComponents.POTION_CONTENTS` (`DataComponents.java:253`) holds a
  `PotionContents` record (`potion`: `Optional<Holder<Potion>>`, `customColor`, `customEffects`,
  `customName`). `PotionContents.getAllEffects()` (`PotionContents.java:92`) returns an
  `Iterable<MobEffectInstance>`: the potion's own effects followed by `customEffects`, or just the custom
  ones when there is no potion. `MobEffectInstance.getEffect()` is a `Holder<MobEffect>`;
  `MobEffect.getCategory()` (`MobEffect.java:139`) returns `MobEffectCategory` (`BENEFICIAL`, `HARMFUL`,
  `NEUTRAL`). The factory for a potion stack is `PotionContents.createItemStack(Item, Holder<Potion>)`
  (`PotionContents.java:74`, static; sets `POTION_CONTENTS` on a new stack of the item).
- How mobs launch a projectile: `AbstractSkeleton.performRangedAttack(LivingEntity target, float power)`
  (`AbstractSkeleton.java:160-177`, from `RangedAttackMob`) finds the bow, builds the arrow with
  `getArrow` -> `ProjectileUtil.getMobArrow`, aims at `xd = target.x - x`,
  `yd = target.getY(0.3333) - arrow.getY()`, `zd = target.z - z`, and spawns it with
  `Projectile.spawnProjectileUsingShoot(arrow, serverLevel, projectileStack, xd, yd + horizontalDistance *
  0.2F, zd, 1.6F, rangedAttackUncertainty(serverLevel))`. `Witch.performRangedAttack(LivingEntity, float)`
  (`Witch.java:224`) aims at the target's position plus its motion (`yd = target.getEyeY() - 1.1F -
  getY()`) and spawns `Projectile.spawnProjectileUsingShoot(ThrownSplashPotion::new, serverLevel,
  potionStack, this, xd, yd + dist * 0.2, zd, dist <= 2.0 ? 0.45F : 0.75F,
  rangedAttackUncertainty(serverLevel))`. The two helpers (`Projectile.java:225` and `:241`) are
  `spawnProjectileUsingShoot(ProjectileFactory<T>, ServerLevel, ItemStack, LivingEntity source, double
  targetX, double targetY, double targetZ, float pow, float uncertainty)` (the factory is
  `T create(ServerLevel, LivingEntity, ItemStack)`, so `ThrownSplashPotion::new` fits) and
  `spawnProjectileUsingShoot(T projectile, ServerLevel, ItemStack, double, double, double, float pow,
  float uncertainty)` for an entity already built. Both call `projectile.shoot(x, y, z, pow, uncertainty)`,
  then `serverLevel.addFreshEntity`, then `applyOnProjectileSpawned`. In `performRangedAttack`, `power`
  only feeds the arrow's damage; the launch speed (`pow`) is the separate constant.
  `RangedAttackMob.rangedAttackUncertainty(Level)` is a default method, `14 - difficultyId * 4`
  (`RangedAttackMob.java:9`). The skeleton plays `SKELETON_SHOOT` and the witch `WITCH_THROW` afterwards.
- Sounds: `SoundEvents.ARMOR_EQUIP_GENERIC` is a `Holder<SoundEvent>` (`SoundEvents.java:94`);
  `SoundEvents.SHIELD_BLOCK` is a `Holder.Reference<SoundEvent>` (`SoundEvents.java:1437`). Both are
  holders: call `.value()` where a `SoundEvent` is needed.
- Equip sound: `Mob` does not override `setItemSlot`; `LivingEntity.setItemSlot(EquipmentSlot, ItemStack)`
  (`LivingEntity.java:2375`) calls `onEquipItem` (`:711-735`), which on the server plays
  `getEquipSound(...)` (default `Equippable.equipSound`, `ARMOR_EQUIP_GENERIC` unless the item sets one)
  at the mob when the entity is not silent, not a spectator and past its first tick, the new stack is not
  the same item with the same components, and the stack's `EQUIPPABLE` slot equals the slot being set. So
  armor, and a shield in the off hand (`Items.SHIELD` is `equippableUnswappable(OFFHAND)`), make a sound; a
  sword or bow in the main hand has no `EQUIPPABLE` and is silent. `setItemSlot(slot, stack, true)` skips
  all of this.
- Client: `VexRenderer` (`VexRenderer.java:15-41`) adds one `ItemInHandLayer` (`:21`); `VexRenderState
  extends ArmedEntityRenderState`, which carries both hands' items (`ArmedEntityRenderState.java:18-22`),
  and `VexModel.translateToHand` (`VexModel.java:119-127`) handles the left arm, so an offhand shield is
  drawn with no new code. `HumanoidArmorLayer` (`HumanoidArmorLayer.java:19`) needs a
  `HumanoidRenderState` and cannot sit on a `VexModel`; its `renderArmorPiece` (`:53-67`) shows the
  call: `EquipmentLayerRenderer.renderLayers(LayerType, assetId, model, state, stack, poseStack,
  collector, light, outlineColor)` (`EquipmentLayerRenderer.java:41`), layer type `HUMANOID_LEGGINGS`
  for `LEGS` and `HUMANOID` otherwise (`HUMANOID_BABY` for a baby). Armor models:
  `ArmorModelSet.bake(locations, modelSet, factory)` (`ArmorModelSet.java:37`),
  `EntityRendererProvider.Context.getEquipmentRenderer()` (`EntityRendererProvider.java:95`).
- Armor in the render state: `HumanoidMobRenderer.extractHumanoidRenderState`
  (`HumanoidMobRenderer.java:57-86`) sets `state.headEquipment`, `chestEquipment`, `legsEquipment` and
  `feetEquipment` (fields of `HumanoidRenderState`, `HumanoidRenderState.java:24`) to
  `getEquipmentIfRenderable(entity, slot)` (`:88-91`): `entity.getItemBySlot(slot).copy()` when
  `HumanoidArmorLayer.shouldRender(stack, slot)` (`:37`, public static; the stack has `EQUIPPABLE` with an
  `assetId` and the same slot), else `ItemStack.EMPTY`. A custom renderer for a non-humanoid state (the
  Bound Vex) does the same four reads on its own render state.
- Damage gate in tests: `Entity.invulnerableTime` is private (`Entity.java:260`; `setInvulnerableTime`
  `:4346` and `isTemporarilyInvulnerable` `:3150` are the only doors). The post-hit gate that
  `LivingEntity.hurtServer` tests (`LivingEntity.java:1272`, `> 10` unless the source bypasses the
  cooldown) is the public field `LivingEntity.damageCooldownTime` (`:242`, set after a hit to the damage
  container's post-attack invulnerability ticks, 20 by default, `:1288-1292`; counted down in
  `baseTick` `:495` except for a `ServerPlayer`; §20 has the same field). A test that hits the same mob
  twice in one tick sets that field to 0 between the hits.
- Silent equipment: `LivingEntity.setItemSlot(EquipmentSlot, ItemStack, boolean insideTransaction)`
  (`LivingEntity.java:2380`) is NeoForge's addition; with `true` it only stores the stack and skips
  `onEquipItem` (no sound, no `EQUIP` game event). The two-argument `setItemSlot` is the `false` form.
  `onEquipItem` (`:711-735`) also does nothing for a new stack that is the same item with the same
  components as the old one (`ItemStack.isSameItemSameComponents`), so swapping an identical helmet is
  silent unless the caller plays its own sound.
- A stack's attribute modifiers reach a mob on its next tick, not at `setItemSlot`:
  `LivingEntity.detectEquipmentUpdates` (`LivingEntity.java:3036`, called from the tick at `:2888`)
  compares the slots with `lastEquipmentItems` and applies the new stack's `forEachModifier` as
  transient modifiers. A test that swaps a sword and measures the next hit waits a few ticks.
- `runData` and renderers: the headless client-dist boot of `./gradlew runData` scans and subscribes
  `@SubscribeEvent` listeners for `EntityRenderersEvent.RegisterRenderers` (the log shows
  `BoundVexRenderers.onRegisterRenderers` subscribed to the mod bus) but does not fire the event, so no
  entity renderer and no render layer is constructed. Observed from the `runData` log and the Part 3
  armor layer's build (it compiled and `runData` passed with the layer unproven); the layer's first run is
  the playtest.
- Error Prone `this-escape` (`-Xlint:all -Werror`): a renderer that adds a layer in its constructor
  (`addLayer(new BoundVexArmorLayer(this, context))`) passes `this` out of a constructor of a
  non-final class and fails the build (Part 3 Task 7's as-built note). `BoundVexRenderer` is `final`,
  which is the fix; no suppression is needed.

## 23. Evoking II, Part 4: cure and bribes (Evoking II Part 4 task)

Verified 2026-11-09 against the unpacked sources (`build/mc-src`, `build/nf-src`). Paths are under `net/minecraft/`
(vanilla) or `net/neoforged/neoforge/` (NeoForge) unless noted. Where this section differs from the Part 4 plan or the
Parts 4-5 spec, this section wins (the list is at the end).

- `ZombieVillager` (`world/entity/monster/zombie/ZombieVillager.java`, package `...entity.monster.zombie`):
  `extends Zombie implements VillagerDataHolder` (`:61`). `startConverting(@Nullable UUID player, int time)` was
  `private void` (`:196`); the access transformer makes it `public void`, and the regenerated patched sources show
  `public void startConverting(@Nullable UUID player, int time)` at `:196`. It stores the starter and
  `villagerConversionTime`, sets `DATA_CONVERTING_ID` (synced), **removes weakness**
  (`removeEffect(MobEffects.WEAKNESS)`, `:200`), adds Strength for `time` ticks with amplifier
  `Math.min(difficultyId - 1, 0)` (so 0 on Easy, Normal and Hard, `:201`) and broadcasts entity event 16 (`:202`, the
  cure sound on clients, `handleEntityEvent` `:211-229`). `isConverting()` (`:192`) is public and reads the synced
  flag. `setVillagerConversionTime(int)` (`:277`) is public (`@VisibleForTesting`): it only sets the countdown, no
  event, no sync.
- Countdown: `ZombieVillager.tick` (`:150-161`) runs on the server when alive and converting: it subtracts
  `getConversionProgress()` (1, plus 0.3-chance bonuses from `SPEEDS_UP_ZOMBIE_VILLAGER_CURING` blocks within 4
  blocks, rolled 1% of ticks, `:281-304`), and at `<= 0` asks NeoForge's `EventHooks.canLivingConvert` (a cancellable
  `LivingConversionEvent.Pre`, `EventHooks.java:858-860`) before `finishConversion`. **`tick()` is not gated by
  `NoAI`**: the only NoAI gate is `isEffectiveAi()` (`Mob.java:1338`), tested by `LivingEntity.aiStep` for
  `serverAiStep` (`LivingEntity.java:3181`: goals, targets, navigation, controls) and for `travel` (`:3235`). So a
  NoAI zombie villager keeps counting down, does not move, has no goals and never attacks (the attack is a goal,
  `Zombie.addBehaviourGoals` `:131-141`); it still burns in daylight (`Mob.aiStep` `:484` `burnUndead`, not gated),
  and `removeWhenFarAway` is `!isConverting() && villagerXp == 0` (`:188`), so a frozen one that is not converting
  yet can despawn.
- `finishConversion(ServerLevel)` (`:231-274`) calls `convertTo(EntityTypes.VILLAGER,
  ConversionParams.single(this, false, false), lambda)`. In the lambda: gossips and offers are copied, the starter is
  looked up with `level.getPlayerByUUID(conversionStarter)` (`:259`, searches `level.players()`), and **only if that
  is a `ServerPlayer` in this level** does the cure trigger the advancement and
  `level.onReputationEvent(ReputationEventType.ZOMBIE_VILLAGER_CURED, player, villager)` (`:260-263`); then Nausea 200
  on the villager (`:266`) and `EventHooks.onLivingConvert(this, villager)` last (`:271`). A starter who is offline,
  dead or in another level gets nothing (the conversion still happens). `ServerLevel.onReputationEvent` (`:1707`)
  calls `Villager.onReputationEventFrom` (`Villager.java:883`): `MAJOR_POSITIVE` +20 and `MINOR_POSITIVE` +25 for the
  starter's UUID. A test reads it with `villager.getPlayerReputation(Player)` (`Villager.java:669`, public, the sum
  over all gossip types) or `villager.getGossips().getReputation(UUID, Predicate<GossipType>)`
  (`GossipContainer.java:109`; `getGossips()` public `:915`). Weights: `GossipType` `MAJOR_POSITIVE` 5,
  `MINOR_POSITIVE` 1 (`GossipType.java:9-10`), so a fresh cure is worth 125 (before the per-type caps). A mock player
  from `MockPlayers.inLevel` is a real `ServerPlayer` in `level.players()` (`placeNewPlayer`), so it qualifies.
- `ZombieVillager.mobInteract` (`:164-180`) with a golden apple: if the zombie villager has weakness it consumes one
  apple (`itemStack.consume(1, player)`), calls `startConverting(player.getUUID(), random.nextInt(2401) + 3600)` on
  the server and returns `SUCCESS_SERVER`; without weakness it returns `CONSUME` and does nothing. (So the vex's
  apple is a prop; `startConverting` is the real work.)
- Conversion: `Mob.convertTo(type, params, spawnReason, AfterConversion)` (`Mob.java:1263-1287`) creates the new mob,
  runs `params.type().convert(this, newMob, params)`, then the lambda (which posts the Post event), then
  `serverLevel.addFreshEntity(newMob)`, then `discard()`s the old mob (`SINGLE` discards, `ConversionType.java:15`,
  `:88`). So **inside `LivingConversionEvent.Post` the old mob is still alive and in the level, and the new mob is
  fully set up but not yet added** (no `EntityJoinLevelEvent` yet). `ConversionType.convertCommon` copies `NoAI`
  (`ConversionType.java:122`), persistence, silence, no-gravity, tags, name and custom data, and active effects
  (`:97-99`; the villager therefore also gets the zombie villager's Strength), but **no data attachments**.
- `LivingConversionEvent` (`event/entity/living/LivingConversionEvent.java:13`; game bus; extends `LivingEvent`):
  `Pre` (`:29`, cancellable, `getOutcome()` = the target `EntityType`, `setConversionTimer(int)`); `Post` (`:68`, not
  cancellable): `getEntity()` is the **old** mob (`LivingEvent.getEntity()` `:30`), `getOutcome()` (`:82`) the
  **new** `LivingEntity`. The old mob's attachments are readable (`getExistingData`, `hasData`). NeoForge itself
  listens (`AttachmentInternals.onLivingConvert`, `attachment/AttachmentInternals.java:61-64`) and runs
  `outcome.copyAttachmentsFrom(old, true)`, where `true` means *death* semantics: only attachment types built with
  `copyOnDeath()` are copied (`:52-53`). Our `cure`, `bribed` and `bribe_tried` types are not `copyOnDeath`, so the
  **new villager has no cure mark**, and a handler that must clear `NoAI` reads the mark from the old mob and calls
  `setNoAi(false)` on the outcome (a `LivingEntity`: cast to `Mob` first).
- `EntityTickEvent` (`event/tick/EntityTickEvent.java:18`; game bus): `Pre` (cancellable) and `Post` (`:51`,
  `getEntity()` from `EntityEvent`); both fire on server and client. **They are posted from
  `ServerLevel.tickNonPassenger` (`ServerLevel.java:861-866`: `commonTick()` and `tick()` between them) and
  `Entity.rideTick` (`Entity.java:2452-2458`), not from `LivingEntity.tick`** (the Javadoc of
  `EventHooks.java:952-967` says "tail of `LivingEntity#tick()`"; the call sites are the two above). The `Post` for a
  zombie villager therefore fires after the countdown in `ZombieVillager.tick`, in the same tick; on the tick the
  conversion finishes, the old mob has already been discarded when `Post` fires (a handler must test `isRemoved()`).
- `Mob.setNoAi(boolean)` (`Mob.java:1342`) flips bit 0 of the synced `DATA_MOB_FLAGS_ID`; `isNoAi()` (`:1357`); saved
  as the `NoAI` byte only when set (`:404-405`, read `:427`).
- Vanilla `Vex` (`monster/Vex.java`): `getOwner()` is `@Nullable LivingEntity` (`:136`, from `OwnableEntity`, resolved
  through `owner`, an `EntityReference<LivingEntity>`, `:52,141`), `setOwner(Mob)` (`:177`). `Vex` does not override
  `setTarget`; `Mob.setTarget(@Nullable LivingEntity)` (`Mob.java:257`) filters through `asValidTarget` (`:245`: null
  for a creative or spectator player or a `canAttack` refusal), then posts NeoForge's `LivingChangeTargetEvent` and
  stores the event's new target unless canceled. `setTarget(null)` is therefore accepted unless a listener cancels
  it. `getTarget()` (`:237`) applies the same `asValidTarget`; `getTargetUnchecked()` (`:241`) is the raw field. A
  **zombie villager's** own goals (inherited from `Zombie.addBehaviourGoals`, `:131-141`): target goals
  `HurtByTargetGoal` (1), `NearestAttackableTargetGoal` for `Player` (2, must see), `AbstractVillager` (3),
  `IronGolem` (3), `Turtle` (5). Vanilla vex goals: §21. `GoalSelector.removeAllGoals(Predicate<Goal>)`
  (`GoalSelector.java:32-40`) **stops running matches first** and then removes them; `removeGoal(Goal)` (`:42`) wraps
  it. `Vex.tick` keeps working with no goals: its `VexMoveControl` (§22) still moves it toward a wanted position, and
  the limited-life countdown (§21) is independent of goals.
- Potion stack with no effects: `PotionContents` is `record(Optional<Holder<Potion>> potion, Optional<Integer>
  customColor, List<MobEffectInstance> customEffects, Optional<String> customName)` (`PotionContents.java:42`), so the
  contents are `new PotionContents(Optional.empty(), Optional.of(color), List.of(), Optional.empty())` (canonical
  constructor, public). The one-argument constructor (`:70`) and `createItemStack(Item, Holder<Potion>)` (`:74`) only
  take a potion. Build the stack as `new ItemStack(Items.SPLASH_POTION)` (`Items.java:2432`) and
  `stack.set(DataComponents.POTION_CONTENTS, contents)`. `hasEffects()` (`:155`) is false for it. Weakness's color is
  the `MobEffect`'s color: `MobEffects.WEAKNESS` is `new MobEffect(MobEffectCategory.HARMFUL, 4738376)`
  (`MobEffects.java:75-79`), i.e. `0x484D48`, readable as `MobEffects.WEAKNESS.value().getColor()`
  (`MobEffect.java:143`).
- A thrown splash potion with such a stack: `ThrownSplashPotion` is in package
  `net.minecraft.world.entity.projectile.throwableitemprojectile` (`ThrownSplashPotion.java:22`; constructors
  `(Level, LivingEntity, ItemStack)` `:27` and `(Level, double, double, double, ItemStack)` `:31`); spawn it the way
  §22 shows (`Projectile.spawnProjectileUsingShoot`, `Projectile.java:225,241`). `AbstractThrownPotion.onHit`
  (`:68-92`) calls `onHitAsPotion` only `if (potion.hasEffects())` (`:74`), so nothing is applied to anyone; it then
  posts level event 2002 (the splash particles) with `potion.getColor()` (`:84`), which is the custom color, plus the
  glass-break sound (event 1053) unless the entity is silent, and discards itself. A splash potion with no effects and
  a custom color therefore splashes in that color and weakens nobody.
- Particles and sounds: `ItemParticleOption` (`core/particles/ItemParticleOption.java:9`) has two public
  constructors, `(ParticleType<ItemParticleOption>, Item)` (`:21`) and `(ParticleType<ItemParticleOption>,
  ItemStackTemplate)` (`:25`); **it takes no `ItemStack`** (26.3 uses `ItemStackTemplate`, constructors `(Item)`
  `ItemStackTemplate.java:40` and `(Holder<Item>)` `:58`). The type is `ParticleTypes.ITEM` (`ParticleTypes.java:93`).
  `ParticleTypes.HAPPY_VILLAGER` (`:87`) and `CLOUD` (`:33`) are `SimpleParticleType`.
  `ServerLevel.sendParticles(T particle, double x, double y, double z, int count, double xDist, double yDist, double
  zDist, double speed)` (`ServerLevel.java:1355`; `T extends ParticleOptions`; returns the number of players sent
  to). Sounds: `SoundEvents.GENERIC_EAT` is a **`Holder.Reference<SoundEvent>`** (`SoundEvents.java:697`),
  `SoundEvents.VILLAGER_AMBIENT` a plain `SoundEvent` (`:1677`); `Level.playSound(@Nullable Entity except, Entity
  source, SoundEvent, SoundSource, float, float)` (`Level.java:442`) and the `Holder<SoundEvent>` overload (`:446`)
  both exist, so pass `GENERIC_EAT` as is to the second and use `.value()` for the first. `Items.GOLDEN_APPLE`
  (`Items.java:1798`), `Items.EMERALD` (`:1649`).
- `EntityJoinLevelEvent` (`event/entity/EntityJoinLevelEvent.java:30`; game bus, cancellable, both sides):
  `loadedFromDisk()` (`:55`) is **true only for entities read back from a chunk**
  (`PersistentEntitySectionManager.processPendingLoads` `:249-253` and `addLegacyChunkEntities` `:117-119`); it is
  **false** for `addFreshEntity` (`ServerLevel.addEntity` `:1030-1035`, then `addNewEntity`
  `PersistentEntitySectionManager.java:70-72`), world-gen entities (`:124-126`) and a cross-dimension arrival
  (`addDuringTeleport`, §21). At the event, a loaded entity's save data (including attachments, `Entity.java:2246`)
  has already been read and its goals already exist (`registerGoals` runs in the `Mob` constructor), so
  `hasData(BRIBED)` is readable and goals can be stripped then. Because a cross-dimension arrival is a save-and-load
  copy that reports `loadedFromDisk() == false`, the bribed vex's handler keys on the mark, not on
  `loadedFromDisk()`.
- Line of sight: `hasLineOfSight` is a **`LivingEntity`** method, not `Entity`'s: `hasLineOfSight(Entity target)`
  (`LivingEntity.java:3445`) clips a `COLLIDER` ray from this entity's eye to the target's x/z at the target's eye
  height (`target.getEyeY()`), false across levels or beyond 128 blocks; it ignores where the viewer is looking. A
  `Player` is a `LivingEntity`, so `player.hasLineOfSight(vex)` is the geometric "nothing solid between us" test;
  "none of those players has line of sight" (spec §3.2) is that test, not a view-cone test. `Sensing.hasLineOfSight`
  (`ai/sensing/Sensing.java:24`) is a per-mob cache of the same call.
- Data attachments (NeoForge): `AttachmentType.builder(Supplier<T>)` (`attachment/AttachmentType.java:109`),
  `Builder.serialize(MapCodec<T>)` (`:198`; the entity saves it under the attachments key, `Entity.java:2176`, and
  `deserializeAttachments` restores it on load, `:2246`), `copyOnDeath()` (`:237`, requires a serializer). On an
  `Entity` (an `IAttachmentHolder`): `hasData(AttachmentType)` (`IAttachmentHolder.java:24`), `getData` (`:39`,
  **stores and returns the default when absent**), `getExistingData(AttachmentType)` returning `Optional<T>` (`:55`),
  `getExistingDataOrNull` (`:72`), `setData(type, value)` (`:87`, returns the previous value or null),
  `removeData(type)` (`:103`); each also has a `Supplier<AttachmentType<T>>` overload, so a `DeferredHolder` passes
  directly. Saved with the entity; copied to a converted mob only for `copyOnDeath` types (see Conversion above);
  `restoreFrom` (cross-dimension) keeps serializable ones (§21).
- Access transformer, the line added to `accesstransformer.cfg`:
  `public net.minecraft.world.entity.monster.zombie.ZombieVillager startConverting(Ljava/util/UUID;I)V`
  (descriptor from `startConverting(@Nullable UUID, int)` returning `void`). Proven two ways after `./gradlew build`
  re-ran `transformSources`: the regenerated `build/moddev/artifacts/minecraft-patched-26.3.0.23-beta-sources.jar`
  shows `public void startConverting(@Nullable UUID player, int time)` at `ZombieVillager.java:196`, and a scratch
  class in `src/main/java` calling `zombieVillager.startConverting(uuid, 400)` compiled (`./gradlew compileJava`,
  exit 0) and was then deleted.
- GameTest baseline on the Task 1 tree: `All 304 required tests passed` (also in the plan's Resume State).

Found while building (verified against the sources or the code):

- `GameTestHelper.onEachTick(Runnable)` (`GameTestHelper.java:1150`) calls `testInfo.setRunAtTickTime(i, action::run)`
  for every tick from now to the timeout, so it puts one entry per remaining tick into the test's
  `Object2LongOpenHashMap<Runnable>` (`GameTestInfo.java:38,172`), each keyed by a fresh lambda. The tick loop walks
  that map with an iterator while the entries run and removes each with `it.remove()` (`GameTestInfo.java:122-134`).
  A test that also schedules a delayed action (`runAfterDelay`, `runAtTickTime`: the padded wrapper does) puts into
  the same map from inside an entry that is running; that crashed the GameTest server in the map's iterator. It is
  unsafe whenever a test also schedules delayed actions. The replacement is `BoundVexTestSupport.everyTick`, a
  parallel `startSequence().thenExecuteFor(span, action)`, which adds no entries to the map.
- `GameTestSequence.thenWaitUntil(long expectedDelay, Runnable)` (`GameTestSequence.java:24`) is not "wait up to N
  ticks": when the assertion finally passes, `tick` compares the ticks since the previous event with `expectedDelay`
  and fails the test with `test.error.sequence.invalid_tick` unless they are equal (`GameTestSequence.java:111-114`).
  `thenWaitAtLeast` is the minimum-delay form; the plain `thenWaitUntil(Runnable)` has no delay check.
- The vex's move control (`Vex.VexMoveControl.tick`, `Vex.java:299-327`) accelerates toward the wanted point
  (`delta.scale(speed * 0.05 / length)` added to the velocity each tick) and switches to `WAIT` only when the distance
  is under `getBoundingBox().getSize()` (about 0.5 blocks for a vex), then halves its velocity. A vex ordered to the
  zombie villager's head therefore ends inside the head, with momentum. To hold a distance, order it to a point short
  of the target, or call `getMoveControl().setWait()` and zero the velocity once it is near enough.
- A goal's `canContinueToUse` is asked only on the selector's full pass, which `Mob.serverAiStep` runs only when
  `tickCount + getId()` is even (§21, "The goal clock"); on the other ticks only `tickRunningGoals(false)` runs, which
  calls `tick()` on goals with `requiresUpdateEveryTick()` (`Mob.java` around `:750-763`, `GoalSelector.java:96-107`).
  So a goal whose own work finished on an odd tick gets one more `tick()` before `canContinueToUse` can end it; a
  `tick()` that has a side effect (conjuring an item) must guard on its own finished flag.
- In one full pass `GoalSelector.tick` (`GoalSelector.java:66-94`) first stops every running goal whose
  `canContinueToUse` is false or whose flags are disabled, then asks `canUse` of every goal that is not running,
  including the one just stopped, in the same pass; only then does it tick the running goals. A goal that aborts
  because the approach timed out can therefore be started again at once by its own `canUse`; that is why the cure and
  the bribe keep a retry delay (`RETRY_DELAY`).
- `LivingChangeTargetEvent` canceled keeps the **old** target: `Mob.setTarget` stores the event's new target only
  `if (!changeTargetEvent.isCanceled())` (`Mob.java:259-262`). Cancelling a change to a new target does not clear an
  existing one: an iron golem that already targets a zombie villager keeps hitting it after the cure mark appears, so
  the claim must call `golem.setTarget(null)` itself (a null target is not canceled by `GolemMercy`, whose check is
  `target != null && ...`), with the mark set first so that the golem's target goals cannot hand the same target
  straight back.

Where the sources differ from the plan or the spec (the sources win):

- `EntityTickEvent.Post` is posted from `ServerLevel.tickNonPassenger` and `Entity.rideTick`, not at the tail of
  `LivingEntity.tick` as `EventHooks`' Javadoc says; the same-tick behavior the spec needs holds.
- `hasLineOfSight` is declared on `LivingEntity`, not `Entity`, and is a geometric clip, not a "looking at" test.
- `ItemParticleOption` takes an `Item` or an `ItemStackTemplate`, never an `ItemStack`.
- `SoundEvents.GENERIC_EAT` is a `Holder.Reference<SoundEvent>`; `VILLAGER_AMBIENT` is a `SoundEvent`.
- `ThrownSplashPotion` lives in `projectile.throwableitemprojectile`.
- NeoForge's own `LivingConversionEvent.Post` listener copies only `copyOnDeath` attachments, so the new villager has
  no cure mark (as the spec assumes) and the old mob is readable inside `Post` (it is discarded after).
- A frozen zombie villager still burns in sunlight and can despawn while not converting; the spec covers the sunlight
  (playtest item), the despawn is new and harmless (the 300-tick release rule never runs on a removed mob).

## 24. Evoking II Part 5 (world helpers) (Evoking II Part 5, Task 1)

Verified against `build/mc-src` (vanilla with NeoForge patches) and `build/nf-src`; paths are under
`net/minecraft/` and `net/neoforged/neoforge/` respectively.

- **Velocity sync.** `Entity.syncVelocity` is a public boolean field (`world/entity/Entity.java:284`); `hurtMarked` does
  not exist. `ServerEntity.sendChanges` sends `ClientboundSetEntityMotionPacket` to tracking players *and the entity's
  own client* and clears the flag (`server/level/ServerEntity.java:209-212`). Setting the velocity alone sends nothing.
- **What a player is doing.** A `ServerPlayer`'s `getDeltaMovement()` is not the client's velocity: the client moves
  itself. `ServerPlayer.getKnownMovement()` (`server/level/ServerPlayer.java:2382`) is the last movement the client
  reported (`ServerGamePacketListenerImpl.handleMovePlayer` → `setKnownMovement`,
  `ServerGamePacketListenerImpl.java:2315`). A push reads the known movement, adds to it, and sends the sum.
- **Fluids on a mock player.** `Entity.isInLava()` is `!firstTick && fluidInteraction.isInFluid(LAVA_TYPE)`
  (`Entity.java:1782-1783`); `isUnderWater()` is `wasEyeInWater && isInWater()` (`Entity.java:1656-1657`).
  `baseTick()` (public, `Entity.java:538`) fills the fluid state through `updateFluidInteraction()` (protected,
  `:559`, `:1688`), sets `wasEyeInWater` from the state *before* that update (`:558`) and clears `firstTick` last
  (`:588`). So `soak` calls `baseTick()` twice, and both `isInLava` and `isUnderWater` need the second call. A GameTest
  mock player is never ticked. `LivingEntity.baseTick` also burns and drowns: tests call
  `setPermanentlyInvulnerable(true)` first (`Entity.setInvulnerable` does not exist; `Entity.java:3158`). Verified in
  `bound_vex_world_setup_fluids`: lava, water and air each give exactly the expected answer after `soak`.
- **`ProjectileImpactEvent`** (`event/entity/ProjectileImpactEvent.java`, cancellable; `getProjectile()`,
  `getRayTraceResult()`). Vanilla posts it from
  `AbstractHurtingProjectile.tick()` (the cancel behavior below is that class's; arrows, throwables and shulker bullets
  also post it, each with its own handling) through
  `EventHooks.onProjectileImpact(Projectile, HitResult)` (`event/EventHooks.java:704`; call in
  `AbstractHurtingProjectile.java:74`; true = canceled). Canceled: the projectile is not discarded, moves by its
  velocity this tick and tests again next tick.
- **`Projectile.deflect`** (`world/entity/projectile/Projectile.java:301-318`): two overloads,
  `deflect(ProjectileDeflection, @Nullable Entity deflector, @Nullable EntityReference<Entity> newOwner,
  boolean byAttack, Vec3 power)` and the same with `double power` (which builds `new Vec3(p, p, p)`). It runs the
  deflection, sets the owner, calls `onDeflection(byAttack)`; always true. `ProjectileDeflection` is a functional
  interface `(projectile, entity, random, Vec3 power)`. `AbstractHurtingProjectile.onDeflection(true)` sets
  `accelerationPower = 0.1` (`:183-189`). `REVERSE` halves the speed; `AIM_DEFLECT` aims along the deflector's look
  (`ProjectileDeflection.java:11-21`).
- **Ghast one-hit rule.** `monster/Ghast.isReflectedFireball` (`Ghast.java:76-78`): the direct entity is a
  `LargeFireball` and the causing entity a `Player`; then `hurtServer` deals 1000 (`:100-104`). (The class is
  `world/entity/monster/Ghast`, not in a `ghast` package.)
- **`ExplosionKnockbackEvent`** (`event/level/ExplosionKnockbackEvent.java`, not cancellable): `getAffectedEntity()`,
  `getKnockbackVelocity()`, `setKnockbackVelocity(Vec3)`, `getAffectedBlocks()`, and `getExplosion()` from
  `ExplosionEvent` (a `ServerExplosion` in `world/level/ServerExplosion.java`: `getDirectSourceEntity()`,
  `getIndirectSourceEntity()`, `getDamageSource()`). Posted by `EventHooks.getExplosionKnockback`
  (`EventHooks.java:630`) after the damage, before `pushFromExplosion` (`ServerExplosion.java:207-208`).
- **`EndCrystal.hurtServer`** (`world/entity/boss/enderdragon/EndCrystal.java:89-109`): returns false when
  `isInvulnerableToBase(source)` (so invulnerable crystals ignore it) or when the attacker is an `EnderDragon`;
  otherwise removes the crystal and, unless the source is itself an explosion (`IS_EXPLOSION`), explodes with power 6,
  the crystal as the explosion's source, interaction `BLOCK`, and `damageSources().explosion(crystal, attacker)` as the
  damage source (direct entity = the crystal, causing entity = the attacker).
- **`EnderDragonFight`** (not `EndDragonFight`; `world/level/dimension/end/EnderDragonFight.java`):
  `ServerLevel.getDragonFight()` (`ServerLevel.java:1824`, null outside the End),
  `EnderDragonFight.dragonUUID()` (`EnderDragonFight.java:595`, nullable), then `level.getEntity(UUID)`.
- **`Consumable.onConsume(Level, LivingEntity, ItemStack)`** (`world/item/component/Consumable.java:77-90`): sound and
  particles, the item-used statistic and the consume-item trigger for a `ServerPlayer`, the `ConsumableListener`
  components, the consume effects (server side), a game event, then `stack.consume(1, user)`. The enchanted golden
  apple (`Consumables.ENCHANTED_GOLDEN_APPLE`, `Consumables.java:26-37`): Regeneration amplifier 1 for 400 ticks,
  Resistance 6000, Fire Resistance 6000, Absorption amplifier 3 (IV) for 2400.
- **Height map.** `Level.getHeight(Heightmap.Types, x, z)` (`world/level/Level.java:349-357`) is the chunk's height
  plus one, the first free Y above the top block; an unloaded column gives `getMinY()`. An empty loaded column gives
  `getMinY()` too.
- **`Level.isDarkOutside()`** (`Level.java:389-395`): `!hasFixedTime() && !isBrightOutside()`, with
  `isBrightOutside()` = `!hasFixedTime() && skyDarken < 4`. So false in a fixed-time dimension (Nether, End).
- **Goal priorities.** A negative priority is legal. A goal starts only if every current holder of its flags is
  interruptable and has a strictly higher priority number; the holders are stopped (`GoalSelector.java:66-94`).
- **Clip.** `new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity)`
  (`world/level/ClipContext.java:28`); a miss has `HitResult.Type.MISS`.
- **The day and night pins.** `GameTestServer` turns off `SPAWN_MOBS` and `ADVANCE_WEATHER` only
  (`gametest/framework/GameTestServer.java:96-97`), so the clock keeps running during a test.
  `TestEnvironmentDefinition.ClockTime(Holder<WorldClock>, int)` needs the clock's holder when it is built, but
  `RegisterGameTestsEvent.registerEnvironment(Identifier, TestEnvironmentDefinition<?>)` runs before any registry is
  at hand and `ServerClockManager.getInstance` rejects any holder but the registry's own
  (`world/clock/ServerClockManager.java:75-82`). So `gametest/OverworldTime(int time)` implements
  `TestEnvironmentDefinition<Long>` (`setup(ServerLevel)`, `teardown(ServerLevel, Long)`, `codec()`), looks the holder
  up with `level.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK).getOrThrow(WorldClocks.OVERWORLD)` at setup,
  and calls `server.clockManager().setTotalTicks(clock, time)` as `ClockTime.setup` does. Every environment gets
  one: 18000 for `NIGHT`, 6000 for the rest. Proven by `bound_vex_world_setup_night` and `bound_vex_world_setup_day`.
- **Test environments are sent to every joining client.** `Registries.TEST_ENVIRONMENT` is in
  `RegistryDataLoader.SYNCHRONIZED_REGISTRIES`, and `SynchronizeRegistriesTask.sendRegistries` encodes each entry
  with `TestEnvironmentDefinition.DIRECT_CODEC`, which dispatches on the definition's type in
  `BuiltInRegistries.TEST_ENVIRONMENT_DEFINITION_TYPE`. A definition whose codec is not registered there fails with
  "Unregistered holder", the server swallows the error, and the client waits on "Loading terrain" forever: every world
  join broke that way while `OverworldTime` had an unregistered `MapCodec.unit` (2026-11-10). So a custom definition
  needs a real codec registered as its type (`SpellcraftGameTests.ENVIRONMENT_TYPES`, `spellcraft:overworld_time`).
  Neither the GameTest server nor `runData` nor a client that only reaches the title screen sends registries; the
  GameTest `bound_vex_world_setup_registries_reach_a_client` packs and decodes them as a join does.
- **The GameTest world is flat.** Every dimension of the GameTest server's "Test Level" has a solid floor at
  `y = 0..3` (bedrock, then three layers of stone of the dimension), even far from the origin in the End. So "the End
  with nothing to land on" needs the floor removed: `BoundVexWorldTestSupport.endVoid` clears every block below the
  slot's Y in its forced chunks (found through the height map), with `Block.UPDATE_CLIENTS` only, and puts them back.
  Without that, `getHeight` in the End void gives 4, not `getMinY()`.
- **Private slots.** A slot is a grid point 200 blocks from its neighbors; End slots are 450..850 blocks from the
  origin at `y = 80`, Nether slots start at `x = 1000` at `y = 100`. A forced chunk in a slot is entity-ticking within
  the setup test (a Bound Vex there has `tickCount > 0` five ticks after the helper returned), so `room`/`endVoid`
  need no extra wait.
- **Cleanup is tested and always completes.** `Place.clean()` runs every step (entities, block restores, unforce,
  slot release, active-set removal) even if one throws, rethrows the first failure, and is a no-op the second time;
  `Place.finish()` adds the player's return to `FangGameTests.STAND`. `whenDone` runs it at the end of the test.
  `bound_vex_world_setup_cleanup_end_void` and `..._cleanup_room` call it by hand and check the slot, blocks, forced
  chunks (`ServerLevel.getForceLoadedChunks()`), entities and player; a second call changes nothing. They wait until
  an entity in the place has ticked first: in a busy full run, a cleanup three ticks after the spawn once missed the
  vex, so a place that ends within a few ticks of its first entity may leave it behind.
- **Helper rule.** Every block a test changes in a slot goes through `BoundVexWorldTestSupport.platform` or
  `BoundVexWorldTestSupport.set(helper, level, pos, state)`; both record the block's first state in the place and
  restore it at cleanup. Blocks an explosion destroys are restored only if they were placed through them.
- **`ServerPlayer.teleportTo` and the void catch.** `ServerPlayer.teleportTo` (`ServerPlayer.java:1824`) calls
  `Entity.teleportTo` (`Entity.java:3466`), which builds a `TeleportTransition` with `Vec3.ZERO` as its movement and
  calls `ServerPlayer.teleport` (`ServerPlayer.java:1176`). That method returns null (so `teleportTo` returns false)
  when the NeoForge travel event is canceled (`CommonHooks.onTravelToDimension`) or the player is removed. It dismounts the
  player (`removeVehicle`, line 1190), and the position packet carries the transition's zero movement
  (`PositionMoveRotation.of`, lines 1194 and 1217), also on the client: no `setDeltaMovement`, `stopRiding` or
  `syncVelocity` is needed. It does **not** reset the fall distance: `resetFallDistance()` is still the caller's job.
- **Which reads load a chunk.** `Level.getBlockState` (`Level.java:370`) calls `getChunk(x, z)`, which loads or
  generates the chunk on the server thread. `Level.getHeight` (`Level.java:349-352`) does not: it asks `hasChunk` first
  and reports `getMinY()` for an unloaded column. The non-loading test is `LevelReader.hasChunk(chunkX, chunkZ)`
  (`ServerChunkCache.hasChunk`, `ServerChunkCache.java:263`); `hasChunkAt(BlockPos)` calls it but is deprecated. The
  void catch uses `hasChunk(SectionPos.blockToSectionCoord(x), …)` and trusts a last ground in an unloaded chunk.
- **`LivingDamageEvent.Post` and the crit's show.** `LivingEntity.hurtServer` posts it (`CommonHooks.onLivingDamagePost`,
  `LivingEntity.java:1355`) after `actuallyHurt`, whenever the hit was not dropped earlier. A hit canceled in
  `LivingIncomingDamageEvent`, or one the invulnerability frames refuse (`damage <= lastHurt`, `LivingEntity.java:1273`),
  returns before it. It is **not** a proof that health was lost: a source the victim is invulnerable to, or a fully blocked
  hit, still posts it with `getInflictedDamage()` 0. A harder hit inside the frames posts it with
  `shouldCauseSideEffects()` false (the hurt sound is skipped the same way). The crit's particles and sound require a
  Bound Vex's End melee source, `shouldCauseSideEffects()` and `getInflictedDamage() > 0`.

## 25. Evoking II, Part 6: team moves (Evoking II Part 6, Task 1)

Verified against `build/mc-src` (vanilla with NeoForge patches) and `build/nf-src`; paths are under
`net/minecraft/` and `net/neoforged/neoforge/` respectively.

- **A crossbow fires only what is loaded.** `CrossbowItem.performShooting(Level, LivingEntity shooter, InteractionHand,
  ItemStack weapon, float power, float uncertainty, @Nullable LivingEntity targetOverride)` (`world/item/CrossbowItem.java:170`)
  reads `DataComponents.CHARGED_PROJECTILES` off the weapon, sets it to `EMPTY`, and shoots the stacks it held through
  `ProjectileWeaponItem.shoot` (`world/item/ProjectileWeaponItem.java:73`). The loading that adds Multishot's two
  extra projectiles is `draw` (`ProjectileWeaponItem.java:133`; `processProjectileCount` is called at `:138`), run only by
  `tryLoadProjectiles` (`CrossbowItem.java:91`); `performShooting` never calls it. So a mob that sets
  `CHARGED_PROJECTILES` by hand (`ChargedProjectiles.ofNonEmpty(List<ItemStack>)`,
  `world/item/component/ChargedProjectiles.java:44`) gets exactly those projectiles. `performShooting` is an instance
  method: call it on the stack's `CrossbowItem` (`weapon.getItem() instanceof CrossbowItem crossbow`). `shoot` marks
  arrows as crits only for a `Player` shooter, and only a `Player` shooter posts `EventHooks.onArrowLoose`. The arrow
  constructor throws `IllegalArgumentException` if `firedFromWeapon` is empty (`AbstractArrow.java:97-99`), so the
  weapon stack must be non-empty.
- **Multishot's spread comes from the stack.** `shoot` calls `EnchantmentHelper.processProjectileSpread`
  (`world/item/enchantment/EnchantmentHelper.java:311`); the Multishot data file (`data/minecraft/enchantment/multishot.json`)
  gives `projectile_spread` 10 at level 1 (`linear`, base 10, 10 more per level above the first), so three projectiles
  leave at 0° and ±10°. The enchantment must be on the
  weapon stack: `ItemStack.enchant(Holder<Enchantment>, int)` (`world/item/ItemStack.java:1090`), the holder from
  `level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.MULTISHOT)`
  (`world/item/enchantment/Enchantments.java:123`; `InfinityDeathGameTests` makes the same lookup).
- **Durability.** `shoot` calls `weapon.hurtAndBreak(getDurabilityUse(projectile), …)` per projectile
  (`ProjectileWeaponItem.java:101`; a rocket costs 3, `CrossbowItem.getDurabilityUse`, line 166). `ItemStack.isDamageableItem()`
  is false while the stack has `DataComponents.UNBREAKABLE` (`ItemStack.java:448-449`), and the private
  `ItemStack.processDurabilityChange` (`ItemStack.java:492`) then returns 0. `UNBREAKABLE` is a `Unit` component
  (`core/component/DataComponents.java:126`): `stack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE)`
  (`net.minecraft.util.Unit` is an enum).
- **Arrow pickup.** `AbstractArrow.pickup` defaults to `DISALLOWED` (`world/entity/projectile/arrow/AbstractArrow.java:71`).
  Only a stack carrying `INTANGIBLE_PROJECTILE` (set by `useAmmo`, which a hand-loaded volley skips) makes it
  `CREATIVE_ONLY` (`AbstractArrow.java:91-93`). A vex's volley arrows are therefore not pickable, with nothing to set.
  (`AbstractArrow.setOwner`, `AbstractArrow.java:626-634`, flips `DISALLOWED` to `ALLOWED` for a `Player` owner; a vex
  owner never does.)
- **Inaccuracy a mob uses.** `RangedAttackMob.rangedAttackUncertainty(Level)` is `14 - level.getDifficulty().getId() * 4`
  (`world/entity/monster/RangedAttackMob.java:9-10`); a Bound Vex is no `RangedAttackMob`, so `VexShots` repeats the formula.
- **Rockets.** `CrossbowItem.createProjectile` (`CrossbowItem.java:152`) builds a `FireworkRocketEntity(level, stack,
  shooter, x, eyeY − 0.15, z, shotAtAngle = true)` (`world/entity/projectile/FireworkRocketEntity.java:88`) for a firework
  stack; `getShootingPower` (`CrossbowItem.java:81`) is 1.6 for a rocket. `Fireworks(int flightDuration,
  List<FireworkExplosion>)` (`world/item/component/Fireworks.java:17`), `FireworkExplosion.DEFAULT`
  (`FireworkExplosion.java:28`). `dealExplosionDamage` (`FireworkRocketEntity.java:227`) deals damage only if the
  explosion list is non-empty: `5 + 2 × explosions` scaled by `sqrt((5 − distance) / 5)` to every `LivingEntity`
  within 5 blocks that a ray from the rocket reaches (a ray to the target's feet or 0.5 above), with
  `damageSources().fireworks(rocket, owner)` (`world/damagesource/DamageSources.java:227`): direct entity the rocket,
  causing entity the owner (the vex), which is what `BoundVexEvents.onIncomingDamage` reads.
- **Deflecting.** `Projectile.deflect(ProjectileDeflection, @Nullable Entity, @Nullable EntityReference<Entity> newOwner,
  boolean byAttack, double power)` (`world/entity/projectile/Projectile.java:313`) builds `Vec3(power, power, power)` and
  runs the deflection, sets the owner, calls `onDeflection`. `ProjectileDeflection.REVERSE`
  (`world/entity/projectile/ProjectileDeflection.java:11`) multiplies the velocity by `−power × 0.5` per axis and sets
  `needsSync`: power 2.0 is a full reversal. `EntityReference.of(entity)` (`world/entity/EntityReference.java:43`).
- **Knockback direction.** `LivingEntity.knockback(double power, double xd, double zd, DamageSource, float damage)`
  (`world/entity/LivingEntity.java:1740`, delegating to the six-argument overload at line 1714) moves the victim along
  `−(xd, zd)`: pass `(attacker − victim)` to push the victim away from the attacker. It scales by
  `1 − KNOCKBACK_RESISTANCE` (line 1721; a Ravager resists 75 %, `Ravager.java:102`) and posts `LivingKnockBackEvent`
  (line 1715).
- **Swing.** `Mob.swingForAttack(InteractionHand)` (`world/entity/Mob.java:1524`) is the public swing (the spec's
  "`swing(MAIN_HAND)`" does not exist in this form in 26.3; `Mob.swing(InteractionHand, SwingAnimation)` also exists,
  `Mob.java:1529`, and `swingForAttack(InteractionHand.MAIN_HAND)` needs no animation argument).
- **Attributes.** `LivingEntity.getAttribute(Holder<Attribute>)` is `@Nullable` (`LivingEntity.java:2287`); `Ghast`,
  `Shulker` and `EnderDragon` define no `ATTACK_DAMAGE`; `Vindicator` 5, `Ravager` 12 (`monster/illager/Vindicator.java:94`,
  `monster/Ravager.java:103`). A brain mob's `getTarget()` reads its brain (`world/entity/monster/warden/Warden.java:474` → `Mob.getTargetFromBrain`, `Mob.java:253`).
- **Entities across levels.** `ServerLevel.getEntityInAnyDimension(UUID)` (`server/level/ServerLevel.java:1533`) looks in
  the level, then in every other level of the server; `Level.getEntity(UUID)` (`world/level/Level.java:846`) only in its own.
- **The server config enum.** `ModConfigSpec.Builder.defineEnum(String, V)` returns `EnumValue<V>`
  (`neoforge/common/ModConfigSpec.java:642`, class at line 1361); `get()` reads the live value, `set(V)` is what
  `GameTestSupport.withConfig` uses.
- **Keys.** `InputConstants.KEY_J = 13`, `KEY_K = 14` (`com/mojang/blaze3d/platform/InputConstants.java:50-51`); no vanilla
  mapping in `net/minecraft/client` uses either. `LocalPlayer.sendOverlayMessage(Component)`
  (`client/player/LocalPlayer.java:465`); on the server `ServerPlayer.sendOverlayMessage`
  (`server/level/ServerPlayer.java:1915`; the base `Player.sendOverlayMessage`, `Player.java:1414`, is empty).
- **Packet codecs.** `ByteBufCodecs.BYTE` (`network/codec/ByteBufCodecs.java:72`), `NeoForgeStreamCodecs.enumCodec(Class)`
  (`neoforge/network/codec/NeoForgeStreamCodecs.java:62`), `StreamCodec.composite` with two fields.
- **Vex flight.** `Vex.VexMoveControl.tick` (`world/entity/monster/Vex.java:299-326`): each tick adds `delta × speed × 0.05 /
  length` to the velocity, goes to `WAIT` (and halves the velocity) when within the vex's box size of the wanted spot,
  and turns the vex toward its target when it has one. "Normal speed" is the charge goal's modifier, 1.0.
- **Holding a distance with the vex move control.** Because it only adds `0.05 x speed` to the velocity a tick and coasts to
  a stop near the wanted point, a plain `moveControl.setWantedPosition` toward a ring point settles well outside the ring
  (a 2-block Evader orbit settled at about 3.1 blocks; a Shield back-off aimed at 6 stopped inside 6). As built, the
  orbit steers with a position/velocity push plus feed-forward, melee Raid members use a spring plus damping inside 3
  blocks of the enemy, and the Shield back-off aims at 7 and holds from 6.
- **Mock players never tick.** A GameTest mock player is not ticked by the server and fires no `PlayerTickEvent`, so
  tests step `TeamMoves.tick(player)` by hand; the scan clock is a stored game-time deadline (`NEXT_SCAN`, kept apart from the per-summoner record), not
  `tickCount`.
- **Rescues and kits.** A rescue does not conjure its bucket or apple while the main hand holds a kit item, so it never
  dismisses a kit slot; a preempted job goal's `stop` is what can.
- **Unhurtable mobs in tests.** `Entity.setPermanentlyInvulnerable(boolean)` (`world/entity/Entity.java:3158`) is the call;
  there is no `setInvulnerable`. `Entity.getEyePosition()` is final (`Entity.java:2032`); `getItemEnchantmentLevel(Holder<Enchantment>,
  ItemInstance)` (`EnchantmentHelper.java:53`) reads Multishot off a stack.
- **A dead player is still ticked.** (Part 5's `BoundVexRescueLifecycleGameTests.dieAndTick`:) `PlayerTickEvent.Post` fires
  for a dead player until it respawns, so `TeamMoves.tick` sees `isAlive() == false`.
- **Baseline.** The first full `./gradlew runGameTestServer` of Part 6 (Task 1) reported `All 497 required tests passed`
  (measured on 981eae7); every Part 6 gate compares against 497 plus the tests the task added.
  As built, the Part 6 total was 630 required tests at Task 13 and is 650 required tests (three full runs in a row) after the branch review's fixes and the re-review's.
- **Later additions to this section.** Tasks 2 to 13 and the review fixes extended it beyond the Task 1 baseline: keys,
  codecs, `Mob.swingForAttack`, attributes, entities across levels, vex flight, mock players, and the two bullets below.
- **Rocket aim.** `CrossbowItem.shootProjectile` with a target override aims at `target.getY(1/3)` and adds
  `0.2 * flatDistance` to the vertical component (`CrossbowItem.java:107-125`), which is an arrow's drop; a
  `FireworkRocketEntity` built with `shotAtAngle = true` (`FireworkRocketEntity(Level, ItemStack, Entity, x, y, z,
  boolean)`) has no gravity and flies that lifted line over a short enemy. `VexShots.rocket` therefore builds the rocket
  itself and calls `Projectile.spawnProjectileUsingShoot(projectile, level, stack, dx, dy, dz, power, uncertainty)`
  (`Projectile.java:241`) at the un-lifted aim point. The blast's damage source is `fireworks(rocket, owner)`: the direct
  entity is the rocket and the causing entity the vex, which the friendly-fire backstop reads.
- **A player's motion on the server.** `ServerPlayer.getDeltaMovement()` stays near zero (the client moves the player);
  `Entity.getKnownMovement()` (`Entity.java:4265`, overridden in `ServerPlayer`) is the real motion, and is
  `getDeltaMovement()` for any other entity.

## 26. Evoking II, Part 7: Casters, Mirror, Ghostrail, scroll mobs, villager ghosts (Evoking II Part 7, Task 1)

Verified against `build/mc-src` (vanilla with NeoForge patches) and `build/nf-src`; paths are under
`net/minecraft/` and `net/neoforged/neoforge/` respectively.

- **When a spell's effect "starts".** `MobEffect.onEffectAdded(LivingEntity, int)` (`world/effect/MobEffect.java:108`; the
  default plays the effect's sound, so an override calls `super`) is reached from `LivingEntity.addEffect`
  (`world/entity/LivingEntity.java:1050-1057`) only when the entity had no such effect (`effect == null`), after the instance is
  already in `activeEffects`. An existing effect goes through `effect.update` and `onEffectUpdated` instead. `forceAddEffect`
  (`:1085`) and a reload from a save (`:832-836`, `activeEffects.put`) never call the `MobEffect` hook. So a scroll, a Caster, a mob
  and `/effect give` all start Mirror through `addEffect`, and a relog mid-effect does not spawn a second set. The client never reaches
  that hook: `ClientPacketListener.java:1832` calls `forceAddEffect`, which reaches only `LivingEntity.onEffectAdded(instance, source)`
  (`LivingEntity.java:1116`, a server-only body). The `isClientSide()` test in `MirrorEffect.onEffectAdded` is therefore a harmless
  guard, not a necessity; build no client behavior on a client-side hook call.
- **Death and removal.** A dead *player's* effects are NOT cleared (they stay until the respawn), so an effect-based "the caster is
  gone" check never fires for a player on the death screen; Mirror needs a `LivingDeathEvent` handler for players. A *mob's*
  `LivingEntity.remove(reason)` (`LivingEntity.java:742-745`) calls `triggerOnDeathMobEffects` (`:760`, which calls
  `MobEffect.onMobRemoved(ServerLevel, LivingEntity, int, Entity.RemovalReason)`, `MobEffect.java:113`, then clears the effects) only for
  `KILLED` and `DISCARDED`; `UNLOADED_TO_CHUNK` (`Entity.java:4421`) skips it. A removed mob is also no longer found by
  `server.getEntities().get(uuid)`.
- **Player.noPhysics.** `Player.tick()` (`world/entity/player/Player.java:241`) runs `net.neoforged.neoforge.event.EventHooks.firePlayerTickPre(this)`
  (`:242`) and then `this.noPhysics = this.isSpectator();` (`:243`, the spec's number is right). That is the first `isSpectator()` call
  in `tick()` (ordinal 0; the second is the `if (this.isSpectator() || this.isPassenger())` on `:244`). `Player.isSpectator()` is
  concrete (`:1721`, `return this.gameMode() == GameType.SPECTATOR`), and the Mixin owner is `Player`. `Entity.noPhysics`
  is a public field (`world/entity/Entity.java:253`). `Entity.isInWall()` returns false while `noPhysics` (`:2321-2323`), so a Ghostrail
  carrier is never "in a wall"; the Casters and ghosts test the effect first. `Entity.isAffectedByBlocks()` (`:1030`) is
  `!noPhysics`, so a Ghostrail carrier also triggers no block effects (portals, pressure plates, cobweb, honey, powder snow); this is
  a playtest item (Task 15).
- **Target changes.** `LivingChangeTargetEvent(LivingEntity, @Nullable LivingEntity, ILivingTargetType)`
  (`event/entity/living/LivingChangeTargetEvent.java:40`): `getNewAboutToBeSetTarget()` `:51`, `setNewAboutToBeSetTarget` `:60`,
  `getTargetType()` `:67`; the two stock types are `LivingTargetType.MOB_TARGET` (`Mob.setTarget`) and `BEHAVIOR_TARGET`
  (`:91-100`). Cancelling keeps the old target. `TargetGoal` re-sets its target every tick (`TargetGoal.java:70`), so Mirror
  rolls only when the new target differs from `mob.getTarget()`.
- **Spawn equipment.** `FinalizeSpawnEvent(Mob, …)` (`event/entity/living/FinalizeSpawnEvent.java:55`) fires before `Mob.finalizeSpawn`
  runs vanilla's `populateDefaultEquipmentSlots` (`world/entity/Mob.java:992`). `Mob.finalizeSpawn` never fills equipment, and `Vindicator`
  and `Pillager` set only `MAINHAND`, so an offhand scroll survives. `Mob.setDropChance(EquipmentSlot, float)` (`Mob.java:1137`).
  NeoForge's `EventHooks.finalizeMobSpawn` (`EventHooks.java:334`) posts the event; `Mob.finalizeSpawn` is deprecated and does not, so the
  scroll-mob GameTests call the hook (a direct `finalizeSpawn` call fails the `-Werror` build).
  `Mob.dropCustomDeathLoot` (`Mob.java:920-944`) drops a slot's item only when `killedByPlayer || preserved`, with probability
  `dropChance` raised by Looting (`processEquipmentDropChance`), so a 0.5 offhand chance is "half of player kills".
- **Saved data.** `SavedDataType<T>(Identifier, Supplier<T>, Codec<T>)` (`world/level/saveddata/SavedDataType.java:14-19`) and
  `serverLevel.getDataStorage().computeIfAbsent(TYPE)` (`ServerLevel.java:285`, as `Raids.TYPE`, `Raids.java:43`). `setDirty()` marks it for save.
  `VillagerData.CODEC` (`world/entity/npc/villager/VillagerData.java:20`).
- **Entity types.** Vanilla types are `EntityTypes.X` (`world/entity/EntityTypes.java`), e.g. `EntityTypes.MANNEQUIN`.
  `EntityType.Builder.noSave()` (`EntityType.java:609`), `.noLootTable()` `:648`. A `LivingEntity` subclass needs `getMainArm()`
  (`LivingEntity.java:3536`, the only abstract method) and attributes from `EntityAttributeCreationEvent` with
  `LivingEntity.createLivingAttributes()` (`:346`). `Entity.shouldBeSaved()` (`Entity.java:4125`), `isPickable`, `isAttackable` (`:3097`),
  `LivingEntity.isInvulnerableTo(ServerLevel, DamageSource)` (`:4214`). `Entity` has only `getDimensions(Pose)` (`:3848`), which
  `LivingEntity` makes `final` (`LivingEntity.java:3913`); a subclass overrides `LivingEntity.getDefaultDimensions(Pose)` (protected,
  `LivingEntity.java:3917`), never `getDimensions`. `LivingEntity.serverAiStep()` (`:3336`) runs each tick for a server-side non-`Mob`
  living entity: `aiStep` calls it when `isEffectiveAi() && !isClientSide()` (`:3181`), and `isEffectiveAi()` is
  `isLocalInstanceAuthoritative()` (`Entity.java:3754`), true server-side when no passenger controls the entity; `xxa`/`zza`
  (`:257`, `:259`) drive `travel`.
- **Goals.** `GoalSelector.tick` (`world/entity/ai/goal/GoalSelector.java:66-90`) stops a goal that cannot continue or is preempted
  (`stop()`) before it starts the new one (`start()`), so a preempted `CasterSpellGoal.stop()` runs before the Raid goal's `start()`.
- **Damage and effects.** `DamageTypes.GENERIC_KILL` and `FELL_OUT_OF_WORLD` (`world/damagesource/DamageTypes.java:24,58`);
  `LivingIncomingDamageEvent` (`event/entity/living/`). `ServerLevel.sendParticles(T, x, y, z, count, xDist, yDist, zDist, speed)`
  (`ServerLevel.java:1355`). `ColorParticleOption.create(ParticleType<ColorParticleOption>, int rgb)` (`core/particles/ColorParticleOption.java:48`).
  `ParticleTypes.WHITE_SMOKE`, `POOF`, `ENTITY_EFFECT`. `SoundEvents.EVOKER_PREPARE_SUMMON` `:614`, `EVOKER_CAST_SPELL` `:608`, `VEX_DEATH` `:1675`.
  `ServerPlayer.doTick()` is public (`server/level/ServerPlayer.java:668`).
- **Client: the vex.** `VexModel.createBodyLayer()` is `LayerDefinition.create(mesh, 32, 32)`
  (`client/model/monster/vex/VexModel.java:71`; `createBodyLayer` is `:33`): the robe texture is 32 x 32. The arms (`right_arm`, `left_arm`) are private fields; reach
  them by `root().getChild("body").getChild("right_arm")`. `LivingEntityRenderer.model` is protected and not final
  (`client/renderer/entity/LivingEntityRenderer.java:45`), so `BoundVexRenderer` can swap in a `BoundVexModel` after `super(context)`.
  `VexRenderer` builds its model in `super(...)` (`VexRenderer.java:22`). `RenderTypes.entityCutout(Identifier)` `:604`,
  `entityTranslucent(Identifier)` `:652` (`client/renderer/rendertype/RenderTypes.java`); there is no `entityCutoutNoCull`; `entityCutoutZOffset(Identifier)` `:612` draws an overlay without z-fighting.
  `LivingEntityRenderer.getModelTint(S)` `:119` and `getRenderType(S, boolean, boolean, boolean)` `:125` are overridable.
  `RenderLayer.renderColoredCutoutModel` (`RenderLayer.java:39`) always uses `entityCutout`; for alpha use
  `submitNodeCollector.submitModel(model, state, poseStack, RenderTypes.entityTranslucent(texture), light, overlay, argb, null, outline)`.
- **Client: villager.** `VillagerProfessionLayer` (`client/renderer/entity/layers/VillagerProfessionLayer.java`) keeps `getIdentifier`,
  `getHatData` and the caches private/instance-bound and draws with `renderColoredCutoutModel`; the ghost needs its own copy that draws
  translucent. `VillagerRenderer` extends `AgeableMobRenderer<Villager, …>`, which needs a `Villager`, so the ghost renderer extends
  `LivingEntityRenderer<VillagerGhost, VillagerRenderState, VillagerModel>` and fills `state.villagerData` itself.
- **Client: the image stand-in.** `Mannequin` (`world/entity/decoration/Mannequin.java:28`): `EntityTypes.MANNEQUIN.create(level, …)`; its
  profile is a synced `ResolvableProfile` set through `entity.setComponent(DataComponents.PROFILE, profile)` (`Entity.java:4306` →
  `Mannequin.applyImplicitComponent` `:167`); `ResolvableProfile.createResolved(GameProfile)` `:57`, `createUnresolved(UUID)` `:65` (also `createUnresolved(String)` `:61`);
  `EntityDataSerializers.RESOLVABLE_PROFILE` `:146` and `STRING` `:58`. The description label is drawn through the render state's name
  tag and its below-name line: clear **both** `state.nameTag` and `state.scoreText` (`EntityRenderState.java:33-34`) on the extracted state;
  `EntityRenderer.extractNameTags` sets `scoreText = entity.belowNameDisplay()` within 10 blocks (`EntityRenderer.java:272`) and
  `submitNameDisplay` draws it (`:131-135`). `ClientMannequin.setSkin` runs only inside `ClientMannequin.tick()`, and a stand-in that is
  never added to the level is never ticked, so the stand-in's own skin stays `DEFAULT_SKIN` forever: after `extractEntity`, for an
  `AvatarRenderState` set `state.skin = Minecraft.getInstance().playerSkinRenderCache().getOrDefault(profile).playerSkin()`
  (`client/renderer/PlayerSkinRenderCache.getOrDefault` `:63`, `RenderInfo.playerSkin()` `:104`, `Minecraft.playerSkinRenderCache()` `:3013`; it
  returns the resolved skin or the default on each call, and the dispatcher picks the renderer from `state.skin.model()`). Do not tick the
  stand-in: `LivingEntity.tick` pushes nearby entities client-side. For the copied animation state, `hurtTime`, `hurtDuration`,
  `deathTime`, `yBodyRotO`, `yHeadRotO`, `walkAnimation`, `xOld/yOld/zOld`, `xo/yo/zo` and `tickCount` are public
  (`LivingEntity.java:239-249`, `Entity.java:225-255`); `EntityType.create(Level, EntitySpawnReason)` exists (`EntityType.java:343`),
  as do `EntityTypes.MANNEQUIN` and `EntityTypes.PLAYER`; `Entity.setComponent` is public (`Entity.java:4306`), so no access transformer
  is needed. `EntityRenderDispatcher.extractEntity(entity, partialTicks)` `:128` returns a state; `submit(state, camera, x, y, z, poseStack, collector)`
  `:143` translates by `x, y, z` plus the renderer's offset, so the image renderer, which is already translated to the image, passes 0, 0, 0.
- **Casting look.** `CastingState` reads `LivingEntity.DATA_EFFECT_PARTICLES` (the existing AT line); an effect shows in that list when its
  instance is `visible` and the effect has a particle (`MobEffect` constructor with a `ParticleOptions` function, as `CastingEffect`).
  `ClientLevel.entitiesForRendering()` (`ClientLevel.java:465`) returns `Iterable<Entity>`, so the `CastingParticles` loop over every
  living entity in render range filters with `instanceof LivingEntity`.
- **Test seams.** Batches run one after another; tests inside a batch run at the same time (`SpellcraftGameTests.register`).
- **Never unforce a chunk from a test's end listener.** `GameTestInfo.tick` (`:96-99`) returns before it counts a tick until every
  chunk of the test's structure is entity-ticking, so a test whose chunk never ticks never starts and never times out, and the
  server runs forever. When a batch's last test ends, the runner's own listener (added before the test function runs) unforces
  every forced chunk, places the next batch and forces that batch's chunks (`GameTestRunner.java:116-122`, `TestInstanceBlockEntity:350`),
  all before a `GameTestSupport.whenDone` listener runs. An unforce there can hit the next test's chunk. Force-load a chunk only in a
  test that runs alone in its own environment, and leave the unforce to the runner. (2026-11-12: a full run hung that way; the
  `runGameTestServer` task now has an 8-minute timeout in `build.gradle`.)
- **"Entity-ticking" has two sources; a setup wait must check both.** `ServerLevel.areEntitiesActuallyLoadedAndTicking(ChunkPos)`
  (`ServerLevel.java:1941`) asks only the entity manager. `isPositionEntityTicking(BlockPos)` (`:1937`) also asks the distance manager's
  simulation level (`DistanceManager.inEntityTickingRange`, `DistanceManager.java:135`), and that is what decides whether an entity ticks
  (`ServerLevel.java:457`) and what `VillagerGhosts.step` and `Fangs` check. The two are updated at different times: a new `FORCED` ticket
  reaches the simulation level only at the next `runDistanceManagerUpdates` (each chunk-source tick; `getChunk` runs one only when the
  chunk is absent, `ServerChunkCache.java:241`), and the entity manager's status changes when `ChunkHolder` promotes or demotes the chunk
  (promotion through a main-thread task, `ChunkHolder.java:264`). A sequence's events all run in the tick their wait passes
  (`GameTestSequence.tick`), and the body of a test runs in the same `GameTestInfo.tickInternal` that first ticks its sequences, so
  nothing updates either one between them. On 2026-12-19, on a loaded machine, a record chunk the test had just forced read
  `areEntitiesActuallyLoadedAndTicking` true and `isPositionEntityTicking` false on the same tick; the wait passed, `step` skipped the record
  and the ghost went to the other one (`villager_ghost_is_sent_for_a_ready_record_before_a_nearer_spent_one`, about one run in 160 under
  full CPU load). What made the entity manager run ahead was not pinned down. `GameTestSupport.ticksEntities` checks both; the padded wait
  and the villager-ghost waits use it.
- **Saved equipment.** `LivingEntity.addAdditionalSaveData` writes the equipment under the `equipment` key (`EntityEquipment.CODEC`,
  `LivingEntity.java:795`) and `readAdditionalSaveData` reads it (`:856`), so `MirrorImage` saves the copied main-hand and offhand items
  through its `super` call and writes no equipment of its own (it adds only `caster`, `life_ticks`, `copied_type` and `profile`).
- **Every-tick goals ignore `canContinueToUse` on in-between ticks.** `Mob.serverAiStep` switches goals only every other tick
  (`GoalSelector.tick(true)`); in between it calls `tickRunningGoals(false)`, which ticks every `requiresUpdateEveryTick()` goal
  without asking `canContinueToUse`. A goal starts on a switching tick, so its 20th tick falls on an in-between tick. A goal that
  must stop when state changes outside the selector (a team move starts) has to check it in `tick()` itself, or the 20th tick
  still acts (`CasterSpellGoal`: a Raid started on wind-up tick 19 still landed the spell, 6 of 6 times in a probe).
- **Baseline.** `./gradlew runGameTestServer`: `All 650 required tests passed` on 2026-11-10 (Part 6 ended at 650); `All 788 required tests passed` on 2026-11-12 at the plan's end, and `All 824 required tests passed` after the branch-review fixes (Part 7 ended at 824), `All 826 required tests passed` after the deep-review fixes (the last-wind-up-tick Raid tests). Every Part 7 gate is the Part 6 number plus the tests registered so far.

## 27. Client-side entity ids (Mirror image crash, 2026-11-12)

- **A client-created entity has id 0.** `Entity`'s constructor sets `id = level.getNextEntityId()`, and `Level.getNextEntityId()` returns `0` on the client (ids come from the server's spawn packet). `Entity.getId()` throws `IllegalStateException("Tried to access entity ID before ID assignment")` for 0. Vanilla reads it while extracting render state: `ItemModelResolver.updateForLiving` seeds the item model with `entity.getId() + displayContext.ordinal()`. So a stand-in made with `EntityType.create(level, ...)` and never added to the level must get `setId(<non-zero>)` before the dispatcher extracts it. `MirrorImageRenderer` uses the image's own id. `Entity.equals` and `hashCode` compare ids, so the stand-in equals its image: keep it out of every level, set and map key (the renderer's `standIns` map holds it only as a value). `MobPictures` (the Morph Library's and the info page's mob pictures) is the second place this rule applies: its mobs share one id, and the playtest logs of 2026-12-20 and 2026-12-21 show the library failing this way (`Morph Library: cannot draw ...`). Crash seen on entering a world with a Mirror image in view; nothing automated constructs or renders it (`runData` does not fire `RegisterRenderers`), so only a client launch shows this class of error.

## 28. Inventing Table, step 1a (Task 14)

All paths below are under `build/mc-src` (vanilla with NeoForge patches) or `build/nf-src` (NeoForge), read on 2026-12-14 and
re-read on 2026-12-15. Where the plan's snippets disagreed with these, the sources won.

- **GUI names.** Drawing is `GuiGraphicsExtractor` (`extractBackground(graphics, mouseX, mouseY, a)`, `extractLabels(graphics, mouseX,
  mouseY)`, `text(...)`, `fill(...)`); there is no `GuiGraphics`, `renderBg` or `drawString`. Click and key handlers take
  `MouseButtonEvent` and `KeyEvent` (`InventingScreen.mouseClicked(MouseButtonEvent, boolean)`, `keyPressed(KeyEvent)`). `AnvilScreen.keyPressed`
  (`client/gui/screens/inventory/AnvilScreen.java:71-79`) closes on `event.isEscape()`, and otherwise returns `true` when the text field handled the key or
  `canConsumeInput()` (so typing `E` in the field does not close the screen); only then does it fall to `super`. `InventingScreen`
  copies that shape.
- **The left mouse button is `1`.** `InputConstants.MOUSE_BUTTON_LEFT = 1` (`com/mojang/blaze3d/platform/InputConstants.java:148`). A test for `0`
  never matches a left click; use the constant, never a literal. Left and right drag types in `AbstractContainerScreen` agree with it
  (`:350-353`, `:417`).
  Middle is 2 and right is 3 (`:149-150`); 26.4.1 has the same values, at `:149-151`. A **container button** is another number: the
  `button` of `slotClicked` and of `AbstractContainerMenu.clicked` is 0 for left and 1 for right
  (`AbstractContainerScreen.getContainerClickButton`, 26.4.1 `:330-336`). The Morph Library and the info page compared with 0 and
  1 until 2026-12-30, so a left-click opened the page and nobody could morph; `InputNumbersTest` now refuses raw numbers.
- **Escape is key code 41.** `KeyEvent.isEscape()` is a default method of `InputWithModifiers` (`client/input/InputWithModifiers.java:29-31`) that
  tests `input() == 41`, not GLFW's 256. Always call the method.
- **`imageWidth` and `imageHeight` are `final`.** The 5-argument constructor `(menu, inventory, title, imageWidth, imageHeight)` sets them
  (`AbstractContainerScreen.java:38-39`, `:64-76`); a subclass cannot assign them later, and `inventoryLabelY` starts as `imageHeight - 94`.
- **`extractBackground` is `public`** with `(graphics, mouseX, mouseY, a)`; its `super` call draws the dimmed world behind the screen when
  `isInGameUi()` (`Screen.java:393-395`).
- **`Screen.resize` rebuilds the widgets through `init()`** (`Screen.java:358-366`, `:450-458`), so typed text must be kept by the screen
  (`InventingScreen` keeps `nameText` and `durabilityText` and restores them in `init`). No `resize` override is needed
  (`AnvilScreen.java:64-69` has one only because `ItemCombinerScreen` builds its widgets in `subInit`).
- **A show-only slot needs all three overrides.** Every take asks `Slot.mayPickup` first (`Slot.java:89`, `:129`), but a creative player's
  middle-click clone asks only `safeClone` (`AbstractContainerMenu.java:511-514`; `Slot.safeClone` `Slot.java:156` copies the item at its full stack
  size). `ShowOnlySlot` overrides `mayPickup`, `mayPlace` (`Slot.java:44`) and `safeClone` (returns `ItemStack.EMPTY`). The probe (2026-11-23,
  `2026-12-14-inventing-table-1a-probe.patch`, line 407) sends a `ContainerInput.CLONE` click on the shown slot; `InventingSlotGameTests` keeps the check (line 216).
- **The menu is synced every tick.** `ServerPlayer.tick` calls `containerMenu.broadcastChanges()` (`ServerPlayer.java:598`, `:606`); a mock
  player in a GameTest is never ticked, so tests call `menu.broadcastChanges()` by hand. NeoForge sends menu data values as whole ints,
  `AdvancedContainerSetDataPayload(byte containerId, short dataId, int value)` (`nf-src/.../network/payload/AdvancedContainerSetDataPayload.java:25`), so a
  value over 32767 is no problem and a fraction must be scaled by the menu.
- **The component's codec reads an unknown id as an error.** `DataComponentPatch.CODEC` is a dispatched map over the component types
  (`DataComponentPatch.java:22`) and `ItemStack`'s codec reads the count and the patch together (`ItemStack.java:119`), so a codec that fails on an
  unknown id would make vanilla refuse the component, at worst the stack, on load. The `Description` codec therefore reads a copy whole or
  not at all. Not verified beyond the codec's definition: no test loads a stack with an unknown id from disk.
- **`Consumable.onConsume` shrinks the stack** (`Consumable.java:77-92`, `stack.consume(1, user)` at `:91`). `InventionItem.finishUsingItem`
  calls it on `stack.copyWithCount(1)` (a throwaway twin) and then `hurtAndBreak(1, ...)` on the real stack, so a bite costs one use, not the invention.
- **Give or drop is `placeItemBackInInventory(stack, Prediction.SERVER_ONLY)`** (`Inventory.java:306-310`); there is no one-argument form.
  `Player.drop` takes `(ItemStack, boolean, Prediction)`.
- **A `LootPool` reads one `"condition"`** (`LootPool.java:33`), an object with a `"type"` key, not a `"conditions"` list. The Inventing Table's table
  uses `{"type": "minecraft:survives_explosion"}`, so a table blown up by TNT sometimes drops nothing, as a crafting table does.
- **`PlayerList.op(NameAndId)` gives no permissions on a GameTest server** (`PlayerList.java:564`; the three-argument form `op(nameAndId,
  Optional<LevelBasedPermissionSet>, Optional<Boolean>)` is at `:568`). A test that needs an operator takes
  `player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER)`.
- **Anvil, grindstone and crafting grid are three guards.** `Item.Properties.setNoCombineRepair()` (`Item.java:434`, used at `ModInventing.java:45`)
  stops two copies combining in the crafting grid; it does nothing at the anvil or the grindstone (each GameTest has a control showing vanilla still
  repairs an iron sword there). `AnvilUpdateEvent` (`nf-src/.../event/AnvilUpdateEvent.java:21`) cancelled for any copy in either slot stops repair,
  rename and a creative player's book; `GrindstoneEvent.OnPlaceItem` (`GrindstoneEvent.java:79`) cancelled stops a copy being stripped of enchantments
  for XP. Each alone leaves the other two open.
- **Who a command's source is.** `CommandSourceStack.source` (`CommandSourceStack.java:56`) is a `CommandSource`. The console's is the
  `MinecraftServer` itself (`MinecraftServer.java:190` implements `CommandSource`). A function run by the server has the server too, silent. A function
  run as a player has a suppressed-output source whose `source` is that player's own `ServerPlayer.commandSource()` (`ServerPlayer.java:354`,
  `:1901`). `Owners.isOwner` therefore refuses any silent source, accepts the server, and for a player's own source asks `isSingleplayerOwner`.
  A GameTest server has no host: `isSingleplayerOwner` is always false there, so `Owners.isOwner` has a three-argument overload that takes the host
  test.
- **Windows 11, JDK 25.0.4.1: `Files.move` over an open file fails.** `Files.move(tmp, target, ATOMIC_MOVE, REPLACE_EXISTING)` while another
  handle holds `target` open throws `AccessDeniedException`, whether the holder came from `Files.newInputStream` (what `Files.readString` uses) or
  the older `new FileInputStream(file)` (probe run 2026-12-14, repeated in Task 6). The file store's rename retry is the only defence and has its
  own Windows-only test (`waitsAndRetriesTheRenameWhileAnotherProgramHoldsTheBook`).
- **The item model.** `RegisterItemModelsEvent` (`nf-src/.../client/event/RegisterItemModelsEvent.java:24`) has `register(Identifier, MapCodec<? extends
  ItemModel.Unbaked>)` (`:32`) on the mod bus. `ItemModel.update(...)` (`ItemModel.java:22`) fills the render state;
  `ItemModelResolver.appendItemLayers` (`ItemModelResolver.java:51`) takes a `Level`, not a `ClientLevel` (the model's `ClientLevel` passes as is).
  `ItemModel.Unbaked extends ResolvableModel` (`ItemModel.java:59`), so it needs `resolveDependencies(ResolvableModel.Resolver)`, as
  `BundleSelectedItemSpecialRenderer` does. `appendModelIdentityElement` (as the bundle model calls it, `BundleSelectedItemSpecialRenderer.java:30`) does
  nothing in 26.3, but it is kept for the day it does. `InventionItemModel.update` reads the description for every drawn item every frame: a playtest
  item watches the frame rate.
- **JOML needs `-Xlint:all,-classfile`.** `InventionItemModel.bake` must name `org.joml.Matrix4fc` (`ItemModel.Unbaked.bake` signature,
  `ItemModel.java:62`), and JOML's class files are an old version, so javac's classfile lint warns and `-Werror` fails the build. The warning cannot be
  suppressed by annotation; `build.gradle:137` passes `-Xlint:all,-classfile`, and `CLAUDE.md` says why. This is the first use of JOML in the mod.
- **Smaller facts from the reviews.** Every item stack has an empty `ATTRIBUTE_MODIFIERS` component by default, so a test asserts the list is empty,
  never that the component is absent. Entity types are `EntityTypes.ZOMBIE` (class `EntityTypes`), not `EntityType.ZOMBIE`. Error Prone's `EnumOrdinal`
  (suppress with a comment saying the ordinal is a wire value), `AvoidCommonTypeNames` (`Description.Readable` clashes with `java.lang.Readable`) and
  `InvalidLink` (an unresolved `{@link}` fails the build) checks are on. Unit tests that use `Identifier`, codecs, `JsonOps` or Gson need no
  `Bootstrap.bootStrap()`. `build.gradle` excludes `slf4j-api` from the ArchUnit dependency because Minecraft's libraries pin 2.0.17 strictly and
  ArchUnit 1.5.1 asks for 2.0.19.
- **Sources over snippets.** Where this plan's snippets disagreed with the sources, these were used: the mouse button constant (`1`, not `0`); the
  `Level` parameter of `appendItemLayers`; `resolveDependencies` on the unbaked model; no `resize` override; `-Xlint:all,-classfile`; `EntityTypes`;
  the `Prediction` form of `placeItemBackInInventory`; the `"condition"` loot key; the three-argument `op`.
- **Baseline.** `./gradlew runGameTestServer`: `All 908 required tests passed` after the branch-review fixes and the creative-breaking fix (826 baseline + 82 registered: copy 23, guards 3,
  block 3, slot, wallet and inventors 11, menu and preview slot 16, take 13, packet 4, command 9). Task 14's final runs are recorded in its report.

## 29. Morph, Part 1: riding a mob as its shell (Morph Part 1, Task 1)

Verified against `build/mc-src` (vanilla with NeoForge patches) and `build/nf-src`; paths are under
`net/minecraft/` and `net/neoforged/neoforge/` respectively.

- **Who steers.** `Entity.getControllingPassenger()` (`world/entity/Entity.java:3649`) is null; `Mob` overrides it
  (`world/entity/Mob.java:227`) to return only a `Mob` first passenger that `canControlVehicle()` (a slime, magma cube or sulfur cube
  as the rider is refused, `data/tags/EntityTypeTagsProvider.java:138`; a slime shell with a player rider is not affected), and nobody when the vehicle has the no-AI flag.
  `AbstractHorse` (`animal/equine/AbstractHorse.java:961`), `Pig` (`animal/pig/Pig.java:97`), `Strider`
  (`monster/Strider.java:203`), `HappyGhast` (`animal/happyghast/HappyGhast.java:343`) and `AbstractNautilus`
  (`animal/nautilus/AbstractNautilus.java:166`) override it again, and each returns its own rider only when it is
  equipped (`AbstractHorse`: saddled; `Pig`: saddled and the rider holds a carrot on a stick; `Strider`: saddled and
  the rider holds a warped fungus on a stick; `HappyGhast` (`:344`): wearing body armor, not on its still
  timeout, and the first passenger is a `Player`; `AbstractNautilus`: saddled); otherwise each falls back to `super`, which is `Mob`'s answer. `Camel` extends
  `AbstractHorse` and adds no override. So **Mixin 1 targets `Mob` only**: the "not equipped" case of all five reaches
  `Mob` through `super`, and the "equipped" case already returns the rider. No other vanilla `Mob` class overrides it
  (`AbstractBoat` overrides it for a player rider, `vehicle/boat/AbstractBoat.java:798-799`, but a boat is not a `Mob`;
  `Ravager` only reads it). A modded class that overrides without calling `super` would not be covered.
- **Who simulates.** `Player.isClientAuthoritative()` is always true (`world/entity/player/Player.java:1320`), so a
  vehicle a player controls is client authoritative (`Entity.isClientAuthoritative`, `Entity.java:3737`) and on the
  server `isLocalInstanceAuthoritative()` (`:3728`) is false for it. Consequences on the server: `isEffectiveAi()`
  (`:3754`; `Mob.java:1338` adds `!isNoAi()`) is false, so `LivingEntity.aiStep` skips `serverAiStep`
  (`world/entity/LivingEntity.java:3181-3183`): goals and brains do not run; and `canSimulateMovement()` (`Entity.java:3746`)
  is false, so `travelRidden` (`LivingEntity.java:2736`) still calls `getRiddenInput` and `tickRidden` but then sets
  the velocity to zero instead of calling `getRiddenSpeed` and `travel`. **The server never moves a ridden mob.** The
  controlling client does (`client/player/LocalPlayer.java:266-284` sends `ServerboundMoveVehiclePacket` when the
  vehicle is locally authoritative) and the server applies it in `ServerGamePacketListenerImpl.handleMoveVehicle`
  (`server/network/ServerGamePacketListenerImpl.java:452`), which rejects a move that ends inside a new collision
  (`:508`, `isEntityCollidingWithAnythingNew` `:1323`). A GameTest has no client, so the steering tests use a mock
  player whose `isClientAuthoritative()` is false (`MockPlayers.serverSimulated`): the server then simulates the shell.
- **The rider's input.** `LivingEntity.xxa`, `yya`, `zza` are public (`LivingEntity.java:257-259`) and `isJumping()` is
  public (`:3285`), `setJumping` `:3425`. On the client `LocalPlayer.applyInput` (`LocalPlayer.java:717-722`) fills
  `xxa`, `zza` and `jumping` from the keys. On the server a real player's `xxa`/`zza` stay 0 (the server only has
  `ServerPlayer.getLastClientInput()`, `server/level/ServerPlayer.java:2408`). `LivingEntity.maxUpStep()` (`:4191`)
  is at least 1 while a player controls the mob, so a shell steps up full blocks with no code of ours.
- **Vanilla's ridden steering.** `travelRidden` calls, on `this`, `getRiddenInput(Player, Vec3)`, `tickRidden(Player,
  Vec3)` and `getRiddenSpeed(Player)` (`LivingEntity.java:2737-2740`; defaults `:2747-2756`). `AbstractHorse` turns
  itself to its rider in `tickRidden` (`AbstractHorse.java:722-726`: `setRot`, then `yRotO = yBodyRot = yHeadRot =
  getYRot()`) and uses `Attributes.MOVEMENT_SPEED` as its speed (`:768`). `Attributes.MOVEMENT_SPEED` defaults to 0.7
  (`world/entity/ai/attributes/Attributes.java:77-80`), so a kind that never sets it is very fast when steered.
- **Getting off.** `Player.rideTick` (`Player.java:449-455`): on the server, `wantsToStopRiding()` (`:308`, the sneak
  key) and `isPassenger()` call `stopRiding()` **instead of** `super.rideTick()`. So refusing the dismount in
  `EntityMountEvent` is not enough: while sneak is held the rider's `tick()` and `positionRider` are skipped. The Mixin
  on `wantsToStopRiding` stays. `Entity.startRiding` asks `EventHooks.canMountEntity(this, vehicle, true)` before the
  `force` test (`Entity.java:2523`), `removeVehicle` asks it with `false` (`:2568`); both run on both sides, so the
  mount rule acts on the server only. `EntityMountEvent` (`event/entity/EntityMountEvent.java:25`, cancellable):
  `isMounting()`, `isDismounting()`, `getEntityMounting()`, `getEntityBeingMounted()`, `getLevel()`. A canceled event
  also snaps the refused entity back to its current position and its old rotation (`EventHooks.canMountEntity`,
  `event/EventHooks.java:565-573`, `absSnapTo(x, y, z, yRotO, xRotO)`), so a sneaking rider may see its camera snap.
  A refused dismount still sends packets: `ServerPlayer.removeVehicle` (`ServerPlayer.java:2340-2351`) sends a
  `ClientboundRemoveMobEffectPacket` per shell effect and a `ClientboundSetPassengersPacket` after
  `super.removeVehicle()` returns, even when the event canceled it, and `Player.removeVehicle` (`Player.java:897`)
  zeroes `boardingCooldown`. Under water, for a kind in the `dismounts_underwater` tag, that is one passengers packet
  per tick (see "Water"). It is harmless: the client just receives the same passenger list again.
  **Measured (Task 5).** With the mount rule and no `RiderSneakMixin`, `shell_mount_*` ran 14 tests and exactly one
  failed: `sneaking_rider_stays_on_and_follows_its_shell`, on "the sneaking rider was carried along" (the rider stayed
  about 0.9 blocks behind its shell after 4 ticks). With the Mixin all 14 passed. So Mixin 3 is needed. The sleep and
  water-packet costs above are pinned by `a_rider_that_starts_sleeping_stays_in_its_shell` and
  `water_does_not_put_a_rider_off_a_pig_shell`; both are findings for Will, not rules. A 26.3 bed is
  `Blocks.BED.pick(DyeColor.RED)`; there is no `Blocks.RED_BED`.
- **Sleeping.** `LivingEntity.startSleeping` (`LivingEntity.java:3956`) calls `stopRiding()` when `isPassenger()` and
  ignores the result (`:3963-3972`), then moves the player to the bed, sets the sleeping pose and marks the bed
  occupied; `ServerPlayer.startSleepInBed` (`ServerPlayer.java:1275-1328`) has no passenger check. With the mount rule
  refusing the dismount, a rider who starts sleeping is asleep while still a passenger, and `rideTick` moves it back to
  the shell each tick (`Entity.java:2459-2461`). `EventHooks.canPlayerStartSleeping` (`event/EventHooks.java:579`) has
  no caller in `build/mc-src`, so no event can refuse the bed. **Part 1 adds no rule for this**: Task 5 pins the vanilla
  behavior with a test. Part 3 builds on it: the shell lies down in the rider's bed and the two get up together (§32,
  "Sleep").
- **Dismounts that must go through.** The rider's own removal or death (`Entity.setRemoved` calls `stopRiding()` when
  the removal reason destroys, `Entity.java:4106-4108`; `PlayerList.respawn` removes the old player first, which is why
  a dying rider must be let through); a removed vehicle's passengers (`Entity.setRemoved` calls `stopRiding` on every
  passenger, `Entity.java:4110`; `ServerLevel.tickPassenger` does the same for a passenger whose `getVehicle()` is not
  the vehicle, `ServerLevel.java:874-876`); spectator mode (`ServerPlayer.setGameMode`,
  `ServerPlayer.java:1881`, calls `stopRiding()` after the mode changed, so `isSpectator()` is already true); logout
  (`ServerGamePacketListenerImpl.removePlayerFromWorld` `:1557-1558` calls `player.disconnect()`, which sets
  `hasDisconnected()`, and then `PlayerList.remove`, `server/players/PlayerList.java:315-335`, which saves the player,
  calls `player.stopRiding()` and removes the vehicle with `UNLOADED_WITH_PLAYER`).
- **Water.** Vanilla's own under-water dismount is dead code (`LivingEntity.java:460`, `if (false)`); NeoForge's
  `CommonHooks.onLivingBreathe` (`common/CommonHooks.java:1422`, the `stopRiding()` call at `:1458-1460`) calls `stopRiding()` when the rider's eyes are in a
  fluid the vehicle `canBeRiddenUnderFluidType` refuses (`FluidType.canRideVehicleUnder`, `fluids/FluidType.java:358-361`).
  Water refuses exactly the vehicles in the `dismounts_underwater` entity-type tag (`Entity.dismountsUnderwater`,
  `Entity.java:2782`; members in `data/tags/EntityTypeTagsProvider.java:122-137`: camel, chicken, donkey, happy ghast,
  horse, llama, mule, pig, ravager, spider, strider, trader llama, zombie horse; a wolf or a cow is not one); no other
  fluid refuses anything. It goes through `EntityMountEvent`, so the mount rule covers it. A refused dismount still
  sends a passengers packet (see "Getting off"), so a rider on a kind in the tag, under water, costs one packet per
  tick. It is harmless, and the plan still builds no `canBeRiddenUnderFluidType` override: the refusal is the rule, and
  the override would be a second place to keep in step with it.
- **Travel.** `ServerPlayer.teleport(TeleportTransition)` (`ServerPlayer.java:1176`) posts
  `EntityTravelToDimensionEvent` (`CommonHooks.onTravelToDimension`, `CommonHooks.java:841`) first, **for every
  teleport, in the same dimension too**, then calls `removeVehicle()` unless the transition is `asPassenger`. `/tp`
  (`server/commands/TeleportCommand.java:234`, `EntityTeleportEvent.TeleportCommand`, then `Entity.teleportTo(ServerLevel,
  …)`, `Entity.java:3466`, which calls `teleport`), an ender pearl (`ThrownEnderpearl.java:107`,
  `EntityTeleportEvent.EnderPearl`, then `player.teleport`) and a cross-dimension move all reach it. Chorus fruit does
  not: `TeleportRandomlyConsumeEffect.apply` (`world/item/consume_effects/TeleportRandomlyConsumeEffect.java:61-67`)
  calls `stopRiding()` and then `randomTeleport`, which posts `EntityTeleportEvent.ItemConsumption`
  (`LivingEntity.java:3862`) only for a try that found a spot, and moves with `teleportTo(x, y, z)`. A riding player
  cannot use a portal (`Entity.canUsePortal(false)`, `Entity.java:3342`, is false for a passenger; the callers are
  `NetherPortalBlock.java:106`, `EndPortalBlock.java:55`, `EndGatewayBlock.java:82`); its vehicle does, and
  `Entity.teleport` (`:3177`) posts the same event for the vehicle. Every `EntityTeleportEvent` subclass is
  cancellable (`event/entity/EntityTeleportEvent.java:35`). **Portal limits (Part 1 records them and adds no rule; they
  are reported to Will, because Morph spec §6.16 expects a portal and the End exit to release the rider):** a portal
  releases the rider only if the shell passes `canUsePortal(false)` and `canTeleport`, and three cases never get there.
  (1) `EnderDragon.canUsePortal` and `WitherBoss.canUsePortal` are false (`EnderDragon.java:879`, `WitherBoss.java:558`),
  and the rider cannot use a portal as a passenger; `Creaking.canUsePortal` is false for a heart-bound one
  (`Creaking.java:351`). (2) `Entity.canTeleport` (`Entity.java:3346-3353`) is false for a vehicle whose passenger is a
  `ServerPlayer` that has not seen the credits, when going from the End to the Overworld. (3) `EndPortalBlock.entityInside`
  (`world/level/block/EndPortalBlock.java:54-60`) shows the credits only for an entity that is a `ServerPlayer` and
  passes `canUsePortal(false)`, and a riding player does not, so the credits never show; the shell is the entity inside
  the portal and `canTeleport` refuses it (2). In all three no teleport runs, so no travel event fires and the rider
  is not released: a morphed player who has not seen the credits stands in the End exit until they pick Yourself in the
  library (Part 3's change back needs no portal event; none of the three cases starts one).
  Task 6 built `ShellTravel.onTravel` (`EntityTravelToDimensionEvent`: the player, or the rider of the shell) and
  `ShellTravel.onTeleport` (`EntityTeleportEvent`, players only: `/tp`, pearls, chorus fruit; a shell's own teleport, such
  as an Enderman's, keeps its rider), both at lowest priority so a canceled event releases nobody. The limits above are
  findings for Will, not rules. A GameTest cannot drive a portal or the End; `shell_travel_*` posts the events by hand
  and runs the real `/tp` command and chorus fruit effect. `/tp` needs `%f`-formatted coordinates in the command text:
  a `double`'s `toString` gives `-6.9E6`, which the command parser rejects.
- **Chorus fruit.** The consume effects run inside `ItemStack.finishUsingItem`, which `LivingEntity.completeUsingItem`
  (`LivingEntity.java:3694-3711`) evaluates as an argument of `EventHooks.onItemUseFinish`: `LivingEntityUseItemEvent.Finish`
  comes after the teleport, too late. `LivingEntity.checkPositionAndTeleport` (`LivingEntity.java:3838-3862`) tests the
  landing spot (`level.noCollision(makeBoundingBox(...))`) against the player's current box, and posts
  `EntityTeleportEvent.ItemConsumption` only afterwards, so a release at that event leaves a rider whose spot was tested
  at 0.1 wide to grow to 0.6 by 1.8 there (inside blocks, in survival suffocation). The last event ahead of the test is
  `LivingEntityUseItemEvent.Tick`, posted from `LivingEntity.updateUsingItem` (`:3594-3601`) with the remaining ticks
  (1 on the tick that finishes the item); `ShellTravel.onItemUseTick` releases the rider then, only for a stack whose
  `Consumable` carries a `TeleportRandomlyConsumeEffect`, so a half-eaten fruit keeps the morph. The release comes one step before the effect runs, so if no landing spot is
  found or a listener cancels the teleport, the morph has ended with no teleport. Not covered: a
  consumable with no eating time (`consumeSeconds` 0) is consumed at once by `Consumable.startConsuming`
  (`Consumable.java:62-75`) and posts no use event, and every other item that teleports a player
  (`EntityTeleportEvent.ItemConsumption` from a modded item); for those `ShellTravel.onTeleport` releases after the spot was
  tested, as before. Pinned by `shell_travel_a_rider_is_full_size_when_chorus_fruit_tests_the_spot` (a one-block
  destination cannot be chosen: the destination is random, so the test reads the rider's size and vehicle when the
  `ItemConsumption` event is posted) and `shell_travel_a_half_eaten_chorus_fruit_keeps_the_rider_in`.
- **Login and logout as a rider.** `ServerPlayer.saveParentVehicle` (`ServerPlayer.java:454`) writes `RootVehicle`
  (`Attach` and `Entity`) when the root vehicle has exactly one player passenger; such a vehicle is not saved with its
  chunk (`Entity.shouldBeSaved`, `Entity.java:4125`). On login `PrepareSpawnTask` (`server/network/config/PrepareSpawnTask.java:181-189`)
  runs `player.load`, then `placeNewPlayer` (which fires `PlayerLoggedInEvent`), **then**
  `loadAndSpawnParentVehicle` (`ServerPlayer.java:464`): the vehicle joins the level (`addWithUUID`, so a vehicle whose
  UUID is already in the level is dropped) and only then does the player mount it (`startRiding(vehicle, true,
  false)`). So at `PlayerLoggedInEvent` and at the shell's `EntityJoinLevelEvent` a morphed player is not riding yet.
- **Building a mob from part of its save.** `Entity.load` (`Entity.java:2203`): a missing `Pos` is (0, 0, 0), so place
  the mob after loading; a missing `UUID` leaves the random UUID of construction (`:2226`); a missing `CustomName` is
  null; `Tags` are cleared. A missing `Health` is full health (`LivingEntity.java:840`). `EntityType.create(Level,
  EntitySpawnReason)` (`world/entity/EntityType.java:343`) returns null for a kind that may not spawn (a monster on
  Peaceful). `AgeableMob` saves `Age`, `ForcedAge`, `AgeLocked` (`world/entity/AgeableMob.java:164-166`);
  `setAgeLocked` is protected, so a locked baby is made through the save keys.
- **Appearance details** (the saved keys `MorphEntry.APPEARANCE_DETAILS` copies; each class's `addAdditionalSaveData`): `variant` (`VariantUtils.writeVariant`,
  `world/entity/variant/VariantUtils.java:27`: wolf, cat, pig, cow, chicken, frog, zombie nautilus
  (`animal/nautilus/ZombieNautilus.java:136`)), `sound_variant` (wolf, cat, pig,
  cow, chicken), `Variant` (horse, llama, axolotl, tropical fish, parrot), `Type` (fox, mooshroom), `RabbitType`,
  `MainGene`/`HiddenGene` (panda), `Color` (sheep, shulker), `CollarColor` (wolf, cat), `Size` (slime and magma cube,
  `monster/cubemob/AbstractCubeMob.java:102`, stored as size minus 1), `PuffState`, `VillagerData` (villager, zombie
  villager), `LeftHanded` (`Mob.java:398`), `powered` (creeper), `Sheared`, `HasLeftHorn`/`HasRightHorn` (goat),
  `IsScreamingGoat` (goat, `animal/goat/Goat.java:260`), `Pumpkin` (snow golem), `CustomName`, `CustomNameVisible`.
  `weather_state` (copper golem, `animal/golem/CopperGolem.java:170`, its visible oxidation, always written) and
  `IsScreamingGoat` (goat, `animal/goat/Goat.java:260`, always written) were added on 2026-12-19, so both are on the
  allow-list; the golem's `next_weather_age` is not copied. Part 2 writes the per-kind list. Keys that must never be copied and where they are written:
  `UUID`; `Owner` (`TamableAnimal.java:61`, `AbstractHorse.java:796`) and `owner` (`Vex.java:132`); `ignited` and `Fuse`
  (`Creeper.java:109-111`); `life_ticks` (`Vex.java:129`); `Invul` (`WitherBoss.java:121`); `ConversionTime` and
  `ConversionPlayer` (`ZombieVillager.java:103-104`); `Offers`, `Gossips`; `NoAI`, `PersistenceRequired`,
  `CanPickUpLoot` (`Mob.java:386-405`).
- **Owning a shell.** `TamableAnimal.setTame(boolean, boolean)` (`world/entity/TamableAnimal.java:119`) and
  `setOwner(LivingEntity)` (`:162`); `tame(Player)` (`:170`) also fires the advancement trigger, so it is not used.
  `AbstractHorse.setTamed(boolean)` (`AbstractHorse.java:186`) and `setOwner` (`:182`).
- **Keeping a shell.** `Mob.checkDespawn` (`Mob.java:711`) posts `MobDespawnEvent` first
  (`event/entity/living/MobDespawnEvent.java`; `setResult(Result.DENY)` keeps the mob) and otherwise discards a
  monster on Peaceful even when it is persistent. `Mob.setPersistenceRequired()` (`:1132`), `setCanPickUpLoot(boolean)`
  (`:1146`), `goalSelector`/`targetSelector` are public (`:135-136`), `GoalSelector.removeAllGoals(Predicate<Goal>)`
  (`world/entity/ai/goal/GoalSelector.java:32`). `LivingDropsEvent`, `LivingExperienceDropEvent` and
  `LivingConversionEvent.Pre` are cancellable. `PlayerInteractEvent.EntityInteract`
  (`event/entity/player/PlayerInteractEvent.java:61`) is the only entity-click event (there is no
  `EntityInteractSpecific`); it is posted from `Player.interactOn(Entity, InteractionHand, Vec3)` (`Player.java:850`)
  on both sides, and a canceled event returns its `getCancellationResult()` (default `PASS`) without calling
  `Entity.interact`.
- **Damage.** `LivingEntity.hurtServer` (`LivingEntity.java:1223`): `isInvulnerableTo` (`:1224`; fire immunity, the
  fall-immune tag, the invulnerable flag) and a subclass's own refusals (`WitherBoss.hurtServer`,
  `boss/wither/WitherBoss.java:455-488`) come first; then `LivingIncomingDamageEvent` (`:1237`,
  `event/entity/living/LivingIncomingDamageEvent.java`: `getSource()`, `getAmount()`, `setAmount(float)`, cancellable)
  with the amount before blocking, the helmet rule, armor, enchantments and absorption; then the cooldown test (`:1272`).
  With the amount set to 0 the mob loses no health (`actuallyHurt`, `:2035`, skips `setHealth` for 0) but still gets
  `hurtTime`, `broadcastDamageEvent`, `markHurt` and its hurt sound (`:1294-1329`). `Player.hurtServer`
  (`Player.java:699`) returns false for 0 damage. `LivingEntity.kill` (`:331`) is `hurtServer(genericKill(),
  Float.MAX_VALUE)`; `generic_kill` and `out_of_world` are the two types in the `bypasses_invulnerability` tag.
  The totem test is `checkTotemDeathProtection` (`:1465`), on the entity that is hurt.
  Post-attack effects on the rider's armor (Thorns) never fire, because the attacker's target is the shell
  (`EnchantmentHelper.doPostAttackEffects`). **Direct damage that reaches a rider** (Morph spec §6.15, decided
  2026-12-19): starvation is `player.hurtServer(level, damageSources().starve(), 1.0F)` (`world/food/FoodData.java:64`);
  `PoisonMobEffect.applyEffectTick` (`world/effect/PoisonMobEffect.java:13-22`) hurts with the damage type
  `neoforge:poison` (`NeoForgeMod.POISON_DAMAGE`, `neoforged/neoforge/common/NeoForgeMod.java:510`; vanilla's `magic` is
  only the fallback when the type is missing) and `WitherMobEffect.applyEffectTick`
  (`world/effect/WitherMobEffect.java:15`) with `damageSources().wither()`; none of the three has a causing or a direct
  entity. `Shells.onRiderHurt` lets such damage through when its type is in the tag `spellcraft:reaches_a_rider`
  (`starve`, `wither`, `neoforge:poison`) and `getEntity()` and `getDirectEntity()` are both null. The entity test keeps
  evoker fangs and a splash potion of harming (a `magic` or `indirect_magic` hit with entities, which also hits the shell
  and is passed on) from landing twice. `magic` itself is not in the tag, so a drunk potion of harming
  (`HealOrHarmMobEffect.java:21`, `magic()` with no entity) is still refused. The rider's own drowning
  (`CommonHooks.java:1454`) and suffocation (`in_wall`) are not in the tag and stay refused.
- **Size.** `Attributes.SCALE` is 0.0625 to 16 (`Attributes.java:90`). `LivingEntity.getScale()` (`:581`) passes it
  through `sanitizeScale` (`:586`): `EnderDragon` returns 1 (`boss/enderdragon/EnderDragon.java:909`), `Shulker` caps at
  3 (`monster/Shulker.java:569`), `HappyGhast` caps at 1 (`HappyGhast.java:162`). A changed scale reaches the box on the
  next tick by itself: `refreshDirtyAttributes` (`LivingEntity.java:1164`, from `tick`) calls `onAttributeUpdated`
  (`:1174`), which calls `refreshDimensions()` for `SCALE`. Part 3 does not wait: `Shells.setScale` calls
  `refreshDimensions()` itself, so the box is new when it returns (§32). `Entity.refreshDimensions` (`Entity.java:3519`) posts `EntityEvent.Size`
  (`event/entity/EntityEvent.java:126`: `getNewSize()`, `setNewSize(EntityDimensions)`; also posted from the entity's
  constructor) and calls `fudgePositionAfterSizeChange` (`:3539`) only on the server, after the first tick, without
  `noPhysics`, when the entity grew and the new box is at most 4 wide and 4 tall, and never for a player
  (`Entity.java:3528-3536`). **Two more exceptions:** `AbstractCubeMob` (slime, magma cube, sulfur cube) restores its
  position after `super.refreshDimensions()` (`monster/cubemob/AbstractCubeMob.java:158-164`), so the shift never
  happens for it; and a `Vex` runs its whole `tick` with `noPhysics = true` (`monster/Vex.java:73-79`), and
  `refreshDirtyAttributes` runs inside that tick, so the `!noPhysics` condition skips the shift for it. Part 3 gets round
  both: it calls `fudgePositionAfterSizeChange` again for a cube mob, and it sets the scale from outside the vex's tick, so
  the vex is shifted too (§32).
  The shell's scale is one saved modifier, `AttributeInstance.addOrReplacePermanentModifier(AttributeModifier)`
  (`world/entity/ai/attributes/AttributeInstance.java:95`), so it survives a save and a load; Part 1's
  `addOrUpdateTransientModifier` (`:83`) did not. `removeModifier(Identifier)` (`:121`); `AttributeModifier(Identifier,
  double, Operation)` with `ADD_MULTIPLIED_TOTAL`.
- **Where a rider sits.** `Entity.positionRider` (`Entity.java:2470`) puts the passenger at
  `getPassengerRidingPosition(passenger)` (`:2483`, public; kinds override the attachment point) minus the passenger's
  `getVehicleAttachmentPoint` (`:2479`, its `EntityAttachment.VEHICLE` point). A player's is (0, 0.6, 0) and its eye
  height 1.62 (`world/entity/Avatar.java:16-23`). `EntityDimensions.fixed(w, h).withEyeHeight(e).withAttachments(
  EntityAttachments.builder().attach(EntityAttachment.VEHICLE, x, y, z))` (`world/entity/EntityDimensions.java`). The
  client's camera uses the camera entity's `getEyeHeight()` (`client/Camera.java:84-92`), and the camera entity while
  riding is still the player.
- **Ender dragon.** `EnderDragon.aiStep` (`EnderDragon.java:156`) calls neither `super.aiStep()` nor `travel`. With the
  no-AI flag it skips everything from `:215` to `:356`: the phases, every move, and every `tickPart` call (`:289-336`),
  so the parts stay behind. The parts are `getSubEntities()` (`:781`) in the order head, neck, body, tail 1 to 3, wing
  1, wing 2 (`:101`); only `head` is a public field. Vanilla's offsets from the dragon's position, with `s` and `c` the
  sine and cosine of its yaw: body (0.5s, 0, -0.5c), wings (±4.5c, 2, ±4.5s), head (6.5s, y, -6.5c), neck (5.5s, y,
  -5.5c), tail n (-(1.5 + 2n)s, 1.5, (1.5 + 2n)c). **The head points away from the yaw's forward**, so a dragon facing
  where its rider looks has the rider's yaw plus 180. `EnderDragon.hurtServer` (`:501`) hurts the body part;
  `hurt(ServerLevel, EnderDragonPart, DamageSource, float)` (`:471-487`) returns false in the DYING phase, quarters
  (damage / 4 plus at most 1) a hit on any part but the head and the neck, returns false below 0.01 damage after that,
  and only reaches `reallyHurt` (`:487`, which calls `super.hurtServer`, `:505-506`, and so the damage event) when the
  source's entity is a player or the type is in `always_hurts_ender_dragons`. `EnderDragonPart` (`boss/enderdragon/EnderDragonPart.java:17`) is a NeoForge
  `PartEntity<EnderDragon>` with the public `parentMob`; `ServerLevel.getEntityOrPart(int)`
  (`server/level/ServerLevel.java:1557`, deprecated) is how a click packet finds it
  (`ServerGamePacketListenerImpl.java:1942`), so `EntityInteract`'s target can be a part.
- **Attachment sync.** `AttachmentType.Builder.sync(StreamCodec)` (`attachment/AttachmentType.java:274`) sends to every
  tracker and to the holder itself if it is a player; `sync(BiPredicate, StreamCodec)` (`:286`) filters updates only.
  `setData` sends at once (`attachment/AttachmentHolder.java:97-103`, `AttachmentSync.syncEntityUpdate`,
  `attachment/AttachmentSync.java:136`). A player who starts tracking the holder gets every synced attachment as the
  last packet of the pairing bundle (`server/level/ServerEntity.java:352`), the bundle that also carries the
  passengers. So at the moment of a morph a marker set before the shell joins the level reaches a client with the
  shell itself, before the `ClientboundSetPassengersPacket` that `ServerPlayer.startRiding` (`ServerPlayer.java:2324`)
  sends afterwards. For a client that starts tracking a shell that already has its rider (a login, a second player
  coming into range, a dimension change) the order is the other way round: `ServerEntity.sendPairingData` writes the
  passengers packets first (`ServerEntity.java:340-342` and `:344-346`) and the attachments last (`:352`), in one bundle. Client code
  must not read the marker from a passenger-packet handler.
  Nothing is sent to a connection without the channel (`:161-197`, `hasChannel`), which is every GameTest mock player:
  **a GameTest cannot observe attachment sync or a custom payload.** `PacketDistributor.sendToPlayer(ServerPlayer,
  CustomPacketPayload, …)` (`network/PacketDistributor.java:36`) writes to that one connection, which is what makes a
  library payload owner-only. Two limits hold a clientbound custom payload. 1 048 576 bytes is vanilla's cap for a payload it does not know and
  reads as a `DiscardedPayload` (`network/protocol/common/ClientboundCustomPayloadPacket.java:16-18`); a registered
  payload is decoded by its own codec (`network/protocol/common/custom/CustomPacketPayload.java:32-33`) and is only held
  by the packet frame, a 3-byte length, so 2 097 151 bytes (`network/Varint21FrameDecoder.java:12`).
- **Config sync.** SERVER-type configs are sent to a connecting client in the configuration phase
  (`network/ConfigurationInitialization.java:54`, `network/ConfigSync.java:55-65`) and again on reload, so a
  `ModConfigSpec` value read on a client connected to a dedicated server is the server's. No screen exists yet to read
  one; Part 5 adds the playtest item.
- **The inventory key.** `Minecraft.handleKeybinds` (`client/Minecraft.java:1987-1994` in 26.3; `:2019` in 26.4.1) sends
  `OPEN_INVENTORY` instead of opening the player's inventory only when the vehicle is a `HasCustomInventoryScreen`
  (`MultiPlayerGameMode.isServerControlledInventory`, `client/multiplayer/MultiPlayerGameMode.java:584` in 26.3, `:588`
  in 26.4.1); the server then opens the vehicle's screen (`ServerGamePacketListenerImpl.java:1844` in 26.3, `:1852` in
  26.4.1). So on a horse, donkey or llama shell the key opened the mob's screen until Part 4; on every other shell it
  already opened the player's inventory. Part 4 changed the answer of `isServerControlledInventory` instead of taking the
  key in a tick event (§35, "The inventory key").
- **Respawn.** `PlayerList.respawn` (`PlayerList.java:402`) gives the new player the old connection (`:413`) before
  `restoreFrom` (`:414`) fires `PlayerEvent.Clone`, so `addEffect` on the new player inside a Clone handler is safe;
  `sendActivePlayerEffects` (`:445`) sends every effect again after the respawn packet.
- **Commands and dev mode.** `Commands.literal(…).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))`
  (`server/commands/GiveCommand.java:38`); the entity-type argument is `ResourceArgument.resource(buildContext,
  Registries.ENTITY_TYPE)` with `SuggestionProviders.SUMMONABLE_ENTITIES`, read back with
  `ResourceArgument.getSummonableEntityType` (`server/commands/SummonCommand.java:39-44`). The suggestions are passed as
  `.suggests(SuggestionProviders.cast(SuggestionProviders.SUMMONABLE_ENTITIES))` (`SummonCommand.java:41`;
  `SUMMONABLE_ENTITIES` is a `SuggestionProvider<SharedSuggestionProvider>`, `commands/synchronization/SuggestionProviders.java:23`,
  and `cast` is at `:45`): passing it to `.suggests(...)` directly does not compile.
  `RegisterCommandsEvent.getDispatcher()`, `getBuildContext()` (`event/RegisterCommandsEvent.java:36-50`).
  `FMLEnvironment.isProduction()` (FML `loading/FMLEnvironment.java:27`; FML's sources are not in `build/nf-src`, so this and the next sentence are not re-read here; `AttachmentHolder.java:28` shows NeoForge itself using it as an in-dev test) is false in every dev run. It is a guess
  from the class path, not a setting: `FMLLoader.detectProduction` (FML `loading/FMLLoader.java:583-610`) looks for
  FML's own name in the bytes of `net/minecraft/SharedConstants.class` and answers "production" when the class is
  missing or unpatched. Nothing automated shows what it answers in an installed game.
- **Ticks.** `ServerLevel.tickNonPassenger` (`ServerLevel.java:857`) posts `EntityTickEvent.Pre` (cancellable) and
  `Post` around `tick()`; a passenger is ticked through `rideTick()` (`:874-889`), a player passenger included, and
  `Entity.rideTick` (`Entity.java:2452`) posts the same two events. `ClientLevel` posts them too
  (`client/multiplayer/ClientLevel.java:489-492`). `PlayerTickEvent` is posted by `Player.tick` (`Player.java:242`,
  `EventHooks.firePlayerTickPre`), reached only from `ServerPlayer.doTick()` (`ServerPlayer.java:668-671`), which only
  the connection calls; the level's `rideTick()` calls `ServerPlayer.tick()` (`:598`), a separate light method that
  does not call `Player.tick`. So it never fires for a GameTest mock player; `EntityTickEvent` does.
- **Mob targets.** A rider is kept out of `Mob.setTarget` and `StartAttacking` by the target rule, but four kinds write
  `MemoryModuleType.ATTACK_TARGET` themselves, so a target event handler does not see them: `Creaking`
  (`monster/creaking/Creaking.java:498`), `Warden` (`monster/warden/Warden.java:515`), `HoglinAi`
  (`monster/hoglin/HoglinAi.java:212`) and `Zoglin` (`monster/Zoglin.java:220`). Their sensors normally pick up the shell
  first (the rider is hidden and tiny), but that is unverified; the playtest asks ("does one of them ever attack you?"). Part 3 handles a yes without waiting
  for the answer: `ShellTargets.onHunterTick` (§32, "Mob targets").
  A mob that already hunts the rider when it morphs is a different case: a canceled change of target keeps the old
  target, so `Shells.enter` (which `Shells.spawn` calls) has `ShellTargets.dropAll` settle every mob within 100 blocks
  (the Ghast's follow range, `Ghast.java:119`) that has the rider as target, and `Shells.onRiderHurt` calls
  `ShellTargets.settle` for a mob whose hit it refuses. Settling points a mob the rider provoked at the shell and makes
  the others stop. Pinned by `shell_setup_spawn_drops_the_target_of_a_mob_hunting_the_rider` and
  `shell_damage_a_refused_hit_drops_the_attackers_target`.
- **Baseline.** `./gradlew runGameTestServer`: `All 908 required tests passed` on 2026-12-15 (`./gradlew runGameTestServer` at HEAD a3f6bb0, after `main` was merged into this branch; same number as §28). Every Part 1 gate is this number plus the tests registered so far.
- **Kinds that do not steer (Task 4).** A rider cannot move these shells by its keys; the shell turns but stands still,
  and the kinds can still be morphed into. *Changed by Morph Movement (section 37): squid and glow squid now steer,
  because `ShellMotion` moves them in water without calling `Squid.travel`; the original reason is kept here.* Squid and
  glow squid (`GlowSquid` extends `Squid`): `Squid.travel` is only `move(MoverType.SELF, getDeltaMovement())`
  (`animal/squid/Squid.java:210-212`), so the input is never read, and the velocity is set by `Squid.aiStep`, which a
  no-AI shell does not run. Shulker: `getDeltaMovement()` always answers `Vec3.ZERO` and `setDeltaMovement` is empty
  (`monster/Shulker.java:323-329`), so `moveRelative` accumulates nothing; it does not teleport either, because
  `teleportSomewhere` needs `!isNoAi()` (`:391`). The sweep measured exactly this
  set, as predicted (Task 10 took the ender dragon out of it).
- **Sweep (Task 4).** `shell_steering_sweep_every_kind` swept 95 kinds (every registered type with default attributes
  except the player), each built as a raw marked mob with the no-AI and no-gravity flags, ridden by a server-simulated
  mock player holding forward for 6 ticks (12 since Morph Movement, because a nautilus now walks slowly). Not mobs, so skipped: `minecraft:armor_stand`, `minecraft:mannequin`,
  `spellcraft:mirror_image`, `spellcraft:villager_ghost`. The other 91 are mobs; none died or was removed while steered,
  so nothing is skipped by id. *Measured at 6 ticks, before Morph Movement:* 87 moved; the four that did not were the ones above (the squid and glow squid steer now, so only the shulker stands still; the sweep now steers 12 ticks). Kinds whose movement-speed attribute is
  0.7 (the attribute's default, so such a shell is very fast; the Part 3 playtest asks whether it needs a cap): bat,
  cod, ghast, phantom, pufferfish, salmon, slime, sulfur_cube, tropical_fish, vex, wandering_trader and
  `spellcraft:bound_vex`, plus the four kinds that do not steer.
- **Kinds that build no shell (Task 7b).** `every_kind_builds_a_shell` ran `Shells.spawn` in one tick for every
  registered type with default attributes except the player (95 kinds), releasing the rider after each. Log line:
  `Kinds that build a shell: 91 of 95; not built: [minecraft:armor_stand, minecraft:mannequin, spellcraft:mirror_image,
  spellcraft:villager_ghost]`. The four are the kinds that are not mobs (`MorphEntry.create` answers null), the same four
  Task 4's sweep skipped, as predicted. Every `Mob` kind built a marked shell with the rider in it.
- **Ender dragon shell (Task 10).** This adds to the bullet "Ender dragon" above, which has the parts, their offsets
  and the rule for hits. `EnderDragon.aiStep` tests only `isNoAi()` before it runs the phases
  (`boss/enderdragon/EnderDragon.java:212`), never who controls the dragon, so `Shells.apply` gives a dragon shell the
  no-AI flag. With the flag nothing moves it, no part is placed and its flight history is not recorded (`:215`).
  `DragonFlight.onTick` (`EntityTickEvent.Post`, both sides) does all three. **Flight:** the handler moves the dragon
  on the side where `canSimulateMovement()` is true (`world/entity/Entity.java:3746`): the rider's client in play, which
  sends the move as for any vehicle (`client/player/LocalPlayer.java:266-284`). It turns the dragon before it records
  the history, so a new shell's first record (which fills the whole history, `DragonFlightHistory.java:21-25`) holds
  its final yaw, so by the source the tail should not swing after a morph (to be seen in the playtest). **Drawing
  (read from the source, not yet seen; the playtest item checks it):** the renderer takes the
  drawn yaw and tilt from `flightHistory` (`client/renderer/entity/EnderDragonRenderer.java:50-53`), seven ticks back,
  so the handler records it each tick (`DragonFlightHistory.record`, public). A new dragon is in the HOVERING phase
  (`phases/EnderDragonPhaseManager.java:17`), which counts as sitting (`phases/DragonHoverPhase.java:23`): the head is
  held one block low (`EnderDragon.java:364-367`), the neck should be drawn in the sitting pose and knockback is skipped
  (`:518-522`). With the no-AI flag the wings should not beat (`flapTime` is pinned to 0.5, `:212-213`). `checkCrystals`
  still runs (`:199`), so a dragon shell near an End crystal should show the healing beam. **Touch:** with the no-AI flag the
  dragon knocks nothing back, hurts nothing with its head (`:292-307`) and breaks no blocks (`checkWalls`,
  `:339-342`). **Hits:** by the rule in the bullet above, the rider of a dragon shell is hurt only by a player's hit
  or an explosion (`always_hurts_ender_dragons` is the explosion tag, `data/tags/DamageTypeTagsProvider.java:129`),
  never by a mob, a fall, fire or drowning. **`/kill`:** `EnderDragon.kill` (`:525-532`)
  removes the dragon with `RemovalReason.KILLED` and hurts nothing, so a plain removal would free the rider alive (every
  other shell passes `/kill` to its rider as a hit). `Entity.setRemoved` (`world/entity/Entity.java:4100-4113`) sets the
  removal reason, then calls `stopRiding()` on every passenger (`:4110`), and only then `levelCallback.onRemove`, which
  is what posts `EntityLeaveLevelEvent` (`server/level/ServerLevel.java:2108`): at that event the rider is already off, so
  that event cannot reach it. The passenger's `stopRiding` posts `EntityMountEvent` (dismount) first, while the shell's
  `getRemovalReason()` is already `KILLED`; `Shells.onMount` kills the rider there (`player.kill`, which is
  `hurtServer(genericKill())`, `LivingEntity.java:331`), so no Mixin is needed. The other `KILLED` removal of a dragon
  (`EnderDragon.java:582`, the end of its death animation) comes after a death that already passed to the rider, who is
  not alive then. **Blocks:** the dragon is `noPhysics` (`:103`), so the handler's `move` passes through blocks
  on the rider's client, but the server refuses a vehicle move that ends inside a block the vehicle was not in before
  (`server/network/ServerGamePacketListenerImpl.java:508`, `:1323-1335`; `CollisionGetter.getPreMoveCollisions`,
  `world/level/CollisionGetter.java:90-94`, asks for block shapes whatever `noPhysics` says) and sends the old position
  back. The test is on the dragon's own box, which is 16 wide and 8 tall (`world/entity/EntityTypes.java:410`), so a
  dragon shell is pulled back wherever that whole box would enter a block: up to 8 blocks from a wall, and near the
  ground. Part 1 adds no rule; it is a playtest item and a decision for Will (leave it, give the handler collision, or
  break blocks as vanilla's dragon does).
- **Floating vehicles (Task 10).** *The decision of 2026-12-19 below, that `Shells.apply` gives the ghast, phantom and allay
  the no-gravity flag with its three tests, is replaced by `ShellFloatingMixin` and section 37: the flag is gone from
  those three, and the dragon keeps its own.* The server kicks a player ("multiplayer.disconnect.flying") whose vehicle floated
  for more than 80 ticks (`ServerGamePacketListenerImpl.java:350-355`, `getMaximumFlyingTicks` `:369-377`). A vehicle
  floats when its last move did not go down, it rests on nothing, no block is around it, the server's `allowFlight()`
  is false, it is not `isFlyingVehicle()` and it does not have the no-gravity flag (`:525-530`). `allowFlight()` is
  true except on a dedicated server with `allow-flight=false` (`server/MinecraftServer.java:1382`,
  `server/dedicated/DedicatedServer.java:338-339`), and false is that property's default
  (`server/dedicated/DedicatedServerProperties.java:59`). Only `HappyGhast` is a flying
  vehicle (`animal/happyghast/HappyGhast.java:589`). So on such a server the rider of a hovering shell is kicked after
  four seconds. The dragon shell has the no-gravity flag and is exempt. The kinds whose `travel` is `travelFlying`
  hover as shells: ghast, phantom and allay (`monster/Ghast.java:96-97`, `monster/Phantom.java:141-142`,
  `animal/allay/Allay.java:151-152`); a vex sets the flag itself (`monster/Vex.java:78`). `travelFlying`
  (`world/entity/LivingEntity.java:2538-2556`) only moves relative to the input and applies drag; it never reads
  `isNoGravity()` (gravity lives in `getGravity`, `Entity.java:1561`, which `travelFlying` does not call), and none of
  the three classes mentions the flag, so the flag changes no steering. Decided 2026-12-19: `Shells.apply` gives all
  three the no-gravity flag (Morph spec §14, Special kinds), and `shell_setup_{ghast,phantom,allay}_shell_has_no_gravity`
  pin it at creation and after a save and load. A GameTest cannot show the kick itself (no client sends vehicle moves);
  the playtest checks it on a dedicated server.
- **Copper golem statue (decided 2026-12-19).** `CopperGolem.tick` (`animal/golem/CopperGolem.java:193-201`) calls
  `updateWeathering` on the server whether or not the brain runs (`:263-282`). The first call after a load with
  `next_weather_age` at -1 only schedules the next tarnish (`:265-266`); on later calls a fully oxidized golem asks the
  private `canTurnToStatue` (`:284-286`: its block is air and `nextFloat() <= 0.0058`, 0.58 percent a tick), and
  `turnToStatue` (`:288-`) sets a statue block, discards the mob (which drops its rider out) and plays a sound. No event
  covers it, so `ShellCopperGolemMixin` (`@ModifyReturnValue` on `canTurnToStatue`, `require = 1`) answers false for a
  shell (`Shells.blocksStatue`). Tarnishing (`:268-275`) is untouched: `shell_setup_a_copper_golem_shell_still_tarnishes`
  sets `next_weather_age` to 0 in the save and sees one stage in two ticks. `a_copper_golem_shell_never_turns_into_a_statue`
  calls the golem's own `tick()` 2500 times in a loop inside one test tick (2500 level ticks in the shared batch would
  hold every other test up, and a full run already takes about seven minutes): a golem with no rule survives that with
  chance 0.9942^2499, about 4.8e-7. Measured: with the Mixin's answer disabled the shell is gone ("the shell is still there"
  fails), and the control golem beside it does turn.
- **Freezing with the no-AI flag (Task 11).** A mob with the flag has no effective AI (`world/entity/Mob.java:1339`),
  so `LivingEntity.aiStep` skips `serverAiStep` (`world/entity/LivingEntity.java:3181`: goals, brains, attacks) and
  `travel` (`:3233-3237`: `travel` needs `isEffectiveAi()`). No `travel` means no movement and **no gravity**: a mob
  frozen in mid-air hangs there. GameTests pin this for a husk, a bat and a wither, that none of them turns to a
  look target while frozen (the turn is `LookControl.tick`, called from `Mob.serverAiStep`), and that each moves again
  when the flag is cleared. A resting bat is the exception: `Bat.tick` puts it at `floor(y) + 1 - height` whatever the
  flag says (`ambient/Bat.java:116-121`), which does not move a bat that rests where it hangs; Part 2's freeze must not
  read that as a thaw. A conversion copies the flag to the new mob (`world/entity/ConversionType.java:122`); a frozen pig
  struck by lightning becomes a frozen zombified piglin (`animal/pig/Pig.java:202-215`). A conversion copies no
  attachment, so Part 2's handler must copy the frozen marker: `LivingConversionEvent.Post` is posted once, with the
  old mob and the new one, from inside the conversion (`Pig.java:207`) and before the new mob joins the level
  (`Mob.java:1276-1279`). **Not frozen by the flag:**
  what a kind does in its own `tick`. A creeper's fuse counts in `Creeper.tick` (`monster/Creeper.java:126-148`), so
  a creeper that hisses when it is frozen keeps swelling and explodes. Part 2's freeze must handle that (reset the
  swell direction, or refuse to collect a hissing creeper); it is reported to Will.
- **Library size (Task 11).** The heaviest appearance of the kinds tried (villager, zombie villager, wolf, cat, panda,
  horse, sheep; a 50-letter name, shown) is the zombie villager's (`minecraft:zombie_villager`), 188 bytes written
  with `FriendlyByteBuf.writeNbt`; 80 of them in one list are 14 966 bytes. Both payload limits are in the bullet
  "Attachment sync" above; the check uses the smaller, 1 048 576 bytes (so 80 full appearances are about 1.4 percent of it).
  This is a lower bound: Part 1 has no payload and
  no codec, and Part 2's entry adds the kind's id, the name-tag and owner fields and the data version. A name set by a
  command can be a long styled component, so Part 2 should cap or check an entry's size.
- **Effects through a respawn (Task 11).** `ServerPlayer.restoreFrom` (`server/level/ServerPlayer.java:1720`) copies
  the old player's effects only when all data is kept (`:1731-1732`): the End's exit
  (`PlayerList.respawn(player, true, CHANGED_DIMENSION)`), never a death. Neither vanilla nor NeoForge keeps an effect
  through a death. **A `PlayerEvent.Clone` handler cannot give one back after the fact:** `PlayerList.respawn` removes
  the old player first (`server/players/PlayerList.java:405`, `removePlayerImmediately`), and for the removal reasons
  KILLED and DISCARDED `LivingEntity.remove` runs `triggerOnDeathMobEffects`, which clears `activeEffects`
  (`world/entity/LivingEntity.java:742-766`). So by the time `restoreFrom` posts `Clone` (`ServerPlayer.java:1767`)
  the dead player has no effects left to read. A GameTest shows both halves: the old player's effect is gone when `Clone`
  is posted, and an instance remembered before the death and added to the new player in `Clone` holds (same duration
  and amplifier).
  Part 2 must remember what Morphation to give back **before** the death (for example in a handler of the lethal
  hit or of `LivingDeathEvent`, which runs before the removal), keep it in the player's persistent data or an
  attachment (attachments copy on a death only with `copyOnDeath`), and re-add the effect in `Clone` or at respawn.

## 30. Morph, Part 2: the scroll, the library, collecting and the grid

Verified against `build/mc-src` and `build/nf-src` while building Part 2; paths are under `net/minecraft/` and
`net/neoforged/neoforge/`. §29 holds Part 1's facts; the freeze and library-size facts it already gives are not repeated.

- **Attachment serializer.** `AttachmentType.Builder.serialize(IAttachmentSerializer<T>)` (`attachment/AttachmentType.java:182`)
  takes a serializer that reads from a `ValueInput` and writes to a `ValueOutput`; `copyOnDeath()` (`:237`) copies the
  value to the new player through the copy handler, and `copyHandler(...)` (`:251`) replaces the default one (built from
  the serializer, `:76`). The library writes its own serializer and its own copy handler, so a copy keeps the unread
  entries unchanged. It reads the saved list as `Codec.PASSTHROUGH.listOf()` (`MorphLibrary.java:33`): a list of raw
  `Dynamic` values, so one bad element (or a non-compound one) cannot fail the whole list; each element is decoded alone
  and an element that fails is kept as it was saved.
- **Data fixing an entry.** `MorphEntry.load` (`MorphEntry.java:330`) runs
  `DataFixers.getDataFixer().update(References.ENTITY, new Dynamic<>(NbtOps.INSTANCE, tag), savedVersion, currentVersion)`
  on a tag that carries `id`, so an appearance saved in an older game version is upgraded when read. The version comes
  from `NbtUtils.getDataVersion` (`nbt/NbtUtils.java:380`) and is written with `NbtUtils.addCurrentDataVersion`
  (`:357`, the `ValueOutput` form `:371`).
- **The owner's name.** `OwnableEntity.getOwnerReference()` (`world/entity/OwnableEntity.java:9`) and `getOwner()`
  (`:13`, `EntityReference.getLivingEntity` on the entity's level; null when the owner is offline or in another
  level). The offline name comes from `server.services().nameToIdCache().get(UUID)`; the entry stores the name it found
  and never looks it up again.
- **Clientbound payloads.** A payload is registered in common code with `registrar.playToClient(type, codec)`
  (`MorphNetwork.java:30`) and its handler on the client with `RegisterClientPayloadHandlersEvent`
  (`client/network/event/RegisterClientPayloadHandlersEvent.java:21`). `NetworkRegistry.checkPacket`
  (`network/registration/NetworkRegistry.java:425-437` is the clientbound check: it takes the server-side listener and throws "may not be sent to the client"; `:447` is its serverbound twin) throws for a connection that lacks the channel, so
  the server asks `connection.hasChannel(TYPE)` first (`common/extensions/ICommonPacketListener.java:58-72`;
  `MorphNetwork.java:41`) and sends nothing to a client without it.
- **Clicking a mob.** `PlayerInteractEvent.EntityInteract` (`event/entity/player/PlayerInteractEvent.java:61`, cancellable)
  fires on both sides (`CommonHooks.java:849`; the logical side is `getSide()`). The client sends the
  `ServerboundInteractPacket` **before** it calls `player.interactOn` itself
  (`client/multiplayer/MultiPlayerGameMode.java:488-493`), so the client must cancel its own copy of the event to stop
  client prediction (a wolf you collect must not sit on your screen for a tick), and the server decides alone.
- **The grid's drawing.** `InventoryScreen.renderEntityInInventoryFollowsAngle`
  (`client/gui/screens/inventory/InventoryScreen.java:118-141`) draws a living entity in a box; underneath it is
  `GuiGraphicsExtractor.entity` (`client/gui/GuiGraphicsExtractor.java:976`), which lights the mob fully. A black
  silhouette needs a renderer of our own: a picture-in-picture renderer (`client/gui/render/pip/PictureInPictureRenderer.java`)
  draws into its own texture, whose `textureView` field is private; the access transformer
  (`META-INF/accesstransformer.cfg:8`) opens it. It is registered with `RegisterPictureInPictureRenderersEvent`
  (`client/event/RegisterPictureInPictureRenderersEvent.java:23`). The rainbow words are a layer added with
  `RegisterGuiLayersEvent.registerAbove` (`client/event/RegisterGuiLayersEvent.java:71`). Vanilla binds no key to M, so
  the key mapping can default to it.
- **The creeper during a freeze.** `Creeper.tick` (`world/entity/monster/Creeper.java:128-141`) runs the fuse from
  `swell` and `getSwellDir()`: a hissing creeper (swell direction 1) keeps counting up under the no-AI flag. Setting the
  swell direction to -1 runs it back down. A creeper lit with flint and steel (`ignited`, `:111`, `:120`) stays lit and
  still explodes. This is decision 2 of the Part 2 plan.
- **The 8 KiB name rule.** `MorphLibraryPayload.MAX_APPEARANCE_BYTES` (`MorphLibraryPayload.java:32`) is 8192. An entry
  whose appearance is larger is sent without its name tag, and one still larger is sent with an empty appearance; the
  server logs a warning, and the saved entry keeps everything. Decision 3 of the Part 2 plan; §29's
  "Library size" has the payload limits behind it.
- **The library payload's size (review of 2026-12-20).** A clientbound custom payload may hold 1 048 576 bytes, and
  `ByteBufCodecs.list(MAX_ENTRIES)` bounds only the count, so 4096 entries of up to 8 KiB each could be 32 MiB. The
  owner string is not bounded by the codec below 32 767 characters either. `MorphLibraryPayload.of` therefore cuts an owner
  name to 64 characters and keeps a running total of each entry's encoded size (`Entry.encodedSize`, measured by
  encoding to a scratch buffer, not `sizeInBytes()`, an in-memory estimate): past 512 KiB (`BUDGET_BYTES`) every later
  entry is sent with an empty appearance and owner. The most the payload can then hold is the budget plus about 30 bytes
  for each of the 4096 entries after it. `MorphLibraryGameTests.aLargeLibraryStaysUnderThePacketLimit` encodes an entry of
  every collectable kind at about 11 KiB and checks the buffer is under 1 MiB.
- **A mock player can have the channel (review of 2026-12-20).** `ChannelAttributes.getOrCreateAdHocChannels(connection)`
  (`network/registration/ChannelAttributes.java:71`) is a mutable set that `NetworkRegistry.hasChannel` consults last
  (`NetworkRegistry.java:495-510`), so adding the payload's id to it lets `MorphNetwork.sendLibrary` send to a GameTest
  mock player; the packet waits in the mock's outbound queue.
- **Baseline.** `./gradlew runGameTestServer` ends with "All N required tests passed", N = **1144** (2026-12-20,
  Part 2 built).

## 31. Evoking corrections: a Bound Vex as a tamed animal (2026-12-21)

Verified 2026-12-21 against `build/mc-src` and `build/nf-src`. Spec: `docs/superpowers/specs/evoking/2026-12-21-evoking-corrections-design.md`.

- **What `Vex` gave, and where it lives now.** `BoundVex` is `final class BoundVex extends TamableAnimal implements
  NeutralMob` (`BoundVex.java:88`), no longer a `Vex` (§21 describes `Vex`). It owns its own `isFlapping` (`:474`),
  `isAffectedByBlocks` (`:479`), the synced charging flag (`CHARGING`, `:96`), the bound origin and its `bound_pos` tag
  (`:100`), the three sounds (`:591-601`), `getLightLevelDependentMagicValue` (`:608`), the iron sword in `finalizeSpawn`
  (`:362`) and `createAttributes` (`:213`). The flight control is `BoundVexMoveControl` (its own file). The type is
  `MobCategory.CREATURE` with no `notInPeaceful()` (`ModEntities.java:33`). `requiresCustomPersistence` (`:350`) stays true.
- **Ownership has one source.** The summoner mark answers `getOwnerReference` (`BoundVex.java:509`) and `isTame` (`:516`).
  `TamableAnimal` reads them in: `getTeam` (`TamableAnimal.java:192`, a tamed animal with no team of its own takes its
  owner's), `considersEntityAsAlly` (`:209`), `die` (`:225`, the death message goes to the owner when it is a
  `ServerPlayer`), `canAttack` (`:179`, never its owner) and `addAdditionalSaveData` (`:58-62`, which saves an `Owner`
  tag from the getter). `LivingEntity.resolvePlayerResponsibleForDamage` (`LivingEntity.java:1443-1445`) gives a tamed
  animal's kill to its owner: that is the experience, the player-only drops and the scroll carriers' drops.
- **Vanilla has no friendly-fire rule for pets.** `Player.attack` (`Player.java:986`) tests only `cannotAttack`
  (`:1065`: `isAttackable` and `skipAttackInteraction`), so you can kill your own wolf. The only ally check is the sweep
  (`Player.java:1218`, `!this.isAlliedTo(nearby)`). The mod's own rule is `Allies.isAllyOf`, behind
  `BoundVex.isFriendlyPlayer` (`:1194`), asked from `hurtServer` (`:1170`), `addEffect` (`:1204`) and `knockback`
  (`:1219`), and from `BoundVexEvents.onExplosionKnockback` (`BoundVexEvents.java:300`).
- **A refused hit can still push.** `ServerExplosion` calls `hurtServer` only when `shouldDamageEntity` holds
  (`ServerExplosion.java:199`) and then pushes whatever the answer was (`:208`, after NeoForge's
  `getExplosionKnockback` event at `:207`), so the push is cancelled in the event. `Player.stabAttack` does the same:
  it calls `causeExtraKnockback` (`Player.java:1285-1286`) whether or not `hurtOrSimulate` hurt, and that ends in
  `LivingEntity.knockback(double, double, double, DamageSource, float, boolean)` (`LivingEntity.java:1714`), which the
  five-argument overload calls (`:1740`). `BoundVex` overrides the six-argument one.
- **Which source `addEffect` gets.** A splash potion passes `getEffectSource()` (`ThrownSplashPotion.java:50,68`), which
  is `Projectile.getEffectSource` (`Projectile.java:92`): the owner, or the potion itself when it has none. A lingering
  cloud passes itself (`AreaEffectCloud.java:235`), and its owner is `getOwner()`. Poison and wither name no attacker
  when they tick, so `hurtServer` cannot refuse them; only `addEffect` can. `BoundVex.addEffect` reads the source's
  `TraceableEntity.getOwner()` when it has one.
- **A plain rocket does no damage.** `FireworkRocketEntity.dealExplosionDamage` (`FireworkRocketEntity.java:227-236`)
  starts at damage 0 and sets `5 + 2 * stars` only when the rocket has at least one explosion (`:229-232`), so a rocket
  with no firework star hurts nobody. The blast reaches 5 blocks (`:256`).
- **The two evoker sounds** (measured from the game's files, spec §3): `EVOKER_PREPARE_SUMMON` runs 3.5 s, a loud steady
  rush that drains away (the "flush"); `EVOKER_CAST_SPELL` runs 1.6 to 2.0 s, a short burst (the "poof"). A V press now
  plays neither at the press and the poof as the vexes appear (`EvokingCaster.java:202`); Y keeps
  `EVOKER_PREPARE_ATTACK` (`:117`), and a Caster's Mirror and Ghostrail keep the prepare sound (`ScrollCasting.java:57`).
- **Baseline.** `./gradlew runGameTestServer` ends with "All N required tests passed", N = **1177** (2026-12-21, after
  the Evoking corrections, the spear fix and the branch review).

## 32. Morph, Part 3: morphing (2026-12-22)

Verified against `build/mc-src` and `build/nf-src` while building and reviewing Part 3; paths are under `net/minecraft/`
and `net/neoforged/neoforge/`. Spec: `docs/superpowers/specs/morph/2026-12-22-morph-part-3-design.md` ("P3 spec"). §29
and §30 hold what Parts 1 and 2 found; what they say about Part 3 is corrected there and not repeated here.

- **A size change works in the same call (P3 spec §14, 1).** `Entity.refreshDimensions` (`world/entity/Entity.java:3519-3537`)
  stores the new box, calls `reapplyPosition`, and runs `fudgePositionAfterSizeChange` (`:3539`) before it returns. So
  `Shells.setScale` (`Shells.java:814`, one saved modifier, then `refreshDimensions`) needs no tick in between, and the
  box a step tests is the box it set. The shift runs only on the server, after the first tick, without `noPhysics`, never
  for a player, when the box grew and is at most 4 wide and 4 tall. `AbstractCubeMob.refreshDimensions`
  (`monster/cubemob/AbstractCubeMob.java:158-164`) puts the mob back afterwards, so `MorphChange.resize`
  (`MorphChange.java:102-114`) calls `fudgePositionAfterSizeChange(before)` again for a cube mob when it grew and the new
  box is at most 4 wide and 4 tall (the method checks neither). The step runs on the server after the mob's first tick
  (`firstTick` is cleared at `Entity.java:588`), cube mobs never set `noPhysics`, and a shell is no player, so vanilla's other
  conditions hold.
- **A vex is shifted (D7).** `Vex.tick` holds `noPhysics = true` only around `super.tick()` (`monster/Vex.java:73-79`).
  The step runs from the shell's `EntityTickEvent.Post`, after that tick, so the condition does not stop the shift. §29's
  "Size" paragraph describes the skip for a vex that grows inside its own tick; the step is not inside it.
- **Saved modifiers (D2).** `LivingEntity.readAdditionalSaveData` (`LivingEntity.java:826-840`) applies the saved
  attributes (`:828-830`) and then sets `Health` (`:840`); `setHealth` clamps to the maximum of that moment
  (`:1210-1212`). `AttributeInstance.pack` (`ai/attributes/AttributeInstance.java:187-189`) writes the permanent
  modifiers only. A transient health modifier would therefore load a 280-health wither at 20.
  `addOrReplacePermanentModifier` (`:95`) with a fixed id is what `MorphBody` and `Shells.setScale` use; a shell that
  joins a level refreshes its size (`Shells.onJoin`), so a login in the middle of a change never shows full size. When
  the maximum falls, `onAttributeUpdated` (`LivingEntity.java:1174-1178`) clamps health, which is why `MorphBody.take`
  and `wear` compute the share first.
- **Telling the rider's client (P3 spec §6, step 3).** The rider's client owns its shell's movement:
  `ClientPacketListener` ignores the entity position and move packets of an entity whose
  `isLocalInstanceAuthoritative()` is true (`:653`, `:684-690`, `:729`; `Entity.java:3728`). Only
  `handleMoveVehicle` (`client/multiplayer/ClientPacketListener.java:2173-2186`) moves it: it snaps the vehicle to
  the packet when it is more than 1e-5 away and answers with `ServerboundMoveVehiclePacket`, which the server takes as
  the new position (`ServerGamePacketListenerImpl.java:452`). `ClientboundMoveVehiclePacket.fromEntity`
  (`network/protocol/game/ClientboundMoveVehiclePacket.java:14`) builds it; `Shells.tellRider` (`Shells.java:843`) sends
  it after a shift and when a shell lies down or gets up.
- **Placing a player.** `ServerPlayer.teleportTo(x, y, z)` (`server/level/ServerPlayer.java:1814`) goes through
  `ServerGamePacketListenerImpl.teleport` (`:1341-1350`): it sets the position and sends `ClientboundPlayerPositionPacket`.
  None of the three methods names a teleport event, so changing back posts no event that `ShellTravel` would see. A plain
  `setPos` would not reach the client. Items of a dying player drop at `getEyeY() - 0.3`
  (`LivingEntity.createItemStackToDrop`, `LivingEntity.java:3560-3566`), and a rider's eyes are its shell's, so
  `Morphing.onDeath` moves the player to the shell's feet first.
- **Death.** `CommonHooks.onLivingDeath` is posted at the start of `ServerPlayer.die` (`ServerPlayer.java:930`) and of
  `LivingEntity.die` (`LivingEntity.java:1533`), before the loot is dropped (`:1553`); a canceled event returns there.
  Health must stay 0 in `Morphing.end`: `MorphRules.carryHealth` lifts 0 to half a heart and the player would live.
- **Ticks of a rider.** `ServerLevel.tickNonPassenger` (`ServerLevel.java:857-871`) posts the shell's `EntityTickEvent`
  pair and only then ticks its passengers through `Entity.rideTick` (`Entity.java:2452-2459`), which posts the pair
  again for the rider. So a rider's own `Post` comes after its shell's, and every per-tick handler of Part 3 knows that
  its shell is one tick ahead (the shell loses a breath before the rider shows it). `Morphing` checks a rider on its
  shell's `Post` (`Morphing.onShellTick`) and a player in no shell on its own (`onPlayerTick`), because a review found
  that vanilla resets a rider's fall right after the rider's own tick, so a morph ended there would lose the fall the
  release carries over. (Not read from the sources: a mock player does not show the reset, so the test pins only which
  event runs the check.) `MorphChange.onShellTick` is at `LOW`, after that check on the same event. Discarding a shell
  inside its own `Post` is safe: the level then only reads `getPassengers()` (`ServerLevel.java:869-871`), and a
  released shell has none.
- **Breaking blocks (D6).** `MorphRoom.clear` lists the blocks with `BlockCollisions` (`world/level/BlockCollisions.java`)
  over the shell's box made 0.001 smaller on every side, so touching a wall is not being in it. `EventHooks.canEntityGrief`
  (`event/EventHooks.java:757-762`) posts `EntityMobGriefingEvent` for an entity and reads the `mobGriefing` rule when
  there is none; `EventHooks.onEntityDestroyBlock` (`:743-745`) posts `LivingDestroyBlockEvent` and answers whether it
  was left alone. `CommonHooks.canEntityDestroy` (`common/CommonHooks.java:1095-1099`) adds
  `BlockState.canEntityDestroy`, which for a dragon is "not `DRAGON_IMMUNE`" and for a wither
  `WitherBoss.canDestroy` (`common/extensions/IBlockExtension.java:671-680`), so it is not used: a dragon or wither shell
  breaks what a player could break. `Level.destroyBlock(pos, true, shell)` (`world/level/Level.java:299`) drops the
  block's resources and puts back the fluid, so water is never "a block in the way".
- **Smoke (P3 spec §7).** `AreaEffectCloud.tick` (`world/entity/AreaEffectCloud.java:157-182`) draws `ceil(pi * r * r)`
  particles a tick at random points of its disc, all at the cloud's own y (`:172`), and the smoke rises slowly. One
  `ServerLevel.sendParticles` burst at about 0.9 above the feet (`MorphSmoke.cloud`) fills the height of a player at the
  first moment. `setCustomParticle` (`:101`), `setDuration` (`:139`), `setRadiusPerTick` (`:278`) and `setWaitTime`
  (`:294`) are all the cloud needs; with no effects it harms nobody.
- **Mob targets (D8).** `Mob.setTarget` posts `LivingChangeTargetEvent` and a canceled event leaves the old target
  (`world/entity/Mob.java:257-263`; §26). `Creaking` (`:498`), `Warden` (`:515`), `HoglinAi` (`:212`) and `Zoglin`
  (`:220`) write `ATTACK_TARGET` themselves (§29), and the piglins write `ANGRY_AT`: `PiglinAi.setAngerTarget` stores it
  for 600 ticks (`monster/piglin/PiglinAi.java:686-689`) and `findNearestValidAttackTarget` reads it again every time
  (`:510-524`), so a piglin whose grudge names the hidden rider forgets the shell at once unless the grudge names the
  shell. `ShellTargets.settle` therefore gives `ANGRY_AT` the shell's id with `getTimeUntilExpiry`, and the same for a
  hoglin's attack target. `Warden.hurtServer` (`monster/warden/Warden.java:498-510`) adds
  `AngerLevel.ANGRY.getMinimumAnger() + 20` of anger at the attacker and sets the attack target if there is none;
  `clearAnger` (`:445`), `getEntityAngryAt` (`:469`) and `setAttackTarget` (`:513`) are public, so a provoked warden gets
  that same anger for the shell and forgets the rider. All of these run in `ShellTargets.onHunterTick` after the mob's own
  tick. The Creaking branch is proved by a GameTest that posts the tick event by hand and fails without the branch.
- **Effects (D3, D9).** `LivingEntity.addEffect` (`LivingEntity.java:1045`) and `forceAddEffect` (`:1085`) both ask
  `CommonHooks.canMobEffectBeApplied` (`common/CommonHooks.java:1571`), which posts `MobEffectEvent.Applicable`; that is
  why `ShellEffects` sets `sharing` around its own copy. `WitherBoss.addEffect` (`boss/wither/WitherBoss.java:511`) and
  `EnderDragon.addEffect` (`boss/enderdragon/EnderDragon.java:869`) return false outright, and neither class overrides
  `forceAddEffect`, which is why the copy uses it. `canBeAffected` (`LivingEntity.java:1075`) is deprecated for callers
  (override-only); `Morphing` and `ShellEffects` still call it on the shell, with the suppression and the reason beside
  it. `HealOrHarmMobEffect.applyInstantaneousEffect` (`world/effect/HealOrHarmMobEffect.java:27-41`) asks
  `isInvertedHealAndHarm()` (`:31`), `LivingEntity.java:1097`, and hurts with `magic()` when it has no source (`:37`) or
  `indirectMagic(source, owner)` (`:39`): a drunk potion has the drinker as both, so the damage that gets through is
  `indirect_magic` with the rider as causing and direct entity. `ThrownSplashPotion` (`:48-70`) and
  `AreaEffectCloud` (`:222`) skip an entity for which `isAffectedByPotions()` (`LivingEntity.java:3897`) is false, and no
  event reaches either method, hence `ShellPotionsMixin`. `LivingEntity.heal` (`:1197`) posts `LivingHealEvent`
  (`EventHooks.onLivingHeal`, `:640`); an allay heals itself 1 point every 10 ticks (`animal/allay/Allay.java:215-218`).
  Evoker fangs with no owner reach the rider twice, once passed on from the shell and once as its own bare `magic`
  hit; vanilla's damage cooldown (`LivingEntity.damageCooldownTime`, `:242`) drops the second, because a hit that is not
  stronger than the last is refused (`:1272-1273`), so the rider loses the damage once.
- **Breath (§6.18).** `LivingEntity.baseTick` hands air to `CommonHooks.onLivingBreathe` (`LivingEntity.java:459`;
  `common/CommonHooks.java:1422`), and `LivingBreatheEvent` can say "can breathe" and set the refill. `ShellLife` says yes
  and 0 for a rider, so vanilla changes its air by nothing, then sets the rider's air to the shell's share after the
  rider's own tick. A dolphin's air is not what dries it out: `Dolphin.TOTAL_MOISTNESS_LEVEL` is private
  (`animal/dolphin/Dolphin.java:79`, value 2400; `getMoistnessLevel` `:128` is public), so the code copies the number.
- **Sleep (P3 spec §14, 2).** `LivingEntity.startSleeping` (`LivingEntity.java:3956-3977`) works for any living entity:
  it needs an `AbstractBedBlock` with a sleep height, calls `stopRiding()` when the entity is a passenger (`:3964-3966`),
  marks the bed `OCCUPIED` and sets the pose. A shell is the vehicle, not a passenger, so it lies down and stays.
  `stopSleeping` (`:4009-4026`) clears `OCCUPIED` whatever else sleeps there (`:4014`) and stands the entity at
  `findStandUpPosition`, or on top of the bed when no floor lies beside it. `ShellLife.getUp` sets `OCCUPIED` again when
  another living entity still sleeps in either half. `ShellLife` compares `getSleepingPos()`, not `isSleeping()`, because
  a fox's `isSleeping` reads a flag of its own that a bed never sets (`animal/fox/Fox.java`).
  `ServerPlayer.startSleepInBed` (`ServerPlayer.java:1275-1328`) refuses a bed with a monster within 8 by 5 by 8
  (`:1296-1310`), asking `Monster.isPreventingPlayerRest` (`monster/Monster.java:132-134`; only `ZombifiedPiglin`
  overrides it, `monster/zombie/ZombifiedPiglin.java:239`, which `ShellRestMixin` does not reach), and tests the bed
  against the player's own position in the private `isReachableBedBlock` (`:1349-1353`, called from `:1346`): 3 blocks
  east or west, 3 north or south, 2 up or down. A rider's position is its shell's eyes; an enderman's are over 2 blocks up.
  `ShellLife.reachesBed` makes the same test from the shell's feet. `EventHooks.canPlayerStartSleeping` still has no
  caller (§29), so the "too big" refusal is a `PlayerInteractEvent.RightClickBlock` on a bed.
- **Mining (D12).** `Player.getDestroySpeed` (`world/entity/player/Player.java:604-631`) multiplies by
  `SUBMERGED_MINING_SPEED` (0.2 by default) when the eyes are in water (`:621`), then divides by 5 when
  `!onGround()` (`:626`), and only then posts `PlayerEvent.BreakSpeed` (`EventHooks.getBreakSpeed`, `:629`;
  `event/EventHooks.java:228`). A passenger is never on the ground: `Player.tick` calls `setOnGround(false)` for it
  (`:244`). `ShellLife.onBreakSpeed` multiplies by 5 and so gives back only that division: the water penalty stays. The
  one-argument `getDestroySpeed` (`:598-601`) is deprecated, so tests call `getDestroySpeed(state, null)`. A GameTest
  floods the rider, calls `rider.doTick()` (which works on a mock player) and finds the speed one fifth of a dry
  walker's. (An earlier worry that a rider is never found in water is settled: `baseTick` runs from `ServerPlayer.doTick`,
  `:668`, which the connection calls and a mock player lacks.)
- **Clicks (D11).** `MushroomCow` handles shears at `animal/cow/MushroomCow.java:126-130` and `shear` (`:188-191`) turns
  it into a cow with `convertTo`; a shell never turns into another kind, so shears on a mooshroom shell are refused.
  A bowl milks it and an empty bucket milks a cow, mooshroom or goat as in vanilla. `ShellClicks.allows` asks for
  `ItemAbilities.SHEARS_HARVEST`, `BRUSH_BRUSH` and `DyeItem` by ability and class, not by item, so modded tools count.
- **The hearts and the line (P3 spec §9).** `Entity.showVehicleHealth` (`Entity.java:2500-2502`) is true for any living
  entity. `Hud.getVehicleMaxHearts` (`client/gui/Hud.java:833-834`) asks it; `extractFoodLevel` draws the food bar only
  when the answer is 0 (`:916-922`) and `extractVehicleHealth` draws the hearts only when it is not (`:1112-1120`), so
  one answer removes the hearts and brings the food bar back. `ClientPacketListener.handleSetEntityPassengersPacket`
  (`:1143-1177`) calls `Hud.setOverlayMessage(Component, boolean)` (`:1168`) and `GameNarrator.saySystemNow(Component)`
  (`:1169`) once each, when the local player was not mounted before (`:1149`). `ShellMountMessageMixin` wraps both calls,
  `require = 1`. Whether a shell's marker really arrives after its passengers at a login is read from the P3 spec, not
  seen: the playtest asks. `MountMessage` holds the two calls for two client ticks, counted by the class (`HOLD_TICKS`).
- **Hiding (P3 spec §9).** `LevelExtractor.extractVisibleEntities` (`client/renderer/extract/LevelExtractor.java:268-296`)
  fills `LevelRenderState.entityRenderStates` (`client/renderer/state/level/LevelRenderState.java:16`) and leaves the
  camera's own entity out unless the camera is detached or the entity sleeps (`:282`). `ExtractLevelRenderStateEvent`
  is posted at the end of the extraction (`:243-246`), after the entities (`:190`), so `ShellHiding` finds the list full.
  `RegisterRenderStateModifiersEvent.registerEntityModifier` (`client/renderstate/RegisterRenderStateModifiersEvent.java:58`)
  takes a `TypeToken` of a renderer type and sets a `ContextKey` on the state of every entity of that renderer, which
  is how the players' and the dragon's renderers are both reached. The pictures of the library and the inventory call
  the renderer directly, not through that list, so they ignore the key.
- **The confirm box (P3 spec §9).** `Screen.extractBackground` blurs through `extractBlurredBackground`
  (`client/gui/screens/Screen.java:401`, `:408-411`) and `GuiRenderState.blurBeforeThisStratum`
  (`client/renderer/state/gui/GuiRenderState.java:45-47`) throws on a second blur in one frame; the library under the box
  has used it, so `ConfirmMorphScreen` overrides `extractBackground` and never calls `super`. `ModelExtents` measures
  the mob's own model: it submits the prepared render state to `EntityRenderDispatcher.submit`
  (`client/renderer/entity/EntityRenderDispatcher.java:143`) with a collector that draws nothing, and reads
  `ModelPart.getExtentsForGui` (`client/model/geom/ModelPart.java:132`) for each model part submitted. `ModelPart.visit`
  (`:146-166`) never looks at a part's visibility, so a hidden part still counts; that can only make the picture a little
  smaller, and was accepted. `MorphGrid.turnedFit` (`spell/rules/MorphGrid.java`) turns the radius and the lowest and
  highest point into a scale and a center, so a mob that turns stays inside its square. A unit test measures a wolf, a
  dolphin and a ghast from their layer definitions; the collector and the real renderers are checked only by the playtest.
- **The packet.** `registrar.playToServer(type, codec, handler)` (`network/registration/PayloadRegistrar.java:60`) runs
  the handler on the main thread unless the registrar says otherwise (`:29`, `:224`), so `MorphNetwork.handle` calls
  `Morphing.request` directly. `MorphRequest`'s codec is a `StreamCodec<ByteBuf, MorphRequest>`
  (`Identifier.STREAM_CODEC` is `ByteBuf`-based), so a unit test needs no registry. `MorphNetwork`'s version was "2" in Part 3; it is "3" since Part 5.
- **What `runData` proves now.** `ShellMountMessageCheck` (a `GatherDataEvent.Client` handler) loads
  `ClientPacketListener` with `Class.forName(..., false, ...)`, which makes Mixin transform it, and `require = 1` makes a
  target that moved throw. Changing the descriptor to `setOverlayMessageX` made `runData` fail with "(0/1) succeeded";
  restored, it passes. So the client Mixin's injection is checked without joining a world, which §30 and the P3 spec
  said it was not. What the held line then does on screen is still the playtest's. `runData` still fires no
  `RegisterRenderers`.
- **Blocks the rider may not break (P3 spec §6).** `ServerLevel.mayInteract(Entity, BlockPos)`
  (`server/level/ServerLevel.java:906-908`) is vanilla's test for a player: spawn protection (`MinecraftServer.isUnderSpawnProtection`)
  and the world border. `Player.blockActionRestricted(Level, BlockPos, GameType)` (`world/entity/player/Player.java:197`) refuses
  adventure and spectator mode. `MorphRoom.mayBreak` asks both of the rider before `EventHooks.onEntityDestroyBlock`.
  `MinecraftServer.isUnderSpawnProtection` (`server/MinecraftServer.java:1449`) answers false, and only `DedicatedServer`
  overrides it, so a GameTest cannot see spawn protection; the playtest uses a dedicated server.
- **The End exit (P3 spec §7).** `Entity.canTeleport` (`world/entity/Entity.java:3346-3353`) answers false for a vehicle with a
  player passenger who has not seen the credits, when it goes from the End to the Overworld, and `teleportToPortalDestination`
  (`:2740-2744`) then never calls `teleport`, so no travel event comes. `EndPortalBlock.entityInside`
  (`world/level/block/EndPortalBlock.java:54-60`) shows the credits to a player inside the portal block in the End who has not
  seen them, and sets "inside portal" for any other entity that `canUsePortal(false)`. `ShellTravel.leaveAtTheEndExit` changes the
  rider back when the box of a standing player at the shell's feet meets an End portal block shape, so the player is inside the
  portal themself. Not seen in a running game: the GameTests call it outside the End.
- **Grudges, back and forth (P3 spec §8).** `NeutralMob.updatePersistentAnger` (`world/entity/NeutralMob.java:58-82`) replaces a mob's
  persistent anger target when its target changes, so a wolf, bee, golem, enderman or zombified piglin hit by the rider and
  redirected to the shell is then angry at the shell's id and forgets the player once the shell is discarded; `ShellTargets.returnAll`
  hands it back first. A neutral mob with an anger target and no target is handed over too (`ShellTargets.angryAt`).
  `DefendVillageTargetGoal` (`world/entity/ai/goal/target/DefendVillageTargetGoal.java`) picks a player with reputation of -100
  or less with a nearby villager and sets it as the golem's target; `onTarget` cancels that, because `isProvoked` has no village
  clause. That is the golem limit.
- **Dispensers (a limit).** `EquipmentDispenseItemBehavior.dispenseEquipment` (`core/dispenser/EquipmentDispenseItemBehavior.java:20-37`)
  puts armor, a saddle or a carpet on the first `LivingEntity` of the cell for which `canEquipWithDispenser` is true
  (`LivingEntity.java:4075`, a final method). `ShellClicks` handles players only, so a shell takes the item. Read in source, not seen.
- **A rider and a passenger's own mount.** A player on a horse, boat or similar gets `stopRiding()` before the shell is built,
  which puts them at vanilla's dismount spot; `EntityMountEvent` can cancel it, and `Morphing.morph` then refuses.
- **Saved states.** `MorphState`'s `change` is `optionalFieldOf`: a `change` that cannot be read does not fail the codec, the
  state loads with no change (seen in a failing GameTest run). `Morphing.check` then finds a shell that still has the slide's
  scale and changes the player back. `MorphEntryCodec` logs a dropped `from` at warn.
- **Order of the shell's `EntityTickEvent.Post` handlers.** All at normal priority: `Morphing.onShellTick`, `ShellTravel.onShellTick`,
  `ShellEffects.onShellTickEnd`, `DragonFlight.onTick`, `ShellTargets.onHunterTick`; `MorphChange.onShellTick` at `LOW`. Only the first
  two can end a morph, and each starts with `Shells.riderOf(shell)`, which is empty once either has changed the rider back, so
  their order does not matter. The others read nothing the rest write.
- **Baseline.** `./gradlew runGameTestServer` ends with "All N required tests passed", N = **1353** (2026-12-23, on
  26.4.1; 1349 on 26.3 with Part 3 built, 3 to 6 minutes by Gradle's clock, depending on the load; it was 1177 in 6 minutes 4 seconds before Part 3).

## 33. The port to Minecraft 26.4.1 / NeoForge 26.4.1.5-beta (2026-12-23)

Found by comparing the two versions' sources class by class (519 classes the mod names; 285 of them changed), then by the
compiler, `runData` and the GameTests. Replaces the facts of §1-§32 it contradicts.

- **Client registries.** Entity renderers, particle providers, menu screens and item model types are entries of client
  registries (`client/core/registries/ClientRegistries.java`). `EntityRenderersEvent.RegisterRenderers`,
  `RegisterParticleProvidersEvent`, `RegisterMenuScreensEvent` and `RegisterItemModelsEvent` are gone. Register with
  `DependentDeferredRegister` (`client/registries/`), which files the entry under the id of its entity, particle or menu
  type, or with `DeferredRegister.create(ClientRegistries.ITEM_MODEL_TYPE, …)`; `SpellcraftClient` adds them to the bus.
  **A registry refuses a value it already has**, and a lambda that captures nothing is one shared object, so the three
  empty particle providers are instances of a class (`CastingParticles.DrawsNothing`); as one lambda they stopped the
  game at startup.
- **HUD.** "Gui layer" is now "HUD layer": `RegisterHudLayersEvent`, `VanillaHudLayers`, and `HudLayer.render` takes only
  the graphics.
- **Drawing.** `extractRenderState`, `extractBackground` and `extractLabels` take only the `GuiGraphicsExtractor`; the
  mouse is `graphics.mouseX()`/`mouseY()` (-1 on a screen under another layer) and the old `a` argument is
  `graphics.partialTicks()`. GUI blits take a `GuiPipeline` (`GuiPipeline.TEXTURED`), not a `RenderPipeline`.
  `AbstractWidget.visible` is protected: use `setVisible`.
- **Slots.** `Slot` takes a `Slot.Section` (keyboard and narrator groups). `AbstractContainerScreen.hoveredSlot` is gone:
  `getHoveredSlot()` returns a `SlotWidget`. A slot can now be focused and clicked from the keyboard, which ends in
  `slotClicked`; `InventingScreen` overrides it for the result slot.
- **Enchanting table (replaces §15's tooltip lines).** The options are `EnchantmentOptionButton` widgets.
  `EnchantmentScreen.tickTooltipAndActiveState` gives each its name (`getClue(int)`) and tooltip
  (`getTooltip(int, Component)`) at `init` and every tick, so `EnchantmentScreenMixin` changes those two return values.
- **Commands.** The tree is copied for parsing and for suggestions (`commands/ParseBox.java`, `SuggestionBox.java`), and
  the copy **throws, so no world loads,** on: a plain Brigadier argument (use `StringArgument.string()`), a plain
  suggestion lambda (use `SuggestionProviders.serverOnly`), or a plain `requires` lambda (use `Commands.hasPermission`, or
  NeoForge's `NeoPermissionProviderCheck` for a test of our own, which sees the permissions and the player, not the
  command source). `Commands.getDispatcher` is gone; tests use `parseBox().parse(…).unpack()`. The levels are in
  `CommandPermissionLevels`.
- **Config.** `ModConfig.Type.SERVER` is `SYNCED`: the file is `config/spellcraft-synced.toml`, and a world's override is
  in `<world>/syncedconfig/`, not `serverconfig/`. NeoForge does not carry an old `spellcraft-server.toml` over.
- **Fluids.** Water is no longer a `FluidType` question: `isInWater`, `isUnderWater`, `isInSwimmableLiquid`. `FluidTags.WATER`
  is deprecated; `VexRescues` asks for `SWIMMABLE`, which holds water only. `Entity.dismountsUnderwater` is deprecated for
  `dismountsUnderFluid`.
- **Block sounds.** `SoundType` is gone; `sound(…)` takes a key of `BlockSoundSets`.
- **Events.** The login, logout, respawn, clone, tracking and dimension events return a `ServerPlayer` from `getEntity()`.
- **Freezing.** `MobEffects.FREEZING` (a Frostbite's hit, a potion) fills the frozen ticks, which slow the entity and deal
  `freeze` damage with no attacker every 40 ticks (`LivingEntity.java:3290-3305`). It is in
  `spellcraft:shared_with_shell`, so the shell freezes, slows and passes one hit on; the rider's own `freeze` hit stays
  refused. `Shells.onShellHurt` asks the rider's `canFreeze`, so leather armor works.
- **Self-healing.** Mobs and food heal with `LivingEntity.healNaturally` (`:1213`), which posts no `LivingHealEvent`;
  `heal` still does. An allay's own heal therefore never reaches `ShellEffects.onHeal` (§32 says it did).
- **Zombies in powder snow** turn into a Frostbite (`ConversionTracker`), which posts `LivingConversionEvent.Pre`, so a shell
  stays what it is. Their save keys `FreezingTime` and `FrostbiteConversionTime`, and a skeleton's
  `StrayConversionTime`, are on Morph's deny-list.
- **Sleep.** `ServerPlayer.startSleepInBed` now posts `CanPlayerSleepEvent` with vanilla's finished answer (26.3 had the class
  and never posted it from there). It says "not safe", not which monster, so `ShellRestMixin` stays.
- **Packs.** Resource format 104, data format 129 (97.1 and 121 in 26.3). The mod ships no `pack.mcmeta`.
- **`runData`.** It now fills the client registries, so a missing or doubled renderer, provider, screen or item model
  fails it. `ClientMixinCheck` (was `ShellMountMessageCheck`) covers all three client Mixins.

## 34. The crosshair from inside a mob (2026-12-24)

Verified on 26.4.1.

- **Two searches.** `LocalPlayer.raycastHitResult` (`client/player/LocalPlayer.java:1318`) first asks
  `AttackRange.getClosesetHit` when the held item has an `ATTACK_RANGE` (only spears do), then the private static `pick`. Both
  read `EntitySelector.CAN_BE_PICKED`.
- **Inside a box.** `ProjectileUtil.getEntityHitResult(Entity, …, double)` (`ProjectileUtil.java:97`) returns an entity
  whose box holds the eyes at distance 0, before any block. It skips an entity of the viewer's own vehicle only when the eyes
  are outside its box. `Entity.canBePickedFromInside` is true but for a sulfur cube with an item.
- **Dragon parts** are entities with no vehicle, so the crosshair search's "same vehicle" test (`getRootVehicle`) misses them.
  `PiercingWeapon.canHitEntity` and `Projectile.canHitEntity` ask `Entity.isPartOfSameEntityGraph` instead (new in 26.4),
  and `EnderDragonPart.getGraphRoot` gives its dragon's: a rider's spear spares its own dragon, and
  so do its shots until they have left the boxes of the rider and the shell (`Projectile.leftOwner`).
- **`BoatItem.use`** returns `PASS` while the eyes are inside any pickable entity (`BoatItem.java:38-47`).
- **A spear posts no `AttackEntityEvent`:** `PiercingWeapon.attack` calls `Player.stabAttack`. `Player.attack` posts it.
- **`EnderDragon.hurt`** returns true for a player's hit even when the damage event was canceled.
- **No sweep from a mount:** `Player.tick` takes a passenger off the ground (`Player.java:261`), and a sweep needs the ground.

## 35. Morph, Part 4: gear (2026-12-24)

Verified against `build/mc-src` and `build/nf-src` (26.4.1) while building and reviewing Part 4. **The line numbers
here are 26.4.1's**, unlike those of §1-§32. Paths are under `net/minecraft/` and `net/neoforged/neoforge/`. Spec:
`docs/superpowers/specs/morph/2026-12-23-morph-part-4-design.md` ("P4 spec"). What §29 says about the inventory key is
corrected here.

- **Wear: the early return in `doHurtEquipment` (P4 spec §4, Wear).** `LivingEntity.doHurtEquipment`
  (`world/entity/LivingEntity.java:2026-2041`) computes the durability damage (`:2028`), calls `CommonHooks.onArmorHurt`
  (`:2030`), and then NeoForge's `if (true) return;` (`:2032-2034`) turns vanilla's own loop into dead code. A Mixin
  after the call (`ExtraWearMixin`, `shift = AFTER`) therefore runs on every pass, and nothing placed after the hook
  does. `onArmorHurt` (`common/CommonHooks.java:368-381`) builds an entry only for a slot that holds a stack, gives it
  damage 0 unless the item is `Equippable` with `damageOnHurt`, damageable and hurtable by the source, posts
  `ArmorHurtEvent`, and returns before any `hurtAndBreak` when the event is canceled (`:378-379`). The event so tells no
  amount when no ordinary armor is worn, and a mod that cancels it does not stop our Mixin: the extra stacks wear anyway.
  The passes: `Player.hurtArmor` wears feet, legs, chest and head (`entity/player/Player.java:780`), `hurtHelmet` the head
  alone (`:785`); a wolf and a horse wear the body (`animal/wolf/Wolf.java:448`, `animal/equine/Horse.java:234`).
  `getDamageAfterArmorAbsorb` (`LivingEntity.java:2045`) calls `hurtArmor` unless the source `BYPASSES_ARMOR`, so a hit
  that ignores armor wears nothing.
- **Protection enchantments (P4 spec §4, Protection).** `EnchantmentHelper.getDamageProtection`
  (`world/item/enchantment/EnchantmentHelper.java:181-187`) runs `runIterationOnEquipment`, which visits the equipment
  slots only; its one caller is `LivingEntity.getDamageAfterMagicAbsorb` (`LivingEntity.java:2056`, call at `:2088`),
  which skips it for `BYPASSES_ENCHANTMENTS` (`:2082`). A `@ModifyReturnValue` adds the extra stacks' points.
- **Attachments are replaced whole, on load and on a respawn (P4 spec D1).** A load reads the saved attachments with
  `AttachmentHolder.deserializeAttachments` (`attachment/AttachmentHolder.java:156-180`), called from `Entity.java:2272`;
  it `put`s a new object into the attachment map (`:175`) and does not sync. A respawn copies them in
  `AttachmentInternals.onPlayerClone` (`attachment/AttachmentInternals.java:59`) through `copyEntityAttachments`
  (`:54-55`); after a death only the types marked `copyOnDeath` pass, and `copyAttachments` `put`s the copy that the
  type's copy handler made (`:38-42`). The player's `InventoryMenu` is built in the `Player` constructor
  (`entity/player/Player.java:200`), before either happens, so a menu slot must never hold the `ExtraGear` object:
  `ExtraGearContainer` holds the player and looks the attachment up on every read and write.
- **The menu's slots (P4 spec §4).** `InventoryMenu`'s constructor (`world/inventory/InventoryMenu.java:50`) adds the
  result slot, the crafting grid (indexes 1 to 4), the armor (5 to 8), the inventory and hotbar (9 to 44) and the offhand
  (45). A `@Inject` at `RETURN` of `<init>` appends ours after them; the code finds them by class, not by number.
- **The creative bound (P4 spec §4, Creative).** `ServerGamePacketListenerImpl.handleSetCreativeModeSlot`
  (`server/network/ServerGamePacketListenerImpl.java:2136`) takes a slot only when `slotNum >= 1 && slotNum <= 45`
  (`:2145`); a negative number means "drop" (`:2139`, `:2151-2154`). `ExtraSlots.creativeBound` replaces the literal 45
  (`@ModifyConstant`) so that a packet naming one of our three slots is accepted.
- **`showTab` lays the creative tab out (P4 spec §4, Creative).** `CreativeModeInventoryScreen.showTab`
  (`client/gui/screens/inventory/CreativeModeInventoryScreen.java:622`) clears the menu's slots and, for the inventory
  tab, wraps every `InventoryMenu` slot from index 5 on in a private `SlotWrapper` (`:652-686`): indexes 5 to 8 go to the
  armor spots, 45 to the offhand, and the rest to the grid, with every index from 36 on at `y = 112`. Index 46 to 48 would
  land on the hotbar row, which is why `ShellCreativeScreenMixin` wraps the `SlotWrapper` constructor call (`:684`) and
  gives ours their own places. The tab's doll is drawn at `:846-849`. Other tabs hold only the item picker's slots.
- **A slot that is not active (P4 spec §7).** `SlotWidget` draws its item, both highlights and the empty-slot icon
  inside `if (slot.isActive())` (`client/gui/components/inventory/SlotWidget.java:69-76`), shows a tooltip only for an
  active slot (`:108-109`), and is itself active only if its slot is (`:149-150`). An inactive extra slot therefore needs
  no code to stay blank and unclickable; the server ignores `isActive`, so `mayPlace` holds the rule.
- **`LivingEntityRenderer.layers` is `protected final` (P4 spec §6).** The list (`client/renderer/entity/
  LivingEntityRenderer.java:47`) is filled by `addLayer` (`:57`) and walked at `:104-107`. An access transformer opens
  the field so that `ShellGearLayer` can see whether vanilla's `HumanoidArmorLayer` is there. That layer draws chest,
  legs, feet and head (`layers/HumanoidArmorLayer.java:47-50`), skips a stack its `shouldRender` refuses (`:37`, `:57`)
  and uses the baby layer type for a baby (`:60`); ours uses the adult one on purpose.
- **A cube's numbers leave out its growth (P4 spec §6).** `ModelPart.Cube` stores `minX` to `maxZ` as given
  (`client/model/geom/ModelPart.java:259-264`) and only then grows the corners it builds its polygons from
  (`:269-278`). An illager's robe, a villager's jacket and every armor layer are grown cubes, so a measure that reads the
  fields misses them: `GearAnchors` reads the polygon vertices.
- **`ModelPart.visit`: paths and order (P4 spec §6).** `visit(PoseStack, Visitor)` (`ModelPart.java:146-165`) enters each
  part with `translateAndRotate` (`:166-175`: position, rotation and scale), calls the visitor for each cube with the
  part's path and the cube's index, then goes to the children. The root's path is `""` and a child's is its parent's plus
  `/` and its name. A part with no cube and no child is skipped (`:151`). The children are built from a `HashMap` of `PartDefinition`s (`model/geom/builders/PartDefinition.java:20`)
  and baked into an `Object2ObjectArrayMap` in that map's order (`:78-86`), so which of two equal candidates comes first
  is not a promise: `GearAnchors` breaks every tie by the path text. `storePose` (`ModelPart.java:50`) saves position and
  rotation only; `loadPose` (`:66`) also sets the three scales, so a measure that restores poses must save the scales
  itself (`GearAnchors` does).
- **The sun and a helmet (P4 spec D9).** `Mob.aiStep` calls `burnUndead` for the tag `BURN_IN_DAYLIGHT`
  (`world/entity/Mob.java:506-508`). `burnUndead` (`:534-546`) reads the stack in `sunProtectionSlot()` (`:530`: the head;
  `ZombieHorse.java:186` and `ZombieNautilus.java:60`: the body). A stack there is hurt (`hurtAndBreak`) only if
  `isDamageableItem()`; an empty slot sets the mob on fire. So the unbreakable display copy keeps the sun off and takes
  no wear, and the real piece wears nothing.
- **A witch drinks what is in its main hand (P4 spec §5).** `Witch.aiStep` (`monster/Witch.java:112`): while
  `isDrinkingPotion()` (`:121`), at the end of `usingTime` it empties the main hand and applies the potion effects it finds
  there to itself (`:121-130`). Otherwise it chooses a potion and puts it into the main hand on its own (`:135-154`). A display copy there would
  give the rider a free potion or take the witch's away, so `ShellDisplay.refresh` leaves a drinking witch's hand alone.
- **Drops and the toss event (P4 spec §4, Death).** `Player.drop` goes to `CommonHooks.onPlayerTossEvent`
  (`Player.java:2209-2211`; `CommonHooks.java:433-451`), which starts a drop capture, calls `dropWithoutEvent`, **ends the
  capture with `captureDrops(null)`** (`:434-436`), and returns `null` without adding the entity when `ItemTossEvent` is
  canceled. So calling `drop` inside `LivingDropsEvent`'s own capture breaks that capture, and a canceled toss deletes
  the stack. `ShellGear` makes the drops with `createItemStackToDrop` (`LivingEntity.java:3609`, which also places the
  item at the eyes minus 0.3) and adds them to the event's list or spawns them itself.
- **Dispensers (P4 spec §5, "No copy may become an item").** `EquipDispenseBehavior` asks each living entity in the
  target block `canEquipWithDispenser` (`core/dispenser/EquipDispenseBehavior.java:23`); that method is `final`
  (`LivingEntity.java:4133`), and an inject at its head still works. It misses three paths: the sulfur cube's
  (`EquipSulfurCubeDispenseBehavior.java:29` calls `SulfurCube.equipItem`, `monster/cubemob/SulfurCube.java:568`, which
  puts the item into the body slot), the chest's (`EquipChestBehavior.java:28` calls `AbstractChestedHorse.getSlot(499)`
  on a tamed donkey, mule or llama, `animal/equine/AbstractChestedHorse.java:113-140`; a shell is tamed by `Shells.own`),
  and the shears' (`ShearDispenseBehavior`, which hands over loot and never reads a copy). The default behavior list is
  `equip_sulfur_cube`, then `drop_item` (`data/minecraft/dispense_behavior/default.json`), so **a refused dispenser drops
  the item into the world**: nothing is lost.
- **Items a mob picks up (P4 spec §5).** `Mob.aiStep`'s pick-up loop (`Mob.java:510-524`) runs only when
  `canPickUpLoot()` (`:513`) and `EventHooks.canEntityGrief`; it is the only caller of `pickUpItem`, and no event
  precedes it. `Shells.apply` clears the flag, but an allay answers from its hand (`animal/allay/Allay.java:264-266`: not
  on cooldown and `hasItemInHand`, true with a copy there) and a sulfur cube from its body (`SulfurCube.java:697`: it
  holds nothing), so a Mixin asks the question where the loop does.
- **A piglin moves an item into its inventory (P4 spec §5).** A hit runs `PiglinAi.wasHurtBy`
  (`monster/piglin/PiglinAi.java:565-569`), which calls `stopHoldingOffHandItem` (`:383-398`): the off-hand item goes to
  the main hand if that is free, otherwise `putInInventory`. A copy that lands in the piglin's inventory is saved with it
  and nothing takes it out, so `ShellDisplay.refresh` removes marked stacks there.
- **A conversion carries equipment (P4 spec §5).** `Mob.convertTo` (`Mob.java:1286-1310`) runs
  `ConversionType.convert` (`ConversionType.java:39`: `keepEquipment` copies every slot). Every vanilla caller that
  starts one asks `EventHooks.canLivingConvert` first (for example `MushroomCow.java:189`, `Tadpole.java:239`,
  `Pig.java:204`, `ConversionTracker.java:56`, `Hoglin.java:152`, `AbstractPiglin.java:89`), and
  `Shells.onConversion` cancels it for a shell. A mod's own `convertTo` with no such event would carry marked copies into
  the new mob (a limit).
- **Thorns and Frost Walker act on the shell (P4 spec D7).** Enchantments are read from the stack on the entity that acts,
  and the shell is that entity, so the copies' enchantments work. Two consequences are not the player's. The
  `thorns` damage type scales `when_caused_by_living_non_player` (`data/minecraft/damage_type/thorns.json`;
  `DamageSource.scalesWithDifficulty`, `world/damagesource/DamageSource.java:92-97`, applied to a player victim at
  `Player.java:732`), and the shell is a mob, so Thorns from a morphed wearer hurts more on a higher difficulty.
  `ReplaceDisk.apply` (`item/enchantment/effects/ReplaceDisk.java:44`) acts for a `Mob` only while the `MOB_GRIEFING`
  rule is on, so Frost Walker on a shell obeys that rule.
- **The ender dragon has no layers (P4 spec D8).** `EnderDragonRenderer.submit` (`client/renderer/entity/
  EnderDragonRenderer.java:49-76`) pushes the model's pose at `:49`, pushes and pops once for the death rays
  (`:70`, `:73`) and pops the model's pose at `:76`. `@At(INVOKE, "popPose", ordinal = 1)` is that last pop, with the
  model still posed; ordinal 0 would draw inside the rays. The dragon's facing comes from `state.getHistoricalPos(7).yRot()`
  (`:50`), not from a body angle, which is why `ShellDoll` fills the history itself.
- **The inventory picture (P4 spec §7).** `EntityPortraitWidget.extractRenderState` (`client/gui/screens/social/
  EntityPortraitWidget.java:89-104`, private) builds the state with `createRenderState(entity, 1.0F)`, clears
  `shadowPieces` and `outlineColor`, and divides the living state's width, height and eye height by `scale` before it sets
  `scale = 1`. The `Entity` overload (`:82-86`) calls the follow-the-mouse drawing with the factor `0.025F`; the widget's
  own use passes `0.0625F` (`:45`). `GuiGraphicsExtractor` sets `lightCoords = 15728880` itself (`:1001`), so a value the
  mod sets is overwritten. `EntityRenderDispatcher.submit` draws the flames of a burning entity whenever
  `displayFireAnimation` is set (`client/renderer/entity/EntityRenderDispatcher.java:162`), the doll's included.
- **A render state's own data (P4 spec §6).** NeoForge calls `resetRenderData()` before the state modifiers run
  (`client/renderstate/RenderStateExtensions.java:39`), so `ShellGearState` never leaks from an earlier entity; the
  modifier clears its key again.
- **The inventory key (replaces §29, "The inventory key"; P4 spec §7).** `Minecraft.handleKeybinds`
  (`client/Minecraft.java:2019-2031`) sends `OPEN_INVENTORY` instead of opening the player's screen when
  `MultiPlayerGameMode.isServerControlledInventory` (`client/multiplayer/MultiPlayerGameMode.java:588-590`) is true: the
  player is a passenger and the vehicle is a `HasCustomInventoryScreen`. That is its only caller, in vanilla, NeoForge
  and the mod. The server then opens the vehicle's screen (`ServerGamePacketListenerImpl.java:1852-1856`). A
  `@ModifyReturnValue` makes the answer false for a shell, so the key opens the player's own screen (the creative one
  with infinite materials), and `ShellInventoryPacketsMixin` also stops the server from opening a shell's mount screen
  whatever a client sends.

## 36. Morph, Part 5: the info page (2026-12-26)

Verified against `build/mc-src` and `build/nf-src` (26.4.1) while building Part 5, each line opened and read on
2026-12-26. **The line numbers are 26.4.1's.** Paths are under `net/minecraft/` (Minecraft) and `net/neoforged/neoforge/`
(NeoForge). Spec: `docs/superpowers/specs/morph/2026-12-25-morph-part-5-design.md` ("P5 spec"). The mob pictures' entity
id (the library showed spawn eggs until the info page's first pictures) is in §27.

- **A data map is registered on the mod bus and may be synced without being mandatory.** `RegisterDataMapTypesEvent.register`
  (`registries/datamaps/RegisterDataMapTypesEvent.java:36`) refuses a synced map only for a world datapack registry that is not
  synced and for a reloadable registry (`:38-43`); the entity type registry (`core/registries/BuiltInRegistries.java:195`) is neither.
  `AdvancedDataMapType.Builder.synced(codec, mandatory)` is at `registries/datamaps/AdvancedDataMapType.java:183` and
  `merger(...)` at `:169`; the default merger (`:141`) is "last wins" (`DataMapValueMerger.java:41-42`), so a pack's entry
  replaces the mod's whole entry, and `MorphFacts.TYPE` needs its own merger. `mandatory = false` keeps the map
  out of the lists of mandatory maps that each side checks (`network/configuration/RegistryDataMapNegotiation.java:41`,
  `client/registries/ClientRegistryManager.java:126-128`), so it never refuses a connection by itself.
- **Merging.** `DataMapLoader.buildDataMap` (`registries/DataMapLoader.java:72`) goes through the files in pack order. A file
  with `"replace": true` clears everything so far (`:77`). For each kind it calls the merger with the older and the newer
  value (`:91`), unless the entry itself carries `"replace": true` (`:88`; the entry form is `{"value": {...}, "replace":
  true}`, `registries/datamaps/DataMapEntry.java:21-26`).
- **A mistake in a pack.** A kind id that names nothing is logged as an error and skipped, and the rest of the file stays
  (`DataMapLoader.java:130`). A file that fails to decode (JSON that does not parse, a rank spelled wrong, a list that is not a
  list) is logged as "Could not read data map" and the whole file is skipped (`:176` decodes with `getOrThrow`, `:181-182`
  catches). A field name that `MorphFacts.CODEC` does not name is not read at all (`MorphFacts.java:75-83` names seven
  `optionalFieldOf` fields), so a misspelled field name is silent: the GameTest that reads the mod's own file as a file is the
  only check of it.
- **Syncing.** `NeoForgeEventHandler.onDpSync` (`common/NeoForgeEventHandler.java:109`) runs for `OnDatapackSyncEvent`
  (login and `/reload`) and sends each synced map once to each player who has the channel (`:137-141`). It sends nothing over
  an in-memory connection (`:122`): in a singleplayer world the client reads the server's own registry. The client replaces
  the registry's maps whole with what arrived (`client/registries/ClientRegistryManager.java:113-115`), so a map the new
  server does not sync is gone after a switch.
- **`NATURAL_MOB_SPAWNS` is an environment attribute.** `EnvironmentAttributes.NATURAL_MOB_SPAWNS`
  (`world/attribute/EnvironmentAttributes.java:186-188`, default `MobSpawnSettings.EMPTY`) holds a biome's spawn lists. A biome
  builder's `mobSpawnSettings` sets it with the overlay modifier (`world/level/biome/Biome.java:409-412`), and a dimension type
  can set it too (`world/level/dimension/DimensionType.java:42`, its `attributes`). With NeoForge, the attribute map a
  biome really has (after biome modifiers) is `Biome.getModifiedEnvironmentAttributes()` (`Biome.java:355-357`; the field
  `Biome.attributes` is redirected to it by a coremod, `:90-91`). `EnvironmentAttributeMap.applyModifier(attribute, base)`
  (`world/attribute/EnvironmentAttributeMap.java:52-55`) applies the overlay to the dimension's value.
- **The overlay can empty a dimension's list; a biome with no settings cannot.** `MobSpawnSettingsModifier.Overlay.apply(first,
  second)` (`world/attribute/modifier/MobSpawnSettingsModifier.java:32`) returns `second` when `first` defines nothing
  (`:37-39`), returns `first` when `second` defines nothing (`:41-43`), returns `second` when it defines every category and cost
  `first` does (`:45-47`), and otherwise takes each category from `second` when it defines it and from `first` when not
  (`:49-64`). `MobSpawnSettings.NO_SPAWNS` (`world/level/biome/MobSpawnSettings.java:32-40`) defines every category with an empty
  list (`Builder.noSpawns`, `:118-121`), so it takes the third branch and empties the dimension's own list. `minecraft:the_void`
  is built with it (`data/worldgen/biome/OverworldBiomes.java:729-733`, line 732). A biome built with no spawn settings defines
  no category (`definedCategories`, `MobSpawnSettings.java:74-76`) and takes the second branch, so it keeps the dimension's list.
  `MorphSpawns.kinds` reads both cases; a GameTest covers each (`MorphSpawnsGameTests.aBiomeChangesItsDimensionsList`).
- **A structure set can serve more than one dimension.** `ChunkGeneratorStructureState.hasBiomesForStructureSet`
  (`world/level/chunk/ChunkGeneratorStructureState.java:62-68`) keeps a set when any one of its structures has a biome in the
  dimension, in a normal world (`:53-59`) and in a flat one, which starts from the flat settings' own `structure_overrides` (`:46-50`;
  `levelgen/flat/FlatLevelGeneratorSettings.java:52`). The set's other structures stay in `possibleStructureSets()` (`:86`), and
  only `generatePositions` tests each structure's biomes (`:91-98`). `MorphSpawns.kinds` therefore tests each structure's
  `biomes()` (`levelgen/structure/Structure.java:71`) itself before it reads its `spawnOverrides()` (`:75`).
- **The GameTest world is flat, with one biome per dimension.** `GameTestServer` builds its levels from
  `WorldPresets.FLAT_ALL_DIMENSIONS` (`gametest/framework/GameTestServer.java:127`). That preset is desert in the Overworld, basalt
  deltas in the Nether and the End biome in the End (`world/level/levelgen/presets/WorldPresets.java:168`, `:173`, `:178`), each on
  a `FlatLevelSource`, whose biome source is one fixed biome (`levelgen/FlatLevelSource.java:39`). A test that needs a normal
  world's biomes builds `WorldPresets.createNormalWorldDimensions(registries)` (`WorldPresets.java:64-66`) and passes each stem's
  dimension type, biome source and the registry's structure sets to `MorphSpawns.kinds`.
- **`EntityType.create` returns null on Peaceful for a monster.** `create(level, reason)` builds a request that does not ignore
  checks (`world/entity/EntityType.java:334-336`), and `create(level, request)` returns null when `canSpawn` is false
  (`:338-340`); `canSpawn` is false for a kind that is not `isAllowedInPeaceful` when the difficulty is Peaceful (`:330-332`,
  `:480-482`). So `MorphEntry.create` gives null for a zombie, and the page works from the kind alone: the type from its spawn
  category (`MorphFacts.typeOf`) and the hearts from the default attributes.
- **`doubleClick` in `mouseClicked`.** `MouseHandler` (`client/MouseHandler.java:108-111`) passes `true` when the last click was
  less than 250 ms ago, on the same screen, with the same button. The last click is recorded only when the screen handled it
  (`:117-120`), so a click that did nothing never makes the next one a double-click. A screen whose widgets sit in the same
  places on every page, as the info page's Back button and relative squares do, ignores a double-click to avoid acting twice.
- **A later item lands on top of a picture-in-picture mob.** `GuiRenderState.findAppropriateNode`
  (`client/renderer/state/gui/GuiRenderState.java:110-124`) puts a new element one level up when the last element's bounds hold
  its bounds (`:116-118`), and otherwise above the highest element whose bounds it overlaps, whatever its kind (`:126-152`: elements,
  items, text and pictures-in-picture are all tested). An item's bounds are its box carried through its pose
  (`GuiItemRenderState.java:49-51`), so a half-size rank item is tested at half size.
- **Dimension names are `dimension.<namespace>.<path>`.** `CommonHooks.getDimensionDescriptionKey`
  (`common/CommonHooks.java:1802-1806`) builds it with `Identifier.toLanguageKey("dimension")` (`resources/Identifier.java:187-189`;
  the prefix is `ILevelExtension.TRANSLATION_PREFIX`, `common/extensions/ILevelExtension.java:32`). NeoForge's own `c` language
  file already names the three vanilla dimensions (`assets/c/lang/en_us.json:3-5`: Overworld, The End, The Nether), so
  Spellcraft adds no lines for them. A dimension without a line gets its path in plain words (`MorphDimensions.plainName`).

## 37. Morph Movement (2026-12-29)

Line numbers are those of `build/mc-src` for 26.4.1.

### Knockback of a real rider's shell

Read for Morph Movement spec §11.7, by source only (nothing was played).

Common part. `LivingEntity.hurtServer` calls `markHurt()` (LivingEntity.java:1332) unless the damage has no impact;
`Entity.markHurt` sets `syncVelocity = true` (Entity.java:1988-1990); `LivingEntity.knockback` (:1767) adds to the server's
copy of the shell's velocity. A packet, `ClientboundSetEntityMotionPacket(entity)`, carries the server's velocity at the
moment it is made. The rider's client handles it with `entity.lerpMotion`, which is `setDeltaMovement`
(ClientPacketListener.java:577-583, Entity.java:2782-2784). The packet is absolute, as for any vehicle that its rider's
game simulates: the shell's velocity becomes the packet's. The server also zeroes a ridden shell's velocity at every tick,
in `travelRidden` when the server does not simulate it (LivingEntity.java:2800-2808).

Three cases, by when the source of the hit ticks:

a. A player's melee hit. `Player.causeExtraKnockback` sends the packet at once to the controlling passenger's connection
   and then puts the old velocity back (Player.java:1225-1229), before the shell ticks again. Reaches the rider's game.
b. A source that ticks after the shell in the same level tick (a mob later in the tick list, a projectile).
   The shell's `travelRidden` has already zeroed the velocity, the hit adds to it, and `ServerEntity.sendChanges`
   sends the packet at the end of the level tick (`ServerLevel.java:480` calls `ChunkMap.sendEntityChanges`;
   ServerEntity.java:213-216, `sendToTrackingPlayersAndSelf`, which for a mob reaches the players tracking it, and the
   rider tracks its own vehicle). Reaches the rider's game.
c. A source that ticks before the shell. `travelRidden` zeroes the velocity in the shell's own tick, so the packet at the
   end of the tick carries exactly zero. The hit is lost.

(c) is so on main today for every shell, with or without this part, and stays (spec §11.7). It is a playtest item.

How `onTickStart` takes a packet in. The packet is absolute: right after it, the shell's velocity is the hit's. The
server's copy of the shell has velocity zero (`travelRidden`), so a packet carries only the hit. The change (the velocity now
minus the recorded one) is shared out by `MorphMotion.absorb`: with `c` the part of the change along the steered velocity, a
negative `c` takes `min(-c, |steered|)` off the steered part, and what is left of the change is added to the push. So
`steered + push` after is `steered + push` before plus the change, which is exactly the packet's velocity. A packet of exactly
zero is skipped (case c's packet carries no hit, and a zero would otherwise cancel the whole velocity). An explosion's packet
(sent at once, `ServerExplosion.java:209`, in any order) and a body's push (`Entity.push`) add to the velocity, and the same
change is right for them too.

Why the steered part pays first. Steering eases by half each tick (`EASE` 0.5); a push fades by a tenth (`PUSH_KEPT` 0.9).
A phantom flies 0.7 blocks a tick and a packet says 0.4 forward (a hit from behind): the change is 0.3 against the steering.
Taken as a push of -0.3, the shell needs 14 ticks to be within 10 percent of full speed (0.3 * 0.9^n < 0.07) and 44 ticks until
the push ends (below 0.003). Taken off the steered part, which becomes 0.4, the shell is within 10 percent of full speed after
3 ticks (0.55, 0.625, 0.6625) and at full speed after 9 (a gap of 0.3 / 2^n below 0.001). A hit head on takes all the steered
part and pushes by the rest; a hit at a right angle, a shell at rest and an explosion that adds are all push. Measured by the
GameTest `a_hit_from_behind_costs_only_the_steered_part`: 0.55 blocks on the tick of the hit, within 10 percent of full speed
three ticks later. The tick of the hit already shows half the easing back: a hit that cuts the steered part to nothing moves
the shell by the push plus half the speed it steers toward (GameTest `a_hit_velocity_wins_and_fades`).

### What the build of Morph Movement relied on

Line numbers are those of `build/mc-src` for 26.4.1, under `net/minecraft/`.

- **`travelRidden`** (`world/entity/LivingEntity.java:2801-2810`, called from `:3280` when the controlling passenger is a
  player and the shell is alive). It calls `getRiddenInput`, then `tickRidden`, then, only if `canSimulateMovement()`,
  `setSpeed(getRiddenSpeed(...))` and `travel(riddenInput)`; otherwise it sets the velocity to zero. `ShellSteeringMixin`
  wraps the `travel` call (spec §11.1), which passes by every kind's own `travel`.
- **What a kind does to its own velocity.** Before its tick: a blaze multiplies the vertical speed by 0.6 while it
  falls (`monster/Blaze.java:86-88`); a wither always does (`boss/wither/WitherBoss.java:156`); a bat multiplies by 0.6
  in `tick` unless resting, and sets the velocity to zero when resting (`ambient/Bat.java:117-123`); a parrot does it
  while it falls and is off the ground (`animal/parrot/Parrot.java:224-225`). A fish and a guardian scale the velocity
  by 0.9 (`animal/fish/AbstractFish.java:108`, `monster/Guardian.java:333`) and hop at random on the ground
  (`AbstractFish.java:116`, `Guardian.java:259`). A dolphin on dry ground is thrown up and turned at random
  (`animal/dolphin/Dolphin.java:248-252`). A squid sets its velocity from its own movement vector while it swims
  (`animal/squid/Squid.java:137-139`) and shrinks it outside the water (`:171`). `ShellMotion` therefore never reads its
  velocity back, and overwrites these (spec §11.3).
- **The fall distance of vehicle moves.** `ServerGamePacketListenerImpl.handleMoveVehicle` calls
  `updateFallDistanceAndCheckFallDamageForClientControlledEntity(clientDeltaMovement, onGround)` on the vehicle
  (`server/network/ServerGamePacketListenerImpl.java:526`). That adds every downward move to `fallDistance`
  (`world/entity/Entity.java:1593-1605`) and never subtracts a climb, so a flying shell collects the distance it
  descended. `Shells.onShellTick` resets it for the shells of flying kinds (spec §11.5).
- **The floating check.** The same method sets `clientVehicleIsFloating` from the move, the support, `allowFlight()`,
  `isFlyingVehicle()`, `isNoGravity()` and `noBlocksAround` (`:530-535`); `:352-355` kicks after
  `getMaximumFlyingTicks`. `ShellFloatingMixin` makes the `isFlyingVehicle()` call answer true for a flying kind's
  shell, so the no-gravity flag is not needed (see the note in "Floating vehicles" above).
- **`isSaddled` in the jump methods.** `AbstractHorse.onPlayerJump` and `canJump` both test `isSaddled()`
  (`animal/equine/AbstractHorse.java:871-872`, `:885-886`); the camel's `onPlayerJump` tests it too (`animal/camel/Camel.java:290`), but its `canJump` asks `refuseToMove()` and then calls
  `super.canJump()` (`:284-286`), so only `AbstractHorse`'s test matters there; the nautilus tests it in both
  (`animal/nautilus/AbstractNautilus.java:314-320`). A shell has no saddle, so the three jump Mixins
  (`ShellHorseJumpMixin`, `ShellCamelJumpMixin`, `ShellNautilusJumpMixin`) answer for a shell without one. The
  controlling passenger of a saddled horse or nautilus is found through `isSaddled()` too (`AbstractHorse.java:955`,
  `AbstractNautilus.java:167`); the shell's rider is found through the marker, not through the saddle.
- **The jump of the server's copy.** The server's copy of a shell that walks and flies is not simulated, so its flight state
  never advances and `takesJumpKey` lets it keep `isJumping()` while its rider holds the key. In `LivingEntity.aiStep`
  (`:3255-3262`) that flag, on the ground, runs `jumpFromGround` and sets `noJumpDelay` to 10, so the shell posts
  `LivingJumpEvent` (`CommonHooks.onLivingJump`, `:2558`) about every ten ticks; `travelRidden` zeroes the velocity the
  jump gave in the same tick (`:2807-2809`), so only the event, the sound and `needsSync` come of it.
- **`can_float_while_ridden`.** `EntityTypeTags.CAN_FLOAT_WHILE_RIDDEN`
  (`tags/EntityTypeTags.java:49`, filled in `data/tags/EntityTypeTagsProvider.java:291`) makes `floatInLiquidWhileRidden`
  add 0.04 upward each tick to a ridden shell in deep enough fluid (`world/entity/LivingEntity.java:2732-2735`). A kind
  with the tag floats up by itself, without a key; `ShellMotion` replaces the movement of the swimmers it moves.
- **`flapTime`** (`world/entity/boss/enderdragon/EnderDragon.java:77`, `:194-215`). The dragon's wing beat is driven by
  its velocity: `0.2 / (horizontal speed * 10 + 1)`, times `2^vy`, added each tick (a tenth while it sits, half in a wall).
  It does not read the keys, so a hovering shell still beats its wings slowly, and a fast shell beats them slower.
  `isNoAi()` pins `flapTime` at 0.5 (`:214-215`), and the dragon's shell has the no-AI flag (see "Ender dragon shell"
  above), so `DragonFlight.beatWings` runs the same formula itself, from the change of position.
