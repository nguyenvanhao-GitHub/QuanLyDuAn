#!/bin/sh
set -e
cd "$(dirname "$0")"
rm -rf build && mkdir -p build/classes
javac -encoding UTF-8 --release 17 -cp "lib/*" -sourcepath src/main/java -d build/classes src/main/java/vn/qlda/App.java
cp -r src/main/resources/. build/classes/
jar --create --file QuanLyDuAn.jar --manifest manifest.txt -C build/classes .
echo "Đã tạo QuanLyDuAn.jar"
