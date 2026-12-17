package com.aylanj123.ragdollsreforged;

import com.aylanj123.ragdollsreforged.mixin.RequestMixin;
import com.mojang.logging.LogUtils;
import dev.leo.sableplayerragdoll.mob.MobRagdollAssembly;
import dev.leo.sableplayerragdoll.mob.network.MobRagdollLaunchRequestPacket;
import dev.leo.sableplayerragdoll.mob.network.MobRagdollSpawnPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

public final class Requests {
    private static final Map<UUID, Requests> waiting = new LinkedHashMap<>();
    final MobBudget.Slot slot;
    boolean corpse;
    private final int requested;
    private final long sentAt = System.nanoTime();
    private ServerPlayer viewer;
    private boolean retried;
    private MobRagdollSpawnPacket model;
    private Consumer<MobRagdollSpawnPacket> assemble;
    private static int skipped, simplified;

    public static int defaultLifetime() {
        return Limits.lifetime.get();
    }

    private Requests(MobBudget.Slot slot, ServerPlayer player, boolean corpse) {
        this.slot = slot;
        this.corpse = corpse;
        viewer = player;
        requested = slot.level().getServer().getTickCount();
    }

    private boolean expired() {
        int timeout = Limits.timeout.get();
        return slot.level().getServer().getTickCount() - requested >= timeout
                || System.nanoTime() - sentAt >= timeout * 50_000_000L;
    }

    private static ServerPlayer closest(ServerLevel level, LivingEntity mob, ServerPlayer exclude) {
        ServerPlayer closest = null;
        for (ServerPlayer player : level.getChunkSource().chunkMap.getPlayersWatching(mob)) {
            if (player == exclude || player.hasDisconnected()) continue;
            if (closest == null || player.distanceToSqr(mob) < closest.distanceToSqr(mob)) closest = player;
        }
        return closest;
    }

    public static boolean reserve(ServerLevel level, LivingEntity mob) {
        if (waiting.containsKey(mob.getUUID())) return false;
        MobBudget.refresh(level);
        boolean corpse = mob.isDeadOrDying();
        if (MobBudget.overloaded() || waiting.size() >= Limits.global.pending.get() || (!corpse && MobBudget.explosionFull())) {
            skipped++;
            return false;
        }
        ServerPlayer player = closest(level, mob, null);
        if (player == null) return false;
        UUID owner = MobBudget.owner(mob, player);
        MobBudget.Slot slot = new MobBudget.Slot(mob, owner);
        if (!MobBudget.accepts(slot, corpse, waiting.values())) {
            skipped++;
            return false;
        }
        waiting.put(mob.getUUID(), new Requests(slot, player, corpse));
        MobBudget.accepted(owner);
        return true;
    }

    public static void send(UUID id, MobRagdollLaunchRequestPacket packet) {
        Requests request = waiting.get(id);
        if (request != null) PacketDistributor.sendToPlayer(request.viewer, packet);
    }

    public static void receive(ServerPlayer player, MobRagdollSpawnPacket packet, Consumer<MobRagdollSpawnPacket> apply) {
        if (!(player.serverLevel().getEntity(packet.entityId()) instanceof LivingEntity mob)) return;
        Requests request = waiting.get(mob.getUUID());
        if (request == null || request.viewer != player || request.slot.level() != player.serverLevel()
                || request.model != null || !MobRagdollAssembly.hasPendingLaunch(mob.getUUID())) return;
        if (request.expired()) {
            cancel(mob.getUUID());
            skipped++;
            return;
        }
        if (!Models.valid(mob, packet)) {
            skipped++;
            return;
        }
        request.model = packet;
        request.assemble = apply;
        request.corpse = mob.isDeadOrDying();
        if (!request.corpse) request.process(mob);
    }

    private void process(LivingEntity mob) {
        MobBudget.refresh(slot.level());
        if (expired() || MobBudget.overloaded()) {
            cancel(mob.getUUID());
            skipped++;
            return;
        }
        if (model.parts().size() > MobBudget.maxParts()) {
            if (!Limits.simplify.get()) {
                cancel(mob.getUUID());
                return;
            }
            model = Models.simplify(model, MobBudget.maxParts());
            simplified++;
        }
        if (!MobBudget.fits(slot, model.parts().size(), corpse)) return;
        try {
            assemble.accept(model);
        } finally {
            cancel(mob.getUUID());
        }
    }

    private static void cancel(UUID id) {
        waiting.remove(id);
        RequestMixin.pending().remove(id);
        RequestMixin.bodyYaw().remove(id);
    }

    public static boolean start(ServerLevel level, LivingEntity mob, int parts, UUID session) {
        boolean corpse = mob.isDeadOrDying();
        Requests job = waiting.get(mob.getUUID());
        MobBudget.Slot slot;
        if (job != null) {
            if (level != job.slot.level() || job.expired()) return false;
            slot = new MobBudget.Slot(mob, job.slot.player());
        } else {
            // Add-ons can supply a model directly without asking a client.
            ServerPlayer player = closest(level, mob, null);
            if (player == null) return false;
            slot = new MobBudget.Slot(mob, MobBudget.owner(mob, player));
            if (!MobBudget.accepts(slot, corpse, waiting.values())) return false;
        }
        MobBudget.refresh(level);
        if (!MobBudget.fits(slot, parts, corpse)) return false;
        if (job == null) MobBudget.accepted(slot.player());
        MobBudget.start(session, slot, parts, corpse);
        return true;
    }

    public static void tick(ServerLevel level) {
        MobBudget.refresh(level);
        MobBudget.recover(level);
        int tick = level.getServer().getTickCount();
        if (level == level.getServer().overworld() && tick % 1200 == 0) {
            if (Limits.debug.get() && (skipped != 0 || simplified != 0))
                LogUtils.getLogger().info("Mob ragdolls skipped {}, simplified {}", skipped, simplified);
            skipped = simplified = 0;
        }
        if (waiting.isEmpty()) return;
        int timeout = Limits.timeout.get();
        var deaths = new ArrayList<LivingEntity>();
        // Applying a model may trigger another launch during assembly.
        for (UUID id : new ArrayList<>(waiting.keySet())) {
            Requests request = waiting.get(id);
            if (request == null || request.slot.level() != level) continue;
            int age = tick - request.requested;
            if (request.expired() || MobBudget.overloaded() || !MobRagdollAssembly.hasPendingLaunch(id)
                    || !(level.getEntity(id) instanceof LivingEntity mob)) {
                cancel(id);
                skipped++;
                continue;
            }
            request.corpse = mob.isDeadOrDying();
            boolean gone = request.viewer.hasDisconnected() || request.viewer.level() != level;
            if (request.model != null && !gone && request.model.entityId() == mob.getId()) {
                if (request.corpse) deaths.add(mob);
                else request.process(mob);
            } else if (!request.retried && (gone || age >= timeout / 2)) {
                request.retried = true;
                ServerPlayer next = closest(level, mob, request.viewer);
                if (next == null) continue;
                request.viewer = next;
                request.model = null;
                request.assemble = null;
                send(id, new MobRagdollLaunchRequestPacket(mob.getId(), !mob.isAlive()));
            }
        }
        // Only spend the remaining part and start budgets on bodies after live reactions.
        for (LivingEntity mob : deaths) {
            Requests request = waiting.get(mob.getUUID());
            if (request != null && !mob.isRemoved() && MobRagdollAssembly.hasPendingLaunch(mob.getUUID()))
                request.process(mob);
        }
    }

    public static void reset() {
        waiting.clear();
        MobBudget.clear();
        skipped = simplified = 0;
    }
}
