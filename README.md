# Lay

A small Fabric mod for Minecraft 1.21.11. It is built from
[Sit Button](https://github.com/Gaia35/sit-button) v1.1.5.

Press one key to lie down on the ground. Press it again to stand up. The body
lies horizontal, like a player sleeping in a bed. Laying works anywhere: on
grass, on a slab, in open air. No bed is needed. There are no sleep or dream
features.

## The key

- Default key: **L** (Sit Button uses V)
- Category in the Controls menu: **Lay** (its own category)

Change the key in the Controls menu (Options -> Controls -> Key Binds -> Lay ->
**Lay / Stand**), or open the Lay settings screen in either way:

- Run `/lay config` in chat (client-side command; works on any server).
- Click **Lay...** at the top right of the Key Binds screen.

The screen shows the current key. Click the key button, then press a new key or
mouse button. Escape cancels. **Reset to L** sets the key back to L. **Done**
closes the screen.

The key is saved in `config/lay.json`, for example:

```json
{
  "key": "key.keyboard.l"
}
```

## What it does

Everything that works in Sit Button v1.1.5 works the same way, with the lying
pose in place of the sitting pose:

- Press the key to lie down where you stand. Press it again to stand up.
  Sneak or press jump (space) to stand up too.
- While lying you can move slowly with W, A, S, D. The seat moves every tick on
  the client, so the motion is smooth on every frame. Walls block you.
- Jump or sprint jump, then press the key in the air: you keep your speed and
  land lying down. Press the key again in the air to stand up and fall.
- Falling while lying keeps your fall, and normal fall damage applies. The
  client runs the fall every tick, so it stays smooth.
- Valkyrien Skies 2 ships (with or without Eureka Armada): the seat follows
  the ship and the lying player stays on the deck. Smooth ship camera works the
  same as Sit Button. Turning the camera turns the lying body smoothly to any
  angle, also on a ship whose yaw is not zero (the same third-person rotation
  fix as Sit Button v1.1.5). VS2 is optional.
- Standing up on logout, relogin, death, and when the mod is removed works the
  same as Sit Button.
- Needs the mod on the server too, along with Fabric API.

## How it works

The server side is the Sit Button v1.1.4 code: the server spawns an invisible
seat entity at your feet and makes your player ride it. The seat picks up your
speed on a jump, falls like a player, passes fall distance to the player, and
VS2 carries it with a ship. The seat entity is `lay:seat` and keeps the VS2
data file and pairing that stop VS2 from treating it as a shipyard entity.

The lying pose is a client-only change (one mixin in
`LayPlayerRendererMixin`). The player's render state is changed while the
player rides the seat:

- `pose` is set to `SLEEPING`, so the vanilla renderer turns the body to the
  bed sleeping pose, horizontal.
- `sleepingDirection` is set to `null`, so the sleeping pose uses the player's
  body yaw instead of one of the four fixed bed directions. The head follows
  the body.
- `hasVehicle` is set to `false`, so the sitting leg pose is not added.
- `positionOffset` lifts the body to the top of the block under the seat and
  centers it on the spot where the player stood. A ridden player is drawn 0.6
  blocks below the seat; the sleeping pose is drawn for a bed.

### Third-person rotation fix on VS2 ships

The same fix as Sit Button v1.1.5 is in Lay. VS2 turns the camera by the
ship's render rotation on top of the player's yaw, and it keeps the player's
yaw in ship space while mounted. The player model is still drawn in world
space, so on a ship whose yaw is not zero the body was at a fixed angle from
the camera. Now the client seat records the ship's render yaw every frame
(`SeatEntity.clientShipRenderYaw`, set in `VS2Compat.shipMountedToData`), and
`LayPlayerRendererMixin` adds that yaw to the lying body yaw. On land the
stored yaw is 0, so nothing changes there.

The player entity itself, its eye height, movement, camera, seat and all
server data are unchanged from Sit Button, so sitting, ship carry, jumps,
falls and relogin behave the same way.

**Note:** the in-game look of the rotation fix was not tested. The build and
the server smoke test pass, but the client rendering of the ship rotation was
not viewed in game. Please test it in game and report what you see.

## Requirements

- Minecraft 1.21.11
- Fabric Loader 0.17.3 or newer
- Fabric API 0.141.3+1.21.11 or newer
- Java 21
- Optional: Valkyrien Skies 2 (2.4.205 on 1.21.11)

## Download and install

Get the files from the [v1.0.1 release](../../releases/tag/v1.0.1):

- `lay-1.0.1.jar` - put this in your `mods` folder.
- `lay-1.0.1.jar.txt` - the exact same file named `.txt`. **Rename it back to
  `lay-1.0.1.jar` before you put it in your `mods` folder.**

Put `fabric-api-0.141.3+1.21.11.jar` in your `mods` folder too. Install Fabric
Loader for Minecraft 1.21.11 and start the Fabric profile. On a server, put
both jars in the server `mods` folder.

Sit Button stays sit only. Do not install both mods and expect one key to do
both: Lay is its own mod with its own key and config.

## If the game crashes

Send the newest file in your Minecraft `crash-reports` folder. If there is no
crash report, send `logs/latest.log`.

## Build

Needs JDK 21 and Gradle 8.14.3:

```
gradle build
```

The jar is written to `build/libs/lay-1.0.1.jar`. GitHub Actions also builds
the jar on every push to `main`.

## License

CC0-1.0. Public domain.
