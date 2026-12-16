package com.aylanj123.ragdollsreforged;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class Limits {
    private static final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
    static final Limits player = new Limits("perPlayer", 1);
    static final Limits global = new Limits("global", 16);

    final ModConfigSpec.IntValue active, nearby, starts, parts, explosion, pending;

    private Limits(String section, int scale) {
        builder.comment(scale == 1 ? "Charged to the player responsible, or the nearest observer if unknown."
                : "Shared across all players and dimensions. Set independently of per-player limits.").push(section);
        active = limit("activeMobs", 12 * scale, "Simultaneous mob ragdolls. Players use a separate system.");
        nearby = limit("nearbyMobs", 15 * scale, "Active and requested mobs within one chunk of the new request, including diagonals.");
        starts = limit("startsPerTick", 6 * scale, "New bodies per server tick. Extra replies wait for the next tick.");
        parts = limit("partsPerTick", 48 * scale, "Physics parts assembled per tick. Large models can use simplified geometry.");
        explosion = limit("mobsPerExplosion", 12 * scale, "Additional mobs still take normal damage and knockback.");
        pending = limit("pendingRequests", 48 * scale, "Maximum number waiting for a model or a free tick.");
        builder.pop();
    }

    private static ModConfigSpec.IntValue limit(String key, int value, String comment) {
        return builder.comment(comment).defineInRange(key, value, 1, 65536);
    }

    static final ModConfigSpec.IntValue timeout = builder.comment("Wait up to 40 ticks (2 seconds) for a model. Ask one other viewer halfway through.")
            .defineInRange("modelTimeoutTicks", 40, 4, 40);
    static final ModConfigSpec.IntValue slowTick = builder.comment("Halve new work above this average tick length in milliseconds. Zero disables throttling.")
            .defineInRange("slowTickMillis", 65, 0, 1000);
    static final ModConfigSpec.IntValue lifetime = builder.comment("Lifetime in ticks for decorative mobs requested without a duration. Zero keeps them permanent.")
            .defineInRange("defaultMoblessLifetime", 1200, 0, 72000);
    static final ModConfigSpec.BooleanValue simplify = builder.comment("Use fewer parts for complex models that exceed the configured budget.")
            .define("simplifyModels", true);
    public static final ModConfigSpec.BooleanValue debug = builder.comment("Log a summary of skipped and simplified models once per minute.")
            .define("diagnostics", false);
    private static final ModConfigSpec spec = builder.build();

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, spec, "sable-ragdoll-limits-server.toml");
    }
}
