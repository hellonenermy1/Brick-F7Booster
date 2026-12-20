#!/bin/sh
set -eu
cd "$(dirname "$0")"
BUILD=$(mktemp -d)
trap 'rm -rf "$BUILD"' EXIT HUP INT TERM
javac --release 17 -Xlint:all -Werror -d "$BUILD" src/f7/core/*.java test/f7/core/*.java
java -cp "$BUILD" f7.core.FoundationTest
java -cp "$BUILD" f7.core.ConcurrentCheck
java -cp "$BUILD" f7.core.RestrictionTest
java -cp "$BUILD" f7.core.AdaptiveTest
