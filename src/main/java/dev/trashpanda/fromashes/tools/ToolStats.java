package dev.trashpanda.fromashes.tools;

/**
 * How a tool's parts decide what it can do. Plain numbers only, so it can be tested without the game.
 *
 * <p>Sharpness and toughness pull in different directions, as in real life: obsidian cuts best and breaks first, basalt cuts
 * slowly and lasts. A tool is also only as good as its weakest joint.
 */
public record ToolStats(float speed, int uses, float damage) {
	/** A tool with poor parts still survives this share of its uses. */
	private static final float MIN_HEAD = 0.1F;
	private static final float MIN_JOINT = 0.4F;

	/**
	 * @param effect how good the head is at this tool's job: sharpness for blades, hardness for hammers
	 */
	public static ToolStats of(final ToolKind kind, final float effect, final float headToughness, final float handleToughness, final float bindingToughness) {
		float head = MIN_HEAD + (1.0F - MIN_HEAD) * headToughness;
		float joint = MIN_JOINT + (1.0F - MIN_JOINT) * Math.min(handleToughness, bindingToughness);
		return new ToolStats(
			1.0F + kind.speed() * effect,
			Math.max(1, Math.round(kind.uses() * head * joint)),
			kind.damage() * (0.5F + 0.5F * effect)
		);
	}
}
