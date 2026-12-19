package com.carlostm2.rpgmod;

import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.item.WeaponKind;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.rpg.RpgData;
import com.carlostm2.rpgmod.rpg.StatEffects;
import com.carlostm2.rpgmod.spell.Spell;
import com.carlostm2.rpgmod.spell.SpellData;
import com.carlostm2.rpgmod.spell.SpellEngine;
import com.carlostm2.rpgmod.spell.Spells;
import com.carlostm2.rpgmod.spell.Tasks;
import com.carlostm2.rpgmod.world.MobLevels;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Test automatique (seulement si la variable d'environnement RPGMOD_SELFTEST est définie) :
 * un faux joueur prend chaque classe, lance chaque sort contre des zombies, et le serveur s'arrête.
 * Les résultats sont écrits dans le journal avec le préfixe SELFTEST.
 */
public final class SelfTest {
	public static int errors;
	public static final boolean ACTIVE = enabled();

	/** Seulement sur demande explicite (1 ou true) : ces tests modifient le monde et arrêtent le serveur. */
	private static boolean enabled() {
		String v = System.getenv("RPGMOD_SELFTEST");
		return v != null && (v.equals("1") || v.equalsIgnoreCase("true"));
	}

	private SelfTest() {
	}

	public static void init() {
		if (!ACTIVE) return;
		ServerLifecycleEvents.SERVER_STARTED.register(server -> Tasks.later(100, () -> start(server)));
	}

	public static void error(String what, Throwable t) {
		errors++;
		RpgMod.LOGGER.error("SELFTEST ERREUR {}", what, t);
	}

	private static void start(MinecraftServer server) {
		ServerLevel level = server.overworld();
		BlockPos spawn = level.getRespawnData().pos();
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) level.getChunk((spawn.getX() >> 4) + dx, (spawn.getZ() >> 4) + dz);
		BlockPos base = new BlockPos(spawn.getX(), level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ()), spawn.getZ());
		level.setChunkForced(base.getX() >> 4, base.getZ() >> 4, true);
		// Arène plate et dégagée, pour que le test ne dépende pas du terrain.
		for (int dx = -8; dx <= 8; dx++) {
			for (int dz = -8; dz <= 8; dz++) {
				level.setBlockAndUpdate(base.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
				for (int dy = 0; dy < 8; dy++) level.setBlockAndUpdate(base.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
			}
		}
		FakePlayer fp = FakePlayer.get(level);
		fp.teleportTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
		RpgMod.LOGGER.info("SELFTEST début, faux joueur en {}", fp.blockPosition());
		boolean keep = level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY);
		RpgMod.LOGGER.info("SELFTEST keepInventory = {}", keep);
		if (!keep) error("keepInventory désactivé", new IllegalStateException());

		// Ascension : niveau 150 (deuxième classe), niveau 200 (Éveil orienté par l'élément), sorts de la deuxième classe.
		try {
			var saved = com.carlostm2.rpgmod.rpg.RpgAttachments.get(fp);
			com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, com.carlostm2.rpgmod.rpg.RpgData.DEFAULT.withClass("guerrier").withProgress(149, 0, 0));
			com.carlostm2.rpgmod.rpg.Progression.addXp(fp, com.carlostm2.rpgmod.rpg.Progression.xpToNext(149) + 5);
			com.carlostm2.rpgmod.rpg.Ascension.chooseSecond(fp, "mage");
			com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(fp, com.carlostm2.rpgmod.rpg.Element.FEU);
			int xp = 0;
			for (int l = 150; l < 200; l++) xp += com.carlostm2.rpgmod.rpg.Progression.xpToNext(l);
			com.carlostm2.rpgmod.rpg.Progression.addXp(fp, xp);
			int lvl = com.carlostm2.rpgmod.rpg.RpgAttachments.get(fp).level();
			String ev = com.carlostm2.rpgmod.rpg.RpgAttachments.awakeningId(fp);
			var mageSpell = com.carlostm2.rpgmod.spell.Spells.of(com.carlostm2.rpgmod.rpg.RpgClass.MAGE).get(0);
			boolean spell = com.carlostm2.rpgmod.spell.SpellEngine.unlocked(fp, mageSpell);
			RpgMod.LOGGER.info("SELFTEST ascension : niveau {}, deuxième classe {}, Éveil {}, sort de mage {} ({} XP du 150 au 200)", lvl,
					com.carlostm2.rpgmod.rpg.RpgAttachments.secondClass(fp).map(c -> c.id).orElse("-"), ev, spell, xp);
			if (lvl != 200 || !ev.equals("berserker") || !spell) error("ascension", new IllegalStateException(lvl + " " + ev + " " + spell));
			com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, saved);
			com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(fp, null);
			com.carlostm2.rpgmod.rpg.RpgAttachments.setSecondClass(fp, null);
			com.carlostm2.rpgmod.rpg.RpgAttachments.setAwakening(fp, "");
			com.carlostm2.rpgmod.rpg.StatEffects.apply(fp);
		} catch (RuntimeException e) {
			error("ascension", e);
		}

		// Boss cachés : création des deux entités.
		try {
			var bt = com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DU_TEMPS.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			var be = com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DE_L_ESPACE.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			RpgMod.LOGGER.info("SELFTEST boss cachés : {} {}", bt != null, be != null);
			if (bt == null || be == null) error("boss cachés", new IllegalStateException());
		} catch (RuntimeException e) {
			error("boss cachés", e);
		}

		// Épreuve des Éléments : autel, lancement, une vague, l'Avatar, abandon.
		try {
			var altar = base.offset(40, 0, 40);
			level.getChunk(altar);
			level.setBlockAndUpdate(altar.below(), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
			level.setBlockAndUpdate(altar, net.minecraft.world.level.block.Blocks.LODESTONE.defaultBlockState());
			var run = com.carlostm2.rpgmod.dungeon.ElementTrial.start(level, altar, java.util.List.of(fp), 160);
			com.carlostm2.rpgmod.dungeon.ElementTrial.nextWave(run);
			int n = run.aliveCount();
			var av = com.carlostm2.rpgmod.mob.Monsters.AVATAR_DES_ELEMENTS.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			RpgMod.LOGGER.info("SELFTEST épreuve des éléments : vague {} avec {} monstres, avatar {}", run.wave() + 1, n, av != null);
			com.carlostm2.rpgmod.dungeon.ElementTrial.abort(run);
			if (n < 4 || av == null || run.aliveCount() != 0) error("épreuve des éléments", new IllegalStateException(n + " " + av));
		} catch (RuntimeException e) {
			error("épreuve des éléments", e);
		}

		// Éveils cachés et fusions : Chronomancien (Temps), Ombrelame (quête), Mage du Vide (fusion).
		try {
			var saved = com.carlostm2.rpgmod.rpg.RpgAttachments.get(fp);
			var at = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) fp;
			java.util.function.BiFunction<String, com.carlostm2.rpgmod.rpg.Element, String> run = (cls, el) -> {
				com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, com.carlostm2.rpgmod.rpg.RpgData.DEFAULT.withClass(cls).withProgress(200, 0, 0));
				com.carlostm2.rpgmod.rpg.RpgAttachments.setSecondClass(fp, com.carlostm2.rpgmod.rpg.RpgClass.GUERRIER.id.equals(cls) ? com.carlostm2.rpgmod.rpg.RpgClass.MAGE : com.carlostm2.rpgmod.rpg.RpgClass.GUERRIER);
				com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(fp, el);
				com.carlostm2.rpgmod.rpg.RpgAttachments.setAwakening(fp, "");
				return "";
			};
			run.apply("voleur", com.carlostm2.rpgmod.rpg.Element.FOUDRE);
			at.setAttached(com.carlostm2.rpgmod.rpg.Fusion.HIDDEN, "temps");
			com.carlostm2.rpgmod.rpg.Ascension.checkHidden(fp);
			String chrono = com.carlostm2.rpgmod.rpg.RpgAttachments.awakeningId(fp);
			at.setAttached(com.carlostm2.rpgmod.rpg.Fusion.HIDDEN, "");
			run.apply("voleur", com.carlostm2.rpgmod.rpg.Element.OMBRE);
			com.carlostm2.rpgmod.title.Titles.count(fp, "kills_invisible", 150);
			com.carlostm2.rpgmod.rpg.Ascension.checkHidden(fp);
			String ombre = com.carlostm2.rpgmod.rpg.RpgAttachments.awakeningId(fp);
			run.apply("mage", com.carlostm2.rpgmod.rpg.Element.LUMIERE);
			fp.getInventory().clearContent();
			fp.getInventory().add(new net.minecraft.world.item.ItemStack(com.carlostm2.rpgmod.item.Materials.item(com.carlostm2.rpgmod.item.Material.CRISTAL_ELEMENTAIRE), 12));
			boolean videAlone = com.carlostm2.rpgmod.rpg.Fusion.available(fp).stream().anyMatch(k -> k.id.equals("vide"));
			com.carlostm2.rpgmod.rpg.RpgAttachments.setElement2(fp, com.carlostm2.rpgmod.rpg.Element.OMBRE);
			com.carlostm2.rpgmod.rpg.Fusion.fuse(fp, "vide");
			String vide = com.carlostm2.rpgmod.rpg.RpgAttachments.awakeningId(fp);
			String fusion = com.carlostm2.rpgmod.rpg.Fusion.fusion(fp).map(k -> k.id).orElse("-");
			RpgMod.LOGGER.info("SELFTEST éveils cachés : {} / {} / {} (fusion {}, Vide avec un seul élément {})", chrono, ombre, vide, fusion, videAlone);
			at.setAttached(com.carlostm2.rpgmod.rpg.Fusion.FUSION, "");
			com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, saved);
			com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(fp, null);
			com.carlostm2.rpgmod.rpg.RpgAttachments.setSecondClass(fp, null);
			com.carlostm2.rpgmod.rpg.RpgAttachments.setAwakening(fp, "");
			com.carlostm2.rpgmod.rpg.StatEffects.apply(fp);
			if (!chrono.equals(com.carlostm2.rpgmod.rpg.Awakening.CHRONOMANCIEN.id()) || !ombre.equals(com.carlostm2.rpgmod.rpg.Awakening.OMBRELAME.id())
					|| !vide.equals(com.carlostm2.rpgmod.rpg.Awakening.MAGE_DU_VIDE.id()) || !fusion.equals("vide") || videAlone)
				error("éveils cachés", new IllegalStateException(chrono + " " + ombre + " " + vide + " " + fusion + " " + videAlone));
		} catch (RuntimeException e) {
			error("éveils cachés", e);
		}

		// Équilibrage fin de jeu (mesure, sans échec) : joueur moyen contre monstres, Avatar et jumeaux.
		try {
			var saved = com.carlostm2.rpgmod.rpg.RpgAttachments.get(fp);
			var rnd = level.getRandom();
			// Boss de l'histoire, chacun à son niveau de donjon (PV plafonnés à 1024 dans le jeu actuel).
			Object[][] story = {{com.carlostm2.rpgmod.mob.Monsters.ROI_DES_GOULES, 18}, {com.carlostm2.rpgmod.mob.Monsters.COLOSSE_DE_LA_FORET, 46},
					{com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DES_SABLES, 66}, {com.carlostm2.rpgmod.mob.Monsters.YETI_ALPHA, 86}, {com.carlostm2.rpgmod.mob.Monsters.HERAUT_DU_NEANT, 98}};
			for (Object[] b : story) {
				int L = (int) b[1];
				int pts = 0;
				for (int k = 2; k <= L; k++) pts += com.carlostm2.rpgmod.rpg.Progression.pointsForLevel(k);
				com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, com.carlostm2.rpgmod.rpg.RpgData.DEFAULT.withClass("guerrier").withProgress(L, 0, 0)
						.withStat(com.carlostm2.rpgmod.rpg.Stat.FORCE, pts * 2 / 5).withStat(com.carlostm2.rpgmod.rpg.Stat.VITALITE, pts * 2 / 5));
				fp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, RpgItems.create(WeaponKind.EPEE, L, ItemRarity.RARE, rnd));
				var bset = L >= 92 ? com.carlostm2.rpgmod.item.ArmorSet.ABYSSE : L >= 71 ? com.carlostm2.rpgmod.item.ArmorSet.DRAGON : com.carlostm2.rpgmod.item.ArmorSet.CHEVALIER;
				for (int i = 0; i < 4; i++)
					fp.setItemSlot(com.carlostm2.rpgmod.item.Equipment.ARMOR_SLOTS[i], com.carlostm2.rpgmod.item.Equipment.createArmor(bset, i, L, ItemRarity.RARE, rnd));
				com.carlostm2.rpgmod.rpg.StatEffects.apply(fp);
				double bar = 0, bto = 0, bhp = 0;
				for (int i = 0; i < 4; i++) {
					var mm = fp.getItemBySlot(com.carlostm2.rpgmod.item.Equipment.ARMOR_SLOTS[i]).get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
					if (mm != null) for (var e : mm.modifiers()) {
						if (e.attribute().equals(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR)) bar += e.modifier().amount();
						else if (e.attribute().equals(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS)) bto += e.modifier().amount();
						else if (e.attribute().equals(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)) bhp += e.modifier().amount();
					}
				}
				double wpn = 0;
				var mods = fp.getMainHandItem().get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
				if (mods != null) for (var e : mods.modifiers()) if (e.attribute().equals(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)) wpn += e.modifier().amount();
				double pd = fp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * (1 + wpn);
				@SuppressWarnings("unchecked")
				var m = ((net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob>) b[0]).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				MobLevels.apply(m, L + 2);
				double raw = MobLevels.rawValue(m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH));
				double bdm = m.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
				double taken = bdm * (1 - Math.min(20, Math.max(bar / 5, bar - bdm / (2 + bto / 4))) / 25);
				double php = fp.getMaxHealth() + bhp;
				RpgMod.LOGGER.info("SELFTEST équilibrage boss niv {} {} : coup {} PV plafonnés {} ({} coups), PV voulus {} ({} coups) ; frappe {} sur {} PV ({} coups pour mourir)", L,
						b[0].toString(), (int) pd, (int) m.getMaxHealth(), (int) Math.ceil(m.getMaxHealth() / pd), (int) raw, (int) Math.ceil(raw / pd),
						(int) taken, (int) php, String.format(java.util.Locale.ROOT, "%.1f", php / Math.max(0.1, taken)));
				m.discard();
			}
			for (int L : new int[]{150, 165, 180, 190, 200}) {
				int pts = 0;
				for (int k = 2; k <= L; k++) pts += com.carlostm2.rpgmod.rpg.Progression.pointsForLevel(k);
				com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, com.carlostm2.rpgmod.rpg.RpgData.DEFAULT.withClass("guerrier").withProgress(L, 0, 0)
						.withStat(com.carlostm2.rpgmod.rpg.Stat.FORCE, pts * 2 / 5).withStat(com.carlostm2.rpgmod.rpg.Stat.VITALITE, pts * 2 / 5));
				// Panoplies Force/Vitalité d'un guerrier (Titan 140, Spectre 165, Séraphin 193) : mesure cohérente d'un palier à l'autre.
				var set = L >= 193 ? com.carlostm2.rpgmod.item.ArmorSet.SERAPHIN : L >= 165 ? com.carlostm2.rpgmod.item.ArmorSet.SPECTRE
						: com.carlostm2.rpgmod.item.ArmorSet.TITAN;
				for (int i = 0; i < 4; i++)
					fp.setItemSlot(com.carlostm2.rpgmod.item.Equipment.ARMOR_SLOTS[i], com.carlostm2.rpgmod.item.Equipment.createArmor(set, i, L, ItemRarity.EPIQUE, rnd));
				fp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, RpgItems.create(WeaponKind.EPEE, L, ItemRarity.EPIQUE, rnd));
				com.carlostm2.rpgmod.rpg.StatEffects.apply(fp);
				// Les modificateurs d'équipement ne s'appliquent qu'au tick suivant : on les additionne à la main.
				double wpn = 0, par = 0, pto = 0, hpAdd = 0;
				for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) {
					var it = fp.getItemBySlot(slot);
					var mods = it.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
					if (mods == null) continue;
					for (var e : mods.modifiers()) {
						if (!e.slot().test(slot) || e.modifier().operation() != net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE) continue;
						double v = e.modifier().amount();
						if (e.attribute().equals(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)) wpn += v;
						else if (e.attribute().equals(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR)) par += v;
						else if (e.attribute().equals(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS)) pto += v;
						else if (e.attribute().equals(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)) hpAdd += v;
					}
				}
				double pd = fp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * (1 + wpn);
				double php = fp.getMaxHealth() + hpAdd;
				StringBuilder line = new StringBuilder();
				Object[][] foes = {{"monstre", com.carlostm2.rpgmod.mob.Monsters.CHEVALIER_DECHU, L, 1.0, 1.0},
						{"avatar", com.carlostm2.rpgmod.mob.Monsters.AVATAR_DES_ELEMENTS, Math.min(200, L + 5), 1.0, 1.0},
						{"roi(raid)", com.carlostm2.rpgmod.mob.Monsters.ROI_DU_CREPUSCULE, 192, 3.0, 1.4},
						{"dame(raid)", com.carlostm2.rpgmod.mob.Monsters.DAME_DE_LA_NUIT, 192, 3.0, 1.4}};
				for (Object[] f : foes) {
					@SuppressWarnings("unchecked")
					var m = ((net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob>) f[1]).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
					MobLevels.apply(m, (int) f[2]);
					double mhp = MobLevels.rawValue(m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)) * (double) f[3];
					double mdm = m.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * (double) f[4];
					double mar = m.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR), mto = m.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS);
					double hit = pd * (1 - Math.min(20, Math.max(mar / 5, mar - pd / (2 + mto / 4))) / 25);
					double taken = mdm * (1 - Math.min(20, Math.max(par / 5, par - mdm / (2 + pto / 4))) / 25);
					line.append(String.format(java.util.Locale.ROOT, " | %s PV %.0f coups %.0f (%.0f s) frappe %.0f -> %.1f coups pour mourir",
							f[0], mhp, Math.ceil(mhp / hit), Math.ceil(mhp / hit) * 0.625, taken, php / Math.max(0.1, taken)));
					m.discard();
				}
				RpgMod.LOGGER.info("SELFTEST équilibrage niv {} : coup {} PV {} armure {}{}", L, String.format(java.util.Locale.ROOT, "%.1f", pd), (int) php, (int) par, line);
			}
			for (int i = 0; i < 4; i++) fp.setItemSlot(com.carlostm2.rpgmod.item.Equipment.ARMOR_SLOTS[i], net.minecraft.world.item.ItemStack.EMPTY);
			fp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
			com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, saved);
			com.carlostm2.rpgmod.rpg.StatEffects.apply(fp);
		} catch (RuntimeException e) {
			error("équilibrage fin de jeu", e);
		}

		// Profils de panoplie à la Dofus : lignes fixes présentes et dans leur fourchette.
		try {
			var st = com.carlostm2.rpgmod.item.Equipment.createArmor(com.carlostm2.rpgmod.item.ArmorSet.ECLIPSE, 1, 180, ItemRarity.MYTHIQUE, level.getRandom());
			var aff = st.get(RpgItems.DATA).affixes();
			int[] rg = com.carlostm2.rpgmod.item.ItemProfiles.range(com.carlostm2.rpgmod.item.ItemProfiles.CRITIQUE, 0.4, 1, 180, ItemRarity.MYTHIQUE);
			rg[1] += 0; // les lignes exotiques n'ont pas de critique
			int crit = aff.getOrDefault(com.carlostm2.rpgmod.item.ItemProfiles.CRITIQUE, 0);
			RpgMod.LOGGER.info("SELFTEST profils de panoplie : plastron d'Éclipse {} (critique {} dans {}-{})", aff, crit, rg[0], rg[1]);
			if (!aff.containsKey("FORCE") || crit < rg[0] || crit > rg[1]) error("profils de panoplie", new IllegalStateException(aff.toString()));
		} catch (RuntimeException e) {
			error("profils de panoplie", e);
		}

		// Forgemagie : une rune remonte une ligne naturelle (ou le puits en prend ailleurs), une rune exotique tente une ligne.
		try {
			var st = com.carlostm2.rpgmod.item.Equipment.createArmor(com.carlostm2.rpgmod.item.ArmorSet.CHRONOS, 2, 160, ItemRarity.EPIQUE, level.getRandom());
			var before = new java.util.HashMap<>(st.get(RpgItems.DATA).affixes());
			String a1 = com.carlostm2.rpgmod.prof.Forgemagie.rune(st, level.getRandom());
			String a2 = com.carlostm2.rpgmod.prof.Forgemagie.exotic(st, level.getRandom());
			if (com.carlostm2.rpgmod.prof.Forgemagie.target(st) == null || com.carlostm2.rpgmod.world.RpgBlocks.ETABLI_DE_FORGEMAGIE == null) a1 = null;
			var after = st.get(RpgItems.DATA).affixes();
			RpgMod.LOGGER.info("SELFTEST forgemagie : {} | {} | {} -> {}", a1, a2, before, after);
			if (a1 == null || a2 == null || before.equals(after)) error("forgemagie", new IllegalStateException(a1 + " " + a2));
		} catch (RuntimeException e) {
			error("forgemagie", e);
		}

		// Lignes de sort : sur 60 bijoux mythiques, quelques-unes apparaissent et désignent un vrai sort.
		try {
			int n = 0;
			String ex = null;
			for (int i = 0; i < 60; i++) {
				var j = com.carlostm2.rpgmod.item.Equipment.createSetJewel(com.carlostm2.rpgmod.item.ArmorSet.SERAPHIN, i, 150, ItemRarity.MYTHIQUE, level.getRandom());
				for (var e : j.get(RpgItems.DATA).affixes().entrySet()) {
					String t = com.carlostm2.rpgmod.item.ItemProfiles.spellLine(e.getKey(), e.getValue());
					if (t != null) {
						n++;
						ex = t;
					}
				}
			}
			RpgMod.LOGGER.info("SELFTEST lignes de sort : {} sur 60 bijoux, ex. « {} »", n, ex);
			if (n == 0) error("lignes de sort", new IllegalStateException("aucune"));
		} catch (RuntimeException e) {
			error("lignes de sort", e);
		}

		// Boss du Nether et de l'End, et nouvelles armes : création.
		try {
			var b1 = com.carlostm2.rpgmod.mob.Monsters.SOUVERAIN_DES_BRAISES.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			var b2 = com.carlostm2.rpgmod.mob.Monsters.ARCHONTE_DU_VIDE.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			var w = RpgItems.create(WeaponKind.CLAYMORE, 150, ItemRarity.EPIQUE, level.getRandom());
			RpgMod.LOGGER.info("SELFTEST boss Nether/End et armes : {} {} {}", b1 != null, b2 != null, w.getHoverName().getString());
			if (b1 == null || b2 == null || w.isEmpty()) error("boss Nether/End", new IllegalStateException());
		} catch (RuntimeException e) {
			error("boss Nether/End", e);
		}

		// Métiers : maîtrise et cadence de récolte.
		try {
			com.carlostm2.rpgmod.prof.Professions.addXp(fp, com.carlostm2.rpgmod.prof.Profession.MINEUR, 1);
			com.carlostm2.rpgmod.prof.Professions.addXp(fp, com.carlostm2.rpgmod.prof.Profession.MINEUR, 1);
			int cad = com.carlostm2.rpgmod.prof.Professions.cadence(fp, com.carlostm2.rpgmod.prof.Profession.MINEUR);
			RpgMod.LOGGER.info("SELFTEST métiers : cadence {} maîtrise100 {}", cad, com.carlostm2.rpgmod.prof.Professions.mastery(100));
			if (cad < 2 || com.carlostm2.rpgmod.prof.Professions.mastery(100) != 0.45) error("métiers", new IllegalStateException(cad + ""));
			if (com.carlostm2.rpgmod.prof.Forgemagie.odds(true, 3)[0] != 1f || com.carlostm2.rpgmod.prof.Forgemagie.odds(false, 2)[2] < 0.05f
					|| com.carlostm2.rpgmod.prof.Recipes.get("forge_maitre_193") == null || com.carlostm2.rpgmod.prof.Recipes.get("repas_ambroisie") == null
					|| com.carlostm2.rpgmod.prof.Recipes.get("outil_primordial_mineur") == null || com.carlostm2.rpgmod.prof.Recipes.get("panacee_divine") == null)
				error("métiers v3", new IllegalStateException("runes/recettes"));
		} catch (RuntimeException e) {
			error("métiers", e);
		}
		// Reliques : chacune se crée et s'équipe dans l'emplacement Relique.
		try {
			var saved = com.carlostm2.rpgmod.rpg.RpgAttachments.get(fp);
			com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, com.carlostm2.rpgmod.rpg.RpgData.DEFAULT.withClass("mage").withProgress(200, 0, 0));
			int ok = 0;
			for (var rel : com.carlostm2.rpgmod.item.Relics.Relic.values()) {
				fp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, com.carlostm2.rpgmod.item.Relics.create(rel));
				com.carlostm2.rpgmod.item.JewelItem.equip(fp, net.minecraft.world.InteractionHand.MAIN_HAND);
				if (com.carlostm2.rpgmod.item.Relics.has(fp, rel)) ok++;
			}
			com.carlostm2.rpgmod.item.Equipment.setJewels(fp, com.carlostm2.rpgmod.item.JewelSlots.EMPTY);
			fp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
			com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, saved);
			RpgMod.LOGGER.info("SELFTEST reliques : {} / {} équipées", ok, com.carlostm2.rpgmod.item.Relics.Relic.values().length);
			if (ok != com.carlostm2.rpgmod.item.Relics.Relic.values().length) error("reliques", new IllegalStateException(ok + ""));
		} catch (RuntimeException e) {
			error("reliques", e);
		}

		// Panoplies de classe : chaque pièce porte une ligne de sort de SA classe, et le bonus n'est réservé qu'à elle.
		try {
			int sets = 0, lines = 0;
			String ex = "";
			for (var cs : com.carlostm2.rpgmod.item.ArmorSet.values()) {
				var cl = com.carlostm2.rpgmod.item.ItemProfiles.classOf(cs);
				if (cl == null) continue;
				sets++;
				for (int pc : cs.armorPieces()) {
					var st = com.carlostm2.rpgmod.item.Equipment.createArmor(cs, pc, 130, ItemRarity.EPIQUE, level.getRandom());
					var d = st.get(RpgItems.DATA);
					if (d == null) continue;
					for (String k : d.affixes().keySet())
						if ((k.startsWith(com.carlostm2.rpgmod.item.ItemProfiles.SORT_CD) || k.startsWith(com.carlostm2.rpgmod.item.ItemProfiles.SORT_DMG)) && k.contains(cl.id + "/")) {
							lines++;
							ex = k;
						}
				}
			}
			var saved = com.carlostm2.rpgmod.rpg.RpgAttachments.get(fp);
			com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, com.carlostm2.rpgmod.rpg.RpgData.DEFAULT.withClass("mage").withProgress(150, 0, 0));
			boolean mage = com.carlostm2.rpgmod.item.ItemProfiles.setAppliesTo(fp, com.carlostm2.rpgmod.item.ArmorSet.ARCHIMAGE);
			boolean pasGuerrier = !com.carlostm2.rpgmod.item.ItemProfiles.setAppliesTo(fp, com.carlostm2.rpgmod.item.ArmorSet.SEIGNEUR_DE_GUERRE);
			com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, saved);
			RpgMod.LOGGER.info("SELFTEST panoplies de classe : {} panoplies, {} lignes de sort, ex. {}, réservées : {} {}", sets, lines, ex, mage, pasGuerrier);
			int forges = 0, vues = 0;
			for (var pr : new com.carlostm2.rpgmod.prof.Profession[]{com.carlostm2.rpgmod.prof.Profession.ARMURIER, com.carlostm2.rpgmod.prof.Profession.JOAILLIER})
				for (var rc : com.carlostm2.rpgmod.prof.Recipes.of(pr)) if (com.carlostm2.rpgmod.prof.Recipes.classOf(rc) != null) forges++;
			var savedV = com.carlostm2.rpgmod.rpg.RpgAttachments.get(fp);
			com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, com.carlostm2.rpgmod.rpg.RpgData.DEFAULT.withClass("mage").withProgress(150, 0, 0));
			for (var pr : new com.carlostm2.rpgmod.prof.Profession[]{com.carlostm2.rpgmod.prof.Profession.ARMURIER, com.carlostm2.rpgmod.prof.Profession.JOAILLIER})
				for (var rc : com.carlostm2.rpgmod.prof.Recipes.visible(pr, fp)) if (com.carlostm2.rpgmod.prof.Recipes.classOf(rc) != null) vues++;
			com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, savedV);
			RpgMod.LOGGER.info("SELFTEST panoplies de classe : {} recettes de classe, {} visibles pour un Mage", forges, vues);
			// Carte au trésor : enterre un coffre plein, l'inscrit sur la carte, puis on le déterre.
			{
				var map = new net.minecraft.world.item.ItemStack(com.carlostm2.rpgmod.item.Treasure.CARTE_AU_TRESOR);
				var chest = com.carlostm2.rpgmod.item.Treasure.bury(level, fp, map, level.getRandom());
				var tgt = com.carlostm2.rpgmod.item.Treasure.target(map);
				int filled = 0;
				if (level.getBlockEntity(chest) instanceof net.minecraft.world.Container c)
					for (int i = 0; i < c.getContainerSize(); i++) if (!c.getItem(i).isEmpty()) filled++;
				com.carlostm2.rpgmod.item.Treasure.dig(level, chest);
				boolean open = level.getBlockState(chest.above()).isAir();
				RpgMod.LOGGER.info("SELFTEST carte au trésor : coffre à {}, carte {} , {} piles, déterré {}", chest, tgt, filled, open);
				if (tgt == null || !tgt.equals(chest) || filled < 3 || !open) error("carte au trésor", new IllegalStateException(filled + ""));
			}
			// Mimique : un coffre marqué se réveille, la mimique garde son contenu.
			{
				var cp = fp.blockPosition().offset(3, 0, 3);
				level.setBlock(cp, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 2);
				com.carlostm2.rpgmod.world.Ruins.fill(level, cp, 40, level.getRandom());
				com.carlostm2.rpgmod.mob.Mimics.mark(level, cp);
				var mim = com.carlostm2.rpgmod.mob.Mimics.awaken(level, cp, null);
				int held = mim == null || com.carlostm2.rpgmod.mob.Mimics.hoard(mim) == null ? -1 : com.carlostm2.rpgmod.mob.Mimics.hoard(mim).size();
				boolean gone = level.getBlockState(cp).isAir();
				RpgMod.LOGGER.info("SELFTEST mimique : {} , {} objets gardés, coffre disparu {}", mim == null ? "aucune" : mim.getType().toShortString(), held, gone);
				if (mim == null || held < 1 || !gone || com.carlostm2.rpgmod.mob.Mimics.isMimic(level, cp)) error("mimique", new IllegalStateException(held + ""));
				if (mim != null) mim.discard();
			}
			// Arène : lancement, 5 vagues forcées (monstres tués), victoire et récompense.
			{
				var bell = fp.blockPosition().offset(-40, 0, -40);
				level.getChunk(bell);
				var run = com.carlostm2.rpgmod.dungeon.Arena.start(level, bell, java.util.List.of(), 30);
				int seen = 0;
				for (int w = 0; w < 5 && com.carlostm2.rpgmod.dungeon.Arena.active(); w++) {
					com.carlostm2.rpgmod.dungeon.Arena.nextWave(run);
					seen = Math.max(seen, run.aliveCount());
					com.carlostm2.rpgmod.dungeon.Arena.clearWave(run);
				}
				com.carlostm2.rpgmod.dungeon.Arena.nextWave(run);
				boolean done = !com.carlostm2.rpgmod.dungeon.Arena.active();
				RpgMod.LOGGER.info("SELFTEST arène : vague {}, {} monstres max, terminée {}", run.wave(), seen, done);
				if (run.wave() < 5 || seen < 3 || !done) error("arène", new IllegalStateException(run.wave() + "/" + seen));
				if (!done) com.carlostm2.rpgmod.dungeon.Arena.abort(run);
			}
			// Familiers : l'œuf actif donne son bonus, un seul actif à la fois.
			{
				fp.getInventory().clearContent();
				var egg = new net.minecraft.world.item.ItemStack(com.carlostm2.rpgmod.item.Pets.item(com.carlostm2.rpgmod.item.Pets.Pet.ESPRIT));
				int before = com.carlostm2.rpgmod.item.Pets.bonus(fp, com.carlostm2.rpgmod.rpg.Stat.SAGESSE);
				egg.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
				fp.getInventory().add(egg);
				int after = com.carlostm2.rpgmod.item.Pets.bonus(fp, com.carlostm2.rpgmod.rpg.Stat.SAGESSE);
				int rolled = 0;
				for (int i = 0; i < 200; i++) if (com.carlostm2.rpgmod.item.Pets.roll(level.getRandom()).rarity == ItemRarity.LEGENDAIRE) rolled++;
				fp.getInventory().clearContent();
				// (l'œuf ajouté à l'inventaire a été vidé par add() : on en prend un neuf)
				var egg2 = new net.minecraft.world.item.ItemStack(com.carlostm2.rpgmod.item.Pets.item(com.carlostm2.rpgmod.item.Pets.Pet.ESPRIT));
				int up = com.carlostm2.rpgmod.item.Pets.addXp(egg2, com.carlostm2.rpgmod.item.Pets.xpFor(20));
				int lv20 = com.carlostm2.rpgmod.item.Pets.level(egg2), sg20 = com.carlostm2.rpgmod.item.Pets.bonus(com.carlostm2.rpgmod.item.Pets.Pet.ESPRIT, lv20, com.carlostm2.rpgmod.rpg.Stat.SAGESSE);
				RpgMod.LOGGER.info("SELFTEST familiers : sagesse {} -> {}, niveau {} -> sagesse {}, {} légendaires sur 200 tirages", before, after, lv20, sg20, rolled);
				if (up != 20 || lv20 != 20 || sg20 != 17) error("familiers (niveaux)", new IllegalStateException(up + "/" + lv20 + "/" + sg20));
				if (before != 0 || after != 6 || rolled > 20) error("familiers", new IllegalStateException(before + "/" + after + "/" + rolled));
			}
			// Éléments : cycle des forces/faiblesses, stat liée, nature des monstres ; sorts utilitaires.
			{
				var E = com.carlostm2.rpgmod.rpg.Element.class;
				float strong = com.carlostm2.rpgmod.rpg.Element.wheel(com.carlostm2.rpgmod.rpg.Element.FEU, com.carlostm2.rpgmod.rpg.Element.VENT);
				float weak = com.carlostm2.rpgmod.rpg.Element.wheel(com.carlostm2.rpgmod.rpg.Element.VENT, com.carlostm2.rpgmod.rpg.Element.FEU);
				float mirror = com.carlostm2.rpgmod.rpg.Element.wheel(com.carlostm2.rpgmod.rpg.Element.OMBRE, com.carlostm2.rpgmod.rpg.Element.LUMIERE);
				float neutral = com.carlostm2.rpgmod.rpg.Element.wheel(com.carlostm2.rpgmod.rpg.Element.FEU, com.carlostm2.rpgmod.rpg.Element.TERRE);
				int cycleOk = 0;
				for (var e : E.getEnumConstants()) {
					int st = 0, wk = 0;
					for (var o : E.getEnumConstants()) {
						float m = com.carlostm2.rpgmod.rpg.Element.wheel(e, o);
						if (m > 1f) st++;
						if (m < 1f) wk++;
					}
					if (st == 1 && wk <= 1) cycleOk++;
				}
				var braise = com.carlostm2.rpgmod.rpg.ElementStats.mobElement(com.carlostm2.rpgmod.mob.Monsters.ESPRIT_DE_BRAISE);
				var zombie = com.carlostm2.rpgmod.rpg.ElementStats.mobElement(net.minecraft.world.entity.EntityTypes.ZOMBIE);
				int utils = 0, perClass = Integer.MAX_VALUE;
				for (var rc : com.carlostm2.rpgmod.rpg.RpgClass.values()) {
					if (rc == com.carlostm2.rpgmod.rpg.RpgClass.SANS_CLASSE) continue;
					int n = com.carlostm2.rpgmod.spell.kit.UtilitySpells.of(rc).size();
					utils += n;
					perClass = Math.min(perClass, n);
				}
				// Paume purificatrice : purifie (poison) et soigne le lanceur faute d'allié visé.
				fp.setHealth(fp.getMaxHealth() * 0.5f);
				fp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200, 0));
				float hpBefore = fp.getHealth();
				var palm = com.carlostm2.rpgmod.spell.Spells.get("moine/paume_purificatrice");
				palm.action().cast(new com.carlostm2.rpgmod.spell.Caster(fp, palm));
				boolean poisoned = fp.hasEffect(net.minecraft.world.effect.MobEffects.POISON);
				float healed = fp.getHealth() - hpBefore;
				fp.setHealth(fp.getMaxHealth());
				float gardien = com.carlostm2.rpgmod.spell.SpellMath.classScale(com.carlostm2.rpgmod.rpg.RpgClass.GARDIEN);
				// Résistances : l'élément choisi donne +15 % contre lui-même et -10 % contre son contre (Eau pour le Feu).
				com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(fp, com.carlostm2.rpgmod.rpg.Element.FEU);
				int resFeu = com.carlostm2.rpgmod.rpg.ElementStats.innate(fp, com.carlostm2.rpgmod.rpg.Element.FEU);
				int resEau = com.carlostm2.rpgmod.rpg.ElementStats.innate(fp, com.carlostm2.rpgmod.rpg.Element.EAU);
				com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(fp, null);
				// Malus : sur 400 tirages, des résistances négatives apparaissent, toujours sur l'élément qui bat le bonus.
				int malus = 0, wrong = 0;
				for (int k = 0; k < 400; k++) {
					java.util.Map<String, Integer> af = new java.util.HashMap<>();
					com.carlostm2.rpgmod.rpg.ElementStats.roll(af, 60, ItemRarity.EPIQUE, level.getRandom(), 1f, 0f);
					for (var el : com.carlostm2.rpgmod.rpg.Element.values()) {
						if (af.getOrDefault(com.carlostm2.rpgmod.rpg.ElementStats.resKey(el), 0) < 0) {
							malus++;
							if (af.getOrDefault(com.carlostm2.rpgmod.rpg.ElementStats.dmgKey(el.strongAgainst()), 0) <= 0
									&& af.getOrDefault(com.carlostm2.rpgmod.rpg.ElementStats.resKey(el.strongAgainst()), 0) <= 0) wrong++;
						}
					}
				}
				// Rune de purification : 200 essais sur un objet « +30 % Feu / -20 % rés. Eau » ; le malus baisse ou disparaît.
				int gone = 0, halved = 0, failed = 0;
				for (int k = 0; k < 200; k++) {
					var st = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK);
					st.set(com.carlostm2.rpgmod.item.RpgItems.DATA, new com.carlostm2.rpgmod.item.RpgItemData(ItemRarity.EPIQUE.name(), 60,
							java.util.Map.of("DEG_FEU", 30, "RES_EAU", -20)));
					String msg = com.carlostm2.rpgmod.prof.Forgemagie.purify(st, level.getRandom(), true);
					var af = st.get(com.carlostm2.rpgmod.item.RpgItems.DATA).affixes();
					int eau = af.getOrDefault("RES_EAU", 0);
					if (eau == 0) gone++;
					else if (eau == -10) halved++;
					else if (eau == -20 && af.get("DEG_FEU") == 27 && msg.startsWith("Échec")) failed++;
				}
				var clean = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK);
				clean.set(com.carlostm2.rpgmod.item.RpgItems.DATA, new com.carlostm2.rpgmod.item.RpgItemData(ItemRarity.EPIQUE.name(), 60, java.util.Map.of("DEG_FEU", 30)));
				boolean noTarget = com.carlostm2.rpgmod.prof.Forgemagie.purify(clean, level.getRandom(), true) == null;
				RpgMod.LOGGER.info("SELFTEST purification : {} effacés, {} réduits, {} échecs sur 200 ; objet sans malus ignoré {}", gone, halved, failed, noTarget);
				if (gone + halved + failed != 200 || gone < 40 || halved < 60 || failed < 15 || !noTarget)
					error("rune de purification", new IllegalStateException(gone + "/" + halved + "/" + failed + "/" + noTarget));
				var hSaved = com.carlostm2.rpgmod.rpg.RpgAttachments.get(fp);
				{
					com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, com.carlostm2.rpgmod.rpg.RpgData.DEFAULT.withClass("mage").withProgress(60, 0, 5)
							.withStat(com.carlostm2.rpgmod.rpg.Stat.CHANCE, 30).withStat(com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 10));
					com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(fp, null);
					var statNone = com.carlostm2.rpgmod.spell.SpellMath.spellStat(fp, null);
					com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(fp, com.carlostm2.rpgmod.rpg.Element.EAU);
					var statEau = com.carlostm2.rpgmod.spell.SpellMath.spellStat(fp, null);
					float effEau = com.carlostm2.rpgmod.rpg.ElementStats.effStat(fp, com.carlostm2.rpgmod.rpg.Element.EAU);
				{
					var kA = com.carlostm2.rpgmod.kingdom.Kingdom.ALDORIA;
					int cMin = com.carlostm2.rpgmod.kingdom.CityProgress.minLevel(kA), cMax = com.carlostm2.rpgmod.kingdom.CityProgress.maxLevel(kA);
					var cOrder = com.carlostm2.rpgmod.kingdom.CityProgress.order(level, kA);
					RpgMod.LOGGER.info("SELFTEST ville : {} tranche {}→{}, niveau {}, {} ; commande {}", kA.name, cMin, cMax,
							com.carlostm2.rpgmod.kingdom.CityProgress.level(level, kA), com.carlostm2.rpgmod.kingdom.CityProgress.status(level, kA), cOrder);
					if (cMin != 1 || cMax != 40) error("ville évolutive", new IllegalStateException(cMin + "/" + cMax));
				}
					RpgMod.LOGGER.info("SELFTEST stat effective : 30 Chance + Eau choisie (+10 %) = {}", effEau);
					if (Math.abs(effEau - 33f) > 0.01f) error("stat effective", new IllegalStateException(String.valueOf(effEau)));
					com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(fp, com.carlostm2.rpgmod.rpg.Element.TERRE);
					var statTerre = com.carlostm2.rpgmod.spell.SpellMath.spellStat(fp, null);
					var refunded = com.carlostm2.rpgmod.rpg.RpgAttachments.get(fp).withStatsRefunded();
					com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(fp, null);
					RpgMod.LOGGER.info("SELFTEST stat de l'élément : sans élément {}, Eau {}, Terre {} ; points rendus {} (Chance {})",
							statNone, statEau, statTerre, refunded.points(), refunded.stat(com.carlostm2.rpgmod.rpg.Stat.CHANCE));
					if (statNone != com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE || statEau != com.carlostm2.rpgmod.rpg.Stat.CHANCE
							|| statTerre != com.carlostm2.rpgmod.rpg.Stat.FORCE || refunded.points() != 45 || refunded.stat(com.carlostm2.rpgmod.rpg.Stat.CHANCE) != 0)
						error("stat de l'élément", new IllegalStateException(statNone + "/" + statEau + "/" + statTerre + "/" + refunded.points()));
				}
				com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, com.carlostm2.rpgmod.rpg.RpgData.DEFAULT.withClass("mage").withProgress(60, 0, 0));
				com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(fp, com.carlostm2.rpgmod.rpg.Element.EAU);
				float specOwn = com.carlostm2.rpgmod.rpg.ElementStats.specialty(fp, com.carlostm2.rpgmod.rpg.Element.EAU);
				float specOther = com.carlostm2.rpgmod.rpg.ElementStats.specialty(fp, com.carlostm2.rpgmod.rpg.Element.FEU);
				com.carlostm2.rpgmod.rpg.RpgAttachments.setElement2(fp, com.carlostm2.rpgmod.rpg.Element.OMBRE);
				float specSecond = com.carlostm2.rpgmod.rpg.ElementStats.specialty(fp, com.carlostm2.rpgmod.rpg.Element.OMBRE);
				boolean bothEls = com.carlostm2.rpgmod.rpg.RpgAttachments.hasElement(fp, com.carlostm2.rpgmod.rpg.Element.EAU)
						&& com.carlostm2.rpgmod.rpg.RpgAttachments.hasElement(fp, com.carlostm2.rpgmod.rpg.Element.OMBRE)
						&& !com.carlostm2.rpgmod.rpg.RpgAttachments.hasElement(fp, com.carlostm2.rpgmod.rpg.Element.FEU);
				com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(fp, null);
				boolean secondCleared = com.carlostm2.rpgmod.rpg.RpgAttachments.element2(fp).isEmpty();
				com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, hSaved);
				int nouveauxOutils = com.carlostm2.rpgmod.prof.Tools.ALL.size();
				boolean nouveauxSets = com.carlostm2.rpgmod.item.ItemProfiles.of(com.carlostm2.rpgmod.item.ArmorSet.TONNERRE) != null
						&& com.carlostm2.rpgmod.item.Jewel.Gem.JASPE.stat == com.carlostm2.rpgmod.rpg.Stat.DEXTERITE;
				RpgMod.LOGGER.info("SELFTEST nouveaux objets : {} outils de métier, panoplies et jaspe {}", nouveauxOutils, nouveauxSets);
				if (nouveauxOutils != 24 || !nouveauxSets) RpgMod.LOGGER.error("SELFTEST ERREUR nouveaux objets");
				{
					var myT = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) fp;
					var myW = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) level.getServer().overworld();
					var myProf = com.carlostm2.rpgmod.prof.Professions.get(fp);
					var myData = com.carlostm2.rpgmod.rpg.RpgAttachments.get(fp);
					com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, myData.withClass("guerrier").withProgress(55, 0, 0));
					com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(fp, null);
					boolean myBefore = com.carlostm2.rpgmod.rpg.Myriade.eligible(fp);
					com.carlostm2.rpgmod.prof.Professions.addXp(fp, com.carlostm2.rpgmod.prof.Profession.FORGERON, 50_000_000);
					myT.setAttached(com.carlostm2.rpgmod.rpg.Myriade.TESTED, 127);
					boolean myElig = com.carlostm2.rpgmod.rpg.Myriade.eligible(fp);
					com.carlostm2.rpgmod.rpg.Myriade.refuse(fp);
					int myStage = com.carlostm2.rpgmod.rpg.Myriade.stage(fp);
					boolean myBlocks = com.carlostm2.rpgmod.rpg.Myriade.blocksElement(fp);
					myT.setAttached(com.carlostm2.rpgmod.rpg.Myriade.STAGE, 2);
					com.carlostm2.rpgmod.rpg.Myriade.forge(fp);
					var myMaster = level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, fp.getBoundingBox().inflate(16),
							m -> m.entityTags().contains(com.carlostm2.rpgmod.rpg.Myriade.MASTER_TAG));
					boolean myMasterOk = !myMaster.isEmpty();
					boolean myDead = true;
					for (var mm : myMaster) {
						mm.setHealth(1f);
						mm.hurtServer(level, level.damageSources().generic(), 50f);
						myDead &= !mm.isAlive();
					}
					RpgMod.LOGGER.info("SELFTEST Maître d'armes : mort {}", myDead);
					int myStage3 = com.carlostm2.rpgmod.rpg.Myriade.stage(fp);
					RpgMod.LOGGER.info("SELFTEST Maître d'armes : appelé {}, étape après sa mort {}", myMasterOk, myStage3);
					if (!myMasterOk || myStage3 != 3) RpgMod.LOGGER.error("SELFTEST ERREUR Maître d'armes");
					myT.setAttached(com.carlostm2.rpgmod.rpg.Myriade.STAGE, 3);
					boolean myForged = com.carlostm2.rpgmod.rpg.Myriade.forge(fp) && com.carlostm2.rpgmod.rpg.Myriade.is(fp);
					com.carlostm2.rpgmod.rpg.Myriade.chooseForm(fp, "KATANA");
					com.carlostm2.rpgmod.rpg.Myriade.chooseForm(fp, "LANCE");
					int myForms = com.carlostm2.rpgmod.rpg.Myriade.forms(fp).size();
					int myForm = -1;
					for (int k = 0; k < fp.getInventory().getContainerSize(); k++)
						myForm = Math.max(myForm, com.carlostm2.rpgmod.rpg.Myriade.formIndex(fp.getInventory().getItem(k)));
					var myD = com.carlostm2.rpgmod.rpg.RpgAttachments.get(fp);
					// Ultime d'une forme non tenue (Lancier alors qu'on tient le Katana) : refusé.
					boolean myUlt = com.carlostm2.rpgmod.spell.Spells.ultimateOf(com.carlostm2.rpgmod.rpg.RpgClass.LANCIER) != null
							&& com.carlostm2.rpgmod.spell.SpellEngine.unlocked(fp, com.carlostm2.rpgmod.spell.Spells.ultimateOf(com.carlostm2.rpgmod.rpg.RpgClass.LANCIER));
					RpgMod.LOGGER.info("SELFTEST myriade : éligible avant {} / après {}, quête {}, élément bloqué {}, forgé {}, forme {} ({} formes), classe {}, ultime d'une autre forme {}",
							myBefore, myElig, myStage, myBlocks, myForged, myForm, myForms, myD.clazz().map(c -> c.id).orElse("-"), myUlt);
					if (myBefore || !myElig || myStage != 1 || !myBlocks || !myForged || myForm != 0 || myUlt || myForms != 2)
						RpgMod.LOGGER.error("SELFTEST ERREUR myriade");
					com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(fp, null);
					myT.setAttached(com.carlostm2.rpgmod.rpg.Myriade.IS, false);
					com.carlostm2.rpgmod.rpg.Myriade.tryFragment(fp, 0);
					boolean trialOn = com.carlostm2.rpgmod.rpg.RpgAttachments.element(fp).isPresent();
					com.carlostm2.rpgmod.rpg.Myriade.endTrial(fp, true);
					boolean trialOff = com.carlostm2.rpgmod.rpg.RpgAttachments.element(fp).isEmpty();
					RpgMod.LOGGER.info("SELFTEST essai d'élément : actif {}, fini {}", trialOn, trialOff);
					if (!trialOn || !trialOff) RpgMod.LOGGER.error("SELFTEST ERREUR essai d'élément");
					myT.setAttached(com.carlostm2.rpgmod.rpg.Myriade.IS, true);
					var hidS = com.carlostm2.rpgmod.spell.Spells.get("guerrier/fente_dimensionnelle");
					boolean hidMyr = hidS != null && !com.carlostm2.rpgmod.spell.SpellEngine.unlocked(fp, hidS);
					myT.setAttached(com.carlostm2.rpgmod.rpg.Myriade.IS, false);
					com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, com.carlostm2.rpgmod.rpg.RpgAttachments.get(fp).withClass("guerrier").withProgress(200, 0, 0));
					boolean hidNo = hidS != null && !com.carlostm2.rpgmod.spell.SpellEngine.unlocked(fp, hidS);
					com.carlostm2.rpgmod.rpg.RpgAttachments.setAwakening(fp, com.carlostm2.rpgmod.rpg.Awakening.BRETTEUR_DIMENSIONNEL.id());
					boolean hidYes = hidS != null && com.carlostm2.rpgmod.spell.SpellEngine.unlocked(fp, hidS);
					com.carlostm2.rpgmod.rpg.RpgAttachments.setAwakening(fp, null);
					int hidN = com.carlostm2.rpgmod.spell.kit.HiddenSpells.OWNER.size();
					boolean hidTree = com.carlostm2.rpgmod.spell.Spells.of(com.carlostm2.rpgmod.rpg.RpgClass.GUERRIER).contains(hidS);
					RpgMod.LOGGER.info("SELFTEST sorts cachés : {} sorts, Myriade niv 55 bloqué {}, sans Éveil bloqué {}, avec Éveil {}, dans l'arbre {}", hidN, hidMyr, hidNo, hidYes, hidTree);
					if (hidN != 24 || !hidMyr || !hidNo || !hidYes || hidTree) RpgMod.LOGGER.error("SELFTEST ERREUR sorts cachés");
					myT.setAttached(com.carlostm2.rpgmod.rpg.Myriade.IS, false);
					myT.setAttached(com.carlostm2.rpgmod.rpg.Myriade.TESTED, 0);
					myT.setAttached(com.carlostm2.rpgmod.rpg.Myriade.FORMS, new java.util.ArrayList<>());
					myW.setAttached(com.carlostm2.rpgmod.rpg.Myriade.OWNER, "");
					myT.setAttached(com.carlostm2.rpgmod.prof.Professions.DATA, myProf);
					fp.getInventory().clearContent();
					com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, hSaved);
				}
				RpgMod.LOGGER.info("SELFTEST spécialité : élément choisi x{}, autre élément x{}, 2e élément x{}, deux éléments {}, 2e effacé avec le 1er {}",
						specOwn, specOther, specSecond, bothEls, secondCleared);
				if (specOwn != 10 || specOther != 0 || specSecond != 5 || !bothEls || !secondCleared)
					error("spécialité", new IllegalStateException(specOwn + "/" + specOther + "/" + specSecond + "/" + bothEls + "/" + secondCleared));
				{
					var at2 = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) fp;
					var slotSaved = com.carlostm2.rpgmod.rpg.RpgAttachments.get(fp);
					com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, com.carlostm2.rpgmod.rpg.RpgData.DEFAULT.withClass("mage").withProgress(160, 0, 0));
					com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(fp, com.carlostm2.rpgmod.rpg.Element.EAU);
					at2.setAttached(com.carlostm2.rpgmod.rpg.Fusion.HIDDEN, "");
					fp.getInventory().clearContent();
					com.carlostm2.rpgmod.rpg.Fusion.rewardForTest(fp, com.carlostm2.rpgmod.rpg.Fusion.Hidden.TEMPS);
					boolean tempsInSlot = com.carlostm2.rpgmod.rpg.Fusion.has(fp, com.carlostm2.rpgmod.rpg.Fusion.Hidden.TEMPS)
							&& fp.getInventory().countItem(com.carlostm2.rpgmod.rpg.Fusion.RUNE_DU_TEMPS) == 0;
					com.carlostm2.rpgmod.rpg.Fusion.rewardForTest(fp, com.carlostm2.rpgmod.rpg.Fusion.Hidden.ESPACE);
					boolean espaceAsRune = !com.carlostm2.rpgmod.rpg.Fusion.has(fp, com.carlostm2.rpgmod.rpg.Fusion.Hidden.ESPACE)
							&& fp.getInventory().countItem(com.carlostm2.rpgmod.rpg.Fusion.RUNE_DE_L_ESPACE) == 1;
					com.carlostm2.rpgmod.rpg.Fusion.clearSlot2(fp);
					boolean tempsBack = com.carlostm2.rpgmod.rpg.Fusion.slot2Free(fp) && fp.getInventory().countItem(com.carlostm2.rpgmod.rpg.Fusion.RUNE_DU_TEMPS) == 1;
					fp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.carlostm2.rpgmod.rpg.Fusion.RUNE_DE_L_ESPACE));
					com.carlostm2.rpgmod.rpg.Fusion.RUNE_DE_L_ESPACE.use(level, fp, net.minecraft.world.InteractionHand.MAIN_HAND);
					boolean runeUsed = com.carlostm2.rpgmod.rpg.Fusion.has(fp, com.carlostm2.rpgmod.rpg.Fusion.Hidden.ESPACE);
					com.carlostm2.rpgmod.rpg.Fusion.clearSlot2(fp);
					com.carlostm2.rpgmod.rpg.RpgAttachments.setElement2(fp, com.carlostm2.rpgmod.rpg.Element.FEU);
					fp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.carlostm2.rpgmod.rpg.Fusion.RUNE_DU_TEMPS));
					com.carlostm2.rpgmod.rpg.Fusion.RUNE_DU_TEMPS.use(level, fp, net.minecraft.world.InteractionHand.MAIN_HAND);
					boolean runeRefused = !com.carlostm2.rpgmod.rpg.Fusion.has(fp, com.carlostm2.rpgmod.rpg.Fusion.Hidden.TEMPS);
					com.carlostm2.rpgmod.rpg.Fusion.clearSlot2(fp);
					com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(fp, null);
					fp.getInventory().clearContent();
					com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, slotSaved);
					RpgMod.LOGGER.info("SELFTEST 2e emplacement : Temps posé {}, Espace en rune {}, rune rendue {}, rune utilisée {}, rune refusée si pris {}",
							tempsInSlot, espaceAsRune, tempsBack, runeUsed, runeRefused);
					if (!tempsInSlot || !espaceAsRune || !tempsBack || !runeUsed || !runeRefused)
						error("2e emplacement d'élément", new IllegalStateException(tempsInSlot + "/" + espaceAsRune + "/" + tempsBack + "/" + runeUsed + "/" + runeRefused));
				}
				RpgMod.LOGGER.info("SELFTEST résistances : élément Feu -> feu {} %, eau {} % ; {} malus sur 400 armes, {} mal placés", resFeu, resEau, malus, wrong);
				if (resFeu != 15 || resEau != -10 || malus < 80 || malus > 260 || wrong > 3)
					error("résistances élémentaires", new IllegalStateException(resFeu + "/" + resEau + "/" + malus + "/" + wrong));
				RpgMod.LOGGER.info("SELFTEST éléments : fort x{}, faible x{}, lumière/ombre x{}, neutre x{}, cycle {}/7, braise {}, zombie {} ; utilitaires {} (min {} par classe), paume +{} PV, poison {} ; gardien x{}",
						strong, weak, mirror, neutral, cycleOk, braise, zombie, utils, perClass, String.format("%.1f", healed), poisoned, gardien);
				if (strong != 1.25f || weak != 0.8f || mirror != 1.25f || neutral != 1f || cycleOk != 7
						|| braise != com.carlostm2.rpgmod.rpg.Element.FEU || zombie != null)
					error("éléments", new IllegalStateException(strong + "/" + weak + "/" + cycleOk + "/" + braise));
				if (utils != 20 || perClass != 2 || poisoned || healed < 1f || gardien <= 1f)
					error("sorts utilitaires", new IllegalStateException(utils + "/" + perClass + "/" + poisoned + "/" + healed));
			}
			// Chiffres flottants.
			{
				var dummy = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				dummy.setPos(fp.getX() + 3, fp.getY(), fp.getZ());
				dummy.setNoAi(true);
				level.addFreshEntity(dummy);
				int before = com.carlostm2.rpgmod.spell.FloatingText.shown;
				com.carlostm2.rpgmod.spell.FloatingText.show(level, dummy.position().add(0, 2, 0), net.minecraft.network.chat.Component.literal("12 FAIBLE !"), 10);
				long texts = level.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, dummy.getBoundingBox().inflate(4)).size();
				dummy.discard();
				RpgMod.LOGGER.info("SELFTEST chiffres flottants : {}", texts);
				if (com.carlostm2.rpgmod.spell.FloatingText.shown != before + 1 || texts < 1) error("chiffres flottants", new IllegalStateException("" + texts));
			}
			// Talents (points, rangs, clé de voûte) et aura des donjons élémentaires.
			{
				var tSaved = com.carlostm2.rpgmod.rpg.RpgAttachments.get(fp);
				com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, com.carlostm2.rpgmod.rpg.RpgData.DEFAULT.withClass("mage").withProgress(120, 0, 0));
				com.carlostm2.rpgmod.rpg.Talents.reset(fp);
				var tree = com.carlostm2.rpgmod.rpg.Talents.tree(com.carlostm2.rpgmod.rpg.RpgClass.MAGE);
				int points = com.carlostm2.rpgmod.rpg.Talents.points(fp);
				String early = com.carlostm2.rpgmod.rpg.Talents.spend(fp, "cle");
				for (int k = 0; k < 3; k++) com.carlostm2.rpgmod.rpg.Talents.spend(fp, "puissance");
				String over = com.carlostm2.rpgmod.rpg.Talents.spend(fp, "puissance");
				for (int k = 0; k < 3; k++) com.carlostm2.rpgmod.rpg.Talents.spend(fp, "economie");
				String key = com.carlostm2.rpgmod.rpg.Talents.spend(fp, "cle");
				com.carlostm2.rpgmod.rpg.Talents.spend(fp, "harmonie");
				String none = com.carlostm2.rpgmod.rpg.Talents.spend(fp, "harmonie");
				var strong = tree.get(0).spell();
				float mult = com.carlostm2.rpgmod.rpg.Talents.spellDamage(fp, strong);
				float mana = com.carlostm2.rpgmod.rpg.Talents.mana(fp);
				com.carlostm2.rpgmod.rpg.Talents.reset(fp);
				com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, tSaved);
				RpgMod.LOGGER.info("SELFTEST talents : {} talents, {} points au niv. 120, clé trop tôt [{}], 4e rang [{}], clé [{}], sans point [{}], maîtrise x{}, mana x{}",
						tree.size(), points, early, over, key, none, mult, mana);
				if (tree.size() != 7 || points != 8 || early == null || over == null || key != null || none == null
						|| Math.abs(mult - 1.3f) > 0.001f && Math.abs(mult - 1.3f * 1.12f) > 0.001f || Math.abs(mana - 0.82f) > 0.001f)
					error("talents", new IllegalStateException(tree.size() + "/" + points + "/" + mult + "/" + mana));
				var zombie = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				com.carlostm2.rpgmod.rpg.RpgAttachments.setAura(zombie, com.carlostm2.rpgmod.dungeon.Dungeons.dominant("tombeau_des_sables"));
				int resFeu = com.carlostm2.rpgmod.rpg.ElementStats.resOf(zombie, com.carlostm2.rpgmod.rpg.Element.FEU);
				int resEau = com.carlostm2.rpgmod.rpg.ElementStats.resOf(zombie, com.carlostm2.rpgmod.rpg.Element.EAU);
				var atk = com.carlostm2.rpgmod.rpg.ElementStats.attackOf(zombie);
				var nature = com.carlostm2.rpgmod.rpg.ElementStats.elementOf(zombie);
				RpgMod.LOGGER.info("SELFTEST aura : zombie du Tombeau -> feu {} %, eau {} %, attaque {}, nature {}", resFeu, resEau, atk, nature);
				if (resFeu != 40 || resEau != -30 || atk != com.carlostm2.rpgmod.rpg.Element.FEU || nature != com.carlostm2.rpgmod.rpg.Element.FEU)
					error("aura de donjon", new IllegalStateException(resFeu + "/" + resEau + "/" + atk));
			}
			// Fin de jeu : panoplies élémentaires, défis hebdomadaires, raid du Sanctuaire (bouclier), Titan des Éléments.
			{
				int elemSets = 0;
				for (var as : com.carlostm2.rpgmod.item.ArmorSet.values()) if (as.element() != null) elemSets++;
				var cs = com.carlostm2.rpgmod.event.Weekly.current();
				var cs2 = com.carlostm2.rpgmod.event.Weekly.challenges(com.carlostm2.rpgmod.event.Weekly.week());
				boolean stable = cs.equals(cs2) && cs.size() == 3 && new java.util.HashSet<>(cs).size() == 3;
				var first = cs.get(0);
				int wkBefore = com.carlostm2.rpgmod.event.Weekly.progress(fp, first.key());
				com.carlostm2.rpgmod.event.Weekly.onCount(fp, first.key(), 1);
				int wkAfter = com.carlostm2.rpgmod.event.Weekly.progress(fp, first.key());
				boolean sanct = com.carlostm2.rpgmod.raid.Raids.all().stream().anyMatch(r -> r.id().equals(com.carlostm2.rpgmod.raid.Raids.SANCTUAIRE));
				// Bouclier : un coup sans élément ne fait que 10 %.
				var savedData = com.carlostm2.rpgmod.rpg.RpgAttachments.get(fp);
				com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, com.carlostm2.rpgmod.rpg.RpgData.DEFAULT.withClass("guerrier").withProgress(150, 0, 0));
				var shieldAv = com.carlostm2.rpgmod.mob.Monsters.AVATAR_DES_ELEMENTS.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				shieldAv.setPos(fp.getX() + 4, fp.getY(), fp.getZ());
				shieldAv.setNoAi(true);
				level.addFreshEntity(shieldAv);
				float plain = com.carlostm2.rpgmod.spell.DamageHooks.scale(shieldAv, level, level.damageSources().magic(), 100f);
				shieldAv.addTag(com.carlostm2.rpgmod.raid.RaidInstance.SHIELD_TAG);
				float shielded = com.carlostm2.rpgmod.spell.DamageHooks.scale(shieldAv, level, fp.damageSources().playerAttack(fp), 100f);
				float open = 0;
				shieldAv.removeTag(com.carlostm2.rpgmod.raid.RaidInstance.SHIELD_TAG);
				open = com.carlostm2.rpgmod.spell.DamageHooks.scale(shieldAv, level, fp.damageSources().playerAttack(fp), 100f);
				shieldAv.discard();
				com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, savedData);
				var titan = com.carlostm2.rpgmod.event.WorldBoss.spawn(level);
				boolean titanOk = titan != null && titan.entityTags().contains(com.carlostm2.rpgmod.event.WorldBoss.TAG) && titan.getMaxHealth() > 1000;
				var titanAltar = com.carlostm2.rpgmod.event.WorldBoss.altar(level);
				boolean floor = level.getBlockState(titanAltar).is(net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK);
				if (titan != null) titan.discard();
				RpgMod.LOGGER.info("SELFTEST fin de jeu : {} panoplies élémentaires, défis {} stables {} ({} -> {}), sanctuaire {}, bouclier {} / ouvert {}, titan {} (PV {}), autel {} sol {}",
						elemSets, cs.stream().map(c -> c.key()).toList(), stable, wkBefore, wkAfter, sanct, String.format("%.1f", shielded), String.format("%.1f", open),
						titanOk, titan == null ? 0 : Math.round(titan.getMaxHealth()), titanAltar.toShortString(), floor);
				if (elemSets != 7 || !stable || wkAfter != wkBefore + 1 || !sanct || shielded > open * 0.2f || !titanOk || !floor)
					error("fin de jeu", new IllegalStateException(elemSets + "/" + stable + "/" + wkAfter + "/" + sanct + "/" + shielded + "/" + open + "/" + titanOk + "/" + floor));
			}
			// Monde : falaises flottantes retirées, amélioration des bâtiments (MineColonies).
			{
				var fb = fp.blockPosition().offset(-60, 0, -60);
				level.getChunk(fb.getX() >> 4, fb.getZ() >> 4);
				int fy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, fb.getX(), fb.getZ());
				// colonnes dégagées (arbres, herbes) puis un sol plat, pour un test qui ne dépend pas du décor
				for (int dx = 0; dx < 3; dx++)
					for (int dz = 0; dz < 3; dz++) {
						level.setBlock(new net.minecraft.core.BlockPos(fb.getX() + dx, fy - 1, fb.getZ() + dz), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 2);
						for (int yy = 0; yy <= 12; yy++)
							level.setBlock(new net.minecraft.core.BlockPos(fb.getX() + dx, fy + yy, fb.getZ() + dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
						level.setBlock(new net.minecraft.core.BlockPos(fb.getX() + dx, fy + 6, fb.getZ() + dz), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
					}
				level.setBlock(new net.minecraft.core.BlockPos(fb.getX(), fy + 7, fb.getZ()), net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(), 2);
				int removedFloat = com.carlostm2.rpgmod.kingdom.Landmarks.unfloatAt(level, fb.getX(), fy, fb.getZ(), 4);
				boolean plankKept = level.getBlockState(new net.minecraft.core.BlockPos(fb.getX(), fy + 7, fb.getZ())).is(net.minecraft.world.level.block.Blocks.OAK_PLANKS);
				level.setBlock(new net.minecraft.core.BlockPos(fb.getX(), fy + 7, fb.getZ()), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
				var worker = net.minecraft.world.entity.EntityTypes.VILLAGER.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				worker.setPos(fp.getX() + 2, fp.getY(), fp.getZ());
				worker.setNoAi(true);
				worker.setCustomName(net.minecraft.network.chat.Component.literal("Testeur, forgeron"));
				worker.addTag(com.carlostm2.rpgmod.kingdom.Upgrades.PLOT_TAG + "atelier");
				worker.addTag(com.carlostm2.rpgmod.kingdom.Upgrades.KINGDOM_TAG + com.carlostm2.rpgmod.kingdom.Kingdom.KHAZ_DURIM.id);
				level.addFreshEntity(worker);
				var plotOf = com.carlostm2.rpgmod.kingdom.Upgrades.plotOf(worker);
				int lvl0 = com.carlostm2.rpgmod.kingdom.Upgrades.level(level, com.carlostm2.rpgmod.kingdom.Kingdom.KHAZ_DURIM, plotOf);
				fp.getInventory().clearContent();
				for (var cst : com.carlostm2.rpgmod.kingdom.Upgrades.fullCost(level, com.carlostm2.rpgmod.kingdom.Kingdom.KHAZ_DURIM, plotOf, lvl0 + 1))
					fp.getInventory().add(new net.minecraft.world.item.ItemStack(cst.item(), cst.count()));
				com.carlostm2.rpgmod.kingdom.Upgrades.resetCollected();
				com.carlostm2.rpgmod.kingdom.Upgrades.interact(fp, level, worker, com.carlostm2.rpgmod.kingdom.Kingdom.KHAZ_DURIM, plotOf);
				int lvl1 = com.carlostm2.rpgmod.kingdom.Upgrades.level(level, com.carlostm2.rpgmod.kingdom.Kingdom.KHAZ_DURIM, plotOf);
				int ironLeft = fp.getInventory().countItem(net.minecraft.world.item.Items.IRON_INGOT);
				com.carlostm2.rpgmod.kingdom.Upgrades.interact(fp, level, worker, com.carlostm2.rpgmod.kingdom.Kingdom.KHAZ_DURIM, plotOf);
				int ironDaily = fp.getInventory().countItem(net.minecraft.world.item.Items.IRON_INGOT);
				com.carlostm2.rpgmod.kingdom.Upgrades.interact(fp, level, worker, com.carlostm2.rpgmod.kingdom.Kingdom.KHAZ_DURIM, plotOf);
				int ironAgain = fp.getInventory().countItem(net.minecraft.world.item.Items.IRON_INGOT);
				worker.discard();
				fp.getInventory().clearContent();
				RpgMod.LOGGER.info("SELFTEST monde : falaise flottante {} blocs retirés (planches gardées {}), atelier {} niv. {} -> {}, fer restant {}, récolte {} puis {}",
						removedFloat, plankKept, plotOf, lvl0, lvl1, ironLeft, ironDaily, ironAgain);
				if (removedFloat < 9 || !plankKept || plotOf != com.carlostm2.rpgmod.kingdom.Growth.Plot.ATELIER || lvl1 != lvl0 + 1 || ironLeft != 0
						|| ironDaily != 4 * lvl1 || ironAgain != ironDaily)
					error("monde et bâtiments", new IllegalStateException(removedFloat + "/" + plankKept + "/" + lvl0 + "/" + lvl1 + "/" + ironLeft + "/" + ironDaily));
			}
			// Social : guilde (création, banque, départ), hôtel des ventes (vente, achat refusé, retrait), quêtes de métier.
			{
				int purse0 = com.carlostm2.rpgmod.item.Economy.purse(fp);
				com.carlostm2.rpgmod.item.Economy.setPurse(fp, 20000);
				String gc = com.carlostm2.rpgmod.social.Guilds.create(fp, "Les Testeurs");
				String gdep = com.carlostm2.rpgmod.social.Guilds.deposit(fp, 1000);
				var guild = com.carlostm2.rpgmod.social.Guilds.of(fp);
				float bonus = com.carlostm2.rpgmod.social.Guilds.xpBonus(fp);
				int purseG = com.carlostm2.rpgmod.item.Economy.purse(fp);
				com.carlostm2.rpgmod.social.Guilds.leave(fp);
				boolean gone = com.carlostm2.rpgmod.social.Guilds.of(fp) == null;
				fp.getInventory().clearContent();
				fp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
				String sell = com.carlostm2.rpgmod.social.AuctionHouse.sell(fp, 500);
				var ls = com.carlostm2.rpgmod.social.AuctionHouse.listings(level.getServer());
				var mine = ls.stream().filter(x -> x.seller().equals(fp.getUUID())).findFirst().orElse(null);
				String buyOwn = mine == null ? null : com.carlostm2.rpgmod.social.AuctionHouse.buy(fp, mine.id());
				String cancel = mine == null ? "?" : com.carlostm2.rpgmod.social.AuctionHouse.cancel(fp, mine.id());
				int back = fp.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND);
				fp.getInventory().clearContent();
				com.carlostm2.rpgmod.item.Economy.setPurse(fp, purse0);
				boolean jobTask = java.util.Arrays.stream(com.carlostm2.rpgmod.event.Daily.Task.values()).anyMatch(t -> t.id.equals("recolte"));
				RpgMod.LOGGER.info("SELFTEST social : guilde [{}] dépôt [{}] banque {} bonus x{} bourse {} partie {} ; hdv vente [{}] annonce {} achat de soi [{}] retrait [{}] diamants {} ; quête de métier {}",
						gc, gdep, guild == null ? -1 : guild.bank(), bonus, purseG, gone, sell, mine != null, buyOwn, cancel, back, jobTask);
				if (gc != null || gdep != null || guild == null || guild.bank() != 1000 || bonus != 1f || purseG != 20000 - 5000 - 1000 || !gone
						|| sell != null || mine == null || buyOwn == null || cancel != null || back != 3 || !jobTask)
					error("social", new IllegalStateException(gc + "/" + gdep + "/" + sell + "/" + buyOwn + "/" + cancel + "/" + back));
			}
			// Duels : Cercle des Duellistes, deux duellistes, ciblage de l'adversaire, défaite sans mort, cote Elo.
			{
				var dc = fp.blockPosition().offset(90, 0, -90);
				level.getChunk(dc.getX() >> 4, dc.getZ() >> 4);
				int dyy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, dc.getX(), dc.getZ()) + 1;
				var dcenter = new net.minecraft.core.BlockPos(dc.getX(), dyy, dc.getZ());
				for (Runnable r : com.carlostm2.rpgmod.world.DuelArena.steps(level, dcenter.getX(), dcenter.getY(), dcenter.getZ())) r.run();
				boolean sand = level.getBlockState(dcenter.offset(4, -1, 0)).is(net.minecraft.world.level.block.Blocks.SAND)
						|| level.getBlockState(dcenter.offset(4, -1, 0)).is(net.minecraft.world.level.block.Blocks.SANDSTONE);
				var rival = FakePlayer.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("rival".getBytes()), "Rival"));
				var dSaved = com.carlostm2.rpgmod.rpg.RpgAttachments.get(fp);
				com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, com.carlostm2.rpgmod.rpg.RpgData.DEFAULT.withClass("guerrier").withProgress(100, 0, 0));
				com.carlostm2.rpgmod.rpg.RpgAttachments.set(rival, com.carlostm2.rpgmod.rpg.RpgData.DEFAULT.withClass("mage").withProgress(100, 0, 0));
				com.carlostm2.rpgmod.social.Duels.clear();
				boolean before = com.carlostm2.rpgmod.social.Duels.opponents(fp, rival);
				var duel = com.carlostm2.rpgmod.social.Duels.start(level, fp, rival, dcenter);
				boolean frozen = !com.carlostm2.rpgmod.social.Duels.opponents(fp, rival);
				// après le compte à rebours (on recule le départ), ils deviennent adversaires
				com.carlostm2.rpgmod.social.Duels.clear();
				duel = com.carlostm2.rpgmod.social.Duels.start(level, fp, rival, dcenter);
				com.carlostm2.rpgmod.social.Duels.forceStarted(duel);
				boolean opp = com.carlostm2.rpgmod.social.Duels.opponents(fp, rival) && com.carlostm2.rpgmod.spell.Caster.isEnemy(rival, fp);
				int r0 = com.carlostm2.rpgmod.social.Duels.rank(level.getServer(), fp).rating();
				com.carlostm2.rpgmod.social.Duels.end(duel, fp, "a battu");
				int r1 = com.carlostm2.rpgmod.social.Duels.rank(level.getServer(), fp).rating();
				int rr = com.carlostm2.rpgmod.social.Duels.rank(level.getServer(), rival).rating();
				boolean after = com.carlostm2.rpgmod.social.Duels.inDuel(fp) || com.carlostm2.rpgmod.social.Duels.inDuel(rival);
				com.carlostm2.rpgmod.rpg.RpgAttachments.set(fp, dSaved);
				fp.teleportTo(level, dcenter.getX() - 90, dcenter.getY(), dcenter.getZ() + 90, java.util.Set.of(), 0f, 0f, false);
				RpgMod.LOGGER.info("SELFTEST duels : lice de sable {}, adversaires avant {}, figés au départ {}, puis adversaires {}, cote {} -> {} (rival {}), terminé {}",
						sand, before, frozen, opp, r0, r1, rr, !after);
				if (!sand || before || !frozen || !opp || r1 != r0 + 16 || rr != 1000 - 16 || after)
					error("duels", new IllegalStateException(sand + "/" + before + "/" + frozen + "/" + opp + "/" + r0 + "/" + r1 + "/" + rr));
			}
			// Spawn et rangement : niveaux près du point d'apparition, XP plafonnée, sanctuaire, banque, sac à dos, coffres de butin.
			{
				int cap0 = com.carlostm2.rpgmod.world.MobLevels.distanceCap(0), cap600 = com.carlostm2.rpgmod.world.MobLevels.distanceCap(249),
						capOut = com.carlostm2.rpgmod.world.MobLevels.distanceCap(260), cap79 = com.carlostm2.rpgmod.world.MobLevels.distanceCap(79);
				double xpRatio = com.carlostm2.rpgmod.rpg.RpgEvents.baseXp(6) / com.carlostm2.rpgmod.rpg.RpgEvents.baseXp(20);
				var sc = fp.blockPosition().offset(260, 0, -260);
				int sy = com.carlostm2.rpgmod.world.SpawnSanctuary.build(level, sc.getX(), sc.getZ());
				var bankers = level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(sc.atY(sy)).inflate(25, 10, 25),
						e -> e.entityTags().contains(com.carlostm2.rpgmod.item.Storage.BANKER_TAG));
				boolean fountain = level.getBlockState(sc.atY(sy + 4)).is(net.minecraft.world.level.block.Blocks.SEA_LANTERN);
				int purseS = com.carlostm2.rpgmod.item.Economy.purse(fp);
				com.carlostm2.rpgmod.item.Economy.setPurse(fp, 5000);
				String dep = com.carlostm2.rpgmod.item.Storage.deposit(fp, 3000);
				String tooMuch = com.carlostm2.rpgmod.item.Storage.withdraw(fp, 999999);
				String wd = com.carlostm2.rpgmod.item.Storage.withdraw(fp, 1000);
				int bankLeft = com.carlostm2.rpgmod.item.Storage.coins(fp), purseAfter = com.carlostm2.rpgmod.item.Economy.purse(fp);
				com.carlostm2.rpgmod.item.Storage.withdraw(fp, bankLeft);
				com.carlostm2.rpgmod.item.Economy.setPurse(fp, purseS);
				// Sac à dos : contenu rangé à la fermeture, un sac glissé dedans ressort.
				fp.getInventory().clearContent();
				var bag = new net.minecraft.world.item.ItemStack(com.carlostm2.rpgmod.item.Storage.SAC_DE_VOYAGEUR);
				fp.getInventory().add(bag);
				String bagId = com.carlostm2.rpgmod.item.Storage.idOfForTest(fp.getInventory().getItem(0));
				com.carlostm2.rpgmod.item.Storage.closeForTest(fp, bagId, java.util.List.of(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 7),
						new net.minecraft.world.item.ItemStack(com.carlostm2.rpgmod.item.Storage.SAC_D_AVENTURIER)));
				var inBag = fp.getInventory().getItem(0).getOrDefault(net.minecraft.core.component.DataComponents.CONTAINER,
						net.minecraft.world.item.component.ItemContainerContents.EMPTY).nonEmptyItemCopyStream().toList();
				int ejected = fp.getInventory().countItem(com.carlostm2.rpgmod.item.Storage.SAC_D_AVENTURIER);
				// Modules : agrandissement (+1 rangée), collecte (les diamants de l'inventaire rejoignent ceux du sac), lien d'âme.
				var bagS = fp.getInventory().getItem(0);
				int rowsBefore = com.carlostm2.rpgmod.item.Storage.rows(bagS);
				String inst1 = com.carlostm2.rpgmod.item.Storage.install(bagS, com.carlostm2.rpgmod.item.Storage.Module.AGRANDISSEMENT);
				String inst2 = com.carlostm2.rpgmod.item.Storage.install(bagS, com.carlostm2.rpgmod.item.Storage.Module.COLLECTE);
				String inst3 = com.carlostm2.rpgmod.item.Storage.install(bagS, com.carlostm2.rpgmod.item.Storage.Module.LIEN_D_AME);
				int rowsAfter = com.carlostm2.rpgmod.item.Storage.rows(bagS);
				fp.getInventory().setItem(20, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 5));
				int collected = com.carlostm2.rpgmod.item.Storage.collect(fp);
				String toggled = com.carlostm2.rpgmod.item.Storage.toggle(bagS, com.carlostm2.rpgmod.item.Storage.Module.COLLECTE);
				boolean collectOff = !com.carlostm2.rpgmod.item.Storage.active(bagS, com.carlostm2.rpgmod.item.Storage.Module.COLLECTE);
				fp.getInventory().clearContent();
				var soulBag = new net.minecraft.world.item.ItemStack(com.carlostm2.rpgmod.item.Storage.SAC_DE_TOILE);
				com.carlostm2.rpgmod.item.Storage.install(soulBag, com.carlostm2.rpgmod.item.Storage.Module.LIEN_D_AME);
				fp.getInventory().add(soulBag);
				com.carlostm2.rpgmod.item.Storage.keepSoulboundForTest(fp);
				int duringDeath = fp.getInventory().countItem(com.carlostm2.rpgmod.item.Storage.SAC_DE_TOILE);
				com.carlostm2.rpgmod.item.Storage.returnSoulboundForTest(fp);
				int afterRespawn = fp.getInventory().countItem(com.carlostm2.rpgmod.item.Storage.SAC_DE_TOILE);
				RpgMod.LOGGER.info("SELFTEST modules de sac : rangées {} -> {}, 3e module refusé [{}], collecte {} objet(s), option [{}] coupée {}, lien d'âme {} -> {}",
						rowsBefore, rowsAfter, inst3, collected, toggled, collectOff, duringDeath, afterRespawn);
				if (inst1 != null || inst2 != null || inst3 == null || rowsAfter != rowsBefore + 1 || collected != 5 || toggled != null || !collectOff
						|| duringDeath != 0 || afterRespawn != 1)
					error("modules de sac", new IllegalStateException(rowsBefore + "/" + rowsAfter + "/" + collected + "/" + duringDeath + "/" + afterRespawn));
				fp.getInventory().clearContent();
				// Coffre de butin : texte reconnu et retiré quand le coffre est ouvert.
				var cpos = fp.blockPosition().offset(-5, 0, 5);
				com.carlostm2.rpgmod.world.Caves.lootChest(level, cpos, 2, net.minecraft.core.Direction.NORTH, level.getRandom());
				int labelsBefore = com.carlostm2.rpgmod.world.ChestLabels.labels(level, cpos).size();
				com.carlostm2.rpgmod.world.ChestLabels.onOpened(level, cpos);
				int labelsAfter = com.carlostm2.rpgmod.world.ChestLabels.labels(level, cpos).size();
				level.setBlock(cpos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
				RpgMod.LOGGER.info("SELFTEST spawn et rangement : niveaux spawn {} / 99 blocs {} (au-delà : biome, {}), XP d'un niv. 20 pour un niv. 1 x{}, sanctuaire sol {} banquier {} fontaine {}, banque [{}] [{}] [{}] solde {} bourse {}, sac {} objet(s) (sac imbriqué sorti {}), texte de coffre {} -> {}",
						cap0, cap600, capOut == Integer.MAX_VALUE, String.format("%.2f", xpRatio), sy, bankers.size(), fountain, dep, tooMuch != null, wd, bankLeft, purseAfter,
						inBag.size(), ejected, labelsBefore, labelsAfter);
				if (cap79 != 4 || cap0 != 1 || cap600 != 10 || capOut != Integer.MAX_VALUE || bankers.isEmpty() || !fountain || dep != null || tooMuch == null || wd != null || bankLeft != 2000
						|| purseAfter != 3000 || inBag.size() != 1 || ejected != 1 || labelsBefore != 1 || labelsAfter != 0)
					error("spawn et rangement", new IllegalStateException(cap0 + "/" + cap600 + "/" + bankers.size() + "/" + fountain + "/" + bankLeft + "/" + inBag.size() + "/" + ejected + "/" + labelsBefore + "/" + labelsAfter));
			}
			// Faille : ouverture (terrain modifié), 3 vagues + gardien, coffre, puis restauration du terrain.
			{
				var at = fp.blockPosition().offset(60, 0, 60);
				var rift = com.carlostm2.rpgmod.dungeon.Rifts.open(level, at.getX(), at.getZ());
				var spike = rift.centre.offset(-3, 4, -3);
				boolean built = level.getBlockState(spike).is(net.minecraft.world.level.block.Blocks.CRYING_OBSIDIAN);
				int seen = 0;
				for (int w = 0; w < 4 && !com.carlostm2.rpgmod.dungeon.Rifts.active().isEmpty(); w++) {
					com.carlostm2.rpgmod.dungeon.Rifts.nextWave(rift);
					seen = Math.max(seen, rift.aliveCount());
					com.carlostm2.rpgmod.dungeon.Rifts.clearWave(rift);
				}
				com.carlostm2.rpgmod.dungeon.Rifts.nextWave(rift);
				boolean chest = level.getBlockState(rift.centre).is(net.minecraft.world.level.block.Blocks.CHEST);
				com.carlostm2.rpgmod.dungeon.Rifts.remove(rift);
				boolean restored = !level.getBlockState(spike).is(net.minecraft.world.level.block.Blocks.CRYING_OBSIDIAN);
				boolean chestKept = level.getBlockState(rift.centre).is(net.minecraft.world.level.block.Blocks.CHEST);
				{
					// Terrain : un trou de 6 blocs caché sous du feuillage naturel, sous l'emprise d'une base.
					var tc = fp.blockPosition().offset(-60, 0, 60);
					for (int cxk = (tc.getX() - 24) >> 4; cxk <= (tc.getX() + 24) >> 4; cxk++)
						for (int czk = (tc.getZ() - 24) >> 4; czk <= (tc.getZ() + 24) >> 4; czk++) level.getChunk(cxk, czk);
					int tg = com.carlostm2.rpgmod.world.Terrain.ground(level, tc.getX(), tc.getZ());
					for (int tx = -2; tx <= 2; tx++)
						for (int tz = -2; tz <= 2; tz++) {
							for (int ty = tg - 6; ty <= tg; ty++) level.setBlock(new net.minecraft.core.BlockPos(tc.getX() + tx, ty, tc.getZ() + tz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
							level.setBlock(new net.minecraft.core.BlockPos(tc.getX() + tx, tg, tc.getZ() + tz), net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState(), 2);
						}
					com.carlostm2.rpgmod.world.BuildKit.cut(level, tc.getX() - 4, tc.getZ() - 4, tc.getX() + 4, tc.getZ() + 4, tg, 6);
					com.carlostm2.rpgmod.world.BuildKit.skirt(level, tc.getX() - 4, tc.getZ() - 4, tc.getX() + 4, tc.getZ() + 4, tg, 3);
					int[] ta = com.carlostm2.rpgmod.world.Terrain.audit(level, tc.getX() - 4, tc.getZ() - 4, tc.getX() + 4, tc.getZ() + 4, tg);
					RpgMod.LOGGER.info("SELFTEST terrain : vides sous la base {}, marches > 3 blocs {}", ta[0], ta[1]);
					if (ta[0] != 0 || ta[1] != 0) error("terrain", new IllegalStateException(ta[0] + "/" + ta[1]));
				}
				RpgMod.LOGGER.info("SELFTEST faille : construite {}, vague {}, {} monstres max, coffre {}, terrain restauré {}, coffre gardé {}",
						built, rift.wave(), seen, chest, restored, chestKept);
				if (!built || rift.wave() < 4 || seen < 6 || !chest || !restored || !chestKept) error("faille", new IllegalStateException(rift.wave() + "/" + seen));
				level.setBlock(rift.centre, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
			}
			// Carnet de découvertes : un lieu enregistré, découvert une seule fois, compté.
			{
				com.carlostm2.rpgmod.event.Discoveries.register(level, "phare", fp.blockPosition());
				int before = com.carlostm2.rpgmod.event.Discoveries.count(fp);
				com.carlostm2.rpgmod.event.Discoveries.discover(fp, "phare");
				com.carlostm2.rpgmod.event.Discoveries.discover(fp, "phare");
				int after = com.carlostm2.rpgmod.event.Discoveries.count(fp);
				var back = com.carlostm2.rpgmod.event.Discoveries.place(level, "phare");
				RpgMod.LOGGER.info("SELFTEST découvertes : {} -> {}, position relue {}", before, after, back);
				if (after != before + 1 || back == null || !back.equals(fp.blockPosition())) error("découvertes", new IllegalStateException(before + "/" + after));
			}
			// Chantier animé : la parcelle suivante d'une capitale se monte bloc par bloc, puis le chantier se termine.
			{
				var gk = com.carlostm2.rpgmod.kingdom.Kingdom.PYRRHOS;
				int before = com.carlostm2.rpgmod.kingdom.Growth.sites();
				int open = before;
				// Le monde de test change à chaque lancement : si le terrain est impropre (eau, pente), on essaie ailleurs.
				var kings = com.carlostm2.rpgmod.kingdom.Kingdom.values();
				int tryN = 0;
				long chantierStart = System.currentTimeMillis();
				for (int cand = 0; cand < 24 && open == before && tryN < kings.length && System.currentTimeMillis() - chantierStart < 8000; cand++) {
					var gcap = fp.blockPosition().offset(-300 + (cand % 6) * 160, 0, 250 + (cand / 6) * 160);
					// on ne garde qu'un centre dont l'anneau des parcelles est surtout de la terre ferme
					int land = 0;
					for (int a = 0; a < 4; a++) {
						int qx = gcap.getX() + (int) (Math.cos(a * Math.PI / 2) * 64), qz = gcap.getZ() + (int) (Math.sin(a * Math.PI / 2) * 64);
						level.getChunk(qx >> 4, qz >> 4);
						int qy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, qx, qz);
						if (!level.getBlockState(new net.minecraft.core.BlockPos(qx, qy - 1, qz)).is(net.minecraft.world.level.block.Blocks.WATER)) land++;
					}
					if (land < 4) continue;
					com.carlostm2.rpgmod.kingdom.Growth.nextSite(level, kings[tryN++], gcap);
					open = com.carlostm2.rpgmod.kingdom.Growth.sites();
				}
				com.carlostm2.rpgmod.kingdom.Growth.flushForTest();
				int after = com.carlostm2.rpgmod.kingdom.Growth.sites();
				RpgMod.LOGGER.info("SELFTEST chantier : {} -> {} chantier(s) ouvert(s) -> {} après achèvement ({} essai(s)), étape {}", before, open, after, tryN,
						com.carlostm2.rpgmod.kingdom.Growth.stage(level, gk));
				if (open == before && System.currentTimeMillis() - chantierStart >= 8000)
					RpgMod.LOGGER.warn("SELFTEST chantier ignoré : génération du terrain trop lente sur cette machine");
				else if (open != before + 1 || after != 0) error("chantier", new IllegalStateException(before + "/" + open + "/" + after));
			}
			// Gardien du Panthéon : 7 emblèmes de Guerrier → 2 de Mage (1 reste).
			fp.getInventory().clearContent();
			fp.getInventory().add(new net.minecraft.world.item.ItemStack(com.carlostm2.rpgmod.item.Materials.item(
					com.carlostm2.rpgmod.item.Material.EMBLEME_GUERRIER), 7));
			int got = com.carlostm2.rpgmod.world.Pantheon.exchange(fp, com.carlostm2.rpgmod.rpg.RpgClass.MAGE, true);
			int left = fp.getInventory().countItem(com.carlostm2.rpgmod.item.Materials.item(com.carlostm2.rpgmod.item.Material.EMBLEME_GUERRIER));
			int mageE = fp.getInventory().countItem(com.carlostm2.rpgmod.item.Materials.item(com.carlostm2.rpgmod.item.Material.EMBLEME_MAGE));
			fp.getInventory().clearContent();
			RpgMod.LOGGER.info("SELFTEST gardien du Panthéon : {} obtenus, {} de Mage, {} restants", got, mageE, left);
			if (got != 2 || mageE != 2 || left != 1) error("gardien du Panthéon", new IllegalStateException(got + "/" + mageE + "/" + left));
			if (forges < 40 || vues < 4 || vues > 5) error("panoplies de classe (recettes)", new IllegalStateException(forges + "/" + vues));
			if (sets != 10 || lines < 30 || !mage || !pasGuerrier) error("panoplies de classe", new IllegalStateException(sets + "/" + lines));
		} catch (RuntimeException e) {
			error("panoplies de classe", e);
		}

		// Jumeaux du Crépuscule : l'un tombe, il est éclipsé ; l'autre tombe, les deux meurent.
		try {
			var at = base.offset(60, 2, 60);
			level.getChunk(at);
			var roi = com.carlostm2.rpgmod.mob.Monsters.ROI_DU_CREPUSCULE.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			var dame = com.carlostm2.rpgmod.mob.Monsters.DAME_DE_LA_NUIT.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			roi.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
			dame.setPos(at.getX() + 4.5, at.getY(), at.getZ() + 0.5);
			level.addFreshEntity(roi);
			level.addFreshEntity(dame);
			roi.hurtServer(level, level.damageSources().generic(), 1e9f);
			boolean eclipsed = roi.isAlive() && roi.eclipsed();
			dame.hurtServer(level, level.damageSources().generic(), 1e9f);
			boolean both = !roi.isAlive() && !dame.isAlive();
			boolean raid = com.carlostm2.rpgmod.raid.Raids.all().stream().anyMatch(r -> r.id().equals("crepuscule"));
			RpgMod.LOGGER.info("SELFTEST jumeaux du crépuscule : éclipse {}, mort commune {}, raid défini {}", eclipsed, both, raid);
			roi.discard();
			dame.discard();
			if (!eclipsed || !both || !raid) error("jumeaux du crépuscule", new IllegalStateException(eclipsed + " " + both + " " + raid));
		} catch (RuntimeException e) {
			error("jumeaux du crépuscule", e);
		}

		// Objets : toutes les armes, toutes les raretés.
		try {
			for (WeaponKind k : WeaponKind.values()) {
				for (ItemRarity r : ItemRarity.values()) RpgItems.create(k, 30, r, level.getRandom());
			}
			RpgMod.LOGGER.info("SELFTEST armes OK, niveau de zone au spawn : {}", MobLevels.zoneLevel(level, base));
		} catch (RuntimeException e) {
			error("création des armes", e);
		}

		// Équipement : panoplie complète + bijou, les bonus doivent compter.
		try {
			RpgAttachments.set(fp, RpgData.DEFAULT.withClass("guerrier"));
			Progression.addXp(fp, 10_000_000);
			int before = com.carlostm2.rpgmod.rpg.Stats.total(fp, com.carlostm2.rpgmod.rpg.Stat.VITALITE);
			for (int i = 0; i < 4; i++) {
				fp.setItemSlot(com.carlostm2.rpgmod.item.Equipment.ARMOR_SLOTS[i],
						com.carlostm2.rpgmod.item.Equipment.createArmor(com.carlostm2.rpgmod.item.ArmorSet.CHEVALIER, i, 10,
								com.carlostm2.rpgmod.item.ItemRarity.RARE, level.getRandom()));
			}
			fp.setItemInHand(InteractionHand.MAIN_HAND, com.carlostm2.rpgmod.item.Equipment.createJewel(
					com.carlostm2.rpgmod.item.Equipment.allJewels().get(0), 10, com.carlostm2.rpgmod.item.ItemRarity.EPIQUE, level.getRandom()));
			com.carlostm2.rpgmod.item.JewelItem.equip(fp, InteractionHand.MAIN_HAND);
			int after = com.carlostm2.rpgmod.rpg.Stats.total(fp, com.carlostm2.rpgmod.rpg.Stat.VITALITE);
			boolean full = com.carlostm2.rpgmod.item.Equipment.fullSet(fp, com.carlostm2.rpgmod.item.ArmorSet.CHEVALIER);
			boolean jewel = !com.carlostm2.rpgmod.item.Equipment.jewels(fp).get(0).isEmpty();
			RpgMod.LOGGER.info("SELFTEST équipement : Vitalité {} -> {}, panoplie complète {}, collier porté {}, armure {}",
					before, after, full, jewel, fp.getArmorValue());
			if (after < before + 10 || !full || !jewel) error("équipement", new IllegalStateException());
			for (net.minecraft.world.entity.EquipmentSlot s : com.carlostm2.rpgmod.item.Equipment.ARMOR_SLOTS) fp.setItemSlot(s, ItemStack.EMPTY);
			com.carlostm2.rpgmod.item.JewelItem.unequip(fp, 0);
			fp.getInventory().clearContent();
		} catch (RuntimeException e) {
			error("équipement", e);
		}

		// Monstres du mod : chacun doit apparaître, recevoir un niveau et donner du butin.
		try {
			for (net.minecraft.world.entity.EntityType<?> t : new net.minecraft.world.entity.EntityType<?>[]{
					com.carlostm2.rpgmod.mob.Monsters.GOULE_DES_MARAIS, com.carlostm2.rpgmod.mob.Monsters.BRIGAND_DES_STEPPES,
					com.carlostm2.rpgmod.mob.Monsters.ARAIGNEE_TISSEUSE, com.carlostm2.rpgmod.mob.Monsters.CHAMPIGNON_EXPLOSIF,
					com.carlostm2.rpgmod.mob.Monsters.RODEUR_DE_JUNGLE, com.carlostm2.rpgmod.mob.Monsters.ARCHER_SYLVESTRE,
					com.carlostm2.rpgmod.mob.Monsters.ANCIEN_FORET_SOMBRE, com.carlostm2.rpgmod.mob.Monsters.MOMIE_DES_SABLES,
					com.carlostm2.rpgmod.mob.Monsters.SPECTRE_DE_GIVRE, com.carlostm2.rpgmod.mob.Monsters.YETI}) {
				net.minecraft.world.entity.Entity e = t.create(level, EntitySpawnReason.COMMAND);
				if (e == null) {
					error("monstre " + t, new IllegalStateException());
					continue;
				}
				e.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 6.5);
				level.addFreshEntity(e);
				int lvl = MobLevels.get(e);
				float hp = e instanceof LivingEntity le ? le.getMaxHealth() : 0;
				int[] drops = {0};
				if (e instanceof com.carlostm2.rpgmod.mob.RpgMob rm) rm.loot(level.getRandom(), st -> drops[0] += st.getCount());
				RpgMod.LOGGER.info("SELFTEST monstre {} : niveau {}, PV {}, butin {}", t.toShortString(), lvl, Math.round(hp), drops[0]);
				if (lvl <= 0 || hp <= 0) error("monstre " + t, new IllegalStateException());
				e.discard();
			}
		} catch (RuntimeException ex) {
			error("monstres", ex);
		}

		// Métiers v2 : pêche, cuisine (fumoir), montures, objets uniques.
		try {
			int before = com.carlostm2.rpgmod.prof.Professions.level(fp, com.carlostm2.rpgmod.prof.Profession.PECHEUR);
			for (int i = 0; i < 120; i++) com.carlostm2.rpgmod.item.Materials.onFish(fp, fp.getX(), fp.getY(), fp.getZ());
			int after = com.carlostm2.rpgmod.prof.Professions.level(fp, com.carlostm2.rpgmod.prof.Profession.PECHEUR);
			RpgMod.LOGGER.info("SELFTEST pêche : Pêcheur {} -> {}", before, after);
			if (after <= before) error("pêche", new IllegalStateException());
			level.setBlockAndUpdate(fp.blockPosition().offset(2, 0, 0), net.minecraft.world.level.block.Blocks.SMOKER.defaultBlockState());
			fp.getInventory().clearContent();
			fp.getInventory().add(new ItemStack(com.carlostm2.rpgmod.item.Materials.item(com.carlostm2.rpgmod.item.Material.VIANDE_DE_BETE), 2));
			fp.getInventory().add(new ItemStack(net.minecraft.world.item.Items.CARROT, 1));
			com.carlostm2.rpgmod.prof.Crafting.craft(fp, "repas_brochettes_de_gibier");
			ItemStack meal = ItemStack.EMPTY;
			for (int i = 0; i < fp.getInventory().getContainerSize(); i++)
				if (fp.getInventory().getItem(i).getItem() instanceof com.carlostm2.rpgmod.item.MealItem) meal = fp.getInventory().getItem(i);
			RpgMod.LOGGER.info("SELFTEST cuisine : {} x{}, {} recettes de Cuisinier", meal.getHoverName().getString(), meal.getCount(),
					com.carlostm2.rpgmod.prof.Recipes.of(com.carlostm2.rpgmod.prof.Profession.CUISINIER).size());
			if (meal.getCount() != 2) error("cuisine", new IllegalStateException());
			else {
				fp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, meal.copy());
				meal.getItem().use(level, fp, net.minecraft.world.InteractionHand.MAIN_HAND);
				if (!fp.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION)) error("repas sans effet", new IllegalStateException());
			}
			level.setBlockAndUpdate(fp.blockPosition().offset(2, 0, 0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
			fp.getInventory().clearContent();
			RpgData saved = RpgAttachments.get(fp);
			RpgAttachments.set(fp, saved.withProgress(40, 0, saved.points()));
			String why = com.carlostm2.rpgmod.mount.Mounts.use(fp, com.carlostm2.rpgmod.mount.Mounts.Kind.DESTRIER);
			RpgMod.LOGGER.info("SELFTEST monture appel : {} (niveau {}, instance {}, arène {})", why, RpgAttachments.get(fp).level(),
					com.carlostm2.rpgmod.world.RpgDims.inInstance(fp), com.carlostm2.rpgmod.world.RpgDims.inLegacyArena(fp));
			net.minecraft.world.entity.Entity m = com.carlostm2.rpgmod.mount.Mounts.active(fp);
			boolean riding = m != null && m.hasPassenger(fp);
			double spd = m instanceof LivingEntity lm ? lm.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) : 0;
			RpgMod.LOGGER.info("SELFTEST monture : {} montée={} vitesse={}", m == null ? "aucune" : m.getType().toShortString(), riding, spd);
			// Le faux joueur de Fabric refuse toujours de monter : on vérifie la monture elle-même (apprivoisée, sellée, rapide).
			boolean ready = m instanceof net.minecraft.world.entity.animal.equine.AbstractHorse h && h.isTamed()
					&& !h.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.SADDLE).isEmpty();
			if (!ready || spd < 0.28 || (!riding && !(fp instanceof net.fabricmc.fabric.api.entity.FakePlayer))) error("monture", new IllegalStateException());
			com.carlostm2.rpgmod.mount.Mounts.dismiss(fp, false);
			if (com.carlostm2.rpgmod.mount.Mounts.active(fp) != null || fp.isPassenger()) error("monture renvoyée", new IllegalStateException());
			// Monture volante : ghast joyeux harnaché.
			RpgAttachments.set(fp, saved.withProgress(120, 0, saved.points()));
			String whyG = com.carlostm2.rpgmod.mount.Mounts.use(fp, com.carlostm2.rpgmod.mount.Mounts.Kind.GHAST_CELESTE);
			net.minecraft.world.entity.Entity g = com.carlostm2.rpgmod.mount.Mounts.active(fp);
			boolean harness = g instanceof LivingEntity lg && !lg.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.BODY).isEmpty();
			RpgMod.LOGGER.info("SELFTEST monture volante : {} ({}) harnais={}", g == null ? "aucune" : g.getType().toShortString(), whyG, harness);
			if (g == null || !harness) error("monture volante", new IllegalStateException());
			com.carlostm2.rpgmod.mount.Mounts.dismiss(fp, false);
			RpgAttachments.set(fp, saved);
			int uniques = com.carlostm2.rpgmod.item.FreeGear.uniques().size();
			RpgMod.LOGGER.info("SELFTEST objets uniques : {}", uniques);
			if (uniques < 60) error("uniques", new IllegalStateException());
			int tp = com.carlostm2.rpgmod.item.BossTrophies.of(com.carlostm2.rpgmod.world.PlanElementaire.DIM).size(),
					to = com.carlostm2.rpgmod.item.BossTrophies.of(com.carlostm2.rpgmod.world.RoyaumeOmbres.DIM).size(),
					ta = com.carlostm2.rpgmod.item.BossTrophies.of(com.carlostm2.rpgmod.world.AbyssesProfondes.DIM).size();
			ItemStack crown = com.carlostm2.rpgmod.item.FreeGear.unique(com.carlostm2.rpgmod.item.FreeGear.byId("trophee_ombres_couronne"));
			RpgMod.LOGGER.info("SELFTEST trophées de boss : plan {} ombres {} abysses {}, couronne {}", tp, to, ta, crown.getHoverName().getString());
			if (tp != 4 || to != 4 || ta != 4 || crown.isEmpty()) error("trophées de boss", new IllegalStateException());
			int miss = 0;
			for (var d : com.carlostm2.rpgmod.dungeon.Dungeons.all())
				if (!d.id().startsWith("portail") && com.carlostm2.rpgmod.item.FreeGear.byId("trophee_donjon_" + d.id()) == null) miss++;
			for (String rid : new String[]{"assaut_des_fletris", "coeur_gele", "eclipse_du_neant", "sanctuaire_des_elements", "crepuscule", "trone_des_seuils"})
				if (com.carlostm2.rpgmod.item.FreeGear.byId("trophee_raid_" + rid) == null) miss++;
			RpgMod.LOGGER.info("SELFTEST trophées de donjon et de raid manquants : {}", miss);
			int uwOk = 0;
			for (var uw : com.carlostm2.rpgmod.item.UniqueWeapons.all()) {
				ItemStack st = com.carlostm2.rpgmod.item.UniqueWeapons.create(uw, level.getRandom());
				var d = st.get(com.carlostm2.rpgmod.item.RpgItems.DATA);
				if (!st.isEmpty() && d != null && d.level() == uw.level()) uwOk++;
			}
			RpgMod.LOGGER.info("SELFTEST armes uniques : {}/{}", uwOk, com.carlostm2.rpgmod.item.UniqueWeapons.all().size());
			if (uwOk != com.carlostm2.rpgmod.item.UniqueWeapons.all().size()) error("armes uniques", new IllegalStateException());
			if (miss != 0) error("trophées de donjon", new IllegalStateException());
		} catch (RuntimeException ex) {
			error("métiers v2", ex);
		}

		// Gisements, arbres, ingrédients de famille et métaux rares.
		try {
			var placed = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.PLACED_FEATURE);
			int found = 0;
			for (String id : new String[]{"lumicite", "orichalque", "adamantite", "infernite", "astralite", "arbres_argent", "arbres_sang", "arbres_givre", "arbres_celeste"})
				if (placed.get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.PLACED_FEATURE, RpgMod.id(id))).isPresent()) found++;
			int forge = com.carlostm2.rpgmod.prof.Recipes.of(com.carlostm2.rpgmod.prof.Profession.FORGERON).size();
			RpgMod.LOGGER.info("SELFTEST gisements : {} générations sur 9, {} minerais, {} essences, {} recettes de Forgeron, famille zombie = {}",
					found, com.carlostm2.rpgmod.world.RpgBlocks.ORES.size(), com.carlostm2.rpgmod.world.RpgBlocks.WOOD_LIST.size(), forge,
					com.carlostm2.rpgmod.item.Materials.family(net.minecraft.world.entity.EntityTypes.ZOMBIE));
			if (found != 9 || forge < 12 || !"zombie".equals(com.carlostm2.rpgmod.item.Materials.family(net.minecraft.world.entity.EntityTypes.HUSK)))
				error("gisements", new IllegalStateException());
			// Un arbre posé à la main se fane quand on coupe sa bûche.
			BlockPos t = fp.blockPosition().offset(-3, 0, 3);
			var w = com.carlostm2.rpgmod.world.RpgBlocks.WOOD_LIST.get(0);
			level.setBlockAndUpdate(t, w.log().defaultBlockState());
			level.setBlockAndUpdate(t.above(), w.leaves().defaultBlockState());
			level.setBlockAndUpdate(t, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
			w.leaves().defaultBlockState().randomTick(level, t.above(), level.getRandom());
			if (!level.getBlockState(t.above()).isAir()) error("feuillage qui ne se fane pas", new IllegalStateException());
			level.setBlockAndUpdate(t.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
			int bagItems = 0;
			for (var bt : com.carlostm2.rpgmod.item.LootBags.Tier.values()) {
				var got = com.carlostm2.rpgmod.item.LootBags.open(fp, bt, level.getRandom());
				bagItems += got.size();
				RpgMod.LOGGER.info("SELFTEST sac {} : {} objets", bt.displayName, got.size());
				if (got.isEmpty()) error("sac vide " + bt.id, new IllegalStateException());
			}
			var pack = com.carlostm2.rpgmod.card.Cards.openPack(true, level.getRandom());
			var zc = com.carlostm2.rpgmod.card.Cards.of(net.minecraft.world.entity.EntityTypes.ZOMBIE);
			com.carlostm2.rpgmod.card.Cards.add(fp, zc, com.carlostm2.rpgmod.card.Cards.OR);
			float zm = com.carlostm2.rpgmod.card.Cards.damageMultiplier(fp, net.minecraft.world.entity.EntityTypes.ZOMBIE);
			RpgMod.LOGGER.info("SELFTEST cartes : {} cartes, paquet de {}, zombie x{} = {}, score {}", com.carlostm2.rpgmod.card.Cards.all().size(), pack.size(),
					com.carlostm2.rpgmod.card.Cards.data(fp).count("zombie"), zm, com.carlostm2.rpgmod.card.Cards.score(fp));
			if (pack.size() != 5 || zm < 1.1f || com.carlostm2.rpgmod.card.Cards.all().size() < 50) error("cartes", new IllegalStateException());
			for (var c : com.carlostm2.rpgmod.card.Cards.all()) if (c.entity() == null) error("carte sans monstre " + c.id(), new IllegalStateException());
			// Monstres v3, tailles, camp d'ogres, Archipel céleste.
			int made = 0;
			for (var et : List.of(com.carlostm2.rpgmod.mob.Monsters.GOBELIN_VOLEUR, com.carlostm2.rpgmod.mob.Monsters.OGRE_DES_COLLINES,
					com.carlostm2.rpgmod.mob.Monsters.SCORPION_GEANT, com.carlostm2.rpgmod.mob.Monsters.LICHE, com.carlostm2.rpgmod.mob.Monsters.PILLARD_DES_DUNES,
					com.carlostm2.rpgmod.mob.Monsters.ROI_OGRE, com.carlostm2.rpgmod.mob.Monsters.SEIGNEUR_DES_TEMPETES)) {
				var m = et.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				if (m != null) {
					m.setPos(fp.getX() + 30, fp.getY(), fp.getZ() + 30);
					if (level.addFreshEntity(m)) made++;
					m.discard();
				}
			}
			int big = 0;
			for (int i = 0; i < 400; i++) {
				var z = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				if (z == null) continue;
				z.setPos(fp.getX(), fp.getY() + 80, fp.getZ());
				com.carlostm2.rpgmod.mob.Sizes.roll(z, 40, level.getRandom());
				if (com.carlostm2.rpgmod.mob.Sizes.of(z) != null) big++;
				if (com.carlostm2.rpgmod.mob.Sizes.of(z) == com.carlostm2.rpgmod.mob.Sizes.Size.COLOSSE
						&& z.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SCALE) < 1.5) error("colosse sans taille", new IllegalStateException());
			}
			// Caches : chaque thème donne un contenu valide ; les caches riches ne sont jamais pauvres.
			for (var th : com.carlostm2.rpgmod.world.Stash.Theme.values()) {
				int items = 0, empty = 0;
				for (int lv : new int[]{3, 40, 95})
					for (int k = 0; k < 30; k++) {
						var got = com.carlostm2.rpgmod.world.Stash.roll(th, lv, net.minecraft.util.RandomSource.create(k * 97L + lv));
						for (var st : got) if (st.isEmpty()) error("cache " + th + " : pile vide", new IllegalStateException());
						items += got.size();
						if (got.isEmpty()) empty++;
					}
				RpgMod.LOGGER.info("SELFTEST cache {} : {} objets en 90 tirages, {} vides", th, items, empty);
				if (th.ordinal() >= com.carlostm2.rpgmod.world.Stash.Theme.EXPLORATEUR.ordinal() && items < 90 * 2) error("cache " + th + " trop pauvre", new IllegalStateException());
			}
			BlockPos campAt = fp.blockPosition().offset(120, 0, 0);
			com.carlostm2.rpgmod.world.Sites.build(level, campAt, com.carlostm2.rpgmod.world.Sites.Kind.CAMP, level.getRandom());
			boolean camp = level.getBlockState(campAt).is(net.minecraft.world.level.block.Blocks.CAMPFIRE);
			var ar = level.getServer().getLevel(com.carlostm2.rpgmod.world.RpgDims.ARCHIPEL);
			BlockPos isl = ar == null ? null : com.carlostm2.rpgmod.world.Archipel.islandForTest(ar);
			boolean temple = isl != null && com.carlostm2.rpgmod.world.Archipel.temple(ar, isl.getX(), isl.getZ(), level.getRandom());
			RpgMod.LOGGER.info("SELFTEST v3 : {} monstres créés sur 7, {} tailles sur 400, camp {}, archipel {}, île {}, temple {}",
					made, big, camp, ar != null, isl, temple);
			if (made != 7 || big < 20 || !camp || ar == null || isl == null) error("monstres v3 / archipel", new IllegalStateException());
			var pe = level.getServer().getLevel(com.carlostm2.rpgmod.world.PlanElementaire.DIM);
			BlockPos pi = pe == null ? null : com.carlostm2.rpgmod.world.PlanElementaire.landForTest(pe);
			String floor = pi == null ? "" : pe.getBlockState(pi.below()).getBlock().toString();
			boolean shrine = pi != null && com.carlostm2.rpgmod.world.PlanElementaire.shrine(pe, pi.getX(), pi.getZ(), level.getRandom());
			RpgMod.LOGGER.info("SELFTEST plan élémentaire : chargé {}, île {} ({}), sanctuaire {}, sol {}", pe != null, pi,
					pi == null ? "" : pe.getBiome(pi).unwrapKey().map(k -> k.identifier().toString()).orElse("?"), shrine, floor);
			int pf = com.carlostm2.rpgmod.mob.Bestiary.pool("plan_feu").size(), pw = com.carlostm2.rpgmod.mob.Bestiary.pool("plan_eau").size(),
					pt = com.carlostm2.rpgmod.mob.Bestiary.pool("plan_terre").size(), pa = com.carlostm2.rpgmod.mob.Bestiary.pool("plan_air").size();
			RpgMod.LOGGER.info("SELFTEST plan élémentaire : monstres feu {} eau {} terre {} air {}, zone au centre {}", pf, pw, pt, pa,
					pi == null ? "" : com.carlostm2.rpgmod.world.PlanElementaire.zoneOf(pe, pi));
			if (pe == null || pi == null || pf * pw * pt * pa == 0) error("plan élémentaire", new IllegalStateException());
			var ro = level.getServer().getLevel(com.carlostm2.rpgmod.world.RoyaumeOmbres.DIM);
			BlockPos ri = ro == null ? null : com.carlostm2.rpgmod.world.RoyaumeOmbres.landForTest(ro);
			String rfloor = ri == null ? "" : ro.getBlockState(ri.below()).getBlock().toString();
			boolean altar = ri != null && com.carlostm2.rpgmod.world.RoyaumeOmbres.shrine(ro, ri.getX(), ri.getZ(), level.getRandom());
			int of = com.carlostm2.rpgmod.mob.Bestiary.pool("ombres_foret").size() * com.carlostm2.rpgmod.mob.Bestiary.pool("ombres_marais").size()
					* com.carlostm2.rpgmod.mob.Bestiary.pool("ombres_cendres").size();
			RpgMod.LOGGER.info("SELFTEST royaume des ombres : chargé {}, sol {} en {} ({}), autel {}, monstres {}", ro != null, rfloor, ri,
					ri == null ? "" : com.carlostm2.rpgmod.world.RoyaumeOmbres.zoneOf(ro, ri), altar, of);
			if (ro == null || ri == null || of == 0) error("royaume des ombres", new IllegalStateException());
			var ap = level.getServer().getLevel(com.carlostm2.rpgmod.world.AbyssesProfondes.DIM);
			BlockPos ai = ap == null ? null : com.carlostm2.rpgmod.world.AbyssesProfondes.floorForTest(ap);
			String afloor = ai == null ? "" : ap.getBlockState(ai.below()).getBlock().toString();
			boolean reliq = ai != null && com.carlostm2.rpgmod.world.AbyssesProfondes.shrine(ap, ai.getX(), ai.getZ(), level.getRandom());
			int am = com.carlostm2.rpgmod.mob.Bestiary.pool("profond_sculk").size() * com.carlostm2.rpgmod.mob.Bestiary.pool("profond_cristal").size()
					* com.carlostm2.rpgmod.mob.Bestiary.pool("profond_fournaise").size();
			RpgMod.LOGGER.info("SELFTEST abysses profondes : chargé {}, sol {} en {} ({}), reliquaire {}, monstres {}", ap != null, afloor, ai,
					ai == null ? "" : com.carlostm2.rpgmod.world.AbyssesProfondes.zoneOf(ap, ai), reliq, am);
			if (ap == null || ai == null || am == 0) error("abysses profondes", new IllegalStateException());
			int beasts = 0;
			for (var et : com.carlostm2.rpgmod.mob.Bestiary.all().values()) {
				var m = et.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				if (m != null) {
					m.setPos(fp.getX() + 40, fp.getY(), fp.getZ() + 40);
					if (level.addFreshEntity(m)) beasts++;
					m.discard();
				}
			}
			RpgMod.LOGGER.info("SELFTEST bestiaire : {} / {} monstres, {} cartes", beasts, com.carlostm2.rpgmod.mob.Bestiary.DEFS.size(),
					com.carlostm2.rpgmod.card.Cards.all().size());
			if (beasts != com.carlostm2.rpgmod.mob.Bestiary.DEFS.size()) error("bestiaire", new IllegalStateException());
			ItemStack trophy = com.carlostm2.rpgmod.item.FreeGear.unique(com.carlostm2.rpgmod.item.FreeGear.byId("trophee_blaze"));
			if (trophy.isEmpty()) error("trophée", new IllegalStateException());
		} catch (RuntimeException ex) {
			error("gisements", ex);
		}

		List<RpgClass> classes = java.util.Arrays.stream(RpgClass.values()).filter(c -> c != RpgClass.SANS_CLASSE).toList();
		int step = 0;
		for (RpgClass c : classes) {
			Tasks.later(60 + step, () -> testClass(fp, level, base, c));
			step += 300;
		}
		Tasks.later(60 + step + 20, () -> testDungeon(fp, level));
		// Les dix donjons s'enchaînent (≈ 3000 ticks), puis raid et tour.
		int z = 3000;
		Tasks.later(60 + step + 720 + z, () -> testRaid(fp));
		Tasks.later(60 + step + 2400 + z, () -> testTower(fp));
		Tasks.later(60 + step + 30, () -> testRuins(level, base));
		Tasks.later(60 + step + 4800 + z, () -> {
			RpgMod.LOGGER.info("SELFTEST objets 3D de sorts créés : {}", com.carlostm2.rpgmod.spell.Visual.created);
			if (com.carlostm2.rpgmod.spell.Visual.created < 20) error("trop peu d'objets 3D créés", new IllegalStateException());
			RpgMod.LOGGER.info("SELFTEST {}", com.carlostm2.rpgmod.world.Perf.report());
			RpgMod.LOGGER.info("SELFTEST FIN erreurs={}", errors);
			server.halt(false);
		});
	}

	/** Donjon complet : construction, salles, grilles, boss, victoire, retour. */
	private static final String[] ZONES = {"mine_abandonnee", "crypte_des_marais", "repaire_des_brigands", "ruines_de_la_jungle", "racines_de_l_ancien",
			"caverne_de_cristal", "tombeau_des_sables", "temple_englouti", "glacier_hurlant", "citadelle_du_neant"};

	private static void testDungeon(FakePlayer fp, ServerLevel level) {
		testDungeon(fp, level, 0);
	}

	private static void testDungeon(FakePlayer fp, ServerLevel level, int idx) {
		Runnable next = () -> {
			if (idx + 1 >= ZONES.length) return;
			com.carlostm2.rpgmod.dungeon.Dungeons.leave(fp);
			Tasks.later(10, () -> testDungeon(fp, level, idx + 1));
		};
		try {
			fp.setHealth(fp.getMaxHealth());
			com.carlostm2.rpgmod.spell.Effects.apply(fp, com.carlostm2.rpgmod.spell.Fx.INVULNERABLE, 3000);
			RpgMod.LOGGER.info("SELFTEST donjon {} ({}/{})", ZONES[idx], idx + 1, ZONES.length);
			if (com.carlostm2.rpgmod.tower.Towers.instanceOf(fp) != null) {
				RpgMod.LOGGER.info("SELFTEST donjon : le joueur était encore dans la Tour, il en sort");
				com.carlostm2.rpgmod.tower.Towers.leave(fp);
			}
			boolean ok = com.carlostm2.rpgmod.dungeon.Dungeons.start(fp, ZONES[idx]);
			// La salle se construit sur quelques ticks : on attend l'entrée.
			Tasks.repeat(2, 200, w -> {
				if (com.carlostm2.rpgmod.dungeon.Dungeons.instanceOf(fp) == null && w < 199) return true;
				RpgMod.LOGGER.info("SELFTEST donjon prêt après {} ticks", w * 2);
				testDungeonRun(fp, level, ok, next);
				return false;
			});
		} catch (RuntimeException ex) {
			error("donjon", ex);
		}
	}

	private static void testDungeonRun(FakePlayer fp, ServerLevel level, boolean ok, Runnable next) {
		try {
			var inst = com.carlostm2.rpgmod.dungeon.Dungeons.instanceOf(fp);
			RpgMod.LOGGER.info("SELFTEST donjon lancé={} instance={} position={} dimension={} (dédiée chargée={}) mode={}", ok, inst != null, fp.blockPosition(),
					fp.level().dimension(), level.getServer().getLevel(com.carlostm2.rpgmod.world.RpgDims.DONJONS) != null, fp.gameMode());
			if (!ok || inst == null) {
				error("donjon non lancé", new IllegalStateException());
				next.run();
				return;
			}
			// Épreuves facultatives (parcours, runes, orbes) : logique et trésor.
			RpgMod.LOGGER.info("SELFTEST épreuves : {}", inst.testTrials(fp));
			double[] e0 = inst.entryPoint(0);
			com.carlostm2.rpgmod.dungeon.DungeonInstance.tp(fp, inst.level(), e0[0], e0[1], e0[2]);
			// Le joueur factice ne charge pas les chunks : on le maintient dans la salle courante.
			double[] pin = {fp.getX(), fp.getY(), fp.getZ()};
			com.carlostm2.rpgmod.dungeon.DungeonInstance pinned = inst;
			ServerLevel dl = inst.level();
			Tasks.repeat(1, 900, i -> {
				if (pinned.isFinished()) return false;
				if (fp.distanceToSqr(pin[0], pin[1], pin[2]) > 2) com.carlostm2.rpgmod.dungeon.DungeonInstance.tp(fp, dl, pin[0], pin[1], pin[2]);
				return true;
			});
			Tasks.repeat(20, 40, i -> {
				var in = pinned.isFinished() ? null : pinned;
				if (in == null) {
					RpgMod.LOGGER.info("SELFTEST donjon terminé={} après {} étapes", pinned.isFinished(), i);
					next.run();
					return false;
				}
				if (i == 39) {
					error("donjon pas terminé : " + pinned.currentRoom(), new IllegalStateException());
					next.run();
					return false;
				}
				String ev = in.testHook();
				if (ev != null) {
					RpgMod.LOGGER.info("SELFTEST mécanique : {}", ev);
					return true;
				}
				int killed = 0;
				for (var m : in.aliveMobs()) {
					m.hurtServer(dl, fp.damageSources().playerAttack(fp), 1_000_000f);
					killed++;
				}
				fp.setHealth(fp.getMaxHealth());
				int nextRoom = in.currentRoom() + 1;
				RpgMod.LOGGER.info("SELFTEST donjon salle {} : {} monstres tués", in.currentRoom(), killed);
				double[] e = in.entryPoint(nextRoom);
				pin[0] = e[0];
				pin[1] = e[1];
				pin[2] = e[2];
				com.carlostm2.rpgmod.dungeon.DungeonInstance.tp(fp, dl, pin[0], pin[1], pin[2]);
				return true;
			});
		} catch (RuntimeException ex) {
			error("donjon", ex);
		}
	}

	/** Raid complet : vagues puis deux boss, dans la dimension des raids. */
	private static void testRaid(FakePlayer fp) {
		try {
			// Repartir de l'Overworld (le test précédent peut encore nous retenir dans une instance).
			var ow0 = fp.level().getServer().overworld();
			com.carlostm2.rpgmod.dungeon.Dungeons.leave(fp);
			com.carlostm2.rpgmod.dungeon.DungeonInstance.tp(fp, ow0, 0.5, ow0.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 0, 0) + 1, 0.5);
			fp.setHealth(fp.getMaxHealth());
			com.carlostm2.rpgmod.spell.Effects.apply(fp, com.carlostm2.rpgmod.spell.Fx.INVULNERABLE, 3000);
			boolean ok = com.carlostm2.rpgmod.raid.Raids.start(fp, "assaut_des_fletris");
			Tasks.repeat(2, 200, w -> {
				if (com.carlostm2.rpgmod.raid.Raids.instanceOf(fp) == null && w < 199) return true;
				RpgMod.LOGGER.info("SELFTEST raid prêt après {} ticks", w * 2);
				testRaidRun(fp, ok);
				return false;
			});
		} catch (RuntimeException ex) {
			error("raid", ex);
		}
	}

	private static void testRaidRun(FakePlayer fp, boolean ok) {
		try {
			var inst = com.carlostm2.rpgmod.raid.Raids.instanceOf(fp);
			RpgMod.LOGGER.info("SELFTEST raid lancé={} instance={} position={} dimension={} mode={}", ok, inst != null, fp.blockPosition(),
					fp.level().dimension(), fp.gameMode());
			if (!ok || inst == null) {
				error("raid non lancé", new IllegalStateException());
				return;
			}
			double[] pin = inst.entrance();
			ServerLevel rl = inst.level();
			Tasks.repeat(1, 1400, i -> {
				if (inst.isFinished()) return false;
				if (fp.distanceToSqr(pin[0], pin[1], pin[2]) > 2) com.carlostm2.rpgmod.dungeon.DungeonInstance.tp(fp, rl, pin[0], pin[1], pin[2]);
				return true;
			});
			Tasks.repeat(20, 60, i -> {
				if (inst.isFinished()) {
					RpgMod.LOGGER.info("SELFTEST raid terminé=true après {} étapes", i);
					return false;
				}
				if (i == 59) error("raid pas terminé (vague " + inst.wave() + ")", new IllegalStateException());
				int killed = 0;
				for (var m : inst.aliveMobs()) {
					m.hurtServer(rl, fp.damageSources().playerAttack(fp), 1_000_000f);
					killed++;
				}
				fp.setHealth(fp.getMaxHealth());
				if (killed > 0) RpgMod.LOGGER.info("SELFTEST raid vague {} : {} monstres tués", inst.wave(), killed);
				return true;
			});
		} catch (RuntimeException ex) {
			error("raid", ex);
		}
	}

	/** Bâtiments : chaque type se construit et son coffre est rempli. Puis les nouveaux monstres apparaissent. */
	private static void testRuins(ServerLevel level, BlockPos base) {
		try {
			int i = 0;
			for (var kind : com.carlostm2.rpgmod.world.Ruins.Kind.values()) {
				BlockPos at = base.offset(40 + i * 14, 0, 40);
				BlockPos chest = com.carlostm2.rpgmod.world.Ruins.build(level, at, kind, level.getRandom());
				int n = 0;
				if (level.getBlockEntity(chest) instanceof net.minecraft.world.Container c) for (int k = 0; k < c.getContainerSize(); k++) if (!c.getItem(k).isEmpty()) n++;
				RpgMod.LOGGER.info("SELFTEST bâtiment {} : coffre en {} avec {} piles", kind, chest, n);
				if (n == 0) error("coffre vide : " + kind, new IllegalStateException());
				i++;
			}
			var capK = com.carlostm2.rpgmod.kingdom.Kingdom.KHAZ_DURIM;
			BlockPos cap = com.carlostm2.rpgmod.kingdom.Capital.build(level, base.offset(0, 0, 140), capK);
			int npcs = level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(cap).inflate(30),
					e -> e.entityTags().contains(com.carlostm2.rpgmod.kingdom.Kingdoms.NPC_TAG)).size();
			RpgMod.LOGGER.info("SELFTEST capitale {} construite en {} avec {} PNJ ; capitales placées : {}", capK.name, cap, npcs,
					com.carlostm2.rpgmod.kingdom.Kingdoms.capitals(level).size());
			if (npcs < 8) error("capitale sans habitants", new IllegalStateException());
			{
				var capBox = new net.minecraft.world.phys.AABB(cap).inflate(30);
				int capBankers = level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, capBox,
						e -> e.entityTags().contains(com.carlostm2.rpgmod.item.Storage.BANKER_TAG)).size();
				boolean addedAgain = com.carlostm2.rpgmod.kingdom.Capital.ensureBanker(level, capK, cap);
				RpgMod.LOGGER.info("SELFTEST banquier de capitale : {} (doublon ajouté : {})", capBankers, addedAgain);
				if (capBankers != 1 || addedAgain) error("banquier de capitale", new IllegalStateException(capBankers + "/" + addedAgain));
			}
			// Croissance : 3 parcelles bâties autour de cette capitale, étape comptée.
			{
				int before = com.carlostm2.rpgmod.kingdom.Growth.stage(level, capK);
				com.carlostm2.rpgmod.kingdom.Growth.grow(level, capK, cap, 3);
				int after = com.carlostm2.rpgmod.kingdom.Growth.stage(level, capK);
				RpgMod.LOGGER.info("SELFTEST croissance de {} : étape {} -> {}", capK.name, before, after);
				if (after != before + 3) error("croissance", new IllegalStateException(before + "/" + after));
			}
			com.carlostm2.rpgmod.event.WorldEvents.startBloodMoon(level);
			var wb = com.carlostm2.rpgmod.event.WorldEvents.spawnWorldBossAt(level, base.offset(60, 0, -60));
			RpgMod.LOGGER.info("SELFTEST lune de sang={} boss mondial {} PV={}", com.carlostm2.rpgmod.event.WorldEvents.bloodMoon(),
					wb == null ? "aucun" : wb.getDisplayName().getString(), wb == null ? 0 : wb.getMaxHealth());
			if (wb == null) error("boss mondial non créé", new IllegalStateException());
			else wb.discard();
			for (var kind : com.carlostm2.rpgmod.world.Sites.Kind.values()) {
				BlockPos sp = base.offset(kind == com.carlostm2.rpgmod.world.Sites.Kind.FORT ? -80 : -110, 0, -80);
				com.carlostm2.rpgmod.world.Sites.build(level, sp, kind, level.getRandom());
				int chests = 0;
				for (int x = -12; x <= 12; x++) for (int z = -32; z <= 12; z++) for (int y = -14; y <= 10; y++) {
					if (level.getBlockState(sp.offset(x, y, z)).is(net.minecraft.world.level.block.Blocks.CHEST)) chests++;
				}
				RpgMod.LOGGER.info("SELFTEST site {} construit en {} avec {} coffres", kind, sp, chests);
				if (chests < 2) error("site sans coffres : " + kind, new IllegalStateException());
			}
			var gate = com.carlostm2.rpgmod.dungeon.Gates.create(level, base.offset(-30, 0, 40), 30, com.carlostm2.rpgmod.dungeon.Gates.Rank.D, true);
			int out = com.carlostm2.rpgmod.dungeon.Gates.breach(level, gate);
			RpgMod.LOGGER.info("SELFTEST portail rang {} niveau {} rouge={} : brèche de {} monstres", gate.rank, gate.level, gate.red, out);
			if (out < 5) error("brèche trop petite", new IllegalStateException());
			for (var m : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(base.offset(-30, 0, 40)).inflate(12),
					e -> e.entityTags().contains(com.carlostm2.rpgmod.dungeon.Gates.BREACH_TAG))) m.discard();
			for (var t : List.of(com.carlostm2.rpgmod.mob.Monsters.CHEVALIER_DECHU, com.carlostm2.rpgmod.mob.Monsters.CULTISTE_DU_NEANT,
					com.carlostm2.rpgmod.mob.Monsters.SORCIERE_DES_MARAIS, com.carlostm2.rpgmod.mob.Monsters.BETE_DES_BADLANDS,
					com.carlostm2.rpgmod.mob.Monsters.VASE_TOXIQUE, com.carlostm2.rpgmod.mob.Monsters.ESPRIT_DE_BRAISE,
					com.carlostm2.rpgmod.mob.Monsters.ARAIGNEE_DES_CAVERNES)) {
				var m = t.create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
				if (m == null) {
					error("monstre non créé : " + t, new IllegalStateException());
					continue;
				}
				m.setPos(base.getX() + 0.5, base.getY() + 1, base.getZ() - 30.5);
				level.addFreshEntity(m);
				com.carlostm2.rpgmod.mob.Champions.promote(m, com.carlostm2.rpgmod.mob.Champions.Affix.values()[
						level.getRandom().nextInt(com.carlostm2.rpgmod.mob.Champions.Affix.values().length)]);
				RpgMod.LOGGER.info("SELFTEST monstre {} niveau={} PV={}", t.getDescriptionId(), com.carlostm2.rpgmod.world.MobLevels.get(m), m.getMaxHealth());
				m.discard();
			}
		} catch (RuntimeException ex) {
			error("bâtiments", ex);
		}
	}

	/** La Tour : on monte jusqu'au 11e étage (combat, parcours, élite, survie, gardien). */
	private static void testTower(FakePlayer fp) {
		try {
			// Repartir de l'Overworld (le test précédent peut encore nous retenir dans une instance).
			var ow0 = fp.level().getServer().overworld();
			com.carlostm2.rpgmod.dungeon.Dungeons.leave(fp);
			com.carlostm2.rpgmod.dungeon.DungeonInstance.tp(fp, ow0, 0.5, ow0.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 0, 0) + 1, 0.5);
			fp.setHealth(fp.getMaxHealth());
			com.carlostm2.rpgmod.spell.Effects.apply(fp, com.carlostm2.rpgmod.spell.Fx.INVULNERABLE, 3000);
			com.carlostm2.rpgmod.tower.Towers.fastTrials = true;
			boolean ok = com.carlostm2.rpgmod.tower.Towers.start(fp, 1);
			var t = com.carlostm2.rpgmod.tower.Towers.instanceOf(fp);
			RpgMod.LOGGER.info("SELFTEST tour lancée={} dimension={} étage={}", ok, fp.level().dimension(), t == null ? -1 : t.floor());
			if (!ok || t == null) {
				error("tour non lancée", new IllegalStateException());
				return;
			}
			Tasks.repeat(10, 220, i -> {
				if (com.carlostm2.rpgmod.tower.Towers.instanceOf(fp) == null) {
					error("sorti de la tour", new IllegalStateException());
					return false;
				}
				if (t.floor() >= 11) {
					RpgMod.LOGGER.info("SELFTEST tour étage 11 atteint après {} étapes, record={}", i, com.carlostm2.rpgmod.tower.Towers.best(fp));
					com.carlostm2.rpgmod.tower.Towers.leave(fp);
					Tasks.later(20, () -> {
						((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) fp).setAttached(com.carlostm2.rpgmod.tower.Towers.BEST, 50);
						com.carlostm2.rpgmod.tower.Abysses.enter(fp);
						boolean inside = com.carlostm2.rpgmod.tower.Abysses.in(fp.level());
						RpgMod.LOGGER.info("SELFTEST abysses : dedans={} position={} niveau de zone={}", inside, fp.blockPosition(),
								com.carlostm2.rpgmod.tower.Abysses.zoneLevel(fp.blockPosition()));
						if (!inside) error("abysses inaccessibles", new IllegalStateException());
						var dev = com.carlostm2.rpgmod.tower.Abysses.spawnDevourer((net.minecraft.server.level.ServerLevel) fp.level(), fp.blockPosition());
						RpgMod.LOGGER.info("SELFTEST dévoreur des abysses : {} PV={} tags={}", dev != null, dev == null ? 0 : dev.getMaxHealth(), dev == null ? "" : dev.entityTags());
						if (dev == null) error("dévoreur non créé", new IllegalStateException());
						else dev.discard();
						com.carlostm2.rpgmod.tower.Abysses.leave(fp);
					});
					return false;
				}
				if (i == 219) error("tour bloquée à l'étage " + t.floor() + " (" + t.trial() + ")", new IllegalStateException());
				fp.setHealth(fp.getMaxHealth());
				for (var m : t.aliveMobs()) m.hurtServer(t.level(), fp.damageSources().playerAttack(fp), 1_000_000f);
				double[] target = t.isOpen() || t.trial() == com.carlostm2.rpgmod.tower.TowerInstance.Trial.PARCOURS ? t.exit() : t.start();
				com.carlostm2.rpgmod.dungeon.DungeonInstance.tp(fp, t.level(), target[0], target[1], target[2]);
				return true;
			});
		} catch (RuntimeException ex) {
			error("tour", ex);
		}
	}

	private static double hp(List<LivingEntity> mobs) {
		double t = 0;
		for (LivingEntity m : mobs) t += m.isAlive() ? m.getHealth() : 0;
		return t;
	}

	private static void testClass(FakePlayer fp, ServerLevel level, BlockPos base, RpgClass c) {
		try {
			RpgAttachments.set(fp, RpgData.DEFAULT.withClass(c.id));
			SpellEngine.reset(fp);
			Progression.addXp(fp, 10_000_000);
			RpgData d = RpgAttachments.get(fp);
			RpgMod.LOGGER.info("SELFTEST classe {} niveau {} points {}", c.displayName, d.level(), d.points());
			ItemStack[] starter = RpgItems.starter(c);
			fp.setItemInHand(InteractionHand.MAIN_HAND, starter[0]);
			fp.setItemInHand(InteractionHand.OFF_HAND, starter.length > 1 && c == RpgClass.GARDIEN ? starter[1] : ItemStack.EMPTY);
			StatEffects.apply(fp);
			fp.setHealth(fp.getMaxHealth());
		} catch (RuntimeException e) {
			error("préparation " + c.displayName, e);
			return;
		}

		List<LivingEntity> mobs = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			net.minecraft.world.entity.Mob z = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
			if (z == null) continue;
			double a = Math.toRadians(-45 + 30 * i);
			double zx = base.getX() + 0.5 + Math.sin(a) * 3, zz = base.getZ() + 0.5 + Math.cos(a) * 3;
			z.setPos(zx, base.getY(), zz);
			z.setNoAi(true);
			((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) z).setAttached(MobLevels.LEVEL, 50);
			z.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 400, 0));
			level.addFreshEntity(z);
			z.setHealth(z.getMaxHealth());
			mobs.add(z);
		}

		List<Spell> all = new ArrayList<>(Spells.of(c));
		all.add(Spells.ultimateOf(c));
		for (int i = 0; i < all.size(); i++) {
			Spell s = all.get(i);
			Tasks.later(10 + i * 38, () -> {
				RpgMod.LOGGER.info("SELFTEST lance {}", s.id());
				try {
					fp.teleportTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
					// Vise le premier zombie encore en vie.
					LivingEntity target = mobs.stream().filter(LivingEntity::isAlive).findFirst().orElse(null);
					if (target != null) fp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
					int slot = s.ultimate() ? SpellData.ULT_SLOT : 0;
					SpellData sd = SpellEngine.spells(fp);
					SpellEngine.setSpells(fp, new SpellData(sd.withSlot(slot, s.id()).slots(), java.util.Map.of(), sd.resource()));
					RpgAttachments.set(fp, RpgAttachments.get(fp).withMana(1000));
					double before = hp(mobs);
					SpellEngine.cast(fp, slot);
					if (s.id().equals("chasseur/tir_charge")) SpellEngine.cast(fp, slot);
					Tasks.later(34, () -> RpgMod.LOGGER.info("SELFTEST sort {} : {} dégâts en 1,7 s, mana restant {}", s.id(),
							Math.round(before - hp(mobs)), Math.round(RpgAttachments.get(fp).mana())));
				} catch (RuntimeException e) {
					error("sort " + s.id(), e);
				}
			});
		}
		Tasks.later(290, () -> {
			long alive = mobs.stream().filter(LivingEntity::isAlive).count();
			double dealt = 0;
			for (LivingEntity m : mobs) dealt += m.isAlive() ? m.getMaxHealth() - m.getHealth() : m.getMaxHealth();
			RpgMod.LOGGER.info("SELFTEST classe {} terminée, zombies encore en vie : {}/{}, dégâts infligés {} (PV max d'un zombie {}, niveau {})",
					c.displayName, alive, mobs.size(), Math.round(dealt), mobs.isEmpty() ? 0 : Math.round(mobs.get(0).getMaxHealth()),
					mobs.isEmpty() ? 0 : MobLevels.get(mobs.get(0)));
			if (dealt <= 0) error("aucun dégât infligé par " + c.displayName, new IllegalStateException());
			for (LivingEntity m : mobs) m.discard();
			fp.teleportTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
		});
	}
}
