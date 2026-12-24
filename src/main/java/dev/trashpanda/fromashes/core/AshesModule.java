package dev.trashpanda.fromashes.core;

/**
 * One self-contained part of the mod. Modules only talk to the modules below them, so each can become its own mod.
 * The allowed dependencies are checked by {@code ModuleBoundariesTest} and explained in docs/ARCHITECTURE.md.
 */
public interface AshesModule {
	void initialize();
}
