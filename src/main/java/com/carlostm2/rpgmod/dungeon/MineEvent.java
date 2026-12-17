package com.carlostm2.rpgmod.dungeon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Mécaniques propres à la Mine abandonnée (donjon pilote) :
 * <ul>
 *   <li>Galerie du wagon (2e salle) : dégager l'aiguillage avec le levier, puis escorter le wagon de minerai jusqu'au
 *   bout des rails. Les araignées qui l'approchent le bloquent et l'abîment ; s'il casse, il repart du début.</li>
 *   <li>La Reine tisseuse tend une ligne de soie (sol marqué en rouge, son distinct) avant de charger le long des
 *   rails : on a une seconde et demie pour sortir de la ligne.</li>
 * </ul>
 */
final class MineEvent extends ZoneEvent {
	static final String ID = "mine_abandonnee";
	static final String WAGON_TAG = "rpgmod_wagon";
	static final int WAGON_ROOM = 1;
	private static final float WAGON_HP = 100;
	private static final DustParticleOptions RED = new DustParticleOptions(0xFF2020, 1.6f);

	enum State { BLOCKED, MOVING, DONE }

	State state = State.BLOCKED;
	private Entity wagon;
	private float hp = WAGON_HP;
	private double progress;
	private BlockPos lever;
	private final List<BlockPos> debris = new ArrayList<>();
	private ServerBossEvent bar;
	private int spawnCd = 40;
	private final List<Mob> raiders = new ArrayList<>();
	// Charge de la Reine
	private int chargeCd = 160, telegraph = -1, dash = -1;
	private double lineZ, dashX;
	private int dashDir;
	private final Set<UUID> hitThisDash = new HashSet<>();
	private final List<BlockPos> webs = new ArrayList<>();
	private int webLife;

	MineEvent(DungeonInstance d) {
		super(d);
	}

	static boolean applies(Dungeon def) {
		return ID.equals(def.id());
	}

	@Override
	boolean startRoom(int i) {
		if (i != WAGON_ROOM) return false;
		startWagonRoom();
		return true;
	}

	private int wz() {
		return d.cz(WAGON_ROOM);
	}

	private int bz() {
		return d.cz(d.def.rooms());
	}

	@Override
	boolean blocksGate() {
		return wagonActive();
	}

	private double startX() {
		return d.roomMinX(WAGON_ROOM) + 1.5;
	}

	private double endX() {
		return d.roomMinX(WAGON_ROOM) + d.sizeX(WAGON_ROOM) - 1.5;
	}

	@Override
	/** Pose les rails, les gravats sur l'aiguillage et le levier (pendant la construction). */
	void build(DungeonInstance.BlockSetter set) {
		int x0 = d.roomMinX(WAGON_ROOM);
		var rail = Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST);
		for (int x = x0; x < x0 + d.sizeX(WAGON_ROOM); x++) set.set(x, oy() + 1, wz(), rail);
		// Rails aussi dans la salle du boss : la Reine charge le long de ces lignes.
		int bx = d.roomMinX(d.def.rooms());
		int bcx = d.cx(d.def.rooms());
		for (int x = bcx - 10; x <= bcx + 10; x++)
			for (int z : new int[]{bz() - 6, bz(), bz() + 6}) set.set(x, oy() + 1, z, rail);
		int dx = x0 + 6;
		for (int z = wz() - 1; z <= wz() + 1; z++) {
			BlockPos p = new BlockPos(dx, oy() + 1, z);
			debris.add(p);
			set.set(dx, oy() + 1, z, z == wz() ? Blocks.COBWEB.defaultBlockState() : Blocks.GRAVEL.defaultBlockState());
			debris.add(p.above());
			set.set(dx, oy() + 2, z, Blocks.COBWEB.defaultBlockState());
		}
		lever = new BlockPos(x0 + 4, oy() + 1, wz() - 3);
		set.set(lever.getX(), lever.getY(), lever.getZ(), Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
		set.set(lever.getX(), lever.getY(), lever.getZ() - 1, Blocks.REDSTONE_LAMP.defaultBlockState());
	}

	/** Entrée dans la galerie du wagon : pas de vague classique, l'escorte remplace le combat. */
	void startWagonRoom() {
		spawnWagon(startX());
		for (ServerPlayer p : d.players()) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("⛏ Galerie du wagon : ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
					.append(Component.literal("l'aiguillage est bloqué. Actionne le levier près des gravats, puis protège le wagon jusqu'au bout des rails. "
							+ "Les araignées qui le touchent l'arrêtent et l'abîment.").withStyle(ChatFormatting.YELLOW)));
		}
		bar = new ServerBossEvent(UUID.randomUUID(), Component.literal("Wagon de minerai — aiguillage bloqué"), BossEvent.BossBarColor.YELLOW,
				BossEvent.BossBarOverlay.NOTCHED_10);
	}

	private void spawnWagon(double x) {
		if (wagon != null && !wagon.isRemoved()) wagon.discard();
		Entity w = EntityTypes.CHEST_MINECART.create(level(), EntitySpawnReason.TRIGGERED);
		if (w == null) w = EntityTypes.MINECART.create(level(), EntitySpawnReason.TRIGGERED);
		if (w == null) return;
		w.setPos(x, oy() + 1.0625, wz() + 0.5);
		w.addTag(WAGON_TAG);
		w.setYRot(90);
		level().addFreshEntity(w);
		wagon = w;
		progress = x;
	}

	boolean wagonActive() {
		return state != State.DONE && d.currentRoom() == WAGON_ROOM;
	}

	/** Chaque tick. */
	void tick() {
		if (d.currentRoom() == WAGON_ROOM && state != State.DONE) tickWagon();
		if (d.currentRoom() >= d.def.rooms() && d.boss() != null && d.boss().isAlive()) tickQueen(d.boss());
		if (webLife > 0 && --webLife == 0) clearWebs();
	}

	private void tickWagon() {
		List<ServerPlayer> ps = d.players();
		if (bar != null) for (ServerPlayer p : ps) if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
		if (wagon == null || wagon.isRemoved()) spawnWagon(progress);
		if (wagon == null) return;
		if (state == State.BLOCKED) {
			var st = level().getBlockState(lever);
			if (st.is(Blocks.LEVER) && st.getValue(LeverBlock.POWERED)) {
				for (BlockPos p : debris) level().setBlock(p, Blocks.AIR.defaultBlockState(), 3);
				level().setBlock(lever.north(), Blocks.REDSTONE_LAMP.defaultBlockState().setValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT, true), 2);
				level().playSound(null, lever, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1f, 0.7f);
				level().sendParticles(ParticleTypes.CLOUD, debris.get(0).getX() + 0.5, oy() + 1.5, wz() + 0.5, 20, 0.6, 0.6, 0.6, 0.02);
				state = State.MOVING;
				bar.setName(Component.literal("Wagon de minerai"));
				for (ServerPlayer p : ps) p.sendOverlayMessage(Component.literal("Aiguillage dégagé ! Le wagon avance — protégez-le !").withStyle(ChatFormatting.GREEN));
			}
			pin();
			return;
		}
		// Les assaillants : quelques araignées à la fois, de plus en plus nombreuses avec le groupe.
		raiders.removeIf(m -> !m.isAlive() || m.isRemoved());
		RandomSource r = level().getRandom();
		if (--spawnCd <= 0 && raiders.size() < 2 + ps.size()) {
			spawnCd = Math.max(40, 90 - ps.size() * 10);
			for (int k = 0; k < (ps.size() > 1 ? 2 : 1); k++) {
				EntityType<? extends Mob> t = r.nextFloat() < 0.6f ? com.carlostm2.rpgmod.mob.Monsters.ARAIGNEE_TISSEUSE : EntityTypes.CAVE_SPIDER;
				Mob m = t.create(level(), EntitySpawnReason.MOB_SUMMONED);
				if (m == null) continue;
				double side = r.nextBoolean() ? -5.5 : 5.5;
				m.setPos(Math.min(endX(), progress + 3 + r.nextInt(4)), oy() + 1, wz() + 0.5 + side);
				d.prepare(m, d.def.level() + 1);
				level().addFreshEntity(m);
				d.track(m);
				raiders.add(m);
				level().sendParticles(ParticleTypes.LARGE_SMOKE, m.getX(), m.getY() + 0.5, m.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
			}
		}
		// Un assaillant au contact bloque le wagon et l'abîme.
		AABB box = wagon.getBoundingBox().inflate(1.6, 1, 1.6);
		int touching = level().getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && m.entityTags().contains(Dungeons.MOB_TAG)).size();
		for (Mob m : raiders) if (m.getTarget() == null && !ps.isEmpty()) m.setTarget(ps.get(r.nextInt(ps.size())));
		if (touching > 0) {
			hp -= 0.12f * touching;
			if (level().getGameTime() % 10 == 0) level().sendParticles(ParticleTypes.CRIT, wagon.getX(), wagon.getY() + 0.8, wagon.getZ(), 5, 0.3, 0.2, 0.3, 0.1);
			if (hp <= 0) derail(ps);
		} else {
			progress = Math.min(endX(), progress + 0.045);
			if (level().getGameTime() % 16 == 0) level().playSound(null, wagon.blockPosition(), SoundEvents.MINECART_RIDING, SoundSource.NEUTRAL, 0.25f, 1f);
		}
		pin();
		bar.setProgress(Math.max(0, hp / WAGON_HP));
		bar.setName(Component.literal("Wagon de minerai — " + (int) Math.round(100 * (progress - startX()) / (endX() - startX())) + " % du trajet"
				+ (touching > 0 ? " (bloqué !)" : "")));
		bar.setColor(touching > 0 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.YELLOW);
		if (progress >= endX()) arrive(ps);
	}

	/** Le wagon reste exactement sur les rails, à sa position d'escorte. */
	private void pin() {
		wagon.setPos(progress, oy() + 1.0625, wz() + 0.5);
		wagon.setDeltaMovement(Vec3.ZERO);
	}

	private void derail(List<ServerPlayer> ps) {
		hp = WAGON_HP;
		level().playSound(null, wagon.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.8f, 0.6f);
		level().sendParticles(ParticleTypes.EXPLOSION, wagon.getX(), wagon.getY() + 0.5, wagon.getZ(), 2, 0.3, 0.3, 0.3, 0);
		spawnWagon(startX());
		for (ServerPlayer p : ps) p.sendOverlayMessage(Component.literal("Le wagon a déraillé ! Il repart du début des rails.").withStyle(ChatFormatting.RED));
	}

	private void arrive(List<ServerPlayer> ps) {
		state = State.DONE;
		if (bar != null) bar.removeAllPlayers();
		for (Mob m : raiders) if (m.isAlive()) {
			level().sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 0.5, m.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
			m.discard();
		}
		raiders.clear();
		level().playSound(null, wagon.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 0.9f);
		for (ServerPlayer p : ps) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✔ Le wagon est arrivé ! Les mineurs vous laissent une part du minerai.").withStyle(ChatFormatting.GREEN));
			for (ItemStack s : List.of(new ItemStack(Items.IRON_INGOT, 3), new ItemStack(Items.GOLD_INGOT, 1), new ItemStack(Items.COAL, 4)))
				if (!p.getInventory().add(s)) p.spawnAtLocation(level(), s);
		}
	}

	// ------------------------------------------------------------------ la Reine tisseuse

	private void tickQueen(Mob q) {
		int bx = d.roomMinX(d.def.rooms());
		double xa = d.cx(d.def.rooms()) - 9.5, xb = d.cx(d.def.rooms()) + 10.5;
		List<ServerPlayer> ps = d.players();
		if (ps.isEmpty()) return;
		if (dash >= 0) {
			dashX += dashDir * 1.1;
			q.setPos(dashX, oy() + 1, lineZ);
			q.setDeltaMovement(Vec3.ZERO);
			level().sendParticles(ParticleTypes.SWEEP_ATTACK, dashX, oy() + 1, lineZ, 1, 0, 0, 0, 0);
			for (ServerPlayer p : ps) {
				if (hitThisDash.contains(p.getUUID())) continue;
				if (Math.abs(p.getZ() - lineZ) < 1.4 && Math.abs(p.getX() - dashX) < 1.6) {
					hitThisDash.add(p.getUUID());
					p.hurtServer(level(), level().damageSources().mobAttack(q), (float) (q.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * 2.2));
					p.setDeltaMovement(dashDir * 0.6, 0.6, (p.getZ() >= lineZ ? 1 : -1) * 0.9);
					com.carlostm2.rpgmod.spell.Caster.setVelocity(p, p.getDeltaMovement());
				}
			}
			if ((dashDir > 0 && dashX >= xb) || (dashDir < 0 && dashX <= xa) || ++dash > 40) {
				dash = -1;
				q.setNoAi(false);
				// Elle laisse quelques toiles sur la ligne.
				RandomSource r = level().getRandom();
				for (int i = 0; i < 3; i++) {
					BlockPos w = new BlockPos((int) Math.floor(xa + r.nextDouble() * (xb - xa)), oy() + 1, (int) Math.floor(lineZ));
					if (level().getBlockState(w).isAir() || level().getBlockState(w).is(Blocks.RAIL)) {
						level().setBlock(w, Blocks.COBWEB.defaultBlockState(), 2);
						webs.add(w);
					}
				}
				webLife = 140;
			}
			return;
		}
		if (telegraph >= 0) {
			telegraph++;
			if (telegraph % 3 == 0) {
				for (double x = xa; x <= xb; x += 0.7) {
					level().sendParticles(RED, x, oy() + 1.1, lineZ, 1, 0.05, 0, 0.25, 0);
					if (((int) (x * 10)) % 3 == 0) level().sendParticles(ParticleTypes.END_ROD, x, oy() + 1.6, lineZ, 1, 0, 0.02, 0, 0);
				}
			}
			if (telegraph >= 30) {
				telegraph = -1;
				dash = 0;
				hitThisDash.clear();
				dashDir = q.getX() < (xa + xb) / 2 ? 1 : -1;
				dashX = dashDir > 0 ? xa : xb;
				level().playSound(null, q.blockPosition(), SoundEvents.SPIDER_AMBIENT, SoundSource.HOSTILE, 2f, 0.5f);
			}
			return;
		}
		if (--chargeCd > 0) return;
		chargeCd = q.getHealth() < q.getMaxHealth() / 2 ? 150 : 220;
		// Elle vise la ligne de rails la plus proche d'un joueur au hasard.
		ServerPlayer target = ps.get(level().getRandom().nextInt(ps.size()));
		double best = Double.MAX_VALUE;
		for (int z : new int[]{bz() - 6, bz(), bz() + 6}) {
			double dz = Math.abs(target.getZ() - (z + 0.5));
			if (dz < best) {
				best = dz;
				lineZ = z + 0.5;
			}
		}
		telegraph = 0;
		q.setNoAi(true);
		q.setPos(q.getX() < (xa + xb) / 2 ? xa : xb, oy() + 1, lineZ);
		level().playSound(null, q.blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 2f, 1.6f);
		for (ServerPlayer p : ps) p.sendOverlayMessage(Component.literal("⚠ La Reine tend une ligne de soie : sors de la ligne rouge !").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
	}

	private void clearWebs() {
		for (BlockPos w : webs) if (level().getBlockState(w).is(Blocks.COBWEB)) level().setBlock(w, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST), 2);
		webs.clear();
	}

	/** Autotest : actionne le levier, puis amène le wagon au bout. */
	String testAdvance() {
		if (d.currentRoom() != WAGON_ROOM || state == State.DONE) return null;
		if (state == State.BLOCKED) {
			level().setBlock(lever, level().getBlockState(lever).setValue(LeverBlock.POWERED, true), 3);
			return "levier";
		}
		progress = endX() - 0.01;
		return "wagon " + state + " pv " + hp;
	}

	void close() {
		if (bar != null) bar.removeAllPlayers();
		if (wagon != null && !wagon.isRemoved()) wagon.discard();
	}
}
