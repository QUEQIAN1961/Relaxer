# Runs against the independently signed preview only on the RelaxerTest emulator.
param([string]$JavaHome = 'C:\Software\Java17',
      [int]$AdbPort=5041, [string]$Serial='emulator-5576', [switch]$Save208, [switch]$I18n208, [switch]$Formats208, [switch]$Memory47, [switch]$Home44, [switch]$Word45, [switch]$Word45Live,
      [switch]$Feature37, [switch]$Feature37Deep, [switch]$Layout38, [switch]$Layout38Land, [switch]$Recent41, [switch]$Pinned39, [switch]$Search39, [switch]$Morph39, [switch]$BadgeModes, [switch]$AmbientFlow, [switch]$QishuiOnly, [switch]$KugouOnly, [switch]$NewPlatforms, [switch]$Restart, [switch]$UiPolish, [switch]$Dock57, [switch]$Dock59, [switch]$TabletEdges70, [switch]$DockMarks70, [switch]$Catalog20808, [switch]$SearchPhase209, [switch]$Player212, [switch]$Player212Land, [switch]$Player211, [switch]$Artist210, [switch]$ArtistTablet210, [switch]$Edge208, [switch]$SearchDock72, [switch]$RestoredCover72, [switch]$PhoneCover71, [switch]$TabletCover71, [switch]$FrostGradient60, [switch]$Seam61, [switch]$FrostAreas62, [switch]$Selection55, [switch]$MiniSwipe, [switch]$Interaction, [switch]$Rail43, [switch]$LyricStress, [switch]$PlaylistBackdrop, [switch]$PinnedSources, [switch]$VideoSync, [ValidatePattern('^BV[a-zA-Z0-9]{10}$')][string]$PortraitBv, [switch]$PlaybackCache, [switch]$LocalVideo, [ValidateSet('480x360','1080x1920','720x1280','rotated')][string]$VideoSize='480x360', [switch]$OnlineResume, [string]$Workspace = (Join-Path $PSScriptRoot '..\..\..'))
$ErrorActionPreference = 'Stop'
$sdk = Join-Path $Workspace 'tooling\sdk'
$platform = "$sdk\platforms\android-35\android.jar"
$bt = "$sdk\build-tools\35.0.0"
$adb = "$sdk\platform-tools\adb.exe"
$probe = 'io.github.queqian1961.relaxer.qaprobe'
function Run([string]$tool,[string[]]$params) {
    & $tool @params
    if($LASTEXITCODE){throw "$tool failed with $LASTEXITCODE"}
}
function OnTest { Run $adb (@('-P',"$AdbPort",'-s',$Serial) + $args) }
if ((OnTest shell getprop ro.boot.qemu.avd_name).Trim() -ne 'RelaxerTest') {
    throw 'The playback probe is only for RelaxerTest.'
}
if ((OnTest shell pm list packages $probe) -contains "package:$probe") {
    throw 'The playback probe package is already installed. No package was changed.'
}
$out = [IO.Directory]::CreateDirectory("$PSScriptRoot\..\build\playback-probe-$([guid]::NewGuid().ToString('N'))").FullName
$classes = [IO.Directory]::CreateDirectory("$out\classes").FullName
@"
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$probe">
  <application android:allowBackup="false"/>
  <instrumentation android:name="$probe.PlaybackProbe" android:targetPackage="io.github.queqian1961.relaxer"/>
</manifest>
"@ | Set-Content "$out\AndroidManifest.xml" -Encoding UTF8
Run "$JavaHome\bin\javac.exe" @('-encoding','UTF-8','-source','8','-target','8','-bootclasspath',"$platform;$bt\core-lambda-stubs.jar",'-d',$classes,"$PSScriptRoot\device\PlaybackProbe.java")
Run "$JavaHome\bin\jar.exe" @('--create','--file',"$out\probe.jar",'-C',$classes,'.')
Run "$JavaHome\bin\java.exe" @('-cp',"$bt\lib\d8.jar",'com.android.tools.r8.D8','--min-api','26','--lib',$platform,'--output',$out,"$out\probe.jar")
Run "$bt\aapt2.exe" @('link','-o',"$out\probe.apk",'-I',$platform,'--manifest',"$out\AndroidManifest.xml",'--min-sdk-version','26','--target-sdk-version','35')
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::Open("$out\probe.apk",[IO.Compression.ZipArchiveMode]::Update)
try {
    [void][IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip,"$out\classes.dex",'classes.dex')
    if($LocalVideo){
        $size=if($VideoSize -eq 'rotated'){'1280x720'}else{$VideoSize}
        Run 'ffmpeg.exe' @('-loglevel','error','-f','lavfi','-i',"testsrc2=size=${size}:rate=24",
            '-f','lavfi','-i','anullsrc=sample_rate=44100:channel_layout=stereo','-t','30',
            '-c:v','libx264','-preset','ultrafast','-crf','30','-c:a','aac',"$out\motion.mp4")
        if($VideoSize -eq 'rotated'){
            Run 'ffmpeg.exe' @('-loglevel','error','-display_rotation:v:0','90','-i',"$out\motion.mp4",'-c','copy',"$out\portrait.mp4")
            $angle=Run 'ffprobe.exe' @('-v','error','-select_streams','v','-show_entries','stream_side_data=rotation','-of','csv=p=0',"$out\portrait.mp4")
            if([Math]::Abs([int]$angle) -ne 90){throw 'Rotation tag missing from fixture.'}
        }
        $clip=if($VideoSize -eq 'rotated'){"$out\portrait.mp4"}else{"$out\motion.mp4"}
        [void][IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip,$clip,'assets/motion.mp4')
    }
} finally { $zip.Dispose() }
Run "$bt\zipalign.exe" @('4',"$out\probe.apk","$out\aligned.apk")
Run "$JavaHome\bin\java.exe" @('-jar',"$bt\lib\apksigner.jar",'sign','--ks',"$Workspace\tooling\relaxer-preview.p12",'--ks-pass','pass:android','--v4-signing-enabled','false',"$out\aligned.apk")
OnTest install "$out\aligned.apk"
try {
    if($Save208){
        $report=OnTest shell am instrument -w -e phase save208 "$probe/$probe.PlaybackProbe"
        $report
        if(!($report -match 'result=PASS actual PlayerService save208')){throw 'Save during playback probe failed.'}
        return
    }
    if($I18n208){
        $report=OnTest shell am instrument -w -e phase i18n208 "$probe/$probe.PlaybackProbe"
        $report
        if(!($report -match 'result=PASS actual PlayerService i18n208')){throw 'Language probe failed.'}
        return
    }
    if($Formats208){
        $report=OnTest shell am instrument -w -e phase formats208 "$probe/$probe.PlaybackProbe"
        $report
        if(!($report -match 'result=PASS actual PlayerService formats208')){throw 'Conversion probe failed.'}
        return
    }
    if($FrostAreas62){
        $probe = 'io.github.queqian1961.relaxer.qaprobe'
        $report=OnTest shell am instrument -w -e phase frostAreas62 "$probe/$probe.PlaybackProbe"
        $report
        if(!($report -match 'result=PASS actual PlayerService frostAreas62')){throw 'Frost scope probe failed.'}
        return
    }
    if($Seam61){
        OnTest shell am force-stop io.github.queqian1961.relaxer
        $report=OnTest shell am instrument -w -e phase seam61 "$probe/$probe.PlaybackProbe"
        $report
        if(!($report -match 'result=PASS actual PlayerService seam61')){throw 'Seam probe failed.'}
        return
    }
    if($FrostGradient60){
        OnTest shell am force-stop io.github.queqian1961.relaxer
        $report=OnTest shell am instrument -w -e phase frostGradient60 "$probe/$probe.PlaybackProbe"
        $report
        if(!($report -match 'result=PASS actual PlayerService frostGradient60')){throw 'Frost gradient probe failed.'}
        return
    }
    if($Player212 -or $Player212Land -or $Player211 -or $Artist210 -or $ArtistTablet210 -or $SearchPhase209 -or $Catalog20808 -or $Edge208 -or $Dock59 -or $TabletEdges70 -or $DockMarks70 -or $SearchDock72 -or $RestoredCover72 -or $PhoneCover71 -or $TabletCover71){
        $phases=if($Player212){'player212'}elseif($Player212Land){'player212Land'}elseif($Player211){'player211'}elseif($Artist210){'phaseJDetail209'}elseif($ArtistTablet210){'phaseJTablet209'}elseif($SearchPhase209){'searchScope209','searchVideo209','searchFilter209'}elseif($Catalog20808){'catalog20808'}elseif($Edge208){'edge208'}elseif($SearchDock72){'searchDock72'}elseif($RestoredCover72){'restoredCover72'}elseif($PhoneCover71){'pausedCover64','pausedCoverRestart64'}elseif($TabletCover71){'pausedCoverTablet64'}elseif($TabletEdges70){'feedEdges70','frostTabletEdges65'}elseif($DockMarks70){'dockMarks70'}else{'dock59','coldLocal59','coldCloud59'}
        foreach($phase in $phases){
            OnTest shell am force-stop io.github.queqian1961.relaxer
            $report=OnTest shell am instrument -w -e phase $phase "$probe/$probe.PlaybackProbe"
            $report
            if(!($report -match "result=PASS actual PlayerService $phase")){throw "UI probe failed: $phase"}
        }
        return
    }
    if($Dock57 -or $Selection55 -or $MiniSwipe -or $Memory47 -or $Word45 -or $Word45Live -or $Home44 -or $Rail43 -or $Recent41 -or $AmbientFlow -or $BadgeModes -or $Feature37 -or $Feature37Deep -or $Layout38 -or $Layout38Land -or $Pinned39 -or $Search39 -or $Morph39){
        $phase=if($Dock57){'dock57'}elseif($Selection55){'selection55'}elseif($MiniSwipe){'miniSwipe'}elseif($Memory47){'memory47'}elseif($Word45Live){'word45Live'}elseif($Word45){'word45'}elseif($Home44){'home44'}elseif($Rail43){'rail43'}elseif($Recent41){'recent41'}elseif($AmbientFlow){'ambientFlow'}elseif($BadgeModes){'badgeModes'}elseif($Morph39){'morph39'}elseif($Search39){'search39'}elseif($Pinned39){'pinned39'}elseif($Layout38Land){'layout38Land'}elseif($Layout38){'layout38'}elseif($Feature37Deep){'feature37Deep'}else{'feature37'}
        $report=OnTest shell am instrument -w -e phase $phase "$probe/$probe.PlaybackProbe"
        $report
        if(!($report -match "result=PASS actual PlayerService $phase")){throw "UI probe failed: $phase"}
        return
    }
    if($LocalVideo){
        $report=OnTest shell am instrument -w -e phase localVideo -e size $VideoSize "$probe/$probe.PlaybackProbe"
        $report
        if(!($report -match 'result=PASS actual PlayerService localVideo')){throw 'Local video failed.'}
        return
    }
    if($QishuiOnly -or $KugouOnly -or $NewPlatforms){
        $errors=@()
        $phases=@('kgStart','kgMiddle','kgFull')
        if($QishuiOnly){$phases=@('entryRows','qsCatalog','qsStart','qsMiddle','excerptRestore')}
        elseif($KugouOnly){$phases+=@('kgListTrack','kgProfileFixture')}
        else{$phases+=@('qsStart','qsMiddle','excerptRestore')}
        foreach($phase in $phases){
            OnTest shell am force-stop io.github.queqian1961.relaxer
            $report=OnTest shell am instrument -w -e phase $phase "$probe/$probe.PlaybackProbe"
            $report
            if(!($report -match "result=PASS actual PlayerService $phase")){$errors+=$phase}
        }
        if($errors){throw "Public playback failed: $errors"}
        return
    }
    if($PlaybackCache){
        if((OnTest shell settings get global airplane_mode_on).Trim() -ne '0'){throw 'Cache test requires a connected test emulator.'}
        $wifi=(OnTest shell settings get global wifi_on).Trim()
        $report=OnTest shell am instrument -w -e phase cacheWrite "$probe/$probe.PlaybackProbe"
        $report
        if(!($report -match 'result=PASS actual PlayerService cacheWrite')){throw 'Cache write failed.'}
        OnTest shell am force-stop io.github.queqian1961.relaxer
        try {
            OnTest shell cmd connectivity airplane-mode enable
            OnTest shell svc wifi disable
            Start-Sleep -Seconds 3
            $network=OnTest shell dumpsys connectivity | Select-String 'Active default network:'
            $network.Line
            if(!($network -match 'network: (none|null|-1)')){throw 'Could not confirm offline mode.'}
            $report=OnTest shell am instrument -w -e phase cacheOffline "$probe/$probe.PlaybackProbe"
            $report
            if(!($report -match 'result=PASS actual PlayerService cacheOffline')){throw 'Offline replay failed.'}
        } finally {
            OnTest shell cmd connectivity airplane-mode disable
            if($wifi -eq '1'){OnTest shell svc wifi enable}
            Start-Sleep -Seconds 3
        }
        return
    }
    if($PlaylistBackdrop){
        $report=OnTest shell am instrument -w -e phase playlistBackdrop "$probe/$probe.PlaybackProbe"
        $report
        if(!($report -match 'result=PASS actual PlayerService playlistBackdrop')){throw 'Playlist backdrop test failed.'}
        return
    }
    if($PinnedSources){
        $report = OnTest shell am instrument -w -e phase pins "$probe/$probe.PlaybackProbe"
        $report
        if(!($report -match 'result=PASS actual PlayerService pins')){throw 'Cross-platform playlist test failed.'}
        return
    }
    if($Interaction){
        foreach($phase in @('launchTab0','launchTab1','launchTab2','interaction')){
            OnTest shell am force-stop io.github.queqian1961.relaxer
            $report=OnTest shell am instrument -w -e phase $phase "$probe/$probe.PlaybackProbe"
            $report
            if(!($report -match "result=PASS actual PlayerService $phase")){throw "Interaction test failed: $phase"}
        }
        return
    }
    if($LyricStress){
        $report = OnTest shell am instrument -w -e phase lyricStress "$probe/$probe.PlaybackProbe"
        $report
        if(!($report -match 'result=PASS actual PlayerService lyricStress')){throw 'Lyric fling test failed.'}
        return
    }
    if($PortraitBv){
        $report = OnTest shell am instrument -w -e phase portrait -e bv $PortraitBv "$probe/$probe.PlaybackProbe"
        $report
        if(!($report -match 'result=PASS actual PlayerService portrait')){throw 'Portrait playback failed.'}
        return
    }
    if($VideoSync){
        $report = OnTest shell am instrument -w -e phase videoSync "$probe/$probe.PlaybackProbe"
        $report
        if(!($report -match 'result=PASS actual PlayerService videoSync')){throw 'Audio-first video probe failed.'}
        OnTest shell am force-stop io.github.queqian1961.relaxer
        $report = OnTest shell am instrument -w -e phase partRestore "$probe/$probe.PlaybackProbe"
        $report
        if(!($report -match 'result=PASS actual PlayerService partRestore')){throw 'Video exit resume probe failed.'}
        return
    }
    if($Restart){
        $previous = OnTest shell am instrument -w -e phase mixCleanup "$probe/$probe.PlaybackProbe"
        if(!($previous -match 'result=PASS actual PlayerService mixCleanup')){throw 'Earlier QA fixtures could not be cleared.'}
        OnTest shell am force-stop io.github.queqian1961.relaxer
    }
    $report = OnTest shell am instrument -w "$probe/$probe.PlaybackProbe"
    $report
    if (!($report -match 'result=PASS actual PlayerService')) {throw 'Playback integration probe failed.'}
    if($UiPolish){
        OnTest shell am force-stop io.github.queqian1961.relaxer
        $report = OnTest shell am instrument -w -e phase uiPolish "$probe/$probe.PlaybackProbe"
        $report
        if(!($report -match 'result=PASS actual PlayerService uiPolish')){throw 'Lyrics/cache integration probe failed.'}
    }
    if($Restart){
        try {
            $phases=@('mixWrite','mixRestore')
            if($OnlineResume){$phases+=@('onlineWrite','onlineRestore')}
            $phases+='localPriority'
            foreach($phase in $phases){
                OnTest shell am force-stop io.github.queqian1961.relaxer
                $report = OnTest shell am instrument -w -e phase $phase "$probe/$probe.PlaybackProbe"
                $report
                if(!($report -match "result=PASS actual PlayerService $phase")){throw "Restart probe failed: $phase"}
            }
        } finally {
            OnTest shell am force-stop io.github.queqian1961.relaxer
            $cleanup = OnTest shell am instrument -w -e phase mixCleanup "$probe/$probe.PlaybackProbe"
            $cleanup
            if(!($cleanup -match 'result=PASS actual PlayerService mixCleanup')){throw 'Restart probe cleanup failed.'}
        }
    }
} finally {
    OnTest uninstall $probe
}
