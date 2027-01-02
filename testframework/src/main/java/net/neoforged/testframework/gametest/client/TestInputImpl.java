/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.testframework.gametest.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.gametest.ClientGameTestHooks;
import org.jetbrains.annotations.ApiStatus;

/// Simulation of client input for client game tests: synthetic key and mouse events are dispatched
/// through the same handler entry points real SDL input uses, and held keys are mirrored into
/// {@link ClientGameTestHooks} so vanilla's direct keyboard-state queries see them while a run is
/// active. The held sets are only touched from the thread the test runs on, which calls the methods
/// sequentially; the mirrored state is maintained on the render thread, where vanilla reads it.
@ApiStatus.Internal
public final class TestInputImpl implements TestInput {
    private static final Set<Integer> KEYS_HELD = new HashSet<>();
    private static final Set<Integer> MOUSE_HELD = new HashSet<>();
    private static final boolean IS_MACOS = Util.getPlatform() == Util.OS.OSX;

    /// Forgets every key and mouse button held by the simulation, along with the mirrored state
    /// vanilla queries directly, so a test that failed mid-hold cannot leak its input into later
    /// tests. Does nothing without a client instance, where no simulated input exists.
    public static void resetHeldState() {
        if (Minecraft.getInstance() == null) {
            return;
        }
        KEYS_HELD.clear();
        MOUSE_HELD.clear();
        ClientGameTestHooks.clearTestKeys();
    }

    @Override
    public void holdKey(KeyMapping keyMapping) {
        holdKey(boundKey(keyMapping, "hold"));
    }

    @Override
    public void holdKey(Function<Options, KeyMapping> keyMappingGetter) {
        KeyMapping keyMapping = ClientGameTestHooks.computeOnClient(() -> keyMappingGetter.apply(Minecraft.getInstance().options));
        holdKey(keyMapping);
    }

    @Override
    public void holdKey(InputConstants.Key key) {
        acquireKey(key);
    }

    @Override
    public void holdKey(int keyCode) {
        holdKey(InputConstants.Type.KEYBOARD.getOrCreate(keyCode));
    }

    @Override
    public void holdMouse(int button) {
        if (MOUSE_HELD.add(button)) {
            dispatch(InputConstants.Type.MOUSE.getOrCreate(button), InputConstants.PRESS);
        }
    }

    @Override
    public void holdControl() {
        holdKey(IS_MACOS ? InputConstants.KEY_LGUI : InputConstants.KEY_LCONTROL);
    }

    @Override
    public void holdShift() {
        holdKey(InputConstants.KEY_LSHIFT);
    }

    @Override
    public void holdAlt() {
        holdKey(InputConstants.KEY_LALT);
    }

    @Override
    public void releaseKey(KeyMapping keyMapping) {
        releaseKey(boundKey(keyMapping, "release"));
    }

    @Override
    public void releaseKey(Function<Options, KeyMapping> keyMappingGetter) {
        KeyMapping keyMapping = ClientGameTestHooks.computeOnClient(() -> keyMappingGetter.apply(Minecraft.getInstance().options));
        releaseKey(keyMapping);
    }

    @Override
    public void releaseKey(InputConstants.Key key) {
        if (key.getType() == InputConstants.Type.MOUSE) {
            releaseMouse(key.getValue());
            return;
        }
        if (KEYS_HELD.remove(key.getValue())) {
            dispatch(key, InputConstants.RELEASE);
        }
    }

    @Override
    public void releaseKey(int keyCode) {
        releaseKey(InputConstants.Type.KEYBOARD.getOrCreate(keyCode));
    }

    @Override
    public void releaseMouse(int button) {
        if (MOUSE_HELD.remove(button)) {
            dispatch(InputConstants.Type.MOUSE.getOrCreate(button), InputConstants.RELEASE);
        }
    }

    @Override
    public void releaseControl() {
        releaseKey(IS_MACOS ? InputConstants.KEY_LGUI : InputConstants.KEY_LCONTROL);
    }

    @Override
    public void releaseShift() {
        releaseKey(InputConstants.KEY_LSHIFT);
    }

    @Override
    public void releaseAlt() {
        releaseKey(InputConstants.KEY_LALT);
    }

    @Override
    public void pressKey(KeyMapping keyMapping) {
        pressKey(boundKey(keyMapping, "press"));
    }

    @Override
    public void pressKey(Function<Options, KeyMapping> keyMappingGetter) {
        KeyMapping keyMapping = ClientGameTestHooks.computeOnClient(() -> keyMappingGetter.apply(Minecraft.getInstance().options));
        pressKey(keyMapping);
    }

    @Override
    public void pressKey(InputConstants.Key key) {
        holdKey(key);
        releaseKey(key);
        ClientGameTestHooks.waitTicks(1);
    }

    @Override
    public void pressKey(int keyCode) {
        pressKey(InputConstants.Type.KEYBOARD.getOrCreate(keyCode));
    }

    @Override
    public void pressMouse(int button) {
        pressKey(InputConstants.Type.MOUSE.getOrCreate(button));
    }

    @Override
    public void holdKeyFor(KeyMapping keyMapping, int ticks) {
        holdKeyFor(boundKey(keyMapping, "hold"), ticks);
    }

    @Override
    public void holdKeyFor(Function<Options, KeyMapping> keyMappingGetter, int ticks) {
        KeyMapping keyMapping = ClientGameTestHooks.computeOnClient(() -> keyMappingGetter.apply(Minecraft.getInstance().options));
        holdKeyFor(keyMapping, ticks);
    }

    @Override
    public void holdKeyFor(InputConstants.Key key, int ticks) {
        holdKey(key);
        ClientGameTestHooks.waitTicks(ticks);
        releaseKey(key);
    }

    @Override
    public void holdKeyFor(int keyCode, int ticks) {
        holdKeyFor(InputConstants.Type.KEYBOARD.getOrCreate(keyCode), ticks);
    }

    @Override
    public void holdMouseFor(int button, int ticks) {
        holdKeyFor(InputConstants.Type.MOUSE.getOrCreate(button), ticks);
    }

    @Override
    public void withKeysDown(Runnable action, KeyMapping... keyMappings) {
        Set<InputConstants.Key> acquired = new HashSet<>();
        for (KeyMapping keyMapping : keyMappings) {
            InputConstants.Key key = boundKey(keyMapping, "hold");
            if (acquireKey(key)) {
                acquired.add(key);
            }
        }
        runAndRelease(acquired, action);
    }

    @Override
    public void withKeysDown(Runnable action, InputConstants.Key... keys) {
        Set<InputConstants.Key> acquired = new HashSet<>();
        for (InputConstants.Key key : keys) {
            if (acquireKey(key)) {
                acquired.add(key);
            }
        }
        runAndRelease(acquired, action);
    }

    /// Runs the action with the acquired keys held, releasing exactly the acquired set when it
    /// completes - also when it fails.
    private void runAndRelease(Set<InputConstants.Key> acquired, Runnable action) {
        try {
            action.run();
        } finally {
            for (InputConstants.Key key : acquired) {
                releaseKey(key);
            }
        }
    }

    @Override
    public void lookAt(float yaw, float pitch) {
        ClientGameTestHooks.runOnClient(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player == null) {
                throw new IllegalStateException("No player to look with");
            }
            minecraft.player.setYRot(yaw);
            minecraft.player.setXRot(pitch);
        });
    }

    @Override
    public void lookAt(BlockPos pos) {
        ClientGameTestHooks.runOnClient(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player == null) {
                throw new IllegalStateException("No player to look with");
            }
            minecraft.player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(pos));
        });
    }

    @Override
    public void typeChar(int codePoint) {
        ClientGameTestHooks.runOnClient(() -> Minecraft.getInstance().keyboardHandler.charTyped(
                Minecraft.getInstance().getWindow().handle(), new CharacterEvent(codePoint)));
    }

    @Override
    public void typeChars(String chars) {
        ClientGameTestHooks.runOnClient(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            long handle = minecraft.getWindow().handle();
            for (int i = 0; i < chars.length(); i++) {
                minecraft.keyboardHandler.charTyped(handle, new CharacterEvent(chars.charAt(i)));
            }
        });
    }

    @Override
    public void scroll(double amount) {
        scroll(0.0, amount);
    }

    @Override
    public void scroll(double xAmount, double yAmount) {
        ClientGameTestHooks.runOnClient(() -> Minecraft.getInstance().mouseHandler.onScroll(
                Minecraft.getInstance().getWindow().handle(), xAmount, yAmount));
    }

    @Override
    public void setCursorPos(double x, double y) {
        ClientGameTestHooks.runOnClient(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            double xScale = toWindowScale(minecraft.getWindow());
            minecraft.mouseHandler.onMove(minecraft.getWindow().handle(), x * xScale, y * xScale, 0.0, 0.0);
        });
    }

    @Override
    public void moveCursor(double deltaX, double deltaY) {
        ClientGameTestHooks.runOnClient(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            double xScale = toWindowScale(minecraft.getWindow());
            double newX = minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()) + deltaX;
            double newY = minecraft.mouseHandler.getScaledYPos(minecraft.getWindow()) + deltaY;
            minecraft.mouseHandler.onMove(minecraft.getWindow().handle(), newX * xScale, newY * xScale, deltaX * xScale, deltaY * xScale);
        });
    }

    /// GUI coordinates to window pixel coordinates: widgets are laid out in GUI space, the mouse
    /// handlers speak window pixels, and the two differ by the GUI scale.
    private static double toWindowScale(Window window) {
        return window.getScreenWidth() / (double) window.getGuiScaledWidth();
    }

    /// Holds the given key or mouse button and reports whether this call newly started holding it,
    /// so a scope can release exactly what it acquired and no more.
    private static boolean acquireKey(InputConstants.Key key) {
        boolean held = key.getType() == InputConstants.Type.MOUSE
                ? MOUSE_HELD.add(key.getValue())
                : KEYS_HELD.add(key.getValue());
        if (held) {
            dispatch(key, InputConstants.PRESS);
        }
        return held;
    }

    /// Dispatches a synthetic press or release through the same handler entry points real SDL input
    /// uses, mirroring held keyboard keys into the test-held state vanilla queries directly.
    private static void dispatch(InputConstants.Key key, int action) {
        ClientGameTestHooks.runOnClient(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            long handle = minecraft.getWindow().handle();
            if (key.getType() == InputConstants.Type.KEYBOARD) {
                if (action == InputConstants.PRESS) {
                    ClientGameTestHooks.markKeyDown(key.getValue());
                } else {
                    ClientGameTestHooks.markKeyUp(key.getValue());
                }
                minecraft.keyboardHandler.keyPress(handle, action, new KeyEvent(key.getValue(), 0, 0, false));
            } else {
                minecraft.mouseHandler.onButton(handle, new MouseButtonInfo(key.getValue(), 0), action);
            }
        });
    }

    private static InputConstants.Key boundKey(KeyMapping keyMapping, String action) {
        InputConstants.Key boundKey = keyMapping.getKey();
        if (boundKey.equals(InputConstants.UNKNOWN)) {
            throw new AssertionError("Cannot %s the binding of '%s' because it is not bound to a key".formatted(action, keyMapping.getName()));
        }
        return boundKey;
    }
}
