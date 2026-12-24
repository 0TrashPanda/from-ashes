package dev.trashpanda.fromashes.tools;

/**
 * The shapes a tool can have.
 *
 * @see ToolStats
 */
public enum ToolKind {
	KNIFE("knife", true, 3.0F, 110, 3.0F, -1.8F),
	AXE("axe", true, 3.0F, 160, 6.0F, -3.2F),
	HAMMER("hammer", false, 2.5F, 180, 5.0F, -3.2F),
	/** Reaches further than anything else, and hits harder the faster you run at something. */
	SPEAR("spear", true, 0.0F, 140, 4.0F, -2.7F);

	private final String id;
	private final boolean blade;
	private final float speed;
	private final int uses;
	private final float damage;
	private final float attackSpeed;

	ToolKind(final String id, final boolean blade, final float speed, final int uses, final float damage, final float attackSpeed) {
		this.id = id;
		this.blade = blade;
		this.speed = speed;
		this.uses = uses;
		this.damage = damage;
		this.attackSpeed = attackSpeed;
	}

	public String id() {
		return this.id;
	}

	/** Blades work by sharpness, the others by hardness. */
	public boolean blade() {
		return this.blade;
	}

	float speed() {
		return this.speed;
	}

	float uses() {
		return this.uses;
	}

	float damage() {
		return this.damage;
	}

	float attackSpeed() {
		return this.attackSpeed;
	}
}
