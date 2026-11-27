$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$gradleCache = if ($env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME } else { Join-Path $env:USERPROFILE '.gradle' }
$jdbc = Get-ChildItem (Join-Path $gradleCache 'caches/modules-2/files-2.1/org.xerial/sqlite-jdbc/3.41.2.2') -Recurse -Filter '*.jar' | Select-Object -First 1
if (-not $jdbc) { throw 'Compiler :app:kaptDebugKotlin avant ce contrôle.' }
$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/java.exe' } else { 'java' }
$generated = Join-Path $projectRoot 'app/build/generated/source/kapt/debug/com/iptvflow/app'
& $java -Xmx128m -cp $jdbc.FullName (Join-Path $PSScriptRoot 'SqlRuntimeCheck.java') $generated
if ($LASTEXITCODE -ne 0) { throw 'Échec du contrôle SQL.' }
