
Installation information
=======
![Capture d’écran 2025-01-09 211418](https://github.com/user-attachments/assets/91050914-68c2-4e60-ab92-cf8e1d267846)
![Capture d’écran 2025-01-09 211442](https://github.com/user-attachments/assets/42bcd543-c2bf-466f-adff-f5ae4f68f698)
Spawns exclusively in the Deep Dark 
============
![Capture d’écran 2025-01-09 212442](https://github.com/user-attachments/assets/02b3ed61-281a-4cf6-90b9-19689c72b4e2)
Hammer mine 3x3
============
![Capture d’écran 2025-01-10 211300](https://github.com/user-attachments/assets/c5997b02-d858-41f8-87a4-da4fa34facbf)
Echo Finder
============
Right-click with the Echo Finder to send an echo. Every Malekium ore within 40 blocks shows up as a dot on its dial for 10 seconds.

- The top of the dial is the direction you are looking at, and the dots turn as you turn.
- White dot: about your height. Yellow: above you. Orange: below you. The dot in the middle is you.
- Dots on the rim are ores you have walked out of range of since the echo.
- If nothing is in range, only the echo and the middle dot show, and they fade after 3 seconds.
- The detected blocks are listed in the block tag `jolojo500echofinders:echo_finder_targets`
  (`data/jolojo500echofinders/tags/block/echo_finder_targets.json`), so more blocks can be added without touching the code.

Minecraft versions
============
Each Minecraft version has its own branch, because the game's code changes too much between them to share one:

- `main`: Minecraft 1.21.1 (NeoForge 21.1). The Echo Finder is drawn with a `BlockEntityWithoutLevelRenderer`.
- `port/26.3`: Minecraft 26.3 (NeoForge 26.3). The Echo Finder is drawn with a `SpecialModelRenderer`.

The classes in the `radar` and `component` packages are the same on both branches. Only the registration code and the renderer differ.

Mapping Names:
============
By default, the MDK is configured to use the official mapping names from Mojang for methods and fields 
in the Minecraft codebase. These names are covered by a specific license. All modders should be aware of this
license. For the latest license text, refer to the mapping file itself, or the reference copy here:
https://github.com/NeoForged/NeoForm/blob/main/Mojang.md

Additional Resources: 
==========
Community Documentation: https://docs.neoforged.net/  
NeoForged Discord: https://discord.neoforged.net/
