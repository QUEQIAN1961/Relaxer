cmake_minimum_required(VERSION 3.25)
project(RelaxerVst3Host VERSION 0.1.0 LANGUAGES C CXX)

if(NOT WIN32 OR NOT MSVC OR NOT MSVC_CXX_ARCHITECTURE_ID STREQUAL "x64")
  message(FATAL_ERROR "Build this component in a separate Windows x64 MSVC build directory")
endif()

set(RELAXER_VST3_SDK_DIR "" CACHE PATH "Path to the Steinberg VST 3.8.1 SDK")
if(NOT EXISTS "${RELAXER_VST3_SDK_DIR}/public.sdk/source/vst/hosting/module_win32.cpp")
  message(FATAL_ERROR "Set RELAXER_VST3_SDK_DIR to the extracted Steinberg VST3 SDK")
endif()

option(RELAXER_VST3_BUILD_TEST_PLUGIN "Build deterministic gain and clipping fixtures" OFF)
set(CMAKE_MSVC_RUNTIME_LIBRARY "MultiThreaded$<$<CONFIG:Debug>:Debug>")
set(SMTG_USE_STATIC_CRT ON CACHE BOOL "" FORCE)
set(SMTG_ENABLE_VSTGUI_SUPPORT OFF CACHE BOOL "" FORCE)
set(SMTG_ENABLE_VST3_PLUGIN_EXAMPLES OFF CACHE BOOL "" FORCE)
set(SMTG_ENABLE_VST3_HOSTING_EXAMPLES OFF CACHE BOOL "" FORCE)
add_subdirectory("${RELAXER_VST3_SDK_DIR}" sdk EXCLUDE_FROM_ALL)

add_library(RelaxerVst3Host SHARED vst3-host.cpp host-api.h vst3-editor.cpp vst3-editor.h
  "${RELAXER_VST3_SDK_DIR}/public.sdk/source/vst/hosting/module_win32.cpp"
  "${RELAXER_VST3_SDK_DIR}/public.sdk/source/common/memorystream.cpp")
target_compile_features(RelaxerVst3Host PRIVATE cxx_std_17)
target_compile_definitions(RelaxerVst3Host PRIVATE NOMINMAX)
target_link_libraries(RelaxerVst3Host PRIVATE sdk_hosting ole32 user32)

if(RELAXER_VST3_BUILD_TEST_PLUGIN)
  foreach(fixture RelaxerHalfGain RelaxerClipper)
    add_library(${fixture} MODULE
      "${CMAKE_CURRENT_SOURCE_DIR}/../../../tests/vst3/half-gain.cpp"
      "${RELAXER_VST3_SDK_DIR}/public.sdk/source/main/dllmain.cpp")
    target_compile_features(${fixture} PRIVATE cxx_std_17)
    target_compile_definitions(${fixture} PRIVATE NOMINMAX)
    target_link_libraries(${fixture} PRIVATE sdk user32)
    set_target_properties(${fixture} PROPERTIES PREFIX "" SUFFIX ".vst3")
  endforeach()
  target_compile_definitions(RelaxerClipper PRIVATE RELAXER_TEST_CLIPPER)
endif()
