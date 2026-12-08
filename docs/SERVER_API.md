# Puberty server API

Servers can share players' looks between clients that have the Puberty mod, and decide who may change what.
This works on any server that supports plugin messages (Spigot, Paper, Purpur, Folia, …) and behind proxies
that forward them (Velocity, BungeeCord). No mod is needed on the server.

The reference plugin, [PubertyCore](https://www.curseforge.com/minecraft/bukkit-plugins/puberty-core-female-gender-gender-for-players), implements everything below. **Other plugins should
not send these messages themselves**: use the reference plugin's [Java API](#api-for-other-plugins), which checks
everything before it reaches a client.

Clients: every build of the mod (Minecraft 1.21.1–26.3, Fabric, NeoForge and Forge). Older releases (1.4 and
earlier) use the older packets described at the end of this page, which the reference plugin also handles.

## Channels

| Channel | Direction | Purpose |
| --- | --- | --- |
| `swakozas_puberty_mod:hello` | client → server | "I speak server API version N". Sent once per connection (again when the player turns server sync back on). |
| `swakozas_puberty_mod:policy` | server → client | What this player may edit. |
| `swakozas_puberty_mod:appearance` | both | One player's look. Server → client may lock it. |

The client sends `hello` only when the server has registered the `hello` channel (`minecraft:register`). A server
plugin registers it by listening on the channel. Without a plugin, the mod behaves exactly as before.

The client uploads its look as `appearance` only after the server has answered with `policy`; until then (and on
servers without a plugin) it uses the older packets below. A plugin should therefore accept both.

**Forge clients** only use a channel group when the server has registered every channel in it, in both directions.
Register (listen on) all of these, even the ones the server only sends on:

| Forge channel | Channels the server must register |
| --- | --- |
| `swakozas_puberty_mod:main` | `main`, `send_gender_info`, `send_extra_info`, `request_player_data`, `sync`, `sync_extra` |
| `swakozas_puberty_mod:api` | `api`, `hello`, `policy`, `appearance` |

Fabric and NeoForge clients check each channel on its own.

## Data types

Minecraft's network types, big-endian: **VarInt** (1–5 bytes), **UUID** (two longs, 16 bytes), **float**
(IEEE 754, 4 bytes), **byte**, **String** (VarInt byte length + UTF-8, at most 64 characters).

## Messages

**hello** (client → server)

| Field | Type |
| --- | --- |
| protocol version | VarInt (currently `2`) |

A newer client may send more fields; read the version and ignore the rest.

**policy** (server → client)

| Field | Type |
| --- | --- |
| protocol version | VarInt: the lower of the client's and the server's version |
| flags | byte: bit 0 = may edit own look, bit 1 = may edit other players |
| *version 2 and later:* allowed genders | VarInt: bit 0 female, bit 1 male, bit 2 other (0 is read as all) |
| *version 2 and later:* count | VarInt, 0–256 (the mod uses at most 32) |
| *count times:* key, min, max | String (max 64) + float + float: the range of one number setting |

A server must not send more than the client's version: a version 1 client fails on the extra fields. The limits
apply to every look the server shares; the mod keeps the player's own look and its sliders within them, so the
player sees themself as everybody else does. A gender that is not allowed becomes the first allowed one.

"Edit other players" means changing how they look on this player's own screen (a local override). Without that
flag the client ignores its local files for other players and shows what the server sends. Without "edit own
look" the editor is disabled for the player; the server should then keep the look it has and ignore uploads.

**appearance** (both directions)

| Field | Type |
| --- | --- |
| player | UUID |
| flags | byte: bit 0 = locked |
| count | VarInt, 0–64 |
| count × entry | String key + float value |

Client → server: "this is how I look" (the client only ever sends its own UUID; the lock flag is ignored).

Server → client: "this is how player X looks".
* **locked = 1**: the look is forced, on every client and for the player themself. Editing it is disabled.
  The client keeps it in memory only and never writes it to the player's files.
* **locked = 0** for another player: shown unless the viewer has a local override for them (and may have one).
* **locked = 0** for the player themself: ends a lock. The client goes back to its own look and uploads it again.

Only the keys you want to change need to be sent; the others keep their values.

## Keys

The same names as the mod's config files. Values outside the range are clamped; NaN and infinity are ignored.

| Key | Range | Default | Meaning |
| --- | --- | --- | --- |
| `gender` | 0, 1, 2 | 0 | female, male, other |
| `bust_size` | 0 – 2 | 0.6 | breast size |
| `breasts_xOffset` | -2 – 2 | 0 | separation |
| `breasts_yOffset` | -2 – 2 | 0 | height |
| `breasts_zOffset` | -2 – 1 | 0 | depth |
| `breasts_cleavage` | 0 – 0.3 | 0 | rotation |
| `breasts_uniboob` | 0 / 1 | 1 | 0 = both sides move separately |
| `breast_physics` | 0 / 1 | 1 | physics on |
| `show_in_armor` | 0 / 1 | 1 | breasts shown in chest armor |
| `bounce_multiplier` | 0 – 1 | 0.34 | bounce |
| `floppy_multiplier` | 0.1 – 1.2 | 0.75 | softness |
| `hurt_sounds` | 0 / 1 | 1 | female hurt sounds |
| `physics_damping` | 0.05 – 1 | 0.22 | how fast the motion settles |
| `physics_walk` | 0 – 2 | 1 | footstep bounce |
| `physics_vertical` | 0 – 2 | 1 | up/down response |
| `physics_horizontal` | 0 – 2 | 1 | left/right response |
| `physics_depth` | 0 – 2 | 1 | forward/backward response |
| `physics_twist` | 0 – 2 | 1 | response to turning |
| `physics_sag` | 0 – 2 | 1 | gravity at rest |
| `physics_limit` | 0.25 – 2 | 1 | maximum travel |
| `body_waist` | 0 – 1.5 | 0 | waist narrowing (any gender) |
| `body_hips` | 0 – 1 | 0 | hip widening (any gender) |
| `body_waist_height` | 5.5 – 9 | 7.5 | where the waist is narrowest |

## Security

What the client accepts from a server is limited by design:
* At most 64 entries of at most 64 characters each, and at most 1024 players a server can introduce.
* Every value is checked against the table above. Unknown keys are ignored.
* Nothing from the network is written to disk, run, or shown as text. A malformed message disconnects the client
  cleanly, as any malformed packet does.
* A look the server forces is kept in memory only; the player's own files are never changed, and everything the
  server set is forgotten when the player leaves.
* Every editor screen checks the server's rules, so a client cannot be talked into editing a locked look.

So even a broken or hostile plugin can at worst show wrong (but valid) looks or disconnect the player; it cannot
crash the client, use unbounded memory, or touch the player's files.

What a server plugin must do with what clients send (the reference plugin does all of it):
* Accept `appearance` only with the sender's own UUID.
* Drop messages over a few kilobytes before parsing; reject counts over 64, long strings, trailing bytes.
* Check every value against the table above before storing it or sending it on.
* Limit how many messages a player may send (the reference plugin: 40 at once, 20 per second; the mod sends at
  most 8 per second).

Servers running the mod itself (Fabric, NeoForge, Forge) do the same for the older packets: only the sender's own
UUID, values checked against the table, and at most 40 uploads at once, then 20 per second, per player.

## Older clients (Puberty 1.4 and earlier)

They do not send `hello` and use the original channels: `send_gender_info` and `send_extra_info` (client →
server), `sync` and `sync_extra` (server → client), `request_player_data` (client → server). The reference plugin
speaks both, so old and new clients see each other. Old clients show locks for other players but cannot be
forced for their own view, and they have no editing rules.

## Reference plugin

One jar for every server core and version (Java 21 or newer). Checked on 2026-12-07 by starting each server with
the plugin and locking, reading, rejecting an invalid value, unlocking and saving a look:

| Core | Versions |
| --- | --- |
| Paper | 1.21.1, 1.21.3, 1.21.4, 1.21.5, 1.21.6, 1.21.7, 1.21.8, 1.21.9, 1.21.10, 1.21.11, 26.1.1, 26.1.2, 26.2, 26.3 |
| Purpur | 1.21.1, 1.21.3, 1.21.4, 1.21.5, 1.21.6, 1.21.7, 1.21.8, 1.21.9, 1.21.10, 1.21.11, 26.1.2, 26.2, 26.3 |
| Folia | 1.21.4, 1.21.5, 1.21.6, 1.21.8, 1.21.11, 26.1.2, 26.2, 26.3 |
| Spigot | 1.21.1, 1.21.11, 26.3 |

With players: Fabric, NeoForge and Forge clients on every version from 1.21.1 to 26.3 joined and drew the other players' looks,
including trimmed chest armor;
on 1.21.1, 1.21.4, 1.21.6, 1.21.10, 1.21.11, 26.1.2, 26.2 and 26.3 they also were
locked and unlocked, and survived hostile messages (out-of-range values, junk keys, thousands of fake players,
broken packets). Behind a Velocity 4.3 proxy the same checks pass; the proxy needs no plugin. Some proxies do not pass
the client's channel registration on to the server a player is moved to, and Bukkit then drops every message to that
player without a word; the plugin registers its channels itself for a client that says hello, and logs when it had to.

Download `PubertyCore-<version>.jar` from [CurseForge](https://www.curseforge.com/minecraft/bukkit-plugins/puberty-core-female-gender-gender-for-players) and put it into `plugins/` (one jar for Spigot,
Paper, Purpur and Folia; nothing goes on the proxy).

| Permission | Default | Effect |
| --- | --- | --- |
| `puberty.edit.self` | everyone | change your own look |
| `puberty.edit.others` | everyone | change other players on your own screen |
| `puberty.admin` | operators | `/puberty` |

Permission changes (LuckPerms or any other permission plugin) reach the player within a second, without a relog
(`permission-check-seconds` in `config.yml`). A player who gets `puberty.edit.self` is shown to everyone with the look
they have at that moment. A player who loses `puberty.edit.others` gets everyone's shared look again at once, in place of
the versions they had set on their own screen.

| Command | Effect |
| --- | --- |
| `/puberty gender <player> <female\|male\|other>` | lock the player's gender |
| `/puberty set <player> <key> <value>` | lock one value (keys above) |
| `/puberty lock <player>` | lock the current look |
| `/puberty unlock <player>` | give the look back to the player |
| `/puberty info <player>` | show the look as everybody sees it (within the limits) |
| `/puberty refresh` | read `config.yml` again and re-send permissions, limits and looks (no restart needed) |

Looks and locks are stored in `plugins/PubertyCore/players.yml` (written in the background, at most every two
seconds). Looks of players not seen for `forget-after-days` (180) are forgotten; locked players are kept. Rate
limit and logging are in `config.yml`.

**Limits.** `limits` in `config.yml` sets which genders may be chosen and a range for any number setting, for
everybody, e.g. `bust_size: {max: 1.0}` for at most 100%. The plugin keeps what each player chose and shares it within
the limits, so relaxing a limit gives players their own look back. Looks locked with `/puberty` are not limited.

**Spam.** Each player gets at most `rate-limit.burst` messages at once, refilled at `per-second`; messages over 4 KB
are dropped. Answers that go to many players are merged: a player's look reaches the others at most 4 times a second,
and everyone's look is sent to one player at most once a second, however many messages arrive meanwhile.

**Players' choice.** In the mod's player list each player can switch between the server's looks ("Server") and their
own ("Local"): locally they see everyone as set on their own computer, the server's limits and locks don't apply on
their screen, and their own look is still shared.

## API for other plugins

Other plugins control looks through PubertyCore instead of sending messages themselves. Add
`depend: [PubertyCore]` to your `plugin.yml` and compile against the PubertyCore jar (`compileOnly`).

```java
PubertyApi puberty = PubertyApi.get();
puberty.lock(player.getUniqueId(), Map.of("gender", 1F, "body_waist", 0.8F)); // everyone sees it, editing is off
puberty.unlock(player.getUniqueId());                                         // the player's own look again
Map<String, Float> look = puberty.look(player.getUniqueId());                 // what the server has
```

| Method | Effect |
| --- | --- |
| `keys()`, `range(key)` | the keys of the table above, with their range and default |
| `look(uuid)` | the stored look (unmodifiable, only known keys) |
| `isLocked(uuid)` | whether the server forces the look |
| `hasServerApiClient(player)` | whether the player's mod follows locks and rules (Puberty 1.5+) |
| `lock(uuid, changes)` | force a look; `changes` go on top of the current look |
| `unlock(uuid)` | give the look back |
| `refreshPolicy(player)` | re-send the rules now (the plugin also notices `puberty.edit.*` changes within a second) |

* An unknown key, NaN or infinity, an invalid gender, or more than 64 values throw `IllegalArgumentException`;
  numbers are clamped to their range.
* Methods that change something must run on the server thread (on Folia: a region thread); they throw
  `IllegalStateException` from other threads.
* `PubertyLookChangeEvent` (cancellable) fires when a player changes their own look, before others see it. Both
  maps are checked and read-only. Cancel it to keep the old look for everyone else; use `lock` to force one.
