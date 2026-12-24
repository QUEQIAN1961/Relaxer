# Offline preview build for Windows. The SDK and debug key live outside the checkout.
param(
    [string] $JavaHome = 'C:\Software\Java17',
    [string] $Workspace = (Join-Path $PSScriptRoot '..\..'),
    [string] $SdkRoot = (Join-Path $Workspace 'tooling\sdk'),
    [string] $OutputApk = (Join-Path $Workspace 'Relaxer-Android-preview.apk')
)
$ErrorActionPreference = 'Stop'
& "$PSScriptRoot\prepare-midi.ps1" -Workspace $Workspace

function Invoke-AndroidTool([string] $File, [string[]] $Arguments) {
    & $File @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$File failed with exit code $LASTEXITCODE" }
}

# Keep the SDK versions and APK identity in app/build.gradle for both build paths.
$gradle = Get-Content -LiteralPath "$PSScriptRoot\app\build.gradle" -Raw
function Get-AndroidSetting([string] $Name) {
    if ($gradle -match "(?m)^\s*$Name\s+'?([\w.-]+)'?\s*$") { return $Matches[1] }
    throw "Missing literal setting $Name in app/build.gradle"
}

$appId = Get-AndroidSetting 'applicationId'
$minSdk = Get-AndroidSetting 'minSdk'
$platform = "$SdkRoot\platforms\android-$(Get-AndroidSetting 'compileSdk')\android.jar"
$tools = "$SdkRoot\build-tools\$(Get-AndroidSetting 'buildToolsVersion')"
$java = "$JavaHome\bin\java.exe"
$main = "$PSScriptRoot\app\src\main"
$tooling = [IO.Directory]::CreateDirectory("$Workspace\tooling").FullName
$key = "$tooling\relaxer-preview.p12"
$output = $OutputApk
$scratch = Join-Path $tooling ("apk-" + [guid]::NewGuid().ToString('N'))
$work = (New-Item -ItemType Directory -Path $scratch).FullName
try {
    foreach ($folder in 'generated', 'classes', 'dex') {
        [void][IO.Directory]::CreateDirectory("$work\$folder")
    }

    # The Gradle manifest intentionally omits package. Modify only the temporary copy.
    $manifest = New-Object System.Xml.XmlDocument
    $manifest.Load("$main\AndroidManifest.xml")
    $manifest.DocumentElement.SetAttribute('package', $appId)
    $manifest.Save("$work\AndroidManifest.xml")
    Invoke-AndroidTool "$tools\aapt2.exe" @('compile', '--dir', "$main\res", '-o', "$work\res.zip")
    $link = @(
        'link', '-o', "$work\unsigned.apk", '-I', $platform,
        '--manifest', "$work\AndroidManifest.xml", '--java', "$work\generated",
        '--min-sdk-version', $minSdk, '--target-sdk-version', (Get-AndroidSetting 'targetSdk'),
        '--version-code', (Get-AndroidSetting 'versionCode'), '--version-name', (Get-AndroidSetting 'versionName')
    )
    # Add nested assets below with ZIP separators. Windows aapt2 may emit backslashes.
    $link += @('-A', "$PSScriptRoot\build\midi\assets")
    Invoke-AndroidTool "$tools\aapt2.exe" ($link + "$work\res.zip")

    $sources = Get-ChildItem -LiteralPath "$main\java", "$work\generated" -Recurse -File -Filter '*.java' |
        Sort-Object FullName | ForEach-Object FullName
    Invoke-AndroidTool "$JavaHome\bin\javac.exe" (@(
        '-encoding', 'UTF-8', '-source', '8', '-target', '8', '-d', "$work\classes",
        '-bootclasspath', "$platform;$tools\core-lambda-stubs.jar"
    ) + $sources)
    Invoke-AndroidTool "$JavaHome\bin\jar.exe" @('--create', '--file', "$work\classes.jar", '-C', "$work\classes", '.')
    Invoke-AndroidTool $java @(
        '-cp', "$tools\lib\d8.jar", 'com.android.tools.r8.D8', '--min-api', $minSdk,
        '--lib', $platform, '--output', "$work\dex", "$work\classes.jar"
    )

    Add-Type -AssemblyName System.IO.Compression, System.IO.Compression.FileSystem
    $apk = [IO.Compression.ZipFile]::Open("$work\unsigned.apk", [IO.Compression.ZipArchiveMode]::Update)
    try {
        if (Test-Path -LiteralPath "$main\assets") {
            $assetRoot = (Get-Item -LiteralPath "$main\assets").FullName
            foreach ($asset in Get-ChildItem -LiteralPath $assetRoot -Recurse -File | Sort-Object FullName) {
                $name = 'assets/' + $asset.FullName.Substring($assetRoot.Length + 1).Replace('\','/')
                $entry = [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($apk,$asset.FullName,$name)
                $entry.LastWriteTime = [DateTimeOffset]'2000-01-01T00:00:00Z'
            }
        }
        foreach ($lib in Get-ChildItem -Path "$PSScriptRoot\build\midi\lib\*\*.so" -File | Sort-Object FullName) {
            $entry = [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($apk,$lib.FullName,("lib/"+$lib.Directory.Name+"/"+$lib.Name))
            $entry.LastWriteTime = [DateTimeOffset]'2000-01-01T00:00:00Z'
        }
        foreach ($dex in Get-ChildItem -LiteralPath "$work\dex" -File -Filter 'classes*.dex' | Sort-Object Name) {
            $entry = [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($apk, $dex.FullName, $dex.Name)
            $entry.LastWriteTime = [DateTimeOffset]'2000-01-01T00:00:00Z'
        }
    } finally {
        $apk.Dispose()
    }
    Invoke-AndroidTool "$tools\zipalign.exe" @('4', "$work\unsigned.apk", "$work\aligned.apk")

    # This standard debug password and the workspace key are for local previews only.
    if (-not (Test-Path -LiteralPath $key)) {
        Invoke-AndroidTool "$JavaHome\bin\keytool.exe" @(
            '-genkeypair', '-alias', 'relaxer-preview', '-storetype', 'PKCS12', '-keystore', $key,
            '-storepass', 'android', '-keyalg', 'RSA', '-keysize', '2048', '-validity', '10000',
            '-dname', 'CN=Relaxer Android Preview'
        )
    }
    $signer = @('-jar', "$tools\lib\apksigner.jar")
    Invoke-AndroidTool $java ($signer + @(
        'sign', '--ks', $key, '--ks-key-alias', 'relaxer-preview', '--ks-pass', 'pass:android',
        '--v4-signing-enabled', 'false', '--out', "$work\preview.apk", "$work\aligned.apk"
    ))
    Invoke-AndroidTool $java ($signer + @('verify', '--verbose', '--print-certs', "$work\preview.apk"))
    Invoke-AndroidTool "$tools\zipalign.exe" @('-c', '4', "$work\preview.apk")
    Copy-Item -LiteralPath "$work\preview.apk" -Destination $output -Force
    Get-FileHash -LiteralPath $output -Algorithm SHA256 | Format-List
} finally {
    $resolved = (Resolve-Path -LiteralPath $work).ProviderPath
    if ($resolved -eq $scratch -and (Split-Path $resolved -Parent) -eq $tooling) {
        Remove-Item -LiteralPath $resolved -Recurse -Force
    }
}
