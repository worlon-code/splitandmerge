#!/bin/bash
# Made-up clips. The app plays each one three times over, to keep the download small.
set -euo pipefail
out="$1"; mkdir -p "$out"
src() { echo "testsrc2=size=$1:rate=$2,noise=alls=14:allf=t,format=yuv420p"; }
ffmpeg -v error -y -f lavfi -i "$(src 1920x1080 30)" -t 20 -c:v libx264 -preset medium -profile:v high -g 250 \
  -b:v 8M -maxrate 12M -bufsize 16M "$out/h264_1080p.mkv"
ffmpeg -v error -y -f lavfi -i "$(src 1920x1080 30)" -t 10 -c:v libsvtav1 -preset 8 -g 240 -b:v 3M "$out/av1_1080p.mkv"
ffmpeg -v error -y -f lavfi -i "$(src 3840x2160 24)" -t 6 -c:v libx264 -preset fast -profile:v high -g 240 \
  -b:v 25M -maxrate 35M -bufsize 50M "$out/h264_4k.mkv"
ls -l "$out"
