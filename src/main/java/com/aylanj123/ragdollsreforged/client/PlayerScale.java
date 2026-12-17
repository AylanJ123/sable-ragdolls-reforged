package com.aylanj123.ragdollsreforged.client;

import com.aylanj123.ragdollsreforged.mixin.PlayerRendererAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.leo.sableplayerragdoll.block.entity.RagdollPartBlockEntity;
import dev.leo.sableplayerragdoll.entity.RagdollSeatEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class PlayerScale {
    public static void apply(RagdollPartBlockEntity block, AbstractClientPlayer player, PlayerRendererAccess renderer,
                             PoseStack pose, float partialTick) {
        if (!(player.getVehicle() instanceof RagdollSeatEntity)) return;
        PoseStack body = new PoseStack();
        renderer.reforgedScale(player, body, partialTick);
        Vector3f size = body.last().pose().getScale(new Vector3f());
        // positionPart already applies the normal player scale.
        size.mul(player.getScale() / block.bodyPart().renderScale());
        if (!size.isFinite() || size.x <= 0 || size.y <= 0 || size.z <= 0 || size.equals(1, 1, 1)) return;

        if (!(Sable.HELPER.getVehicleSubLevel(player) instanceof ClientSubLevel root)
                || !(Sable.HELPER.getContaining(block) instanceof ClientSubLevel limb)) return;
        var rootPose = root.renderPose(partialTick);
        var limbPose = limb.renderPose(partialTick);
        // Every limb has its own rotated plot. Scaling around each block would pull the joints apart.
        Vec3 center = rootPose.transformPosition(Vec3.atCenterOf(root.getPlot().getCenterBlock()));
        Vec3 pivot = limbPose.transformPositionInverse(center).subtract(Vec3.atLowerCornerOf(block.getBlockPos()));
        if (pivot.lengthSqr() > 16) return;
        var axes = new Quaternionf(new Quaterniond(limbPose.orientation()).invert().mul(rootPose.orientation()));
        pose.translate(pivot.x, pivot.y, pivot.z);
        pose.mulPose(axes);
        pose.scale(size.x, size.y, size.z);
        pose.mulPose(axes.conjugate());
        pose.translate(-pivot.x, -pivot.y, -pivot.z);
    }
}
