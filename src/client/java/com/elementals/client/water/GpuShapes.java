package com.elementals.client.water;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Stored meshes kept on the graphics card: a risen earth shape's faces are sent to it once (when they are worked out)
 * and drawn from there every frame, moved to where the camera is, instead of being sent again every frame. They are
 * drawn right after the game's own solid things, in the same render pass (see {@code LevelRendererShapesMixin}).
 * See docs/Tech/Water Rendering.md "Performance".
 */
public final class GpuShapes {
	/** Off with {@code -Delementals.noGpuShapes=true} (or the ELEMENTALS_NO_GPU_SHAPES environment variable, for tests): stored shapes are then sent every frame like the rest. */
	static final boolean ENABLED = !Boolean.getBoolean("elementals.noGpuShapes") && System.getenv("ELEMENTALS_NO_GPU_SHAPES") == null;
	/** Frames a replaced buffer is kept before it is freed (the card may still be drawing from it). */
	private static final int FREE_AFTER_FRAMES = 4;

	/** One mesh on the card. */
	static final class Buffer {
		GpuBuffer vertices;
		int quads;
	}

	private record Draw(Buffer buffer, float dx, float dy, float dz) {
	}

	private record Old(GpuBuffer buffer, long frame) {
	}

	private static final List<Draw> DRAWS = new ArrayList<>();
	private static final ArrayDeque<Old> OLD = new ArrayDeque<>();
	private static RenderType type;
	private static long frame;

	private GpuShapes() {
	}

	/** Starts a frame: the draws of the last one are dropped, buffers no longer used for a while are freed. */
	static void begin(RenderType solid) {
		if (solid != null) type = solid;
		frame++;
		DRAWS.clear();
		while (!OLD.isEmpty() && frame - OLD.peekFirst().frame >= FREE_AFTER_FRAMES) OLD.pollFirst().buffer.close();
	}

	/** Sends a mesh to the card (replacing what was there); {@code emit} writes its faces relative to its origin. */
	static void upload(Buffer target, int quads, BiConsumer<PoseStack.Pose, VertexConsumer> emit, RenderType solid) {
		free(target);
		if (quads == 0) return;
		var format = solid.format();
		try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(quads * 4 * format.getVertexSize())) {
			BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, format);
			emit.accept(new PoseStack().last(), builder);
			try (MeshData mesh = builder.buildOrThrow()) {
				target.vertices = RenderSystem.getDevice().createBuffer(() -> "Elementals stored shape", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
				target.quads = quads;
			}
		}
	}

	/** Frees a mesh's buffer (a few frames later). */
	static void free(Buffer target) {
		if (target.vertices != null) OLD.addLast(new Old(target.vertices, frame));
		target.vertices = null;
		target.quads = 0;
	}

	/** Draws this mesh this frame, moved by (dx, dy, dz) from the camera. */
	static void draw(Buffer buffer, float dx, float dy, float dz) {
		if (buffer.vertices != null && buffer.quads > 0) DRAWS.add(new Draw(buffer, dx, dy, dz));
	}

	/** Called in the game's solid render pass, right after its own solid things. */
	public static void render(RenderPass pass) {
		if (DRAWS.isEmpty() || type == null) return;
		PreparedRenderType prepared = type.prepare();
		RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		int most = 0;
		for (Draw d : DRAWS) most = Math.max(most, d.buffer.quads);
		GpuBuffer indexBuffer = indices.getBuffer(most * 6);
		Matrix4f view = RenderSystem.getModelViewMatrixCopy();
		Matrix4f noTextureMove = new Matrix4f();
		pass.pushDebugGroup(() -> "Elementals stored shapes");
		pass.setPipeline(RenderSystem.getCompiledPipeline(prepared.pipeline()));
		RenderSystem.bindDefaultUniforms(pass);
		for (PreparedRenderType.Texture t : prepared.textures()) pass.setUniform(t.name(), t.textureView(), t.sampler());
		pass.setIndexBuffer(indexBuffer, indices.type());
		for (Draw d : DRAWS) {
			Matrix4f moved = new Matrix4f(view).translate(d.dx, d.dy, d.dz);
			pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(moved, noTextureMove));
			pass.setVertexBuffer(0, d.buffer.vertices.slice());
			pass.drawIndexed(d.buffer.quads * 6, 1, 0, 0, 0);
		}
		pass.popDebugGroup();
		DRAWS.clear();
	}
}
