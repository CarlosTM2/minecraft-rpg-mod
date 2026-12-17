package com.carlostm2.rpgmod.dungeon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Salles d'épreuve facultatives, à la Wynncraft : un parcours au-dessus du vide, un jeu de mémoire (les runes
 * s'allument, il faut marcher dessus dans le même ordre) et une course contre la montre (toucher toutes les orbes).
 * Chaque épreuve réussie donne un trésor une fois par joueur et par partie.
 */
final class Trials {
	static final int[] RUNE_COLORS = {0xFFD700, 0x33DD55, 0x3366FF, 0xFF3333};

	final DungeonInstance d;
	final List<T> list = new ArrayList<>();

	/** État d'une épreuve. */
	static final class T {
		final Layout.Trial def;
		final Set<UUID> rewarded = new HashSet<>(), greeted = new HashSet<>();
		// Parcours
		Vec3 start, checkpoint;
		BlockPos pad;
		final Map<UUID, Vec3> lastCp = new HashMap<>();
		// Mémoire
		final BlockPos[] runes = new BlockPos[4];
		BlockPos startPad;
		final List<Integer> seq = new ArrayList<>();
		int phase, step, timer, round;
		final Map<UUID, Integer> onRune = new HashMap<>();
		// Orbes
		final List<Vec3> orbs = new ArrayList<>();
		boolean[] got;
		int timeLeft;
		ServerBossEvent bar;

		T(Layout.Trial def) {
			this.def = def;
		}
	}

	Trials(DungeonInstance d) {
		this.d = d;
		for (Layout.Trial t : d.layout.trials) list.add(new T(t));
	}

	// ------------------------------------------------------------------ repère local (u : profondeur depuis l'entrée, v : côté)

	static int[] at(Layout.Trial t, int u, int v) {
		Layout.Box b = t.box();
		return switch (t.side()) {
			case N -> new int[]{b.cx() + v, b.z1() - 1 - u};
			case S -> new int[]{b.cx() - v, b.z0() + 1 + u};
			case E -> new int[]{b.x0() + 1 + u, b.cz() + v};
			case W -> new int[]{b.x1() - 1 - u, b.cz() - v};
		};
	}

	static int length(Layout.Trial t) {
		return (t.side().dz != 0 ? t.box().sz() : t.box().sx()) - 2;
	}

	static int halfWidth(Layout.Trial t) {
		return ((t.side().dz != 0 ? t.box().sx() : t.box().sz()) - 2) / 2;
	}

	static String title(Layout.TrialKind k) {
		return switch (k) {
			case PARCOURS -> "Épreuve d'agilité";
			case MEMOIRE -> "Épreuve des runes";
			case ORBES -> "Épreuve de vitesse";
		};
	}

	static String rules(Layout.TrialKind k) {
		return switch (k) {
			case PARCOURS -> "Saute de plateforme en plateforme jusqu'à la dalle d'or. Une chute te ramène au dernier point de repos (bloc lumineux).";
			case MEMOIRE -> "Monte sur la pierre du centre : les runes s'allument dans un ordre. Marche dessus dans le même ordre. Trois manches.";
			case ORBES -> "Monte sur la pierre de départ, puis touche toutes les orbes avant la fin du temps.";
		};
	}

	// ------------------------------------------------------------------ construction

	void build(DungeonInstance.BlockSetter s, Decor.Style st, Random r) {
		int oy = d.origin.getY();
		for (T t : list) {
			Layout.Trial tr = t.def;
			Layout.Box b = tr.box();
			boolean parc = tr.kind() == Layout.TrialKind.PARCOURS;
			int bottom = parc ? oy - 8 : oy;
			// Coque.
			for (int x = b.x0(); x <= b.x1(); x++) {
				for (int z = b.z0(); z <= b.z1(); z++) {
					boolean edge = x == b.x0() || x == b.x1() || z == b.z0() || z == b.z1();
					s.set(x, bottom, z, parc ? st.wall() : st.floor()[r.nextInt(st.floor().length)]);
					s.set(x, oy + b.h() + 1, z, st.ceiling());
					for (int y = bottom + 1; y <= oy + b.h(); y++) {
						BlockState w = (y - oy) % 4 == 3 && (x + z) % 5 == 0 ? st.light() : (y == oy + 1 ? st.wallAlt() : st.wall());
						s.set(x, y, z, edge ? w : Blocks.AIR.defaultBlockState());
					}
					if (parc && !edge) s.set(x, bottom + 1, z, st.pit());
				}
			}
			int len = length(tr), hw = halfWidth(tr);
			switch (tr.kind()) {
				case PARCOURS -> buildParcours(t, s, st, r, oy, len, hw);
				case MEMOIRE -> buildRunes(t, s, st, oy, len);
				case ORBES -> buildOrbs(t, s, st, r, oy, len, hw);
			}
			// Suspensions au plafond.
			for (int k = 0; k < 6; k++) {
				int[] c = at(tr, 2 + r.nextInt(Math.max(1, len - 4)), r.nextInt(2 * hw - 1) - hw + 1);
				s.set(c[0], oy + b.h(), c[1], st.hanging());
			}
		}
	}

	private void buildParcours(T t, DungeonInstance.BlockSetter s, Decor.Style st, Random r, int oy, int len, int hw) {
		Layout.Trial tr = t.def;
		// Départ : 4 rangées de sol.
		for (int u = 0; u < 4; u++)
			for (int v = -hw; v <= hw; v++) {
				int[] c = at(tr, u, v);
				s.set(c[0], oy, c[1], st.trim());
			}
		int[] c0 = at(tr, 1, 0);
		t.start = new Vec3(c0[0] + 0.5, oy + 1, c0[1] + 0.5);
		int lvl = d.def.level();
		int maxGap = lvl < 30 ? 2 : 3;
		int u = 3, v = 0, y = oy, n = 0;
		int mid = (len - 8) / 2 + 4;
		boolean cpDone = false;
		while (u < len - 7) {
			int up = r.nextInt(3) - 1;
			if (y + up < oy || y + up > oy + 4) up = 0;
			int gap = 1 + r.nextInt(up > 0 ? Math.min(2, maxGap) : maxGap);
			int dv = r.nextInt(3) - 1;
			if (gap == maxGap) dv = 0;
			v = Math.max(-hw + 2, Math.min(hw - 2, v + dv * 2));
			u += gap + 1;
			y += up;
			boolean big = lvl < 40 || r.nextInt(3) == 0;
			boolean cp = !cpDone && u >= mid;
			int size = cp ? 3 : big ? 2 : 1;
			for (int du = 0; du < size; du++)
				for (int dw = 0; dw < size; dw++) {
					int[] c = at(tr, u + du, v + dw - (size == 3 ? 1 : 0));
					s.set(c[0], y, c[1], cp && du == 1 && dw == 1 ? st.light() : st.trim());
					// Pilier jusqu'au fond, un sur deux.
					if (n % 2 == 0 && du == 0 && dw == 0) for (int yy = oy - 6; yy < y; yy++) s.set(c[0], yy, c[1], st.pillar());
				}
			if (cp) {
				cpDone = true;
				int[] c = at(tr, u + 1, v);
				t.checkpoint = new Vec3(c[0] + 0.5, y + 1, c[1] + 0.5);
				u += 2;
			} else u += size - 1;
			n++;
		}
		// Arrivée : 4 rangées à la hauteur de la dernière plateforme, dalle d'or au milieu.
		for (int uu = len - 4; uu < len; uu++)
			for (int vv = -hw; vv <= hw; vv++) {
				int[] c = at(tr, uu, vv);
				s.set(c[0], y, c[1], st.trim());
				for (int yy = oy - 6; yy < y; yy++) s.set(c[0], yy, c[1], st.wall());
			}
		int[] p = at(tr, len - 2, 0);
		t.pad = new BlockPos(p[0], y, p[1]);
		s.set(p[0], y, p[1], Blocks.GOLD_BLOCK.defaultBlockState());
		s.set(p[0], y + 1, p[1], Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE.defaultBlockState());
	}

	private void buildRunes(T t, DungeonInstance.BlockSetter s, Decor.Style st, int oy, int len) {
		Layout.Trial tr = t.def;
		int cu = len / 2;
		BlockState[] colors = {Blocks.GOLD_BLOCK.defaultBlockState(), Blocks.EMERALD_BLOCK.defaultBlockState(), Blocks.LAPIS_BLOCK.defaultBlockState(),
				Blocks.REDSTONE_BLOCK.defaultBlockState()};
		int[][] offs = {{-5, 0}, {0, 5}, {5, 0}, {0, -5}};
		for (int k = 0; k < 4; k++) {
			int[] c = at(tr, cu + offs[k][0], offs[k][1]);
			t.runes[k] = new BlockPos(c[0], oy, c[1]);
			for (int a = -1; a <= 1; a++)
				for (int b = -1; b <= 1; b++) {
					int[] cc = at(tr, cu + offs[k][0] + a, offs[k][1] + b);
					s.set(cc[0], oy, cc[1], colors[k]);
				}
			// Totem de la même couleur derrière la rune.
			int[] tt = at(tr, cu + offs[k][0] * 7 / 5, offs[k][1] * 7 / 5);
			s.set(tt[0], oy + 1, tt[1], st.pillar());
			s.set(tt[0], oy + 2, tt[1], colors[k]);
		}
		int[] c = at(tr, cu, 0);
		t.startPad = new BlockPos(c[0], oy, c[1]);
		s.set(c[0], oy, c[1], Blocks.LODESTONE.defaultBlockState());
	}

	private void buildOrbs(T t, DungeonInstance.BlockSetter s, Decor.Style st, Random r, int oy, int len, int hw) {
		Layout.Trial tr = t.def;
		// Obstacles : piliers et murets.
		for (int k = 0; k < 14; k++) {
			int u = 3 + r.nextInt(len - 5), v = r.nextInt(2 * hw - 1) - hw + 1;
			int h = 1 + r.nextInt(3);
			int[] c = at(tr, u, v);
			for (int y = 1; y <= h; y++) s.set(c[0], oy + y, c[1], st.pillar());
			if (r.nextBoolean()) {
				int[] c2 = at(tr, u + 1, v);
				s.set(c2[0], oy + 1, c2[1], st.wallAlt());
			}
		}
		// Orbes : certaines en hauteur, sur un podium d'un bloc.
		for (int k = 0; k < 7; k++) {
			int u = 3 + (k * (len - 5)) / 7 + r.nextInt(2), v = r.nextInt(2 * hw - 3) - hw + 2;
			int[] c = at(tr, u, v);
			boolean high = k % 3 == 1;
			if (high) s.set(c[0], oy + 1, c[1], st.trim());
			for (int y = high ? 2 : 1; y <= 4; y++) s.set(c[0], oy + y, c[1], Blocks.AIR.defaultBlockState());
			t.orbs.add(new Vec3(c[0] + 0.5, oy + (high ? 2.5 : 1.5), c[1] + 0.5));
		}
		t.got = new boolean[t.orbs.size()];
		int[] c = at(tr, 1, 0);
		t.startPad = new BlockPos(c[0], oy, c[1]);
		s.set(c[0], oy, c[1], Blocks.LODESTONE.defaultBlockState());
		for (int y = 1; y <= 3; y++) s.set(c[0], oy + y, c[1], Blocks.AIR.defaultBlockState());
	}

	// ------------------------------------------------------------------ déroulement

	boolean inside(T t, ServerPlayer p) {
		Layout.Box b = t.def.box();
		return p.level() == d.level && b.inside(p.getX(), p.getZ(), 0) && p.getY() > d.origin.getY() - 12 && p.getY() < d.origin.getY() + b.h() + 2;
	}

	static boolean onBlock(ServerPlayer p, BlockPos pos, double r) {
		return Math.abs(p.getX() - (pos.getX() + 0.5)) <= r && Math.abs(p.getZ() - (pos.getZ() + 0.5)) <= r && Math.abs(p.getY() - (pos.getY() + 1)) < 0.6;
	}

	void tick() {
		if (list.isEmpty()) return;
		List<ServerPlayer> ps = d.players();
		for (T t : list) {
			List<ServerPlayer> in = new ArrayList<>();
			for (ServerPlayer p : ps) if (inside(t, p)) in.add(p);
			for (ServerPlayer p : in) {
				if (t.greeted.add(p.getUUID())) {
					com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ " + title(t.def.kind()) + " ").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
							.append(Component.literal("(facultative) ").withStyle(ChatFormatting.GRAY))
							.append(Component.literal(rules(t.def.kind())).withStyle(ChatFormatting.YELLOW)));
				}
			}
			switch (t.def.kind()) {
				case PARCOURS -> tickParcours(t, in);
				case MEMOIRE -> tickRunes(t, in);
				case ORBES -> tickOrbs(t, in);
			}
			if (t.bar != null && in.isEmpty() && t.phase == 0) {
				t.bar.removeAllPlayers();
				t.bar = null;
			}
		}
	}

	private void tickParcours(T t, List<ServerPlayer> in) {
		int oy = d.origin.getY();
		long now = d.level.getGameTime();
		if (t.pad != null && now % 6 == 0)
			d.level.sendParticles(ParticleTypes.END_ROD, t.pad.getX() + 0.5, t.pad.getY() + 1.5, t.pad.getZ() + 0.5, 2, 0.2, 0.4, 0.2, 0.01);
		for (ServerPlayer p : in) {
			if (t.checkpoint != null && p.position().distanceToSqr(t.checkpoint) < 2.5 && !t.lastCp.containsKey(p.getUUID())) {
				t.lastCp.put(p.getUUID(), t.checkpoint);
				p.sendOverlayMessage(Component.literal("Point de repos atteint !").withStyle(ChatFormatting.AQUA));
				d.level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1f, 1.5f);
			}
			if (p.getY() < oy - 1.5) {
				Vec3 back = t.lastCp.getOrDefault(p.getUUID(), t.start);
				DungeonInstance.tp(p, d.level, back.x, back.y, back.z);
				p.resetFallDistance();
				p.sendOverlayMessage(Component.literal("Raté ! Retour au point de repos.").withStyle(ChatFormatting.RED));
				continue;
			}
			if (t.pad != null && onBlock(p, t.pad, 1.0)) win(t, p);
		}
	}

	private void showRune(T t, int k) {
		BlockPos r = t.runes[k];
		DustParticleOptions dust = new DustParticleOptions(RUNE_COLORS[k], 2f);
		for (int y = 0; y < 6; y++) d.level.sendParticles(dust, r.getX() + 0.5, r.getY() + 1 + y * 0.5, r.getZ() + 0.5, 6, 0.6, 0.1, 0.6, 0);
		d.level.playSound(null, r.above(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.5f, 0.6f + k * 0.3f);
	}

	private void tickRunes(T t, List<ServerPlayer> in) {
		if (in.isEmpty()) {
			if (t.phase != 0) {
				t.phase = 0;
				t.seq.clear();
			}
			return;
		}
		long now = d.level.getGameTime();
		if (t.phase == 0) {
			if (now % 10 == 0) d.level.sendParticles(ParticleTypes.ENCHANT, t.startPad.getX() + 0.5, t.startPad.getY() + 1.5, t.startPad.getZ() + 0.5, 8, 0.3, 0.5, 0.3, 0.5);
			for (ServerPlayer p : in) {
				if (onBlock(p, t.startPad, 0.7)) {
					t.seq.clear();
					t.round = 0;
					for (int k = 0; k < 3; k++) t.seq.add(d.level.getRandom().nextInt(4));
					startShow(t, in);
					break;
				}
			}
			return;
		}
		if (t.phase == 1) {
			// Démonstration : une rune toutes les 16 ticks.
			if (++t.timer % 16 == 0) {
				if (t.step < t.seq.size()) showRune(t, t.seq.get(t.step++));
				else {
					t.phase = 2;
					t.step = 0;
					t.timer = 0;
					t.onRune.clear();
					for (ServerPlayer p : in) p.sendOverlayMessage(Component.literal("À vous ! Marchez sur les runes dans le même ordre.").withStyle(ChatFormatting.GOLD));
				}
			}
			return;
		}
		// Saisie.
		if (++t.timer > 20 * 25) {
			fail(t, in, "Trop lent !");
			return;
		}
		for (ServerPlayer p : in) {
			int on = -1;
			for (int k = 0; k < 4; k++) if (onBlock(p, t.runes[k], 1.6)) on = k;
			Integer prev = t.onRune.put(p.getUUID(), on);
			if (on < 0 || (prev != null && prev == on)) continue;
			if (on != t.seq.get(t.step)) {
				fail(t, in, "Mauvaise rune !");
				return;
			}
			showRune(t, on);
			if (++t.step >= t.seq.size()) {
				t.round++;
				if (t.round >= 3) {
					for (ServerPlayer q : in) win(t, q);
					t.phase = 0;
					t.seq.clear();
					return;
				}
				t.seq.add(d.level.getRandom().nextInt(4));
				for (ServerPlayer q : in) q.sendOverlayMessage(Component.literal("Manche " + (t.round + 1) + " / 3").withStyle(ChatFormatting.GREEN));
				startShow(t, in);
				return;
			}
		}
	}

	private void startShow(T t, List<ServerPlayer> in) {
		t.phase = 1;
		t.step = 0;
		t.timer = 0;
		for (ServerPlayer p : in) p.sendOverlayMessage(Component.literal("Regardez bien… (" + t.seq.size() + " runes)").withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	private void fail(T t, List<ServerPlayer> in, String why) {
		t.phase = 0;
		t.seq.clear();
		if (t.got != null) java.util.Arrays.fill(t.got, false);
		for (ServerPlayer p : in) p.sendOverlayMessage(Component.literal(why + " Retourne sur la pierre de départ pour réessayer.").withStyle(ChatFormatting.RED));
		if (!in.isEmpty()) d.level.playSound(null, in.get(0).blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 1f, 0.8f);
		if (t.bar != null) {
			t.bar.removeAllPlayers();
			t.bar = null;
		}
	}

	private void tickOrbs(T t, List<ServerPlayer> in) {
		long now = d.level.getGameTime();
		if (t.phase == 0) {
			if (now % 10 == 0 && t.startPad != null)
				d.level.sendParticles(ParticleTypes.ENCHANT, t.startPad.getX() + 0.5, t.startPad.getY() + 1.5, t.startPad.getZ() + 0.5, 8, 0.3, 0.5, 0.3, 0.5);
			for (ServerPlayer p : in) {
				if (onBlock(p, t.startPad, 0.7)) {
					t.phase = 1;
					java.util.Arrays.fill(t.got, false);
					t.timeLeft = 20 * (30 + 2 * Math.max(0, in.size() - 1));
					t.bar = new ServerBossEvent(UUID.randomUUID(), Component.literal("Orbes"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
					for (ServerPlayer q : in) q.sendOverlayMessage(Component.literal("Partez ! Touchez toutes les orbes !").withStyle(ChatFormatting.GOLD));
					d.level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 1f, 1.2f);
					break;
				}
			}
			return;
		}
		if (in.isEmpty() || --t.timeLeft <= 0) {
			fail(t, in, "Temps écoulé !");
			return;
		}
		int got = 0;
		for (int k = 0; k < t.orbs.size(); k++) {
			Vec3 o = t.orbs.get(k);
			if (t.got[k]) {
				got++;
				continue;
			}
			if (now % 4 == 0) {
				d.level.sendParticles(ParticleTypes.END_ROD, o.x, o.y, o.z, 2, 0.15, 0.15, 0.15, 0.01);
				d.level.sendParticles(new DustParticleOptions(0xFFD700, 1.6f), o.x, o.y, o.z, 3, 0.2, 0.2, 0.2, 0);
			}
			for (ServerPlayer p : in) {
				if (p.position().add(0, 0.9, 0).distanceToSqr(o) < 1.7 * 1.7) {
					t.got[k] = true;
					got++;
					d.level.playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1f, 0.8f + got * 0.1f);
					break;
				}
			}
		}
		if (t.bar != null) {
			t.bar.setName(Component.literal("Orbes " + got + " / " + t.orbs.size() + " — " + (t.timeLeft / 20) + " s"));
			t.bar.setProgress(Math.max(0, Math.min(1, t.timeLeft / (20f * 30))));
			for (ServerPlayer p : in) if (!t.bar.getPlayers().contains(p)) t.bar.addPlayer(p);
		}
		if (got == t.orbs.size()) {
			for (ServerPlayer p : in) win(t, p);
			t.phase = 0;
			if (t.bar != null) {
				t.bar.removeAllPlayers();
				t.bar = null;
			}
		}
	}

	/** Épreuve réussie : un trésor, une seule fois par joueur et par partie. */
	void win(T t, ServerPlayer p) {
		if (!t.rewarded.add(p.getUUID())) return;
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✔ " + title(t.def.kind()) + " réussie !").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
		d.level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 1.2f);
		d.level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 30, 0.5, 0.8, 0.5, 0.3);
		int lvl = d.def.level();
		com.carlostm2.rpgmod.item.Economy.give(p, lvl * lvl + 60);
		List<ItemStack> chest = new ArrayList<>();
		com.carlostm2.rpgmod.item.LootBags.addTo(chest, lvl >= 60 || d.level.getRandom().nextFloat() < 0.25f
				? com.carlostm2.rpgmod.item.LootBags.Tier.COFFRET : com.carlostm2.rpgmod.item.LootBags.Tier.SAC);
		if (d.level.getRandom().nextFloat() < 0.5f) com.carlostm2.rpgmod.item.LootBags.addTo(chest, com.carlostm2.rpgmod.item.LootBags.Tier.BOURSE);
		com.carlostm2.rpgmod.item.SlotMachine.play(p, title(t.def.kind()), chest);
		com.carlostm2.rpgmod.title.Titles.count(p, "epreuves", 1);
	}

	void close() {
		for (T t : list) if (t.bar != null) t.bar.removeAllPlayers();
	}

	/** Autotest : passe dans chaque épreuve, fait tourner sa logique, puis la valide. */
	String test(ServerPlayer p) {
		StringBuilder sb = new StringBuilder();
		for (T t : list) {
			Vec3 at = t.def.kind() == Layout.TrialKind.PARCOURS ? t.start : Vec3.atBottomCenterOf(t.startPad.above());
			DungeonInstance.tp(p, d.level, at.x, at.y, at.z);
			for (int k = 0; k < 40; k++) tick();
			win(t, p);
			sb.append(t.def.kind()).append(t.rewarded.contains(p.getUUID()) ? " ok " : " ÉCHEC ");
		}
		return sb.toString().trim();
	}
}
