# Self-instrumenting test package. The original app and its accounts are never modified.
param([string]$JavaHome = 'C:\Software\Java17',
      [string]$Workspace = (Join-Path $PSScriptRoot '..\..\..'),
      [string]$SdkRoot = (Join-Path $Workspace 'tooling\sdk'),
      [int]$AdbPort = 5041, [string]$Serial = 'emulator-5576', [switch]$Live, [switch]$QualityLive, [switch]$MediaLive, [switch]$BiliOnly, [switch]$DownloadProbe, [switch]$CommitFixture)
$ErrorActionPreference='Stop'
$java="$JavaHome\bin"
$tools="$SdkRoot\build-tools\35.0.0"
$platform="$SdkRoot\platforms\android-35\android.jar"
$adb="$SdkRoot\platform-tools\adb.exe"
$probe='io.github.queqian1961.relaxer.sessionprobe'
$preview="$Workspace\Relaxer-Android-preview.apk"
$out=[IO.Directory]::CreateDirectory("$PSScriptRoot\..\build\session-$([guid]::NewGuid().ToString('N'))").FullName
function Invoke-SessionTool([string]$Exe,[string[]]$Params) {
    & $Exe @Params
    if($LASTEXITCODE){throw "$Exe failed"}
}
function Invoke-ProbeDevice { Invoke-SessionTool $adb (@('-P',"$AdbPort",'-s',$Serial)+$args) }
if((Invoke-ProbeDevice shell getprop ro.kernel.qemu).Trim() -ne "1"){throw 'Choose an emulator for the session probe.'}
if((Invoke-ProbeDevice shell pm list packages $probe) -contains "package:$probe"){throw 'Probe package already installed.'}
$src="$PSScriptRoot\..\app\src\main\java\io\github\queqian1961\relaxer"
$files='Bilibili','Kugou','KugouApi','KugouDesktop','Qishui','QishuiClient','PlaylistTransfer','DownloadLedger','PinnedCache','CoverStore','MusicShare','Quality','AudioProfile','UiText','AudioConverter','MusicFiles','VideoExport','ListenList','ListenSong','ListeningSession','MusicAccount','MusicHttp','MusicPlatform','ScanLogin','NeteaseApi','QQMusic','CloudMusic','AppleMusic','FusionSearch','SearchMedia','ListeningDays','Track','SongQuery','Lyrics','WordTiming','Ttml','Playlist','MusicLibrary','CatalogItem' |
    ForEach-Object { "$src\$_.java" }
[void][IO.Directory]::CreateDirectory("$out\classes")
Invoke-SessionTool "$java\javac.exe" (@('-encoding','UTF-8','-source','8','-target','8','-d',"$out\classes",
    '-bootclasspath',"$platform;$tools\core-lambda-stubs.jar","$PSScriptRoot\device\SessionProbe.java","$PSScriptRoot\device\DownloadProgressFixture.java","$PSScriptRoot\device\KugouTransport.java","$PSScriptRoot\device\QishuiTransport.java")+$files)
Invoke-SessionTool "$java\jar.exe" @('--create','--file',"$out\probe.jar",'-C',"$out\classes",'.')
Invoke-SessionTool "$java\java.exe" @('-cp',"$tools\lib\d8.jar",'com.android.tools.r8.D8','--min-api','26','--lib',$platform,'--output',$out,"$out\probe.jar")
Invoke-SessionTool "$tools\aapt2.exe" @('link','-o',"$out\probe.apk",'-I',$platform,'--manifest',"$PSScriptRoot\device\AndroidManifest.xml",'--min-sdk-version','26','--target-sdk-version','35')
$abi=(Invoke-ProbeDevice shell getprop ro.product.cpu.abi).Trim()
if($abi -notin @('arm64-v8a','armeabi-v7a','x86','x86_64')){throw 'Unknown ABI'}
Add-Type -AssemblyName System.IO.Compression.FileSystem
$original=[IO.Compression.ZipFile]::OpenRead($preview)
$apk=[IO.Compression.ZipFile]::Open("$out\probe.apk",[IO.Compression.ZipArchiveMode]::Update)
try {
    [void][IO.Compression.ZipFileExtensions]::CreateEntryFromFile($apk,"$out\classes.dex",'classes.dex')
    foreach($lib in 'librelaxerqr.so','libc++_shared.so'){
        $path="lib/$abi/$lib"
        [IO.Compression.ZipFileExtensions]::ExtractToFile($original.GetEntry($path),"$out\$lib")
        [void][IO.Compression.ZipFileExtensions]::CreateEntryFromFile($apk,"$out\$lib",$path)
    }
} finally { $apk.Dispose();$original.Dispose() }
Invoke-SessionTool "$tools\zipalign.exe" @('4',"$out\probe.apk","$out\aligned.apk")
Invoke-SessionTool "$java\java.exe" @('-jar',"$tools\lib\apksigner.jar",'sign','--ks',"$Workspace\tooling\relaxer-preview.p12",
    '--ks-pass','pass:android','--v4-signing-enabled','false',"$out\aligned.apk")
Invoke-ProbeDevice install "$out\aligned.apk"
try {
    $phases=@('mixedWrite','mixedRead','profiles207','fusion208','catalogFixtures','kugouFixtures','kugouRestore','desktopKgLogin','desktopKgRestore','qishuiFixtures','qishuiRestore','playlistTransfer','biliFixtures','mediaFixtures','neteaseFixtures','qqFixtures','write','read','separation','clear','downloadLedger','listenLists','pinnedCache','pinnedCoverDisk')
    if($MediaLive){$phases=@('media209')}
    if($QualityLive){$phases=@('qualityQQ','qualityNet')}
    if($Live){$phases+=@('BILIBILI','biliVideo','biliParts','biliUsers','biliSearch','biliUploads','NETEASE','QQ','catalogNet','catalogQQ')}
    if($BiliOnly){$phases=@('biliFixtures','BILIBILI','biliVideo','biliParts','biliUsers','biliSearch','biliUploads')}
    if($DownloadProbe){$phases=@('biliDownload','videoDownload')}
    if($CommitFixture){$phases=@('downloadProgressFixture','downloadCommitFixture','pinnedCoverDisk')}
    $failures=@()
    foreach($phase in $phases){
        Invoke-ProbeDevice shell am force-stop $probe
        $report=Invoke-ProbeDevice shell am instrument -w -e phase $phase "$probe/io.github.queqian1961.relaxer.SessionProbe"
        $report
        if(!($report -match "result=PASS $phase")){$failures+=$phase}
    }
    if($failures.Count){throw "Session probe failed in $failures"}
} finally { Invoke-ProbeDevice uninstall $probe }
