package dev.trashpanda.fromashes.kiln;

import net.minecraft.world.item.Item;

/**
 * Something a kiln can do.
 *
 * @param from  what goes in
 * @param count how many of it take one place
 * @param heat  degrees it needs
 * @param ticks it needs at that heat
 * @param to    what comes out
 * @param made  how many of that
 */
public record Firing(Item from, int count, int heat, int ticks, Item to, int made) {
}
