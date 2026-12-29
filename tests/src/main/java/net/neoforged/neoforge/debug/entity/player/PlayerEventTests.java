/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug.entity.player;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ServerboundClientInformationPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.PhantomSpawner;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.StatAwardEvent;
import net.neoforged.neoforge.event.entity.living.ArmorHurtEvent;
import net.neoforged.neoforge.event.entity.player.ClientInformationUpdatedEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PermissionsChangedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSpawnPhantomsEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;
import net.neoforged.testframework.registration.RegistrationHelper;

@ForEachTest(groups = { PlayerTests.GROUP + ".event", "event" })
public class PlayerEventTests {
    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests if the player NameFormat event allows changing a player's name")
    static void playerNameEvent(final DynamicTest test) {
        test.eventListeners().forge().addListener((final PlayerEvent.NameFormat event) -> {
            if (event.getEntity().getGameProfile().name().equals("test-mock-player")) {
                event.setDisplayname(Component.literal("hello world"));
            }
            test.pass();
        });

        test.onGameTest(helper -> {
            helper.assertEntityProperty(
                    helper.makeMockPlayer(),
                    player -> player.getDisplayName().getString(),
                    "display name",
                    "hello world");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests if the UseItemOnBlockEvent fires, cancelling item logic if dirt is placed on top of dispenser")
    static void useItemOnBlockEvent(final DynamicTest test) {
        test.eventListeners().forge().addListener((final UseItemOnBlockEvent event) -> {
            UseOnContext context = event.getUseOnContext();
            Level level = context.getLevel();
            // cancel item logic if dirt is placed on top of dispenser
            if (event.getUsePhase() == UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK) {
                ItemStack stack = context.getItemInHand();
                Item item = stack.getItem();
                if (item instanceof BlockItem blockItem && blockItem.getBlock() == Blocks.DIRT) {
                    BlockPos placePos = context.getClickedPos().relative(context.getClickedFace());
                    if (level.getBlockState(placePos.below()).getBlock() == Blocks.DISPENSER) {
                        if (!level.isClientSide()) {
                            context.getPlayer().sendSystemMessage(Component.literal("Can't place dirt on dispenser"));
                        }
                        test.pass();
                        event.cancelWithResult(InteractionResult.SUCCESS);
                    }
                }
            }
        });

        test.onGameTest(helper -> helper.startSequence()
                .thenExecute(() -> helper.setBlock(1, 1, 1, Blocks.DISPENSER))
                .thenExecute(() -> helper.useOn(
                        new BlockPos(1, 1, 1),
                        Items.DIRT.getDefaultInstance(),
                        helper.makeMockPlayer(),
                        Direction.UP))
                .thenExecute(() -> helper.assertBlockNotPresent(Blocks.DIRT, 1, 2, 1))
                .thenSucceed());
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests if the on entity interact event is fired")
    static void entityInteractEvent(final DynamicTest test) {
        test.eventListeners().forge().addListener((final PlayerInteractEvent.EntityInteract event) -> {
            if (event.getTarget().getType() == EntityTypes.ILLUSIONER) {
                String oldName = event.getTarget().getName().getString();
                event.getTarget().setCustomName(Component.literal(oldName + " entityInteractEventTest"));
            }
        });

        test.onGameTest(helper -> {
            Mob illusioner = helper.spawnWithNoFreeWill(EntityTypes.ILLUSIONER, 1, 1, 1);
            helper.startSequence(() -> helper.makeTickingMockServerPlayerInCorner(GameType.SURVIVAL))
                    .thenExecute(player -> player.connection.handleInteract(new ServerboundInteractPacket(illusioner.getId(), InteractionHand.MAIN_HAND, helper.absoluteVec(Vec3.atCenterOf(new BlockPos(1, 1, 1))), player.isShiftKeyDown())))
                    .thenExecute(_ -> helper.assertTrue(illusioner.getName().getString().contains("entityInteractEventTest"), "Illager name did not get changed on player interact"))
                    .thenSucceed();
        });
    }

    @GameTest
    @EmptyTemplate(floor = true)
    @TestHolder(description = "Tests if the ItemPickupEvent fires")
    public static void itemPickupEvent(final DynamicTest test) {
        test.eventListeners().forge().addListener((ItemEntityPickupEvent.Post event) -> {
            if (event.getOriginalStack().is(Items.MELON_SEEDS)) {
                // If the event is fired and detects pickup of melon seeds, the test will be considered pass
                // and the player will get pumpkin seeds too
                event.getPlayer().addItem(new ItemStack(Items.PUMPKIN_SEEDS));
                test.pass();
            }
        });

        test.onGameTest(helper -> {
            // Spawn a player at the centre of the test
            final GameTestPlayer player = helper.makeTickingMockServerPlayerInLevel(GameType.SURVIVAL)
                    .moveToCentre();
            helper.spawnItem(Items.MELON_SEEDS, 1, 2, 1);

            helper.startSequence()
                    // Wait until the player picked up the seeds
                    .thenWaitUntil(() -> helper.assertPlayerHasItem(player, Items.MELON_SEEDS))
                    // Check for pumpkin seeds in the player's inventory
                    .thenExecute(() -> helper.assertPlayerHasItem(player, Items.PUMPKIN_SEEDS))
                    // All assertions were true, so the test is a success!
                    .thenSucceed();
        });
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests if the PlayerChangeGameModeEvent is fired and can modify the outcome")
    static void playerChangeGameModeEvent(final DynamicTest test) {
        test.eventListeners().forge().addListener((final PlayerEvent.PlayerChangeGameModeEvent event) -> {
            // Only affect the players with a custom name to not interfere with other tests
            if (!Objects.equals(event.getEntity().getCustomName(), Component.literal("gamemode-changes"))) {
                return;
            }

            // prevent changing to SURVIVAL
            if (event.getNewGameMode() == GameType.SURVIVAL) {
                event.setCanceled(true);
            } else if (event.getNewGameMode() == GameType.SPECTATOR) {
                // when changing to SPECTATOR, change to SURVIVAL instead
                event.setNewGameMode(GameType.SURVIVAL);
            }
        });

        test.onGameTest(helper -> helper.startSequence(() -> helper.makeTickingMockServerPlayerInLevel(GameType.CREATIVE).moveToCorner())
                .thenExecute(player -> player.setCustomName(Component.literal("gamemode-changes")))

                .thenExecute(player -> player.setGameMode(GameType.SURVIVAL))
                // Prevent changing to survival
                .thenExecute(player -> helper.assertTrue(player.gameMode.getGameModeForPlayer() == GameType.CREATIVE, "Event was not cancelled"))

                // Actually change to spectator
                .thenExecute(player -> player.setGameMode(GameType.SPECTATOR))
                .thenExecute(player -> helper.assertTrue(player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "Event did not modify game mode"))
                .thenSucceed());
    }

    @GameTest(side = { Dist.DEDICATED_SERVER })
    @EmptyTemplate
    @TestHolder(description = "Tests if the PermissionsChangedEvent is fired, by preventing players from being de-op'd")
    static void permissionsChangedEvent(final DynamicTest test) {
        test.eventListeners().forge().addListener((final PermissionsChangedEvent event) -> {
            if (Objects.equals(event.getEntity().getCustomName(), Component.literal("permschangedevent")) && event.getOldLevel() == LevelBasedPermissionSet.ADMIN) {
                event.setCanceled(true);
                test.pass();
            }
        });

        test.onGameTest(helper -> helper.startSequence(() -> helper.makeTickingMockServerPlayerInLevel(GameType.CREATIVE).moveToCorner())
                .thenExecute(player -> {
                    player.setCustomName(Component.literal("permschangedevent"));
                    // Make sure the player isn't OP by default
                    var server = player.level().getServer();
                    var playerList = server.getPlayerList();
                    playerList.op(player.nameAndId(), Optional.of(LevelBasedPermissionSet.ADMIN), Optional.empty());
                    playerList.deop(player.nameAndId());
                    helper.assertTrue(server.getProfilePermissions(player.nameAndId()) == LevelBasedPermissionSet.ADMIN, "Player was de-op'd");
                })
                .thenSucceed());
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests if the StatsAwardEvent properly modifies stats stored per player")
    static void changeStatAward(final DynamicTest test, final RegistrationHelper reg) {
        test.eventListeners().forge().addListener(EventPriority.NORMAL, false, StatAwardEvent.class, event -> {
            //when damage is dealt, instead record this stat as a bell ring
            if (event.getStat().equals(Stats.CUSTOM.get(Stats.DAMAGE_TAKEN)))
                event.setStat(Stats.CUSTOM.get(Stats.BELL_RING));
        });
        test.eventListeners().forge().addListener(EventPriority.NORMAL, false, StatAwardEvent.class, event -> {
            //when awarded stats for breeding, multiply the value by 10
            if (event.getStat().equals(Stats.CUSTOM.get(Stats.ANIMALS_BRED)))
                event.setValue(event.getValue() * 10);
        });

        test.onGameTest(helper -> {
            GameTestPlayer player = helper.makeTickingMockServerPlayerInLevel(GameType.SURVIVAL);
            //Award a damage stat, which we are listening for in order to change the stat
            player.awardStat(Stats.CUSTOM.get(Stats.DAMAGE_TAKEN), 100);
            //Award an animal breed stat, which we are listining for in order to multiply the value
            player.awardStat(Stats.CUSTOM.get(Stats.ANIMALS_BRED), 1);
            ServerStatsCounter stats = player.level().getServer().getPlayerList().getPlayerStats(player);
            //if our damage stat is changed to bell ring and our animal breed stat is multiplied by ten, the test passes
            if (stats.getValue(Stats.CUSTOM.get(Stats.BELL_RING)) == 100 && stats.getValue(Stats.CUSTOM.get(Stats.ANIMALS_BRED)) == 10)
                helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests if ArmorHurtEvent fires and prevents armor damage.")
    static void armorHurtEvent(final DynamicTest test) {
        test.eventListeners().forge().addListener((final ArmorHurtEvent event) -> {
            if (event.getEntity() instanceof Player player && player.getItemBySlot(EquipmentSlot.CHEST).getItem().equals(Items.DIAMOND_CHESTPLATE))
                event.setNewDamage(EquipmentSlot.CHEST, 5);
        });

        test.onGameTest(helper -> {
            DamageSource source = new DamageSource(helper.getLevel().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.MOB_ATTACK));
            helper.startSequence(() -> helper.makeMockPlayer(GameType.SURVIVAL))
                    .thenExecute(player -> player.setInvulnerableTime(0))
                    .thenExecute(player -> player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE)))
                    .thenExecute(player -> player.hurt(source, 10F))
                    .thenWaitUntil(player -> helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).getItem().equals(Items.DIAMOND_CHESTPLATE)
                            && player.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() == 5,
                            "Armor hurt not applied. %s actual but expected 5f".formatted(player.getItemBySlot(EquipmentSlot.CHEST).getDamageValue())))
                    .thenSucceed();
        });
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests if the PlayerRespawnPositionEvent fires correctly and can change where the player respawns")
    static void playerRespawnPositionEvent(final DynamicTest test, final RegistrationHelper reg) {
        test.eventListeners().forge().addListener((final PlayerRespawnPositionEvent event) -> {
            // Only affect the players with a custom name to not interfere with other tests
            if (!Objects.equals(event.getEntity().getCustomName(), Component.literal("respawn-position-test"))) {
                return;
            }

            var oldTransition = event.getTeleportTransition();
            var newTransition = new TeleportTransition(oldTransition.newLevel(),
                    event.getEntity().position().relative(Direction.SOUTH, 1),
                    oldTransition.deltaMovement(),
                    oldTransition.xRot(),
                    oldTransition.yRot(),
                    oldTransition.missingRespawnBlock(),
                    oldTransition.asPassenger(),
                    oldTransition.relatives(),
                    oldTransition.postTeleportTransition());
            event.setTeleportTransition(newTransition);
        });

        test.onGameTest(helper -> helper.startSequence(() -> helper.makeTickingMockServerPlayerInCorner(GameType.SURVIVAL))
                .thenExecute(player -> player.setCustomName(Component.literal("respawn-position-test")))
                .thenExecute(player -> {
                    ServerPlayer.RespawnConfig oldConfig = player.getRespawnConfig();
                    ResourceKey<Level> dimension = oldConfig != null ? oldConfig.respawnData().dimension() : Level.OVERWORLD;
                    player.setRespawnPosition(new ServerPlayer.RespawnConfig(new LevelData.RespawnData(GlobalPos.of(dimension, helper.absolutePos(new BlockPos(0, 1, 0))), 0, 0), false), true);
                })
                .thenExecute(player -> Objects.requireNonNull(player.level().getServer()).getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED))
                .thenExecute(() -> helper.assertEntityPresent(EntityTypes.PLAYER, new BlockPos(0, 1, 1)))
                .thenSucceed());
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests if the PlayerRespawnEvent fires correctly and can modify the player after respawning")
    static void playerRespawnEvent(final DynamicTest test, final RegistrationHelper reg) {
        test.eventListeners().forge().addListener((final PlayerEvent.PlayerRespawnEvent event) -> {
            event.getEntity().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE));
        });

        test.onGameTest(helper -> helper.startSequence(() -> helper.makeTickingMockServerPlayerInCorner(GameType.SURVIVAL))
                .thenExecute(player -> {
                    ServerPlayer.RespawnConfig oldConfig = player.getRespawnConfig();
                    ResourceKey<Level> dimension = oldConfig != null ? oldConfig.respawnData().dimension() : Level.OVERWORLD;
                    player.setRespawnPosition(new ServerPlayer.RespawnConfig(new LevelData.RespawnData(GlobalPos.of(dimension, helper.absolutePos(new BlockPos(0, 1, 1))), 0, 0), true), true);
                })
                .thenExecute(player -> Objects.requireNonNull(player.level().getServer()).getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED))
                .thenExecute(() -> helper.assertEntityIsHolding(new BlockPos(0, 1, 1), EntityTypes.PLAYER, Items.APPLE))
                .thenSucceed());
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests if the ClientInformationUpdatedEvent fires with the old and the new information when a player updates their client options")
    static void clientInformationUpdatedEvent(final DynamicTest test) {
        AtomicReference<GameTestPlayer> expectedPlayer = new AtomicReference<>();
        AtomicReference<ClientInformationUpdatedEvent> fired = new AtomicReference<>();
        test.eventListeners().forge().addListener((final ClientInformationUpdatedEvent event) -> {
            if (event.getEntity() == expectedPlayer.get()) {
                fired.set(event);
            }
        });

        test.onGameTest(helper -> {
            GameTestPlayer player = helper.makeTickingMockServerPlayerInLevel(GameType.SURVIVAL);
            expectedPlayer.set(player);
            ClientInformation oldInformation = player.clientInformation();
            ClientInformation newInformation = new ClientInformation(
                    "fr_fr",
                    oldInformation.viewDistance() + 1,
                    oldInformation.chatVisibility(),
                    oldInformation.chatColors(),
                    oldInformation.modelCustomisation(),
                    oldInformation.mainHand(),
                    oldInformation.textFilteringEnabled(),
                    oldInformation.allowsListing(),
                    oldInformation.particleStatus());

            // The same path as a client sending its updated options
            player.connection.handleClientInformation(new ServerboundClientInformationPacket(newInformation));

            ClientInformationUpdatedEvent event = fired.get();
            helper.assertNotNull(event, "Event should fire when the client information is updated");
            helper.assertValueEqual(event.getOldInformation(), oldInformation, "Expected the previous information; old is " + event.getOldInformation());
            helper.assertValueEqual(event.getUpdatedInformation(), newInformation, "Expected the sent information; updated is " + event.getUpdatedInformation());
            helper.assertValueEqual(player.clientInformation(), newInformation, "Expected the new information to be applied; information is " + player.clientInformation());
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests if the PlayerSpawnPhantomsEvent can force phantoms to spawn around a player, with a custom amount")
    static void playerSpawnPhantomsEvent(final DynamicTest test) {
        final int phantomsToSpawn = 3;
        AtomicReference<GameTestPlayer> expectedPlayer = new AtomicReference<>();
        AtomicReference<PlayerSpawnPhantomsEvent> fired = new AtomicReference<>();
        test.eventListeners().forge().addListener((final PlayerSpawnPhantomsEvent event) -> {
            if (event.getEntity() == expectedPlayer.get()) {
                fired.set(event);
                event.setPhantomsToSpawn(phantomsToSpawn);
                event.setResult(PlayerSpawnPhantomsEvent.Result.ALLOW);
            }
        });

        test.onGameTest(helper -> {
            ServerLevel level = helper.getLevel();
            Holder<WorldClock> clock = level.dimensionType().defaultClock().orElseThrow();
            long time = level.clockManager().getInstance(clock).totalTicks();
            helper.addEndListener(passed -> level.clockManager().setTotalTicks(clock, time));
            // Phantoms only spawn at night
            level.clockManager().setTotalTicks(clock, 18000);

            helper.startSequence(() -> helper.makeTickingMockServerPlayerInLevel(GameType.SURVIVAL).moveToCentre())
                    .thenExecute(expectedPlayer::set)
                    // The sky darkness follows the time of day on the next level tick
                    .thenExecuteAfter(2, player -> {
                        // A fresh spawner, whose countdown starts at zero: the spawner of the level cannot be reached from here, and it
                        // waits one to two minutes between two attempts once it has run
                        new PhantomSpawner().tick(level, true);

                        PlayerSpawnPhantomsEvent event = fired.get();
                        helper.assertNotNull(event, "Event should fire for the player when phantoms could spawn");
                        // Phantoms spawn 20 to 34 blocks above the player, and up to 10 blocks away from them on each horizontal axis
                        BlockPos playerPos = player.blockPosition();
                        AABB spawnArea = AABB.encapsulatingFullBlocks(playerPos.offset(-10, 20, -10), playerPos.offset(10, 34, 10));
                        var phantoms = level.getEntities(EntityTypes.PHANTOM, spawnArea, Entity::isAlive);
                        helper.assertValueEqual(phantoms.size(), phantomsToSpawn, "Expected the amount of phantoms set by the event; found " + phantoms.size());
                        phantoms.forEach(Entity::discard);
                    })
                    .thenSucceed();
        });
    }
}
