#!/bin/sh
set -e
cd "$(dirname "$0")"
rm -rf build/test && mkdir -p build/test
javac -encoding UTF-8 --release 17 -cp "QuanLyDuAn.jar:lib/*:lib-test/*" -d build/test $(find src/test/java -name '*.java')
java -Dfile.encoding=UTF-8 -cp "build/test:QuanLyDuAn.jar:lib/*:lib-test/*" \
    org.junit.platform.console.ConsoleLauncher --scan-classpath build/test --disable-banner
