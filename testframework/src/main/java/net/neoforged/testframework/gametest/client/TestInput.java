/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.testframework.gametest.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.function.Function;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.ApiStatus;

/// Simulated client input for client game tests, obtained via
/// {@link ClientGameTestHelper#getInput()}.
///
/// Synthetic events are dispatched through the same handler entry points real SDL input uses, so the
/// game reacts exactly as it would to a real key press: key mappings update, movement follows, screens
/// receive clicks. Held keys are also mirrored into the keyboard state vanilla queries directly
/// (e.g. {@code Minecraft#hasShiftDown}) while a client game test run is active.
///
/// Most reactions happen on the next client tick: after pressing, wait a tick
/// ({@link ClientGameTestHelper#waitTicks(int)}) before asserting on the result.
@ApiStatus.NonExtendable
public interface TestInput {
    /// Starts holding down a key mapping. The mapping will be held until released and must be bound;
    /// does nothing if it is already held.
    void holdKey(KeyMapping keyMapping);

    /// Starts holding down the key mapping returned by the getter, resolved against the client's
    /// options on the render thread. The mapping must be bound; does nothing if it is already held.
    void holdKey(Function<Options, KeyMapping> keyMappingGetter);

    /// Starts holding down a key or mouse button. Held until released; does nothing if already held.
    void holdKey(InputConstants.Key key);

    /// Starts holding down the key with the given SDL scancode. Held until released; does nothing if
    /// already held.
    void holdKey(int keyCode);

    /// Starts holding down the mouse button with the given SDL button id. Held until released; does
    /// nothing if already held.
    void holdMouse(int button);

    /// Starts holding down left control, or left super on macOS, so that
    /// {@code Minecraft#hasControlDown()} holds. Does nothing if already held.
    void holdControl();

    /// Starts holding down left shift, so that {@code Minecraft#hasShiftDown()} holds. Does nothing if
    /// already held.
    void holdShift();

    /// Starts holding down left alt, so that {@code Minecraft#hasAltDown()} holds. Does nothing if
    /// already held.
    void holdAlt();

    /// Releases a key mapping. Must be bound; does nothing if it is not held.
    void releaseKey(KeyMapping keyMapping);

    /// Releases the key mapping returned by the getter, resolved against the client's options on the
    /// render thread. Does nothing if it is not held.
    void releaseKey(Function<Options, KeyMapping> keyMappingGetter);

    /// Releases a key or mouse button. Does nothing if it is not held.
    void releaseKey(InputConstants.Key key);

    /// Releases the key with the given SDL scancode. Does nothing if it is not held.
    void releaseKey(int keyCode);

    /// Releases the mouse button with the given SDL button id. Does nothing if it is not held.
    void releaseMouse(int button);

    /// Releases left control, or left super on macOS. Does nothing if it is not held.
    void releaseControl();

    /// Releases left shift. Does nothing if it is not held.
    void releaseShift();

    /// Releases left alt. Does nothing if it is not held.
    void releaseAlt();

    /// Presses and releases a key mapping, then waits a tick so the mapping's reaction can be seen.
    /// Must be bound.
    void pressKey(KeyMapping keyMapping);

    /// Presses and releases the key mapping returned by the getter, then waits a tick. Must be bound.
    void pressKey(Function<Options, KeyMapping> keyMappingGetter);

    /// Presses and releases a key or mouse button, then waits a tick.
    void pressKey(InputConstants.Key key);

    /// Presses and releases the key with the given SDL scancode, then waits a tick. For typing text
    /// into widgets use {@link #typeChar(int)} or {@link #typeChars(String)} instead.
    void pressKey(int keyCode);

    /// Presses and releases the mouse button with the given SDL button id, then waits a tick.
    void pressMouse(int button);

    /// Holds a key mapping for the given number of ticks, releases it and waits until that finished.
    /// Must be bound. The mapping's reaction is only observable once ticks have passed.
    void holdKeyFor(KeyMapping keyMapping, int ticks);

    /// Holds the key mapping returned by the getter for the given number of ticks, releases it and
    /// waits until that finished. Must be bound.
    void holdKeyFor(Function<Options, KeyMapping> keyMappingGetter, int ticks);

    /// Holds a key or mouse button for the given number of ticks, releases it and waits until that
    /// finished.
    void holdKeyFor(InputConstants.Key key, int ticks);

    /// Holds the key with the given SDL scancode for the given number of ticks, releases it and waits
    /// until that finished.
    void holdKeyFor(int keyCode, int ticks);

    /// Holds the mouse button with the given SDL button id for the given number of ticks, releases it
    /// and waits until that finished.
    void holdMouseFor(int button, int ticks);

    /// Runs the given action with the given key mappings held down, releasing exactly those when the
    /// action completes - also when it fails - so a key combination can be held across a block of
    /// test logic without manual release pairs. Mappings must be bound. A key or mouse button already
    /// held before the call stays held by its holder afterwards.
    void withKeysDown(Runnable action, KeyMapping... keyMappings);

    /// Runs the given action with the given keys or mouse buttons held down, releasing exactly those
    /// when the action completes - also when it fails.
    void withKeysDown(Runnable action, InputConstants.Key... keys);

    /// Types a code point, as if the user had typed it. For text widgets; not for pressing keys for
    /// other purposes.
    void typeChar(int codePoint);

    /// Types the given code points one after the other, as if the user had typed them.
    void typeChars(String chars);

    /// Scrolls the mouse vertically by the given amount.
    void scroll(double amount);

    /// Scrolls the mouse horizontally and vertically by the given amounts.
    void scroll(double xAmount, double yAmount);

    /// Sets the cursor to the given position in GUI coordinates, the coordinate space widgets are
    /// laid out in.
    void setCursorPos(double x, double y);

    /// Moves the cursor by the given deltas in GUI coordinates.
    void moveCursor(double deltaX, double deltaY);

    /// Sets the player's view rotation to the given yaw and pitch.
    void lookAt(float yaw, float pitch);

    /// Sets the player's view rotation to look at the center of the given block position.
    void lookAt(BlockPos pos);
}
