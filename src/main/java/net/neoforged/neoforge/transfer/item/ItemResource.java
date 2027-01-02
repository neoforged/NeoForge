/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.transfer.item;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.resource.DataComponentHolderResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Immutable combination of an {@link Item} and data components.
 * Similar to an {@link ItemStack}, but immutable and without a count.
 */
public final class ItemResource implements DataComponentHolderResource<Item> {
    private static final Logger LOGGER = LogUtils.getLogger();
    /// The empty resource instance of a [ItemResource]
    public static final ItemResource EMPTY = new ItemResource(ItemStack.EMPTY);

    /// Codec for an item resource.
    /// 
    /// @apiNote Does **not** accept empty resources.
    public static final Codec<ItemResource> CODEC = Codec.lazyInitialized(() -> RecordCodecBuilder.create(i -> i.group(
            Item.CODEC_WITH_BOUND_COMPONENTS.fieldOf(ItemInstance.FIELD_ID).forGetter(ItemResource::typeHolder),
            DataComponentPatch.CODEC.optionalFieldOf(ItemInstance.FIELD_COMPONENTS, DataComponentPatch.EMPTY).forGetter(ItemResource::getComponentsPatch))
            .apply(i, ItemResource::of)));

    /// Codec for an item resource. Same format as [#CODEC].
    /// 
    /// @apiNote Accepts empty resources.
    public static final Codec<ItemResource> OPTIONAL_CODEC = ExtraCodecs.optionalEmptyMap(CODEC).xmap(
            optional -> optional.orElse(ItemResource.EMPTY),
            itemResource -> itemResource.isEmpty() ? Optional.empty() : Optional.of(itemResource));

    /// Stream codec for an item resource.
    /// 
    /// @apiNote Accepts empty resources.
    public static final StreamCodec<RegistryFriendlyByteBuf, ItemResource> STREAM_CODEC = createOptionalStreamCodec(DataComponentPatch.STREAM_CODEC);
    /// Stream codec for untrusted item resources.
    /// 
    /// @apiNote Accepts empty resources.
    public static final StreamCodec<RegistryFriendlyByteBuf, ItemResource> UNTRUSTED_STREAM_CODEC = createOptionalStreamCodec(DataComponentPatch.DELIMITED_STREAM_CODEC);

    private static StreamCodec<RegistryFriendlyByteBuf, ItemResource> createOptionalStreamCodec(StreamCodec<RegistryFriendlyByteBuf, DataComponentPatch> patchCodec) {
        return StreamCodec.composite(
                ByteBufCodecs.holderRegistry(Registries.ITEM), ItemResource::typeHolder,
                patchCodec, ItemResource::getComponentsPatch,
                ItemResource::of);
    }

    /// @apiNote Item resource equivalent of [ItemStack#validatedStreamCodec(StreamCodec)]
    public static StreamCodec<RegistryFriendlyByteBuf, ItemResource> validatedStreamCodec(StreamCodec<RegistryFriendlyByteBuf, ItemResource> codec) {
        return NeoForgeStreamCodecs.validatedStreamCodec(codec, CODEC, ItemResource::isEmpty);
    }

    /**
     * Creates an ItemResource using the default or copy of the passed in item stack. Note the count is lost.
     *
     * @param stack stack to copy with a size of 1
     * @return If there were no patches on the stack's data components, the item's default resource will be returned, otherwise a new instance with the copied stack.
     */
    public static ItemResource of(ItemStack stack) {
        if (stack.isEmpty() || stack.isComponentsPatchEmpty()) {
            return of(stack.getItem());
        }
        return new ItemResource(stack.copyWithCount(1));
    }

    /**
     * Creates an ItemResource using the default or copy of the passed in item stack. Note the count is lost.
     *
     * @param template stack to copy with a size of 1
     * @return If null was given, an empty resource is returned.
     *         If there were no patches on the stack's data components, the item's default resource will be returned, otherwise a new instance with the copied stack.
     */
    public static ItemResource of(@Nullable ItemStackTemplate template) {
        if (template == null) {
            return EMPTY;
        }
        if (template.components().isEmpty()) {
            return of(template.item());
        }

        var stack = template.create();
        stack.setCount(1);
        return new ItemResource(stack);
    }

    /**
     * <strong>Note:</strong> This cannot be called before your item is registered
     *
     * @throws IllegalStateException If the backing registry is unavailable or not yet ready.
     * @throws NullPointerException  If the underlying Holder has not been populated (the target object is not registered).
     */
    public static ItemResource of(ItemLike item) {
        Item value = item.asItem();
        if (value == Items.AIR) return EMPTY;
        return value.computeDefaultResource(i -> new ItemResource(new ItemStack(i)));
    }

    /**
     * <strong>Note:</strong> This cannot be called before your item is registered
     *
     * @param item  Item to create the resource with.
     * @param patch Data components that should be on the resource instance.
     * @return a new {@link ItemResource}. If the item is empty, then {@link #EMPTY} will be returned; If the patch matches the default values the default instance of that item will be provided.
     * @throws IllegalStateException If the backing registry is unavailable or not yet ready.
     * @throws NullPointerException  If the underlying Holder has not been populated (the target object is not registered).
     */
    public static ItemResource of(ItemLike item, DataComponentPatch patch) {
        return of(item.asItem().builtInRegistryHolder(), patch);
    }

    /**
     * <strong>Note:</strong> This cannot be called before your item is registered
     *
     * @throws IllegalStateException If the backing registry is unavailable or not yet ready.
     * @throws NullPointerException  If the underlying Holder has not been populated (the target object is not registered).
     */
    public static ItemResource of(Holder<Item> holder) {
        return of(holder.value());
    }

    /**
     * <strong>Note:</strong> This cannot be called before your item is registered
     *
     * @param holder Item holder to create the resource with.
     * @param patch  Data components that should be on the resource instance.
     * @return a new {@link ItemResource}. If the item is empty, then {@link #EMPTY} will be returned; If the patch matches the default values the default instance of that item will be provided.
     * @throws IllegalStateException If the backing registry is unavailable or not yet ready.
     * @throws NullPointerException  If the underlying Holder has not been populated (the target object is not registered).
     */
    public static ItemResource of(Holder<Item> holder, DataComponentPatch patch) {
        if (holder.value() == Items.AIR || patch.isEmpty()) {
            return of(holder.value());
        }

        var stack = new ItemStack(holder, 1, patch);
        var err = ItemStack.validateStrict(stack).error();

        if (err.isPresent()) {
            LOGGER.warn("Can't create item resource '{}' with components {}, error: {}", holder.getRegisteredName(), patch, err.get().message());
            return EMPTY;
        }

        return new ItemResource(stack);
    }

    /**
     * A wrapped {@link ItemStack} which must never be modified or exposed. This will be a size of 1 so that we can make use
     * of the fact it is already an instance with a data component map.
     */
    private final ItemStack innerStack;

    private ItemResource(ItemStack stack) {
        this.innerStack = stack;
    }

    @Override
    public Item value() {
        return innerStack.getItem();
    }

    /**
     * @return The {@link Item} of the resource from the inner {@link ItemStack}
     */
    public Item getItem() {
        return value();
    }

    @Override
    public Holder<Item> typeHolder() {
        return innerStack.typeHolder();
    }

    @Override
    public boolean isEmpty() {
        return innerStack.isEmpty();
    }

    /**
     * {@return true if this resource matches the item and components of the passed stack}
     *
     * @param stack the item stack to check
     */
    public boolean matches(ItemStack stack) {
        return ItemStack.isSameItemSameComponents(stack, innerStack);
    }

    /**
     * {@return true if this resource matches the item and components of the passed template}
     *
     * @param template the item stack template to check
     */
    public boolean matches(@Nullable ItemStackTemplate template) {
        return ItemStack.isSameItemSameComponents(innerStack, template);
    }

    /**
     * {@return true if the item instance matches the backing instance value}
     *
     * @param item the item to check
     */
    public boolean is(ItemLike item) {
        return is(item.asItem());
    }

    /**
     * Tests an {@link ItemStack} predicate with the inner stack.
     *
     * @param predicate Predicate to perform the test with
     * @return {@code true} if the test passed
     */
    public boolean test(Predicate<ItemStack> predicate) {
        return predicate.test(innerStack);
    }

    @Override
    public boolean isComponentsPatchEmpty() {
        return innerStack.isComponentsPatchEmpty();
    }

    @Override
    public ItemResource withMergedPatch(DataComponentPatch patch) {
        if (isEmpty() || patch.isEmpty())
            return this;

        ItemStack stack = innerStack.copy();
        stack.applyComponents(patch);

        return ItemResource.of(stack);
    }

    @Override
    public <D> ItemResource with(DataComponentType<D> type, @Nullable D data) {
        if (isEmpty()) return ItemResource.EMPTY;
        if (Objects.equals(get(type), data)) return this;

        ItemStack stack = innerStack.copy();
        stack.set(type, data);
        return ItemResource.of(stack);
    }

    //This is overridden to return ItemResource to allow method chaining
    @Override
    public <D> ItemResource with(Supplier<? extends DataComponentType<D>> type, @Nullable D data) {
        return with(type.get(), data);
    }

    @Override
    public ItemResource without(DataComponentType<?> type) {
        if (isEmpty()) return ItemResource.EMPTY;
        if (get(type) == null) return this;

        ItemStack stack = innerStack.copy();
        stack.remove(type);
        return ItemResource.of(stack);
    }

    //This is overridden to return ItemResource to allow method chaining
    @Override
    public ItemResource without(Supplier<? extends DataComponentType<?>> type) {
        return without(type.get());
    }

    @Override
    public DataComponentMap getComponents() {
        return innerStack.immutableComponents();
    }

    @Override
    public DataComponentPatch getComponentsPatch() {
        return innerStack.getComponentsPatch();
    }

    /**
     * Creates an {@link ItemStack} of the specified count.
     *
     * @param count The amount of the item the stack should have. Must be non-negative.
     * @throws IllegalArgumentException when count is negative.
     */
    public ItemStack toStack(int count) {
        TransferPreconditions.checkNonNegative(count);
        if (count == 0) return ItemStack.EMPTY;
        return this.innerStack.copyWithCount(count);
    }

    /**
     * Creates an {@link ItemStack} with a count of 1.
     */
    public ItemStack toStack() {
        return this.innerStack.copyWithCount(1);
    }

    /**
     * @see ItemStack#getMaxStackSize()
     */
    public int getMaxStackSize() {
        return innerStack.getMaxStackSize();
    }

    /**
     * Returns the hover name of the {@link ItemStack}.
     *
     * @return The hover name of the {@link ItemStack}
     */
    public Component getHoverName() {
        return innerStack.getHoverName();
    }

    @Override
    public boolean equals(@Nullable Object obj) {
        if (this == obj) return true;
        if (obj == null || this.getClass() != obj.getClass()) return false;
        ItemResource other = (ItemResource) obj;
        return ItemStack.isSameItemSameComponents(this.innerStack, other.innerStack);
    }

    @Override
    public int hashCode() {
        return ItemStack.hashItemAndComponents(innerStack);
    }

    @Override
    public String toString() {
        //Item string with patch count
        return value() + " [" + getComponentsPatch().size() + "]";
    }
}
