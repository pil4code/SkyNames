# SkyNames

A client-side Fabric mod for changing how SkyBlock names and levels look to you in chat, the Tab list and nametags. Open it with `/skynames`.

Download it from [Modrinth](https://modrinth.com/mod/skynames).

## Building

You need JDK 25. In `mc26.2` or `mc26.1.2`, run `gradlew.bat build` on Windows or `./gradlew build` elsewhere. The jar ends up in `build/libs`.

- `common` holds the mod, its resources and its checks. Keep it next to the version folders, because both build from it.
- `mc*/src/compat` holds the few files that differ between Minecraft versions.

SkyNames is licensed under MIT. The bundled fonts have their own licenses, listed in `common/src/main/resources/assets/skynames/font/licenses.txt`.
