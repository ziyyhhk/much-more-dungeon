package com.nightbeam.muchmoredungeons.world;

import com.nightbeam.muchmoredungeons.MuchMoreDungeons;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.Identifier;

/**
 * Boss fights for the guardians: a boss bar, a one-time stat boost, slow regeneration, a themed aura and an
 * arrow volley. Everything is tick-budgeted (bars every {@link #BAR_INTERVAL} ticks) so a dungeon full of
 * guardians costs almost no server time.
 */
public final class GuardianBosses {
    private static final double BAR_RANGE = 48.0;
    private static final double POWER_RANGE = 10.0;
    private static final double SHOT_RANGE = 16.0;
    private static final int BAR_INTERVAL = 5;
    private static final int POWER_INTERVAL = 40;
    private static final int SHOT_INTERVAL = 80;
    private static final int HEAL_INTERVAL = 100;
    private static final String BUFFED_TAG = Guardians.TAG + ".buffed";
    private static final Map<UUID, Fight> FIGHTS = new HashMap<>();

    private record Power(Holder<MobEffect> effect, int duration, int amplifier, boolean self, boolean ignite,
                         BossBarColor color) {
    }

    private static final Map<String, Power> POWERS = Map.ofEntries(
            Map.entry("outdoor_villa", new Power(MobEffects.SPEED, 100, 1, true, false, BossBarColor.YELLOW)),
            Map.entry("tower_dungeon", new Power(MobEffects.BLINDNESS, 60, 0, false, false, BossBarColor.YELLOW)),
            Map.entry("dungeon_t2", new Power(MobEffects.STRENGTH, 100, 1, true, false, BossBarColor.RED)),
            Map.entry("soulfire_crypt", new Power(MobEffects.WEAKNESS, 80, 0, false, true, BossBarColor.PURPLE)),
            Map.entry("catacombs", new Power(MobEffects.WITHER, 60, 0, false, false, BossBarColor.RED)),
            Map.entry("deepslate_halls", new Power(MobEffects.DARKNESS, 100, 0, false, false, BossBarColor.PURPLE)),
            Map.entry("frost_vaults", new Power(MobEffects.SLOWNESS, 60, 1, false, false, BossBarColor.RED)),
            Map.entry("nether_bastille", new Power(MobEffects.WEAKNESS, 80, 0, false, true, BossBarColor.PURPLE)),
            Map.entry("overgrown_warrens", new Power(MobEffects.POISON, 60, 0, false, false, BossBarColor.RED)),
            Map.entry("sandstone_tomb", new Power(MobEffects.HUNGER, 100, 0, false, false, BossBarColor.RED)));

    private GuardianBosses() {
    }

    private static final class Fight {
        private final ServerBossEvent bar;
        private final ServerLevel level;
        private final String id;

        private Fight(ServerBossEvent bar, ServerLevel level, String id) {
            this.bar = bar;
            this.level = level;
            this.id = id;
        }
    }

    /** Called for every entity that joins a level: buffs a guardian once and starts its boss fight. */
    public static void onEntityLoad(net.minecraft.world.entity.Entity entity) {
        if (!(entity instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) {
            return;
        }
        String id = guardianId(mob);
        if (id == null) {
            return;
        }
        strengthen(mob);
        if (FIGHTS.containsKey(mob.getUUID())) {
            return;
        }
        Power power = POWERS.get(id);
        ServerBossEvent bar = new ServerBossEvent(mob.getUUID(), mob.getName(),
                power == null ? BossBarColor.RED : power.color(), BossBarOverlay.PROGRESS);
        bar.setDarkenScreen(true);
        bar.setProgress(health(mob));
        FIGHTS.put(mob.getUUID(), new Fight(bar, level, id));
    }

    /** Every server tick: bars, regeneration, auras and volleys for the active guardians. */
    public static void tick() {
        if (FIGHTS.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Fight>> entries = FIGHTS.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<UUID, Fight> entry = entries.next();
            Fight fight = entry.getValue();
            if (!(fight.level.getEntity(entry.getKey()) instanceof LivingEntity mob) || !mob.isAlive()) {
                fight.bar.removeAllPlayers();
                entries.remove();
                continue;
            }
            int age = mob.tickCount;
            if (age % BAR_INTERVAL == 0) {
                fight.bar.setProgress(health(mob));
                for (ServerPlayer player : fight.level.players()) {
                    if (player.distanceToSqr(mob) <= BAR_RANGE * BAR_RANGE) {
                        fight.bar.addPlayer(player);
                    } else {
                        fight.bar.removePlayer(player);
                    }
                }
            }
            if (age % POWER_INTERVAL == 0) {
                guard("power of " + fight.id, () -> apply(mob, fight.level, POWERS.get(fight.id)));
            }
            if (age % SHOT_INTERVAL == 0) {
                guard("volley of " + fight.id, () -> volley(mob, fight.level));
            }
            if (age % HEAL_INTERVAL == 0 && mob.getHealth() < mob.getMaxHealth()) {
                mob.heal(2.0F);
            }
        }
    }

    /** Stops every fight, e.g. when the server shuts down. */
    public static void clear() {
        FIGHTS.values().forEach(fight -> fight.bar.removeAllPlayers());
        FIGHTS.clear();
    }

    /** One-time boost: tougher body and a bigger health pool, marked by a tag so reloading a chunk cannot stack it. */
    private static void strengthen(Mob mob) {
        if (mob.entityTags().contains(BUFFED_TAG)) {
            return;
        }
        mob.addTag(BUFFED_TAG);
        AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            float before = (float) health.getValue();
            AttributeModifier modifier = new AttributeModifier(
                    Identifier.fromNamespaceAndPath("muchmoredungeons", "boss_health"), 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            if (!health.hasModifier(modifier.id())) {
                health.addPermanentModifier(modifier);
            }
            mob.heal((float) health.getValue() - before);
        }
        AttributeInstance attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) {
            attack.addPermanentModifier(new AttributeModifier(
                    Identifier.fromNamespaceAndPath("muchmoredungeons", "boss_attack"), 2.0, AttributeModifier.Operation.ADD_VALUE));
        }
        AttributeInstance armor = mob.getAttribute(Attributes.ARMOR);
        if (armor != null) {
            armor.addPermanentModifier(new AttributeModifier(
                    Identifier.fromNamespaceAndPath("muchmoredungeons", "boss_armor"), 4.0, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    private static float health(LivingEntity mob) {
        return Math.max(0.0F, Math.min(1.0F, mob.getHealth() / mob.getMaxHealth()));
    }

    /** Fires an arrow at the closest player in range. */
    private static void volley(LivingEntity mob, ServerLevel level) {
        ServerPlayer target = null;
        double closest = SHOT_RANGE * SHOT_RANGE;
        for (ServerPlayer player : level.players()) {
            if (player.isCreative() || player.isSpectator()) {
                continue;
            }
            double distance = player.distanceToSqr(mob);
            if (distance <= closest) {
                closest = distance;
                target = player;
            }
        }
        if (target == null) {
            return;
        }
        ItemStack weapon = mob.getMainHandItem();
        Arrow arrow = new Arrow(level, mob, new ItemStack(Items.ARROW),
                weapon.isEmpty() ? new ItemStack(Items.BOW) : weapon);
        arrow.setPos(mob.getX(), mob.getEyeY() - 0.1, mob.getZ());
        Vec3 direction = target.getEyePosition().subtract(arrow.position()).normalize();
        arrow.shoot(direction.x, direction.y, direction.z, 1.8F, 3.0F);
        arrow.setBaseDamageFromMob(1.0F);
        level.addFreshEntity(arrow);
    }

    private static void apply(LivingEntity mob, ServerLevel level, Power power) {
        if (power == null) {
            return;
        }
        if (power.self()) {
            mob.addEffect(new MobEffectInstance(power.effect(), power.duration(), power.amplifier(), false, true, true));
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(mob) > POWER_RANGE * POWER_RANGE || player.isCreative() || player.isSpectator()) {
                continue;
            }
            player.addEffect(new MobEffectInstance(power.effect(), power.duration(), power.amplifier(), false, true, true));
            if (power.ignite()) {
                player.igniteForSeconds(3.0F);
            }
        }
    }

    /** Runs one boss action; a broken power must never take the server down. */
    private static void guard(String what, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            MuchMoreDungeons.LOG.warn("Guardian {} failed", what, e);
        }
    }

    /** The dungeon id of a guardian, from its {@code muchmoredungeons.guardian.<id>} tag, or null when not a guardian. */
    private static String guardianId(net.minecraft.world.entity.Entity entity) {
        String prefix = Guardians.TAG + ".";
        for (String tag : entity.entityTags()) {
            if (tag.startsWith(prefix)) {
                return tag.substring(prefix.length());
            }
        }
        return null;
    }
}
