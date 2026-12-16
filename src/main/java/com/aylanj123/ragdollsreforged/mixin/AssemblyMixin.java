package com.aylanj123.ragdollsreforged.mixin;

import com.aylanj123.ragdollsreforged.MobBudget;
import com.aylanj123.ragdollsreforged.Requests;
import dev.leo.sableplayerragdoll.api.RagdollWailingOptions;
import dev.leo.sableplayerragdoll.mob.MobRagdollAssembly;
import dev.leo.sableplayerragdoll.mob.api.MobRagdollEndEvent;
import dev.leo.sableplayerragdoll.mob.api.MobRagdollLaunchOptions;
import dev.leo.sableplayerragdoll.mob.network.MobRagdollLaunchRequestPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.UUID;

@Mixin(value = MobRagdollAssembly.class, remap = false)
public abstract class AssemblyMixin {
    @Inject(method = "requestLaunch", cancellable = true, at = @At(value = "FIELD",
            target = "Ldev/leo/sableplayerragdoll/mob/MobRagdollAssembly;PENDING_LAUNCHES:Ljava/util/Map;"))
    private static void reserve(ServerLevel level, LivingEntity mob, Vec3 linear, Vec3 angular,
                                MobRagdollLaunchOptions options, CallbackInfoReturnable<Boolean> callback) {
        if (!Requests.reserve(level, mob)) callback.setReturnValue(false);
    }

    @Redirect(method = "requestLaunch", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/network/PacketDistributor;sendToPlayersTrackingEntity(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;[Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V"))
    private static void askViewer(Entity entity, CustomPacketPayload packet, CustomPacketPayload[] others) {
        Requests.send(entity.getUUID(), (MobRagdollLaunchRequestPacket) packet);
    }

    @Inject(method = "spawn(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/List;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;IIZLdev/leo/sableplayerragdoll/api/RagdollWailingOptions;Ljava/util/UUID;)V",
            cancellable = true, at = @At(value = "INVOKE", target = "Ldev/leo/sableplayerragdoll/mob/MobRagdollSourceRecovery;begin(Lnet/minecraft/world/entity/LivingEntity;Ljava/util/UUID;J)V"))
    private static void start(ServerLevel level, LivingEntity mob, List<?> parts, Vec3 linear, Vec3 angular,
                              int ticks, int corpseTicks, boolean detach, RagdollWailingOptions wailing, UUID session, CallbackInfo callback) {
        if (!Requests.start(level, mob, parts.size(), session)) callback.cancel();
    }

    @Inject(method = "terminate", at = @At("RETURN"))
    private static void release(ServerLevel level, UUID session, UUID source, MobRagdollEndEvent.Reason reason,
                                boolean discard, CallbackInfo callback) {
        MobBudget.release(session);
    }

    @Inject(method = "tickActiveRagdolls", at = @At("HEAD"))
    private static void tick(ServerLevel level, CallbackInfo callback) {
        Requests.tick(level);
    }

    @ModifyVariable(method = "spawnMobless", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static int defaultDuration(int ticks) {
        return ticks > 0 ? ticks : Requests.defaultLifetime();
    }

    @Inject(method = "resetRuntimeState", at = @At("HEAD"))
    private static void clear(CallbackInfo callback) {
        Requests.reset();
    }
}
