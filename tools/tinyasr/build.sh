#!/usr/bin/env bash
# Rebuilds app/src/main/jniLibs/arm64-v8a/libwamid_tinyasr.so. The result is committed, so
# building the app needs neither Rust nor the NDK. Run it after changing src/, the patch or the
# TinyASR commit below. Needs: rustup target add aarch64-linux-android, ANDROID_NDK_HOME.
set -euo pipefail
cd "$(dirname "$0")"
commit=c2e03f26442ab2e4b9e14c3919a85eede2f86d84
rm -rf vendor && mkdir vendor
git -c advice.detachedHead=false clone -q https://github.com/dkaraush/tinyasr vendor/tinyasr
git -C vendor/tinyasr checkout -q "$commit"
git -C vendor/tinyasr apply ../../alternatives.patch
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
