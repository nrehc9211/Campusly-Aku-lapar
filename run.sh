#!/bin/sh
# Compiles and runs Campusly. Needs only a JDK (17 or newer).
cd "$(dirname "$0")"
mkdir -p out
javac -encoding UTF-8 --release 17 -d out -sourcepath src src/app/Main.java && java -cp out app.Main
