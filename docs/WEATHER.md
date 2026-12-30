# Weather that belongs to a place

Vanilla has one switch for the whole world: it rains everywhere or nowhere. Here the weather lives on the land. A shower is over in minutes and dry land is a few hundred blocks away, a front is a grey, wet day, and both can be seen coming.

## 1. What others do

Looked at in December 2026. No code or data was taken from any of them.

| Who | Idea | What we learn |
|---|---|---|
| [LocalizedWeather](https://modrinth.com/mod/localizedweather) (MIT) | Zones of 256 blocks with their own weather, blended at the borders; storm cells with a wall of rain | The rain level of the camera drives everything vanilla draws. Zones that throw dice need saving, sending and catching up, and squares show through |
| [Simple Clouds](https://modrinth.com/mod/simple-clouds) (PolyForm Perimeter, not open) | Clouds as volumes made on the graphics card, storms with their own shape | The sky itself can tell what comes. Heavy, and hard to combine with shaders |
| [OS Weather](https://www.curseforge.com/minecraft/mc-mods/os-weather) (all rights reserved) and [Stormcell](https://www.curseforge.com/minecraft/mc-mods/stormcell) | Moving cells that the server steers | Moving cells feel right. Steering them costs messages, and what happened while nobody was there is unknown |
| [Distant Horizons](https://modrinth.com/mod/distanthorizons) | Draws its own clouds far away since 3.1 | Its clouds know nothing of our rain |
| Meteorology | [Sizes of weather](https://en.wikipedia.org/wiki/Mesoscale_meteorology): fronts are a hundred times as large as showers and live longer. Rain on the windward side of mountains and a dry side behind. Showers by the heat of the afternoon. Mist in valleys after a clear, still night | These few rules are enough to make weather a player can learn to read |

## 2. The choice

The weather is a **calculation**, not a simulation: `sky = f(seed, place, time)`.

- The world is cut into squares and the time into spans. Each pair brings forth at most one front, one shower and one thunderstorm, with a random place, birth, life, size and speed. The wind of that region carries it along.
- Every system has a rank. The climate, the season, the hour and the mountains **at the place that is asked** say how high the rank may be. So a front crossing a desert dries up over it, softly, and comes back to life behind it.
- Edges are bent by noise and fade over 50 to 250 blocks. There are no zones, so there is nothing square to see.

What this gives for free: server and players work out the same sky, nothing has to be saved, any thread can ask, and yesterday can be asked today. A hide left in the open knows how long it rained while its owner was away.

What it costs: weather cannot react to what players do, and systems do not merge or split.

| Kind | Size | Lasts at one place | When |
|---|---|---|---|
| Front | 5 to 9 km long, rain 0.5 to 3 km deep, bent like a bow | up to 40 minutes | Green and cold land, most in autumn |
| Shower | 250 to 700 blocks | 1 to 4 minutes | Afternoon, warm half of the year |
| Thunderstorm | 600 to 1,300 blocks | 2 to 6 minutes | Hot afternoons, jungle |
| Mist | valleys and shores | end of the night until the sun is up | Damp, clear, still nights |

A share of the year with rain at one place, over 40 places and four seasons: desert 0.1%, savanna 1.3%, green land 8%, forest 15%, jungle 9% (one short shower a day), cold land 7%. Vanilla rains 13% of the time, everywhere.

## 3. How it is built

| Part | What it does |
|---|---|
| `WeatherPattern` | The calculation. Pure, no Minecraft world needed |
| `RainLand` | What the weather knows about the land: height and dampness for each 256 blocks, smoothed. The server reads it from the rules of the world, so also where nobody has been, and sends players about 800 bytes for each 4,096 × 4,096 blocks |
| `WeatherClock` | The only thing that is saved: the time of the weather. It follows the sun, so a slept night moves the clouds too |
| `HeldWeather` | What `/weather` ordered. It lies over the whole world and fades like vanilla's |
| `LocalWeather` | Where everybody asks |

**For other modules.** `level.isRainingAt(pos)` and `level.precipitationAt(pos)` are right for their place, as always. `level.isRaining()` has no place: it says whether it rains on any player. For a place without looking at the roof there is `LocalWeather.isRaining(level, pos)`; for wind, clouds and mist `LocalWeather.sky(level, x, z)`; for the past `LocalWeather.rainedShare(level, pos, ticks)`; for heavy rain that the wind brings `LocalWeather.isDarkening(level, pos)`. `Drying.since` already uses the past. Whether snow falls is asked with `SnowAndIce.isSnowing`.

**Commands.** `/weather clear`, `rain` and `thunder` work as in vanilla, everywhere and for their time. After that the natural weather returns; `/weather natural` calls it back at once. `gamerule advance_weather false` stops the sky as it is. A world where it was off from the start has a clear sky.

**Config.** With `localWeather: false` everything is vanilla again. Players use the config of the server they join (`ServerSettings`), so all see the sky that the server works with.

**Speed.** A look at the sky takes about 0.6 µs, and rules reuse one for a chunk for a second. A new part of the land takes some milliseconds for each 4,096 blocks and is worked out beside the game.

Measured in December 2026, one player, only 5 chunks to see, before the clouds got their eight layers, compared with the vanilla sky (the game drawing as fast as it can):

| | Front in the sky | Thunderstorm overhead |
|---|---|---|
| Extra time for a picture | 0.23 ms (1,835 instead of 3,190 pictures a second) | 0.36 ms (1,236 instead of 2,206) |
| The same with Distant Horizons, Sodium and Iris | 0.19 ms (740 instead of 865) | 0.63 ms (489 instead of 706) |

The time of a server tick changes less than it does from one run to the next. The rules for 22 players at different places take 0.01 ms a tick, once the land around them is known.

## 4. The sky a player sees

There is no text and no sign on the screen. Looking is enough.

| What | How |
|---|---|
| `FarSky`, `SkyMap` | A map of the sky, 3,200 blocks to each side, worked out once a second on a thread of its own. Every tick a mix of the last two maps is drawn, so nothing jumps |
| `CloudCells` | Vanilla's clouds, but only where the map has clouds. Their number tells what kind of day it is. Towards rain they close up, grow, darken (five tones, three storeys) and melt into the sheet |
| `WeatherSheets` | The grey sheet over rain, the curtain that hangs from it, mist in valleys, far lightning. Soft sheets around the camera, drawn from far to near |
| `FarThunder` | Flashes in storms too far away for real bolts. They follow from the time, so all players see the same ones. The sound comes later, 17 blocks for each tick, softer with the distance and from the side of the storm. The thunder of real bolts goes the same way |
| `Wind` | The sound of wind, and leaves torn off. Falling rain leans with it |

**Other mods.** Distant Horizons draws its own clouds and takes away the fog of the game. So its clouds are switched off while ours are there, and mist is made of walls. It also turns the clouds of the game off; ours are drawn all the same, unless the player turned off its clouds too. Its land hides sheets and clouds point by point, by its own depth picture (`FarLand`, `FarClouds`). With a shader pack there are no sheets, mist walls or far flashes, because it draws them as solid pale walls; the pack makes its own rain sky from the rain at the camera. Sodium builds clouds its own way, so we only change the picture both read the clouds from.

**Checking it.** `ASHES_SCREENSHOTS=WeatherScreenshots` with `gradlew runClientGameTest` takes the pictures. `ASHES_SCENES` picks some of them, `ASHES_TIMING=3` measures, and `-PwithMods=a.jar;b.jar` adds other mods.

## 5. Known limits

- Only the overworld has weather of its own.
- Rivers and lakes do not count as damp by themselves, only by the biome.
- Sleeping through a storm no longer ends it. The hours of the night do.
- Tried with one shader pack, Complementary Unbound r5.10.1. It draws its own clouds, so rain far away cannot be seen coming.
- The speed has to be measured again with 12 chunks.
- The picture "overcast" can show a nearly clear sky though the weather at the player says closed clouds. Not understood yet.
- `aStormOverheadIsDarkEnoughToSleep` failed once in two runs: "the wanted sky never comes".
