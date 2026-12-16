package com.aylanj123.ragdollsreforged.mixin;

import com.aylanj123.ragdollsreforged.Models;
import com.aylanj123.ragdollsreforged.Requests;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import dev.leo.sableplayerragdoll.mob.network.MobRagdollSpawnPacket;
import io.netty.handler.codec.CodecException;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.minecraft.nbt.NbtException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = MobRagdollSpawnPacket.class, remap = false)
public abstract class SpawnPacketMixin {
    @Unique private static final MobRagdollSpawnPacket SKIPPED_RAGDOLL = new MobRagdollSpawnPacket(-1, "", 0, List.of());
    // One normal and four vertices with position and UV coordinates.
    @Unique private static final int QUAD_BYTES = (3 + 4 * 5) * Float.BYTES;

    // Sable writes every name and quad but stops reading at the limit. Keep the first entries
    // and consume the rest before the next field starts.
    @Redirect(method = "decode", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(II)I", ordinal = 1))
    private static int countNames(int count, int limit, @Share("names") LocalIntRef extra) {
        int kept = Math.min(count, limit);
        extra.set(count - kept);
        return kept;
    }

    @Inject(method = "decode", at = @At(value = "INVOKE", ordinal = 3,
            target = "Lnet/minecraft/network/RegistryFriendlyByteBuf;readUtf(I)Ljava/lang/String;"))
    private static void beforeTexture(RegistryFriendlyByteBuf buffer, CallbackInfoReturnable<MobRagdollSpawnPacket> callback,
                                      @Share("names") LocalIntRef extra) {
        for (int i = extra.get(); i > 0; i--) buffer.readUtf(128);
    }

    @Redirect(method = "decode", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(II)I", ordinal = 2))
    private static int countQuads(int count, int limit, @Share("quads") LocalIntRef extra) {
        int kept = Math.min(count, limit);
        extra.set(count - kept);
        return kept;
    }

    @Inject(method = "decode", at = @At(value = "NEW",
            target = "Ldev/leo/sableplayerragdoll/mob/network/MobRagdollSpawnPacket$Part;"))
    private static void finishPart(RegistryFriendlyByteBuf buffer, CallbackInfoReturnable<MobRagdollSpawnPacket> callback,
                                   @Share("quads") LocalIntRef extra) {
        if (extra.get() > buffer.readableBytes() / QUAD_BYTES) throw new DecoderException("Incomplete ragdoll model");
        buffer.skipBytes(extra.get() * QUAD_BYTES);
    }

    @WrapMethod(method = "decode")
    private static MobRagdollSpawnPacket readModel(RegistryFriendlyByteBuf buffer, Operation<MobRagdollSpawnPacket> original) {
        try {
            MobRagdollSpawnPacket packet = original.call(buffer);
            if (!buffer.isReadable()) return packet;
        } catch (IndexOutOfBoundsException | CodecException | NbtException | IllegalArgumentException ignored) {
            // A bad body part invalidates this model. Leave the mob available for another client's reply.
        }
        buffer.skipBytes(buffer.readableBytes());
        return SKIPPED_RAGDOLL;
    }

    @WrapMethod(method = "encode")
    private static void writeModel(RegistryFriendlyByteBuf buffer, MobRagdollSpawnPacket packet, Operation<Void> original) {
        int start = buffer.writerIndex();
        MobRagdollSpawnPacket bounded = Models.prepare(packet);
        try {
            original.call(buffer, bounded);
            if (buffer.writerIndex() - start <= 32000) return;
            // An unusually detailed skin or variant can still exceed the serverbound size limit.
            buffer.writerIndex(start);
            original.call(buffer, Models.simplify(bounded, 6));
        } catch (EncoderException | NbtException ignored) {
            // A custom part name or variant can also exceed an individual field limit.
            buffer.writerIndex(start);
            original.call(buffer, SKIPPED_RAGDOLL);
        }
    }

    // This callback runs on the game thread after NeoForge schedules the packet.
    @WrapMethod(method = "lambda$handle$3")
    private static void receive(IPayloadContext context, MobRagdollSpawnPacket packet, Operation<Void> original) {
        if (packet == SKIPPED_RAGDOLL || !(context.player() instanceof ServerPlayer player)) return;
        Requests.receive(player, packet, model -> original.call(context, model));
    }
}
