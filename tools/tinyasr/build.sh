#!/usr/bin/env bash
# Rebuilds app/src/main/jniLibs/arm64-v8a/libwamid_tinyasr.so. The result is committed, so
# building the app needs neither Rust nor the NDK. Run it after changing src/ or the TinyASR
# commit in Cargo.toml. Needs: rustup target add aarch64-linux-android, ANDROID_NDK_HOME.
set -euo pipefail
cd "$(dirname "$0")"
bin=$(echo "$ANDROID_NDK_HOME"/toolchains/llvm/prebuilt/*/bin)
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$bin/aarch64-linux-android26-clang"
# 16 KB pages: required by Play for Android 15+.
export CARGO_TARGET_AARCH64_LINUX_ANDROID_RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384"
cargo build --release --locked --target aarch64-linux-android
out=../../app/src/main/jniLibs/arm64-v8a
mkdir -p "$out"
cp target/aarch64-linux-android/release/libwamid_tinyasr.so "$out/"
"$bin/llvm-readelf" -lW "$out/libwamid_tinyasr.so" | grep LOAD
ls -l "$out/libwamid_tinyasr.so"
