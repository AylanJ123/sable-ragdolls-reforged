# Sable Ragdolls Reforged

An independent fork of [Sable: Ragdolls 0.8.1](https://modrinth.com/mod/sable-ragdolls/version/7VQ9pGev) by Leonardoinc22 and contributors. This version keeps custom player appearances when possible, limits mob physics in crowded areas and helps stuck mobs get back up.

For Minecraft 1.21.1, NeoForge 21.1.268+ and Sable 2.0.6+. Install on both sides in place of the original mod. [Ragdoll Reactions Reforged](https://github.com/AylanJ123/ragdoll-reactions-reforged) adds automatic reactions to impacts.

## Build

Install Git and JDK 21, then run these commands in a terminal.

```sh
git clone https://github.com/AylanJ123/sable-ragdolls-reforged.git
cd sable-ragdolls-reforged
./gradlew jar
```

On Windows, use `.\gradlew.bat jar` for the last step. The mod is written to `build/libs/`.

The first build needs internet access. Gradle downloads Sable and the original ragdoll release from Modrinth and checks their SHA-256 hashes. The build packages the original release with the changes in [src/main](src/main). Sable stays a separate dependency.

If you already have those exact files, you can pass `-PupstreamDir=...` for the folder containing the original ragdoll JAR and `-PmodsDir=...` for the folder containing Sable.

## Credits

Original mod by [Leonardoinc22 and contributors](https://github.com/Leo-T22/sable-player-ragdoll). Fork maintained by AylanJ123 under the [Apache License 2.0](src/main/resources/META-INF/LICENSE). See [NOTICE](src/main/resources/META-INF/NOTICE) for attribution and changes.
