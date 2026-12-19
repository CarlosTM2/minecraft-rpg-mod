package com.carlostm2.rpgmod.event;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.FreeGear;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.Loot;
import com.carlostm2.rpgmod.mob.Champions;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.world.MobLevels;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Quêtes quotidiennes du « Système » (façon Solo Leveling) : chaque jour, trois tâches. Les trois faites, la
 * récompense tombe aussitôt, plus forte à chaque jour d'affilée (jusqu'à +50 %).
 */
public final class Daily {
	public static final AttachmentType<DailyData> DATA = AttachmentRegistry.create(RpgMod.id("quotidien"), b -> b
			.persistent(DailyData.CODEC)
			.initializer(() -> DailyData.EMPTY)
			.copyOnDeath()
			.syncWith(DailyData.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/** Tâches possibles : id, libellé (avec %d pour l'objectif), objectif min/max. */
	public enum Task {
		TUER("tuer", "Abattre %d monstres", 30, 50),
		FORTS("forts", "Abattre %d monstres de ton niveau ou plus", 8, 15),
		CHAMPION("champion", "Vaincre %d champion", 1, 1),
		INSTANCE("instance", "Finir %d donjon, portail ou raid", 1, 1),
		PRIME("prime", "Remplir %d prime de royaume", 1, 1),
		COFFRE("coffre", "Ouvrir %d coffres de bâtiments", 2, 3),
		RECOLTE("recolte", "Récolter %d ressources de métier (minerai, bois, herbes, poissons, cultures)", 40, 80),
		ARTISAN("artisan", "Fabriquer %d objets à un établi de métier", 3, 6),
		MONDE("monde", "Abattre %d monstres dans un monde des Seuils (Plan, Ombres, Abysses profondes)", 20, 40);

		public final String id, label;
		public final int min, max;

		Task(String id, String label, int min, int max) {
			this.id = id;
			this.label = label;
			this.min = min;
			this.max = max;
		}

		public static Task byId(String id) {
			for (Task t : values()) if (t.id.equals(id)) return t;
			return TUER;
		}

		public String text(int goal) {
			String s = String.format(label, goal);
			return goal > 1 ? s.replace("champion", "champions").replace("prime de", "primes de").replace("donjon, portail ou raid", "donjons, portails ou raids") : s;
		}
	}

	private Daily() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 100 != 0) return;
			for (ServerPlayer p : server.getPlayerList().getPlayers()) ensure(p);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(source.getEntity() instanceof ServerPlayer p) || !(entity instanceof Mob m) || !(entity instanceof Enemy)) return;
			progress(p, Task.TUER, 1);
			if (MobLevels.get(m) >= RpgAttachments.get(p).level()) progress(p, Task.FORTS, 1);
			if (Champions.is(m)) progress(p, Task.CHAMPION, 1);
			var dim = m.level().dimension();
			if (dim == com.carlostm2.rpgmod.world.PlanElementaire.DIM || dim == com.carlostm2.rpgmod.world.RoyaumeOmbres.DIM
					|| dim == com.carlostm2.rpgmod.world.AbyssesProfondes.DIM) progress(p, Task.MONDE, 1);
		});
	}

	public static DailyData data(Player p) {
		return ((AttachmentTarget) p).getAttachedOrElse(DATA, DailyData.EMPTY);
	}

	static long today() {
		return LocalDate.now(ZoneId.of("Europe/Paris")).toEpochDay();
	}

	/** Donne les quêtes du jour si besoin. */
	public static void ensure(ServerPlayer p) {
		if (!RpgAttachments.get(p).hasClass()) return;
		DailyData d = data(p);
		long day = today();
		if (d.day() == day) return;
		int streak = d.claimed() && d.day() == day - 1 ? d.streak() : 0;
		RandomSource r = p.getRandom();
		List<Task> pool = new ArrayList<>(List.of(Task.values()));
		java.util.Collections.shuffle(pool, new java.util.Random(r.nextLong()));
		// Toujours une tâche de chasse, puis deux autres.
		// Toujours une tâche de métier (récolte ou artisanat), puis une autre au hasard.
		pool.remove(Task.TUER);
		// La tâche des mondes ne sort que pour ceux qui ont franchi le premier Seuil.
		if (!com.carlostm2.rpgmod.event.Discoveries.known(p, "plan_elementaire")) pool.remove(Task.MONDE);
		Task job = r.nextBoolean() ? Task.RECOLTE : Task.ARTISAN;
		pool.remove(Task.RECOLTE);
		pool.remove(Task.ARTISAN);
		List<Task> chosen = new ArrayList<>(List.of(Task.TUER, job, pool.get(0)));
		List<String> ids = new ArrayList<>();
		List<Integer> goals = new ArrayList<>(), prog = new ArrayList<>();
		for (Task t : chosen) {
			ids.add(t.id);
			goals.add(t.min + r.nextInt(t.max - t.min + 1));
			prog.add(0);
		}
		DailyData nd = new DailyData(day, ids, goals, prog, false, streak);
		((AttachmentTarget) p).setAttached(DATA, nd);
		window(p, nd);
	}

	/** Fenêtre du Système dans le chat. */
	public static void window(ServerPlayer p, DailyData d) {
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("┌─────────── [ SYSTÈME ] ───────────┐").withStyle(ChatFormatting.AQUA));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("  Quêtes quotidiennes — préparation de l'Éveillé").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
		for (int i = 0; i < d.tasks().size(); i++) {
			Task t = Task.byId(d.tasks().get(i));
			boolean ok = d.progress().get(i) >= d.goals().get(i);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("  " + (ok ? "✔ " : "□ ") + t.text(d.goals().get(i)) + "  [" + d.progress().get(i) + "/" + d.goals().get(i) + "]")
					.withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.GRAY));
		}
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("  Récompense : pièces, XP, et un objet. Série en cours : " + d.streak() + " jour(s).").withStyle(ChatFormatting.DARK_AQUA));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("└────────────────────────────────┘").withStyle(ChatFormatting.AQUA));
	}

	public static void progress(ServerPlayer p, Task task, int amount) {
		DailyData d = data(p);
		if (d.day() != today() || d.claimed()) return;
		int i = d.tasks().indexOf(task.id);
		if (i < 0 || d.progress().get(i) >= d.goals().get(i)) return;
		d = d.add(i, amount);
		((AttachmentTarget) p).setAttached(DATA, d);
		if (d.progress().get(i) >= d.goals().get(i)) {
			p.sendOverlayMessage(Component.literal("[SYSTÈME] Tâche accomplie : " + task.text(d.goals().get(i))).withStyle(ChatFormatting.AQUA));
		}
		if (d.allDone()) reward(p, d);
	}

	/** Appelé par les compteurs de titres (donjons, portails, raids, primes…). */
	public static void onCount(ServerPlayer p, String key, int amount) {
		if (amount <= 0) return;
		switch (key) {
			case "donjons", "portails", "raids" -> progress(p, Task.INSTANCE, amount);
			case "primes" -> progress(p, Task.PRIME, amount);
			case "coffres" -> progress(p, Task.COFFRE, amount);
			case "recoltes" -> progress(p, Task.RECOLTE, amount);
			case "crafts" -> progress(p, Task.ARTISAN, amount);
			default -> {
			}
		}
	}

	private static void reward(ServerPlayer p, DailyData d) {
		DailyData nd = d.claim();
		((AttachmentTarget) p).setAttached(DATA, nd);
		int lvl = Math.max(1, RpgAttachments.get(p).level());
		double bonus = 1 + Math.min(0.5, 0.1 * d.streak());
		int coins = (int) ((300 + lvl * lvl * 5) * bonus);
		Economy.give(p, coins);
		Progression.addXp(p, (int) (Progression.xpToNext(lvl) / 3 * bonus));
		RandomSource r = p.getRandom();
		ItemRarity rarity = Loot.rollRarity(r, lvl, 40 + 10 * nd.streak());
		if (rarity.ordinal() < ItemRarity.RARE.ordinal()) rarity = ItemRarity.RARE;
		if (rarity.ordinal() > ItemRarity.LEGENDAIRE.ordinal()) rarity = ItemRarity.LEGENDAIRE;
		ItemStack prize = FreeGear.armor(r.nextInt(4), lvl, rarity, r);
		if (!p.getInventory().add(prize) && !prize.isEmpty()) p.spawnAtLocation((net.minecraft.server.level.ServerLevel) p.level(), prize);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("[SYSTÈME] Quêtes quotidiennes terminées ! +" + Economy.format(coins) + ", XP, et ")
				.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD).append(prize.getHoverName()));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("[SYSTÈME] Série : " + nd.streak() + " jour(s) d'affilée (récompense +" + Math.round(Math.min(50, 10 * nd.streak())) + " % demain).")
				.withStyle(ChatFormatting.DARK_AQUA));
		p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 1.3f);
		com.carlostm2.rpgmod.title.Titles.count(p, "quotidiens", 1);
		if (nd.streak() >= 7) com.carlostm2.rpgmod.title.Titles.count(p, "serie_7", 1);
	}
}
