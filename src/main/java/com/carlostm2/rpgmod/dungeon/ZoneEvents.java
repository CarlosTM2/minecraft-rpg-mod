package com.carlostm2.rpgmod.dungeon;

import com.carlostm2.rpgmod.mob.Monsters;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Les mécaniques des neuf donjons (la Mine abandonnée a sa propre classe, {@link MineEvent}). */
final class ZoneEvents {
	static final int GREEN = 0x55CC33, RED = 0xFF2020, PURPLE = 0x9B30FF, ORANGE = 0xFF8800, CYAN = 0x66DDFF, SAND = 0xE1C16E,
			BROWN = 0x8B5A2B, ICE = 0xBFEFFF, SEA = 0x1FA0A0, GOLD = 0xFFD700;

	private ZoneEvents() {
	}

	/** Seuil de PV du boss franchi pour la première fois. */
	static boolean below(Mob b, double frac) {
		return b.getHealth() <= b.getMaxHealth() * frac;
	}

	// ====================================================================== Crypte des marais (18)

	/**
	 * Salle 2 : trois brasiers éteints. Tant qu'ils ne sont pas rallumés (rester 3 s à côté), des morts sortent de la vase
	 * et la grille reste fermée. Le Roi des goules fait jaillir des flaques toxiques sous les joueurs et appelle sa garde.
	 */
	static final class Crypte extends ZoneEvent {
		static final int ROOM = 1;
		final List<Point> braziers = new ArrayList<>();
		int riseCd = 80, poolCd = 160;
		boolean guard;

		Crypte(DungeonInstance d) {
			super(d);
		}

		@Override
		void build(DungeonInstance.BlockSetter set) {
			int x = cx(ROOM), z = cz(ROOM);
			BlockState fire = Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false);
			for (int[] c : new int[][]{{x - 4, z - 5}, {x + 4, z - 5}, {x, z + 5}}) {
				set.set(c[0], oy() + 1, c[1], fire);
				braziers.add(new Point(new BlockPos(c[0], oy() + 1, c[1])));
			}
		}

		@Override
		void afterSpawn(int i) {
			if (i != ROOM) return;
			say("🔥 Les brasiers des morts", "sont éteints : tant qu'ils dorment, les morts sortent de la vase. Reste 3 secondes près de chacun pour le rallumer.", ChatFormatting.DARK_GREEN);
			newBar("Brasiers rallumés : 0 / 3", BossEvent.BossBarColor.GREEN);
		}

		@Override
		boolean blocksGate() {
			return d.currentRoom() == ROOM && braziers.stream().anyMatch(p -> !p.done);
		}

		@Override
		void roomTick(int room) {
			if (room != ROOM) return;
			int lit = channel(braziers, 60, "Brasier", pt -> {
				level().setBlock(pt.pos, Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), 3);
				sound(Vec3.atCenterOf(pt.pos), SoundEvents.BLAZE_SHOOT, 1f, 0.6f);
			});
			showBar("Brasiers rallumés : " + lit + " / 3", lit / 3f);
			if (lit == 3) {
				if (bar != null && !bar.getPlayers().isEmpty()) overlay("Les brasiers brûlent : les morts se rendorment.", ChatFormatting.GREEN);
				hideBar();
				return;
			}
			if (--riseCd <= 0 && d.aliveMobs().size() < 4 + players().size()) {
				riseCd = 110;
				Vec3 at = randomIn(ROOM);
				add(rnd().nextBoolean() ? Monsters.GOULE_DES_MARAIS : EntityTypes.ZOMBIE, at, d.def.level() + 1, null);
				level().sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 12, 0.4, 0.1, 0.4, 0.02);
			}
		}

		@Override
		void bossTick(Mob b) {
			if (!guard && below(b, 0.5)) {
				guard = true;
				say("☠ Le Roi des goules", "hurle : « Ma garde ! » Trois goules surgissent de la vase.", ChatFormatting.DARK_RED);
				for (int k = 0; k < 3; k++) add(Monsters.GOULE_DES_MARAIS, randomIn(d.def.rooms()), d.def.level() + 1, "Garde royale");
			}
			if (--poolCd > 0) return;
			poolCd = below(b, 0.5) ? 130 : 180;
			sound(b.position(), SoundEvents.SNOWBALL_THROW, 1.5f, 0.6f);
			for (ServerPlayer p : players()) {
				Vec3 at = p.position();
				circle(at, 2.5, 40, GREEN, q -> {
					hurtPct(q, 0.12f);
					effect(q, MobEffects.POISON, 80, 1);
				});
				// La vase reste quelques secondes.
				com.carlostm2.rpgmod.spell.Tasks.later(40, () -> {
					if (!d.finished) pool(at, 2.5, 160, GREEN, q -> {
						hurtPct(q, 0.04f);
						effect(q, MobEffects.POISON, 40, 0);
					});
				});
			}
			overlay("⚠ La vase bouillonne sous vos pieds !", ChatFormatting.DARK_GREEN);
		}

		@Override
		String testAdvance() {
			if (d.currentRoom() != ROOM || braziers.stream().allMatch(p -> p.done)) return null;
			for (Point p : braziers) {
				p.done = true;
				level().setBlock(p.pos, Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), 3);
			}
			return "brasiers rallumés";
		}
	}

	// ====================================================================== Repaire des brigands (28)

	/**
	 * Salle 2 : un guetteur court vers la cloche d'alarme. S'il l'atteint, des renforts arrivent. Varek le Borgne lance
	 * des fumigènes, disparaît et frappe dans le dos (cercle rouge sous la cible), et jette des barils de poudre.
	 */
	static final class Repaire extends ZoneEvent {
		static final int ROOM = 1;
		Mob lookout;
		boolean alarm, lookoutDone;
		BlockPos bell;
		int backCd = 140, barrelCd = 220;
		boolean henchmen;

		Repaire(DungeonInstance d) {
			super(d);
		}

		@Override
		void build(DungeonInstance.BlockSetter set) {
			bell = new BlockPos(d.roomMinX(ROOM) + d.sizeX(ROOM) - 3, oy() + 1, cz(ROOM) + 5);
			set.set(bell.getX(), bell.getY(), bell.getZ(), Blocks.BELL.defaultBlockState());
		}

		@Override
		void afterSpawn(int i) {
			if (i != ROOM) return;
			lookout = add(Monsters.BRIGAND_DES_STEPPES, new Vec3(d.roomMinX(ROOM) + 2.5, oy() + 1, cz(ROOM) - 4.5), d.def.level(), "Guetteur");
			if (lookout != null) {
				lookout.setGlowingTag(true);
				var sp = lookout.getAttribute(Attributes.MOVEMENT_SPEED);
				if (sp != null) sp.addOrReplacePermanentModifier(new AttributeModifier(com.carlostm2.rpgmod.RpgMod.id("guetteur"), 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
			say("🔔 Un guetteur", "file vers la cloche d'alarme ! Abats-le avant qu'il la sonne, sinon tout le repaire rapplique.", ChatFormatting.GOLD);
		}

		@Override
		void roomTick(int room) {
			if (room != ROOM || lookoutDone || lookout == null) return;
			if (!lookout.isAlive()) {
				lookoutDone = true;
				overlay("Le guetteur est tombé : l'alarme ne sonnera pas.", ChatFormatting.GREEN);
				return;
			}
			lookout.setTarget(null);
			if (level().getGameTime() % 10 == 0) lookout.getNavigation().moveTo(bell.getX() + 0.5, bell.getY(), bell.getZ() - 1.5, 1.4);
			if (lookout.distanceToSqr(Vec3.atCenterOf(bell)) < 6.5) {
				lookoutDone = alarm = true;
				for (int k = 0; k < 3; k++) sound(Vec3.atCenterOf(bell), SoundEvents.BELL_BLOCK, 2f, 0.9f + k * 0.1f);
				say("🔔 L'alarme sonne !", "Des renforts arrivent par le fond de la salle.", ChatFormatting.RED);
				for (int k = 0; k < 2 + players().size(); k++)
					add(k % 2 == 0 ? Monsters.BRIGAND_DES_STEPPES : Monsters.ARCHER_SYLVESTRE, randomIn(ROOM), d.def.level() + 2, "Renfort");
				var near = players();
				if (!near.isEmpty()) lookout.setTarget(near.get(0));
			}
		}

		@Override
		void bossTick(Mob b) {
			if (!henchmen && below(b, 0.4)) {
				henchmen = true;
				say("⚔ Varek le Borgne", "siffle : deux hommes de main sautent des poutres !", ChatFormatting.DARK_RED);
				for (int k = 0; k < 2; k++) add(Monsters.BRIGAND_DES_STEPPES, randomIn(d.def.rooms()), d.def.level() + 2, "Homme de main");
			}
			if (--backCd <= 0) {
				backCd = below(b, 0.5) ? 120 : 170;
				ServerPlayer t = randomPlayer();
				if (t != null) {
					level().sendParticles(ParticleTypes.LARGE_SMOKE, b.getX(), b.getY() + 1, b.getZ(), 40, 0.8, 0.8, 0.8, 0.02);
					effect(b, MobEffects.INVISIBILITY, 30, 0);
					Vec3 behind = t.position().subtract(t.getLookAngle().multiply(1, 0, 1).normalize().scale(1.6));
					b.teleportTo(behind.x, t.getY(), behind.z);
					sound(t.position(), SoundEvents.ENDERMAN_TELEPORT, 1f, 1.6f);
					t.sendOverlayMessage(net.minecraft.network.chat.Component.literal("⚠ Varek est dans ton dos ! Bouge !").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
					circle(t.position(), 2, 22, RED, q -> {
						hurtPct(q, 0.25f);
						effect(q, MobEffects.SLOWNESS, 40, 1);
					});
				}
			}
			if (--barrelCd <= 0) {
				barrelCd = 230;
				sound(b.position(), SoundEvents.TNT_PRIMED, 1.5f, 1f);
				for (int k = 0; k < 1 + players().size(); k++) {
					ServerPlayer t = randomPlayer();
					Vec3 at = t != null && k == 0 ? t.position() : randomIn(d.def.rooms());
					level().sendParticles(ParticleTypes.SMOKE, at.x, at.y + 0.3, at.z, 10, 0.3, 0.2, 0.3, 0.01);
					circle(at, 3, 50, ORANGE, q -> {
						hurtPct(q, 0.3f);
						push(q, q.position().subtract(at).multiply(1, 0, 1).normalize().scale(0.8).add(0, 0.6, 0));
					});
				}
				overlay("⚠ Barils de poudre !", ChatFormatting.GOLD);
			}
		}
	}

	// ====================================================================== Ruines de la jungle (45)

	/**
	 * Salle 3 : couloir des fléchettes. Des rangées de dards traversent la salle (lignes rouges) par vagues alternées.
	 * Le Rôdeur alpha bondit sur un joueur (cercle) et appelle la meute.
	 */
	static final class Jungle extends ZoneEvent {
		static final int ROOM = 2;
		int dartCd = 60, wave, leapCd = 100, chain;
		boolean pack;
		ServerPlayer leapTarget;

		Jungle(DungeonInstance d) {
			super(d);
		}

		@Override
		void afterSpawn(int i) {
			if (i == ROOM) say("🏹 Couloir des fléchettes :", "les murs crachent des dards empoisonnés. Regarde les lignes au sol et reste entre elles.", ChatFormatting.DARK_GREEN);
		}

		@Override
		void roomTick(int room) {
			if (room != ROOM || --dartCd > 0) return;
			dartCd = 55;
			wave++;
			int x0 = d.roomMinX(ROOM), lanes = (d.sizeX(ROOM) - 1) / 2;
			double za = d.roomMinZ(ROOM), zb = d.roomMinZ(ROOM) + d.sizeZ(ROOM);
			for (int k = wave % 2; k < lanes; k += 2) {
				double x = x0 + 1.5 + k * 2;
				line(new Vec3(x, oy() + 1, za), new Vec3(x, oy() + 1, zb), 1.3, 30, RED, q -> {
					hurtPct(q, 0.12f);
					effect(q, MobEffects.POISON, 60, 0);
				});
			}
			sound(center(ROOM), SoundEvents.ARROW_SHOOT, 1f, 1.3f);
		}

		@Override
		void bossTick(Mob b) {
			if (!pack && below(b, 0.6)) {
				pack = true;
				sound(b.position(), SoundEvents.RAVAGER_ROAR, 2f, 0.7f);
				say("🐺 Le Rôdeur alpha", "appelle la meute !", ChatFormatting.DARK_RED);
				for (int k = 0; k < 2; k++) add(Monsters.RODEUR_DE_JUNGLE, randomIn(d.def.rooms()), d.def.level() + 1, "Rôdeur de la meute");
			}
			if (--leapCd > 0) return;
			leapTarget = randomPlayer();
			if (leapTarget == null) return;
			chain = below(b, 0.5) && chain == 0 ? 1 : 0;
			leapCd = chain == 1 ? 30 : 120;
			Vec3 at = leapTarget.position();
			sound(b.position(), SoundEvents.GOAT_LONG_JUMP, 1.5f, 0.8f);
			effect(b, MobEffects.SLOWNESS, 24, 5);
			circle(at, 2.5, 24, ORANGE, q -> {
				hurtPct(q, 0.22f);
				push(q, new Vec3(0, 0.7, 0));
			});
			com.carlostm2.rpgmod.spell.Tasks.later(24, () -> {
				if (b.isAlive()) {
					b.teleportTo(at.x, at.y, at.z);
					level().sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, 3, 1, 0.2, 1, 0);
				}
			});
		}
	}

	// ====================================================================== Caverne de cristal (62)

	/**
	 * Salle 2 : quatre cristaux résonnants rendent les monstres invulnérables (faisceaux violets). On les brise en
	 * restant 2 s à côté. Le Spectre de cristal tire des rayons prismatiques en étoile et fait pleuvoir des éclats.
	 */
	static final class Cristal extends ZoneEvent {
		static final int ROOM = 1;
		final List<Point> crystals = new ArrayList<>();
		int prismCd = 120, shardCd = 200;
		double angle;

		Cristal(DungeonInstance d) {
			super(d);
		}

		@Override
		void build(DungeonInstance.BlockSetter set) {
			int x = cx(ROOM), z = cz(ROOM);
			for (int[] c : new int[][]{{x - 4, z - 4}, {x + 4, z - 4}, {x - 4, z + 4}, {x + 4, z + 4}}) {
				set.set(c[0], oy() + 1, c[1], Blocks.AMETHYST_BLOCK.defaultBlockState());
				set.set(c[0], oy() + 2, c[1], Blocks.AMETHYST_CLUSTER.defaultBlockState());
				crystals.add(new Point(new BlockPos(c[0], oy() + 1, c[1])));
			}
		}

		@Override
		void afterSpawn(int i) {
			if (i != ROOM) return;
			say("💎 Cristaux résonnants :", "tant qu'ils chantent, les monstres de la salle sont invulnérables. Reste 2 secondes près d'un cristal pour le briser.", ChatFormatting.LIGHT_PURPLE);
			newBar("Cristaux résonnants : 4", BossEvent.BossBarColor.PURPLE);
		}

		void shatter(Point pt) {
			level().setBlock(pt.pos, Blocks.AIR.defaultBlockState(), 3);
			level().setBlock(pt.pos.above(), Blocks.AIR.defaultBlockState(), 3);
			sound(Vec3.atCenterOf(pt.pos), SoundEvents.GLASS_BREAK, 1.5f, 0.7f);
			level().sendParticles(ParticleTypes.END_ROD, pt.pos.getX() + 0.5, pt.pos.getY() + 1, pt.pos.getZ() + 0.5, 20, 0.4, 0.6, 0.4, 0.1);
		}

		@Override
		void roomTick(int room) {
			if (room != ROOM) return;
			int broken = channel(crystals, 40, "Cristal", this::shatter);
			int left = crystals.size() - broken;
			showBar("Cristaux résonnants : " + left, left / 4f);
			if (left == 0) {
				if (bar != null && !bar.getPlayers().isEmpty()) {
					overlay("Les cristaux se taisent : les monstres sont vulnérables !", ChatFormatting.GREEN);
					for (Mob m : d.aliveMobs()) vulnerable(m);
				}
				hideBar();
				return;
			}
			if (level().getGameTime() % 10 != 0) return;
			int k = 0;
			for (Mob m : d.aliveMobs()) {
				invulnerable(m, 25);
				// Faisceau du cristal encore debout vers le monstre.
				Point src = null;
				for (Point pt : crystals) if (!pt.done) src = pt;
				if (src != null && k++ < 6) {
					Vec3 a = Vec3.atCenterOf(src.pos).add(0, 1, 0), b = m.position().add(0, 1, 0);
					for (double s = 0; s <= 1; s += 0.1) {
						Vec3 p = a.add(b.subtract(a).scale(s));
						level().sendParticles(ParticleTypes.WITCH, p.x, p.y, p.z, 1, 0, 0, 0, 0);
					}
				}
			}
		}

		@Override
		void bossTick(Mob b) {
			if (--prismCd <= 0) {
				prismCd = below(b, 0.5) ? 120 : 170;
				int n = below(b, 0.5) ? 6 : 4;
				Vec3 c = center(d.def.rooms());
				b.teleportTo(c.x, c.y, c.z);
				effect(b, MobEffects.SLOWNESS, 34, 10);
				angle += Math.PI / n / 2 + rnd().nextDouble() * 0.6;
				for (int k = 0; k < n; k++) {
					double a = angle + Math.PI * 2 * k / n;
					line(c, c.add(Math.cos(a) * 11, 0, Math.sin(a) * 11), 1.8, 32, CYAN, q -> {
						hurtPct(q, 0.3f);
						effect(q, MobEffects.SLOWNESS, 50, 1);
					});
				}
				sound(c, SoundEvents.AMETHYST_BLOCK_CHIME, 2f, 0.5f);
				overlay("⚠ Le Spectre concentre la lumière : sors des rayons !", ChatFormatting.AQUA);
			}
			if (--shardCd <= 0) {
				shardCd = 220;
				for (ServerPlayer p : players()) circle(p.position(), 1.8, 30, PURPLE, q -> hurtPct(q, 0.18f));
				sound(b.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 2f, 0.8f);
			}
		}

		@Override
		String testAdvance() {
			if (d.currentRoom() != ROOM || crystals.stream().allMatch(p -> p.done)) return null;
			for (Point p : crystals) if (!p.done) {
				p.done = true;
				shatter(p);
			}
			for (Mob m : d.aliveMobs()) vulnerable(m);
			return "cristaux brisés";
		}
	}

	// ====================================================================== Temple englouti (76)

	/**
	 * Salle 3 : la marée. Toutes les 12 s la salle est inondée : seules les trois estrades protègent. Il faut ouvrir
	 * les deux vannes (leviers) pour vider la salle et ouvrir la grille. Le Prêtre noyé aspire les joueurs vers lui
	 * avant une déferlante circulaire, et lance des vagues en ligne.
	 */
	static final class Temple extends ZoneEvent {
		static final int ROOM = 2;
		final List<BlockPos> valves = new ArrayList<>();
		int tideCd = 160, tide = -1;
		boolean drained;
		int pullCd = 160, pull = -1, waveCd = 90;

		Temple(DungeonInstance d) {
			super(d);
		}

		@Override
		void build(DungeonInstance.BlockSetter set) {
			int x0 = d.roomMinX(ROOM), x = cx(ROOM), z = cz(ROOM);
			for (int[] c : new int[][]{{x - 4, z}, {x, z - 4}, {x + 4, z + 3}})
				for (int dx = -1; dx <= 1; dx++)
					for (int dz = -1; dz <= 1; dz++) set.set(c[0] + dx, oy() + 1, c[1] + dz, Blocks.PRISMARINE_BRICKS.defaultBlockState());
			BlockState lever = Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR);
			for (BlockPos pos : new BlockPos[]{new BlockPos(x0 + 2, oy() + 1, z - 6), new BlockPos(x0 + d.sizeX(ROOM) - 3, oy() + 1, z + 6)}) {
				set.set(pos.getX(), pos.getY(), pos.getZ(), lever);
				valves.add(pos);
			}
		}

		@Override
		void afterSpawn(int i) {
			if (i != ROOM) return;
			say("🌊 La marée monte :", "quand l'eau envahit la salle, grimpe sur une estrade. Ouvre les deux vannes (leviers dans les coins) pour vider la salle.", ChatFormatting.DARK_AQUA);
			newBar("Vannes ouvertes : 0 / 2", BossEvent.BossBarColor.BLUE);
		}

		int opened() {
			int n = 0;
			for (BlockPos v : valves) {
				var st = level().getBlockState(v);
				if (st.is(Blocks.LEVER) && st.getValue(LeverBlock.POWERED)) n++;
			}
			return n;
		}

		@Override
		boolean blocksGate() {
			return d.currentRoom() == ROOM && !drained;
		}

		@Override
		void roomTick(int room) {
			if (room != ROOM || drained) return;
			int n = opened();
			showBar("Vannes ouvertes : " + n + " / 2", n / 2f);
			if (n == 2) {
				drained = true;
				tide = -1;
				hideBar();
				sound(center(ROOM), SoundEvents.BUCKET_EMPTY, 2f, 0.6f);
				overlay("Les vannes grondent : l'eau s'écoule pour de bon.", ChatFormatting.GREEN);
				return;
			}
			Vec3 c = center(ROOM);
			if (tide >= 0) {
				tide++;
				if (tide % 4 == 0) level().sendParticles(ParticleTypes.SPLASH, c.x, oy() + 1.2, c.z, 60, 7, 0.1, 7, 0.1);
				if (tide % 20 == 0) {
					for (ServerPlayer p : players()) {
						if (p.getY() < oy() + 1.9) {
							hurtPct(p, 0.07f);
							effect(p, MobEffects.SLOWNESS, 30, 2);
						}
					}
				}
				if (tide >= 80) {
					tide = -1;
					tideCd = 240;
				}
				return;
			}
			if (--tideCd == 60) {
				sound(c, SoundEvents.CONDUIT_AMBIENT, 2f, 0.6f);
				overlay("⚠ L'eau monte ! Grimpe sur une estrade !", ChatFormatting.AQUA);
			}
			if (tideCd > 0 && tideCd < 60 && tideCd % 6 == 0) level().sendParticles(ParticleTypes.BUBBLE_POP, c.x, oy() + 1.1, c.z, 30, 7, 0.1, 7, 0.02);
			if (tideCd <= 0) tide = 0;
		}

		@Override
		void bossTick(Mob b) {
			if (pull >= 0) {
				pull++;
				for (ServerPlayer p : players()) {
					Vec3 dir = b.position().subtract(p.position()).multiply(1, 0, 1);
					if (dir.lengthSqr() > 1) push(p, p.getDeltaMovement().add(dir.normalize().scale(0.09)));
				}
				if (pull % 4 == 0) level().sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, b.getX(), b.getY() + 0.5, b.getZ(), 20, 3, 0.2, 3, 0.1);
				if (pull >= 40) pull = -1;
			}
			if (--pullCd <= 0) {
				pullCd = below(b, 0.5) ? 150 : 200;
				pull = 0;
				effect(b, MobEffects.SLOWNESS, 45, 10);
				sound(b.position(), SoundEvents.CONDUIT_ACTIVATE, 2f, 0.5f);
				overlay("⚠ Le Prêtre aspire les flots : éloigne-toi de lui !", ChatFormatting.AQUA);
				Vec3 at = b.position();
				circle(at, 4.5, 42, SEA, q -> {
					hurtPct(q, 0.35f);
					push(q, q.position().subtract(at).multiply(1, 0, 1).normalize().scale(1.1).add(0, 0.5, 0));
				});
			}
			if (--waveCd <= 0) {
				waveCd = 110;
				ServerPlayer t = randomPlayer();
				if (t == null) return;
				Vec3 a = b.position(), dir = t.position().subtract(a).multiply(1, 0, 1);
				if (dir.lengthSqr() < 0.01) return;
				Vec3 end = a.add(dir.normalize().scale(14));
				line(a, end, 3, 28, SEA, q -> {
					hurtPct(q, 0.2f);
					push(q, dir.normalize().scale(1.2).add(0, 0.4, 0));
				});
				sound(a, SoundEvents.TRIDENT_RIPTIDE_1, 1.5f, 0.8f);
			}
		}

		@Override
		String testAdvance() {
			if (d.currentRoom() != ROOM || drained) return null;
			for (BlockPos v : valves) {
				var st = level().getBlockState(v);
				if (st.is(Blocks.LEVER)) level().setBlock(v, st.setValue(LeverBlock.POWERED, true), 3);
			}
			return "vannes ouvertes";
		}
	}

	// ====================================================================== Racines de l'Ancien (46)

	/**
	 * Salle 2 : des racines jaillissent sous les joueurs. Le Colosse de la forêt piétine le sol (onde à sauter) et, à
	 * 70 % et 35 % de vie, s'entoure de Bourgeons de vie qui le rendent invulnérable tant qu'ils vivent.
	 */
	static final class Racines extends ZoneEvent {
		static final int ROOM = 1;
		int rootCd = 50, stompCd = 160;
		int phase;
		final List<Mob> buds = new ArrayList<>();

		Racines(DungeonInstance d) {
			super(d);
		}

		@Override
		void afterSpawn(int i) {
			if (i == ROOM) say("🌱 Racines étrangleuses :", "le sol se soulève sous tes pas. Quand un cercle brun apparaît, sors-en.", ChatFormatting.DARK_GREEN);
		}

		@Override
		void roomTick(int room) {
			if (room != ROOM || --rootCd > 0) return;
			rootCd = 70;
			ServerPlayer t = randomPlayer();
			if (t == null) return;
			circle(t.position(), 1.6, 26, BROWN, q -> {
				hurtPct(q, 0.1f);
				effect(q, MobEffects.SLOWNESS, 50, 4);
			});
			sound(t.position(), SoundEvents.ROOTED_DIRT_BREAK, 1.5f, 0.6f);
		}

		@Override
		void bossTick(Mob b) {
			buds.removeIf(m -> !m.isAlive());
			if (phase < 2 && below(b, phase == 0 ? 0.7 : 0.35)) {
				phase++;
				say("🌳 Le Colosse", "plonge ses racines dans la terre : des Bourgeons de vie le protègent. Détruis-les !", ChatFormatting.DARK_GREEN);
				for (int k = 0; k < 3; k++) {
					Mob m = add(Monsters.ANCIEN_FORET_SOMBRE, randomIn(d.def.rooms()), d.def.level(), "Bourgeon de vie");
					if (m == null) continue;
					var sc = m.getAttribute(Attributes.SCALE);
					if (sc != null) sc.addOrReplacePermanentModifier(new AttributeModifier(com.carlostm2.rpgmod.RpgMod.id("bourgeon"), -0.45, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
					var hp = m.getAttribute(Attributes.MAX_HEALTH);
					if (hp != null) hp.addOrReplacePermanentModifier(new AttributeModifier(com.carlostm2.rpgmod.RpgMod.id("bourgeon_pv"), -0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
					m.setHealth(m.getMaxHealth());
					var sp = m.getAttribute(Attributes.MOVEMENT_SPEED);
					if (sp != null) sp.addOrReplacePermanentModifier(new AttributeModifier(com.carlostm2.rpgmod.RpgMod.id("bourgeon_vit"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
					buds.add(m);
				}
			}
			if (!buds.isEmpty() && level().getGameTime() % 10 == 0) {
				invulnerable(b, 25);
				b.heal(b.getMaxHealth() * 0.004f);
				for (Mob m : buds) {
					Vec3 a = m.position().add(0, 0.6, 0), c = b.position().add(0, 1.5, 0);
					for (double s = 0; s <= 1; s += 0.12) {
						Vec3 p = a.add(c.subtract(a).scale(s));
						level().sendParticles(ParticleTypes.HAPPY_VILLAGER, p.x, p.y, p.z, 1, 0, 0, 0, 0);
					}
				}
			} else if (buds.isEmpty() && phase > 0 && level().getGameTime() % 10 == 0) vulnerable(b);
			if (--stompCd <= 0) {
				stompCd = below(b, 0.5) ? 130 : 180;
				sound(b.position(), SoundEvents.RAVAGER_ROAR, 1.5f, 0.6f);
				overlay("⚠ Le Colosse lève le pied : SAUTE au passage de l'onde !", ChatFormatting.GOLD);
				ring(b.position(), 12, 25, BROWN, q -> {
					hurtPct(q, 0.22f);
					push(q, new Vec3(0, 0.8, 0));
				});
			}
		}
	}

	// ====================================================================== Tombeau des sables (66)

	/**
	 * Salle 3 : le plafond s'effrite (cercles de sable). Le Gardien prononce le « Jugement du serment » : un joueur
	 * marqué porte une zone ; les dégâts sont partagés entre tous ceux qui s'y tiennent (on se regroupe !).
	 */
	static final class Tombeau extends ZoneEvent {
		static final int ROOM = 2;
		int sandCd = 40, judgeCd = 160, stormCd = 300;

		Tombeau(DungeonInstance d) {
			super(d);
		}

		@Override
		void afterSpawn(int i) {
			if (i == ROOM) say("⏳ Le plafond s'effrite :", "des blocs de grès tombent là où le sable s'écoule. Évite les cercles dorés.", ChatFormatting.GOLD);
		}

		@Override
		void roomTick(int room) {
			if (room != ROOM || --sandCd > 0) return;
			sandCd = 45;
			List<Vec3> spots = new ArrayList<>();
			spots.add(randomIn(ROOM));
			spots.add(randomIn(ROOM));
			ServerPlayer t = randomPlayer();
			if (t != null) spots.add(t.position());
			for (Vec3 at : spots) {
				level().sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()),
						at.x, oy() + d.height(ROOM), at.z, 10, 0.5, 0.1, 0.5, 0);
				circle(at, 1.6, 30, SAND, q -> {
					hurtPct(q, 0.14f);
					effect(q, MobEffects.SLOWNESS, 30, 1);
				});
			}
			sound(center(ROOM), SoundEvents.SAND_FALL, 1.5f, 0.7f);
		}

		@Override
		void bossTick(Mob b) {
			if (--judgeCd <= 0) {
				judgeCd = 260;
				ServerPlayer t = randomPlayer();
				if (t != null) {
					int n = players().size();
					effect(t, MobEffects.GLOWING, 80, 0);
					say("⚖ Jugement du serment :", t.getName().getString() + " est marqué ! " + (n > 1 ? "Regroupez-vous sur lui pour partager le coup." : "Encaisse… ou soigne-toi avant."), ChatFormatting.GOLD);
					sound(t.position(), SoundEvents.EVOKER_PREPARE_ATTACK, 2f, 0.6f);
					follow(t, 3, 80, GOLD, q -> {
					});
					com.carlostm2.rpgmod.spell.Tasks.later(80, () -> {
						if (!t.isAlive() || !b.isAlive()) return;
						List<ServerPlayer> in = new ArrayList<>();
						for (ServerPlayer p : players()) if (horiz(p.position(), t.position()) <= 3) in.add(p);
						float total = players().size() > 1 ? 0.9f : 0.35f;
						float share = total / Math.max(1, in.size());
						for (ServerPlayer p : in) hurtPct(p, share);
						level().sendParticles(ParticleTypes.EXPLOSION_EMITTER, t.getX(), t.getY() + 0.5, t.getZ(), 1, 0, 0, 0, 0);
					});
				}
			}
			if (below(b, 0.5) && --stormCd <= 0) {
				stormCd = 320;
				overlay("⚠ Tempête de sable !", ChatFormatting.GOLD);
				for (ServerPlayer p : players()) effect(p, MobEffects.BLINDNESS, 50, 0);
				Vec3 c = center(d.def.rooms());
				for (int k = 0; k < 3; k++) {
					int br = d.def.rooms();
					double z = cz(br) - 8 + k * 8 + 0.5;
					line(new Vec3(d.roomMinX(br), oy() + 1, z), new Vec3(d.roomMinX(br) + d.sizeX(br), oy() + 1, z), 2, 45, SAND,
							q -> hurtPct(q, 0.2f));
				}
				sound(c, SoundEvents.SAND_FALL, 2f, 0.5f);
			}
		}
	}

	// ====================================================================== Glacier hurlant (86)

	/**
	 * Salle 3 : la glace cède — des plaques deviennent de la neige poudreuse qui piège et gèle. Le Yéti alpha pousse un
	 * rugissement sismique (onde à sauter, double sous 50 %) et lance des boules de neige géantes.
	 */
	static final class Glacier extends ZoneEvent {
		static final int ROOM = 2;
		int iceCd = 50, roarCd = 140, ballCd = 90;
		final List<long[]> snow = new ArrayList<>();

		Glacier(DungeonInstance d) {
			super(d);
		}

		@Override
		void afterSpawn(int i) {
			if (i == ROOM) say("❄ La glace cède :", "les plaques marquées se changent en neige poudreuse. Ne reste pas dessus.", ChatFormatting.AQUA);
		}

		@Override
		void tick() {
			super.tick();
			long now = level().getGameTime();
			for (int i = snow.size() - 1; i >= 0; i--) {
				long[] s = snow.get(i);
				if (now < s[3]) continue;
				BlockPos p = new BlockPos((int) s[0], (int) s[1], (int) s[2]);
				if (level().getBlockState(p).is(Blocks.POWDER_SNOW)) level().setBlock(p, Blocks.AIR.defaultBlockState(), 3);
				snow.remove(i);
			}
		}

		@Override
		void roomTick(int room) {
			if (room != ROOM || --iceCd > 0) return;
			iceCd = 55;
			for (int k = 0; k < 3; k++) {
				ServerPlayer t = k == 0 ? randomPlayer() : null;
				Vec3 at = t != null ? t.position() : randomIn(ROOM);
				circle(at, 1.5, 30, ICE, q -> {
					hurtPct(q, 0.08f);
					q.setTicksFrozen(Math.min(300, q.getTicksFrozen() + 100));
				});
				com.carlostm2.rpgmod.spell.Tasks.later(30, () -> {
					if (d.finished) return;
					for (int dx = -1; dx <= 1; dx++)
						for (int dz = -1; dz <= 1; dz++) {
							BlockPos p = BlockPos.containing(at.x + dx, oy() + 1, at.z + dz);
							if (level().getBlockState(p).isAir()) {
								level().setBlock(p, Blocks.POWDER_SNOW.defaultBlockState(), 3);
								snow.add(new long[]{p.getX(), p.getY(), p.getZ(), level().getGameTime() + 120});
							}
						}
				});
			}
			sound(center(ROOM), SoundEvents.GLASS_BREAK, 1.2f, 0.5f);
		}

		@Override
		void bossTick(Mob b) {
			if (--roarCd <= 0) {
				roarCd = 190;
				sound(b.position(), SoundEvents.POLAR_BEAR_WARNING, 2.5f, 0.5f);
				overlay("⚠ Rugissement sismique : SAUTE au passage de l'onde !", ChatFormatting.AQUA);
				Vec3 at = b.position();
				ring(at, 12, 25, ICE, q -> {
					hurtPct(q, 0.25f);
					push(q, q.position().subtract(at).multiply(1, 0, 1).normalize().scale(1).add(0, 0.5, 0));
				});
				if (below(b, 0.5)) ring(at, 12, 50, ICE, q -> hurtPct(q, 0.25f));
			}
			if (--ballCd <= 0) {
				ballCd = 110;
				ServerPlayer t = randomPlayer();
				if (t == null) return;
				sound(b.position(), SoundEvents.SNOWBALL_THROW, 2f, 0.4f);
				circle(t.position(), 2.5, 32, ICE, q -> {
					hurtPct(q, 0.22f);
					effect(q, MobEffects.SLOWNESS, 60, 2);
				});
			}
		}

		@Override
		void close() {
			super.close();
			for (long[] s : snow) {
				BlockPos p = new BlockPos((int) s[0], (int) s[1], (int) s[2]);
				if (level().getBlockState(p).is(Blocks.POWDER_SNOW)) level().setBlock(p, Blocks.AIR.defaultBlockState(), 3);
			}
			snow.clear();
		}
	}

	// ====================================================================== Citadelle du Néant (98)

	/**
	 * Salle 4 : trois failles du Néant crachent des créatures tant qu'on ne les referme pas (3 s à côté) ; la grille
	 * attend. Le Héraut plonge la salle dans l'éclipse (obscurité, téléportation, pluie de cercles) et, à mi-vie, ouvre
	 * trois failles qui le rendent invulnérable jusqu'à leur fermeture.
	 */
	static final class Citadelle extends ZoneEvent {
		static final int ROOM = 3;
		final List<Point> rifts = new ArrayList<>();
		final List<Point> bossRifts = new ArrayList<>();
		int spawnCd = 80, eclipseCd = 200, voidCd = 120;
		boolean bossPhase;

		Citadelle(DungeonInstance d) {
			super(d);
		}

		@Override
		void build(DungeonInstance.BlockSetter set) {
			int x = cx(ROOM), z = cz(ROOM);
			for (int[] c : new int[][]{{x - 5, z - 5}, {x + 5, z - 5}, {x, z + 5}}) {
				set.set(c[0], oy() + 1, c[1], Blocks.CRYING_OBSIDIAN.defaultBlockState());
				rifts.add(new Point(new BlockPos(c[0], oy() + 1, c[1])));
			}
		}

		@Override
		void afterSpawn(int i) {
			if (i != ROOM) return;
			say("🌀 Failles du Néant :", "elles crachent des créatures sans fin. Reste 3 secondes près de chacune pour la refermer.", ChatFormatting.DARK_PURPLE);
			newBar("Failles ouvertes : 3", BossEvent.BossBarColor.PURPLE);
		}

		@Override
		boolean blocksGate() {
			return d.currentRoom() == ROOM && rifts.stream().anyMatch(p -> !p.done);
		}

		void closeRift(Point pt) {
			if (level().getBlockState(pt.pos).is(Blocks.CRYING_OBSIDIAN)) level().setBlock(pt.pos, Blocks.OBSIDIAN.defaultBlockState(), 3);
			sound(Vec3.atCenterOf(pt.pos), SoundEvents.END_PORTAL_SPAWN, 0.6f, 1.8f);
			level().sendParticles(ParticleTypes.REVERSE_PORTAL, pt.pos.getX() + 0.5, pt.pos.getY() + 1, pt.pos.getZ() + 0.5, 40, 0.4, 0.8, 0.4, 0.1);
		}

		void riftFx(List<Point> pts) {
			if (level().getGameTime() % 4 != 0) return;
			for (Point pt : pts)
				if (!pt.done) level().sendParticles(ParticleTypes.PORTAL, pt.pos.getX() + 0.5, pt.pos.getY() + 1.2, pt.pos.getZ() + 0.5, 12, 0.3, 0.8, 0.3, 0.5);
		}

		@Override
		void roomTick(int room) {
			if (room != ROOM) return;
			int closed = channel(rifts, 60, "Faille", this::closeRift);
			int open = rifts.size() - closed;
			showBar("Failles ouvertes : " + open, open / 3f);
			if (open == 0) {
				if (bar != null && !bar.getPlayers().isEmpty()) overlay("Les failles sont refermées.", ChatFormatting.GREEN);
				hideBar();
				return;
			}
			riftFx(rifts);
			if (--spawnCd <= 0 && d.aliveMobs().size() < 4 + players().size()) {
				spawnCd = 120;
				for (Point pt : rifts) {
					if (pt.done) continue;
					add(rnd().nextBoolean() ? EntityTypes.ENDERMAN : Monsters.SPECTRE_DE_GIVRE, Vec3.atBottomCenterOf(pt.pos.above()), d.def.level() + 1, null);
					break;
				}
			}
		}

		@Override
		void bossTick(Mob b) {
			if (!bossPhase && below(b, 0.5)) {
				bossPhase = true;
				int bx = cx(d.def.rooms()), bz = cz(d.def.rooms());
				for (int[] c : new int[][]{{bx - 8, bz - 8}, {bx + 8, bz - 8}, {bx, bz + 8}}) {
					BlockPos p = new BlockPos(c[0], oy() + 1, c[1]);
					level().setBlock(p, Blocks.CRYING_OBSIDIAN.defaultBlockState(), 3);
					bossRifts.add(new Point(p));
				}
				say("🌀 Le Héraut", "déchire le réel : trois failles le nourrissent. Il est invulnérable tant qu'elles sont ouvertes !", ChatFormatting.DARK_PURPLE);
				newBar("Failles du Héraut : 3", BossEvent.BossBarColor.PURPLE);
			}
			if (bossPhase && bossRifts.stream().anyMatch(p -> !p.done)) {
				int closed = channel(bossRifts, 60, "Faille", this::closeRift);
				showBar("Failles du Héraut : " + (3 - closed), (3 - closed) / 3f);
				riftFx(bossRifts);
				if (level().getGameTime() % 10 == 0) invulnerable(b, 25);
				if (closed == 3) {
					vulnerable(b);
					hideBar();
					overlay("Le Héraut vacille : frappez maintenant !", ChatFormatting.GREEN);
				}
			}
			if (--eclipseCd <= 0) {
				eclipseCd = below(b, 0.5) ? 220 : 300;
				for (ServerPlayer p : players()) effect(p, MobEffects.DARKNESS, 80, 0);
				Vec3 to = randomIn(d.def.rooms());
				level().sendParticles(ParticleTypes.REVERSE_PORTAL, b.getX(), b.getY() + 1, b.getZ(), 50, 0.5, 1, 0.5, 0.2);
				b.teleportTo(to.x, to.y, to.z);
				sound(to, SoundEvents.WITHER_AMBIENT, 2f, 0.5f);
				overlay("⚠ Éclipse ! Le Néant tombe en pluie.", ChatFormatting.DARK_PURPLE);
				for (int k = 0; k < 4 + players().size(); k++) {
					ServerPlayer t = k < players().size() ? players().get(k) : null;
					Vec3 at = t != null ? t.position() : randomIn(d.def.rooms());
					circle(at, 2.2, 36 + k * 4, PURPLE, q -> {
						hurtPct(q, 0.24f);
						effect(q, MobEffects.WITHER, 60, 1);
					});
				}
			}
			if (--voidCd <= 0) {
				voidCd = 150;
				ServerPlayer t = randomPlayer();
				if (t == null) return;
				Vec3 a = b.position(), dir = t.position().subtract(a).multiply(1, 0, 1);
				if (dir.lengthSqr() < 0.01) return;
				line(a, a.add(dir.normalize().scale(16)), 2.2, 30, PURPLE, q -> hurtPct(q, 0.3f));
				sound(a, SoundEvents.WARDEN_SONIC_CHARGE, 1.5f, 1.2f);
			}
		}

		@Override
		String testAdvance() {
			if (d.currentRoom() != ROOM || rifts.stream().allMatch(p -> p.done)) return null;
			for (Point p : rifts) if (!p.done) {
				p.done = true;
				closeRift(p);
			}
			return "failles refermées";
		}
	}
}
