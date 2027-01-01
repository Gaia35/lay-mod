package com.lay.mixin;

import com.lay.SeatEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.util.math.MathHelper;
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
 * - sleepingDirection = null: when it is set (a bed has one of four directions),
 *   the game turns the body to that fixed direction. With it null, the game uses
 *   bodyYaw for the sleeping body, so the body can turn to any angle smoothly.
 * - bodyYaw: the player's own body yaw, plus the ship's render yaw while lying
 *   on a Valkyrien Skies 2 ship.
 * - hasVehicle = false: without it, BipedEntityModel bends the legs in the
 *   sitting pose on top of the lying pose.
 * - positionOffset: a ridden player is drawn 0.6 blocks below the seat (the
 *   player's vehicle attachment point). The bed sleeping pose is drawn around
 *   the pillow point, with the body centered about 0.58 blocks behind the head
 *   direction and the eye height translation a bed uses. So shift the body up
 *   to the top of the block under the seat, and sideways so the body is
 *   centered on the spot where the player stood.
 *
 * VS2 rotation fix (same as Sit Button 1.1.5): when the player rides a ship,
 * VS2 turns the camera by the ship's render rotation and keeps the player's
 * yaw in ship space, but the player model is drawn in world space. So the body
 * yaw gets the ship's render yaw added while lying on a ship. On land the
 * stored ship yaw is 0, so nothing changes there.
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

		// Body yaw turns the whole model. On a VS2 ship, add the ship's render
		// yaw so the model turns with the camera. relativeHeadYaw is relative
		// to the body, so the head turns with the body by the same amount.
		float shipYaw = seat.getClientShipRenderYaw();
		float bodyYaw = shipYaw == 0.0F
				? state.bodyYaw
				: MathHelper.wrapDegrees(state.bodyYaw + shipYaw);
		state.bodyYaw = bodyYaw;

		state.pose = EntityPose.SLEEPING;
		// null makes the sleeping pose use bodyYaw above instead of one of the
		// four bed directions.
		state.sleepingDirection = null;
		state.standingEyeHeight = player.getStandingEyeHeight();
		state.hasVehicle = false;

		// Body bottom in the sleeping pose is entity y - BODY_HALF_THICKNESS.
		// Put it on the top of the block under the seat.
		double lift = (seat.getY() - player.getY()) + BODY_HALF_THICKNESS;

		// With sleepingDirection set, LivingEntityRenderer moves the body back
		// along the direction by (standingEyeHeight - 0.1). It does not do that
		// when sleepingDirection is null, so include that step here and use the
		// current body yaw for the direction.
		double shift = BODY_CENTER_SHIFT - (state.standingEyeHeight - 0.1);
		float yawRadians = bodyYaw * MathHelper.RADIANS_PER_DEGREE;
		double dirX = -MathHelper.sin(yawRadians);
		double dirZ = MathHelper.cos(yawRadians);

		Vec3d base = state.positionOffset != null ? state.positionOffset : Vec3d.ZERO;
		state.positionOffset = base.add(dirX * shift, lift, dirZ * shift);
	}
}
