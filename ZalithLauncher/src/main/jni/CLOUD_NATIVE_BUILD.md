# Cloud native build integration

`CMakeLists.txt` builds `cloud_native_boost.cpp` as `libcloud_native_boost.so`.
Configure the Android module's `externalNativeBuild.cmake.path` to this file, or
include this directory from the module's existing CMake project. Do not replace an
existing project CMakeLists without merging its targets.

Rust crate: `cloud_native_rust/`. Install Rust and Android targets, then build one
static archive per ABI and copy it to `cloud_native_rust/prebuilt/<ABI>/libcloud_native_rust.a`.
Example target triples: `aarch64-linux-android`, `armv7-linux-androideabi`,
`x86_64-linux-android`, `i686-linux-android`. Use the NDK LLVM linker for each target.
The CMake file links Rust when the ABI archive exists; otherwise it deliberately
uses the C++ FNV-1a fallback so the app still builds.

JNI exports exactly match `CloudNativeBridge` in package
`com.movtery.zalithlauncher.cloud`: `nativeAdd`, `nativeFpsHint`,
`nativeWarmAsset`, and `nativeFnv1a64`.
