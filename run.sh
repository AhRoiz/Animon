#!/usr/bin/env sh
# Compile & jalankan ANIMON. Argumen diteruskan ke game, mis: ./run.sh --seed 42
set -e
cd "$(dirname "$0")"
rm -rf out
javac -encoding UTF-8 -d out $(find src/main/java -name "*.java")
java -cp out:src/main/resources animon.Main "$@"
