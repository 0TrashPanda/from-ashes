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
| `CloudHeight` | How high the clouds are and how thick, for every place and time |
| `LocalWeather` | Where everybody asks |

**The height of the clouds.** Like the weather it is calculated, so server and players always agree. Clouds are low by the sea and in damp or cold land and higher over dry land, low in the morning and highest on a warm afternoon. High land lifts them, but less than it rises itself, so high mountains stand out above them. A rain cloud lies as high as the white ones beside it, flat below with rags hanging out of it. It is up to 130 blocks thick, a thunderstorm 250: thickest in the heart (`Sky.grown`), low and torn at the edge. Rain and snow fall in full below the underside, fade out inside the cloud and are gone above it. What asks for rain at a position gets the answer for its height: getting wet, fires, snow that builds up, drying. A mountain top above the cloud is dry and in the sun while it pours in the valley.

**For other modules.** `level.isRainingAt(pos)` and `level.precipitationAt(pos)` are right for their place, as always. `level.isRaining()` has no place: it says whether it rains on any player. For a place without looking at the roof there is `LocalWeather.isRaining(level, pos)`; for wind, clouds and mist `LocalWeather.sky(level, x, z)`; for the past `LocalWeather.rainedShare(level, pos, ticks)`; for heavy rain that the wind brings `LocalWeather.isDarkening(level, pos)`. `Drying.since` already uses the past. Whether snow falls is asked with `SnowAndIce.isSnowing`.

**Commands.** `/weather clear`, `rain` and `thunder` work as in vanilla, everywhere and for their time. After that the natural weather returns; `/weather natural` calls it back at once. `gamerule advance_weather false` stops the sky as it is. A world where it was off from the start has a clear sky.

**Config.** With `localWeather: false` everything is vanilla again. Players use the config of the server they join (`ServerSettings`), so all see the sky that the server works with.

**Speed.** A look at the sky takes about 0.6 µs, and rules reuse one for a chunk for a second. A new part of the land takes some milliseconds for each 4,096 blocks and is worked out beside the game.

Measured on 31 December 2026: milliseconds for a picture at 1280 × 720 with 12 chunks to see, vsync off, a Radeon 7900 XTX, `/weather` over the whole sky, no other game running. In brackets the version before land that has faded, far mountains, mist and lightning came out right with a shader pack. Two runs of the same version differ by up to 0.1:

| | Clear | Rain | Thunder |
|---|---|---|---|
| Without other mods | 0.45 (0.42) | 0.54 (0.49) | 0.58 (0.59) |
| Complementary Unbound | 2.64 (2.56) | 2.84 (2.86) | 2.85 (2.78) |
| Distant Horizons | 1.48 (1.48) | 1.56 (1.56) | 1.67 (1.60) |
| Both | 4.31 (4.40) | 4.54 (4.55) | 4.70 (4.58) |

A pack takes long for each curtain of rain that covers the picture, so with one there are fewer of them (`CURTAINS_FOR_PACK`).

The time of a server tick changes less than it does from one run to the next. The rules for 22 players at different places take 0.01 ms a tick, once the land around them is known.

## 4. The sky a player sees

There is no text and no sign on the screen. Looking is enough.

| What | How |
|---|---|
| `FarSky`, `SkyMap` | A map of the sky, 3,200 blocks to each side, worked out once a second on a thread of its own. Every tick a mix of the last two maps is drawn, so nothing jumps |
| `CloudBody` | All clouds as boxes, in four grids that get coarser with the distance. White clouds are flat and heaped in the middle, rain clouds are closed, have heaps that are highest in the heart, and a flat underside with rags. Their edge is bent aside by noise that the map is too coarse for, and their dark parts by much longer bends, so that light and dark flow into each other over many boxes. A low sun turns the sides that look towards it and the undersides warm, and the backs cold. Built once a second on the thread of the map |
| `CloudDrawing` | Brings the boxes to the graphics card, one grid each frame, and draws them in two steps: first how deep they are, then their colour. So they are crisp and need no sorting |
| `LandDepth` | What hides clouds and far rain, in a depth picture of its own. The land fades into the sky before it ends, and the game knows only one bright colour for that. So here land that has faded hides nothing: the dark cloud and the far rain behind the last trees shine through them as far as they have faded, to every side with the right colour |
| `WeatherSheets` | The curtain of rain below a cloud, mist in valleys, far lightning, and the grey around a player inside of a cloud. Soft sheets around the camera, drawn from far to near |
| `FarThunder` | Flashes in storms too far away for real bolts. They follow from the time, so all players see the same ones. The sound comes later, 17 blocks for each tick, softer with the distance and from the side of the storm. The thunder of real bolts goes the same way |
| `Wind` | The sound of wind, and leaves torn off. Falling rain leans with it |

**Distant Horizons** draws its own clouds and takes away the fog of the game. So its clouds are switched off while ours are there, and mist is made of walls. It also turns the clouds of the game off; ours are drawn all the same, unless the player turned off its clouds too. Its land hides sheets and clouds point by point, by its own depth picture (`FarLand`). At the end of the world pass it fades everything farther than the chunks into its land, clouds too. That is one more reason why ours and the falling rain are drawn after all land (`LevelRendererMixin`).

**Shader packs** (Iris). There is one sky, with one shape and one height, and two ways to draw it. Iris lets a mod say which program of the pack draws its things. The clouds go through the program for plain coloured things: it lights them with the sun, the moon and the sky, and has no haze that would hide what is beyond the chunks. It knows only corners, colours and one direction, so `CloudBody` makes other corners for a pack: turned by side, with the tones worked out beforehand and the light of the sky but of no torch. Far rain, mist and the grey inside of a cloud go the same way. The pack gives each face one colour, so the curtains of rain are cut into pieces and each is turned a bit against the next, and mist has more and thinner layers. A pack does not ask the game for its fog, so mist is made of walls here too. Lightning is drawn the way vanilla draws its own, so it goes through the program of the pack for lightning: its light is added to what is behind, several times for the core, with a glow under the cloud.

With the programs of a pack nothing can be drawn half over faded land, so `LandDepth` lets it go point by point, others in every picture, by the formula of Complementary (Unbound and Reimagined share it); its smoothing over time makes an even fade of that. A pack that fades the land in another way, or does not smooth, may show fine grains there. The land of Distant Horizons is hidden from the depth of the game when a pack draws it. Iris keeps it in a picture of its own (`ShaderPacks.farLandDepth`), drawn with a projection of its own and not that of Distant Horizons (`PackDepth`), and `LandDepth` puts both together, only for our clouds, rain and mist. Afterwards the depth of the clouds, and of nothing else, goes back to the game, so the haze and water of the pack come out as before. That picture is not a part of what Iris promises to other mods; if it is gone one day, clouds cover far mountains again and nothing else happens.

The clouds of the pack itself are told to be far below the world (`IrisWorldUniformsMixin`), so nobody has to change a setting. Nothing of any pack is copied or changed. Should a later Iris not allow this, the clouds of the pack come back; then *Shader Options > Atmosphere > Cloud Settings > Cloud Style: OFF* takes them away. Tried with Complementary Unbound r5.10.1, Iris 1.12.5 and Sodium 0.9.4.

**Checking it.** `ASHES_SCREENSHOTS=CloudScreenshots` (or `WeatherScreenshots`) with `gradlew runClientGameTest` takes the pictures. `ASHES_SCENES` picks some of them, `ASHES_TIMING=3` measures, and `-PwithMods=a.jar;b.jar` adds other mods. `FarCloudScreenshots` shows clouds before and behind far mountains, from a copy of a world that has its far land already (`ASHES_WORLD`), with the shader pack and without; `ASHES_SWITCH=10` then switches the pack off and on ten times in clear weather, rain and thunder.

## 5. Known limits

- Only the overworld has weather of its own.
- Rivers and lakes do not count as damp by themselves, only by the biome.
- Sleeping through a storm no longer ends it. The hours of the night do.
- With a shader pack the sun still shines on the land below closed clouds that bring no rain, because clouds throw no shadow in it.
