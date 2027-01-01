package com.lay.mixin;

import com.lay.SeatEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client-only: draws a player who rides the Lay seat in the normal bed sleeping
 * pose (body horizontal), instead of the normal riding pose.
 *
 * The game renders the sitting pose and the bed sleeping pose from the render
 * state only. The seat and the riding logic are the same as Sit Button, so the
 * server, movement, ship carry, jumps, falls and login behave exactly the same.
 * Only the render state of the riding player changes here:
 *
 * - pose SLEEPING: LivingEntityRenderer turns the model to a bed sleeping body.
 * - sleepingDirection: the bed direction, taken from where the player looks
 *   (the same four directions a bed has). The head points that way.
 * - hasVehicle = false: without it, BipedEntityModel bends the legs in the
 *   sitting pose on top of the lying pose.
 * - positionOffset: a ridden player is drawn 0.6 blocks below the seat (the
 *   player's vehicle attachment point). The bed sleeping pose is drawn around
 *   the pillow point, at the height of a bed. So shift the body up to the top
 *   of the block under the seat, and sideways so the body is centered on the
 *   spot where the player stood.
 *
 * The numbers come from vanilla sleeping rendering (LivingEntityRenderer and
 * PlayerEntityRenderer): a sleeping model goes from -1.519 blocks (feet) to
 * +0.356 blocks (head top) along the sleeping direction, and its body is
 * 0.234 blocks thick.
 */
@Mixin(PlayerEntityRenderer.class)
public abstract class LayPlayerRendererMixin {
	/** Shifts the body along the sleeping direction so it is centered on the seat. */
	private static final double BODY_CENTER_SHIFT = 0.5815625;
	/** Half the thickness of the player body (4 pixels * 0.9375 scale / 2). */
	private static final double BODY_HALF_THICKNESS = 0.1171875;

	@Inject(
			method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V",
			at = @At("TAIL"))
	private void lay$applyLyingPose(PlayerLikeEntity playerLikeEntity, PlayerEntityRenderState state,
			float tickProgress, CallbackInfo ci) {
		if (!(playerLikeEntity instanceof Entity player)) {
			return;
		}
		if (!(player.getVehicle() instanceof SeatEntity seat)) {
			return;
		}

		Direction direction = player.getHorizontalFacing();

		state.pose = EntityPose.SLEEPING;
		state.sleepingDirection = direction;
		state.standingEyeHeight = player.getStandingEyeHeight();
		state.hasVehicle = false;

		// Body bottom in the sleeping pose is entity y - BODY_HALF_THICKNESS.
		// Put it on the top of the block under the seat.
		double lift = (seat.getY() - player.getY()) + BODY_HALF_THICKNESS;
		Vec3d base = state.positionOffset != null ? state.positionOffset : Vec3d.ZERO;
		state.positionOffset = base.add(
				direction.getOffsetX() * BODY_CENTER_SHIFT,
				lift,
				direction.getOffsetZ() * BODY_CENTER_SHIFT);
	}
}
