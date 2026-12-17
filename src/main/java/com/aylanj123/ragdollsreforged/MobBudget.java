package com.aylanj123.ragdollsreforged;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class MobBudget {
    record Slot(ServerLevel level, ChunkPos area, UUID player) {
        Slot(LivingEntity entity, UUID owner) {
            this((ServerLevel) entity.level(), entity.chunkPosition(), owner);
        }

        boolean nearby(Slot other) {
            return level == other.level && area.getChessboardDistance(other.area) <= 1;
        }
    }

    private static final Map<UUID, Slot> active = new HashMap<>();
    private static final Map<UUID, Slot> assemblingCorpses = new HashMap<>();
    private static final Map<UUID, Work> players = new HashMap<>();
    private static final Work server = new Work();
    private static int tick;
    private static int divisor = 1;
    private static UUID cause;
    private static Blast explosion;

    private static class Work {
        int starts, parts;

        void add(int cost) {
            starts++;
            parts += cost;
        }

        boolean fits(Limits limit, int cost) {
            return starts < scaled(limit.starts.get()) && parts + cost <= scaled(limit.parts.get());
        }
    }

    private static class Blast {
        final Map<UUID, Integer> hits = new HashMap<>();
        int total;
    }

    // A second explosion can fire while the first one is still resolving.
    public static void withSource(ServerPlayer player, Runnable action) {
        UUID previous = cause;
        cause = player == null ? null : player.getUUID();
        try {
            action.run();
        } finally {
            cause = previous;
        }
    }

    public static void inExplosion(Runnable action) {
        Blast previous = explosion;
        explosion = new Blast();
        try {
            action.run();
        } finally {
            explosion = previous;
        }
    }

    static UUID owner(LivingEntity entity, ServerPlayer viewer) {
        if (cause != null) return cause;
        if (explosion != null) return viewer.getUUID();
        if (entity.getLastDamageSource() != null && entity.getLastDamageSource().getEntity() instanceof ServerPlayer attacker)
            return attacker.getUUID();
        return viewer.getUUID();
    }

    public static boolean explosionFull() {
        return active.size() >= Limits.global.active.get() || explosion != null
                && (explosion.total >= Limits.global.explosion.get()
                || cause != null && explosion.hits.getOrDefault(cause, 0) >= Limits.player.explosion.get());
    }

    static boolean accepts(Slot slot, boolean corpse, Iterable<Requests> waiting) {
        if (explosion != null && (explosion.total >= Limits.global.explosion.get()
                || explosion.hits.getOrDefault(slot.player, 0) >= Limits.player.explosion.get())) return false;
        int own = 0, area = 0, personalArea = 0, requests = 0;
        if (!corpse) {
            if (active.size() >= Limits.global.active.get()) return false;
            for (Slot other : active.values()) {
                boolean same = slot.player.equals(other.player);
                if (same && ++own >= Limits.player.active.get()) return false;
                if (slot.nearby(other)) {
                    area++;
                    if (same) personalArea++;
                }
            }
        }
        int deaths = 0, personalDeaths = 0;
        for (Requests request : waiting) {
            Slot other = request.slot;
            boolean same = slot.player.equals(other.player);
            if (same && ++requests >= Limits.player.pending.get()) return false;
            // A mass kill should never queue a whole herd just to replace the same six bodies.
            if (request.corpse) {
                if (corpse && ++deaths >= Limits.global.corpses.get()) return false;
                if (corpse && same && ++personalDeaths >= Limits.player.corpses.get()) return false;
            } else if (!corpse && slot.nearby(other)) {
                area++;
                if (same) personalArea++;
            }
        }
        return area < Limits.global.nearby.get() && personalArea < Limits.player.nearby.get();
    }

    static void accepted(UUID player) {
        if (explosion == null) return;
        explosion.total++;
        explosion.hits.merge(player, 1, Integer::sum);
    }

    static void refresh(ServerLevel level) {
        int now = level.getServer().getTickCount();
        if (tick == now) return;
        tick = now;
        players.clear();
        server.starts = server.parts = 0;
        int threshold = Limits.slowTick.get();
        divisor = threshold > 0 && level.getServer().getAverageTickTimeNanos() > threshold * 1_000_000L ? 2 : 1;
    }

    private static int scaled(int value) {
        return Math.max(1, value / divisor);
    }

    static int maxParts() {
        return scaled(Math.min(Limits.player.parts.get(), Limits.global.parts.get()));
    }

    static boolean fits(Slot slot, int cost, boolean corpse) {
        if (cost < 1 || cost > maxParts()) return false;
        if (!server.fits(Limits.global, cost)) return false;
        Work work = players.get(slot.player);
        if (work != null && !work.fits(Limits.player, cost)) return false;
        if (corpse) return true;
        if (active.size() >= Limits.global.active.get()) return false;
        int count = 0;
        for (Slot mob : active.values()) {
            if (mob.player.equals(slot.player) && ++count >= Limits.player.active.get()) return false;
        }
        return true;
    }

    static void start(UUID session, Slot slot, int cost, boolean corpse) {
        if (corpse) assemblingCorpses.put(session, slot);
        else active.put(session, slot);
        server.add(cost);
        players.computeIfAbsent(slot.player, ignored -> new Work()).add(cost);
    }

    public static void retainCorpse(UUID session, LivingEntity mob, BlockPos anchor) {
        Slot slot = active.remove(session);
        if (slot == null) slot = assemblingCorpses.remove(session);
        if (slot != null) Corpses.keep(session, slot, mob, anchor);
    }

    public static void release(UUID session) {
        active.remove(session);
        assemblingCorpses.remove(session);
        Corpses.release(session);
    }

    static void clear() {
        active.clear();
        assemblingCorpses.clear();
        Corpses.clear();
        players.clear();
        server.starts = server.parts = 0;
        cause = null;
        explosion = null;
        tick = Integer.MIN_VALUE;
        divisor = 1;
    }
}
