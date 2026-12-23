#!/usr/bin/env bash
# Builds preview files of the Echo Finder ping sound from the vanilla Minecraft sounds.
# Needs curl, jq and ffmpeg. Usage: mix_ping_sounds.sh [minecraft version] [output folder]
#
# In game the ping is two sounds started on the same tick, each with its own volume and pitch
# (see EchoFinderItem#use). Minecraft's pitch is a playback speed: 1.4 plays the sound 1.4 times
# faster, which is also what makes it higher. The mix below does the same thing with ffmpeg.
set -euo pipefail
VERSION="${1:-1.21.1}"
OUT="${2:-ping_sounds}"
WORK="$(mktemp -d)"
mkdir -p "$OUT"

# 1. Mojang's list of asset files for that version (name -> hash), then the files themselves.
version_url=$(curl -fsSL https://piston-meta.mojang.com/mc/game/version_manifest_v2.json \
  | jq -r --arg v "$VERSION" '.versions[] | select(.id == $v) | .url')
index_url=$(curl -fsSL "$version_url" | jq -r '.assetIndex.url')
curl -fsSL "$index_url" -o "$WORK/index.json"

fetch() { # fetch <asset path> <output file>
  local hash
  hash=$(jq -r --arg p "$1" '.objects[$p].hash' "$WORK/index.json")
  curl -fsSL "https://resources.download.minecraft.net/${hash:0:2}/$hash" -o "$2"
}
fetch minecraft/sounds.json "$WORK/sounds.json"

# 2. Which sound file a sound event plays. An event lists one or more files (the game picks one at random),
#    each optionally with its own volume. pick <event> [file name ending] prints "name volume".
pick() {
  jq -r --arg e "$1" --arg end "${2:-}" '
    [.[$e].sounds[] | if type == "object" then {name, volume: (.volume // 1)} else {name: ., volume: 1} end]
    | map(select(.name | endswith($end))) | .[0] | "\(.name) \(.volume)"' "$WORK/sounds.json"
}
for event in block.sculk_sensor.clicking block.amethyst_block.chime block.amethyst_block.step block.amethyst_block.resonate; do
  echo "$event -> $(jq -c --arg e "$event" '.[$e].sounds' "$WORK/sounds.json")"
done

read -r click_name click_vol   < <(pick block.sculk_sensor.clicking)
read -r chime_name chime_vol   < <(pick block.amethyst_block.chime)
read -r step_name step_vol     < <(pick block.amethyst_block.step step14)
read -r reson_name reson_vol   < <(pick block.amethyst_block.resonate)
for name in "$click_name" "$chime_name" "$step_name" "$reson_name"; do
  fetch "minecraft/sounds/$name.ogg" "$WORK/$(basename "$name").ogg"
done
click="$WORK/$(basename "$click_name").ogg"
chime="$WORK/$(basename "$chime_name").ogg"
step="$WORK/$(basename "$step_name").ogg"
reson="$WORK/$(basename "$reson_name").ogg"

# 3. mix <first file> <volume> <pitch> <second file> <volume> <pitch> <output>
RATE=44100
mix() {
  ffmpeg -y -loglevel error -i "$1" -i "$4" -filter_complex "
    [0:a]aresample=$RATE,asetrate=$RATE*$3,aresample=$RATE,aformat=channel_layouts=stereo,volume=$2[a];
    [1:a]aresample=$RATE,asetrate=$RATE*$6,aresample=$RATE,aformat=channel_layouts=stereo,volume=$5[b];
    [a][b]amix=inputs=2:duration=longest:normalize=0[m]" -map "[m]" "$7"
  echo "wrote $7"
}
vol() { awk "BEGIN { print $1 * $2 }"; }

# What the mod plays today: sculk click (volume 0.8, pitch 1.1) + amethyst chime (volume 1.0, pitch 1.4).
mix "$click" "$(vol 0.8 "$click_vol")" 1.1 "$chime" "$(vol 1.0 "$chime_vol")" 1.4 "$OUT/1_current_click_plus_chime.wav"
# Same, with the chime swapped for the other two sounds.
mix "$click" "$(vol 0.8 "$click_vol")" 1.1 "$step"  "$(vol 1.0 "$step_vol")"  1.4 "$OUT/2_click_plus_amethyst_step14.wav"
mix "$click" "$(vol 0.8 "$click_vol")" 1.1 "$reson" "$(vol 1.0 "$reson_vol")" 1.4 "$OUT/3_click_plus_amethyst_resonate.wav"

# Extras: the two alternatives at their natural pitch, and today's "nothing found" version (lower pitched).
mkdir -p "$OUT/extras"
mix "$click" "$(vol 0.8 "$click_vol")" 1.1 "$step"  "$(vol 1.0 "$step_vol")"  1.0 "$OUT/extras/2b_click_plus_amethyst_step14_natural_pitch.wav"
mix "$click" "$(vol 0.8 "$click_vol")" 1.1 "$reson" "$(vol 1.0 "$reson_vol")" 1.0 "$OUT/extras/3b_click_plus_amethyst_resonate_natural_pitch.wav"
mix "$click" "$(vol 0.8 "$click_vol")" 0.7 "$chime" "$(vol 1.0 "$chime_vol")" 0.6 "$OUT/extras/1b_current_nothing_found.wav"
for f in "$OUT"/*.wav "$OUT"/extras/*.wav; do
  echo "$f: $(ffprobe -v error -show_entries format=duration -of csv=p=0 "$f") s"
done
