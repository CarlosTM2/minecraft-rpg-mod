package com.carlostm2.rpgmod.spell;

import com.carlostm2.rpgmod.mixin.DisplayAccessor;
import com.carlostm2.rpgmod.mixin.ItemDisplayAccessor;
import com.mojang.math.Transformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

/**
 * Objet 3D visible qui matérialise un sort (lame, dague, orbe, tourelle…).
 * C'est une entité d'affichage vanilla : le jeu l'affiche et l'anime en douceur, sans code côté client.
 * Elle porte une étiquette pour être supprimée si le serveur s'arrête pendant le sort.
 */
public final class Visual {
	public static final String TAG = "rpgmod_fx";
	/** Pour les sprites d'objets (épée, flèche…) dessinés en diagonale : on les redresse. */
	private static final Quaternionf SPRITE_UPRIGHT = new Quaternionf().rotateZ((float) Math.toRadians(-45));

	private static final Set<Visual> ALL = new HashSet<>();
	private static final Set<java.util.UUID> LIVE = new HashSet<>();

	/** Garde une entité d'affichage créée ailleurs (texte flottant) à l'abri du nettoyage. */
	public static void track(net.minecraft.world.entity.Entity e, boolean live) {
		if (live) LIVE.add(e.getUUID());
		else LIVE.remove(e.getUUID());
	}

	private final Display.ItemDisplay entity;
	private float scale;
	private Quaternionf rotation = new Quaternionf();
	private Vector3f translation = new Vector3f();
	private final boolean sprite;
	/** Suit la position de l'objet de sort qui le porte, avec ce décalage. */
	public boolean follow;
	public Vec3 anchor = Vec3.ZERO;

	private Visual(Display.ItemDisplay entity, float scale, boolean sprite) {
		this.entity = entity;
		this.scale = scale;
		this.sprite = sprite;
	}

	/**
	 * Fait apparaître un objet visible.
	 * @param sprite vrai pour un objet plat dessiné en diagonale (épée, flèche, dague…)
	 */
	public static Visual spawn(ServerLevel level, Vec3 pos, ItemStack model, float scale, boolean sprite) {
		Display.ItemDisplay d = EntityTypes.ITEM_DISPLAY.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
		if (d == null) return null;
		d.setPos(pos.x, pos.y, pos.z);
		d.addTag(TAG);
		((ItemDisplayAccessor) d).rpgmod$setItemStack(model);
		((ItemDisplayAccessor) d).rpgmod$setItemTransform(ItemDisplayContext.NONE);
		DisplayAccessor acc = (DisplayAccessor) d;
		acc.rpgmod$setPosRotInterpolationDuration(2);
		acc.rpgmod$setViewRange(1.5f);
		Visual v = new Visual(d, scale, sprite);
		v.apply(0);
		LIVE.add(d.getUUID());
		created++;
		level.addFreshEntity(d);
		ALL.add(v);
		return v;
	}

	public static Visual spawn(ServerLevel level, Vec3 pos, ItemLike item, float scale, boolean sprite) {
		return spawn(level, pos, new ItemStack(item), scale, sprite);
	}

	/** Toujours pleinement éclairé (orbes, esprits, lames spectrales). */
	public Visual glow() {
		((DisplayAccessor) entity).rpgmod$setBrightnessOverride(Brightness.FULL_BRIGHT);
		return this;
	}

	/** Toujours tourné vers la caméra (orbes plates). */
	public Visual billboard() {
		((DisplayAccessor) entity).rpgmod$setBillboardConstraints(Display.BillboardConstraints.CENTER);
		return this;
	}

	public boolean alive() {
		return !entity.isRemoved();
	}

	public void moveTo(Vec3 pos) {
		if (!alive()) return;
		entity.teleportTo(pos.x, pos.y, pos.z);
	}

	/** Oriente l'objet dans une direction (la pointe d'une épée ou d'une flèche vers l'avant). */
	public Visual pointTo(Vec3 dir, int interpolation) {
		if (dir.lengthSqr() < 1e-6) return this;
		Vector3f d = new Vector3f((float) dir.x, (float) dir.y, (float) dir.z).normalize();
		rotation = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), d);
		apply(interpolation);
		return this;
	}

	/** Rotation libre autour d'un axe, en degrés (pour faire tourner une faux, une tourelle…). */
	public Visual rotate(Vector3f axis, float degrees, int interpolation) {
		rotation = new Quaternionf().rotateAxis((float) Math.toRadians(degrees), axis.x, axis.y, axis.z);
		apply(interpolation);
		return this;
	}

	public Visual rotation(Quaternionf q, int interpolation) {
		rotation = new Quaternionf(q);
		apply(interpolation);
		return this;
	}

	public Visual scale(float s, int interpolation) {
		scale = s;
		apply(interpolation);
		return this;
	}

	/** Décalage du modèle par rapport à la position de l'entité (en blocs). */
	public Visual offset(Vec3 o, int interpolation) {
		translation = new Vector3f((float) o.x, (float) o.y, (float) o.z);
		apply(interpolation);
		return this;
	}

	private void apply(int interpolation) {
		Quaternionf right = sprite ? new Quaternionf(SPRITE_UPRIGHT) : new Quaternionf();
		Transformation t = new Transformation(translation, new Quaternionf(rotation), new Vector3f(scale, scale, scale), right);
		DisplayAccessor acc = (DisplayAccessor) entity;
		acc.rpgmod$setTransformationInterpolationDelay(0);
		acc.rpgmod$setTransformationInterpolationDuration(Math.max(0, interpolation));
		acc.rpgmod$setTransformation(t);
	}

	public void remove() {
		if (!entity.isRemoved()) entity.discard();
		ALL.remove(this);
		LIVE.remove(entity.getUUID());
	}

	/** Supprime les objets restés d'une session précédente (serveur arrêté pendant un sort). */
	public static void onEntityLoad(Entity e) {
		if (e instanceof Display && !LIVE.contains(e.getUUID()) && e.entityTags().contains(TAG)) e.discard();
	}

	/** Nombre total d'objets 3D créés depuis le démarrage (pour le test automatique). */
	public static int created;

	public static void removeAll() {
		for (Visual v : new HashSet<>(ALL)) v.remove();
		ALL.clear();
		LIVE.clear();
	}
}
