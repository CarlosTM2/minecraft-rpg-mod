package com.carlostm2.rpgmod.world;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;

/**
 * Évite les tapis d'objets (pousses, bâtons, blocs cassés) quand une structure se pose : tout objet tombé tout seul
 * (sans lanceur) dans une zone de chantier récente, ou dans une capitale, disparaît. Ce que lance un joueur reste.
 */
public final class DropSweep {
	private record Zone(ServerLevel level, AABB box, long start, long until) {
	}

	private static final List<Zone> ZONES = new ArrayList<>();
	/** Rayon autour du centre d'une capitale où les objets tombés seuls disparaissent (chute des feuilles…). */
	public static final int CAPITAL_RADIUS = 150;

	private DropSweep() {
	}

	/** Zone de chantier : nettoyée maintenant et pendant 10 minutes (feuilles qui tombent ensuite). */
	public static synchronized void zone(ServerLevel l, AABB box) {
		AABB b = box.inflate(8);
		ZONES.removeIf(z -> z.level.getGameTime() > z.until);
		ZONES.add(new Zone(l, b, l.getGameTime(), l.getGameTime() + 12000));
		for (ItemEntity e : l.getEntitiesOfClass(ItemEntity.class, b, e -> stray(e) && (leafy(e) || block(e)))) e.discard();
	}

	public static void zone(ServerLevel l, int x, int z, int r) {
		zone(l, new AABB(x - r, l.getMinY(), z - r, x + r, l.getMaxY(), z + r));
	}

	private static boolean stray(ItemEntity e) {
		return e.getOwner() == null;
	}

	/** Ce que lâchent les feuilles qui se décomposent. */
	private static boolean leafy(ItemEntity e) {
		var st = e.getItem();
		return st.is(net.minecraft.tags.ItemTags.SAPLINGS) || st.is(net.minecraft.world.item.Items.STICK) || st.is(net.minecraft.world.item.Items.APPLE);
	}

	/** Bloc cassé par le chantier lui-même. */
	private static boolean block(ItemEntity e) {
		return e.getItem().getItem() instanceof net.minecraft.world.item.BlockItem;
	}

	public static void init() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (!(entity instanceof ItemEntity it) || !stray(it)) return;
			if (inZone(level, it)) it.discard();
		});
	}

	private static synchronized boolean inZone(ServerLevel level, ItemEntity it) {
		long now = level.getGameTime();
		// Chantier récent : les blocs cassés pendant 2 minutes, les pousses et bâtons des feuilles pendant 10 minutes.
		for (Zone z : ZONES)
			if (z.level == level && now <= z.until && z.box.contains(it.position()) && (leafy(it) || (block(it) && now <= z.start + 2400))) return true;
		// Capitales : seulement ce que lâchent les feuilles (les objets des monstres et ce que minent les joueurs restent).
		if (leafy(it) && level == level.getServer().overworld()) {
			for (com.carlostm2.rpgmod.kingdom.Kingdom k : com.carlostm2.rpgmod.kingdom.Kingdom.values()) {
				var c = com.carlostm2.rpgmod.kingdom.Kingdoms.capital(level, k);
				if (c != null && Math.abs(c.getX() - it.getX()) < CAPITAL_RADIUS && Math.abs(c.getZ() - it.getZ()) < CAPITAL_RADIUS) return true;
			}
		}
		return false;
	}
}
