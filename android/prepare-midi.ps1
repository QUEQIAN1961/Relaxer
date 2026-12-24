# Shared native input for the offline APK builder and the Gradle project.
param([string]$Workspace = (Join-Path $PSScriptRoot '..\..'),
      [string]$Ndk = (Join-Path $Workspace 'tooling\android-ndk-r29'))
$ErrorActionPreference='Stop'
$tools = "$Ndk\toolchains\llvm\prebuilt\windows-x86_64"
$out = "$PSScriptRoot\build\midi"
$bank = "$Workspace\Relaxer-Windows-preview\runtime\midi\GeneralUser-GS.sf2"
$archive = "$Workspace\tooling\fluidsynth-v2.6.3-android24.zip"
$fluid = "$out\fluid"
if (!(Test-Path "$tools\bin\clang.exe")) { throw 'Android NDK r29 for Windows is required. See README.md.' }
if ((Get-FileHash -LiteralPath $bank).Hash -ne '9575028c7a1f589f5770fccc8cff2734566af40cd26ed836944e9a5152688cfe') {throw 'Unexpected GeneralUser GS bank'}
if ((Get-FileHash -LiteralPath $archive).Hash -ne 'bd857239cceb9ac22e1b3702910b2639f77159be8262ea922a25fd34e66c8141') {throw 'Unexpected FluidSynth archive'}
[void][IO.Directory]::CreateDirectory("$out\assets")
Copy-Item -LiteralPath $bank -Destination "$out\assets\GeneralUser-GS.sf2" -Force
if(!(Test-Path "$fluid\.complete")) {
    Expand-Archive -LiteralPath $archive -DestinationPath $fluid -Force
    Set-Content -Path "$fluid\.complete" -Value '2.6.3'
}
$targets=[ordered]@{'arm64-v8a'='aarch64-linux-android';'x86_64'='x86_64-linux-android';'armeabi-v7a'='arm-linux-androideabi';'x86'='i686-linux-android'}
foreach ($abi in $targets.Keys) {
    $triple=$targets[$abi]
    $compilerTarget=if ($abi -eq 'armeabi-v7a') {'armv7a-linux-androideabi'} else {$triple}
    $lib="$out\lib\$abi"
    [void][IO.Directory]::CreateDirectory($lib)
    foreach ($name in 'fluidsynth','oboe','FLAC','ogg','vorbis','vorbisenc','opus','sndfile') {
        Copy-Item -LiteralPath "$fluid\lib\$abi\lib$name.so" -Destination $lib -Force
    }
    Copy-Item -LiteralPath "$tools\sysroot\usr\lib\$triple\libc++_shared.so" -Destination $lib -Force
    & "$tools\bin\clang.exe" "--target=$($compilerTarget)26" -O2 -fPIC -shared -Wall -Werror '-Wl,-z,max-page-size=16384' '-Wl,--no-undefined' "-I$fluid\include" "$PSScriptRoot\app\src\main\cpp\midi-render.c" "-L$lib" -lfluidsynth -o "$lib\librelaxermidi.so"
    if($LASTEXITCODE){throw "JNI build failed for $abi"}
    $lame="$PSScriptRoot\third_party\lame"
    $encoder=@((Get-ChildItem "$lame\libmp3lame\*.c").FullName) + "$PSScriptRoot\app\src\main\cpp\mp3.c"
    $mp3="$lib\librelaxermp3.so"
    if(!(Test-Path $mp3) -or (Get-Item -Path ($encoder + "$lame\*\*.h" + $PSCommandPath) | Where-Object LastWriteTime -gt (Get-Item $mp3).LastWriteTime)){
        & "$tools\bin\clang.exe" "--target=$($compilerTarget)26" -O2 -fPIC -shared -DNDEBUG -Dieee754_float32_t=float -DSTDC_HEADERS -DHAVE_INTTYPES_H -DHAVE_ERRNO_H -DHAVE_STRCHR -DHAVE_MEMCPY "-I$lame\include" "-I$lame\libmp3lame" @encoder "-L$lib" -lsndfile -lm '-Wl,-z,max-page-size=16384' '-Wl,--no-undefined' -o $mp3
        if($LASTEXITCODE){throw "MP3 build failed for $abi"}
    }
    $qr="$PSScriptRoot\..\third_party\qrcodegen"
    & "$tools\bin\clang++.exe" "--target=$($compilerTarget)26" -std=c++17 -O2 -fPIC -shared -Wall -Werror '-Wl,-z,max-page-size=16384' '-Wl,--no-undefined' "-I$qr" "$PSScriptRoot\app\src\main\cpp\login-qr.cpp" "$qr\qrcodegen.cpp" -o "$lib\librelaxerqr.so"
    if($LASTEXITCODE){throw "Login QR build failed for $abi"}
    & "$tools\bin\llvm-strip.exe" --strip-unneeded (Get-ChildItem -Path $lib -Filter '*.so').FullName
    if($LASTEXITCODE){throw "Native library strip failed for $abi"}
}
