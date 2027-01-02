package com.moakiee.pigmeecraft.client;
public final class PigmeeDimensionProbeAccess {
 private PigmeeDimensionProbeAccess() {}
 public static int left(PigmeeDimensionScreen screen) { return value(screen, "leftPos"); }
 public static int top(PigmeeDimensionScreen screen) { return value(screen, "topPos"); }
 private static int value(PigmeeDimensionScreen screen, String name) {
  try { var field = net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class.getDeclaredField(name); field.setAccessible(true); return field.getInt(screen); }
  catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
 }
}
