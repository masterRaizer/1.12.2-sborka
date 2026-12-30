#!/bin/bash
# build.sh <server folder> <out folder>: needs JDK 8 in JAVA_HOME; the few Minecraft signatures come from stubs/
set -e
cd "$(dirname "$0")"; S=$1; O=$2; W=$(mktemp -d)
CP=$(ls "$S"/forge-1.12.2-*.jar "$S"/mods/*mixinbooter*.jar $(find "$S/libraries" -name 'guava-2*.jar' -o -name 'log4j-api*.jar') | tr '\n' ':')
mkdir -p $W/stubs $W/cls "$O"
"$JAVA_HOME/bin/javac" -nowarn -d $W/stubs -cp "$CP" $(find stubs -name '*.java')
"$JAVA_HOME/bin/javac" -encoding UTF-8 -proc:none -nowarn -d $W/cls -cp "$W/stubs:$CP" $(find src -name '*.java')
printf 'FMLCorePlugin: joinguard.JoinGuardPlugin\nFMLCorePluginContainsFMLMod: true\nForceLoadAsMod: true\n' > $W/M
"$JAVA_HOME/bin/jar" cfm "$O/joinguard-1.0.0.jar" $W/M -C $W/cls . -C res .
rm -r $W; ls -l "$O/joinguard-1.0.0.jar"
