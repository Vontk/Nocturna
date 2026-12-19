#!/bin/bash
set -eu
cd "$(dirname "$0")"
rev=a8d002cfd879315632a579e73f0148d06959de36
if [ ! -d whisper.cpp ]; then
 git init whisper.cpp
 git -C whisper.cpp fetch --depth=1 https://github.com/ggml-org/whisper.cpp.git "$rev"
 git -C whisper.cpp checkout --detach "$rev"
fi
test "$(git -C whisper.cpp rev-parse HEAD)" = "$rev"
cmake -S . -B out -DCMAKE_BUILD_TYPE=Release -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-34 -DANDROID_STL=c++_static -DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON -DGGML_OPENMP=OFF -DBUILD_SHARED_LIBS=OFF -DGGML_NATIVE=OFF
cmake --build out --target noche -j4
"$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip" out/libnoche.so
