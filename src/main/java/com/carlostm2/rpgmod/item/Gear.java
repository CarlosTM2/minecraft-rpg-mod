package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.rpg.RpgData;
import com.carlostm2.rpgmod.rpg.Stat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Armes tenues : type, bonus de stats (seulement pour sa classe et à son niveau). */
public final class Gear {
	private Gear() {
	}

	/** L'objet compte-t-il pour ce joueur (bonne classe, niveau suffisant) ? */
	public static boolean usable(Player p, ItemStack stack) {
		WeaponKind k = RpgItems.kindOf(stack);
		RpgData d = RpgAttachments.get(p);
		if (k == null || d.clazz().orElse(null) != k.clazz) return false;
		RpgItemData data = stack.get(RpgItems.DATA);
		return data == null || data.level() <= d.level();
	}

	public static int bonus(Player p, Stat s) {
		int total = Equipment.bonus(p, s);
		for (ItemStack st : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) {
			RpgItemData data = st.get(RpgItems.DATA);
			if (data != null && usable(p, st)) total += data.affix(s);
		}
		return total;
	}

	/** Arme de sa classe tenue en main (ou bouclier en seconde main pour le Gardien). */
	public static WeaponKind classWeapon(Player p) {
		RpgClass c = RpgAttachments.get(p).clazz().orElse(null);
		if (c == null) return null;
		WeaponKind main = RpgItems.kindOf(p.getMainHandItem());
		if (main != null && main.clazz == c) return main;
		WeaponKind off = RpgItems.kindOf(p.getOffhandItem());
		if (off != null && off.clazz == c) return off;
		return null;
	}

	public static boolean holds(Player p, WeaponKind k) {
		return RpgItems.kindOf(p.getMainHandItem()) == k || RpgItems.kindOf(p.getOffhandItem()) == k;
	}

	public static WeaponKind mainKind(Player p) {
		return RpgItems.kindOf(p.getMainHandItem());
	}
}
