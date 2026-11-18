#!/bin/sh
# Generates a small, believable library for screenshots: N albums, a handful of tracks each,
# a coloured cover per album, real tags. Run inside an image that has ffmpeg.
#   docker run --rm -v "$PWD/ingest/music/navidrome/mock:/out" -v "$PWD/tools:/tools" alpine:3.20 \
#     sh -c "apk add --no-cache ffmpeg >/dev/null && sh /tools/make-mock-library.sh /out"
set -eu
OUT=${1:-/out}
mkdir -p "$OUT"

album() {
  # artist | album | year | colour | track titles...
  artist=$1; name=$2; year=$3; colour=$4; shift 4
  dir="$OUT/$artist - $name"
  mkdir -p "$dir"
  n=1
  freqs="220 247 262 294 330 349 392 440 494 523"
  for title in "$@"; do
    freq=$(echo "$freqs" | cut -d' ' -f$(( (n - 1) % 10 + 1 )))
    dur=$(( 150 + (n * 17) % 90 ))
    ffmpeg -y -loglevel error \
      -f lavfi -i "sine=frequency=$freq:duration=$dur" \
      -f lavfi -i "gradients=s=600x600:c0=$colour:c1=0x101014:x0=0:y0=0:x1=600:y1=600:d=1" \
      -map 0:a -map 1:v -c:v mjpeg -disposition:v attached_pic \
      -c:a libmp3lame -b:a 128k \
      -metadata title="$title" -metadata artist="$artist" -metadata album="$name" \
      -metadata album_artist="$artist" -metadata date="$year" -metadata track="$n" \
      -id3v2_version 3 \
      "$dir/$(printf '%02d' $n) - $title.mp3"
    n=$(( n + 1 ))
  done
}

album "Nova Lune" "Aurore" 2024 "#7B5CFA" \
  "Première lumière" "Sous la pluie" "Aurore" "Deux heures" "Rien ne presse" "L'été dernier"

album "Marc Delcourt" "Rue des Abbesses" 2022 "#E4562A" \
  "Rue des Abbesses" "Le métro de six heures" "Café noir" "Les toits" "Une autre ville"

album "Hollow Coast" "Tidewater" 2023 "#1F6F8B" \
  "Tidewater" "Salt and Static" "Half a Moon" "The Long Way Down" "Undertow" "Harbour Lights"

album "Amina Tal" "Nuit blanche" 2025 "#C2185B" \
  "Nuit blanche" "Sans sommeil" "Trois heures du matin" "La ville dort" "Réveil lent"

album "The Quiet Field" "Paper Weather" 2021 "#4C8C4A" \
  "Paper Weather" "Meadowlight" "Small Hours" "Windbreak" "After the Harvest"

album "Kenji Mori" "Rain on Glass" 2024 "#5B6E8C" \
  "Rain on Glass" "Two Trains" "Quiet Platform" "Umbrella" "Last Stop"

album "Lila Brandt" "Golden Hour" 2020 "#D99A1F" \
  "Golden Hour" "Honey Light" "Long Shadows" "Sunset Drive" "Warm Enough"

album "Orchestral Ghosts" "The Hollow Set" 2019 "#6A3D9A" \
  "The Hollow Set" "Ghost Theme" "Static Choir" "Empty Hall" "Reprise"

album "Cassette Summer" "Analog Hearts" 2022 "#E84C7B" \
  "Analog Hearts" "Rewind" "Mixtape" "B-Side" "Insert Coin"

album "Nadia Rousseau" "Rive gauche" 2023 "#2E7D6B" \
  "Rive gauche" "Quai de Seine" "Le libraire" "Cinq heures" "Retour à la maison"

album "Deep Static" "Night Drive" 2024 "#3A3F8C" \
  "Night Drive" "Neon Line" "Cruise Control" "Exit 9" "Dawn Approach"

album "Elena Vasquez" "Cobre" 2021 "#B5651D" \
  "Cobre" "Callejón" "Media luna" "Verano largo" "Regreso"

echo "generated: $(find "$OUT" -name '*.mp3' | wc -l) tracks in $(find "$OUT" -mindepth 1 -maxdepth 1 -type d | wc -l) albums"
