cmake_minimum_required(VERSION 3.22.1)
project(cloud_native_boost LANGUAGES C CXX)

add_library(cloud_native_boost SHARED cloud_native_boost.cpp)
target_compile_features(cloud_native_boost PRIVATE cxx_std_17)
target_compile_options(cloud_native_boost PRIVATE -Wall -Wextra -Werror=return-type)
find_library(android-lib android REQUIRED)
find_library(log-lib log REQUIRED)
target_link_libraries(cloud_native_boost PRIVATE ${android-lib} ${log-lib})

# Build Rust separately for each Android ABI and place its archive here:
# cloud_native_rust/prebuilt/<ANDROID_ABI>/libcloud_native_rust.a
set(CLOUD_RUST_ARCHIVE
    "${CMAKE_CURRENT_LIST_DIR}/cloud_native_rust/prebuilt/${ANDROID_ABI}/libcloud_native_rust.a")
if(EXISTS "${CLOUD_RUST_ARCHIVE}")
    add_library(cloud_native_rust STATIC IMPORTED GLOBAL)
    set_target_properties(cloud_native_rust PROPERTIES IMPORTED_LOCATION "${CLOUD_RUST_ARCHIVE}")
    target_link_libraries(cloud_native_boost PRIVATE cloud_native_rust)
    target_compile_definitions(cloud_native_boost PRIVATE CLOUD_RUST_AVAILABLE=1)
    message(STATUS "Cloud native: Rust FNV-1a enabled for ${ANDROID_ABI}")
else()
    message(STATUS "Cloud native: Rust archive absent for ${ANDROID_ABI}; C++ FNV-1a fallback enabled")
endif()
