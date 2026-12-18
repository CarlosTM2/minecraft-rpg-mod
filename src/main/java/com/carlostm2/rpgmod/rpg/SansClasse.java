package com.carlostm2.rpgmod.rpg;

import java.util.LinkedHashMap;
import java.util.Map;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.item.WeaponKind;
import com.carlostm2.rpgmod.spell.Spell;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Sans-Classe : toutes les armes, aucun sort au départ. Tuer {@link #MASTERY} monstres avec les armes d'une classe la
 * « maîtrise » : ses sorts jusqu'au niveau {@link #SPELL_CAP} deviennent choisissables (menu Sorts, flèches de classe).
 * Pas d'ultime, pas de deuxième classe ni d'Éveil : +10 % d'XP en échange.
 */
public final class SansClasse {
	public static final int MASTERY = 50, SPELL_CAP = 40;
	/** "classe:compte;…" (synchronisé au joueur : le menu montre ce qui est maîtrisé). */
	public static final AttachmentType<String> KILLS = AttachmentRegistry.create(RpgMod.id("maitrises_sans_classe"),
			b -> b.persistent(Codec.STRING).initializer(() -> "").copyOnDeath()
					.syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.targetOnly()));

	private SansClasse() {
	}

	public static boolean is(Player p) {
		return RpgAttachments.get(p).clazz().orElse(null) == RpgClass.SANS_CLASSE;
	}

	public static Map<String, Integer> kills(Player p) {
		Map<String, Integer> m = new LinkedHashMap<>();
		for (String part : ((AttachmentTarget) p).getAttachedOrElse(KILLS, "").split(";")) {
			int i = part.indexOf(':');
			if (i > 0) try {
				m.put(part.substring(0, i), Integer.parseInt(part.substring(i + 1)));
			} catch (NumberFormatException ignored) {
			}
		}
		return m;
	}

	public static boolean mastered(Player p, RpgClass c) {
		return kills(p).getOrDefault(c.id, 0) >= MASTERY;
	}

	public static int masteredCount(Player p) {
		int n = 0;
		for (int v : kills(p).values()) if (v >= MASTERY) n++;
		return n;
	}

	/** Sorts : ceux des classes maîtrisées, jusqu'au niveau 40 et à son niveau ; jamais d'ultime. */
	public static boolean allowed(Player p, RpgData d, Spell s) {
		if (s.ultimate() || s.level() > Math.min(SPELL_CAP, d.level())) return false;
		if (com.carlostm2.rpgmod.spell.kit.HiddenSpells.is(s.id())) return false;
		return mastered(p, s.clazz());
	}

	public static void init() {
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
			if (!(src.getEntity() instanceof ServerPlayer p) || !is(p) || !(e instanceof net.minecraft.world.entity.monster.Enemy)) return;
			WeaponKind k = RpgItems.kindOf(p.getMainHandItem());
			if (k == null) return;
			Map<String, Integer> m = kills(p);
			int n = m.getOrDefault(k.clazz.id, 0) + 1;
			if (n > MASTERY) return;
			m.put(k.clazz.id, n);
			StringBuilder sb = new StringBuilder();
			for (var en : m.entrySet()) sb.append(en.getKey()).append(':').append(en.getValue()).append(';');
			((AttachmentTarget) p).setAttached(KILLS, sb.toString());
			if (n == MASTERY)
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Maîtrise : " + k.clazz.displayName + " ! Ses sorts (jusqu'au niveau " + SPELL_CAP
						+ ") sont maintenant dans ton menu Sorts.").withStyle(ChatFormatting.GOLD));
			else if (n % 10 == 0)
				p.sendOverlayMessage(Component.literal(k.clazz.displayName + " : " + n + "/" + MASTERY).withStyle(ChatFormatting.GRAY));
		});
	}
}
