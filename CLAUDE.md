# Rules for work on From Ashes

- **Not released yet: there are no old worlds.** Write no migration, and no code or tests to keep old blocks, items, recipes or saves working. Change or remove ids and data freely, and leave old worlds out of plans and reports. This rule ends only when the user says the mod is released.

## Working

- **Ask, do not work around.** When a program or setting is missing, ask for it with one command to copy.
- **Show first.** Get an OK before building something nobody asked for or changing what was approved. Build a small piece of a new way of playing first, and let it be played before the rest.
- **Playing is doing.** Work in the game must not be only holding or mashing a button: the movement of the hand should matter.
- **Looks:** stay close to Minecraft, with better boxes and crisp pixels, no smooth or glossy shapes. At most two rounds of improvement, then show it and ask. This limit is only for looks.
- **Visible bugs are fixed**, never listed as known limits.
- **Shaders:** everything we draw ourselves must look right without a pack and with Complementary Unbound.
- **No wiki needed:** a player finds things out by trying and from the thoughts of the character; see `docs/NO_WIKI.md`. Every item has at least two real uses.
- Commit on your own branch. Merge or push only after an OK.

## Tests

- While working, run only the unit tests, game tests and picture scenes that touch the change. Run the full build (`sh ./gradlew build`) once, at the end.
- One Gradle job at a time on one computer, and only with at least 7 GB of memory available. Never `gradlew --stop`: it stops the jobs of others.
- Check positions, clipping and slopes by calculation in tests. Take 10 to 15 pictures for a job, not hundreds.
- Take several groups of pictures in one start of the game. Switch the shader pack on and off in the running game. Keep a world with far land and open a copy of it; never build the same land again for every version.
- Look at one overview of reduced pictures first, and at full size only where something looks wrong.
- Test clients make no sound.
- Compare frame times only on the same computer.
- Keep pictures, copies and logs on disk, in `build/` or `~/.cache/from-ashes/`, not in `/tmp`: that is memory on some systems. Delete your own old files when the job is done.

## Reports

Short and plain: what works, how to try it in a few steps, what was checked and with what result, what was not checked. Questions about looks and about rules of the game go in separate lists.
