package com.elementals.client.water;

import com.elementals.Elementals;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * How much the bending cubes cost, shown at the bottom left while the F3 debug screen is open: cubes per kind, faces
 * drawn, how long building them took this frame (smoothed), loose fire bits alive, and light blocks changed per
 * second. See docs/Tech/Water Rendering.md "Performance".
 */
public final class VoxelStats {
	private static int waterCells, earthCells, airCells, fireCells, quads, billows, flames;
	private static double buildMs, peakMs;
	private static int lightChanges, lightPerSecond;
	private static long secondStart = System.nanoTime();
	private static double peakWindow;
	/** Frames drawn so far (for tests). */
	private static int frames;
	/** The most cubes and faces in one frame since {@link #resetWorstFrame} (for tests). */
	private static int peakCells, peakQuads;
	/** Time between frames: the longest in the last second, and the longest since {@link #resetWorstFrame}. */
	private static long lastFrame;
	private static double worstFrameWindow, worstFrameMs, worstSinceReset;

	private VoxelStats() {
	}

	static void init() {
		HudElementRegistry.addLast(Elementals.id("voxel_stats"), VoxelStats::extract);
	}

	static void cells(int water, int earth, int air, int fire) {
		waterCells = water;
		earthCells = earth;
		airCells = air;
		fireCells = fire;
	}

	static void fire(int liveBillows, int liveFlames) {
		billows = liveBillows;
		flames = liveFlames;
	}

	static void lightChanged() {
		lightChanges++;
	}

	static void frame(int frameQuads, long nanos) {
		frames++;
		quads = frameQuads;
		peakCells = Math.max(peakCells, waterCells + earthCells + airCells + fireCells);
		peakQuads = Math.max(peakQuads, frameQuads);
		double ms = nanos / 1.0E6;
		buildMs = buildMs * 0.9 + ms * 0.1;
		peakWindow = Math.max(peakWindow, ms);
		long now = System.nanoTime();
		if (lastFrame != 0) {
			double gap = (now - lastFrame) / 1.0E6;
			worstFrameWindow = Math.max(worstFrameWindow, gap);
			worstSinceReset = Math.max(worstSinceReset, gap);
		}
		lastFrame = now;
		if (now - secondStart >= 1_000_000_000L) {
			secondStart = now;
			lightPerSecond = lightChanges;
			lightChanges = 0;
			peakMs = peakWindow;
			peakWindow = 0;
			worstFrameMs = worstFrameWindow;
			worstFrameWindow = 0;
		}
	}

	/** Frames drawn so far (for tests: frames over a time is the frame rate). */
	public static int frames() {
		return frames;
	}

	/** The longest time between two frames since the last call (ms), for tests. */
	public static double resetWorstFrame() {
		double w = worstSinceReset;
		worstSinceReset = 0;
		peakCells = 0;
		peakQuads = 0;
		return w;
	}

	/** The most cubes and faces in a frame since {@link #resetWorstFrame}, for tests. */
	public static String peaks() {
		return String.format("peak cubes %d, peak faces %d", peakCells, peakQuads);
	}

	/** The numbers on one line (for logs and tests). */
	public static String summary() {
		return String.format("cubes water %d earth %d air %d fire %d, faces %d, build %.2f ms (peak %.2f), worst frame %.1f ms, light changes %d/s",
				waterCells, earthCells, airCells, fireCells, quads, buildMs, peakMs, worstFrameMs, lightPerSecond);
	}

	private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || !mc.getDebugOverlay().showDebugScreen()) return;
		String[] lines = {
				String.format("Bending cubes: water %d, earth %d, air %d, fire %d", waterCells, earthCells, airCells, fireCells),
				String.format("Faces %d, build %.2f ms (peak %.2f), worst frame %.1f ms", quads, buildMs, peakMs, worstFrameMs),
				String.format("Fire billows %d, flames %d, light changes %d/s", billows, flames, lightPerSecond)};
		int y = graphics.guiHeight() - 70 - lines.length * (mc.font.lineHeight + 1);
		for (String line : lines) {
			graphics.text(mc.font, line, 2, y, 0xFFE0E0E0, true);
			y += mc.font.lineHeight + 1;
		}
	}
}
