#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"
JAVA_HOME="${JAVA_HOME:-$HOME/workspace/tools/jdk}"
mkdir -p build/tests
"$JAVA_HOME/bin/javac" -encoding UTF-8 -d build/tests \
  app/src/main/java/com/zyro/phototools/Logic.java \
  app/src/main/java/com/zyro/phototools/FormPass.java \
  app/src/main/java/com/zyro/phototools/UpdateLogic.java tests/LogicTest.java
"$JAVA_HOME/bin/java" -cp build/tests LogicTest
