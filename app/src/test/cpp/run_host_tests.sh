#!/bin/sh
# Builds and runs the C++ engine tests on a Linux computer; no phone needed.
# Needs g++, and libegl-dev, libgles-dev and Mesa for the picture tests.
set -e
cd "$(dirname "$0")/../.."
out="${1:-$(mktemp -d)}"
engine=main/cpp/engine
flags="-std=c++17 -O1 -g -Wall -Wextra -Werror -fsanitize=address,undefined"
cc -O1 -c main/cpp/third_party/sonic/sonic.c -o "$out/sonic.o"
g++ $flags test/cpp/mixer_test.cc $engine/speed_map.cc $engine/audio_mixer.cc \
  "$out/sonic.o" -o "$out/mixer_test"
g++ $flags test/cpp/compositor_test.cc $engine/compositor.cc \
  -lEGL -lGLESv2 -o "$out/compositor_test"
"$out/mixer_test"
# Mesa's own allocations are not ours to fix.
ASAN_OPTIONS=detect_leaks=0 "$out/compositor_test"
