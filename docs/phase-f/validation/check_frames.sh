#!/usr/bin/env bash
# Run from the repository root with Java 17+ and Python 3.
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
validation="$(pwd)/docs/phase-f/validation"
cp "$validation/FrameArithmetic.java.txt" "$out/Test.java"
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -d "$out" app/src/main/java/com/brick/f7booster/FrameStats.java "$out/Test.java"
cd "$out"
python3 -B "$validation/frame_arithmetic.py"
