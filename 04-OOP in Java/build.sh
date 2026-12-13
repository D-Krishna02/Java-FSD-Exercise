#!/usr/bin/env bash
set -e
mkdir -p out
find src -name "*.java" > sources.txt
javac --release 17 -d out @sources.txt
rm -f sources.txt

echo "=== Running ChennaiRideApp ==="
java -cp out com.ridehailing.app.ChennaiRideApp

echo ""
echo "=== Running SelfCheck ==="
java -cp out com.ridehailing.check.SelfCheck
