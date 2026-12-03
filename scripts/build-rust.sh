#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export PATH="$HOME/.cargo/bin:/root/.cargo/bin:$PATH"

HOST_LIB="target/debug/liblucy_core.so"
if [[ "$(uname -s)" == "Darwin" ]]; then
  HOST_LIB="target/debug/liblucy_core.dylib"
fi

echo "[1/4] Checking Rust formatting, lints, and tests..."
cargo fmt --manifest-path "$ROOT_DIR/lucy-core/Cargo.toml" -- --check
cargo clippy --manifest-path "$ROOT_DIR/lucy-core/Cargo.toml" --all-targets -- -D warnings
cargo test --manifest-path "$ROOT_DIR/lucy-core/Cargo.toml" --all-targets

echo "[2/4] Building host shared library for JVM unit tests and bindgen..."
cargo build --manifest-path "$ROOT_DIR/lucy-core/Cargo.toml"
test -s "$ROOT_DIR/lucy-core/$HOST_LIB"

echo "[3/4] Generating UniFFI Kotlin bindings..."
(
  cd "$ROOT_DIR/lucy-core"
  cargo run --features bindgen --bin uniffi-bindgen -- \
    generate \
    --library "$HOST_LIB" \
    --language kotlin \
    --no-format \
    --out-dir ../app/src/main/kotlin
)

echo "[4/4] Building Android jniLibs (.so) for arm64-v8a, armeabi-v7a, x86_64..."
(
  cd "$ROOT_DIR/lucy-core"
  cargo ndk \
    -t arm64-v8a \
    -t armeabi-v7a \
    -t x86_64 \
    -P 24 \
    -o ../app/src/main/jniLibs \
    build --release
)

for abi in arm64-v8a armeabi-v7a x86_64; do
  test -s "$ROOT_DIR/app/src/main/jniLibs/${abi}/liblucy_core.so" || {
    echo "Missing native library: app/src/main/jniLibs/${abi}/liblucy_core.so" >&2
    exit 1
  }
done

echo "lucy-core Android & JVM artifacts built successfully."
