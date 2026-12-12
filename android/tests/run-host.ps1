param([string]$JavaHome = $env:JAVA_HOME, [string]$Output = "$PSScriptRoot\..\build\host-tests")
$ErrorActionPreference = 'Stop'
if (-not $JavaHome) { $JavaHome = 'C:\Software\Java17' }
$dir = "$PSScriptRoot\..\app\src\main\java\io\github\queqian1961\relaxer"
[void][IO.Directory]::CreateDirectory($Output)
& "$JavaHome\bin\javac.exe" --release 8 -encoding UTF-8 -Xlint:all -d $Output "$dir\PlayQueue.java" "$dir\Lyrics.java" "$PSScriptRoot\PlayQueueLyricsTest.java"
if ($LASTEXITCODE) { throw 'Host compilation failed' }
& "$JavaHome\bin\java.exe" -ea -cp $Output io.github.queqian1961.relaxer.PlayQueueLyricsTest
if ($LASTEXITCODE) { throw 'Host tests failed' }
