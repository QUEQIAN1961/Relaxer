param([string]$JavaHome = $env:JAVA_HOME, [string]$Output = "$PSScriptRoot\..\build\host-tests")
$ErrorActionPreference = 'Stop'
if (-not $JavaHome) { $JavaHome = 'C:\Software\Java17' }
$dir = "$PSScriptRoot\..\app\src\main\java\io\github\queqian1961\relaxer"
[void][IO.Directory]::CreateDirectory($Output)
$sources = 'PlayQueue','PlaybackRecovery','Lyrics','WordTiming','Ttml','SongQuery','ToneCurve','DailyMusic','HomeLoad','Playlist','MusicPlatform','MusicShare','Tone','AppearanceMode','ProviderBadge','CoverMotion','AudioProfile' |
    ForEach-Object { "$dir\$_.java" }
$tests = Get-ChildItem -LiteralPath $PSScriptRoot -File -Filter '*Test.java' | ForEach-Object FullName
& "$JavaHome\bin\javac.exe" --release 8 -encoding UTF-8 -Xlint:all -d $Output $sources $tests
if ($LASTEXITCODE) { throw 'Host compilation failed' }
& "$JavaHome\bin\java.exe" -ea -cp $Output io.github.queqian1961.relaxer.PlayQueueLyricsTest
if ($LASTEXITCODE) { throw 'Host tests failed' }
& "$JavaHome\bin\java.exe" -ea -cp $Output io.github.queqian1961.relaxer.SongQueryTest
if ($LASTEXITCODE) { throw 'Online search matching tests failed' }
& "$JavaHome\bin\java.exe" -ea -cp $Output io.github.queqian1961.relaxer.ToneCurveTest
if ($LASTEXITCODE) { throw 'Tone curve tests failed' }
& "$JavaHome\bin\java.exe" -ea -cp $Output io.github.queqian1961.relaxer.DailyPlatformTest
if ($LASTEXITCODE) { throw 'Daily music and platform tests failed' }
& "$JavaHome\bin\java.exe" -ea -cp $Output io.github.queqian1961.relaxer.PlaybackRecoveryTest
if ($LASTEXITCODE) { throw 'Playback recovery tests failed' }
& "$JavaHome\bin\java.exe" -ea -cp $Output io.github.queqian1961.relaxer.AppearanceTest
if ($LASTEXITCODE) { throw 'Appearance tests failed' }
& "$JavaHome\bin\java.exe" -ea -cp $Output io.github.queqian1961.relaxer.ProviderBadgeTest
if ($LASTEXITCODE) { throw 'Provider badge tests failed' }
& "$JavaHome\bin\java.exe" -ea -cp $Output io.github.queqian1961.relaxer.HomeLoadTest
if ($LASTEXITCODE) { throw 'Home retry policy tests failed' }
& "$JavaHome\bin\java.exe" -ea -cp $Output io.github.queqian1961.relaxer.WordTimingTest
if ($LASTEXITCODE) { throw 'Lyric timing tests failed' }

& "$JavaHome\bin\java.exe" -ea -cp $Output io.github.queqian1961.relaxer.AudioProfileTest
if ($LASTEXITCODE) { throw 'Audio profile tests failed' }
