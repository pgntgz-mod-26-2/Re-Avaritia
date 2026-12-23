package committee.nova.mods.avaritia.init.handler;

import committee.nova.mods.avaritia.Const;
import committee.nova.mods.avaritia.init.registry.ModDamageTypes;
import committee.nova.mods.avaritia.init.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FrostedIceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import java.util.List;
import java.util.WeakHashMap;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * 中子战马铠（无尽马铠）的专属机制：
 * <ul>
 *   <li>免疫除 /kill 与虚空外的所有伤害（包含普通伤害、摔落伤害与无尽伤害）；</li>
 *   <li>致命保护：非 /kill 伤害无法击杀穿戴中子战马铠的马；</li>
 *   <li>冰霜行者 X：行进或踏水时在马蹄周围半径 4 格内将水面冻结为霜冰；</li>
 *   <li>属性强化：生命上限 +40、移速 +0.12、跳跃力 +0.25、跨步高度 +1.0，并持续回复生命。</li>
 * </ul>
 */
@EventBusSubscriber(modid = Const.MOD_ID)
public final class NeutronHorseArmorHandler {
    private static final int SYNC_INTERVAL = 5;
    private static final int FROST_RADIUS = 5;
    private static final double CRUSH_MIN_SPEED = 0.14D;
    private static final float CRUSH_BASE_DAMAGE = 24.0F;
    private static final double CRUSH_SPEED_DAMAGE_SCALE = 110.0D;
    private static final float CRUSH_MAX_DAMAGE = 120.0F;
    private static final int CRUSH_COOLDOWN_TICKS = 8;

    private static final WeakHashMap<LivingEntity, Long> CRUSH_COOLDOWNS = new WeakHashMap<>();

    private static final Identifier HEALTH_MOD_ID = Const.rl("neutron_horse_armor_health");
    private static final Identifier SPEED_MOD_ID = Const.rl("neutron_horse_armor_speed");
    private static final Identifier JUMP_MOD_ID = Const.rl("neutron_horse_armor_jump");
    private static final Identifier STEP_MOD_ID = Const.rl("neutron_horse_armor_step");
    private static final Identifier KB_MOD_ID = Const.rl("neutron_horse_armor_knockback_resistance");

    private NeutronHorseArmorHandler() {
    }

    private static boolean isVoidOrCommandKill(DamageSource source) {
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !source.is(ModDamageTypes.INFINITY);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || !isArmoredHorse(victim)) {
            return;
        }
        DamageSource source = event.getSource();
        if (isVoidOrCommandKill(source)) {
            return;
        }
        event.setCanceled(true);
        if (victim.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ENCHANT, victim.getX(), victim.getY() + 1.0D, victim.getZ(), 6, 0.4D, 0.4D, 0.4D, 0.02D);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPreDamage(LivingDamageEvent.Pre event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || !isArmoredHorse(victim)) {
            return;
        }
        if (isVoidOrCommandKill(event.getSource())) {
            return;
        }
        event.setNewDamage(0.0F);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || !isArmoredHorse(victim)) {
            return;
        }
        if (isVoidOrCommandKill(event.getSource())) {
            return;
        }
        event.setCanceled(true);
        victim.setHealth(victim.getMaxHealth());
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof AbstractHorse horse) || horse.level().isClientSide()) {
            return;
        }
        boolean armored = isArmoredHorse(horse);
        if (horse.tickCount % SYNC_INTERVAL == 0) {
            syncModifiers(horse, armored);
            if (armored) {
                if (horse.getHealth() < horse.getMaxHealth()) {
                    horse.heal(8.0F);
                }
                horse.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 40, 0, true, false));
                horse.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 40, 0, true, false));
                if (horse.getControllingPassenger() instanceof LivingEntity rider) {
                    rider.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 40, 0, true, false));
                    rider.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 40, 1, true, false));
                    rider.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 1, true, false));
                }
            }
        }
        if (armored && (horse.onGround() || horse.isInWater()) && horse.level() instanceof ServerLevel level) {
            applyFrostWalker(level, horse);
        }
        if (armored && horse.level() instanceof ServerLevel level) {
            applyRammingDamage(level, horse);
        }
    }

    private static void applyRammingDamage(ServerLevel level, AbstractHorse horse) {
        Vec3 movement = horse.getDeltaMovement();
        double horizSpeed = Math.hypot(movement.x, movement.z);
        double distSpeed = Math.hypot(horse.getX() - horse.xo, horse.getZ() - horse.zo);
        double speed = Math.max(horizSpeed, distSpeed);
        if (speed < CRUSH_MIN_SPEED) {
            return;
        }

        LivingEntity rider = horse.getControllingPassenger() instanceof LivingEntity living ? living : null;
        AABB hitBox = horse.getBoundingBox().inflate(0.9D, 0.35D, 0.9D);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, hitBox, entity -> {
            if (!entity.isAlive() || entity == horse || entity == rider || horse.hasPassenger(entity)) {
                return false;
            }
            if (entity instanceof Player p && (p.isCreative() || p.isSpectator())) {
                return false;
            }
            if (rider != null && entity instanceof TamableAnimal tamable && tamable.isOwnedBy(rider)) {
                return false;
            }
            return true;
        });
        if (targets.isEmpty()) {
            return;
        }

        long now = level.getGameTime();
        float damage = Math.min(CRUSH_MAX_DAMAGE, CRUSH_BASE_DAMAGE + (float) (speed * CRUSH_SPEED_DAMAGE_SCALE));
        DamageSource source = rider != null
                ? horse.damageSources().mobAttack(rider)
                : horse.damageSources().mobAttack(horse);
        Vec3 dir = speed > 1.0E-4D
                ? new Vec3(horse.getX() - horse.xo, 0.0D, horse.getZ() - horse.zo).normalize()
                : horse.getLookAngle().multiply(1.0D, 0.0D, 1.0D).normalize();

        boolean hitAny = false;
        for (LivingEntity target : targets) {
            Long lastTick = CRUSH_COOLDOWNS.get(target);
            if (lastTick != null && now - lastTick >= 0 && now - lastTick < CRUSH_COOLDOWN_TICKS) {
                continue;
            }
            CRUSH_COOLDOWNS.put(target, now);
            if (target.hurtServer(level, source, damage)) {
                hitAny = true;
                double knock = Math.min(2.4D, 1.1D + speed * 2.5D);
                target.push(dir.x * knock, 0.45D + Math.min(0.45D, speed * 0.6D), dir.z * knock);
                target.hurtMarked = true;
                level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(), 10, 0.35D, 0.3D, 0.35D, 0.2D);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + 0.6D, target.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
        if (hitAny) {
            float pitch = (float) Mth.clamp(0.8D + speed * 0.8D, 0.8D, 1.4D);
            level.playSound(null, horse.getX(), horse.getY(), horse.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.NEUTRAL, 1.2F, pitch);
            level.playSound(null, horse.getX(), horse.getY(), horse.getZ(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.45F, 1.3F);
        }
    }

    private static void applyFrostWalker(ServerLevel level, AbstractHorse horse) {
        BlockPos center = horse.blockPosition();
        BlockState frostedIce = Blocks.FROSTED_ICE.defaultBlockState();
        BlockPos.MutableBlockPos abovePos = new BlockPos.MutableBlockPos();
        for (BlockPos pos : BlockPos.betweenClosed(
                center.offset(-FROST_RADIUS, -1, -FROST_RADIUS),
                center.offset(FROST_RADIUS, -1, FROST_RADIUS))) {
            if (!pos.closerToCenterThan(horse.position(), FROST_RADIUS)) {
                continue;
            }
            abovePos.set(pos.getX(), pos.getY() + 1, pos.getZ());
            if (!level.getBlockState(abovePos).isAir()) {
                continue;
            }
            if (level.getBlockState(pos) == FrostedIceBlock.meltsInto()
                    && frostedIce.canSurvive(level, pos)
                    && level.isUnobstructed(frostedIce, pos, CollisionContext.empty())) {
                level.setBlockAndUpdate(pos, frostedIce);
                level.scheduleTick(pos, Blocks.FROSTED_ICE, Mth.nextInt(horse.getRandom(), 60, 120));
            }
        }
    }

    private static void syncModifiers(AbstractHorse horse, boolean armored) {
        syncModifier(horse.getAttribute(Attributes.MAX_HEALTH), HEALTH_MOD_ID, 100.0D, armored, true, horse);
        syncModifier(horse.getAttribute(Attributes.MOVEMENT_SPEED), SPEED_MOD_ID, 0.18D, armored, false, horse);
        syncModifier(horse.getAttribute(Attributes.JUMP_STRENGTH), JUMP_MOD_ID, 0.40D, armored, false, horse);
        syncModifier(horse.getAttribute(Attributes.STEP_HEIGHT), STEP_MOD_ID, 1.5D, armored, false, horse);
        syncModifier(horse.getAttribute(Attributes.KNOCKBACK_RESISTANCE), KB_MOD_ID, 1.0D, armored, false, horse);
    }

    private static void syncModifier(AttributeInstance instance, Identifier id, double amount, boolean active, boolean isHealth, AbstractHorse horse) {
        if (instance == null) {
            return;
        }
        if (active) {
            boolean first = instance.getModifier(id) == null;
            instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
            if (isHealth && first) {
                horse.setHealth(horse.getMaxHealth());
            }
        } else if (instance.removeModifier(id) && isHealth) {
            horse.setHealth(Math.min(horse.getHealth(), horse.getMaxHealth()));
        }
    }

    private static boolean isArmoredHorse(LivingEntity entity) {
        return entity instanceof AbstractHorse
                && entity.getItemBySlot(EquipmentSlot.BODY).is(ModItems.neutron_horse_armor.get());
    }
}
