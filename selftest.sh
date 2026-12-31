#!/bin/bash
set -Eeuo pipefail
cd "$(dirname "$0")"
python3 checks/languages.py
python3 checks/resources.py
mkdir -p build/verify
javac -g:none -encoding UTF-8 -d build/verify app/src/main/java/de/tvprobe/{Numbers,Endpoint,Nav,Dial,Picon,Picture,LogoTone,Playback,Overlay,ReplayRules,Broadcasters,Catalogue,GuideLogic,RowTone,MenuCycle,GuideBar,Zap,InternationalStations,AudioInfo,AudioLabels,AudioSet,LeftPress,CameraFit}.java checks/{Verify,ToneTests,FeatureTests,UpdateTests,StationTests,LookupTests,GuideTests,GuideBarTests,MenuCycleTests,ZapTests,InternationalStationTests,Build30Tests,AudioLabelTests}.java
java -cp build/verify de.tvprobe.Verify
java -cp build/verify de.tvprobe.GuideTests
java -cp build/verify de.tvprobe.GuideBarTests
java -cp build/verify de.tvprobe.MenuCycleTests
java -cp build/verify de.tvprobe.ZapTests
java -cp build/verify de.tvprobe.InternationalStationTests
java -cp build/verify de.tvprobe.Build30Tests
java -cp build/verify de.tvprobe.AudioLabelTests
javac -g:none -encoding UTF-8 -d build/verify app/src/main/java/de/tvprobe/{SetupTls,SetupSession,TokenQr}.java checks/SetupTests.java
java -cp build/verify de.tvprobe.SetupTests
javac -g:none -encoding UTF-8 -cp build/verify -d build/verify app/src/main/java/de/tvprobe/ZidooRules.java checks/ZidooTests.java
java -cp build/verify de.tvprobe.ZidooTests
javac -g:none -encoding UTF-8 -cp build/verify -d build/verify app/src/main/java/de/tvprobe/AudioSync.java checks/SyncTests.java
java -cp build/verify de.tvprobe.SyncTests
javac -g:none -encoding UTF-8 -cp build/verify -d build/verify app/src/main/java/de/tvprobe/Startup.java checks/StartupTests.java
java -cp build/verify de.tvprobe.StartupTests
javac -g:none -encoding UTF-8 -cp build/verify -d build/verify app/src/main/java/de/tvprobe/SmartAction.java checks/SmartActionTests.java
java -cp build/verify de.tvprobe.SmartActionTests
javac -g:none -encoding UTF-8 -cp build/verify -d build/verify app/src/main/java/de/tvprobe/{VlcLive,ReleaseQueue,LaundryMessage,PanelIdle}.java checks/StabilityTests.java
java -cp build/verify de.tvprobe.StabilityTests
