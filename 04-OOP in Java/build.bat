@echo off
if not exist out mkdir out
dir /s /B src\*.java > sources.txt
javac --release 17 -d out @sources.txt
del sources.txt

echo === Running ChennaiRideApp ===
java -cp out com.ridehailing.app.ChennaiRideApp

echo.
echo === Running SelfCheck ===
java -cp out com.ridehailing.check.SelfCheck
