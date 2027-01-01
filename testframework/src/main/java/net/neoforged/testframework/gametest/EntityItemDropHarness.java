/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.testframework.gametest;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.GetEquipmentDropChanceEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/// A game test harness that arranges a [Mob]'s equipment, kills it, and validates what it dropped.
///
/// Created via [ExtendedGameTestHelper#createEntityItemDropHarness(EntityType, BlockPos)]. The mob is spawned with free will disabled.
/// Every item the mob drops on death - death loot and equipment alike - is captured into [drops].
///
/// By default, the captured drops are removed from the world, so they do not linger as item entities and cannot
/// interfere with later assertions. Pass `removeFromWorld = false` to
/// [ExtendedGameTestHelper#createEntityItemDropHarness(EntityType, BlockPos, boolean)] to leave the drops spawned instead; they are still
/// captured into [drops], and this keeps them visible to world-scan assertions such as
/// [net.minecraft.gametest.framework.GameTestHelper#assertItemEntityPresent(Item)].
public final class EntityItemDropHarness {
    private final ExtendedGameTestHelper helper;
    private final Mob mob;
    private final List<ItemStack> drops = new ArrayList<>();

    EntityItemDropHarness(ExtendedGameTestHelper helper, Mob mob, boolean removeFromWorld) {
        this.helper = helper;
        this.mob = mob;
        helper.<LivingDropsEvent>addTemporaryListener(event -> {
            if (event.getEntity() == mob) {
                for (Iterator<ItemEntity> iterator = event.getDrops().iterator(); iterator.hasNext();) {
                    ItemEntity entity = iterator.next();
                    drops.add(entity.getItem());
                    if (removeFromWorld) {
                        iterator.remove();
                    }
                }
            }
        });
    }

    /// {@return the mob this harness equips and kills}
    public Mob mob() {
        return mob;
    }

    /// Places [@code item] in [@code slot], replacing anything already there.
    public EntityItemDropHarness equip(EquipmentSlot slot, Item item) {
        mob.setItemSlot(slot, new ItemStack(item));
        return this;
    }

    /// Sets the chance equipment in [@code slot] drops to [@code chance].
    /// At or below 0 it never drops; above 1 it always drops and is preserved (dropped undamaged).
    public EntityItemDropHarness dropChance(EquipmentSlot slot, float chance) {
        mob.setDropChance(slot, chance);
        return this;
    }

    /// Marks equipment in [@code slot] as a guaranteed drop: raises its drop chance above 1.0,
    /// preserves it so it drops undamaged, and lets it drop even without a player kill.
    public EntityItemDropHarness guaranteedDrop(EquipmentSlot slot) {
        mob.setGuaranteedDrop(slot);
        return this;
    }

    /// Allows equipment in [@code slot] to drop even without a player kill.
    /// Sets [@code canDrop] on the [GetEquipmentDropChanceEvent] for [@code slot]. Whether it actually drops
    /// still depends on its drop chance, and it is not preserved - pair with [preserve] for that.
    public EntityItemDropHarness drop(EquipmentSlot slot) {
        return eventBased(slot, event -> event.setCanDrop(true));
    }

    /// Marks equipment in [@code slot] as preserved, so it drops undamaged instead of taking vanilla's
    /// random damage. Sets [@code preserved] on the [GetEquipmentDropChanceEvent] for [@code slot]; it does not
    /// make the item drop by itself - pair with [drop] to allow dropping without a player kill.
    public EntityItemDropHarness preserve(EquipmentSlot slot) {
        return eventBased(slot, event -> event.setPreserved(true));
    }

    /// Overrides the drop chance used for equipment in [@code slot] when it drops.
    /// Sets the chance on the [GetEquipmentDropChanceEvent] for [@code slot]. Changes only the chance -
    /// it does not preserve the item or let it drop without a player kill; use [preserve] and [drop]
    /// for those.
    public EntityItemDropHarness eventBasedChance(EquipmentSlot slot, float chance) {
        return eventBased(slot, event -> event.setChance(chance));
    }

    /// Applies [@code eventHandler] to the [GetEquipmentDropChanceEvent] fired for equipment in [@code slot]
    /// on this mob, at drop time. This is the general form behind [drop], [preserve] and
    /// [eventBasedChance]. Like the event itself, it only applies when the mob's drop chance for
    /// [@code slot] is not zero.
    public EntityItemDropHarness eventBased(EquipmentSlot slot, Consumer<GetEquipmentDropChanceEvent> eventHandler) {
        helper.<GetEquipmentDropChanceEvent>addTemporaryListener(event -> {
            if (event.getEntity() == mob && event.getSlot() == slot) {
                eventHandler.accept(event);
            }
        });
        return this;
    }

    /// Kills the mob as if [@code player] dealt the killing blow, marking it a player kill.
    public void killByPlayer(Player player) {
        DamageSource source = helper.getLevel().damageSources().playerAttack(player);
        mob.setLastHurtByPlayer(player, 100);
        mob.die(source);
        mob.remove(RemovalReason.KILLED);
    }

    /// Kills the mob with [@code source] without marking it a player kill.
    public void killWithoutPlayer(DamageSource source) {
        mob.die(source);
        mob.remove(RemovalReason.KILLED);
    }

    /// {@return the items this mob dropped, in death order}
    public List<ItemStack> drops() {
        return List.copyOf(drops);
    }

    /// Asserts the mob dropped at least one [@code item].
    public void assertDropped(Item item) {
        helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(item)),
                "Expected the mob to drop " + item + ", but it dropped " + drops);
    }

    /// Asserts the mob dropped no [@code item].
    public void assertNotDropped(Item item) {
        helper.assertFalse(drops.stream().anyMatch(stack -> stack.is(item)),
                "Expected the mob not to drop " + item + ", but it dropped " + drops);
    }

    /// Asserts the mob dropped nothing at all.
    public void assertNoDrops() {
        helper.assertTrue(drops.isEmpty(), "Expected the mob to drop nothing, but it dropped " + drops);
    }
}
