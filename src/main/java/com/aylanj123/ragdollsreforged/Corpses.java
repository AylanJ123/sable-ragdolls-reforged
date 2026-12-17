package com.aylanj123.ragdollsreforged;

import dev.leo.sableplayerragdoll.api.RagdollAPI;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class Corpses {
    private record Body(MobBudget.Slot slot, UUID source, BlockPos anchor, Vec3 deathPosition) {
        int distance() {
            var level = slot.level();
            Vec3 position = anchor == null ? deathPosition : Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(anchor));
            double nearest = Double.POSITIVE_INFINITY;
            for (var player : level.players()) {
                if (!player.isSpectator()) nearest = Math.min(nearest, player.distanceToSqr(position));
            }
            return (int) Math.sqrt(nearest);
        }
    }

    private static final Map<UUID, Body> bodies = new LinkedHashMap<>();
    private static Map<UUID, ?> addon;

    public static void trackDeaths(Map<UUID, ?> registry) {
        addon = registry;
    }

    static void keep(UUID session, MobBudget.Slot slot, LivingEntity mob, BlockPos anchor) {
        int count = 0;
        for (Body body : bodies.values()) {
            if (body.slot.player().equals(slot.player())) count++;
        }
        while (count-- >= Limits.player.corpses.get()) evict(slot.player());
        while (bodies.size() >= Limits.global.corpses.get()) evict(null);
        bodies.put(session, new Body(slot, mob.getUUID(), anchor, mob.position()));
    }

    private static void evict(UUID owner) {
        UUID remove = null;
        int farthest = -1;
        // Insertion order keeps the oldest candidate when distances round to the same block.
        for (var entry : bodies.entrySet()) {
            Body body = entry.getValue();
            if (owner != null && !body.slot.player().equals(owner)) continue;
            int distance = body.distance();
            if (distance > farthest) {
                farthest = distance;
                remove = entry.getKey();
            }
        }
        Body body = bodies.remove(remove);
        if (addon != null) addon.remove(body.source);
        RagdollAPI.removeMobRagdoll(body.slot.level(), remove, false);
    }

    static void release(UUID session) {
        bodies.remove(session);
    }

    static void clear() {
        bodies.clear();
        addon = null;
    }
}
