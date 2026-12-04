cmake_minimum_required(VERSION 3.16)
project(vitrax_media C CXX)

set(CMAKE_C_STANDARD 11)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

# Only the backend for the host platform is compiled, so cross-target builds
# never need the other platforms' SDKs.
set(VITRAX_SOURCES src/stub.c src/jni_glue.c)
if(WIN32)
    list(APPEND VITRAX_SOURCES src/windows_smtc.cpp)
elseif(APPLE)
    enable_language(OBJCXX)
    list(APPEND VITRAX_SOURCES src/macos_nowplaying.mm)
else()
    list(APPEND VITRAX_SOURCES src/linux_mpris.c)
endif()

add_library(vitrax_media SHARED ${VITRAX_SOURCES})

set_target_properties(vitrax_media PROPERTIES
    OUTPUT_NAME "vitrax_media"
    C_VISIBILITY_PRESET hidden
    CXX_VISIBILITY_PRESET hidden
    VISIBILITY_INLINES_HIDDEN ON
)

find_package(JNI REQUIRED)
target_include_directories(vitrax_media PRIVATE include ${JNI_INCLUDE_DIRS})

if(WIN32)
    target_compile_definitions(vitrax_media PRIVATE NOMINMAX UNICODE _UNICODE)
    target_link_libraries(vitrax_media PRIVATE windowsapp runtimeobject)
elseif(APPLE)
    find_library(FOUNDATION Foundation REQUIRED)
    find_library(APPKIT AppKit REQUIRED)
    target_link_libraries(vitrax_media PRIVATE ${FOUNDATION} ${APPKIT})
    target_compile_options(vitrax_media PRIVATE -fobjc-arc)
else()
    find_package(PkgConfig REQUIRED)
    pkg_check_modules(DBUS REQUIRED dbus-1)
    target_include_directories(vitrax_media PRIVATE ${DBUS_INCLUDE_DIRS})
    target_link_libraries(vitrax_media PRIVATE ${DBUS_LIBRARIES} pthread)
    target_link_options(vitrax_media PRIVATE ${DBUS_LDFLAGS_OTHER})
endif()
