#!/usr/bin/env sh
set -eu

BUILD_DIR="${TMPDIR:-/tmp}/release-image-batch-classes"
mkdir -p "$BUILD_DIR"
javac -d "$BUILD_DIR" $(find src/main/java -name '*.java')
java -cp "$BUILD_DIR" education.devtools.DeveloperToolsImageService
