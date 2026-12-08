# LetoWare release build.
#
# Builds the mod, embeds the jar into the loader exe and (with -Deploy) copies
# the fresh jar into every Minecraft installation found under %APPDATA%.
#
# Requirements:
#   - JDK 21: JAVA_HOME, or a "jdk" folder next to this script, or java on PATH
#   - .NET Framework 4.x: csc.exe ships with Windows
#
# Usage:
#   .\build-deploy.ps1
#   .\build-deploy.ps1 -Deploy

param(
    [switch]$Deploy
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot

function Resolve-JavaHome {
    if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
        return $env:JAVA_HOME
    }
    $local = Join-Path $root 'jdk'
    if (Test-Path (Join-Path $local 'bin\java.exe')) {
        return $local
    }
    $java = Get-Command java -ErrorAction SilentlyContinue
    if ($java) {
        return (Split-Path (Split-Path $java.Source -Parent) -Parent)
    }
    throw 'JDK 21 not found: set JAVA_HOME, drop a JDK into .\jdk, or put java on PATH.'
}

$env:JAVA_HOME = Resolve-JavaHome
$env:PATH = (Join-Path $env:JAVA_HOME 'bin') + ';' + $env:PATH

$gradle = Get-Command gradle -ErrorAction SilentlyContinue
$gradleCmd = if ($gradle) { $gradle.Source } else { Join-Path $root 'gradlew.bat' }
if (-not (Test-Path $gradleCmd)) {
    throw 'gradle not found: install Gradle 9.9+ or keep gradlew.bat in the project root.'
}

Push-Location $root
try {
    & $gradleCmd build --console=plain --no-daemon
    if ($LASTEXITCODE -ne 0) {
        throw "gradle build failed with exit code $LASTEXITCODE"
    }
}
finally {
    Pop-Location
}

$jar = Get-ChildItem (Join-Path $root 'build\libs') -Filter 'letoware-*.jar' |
    Where-Object { $_.Name -notlike '*sources*' } |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1
if (-not $jar) {
    throw 'no letoware jar in build\libs'
}

$modVersion = (Select-String -Path (Join-Path $root 'gradle.properties') -Pattern '^mod_version=(.+)$').Matches[0].Groups[1].Value.Trim()
if ($jar.Name -ne "letoware-$modVersion.jar") {
    throw "jar $($jar.Name) does not match mod_version $modVersion"
}

$payloadDir = Join-Path $root 'Loader\payload'
New-Item -ItemType Directory -Force -Path $payloadDir | Out-Null
$payload = Join-Path $payloadDir 'letoware.jar'
Copy-Item $jar.FullName $payload -Force

$csc = Join-Path $env:WINDIR 'Microsoft.NET\Framework64\v4.0.30319\csc.exe'
if (-not (Test-Path $csc)) {
    $csc = Join-Path $env:WINDIR 'Microsoft.NET\Framework\v4.0.30319\csc.exe'
}
if (-not (Test-Path $csc)) {
    throw 'csc.exe not found. .NET Framework 4.x is required to build the loader.'
}

$exe = Join-Path $root 'LetoWareLoader.exe'
& $csc /nologo /target:winexe /optimize+ "/out:$exe" `
    "/resource:$payload,letoware.jar" `
    /r:System.Windows.Forms.dll /r:System.Drawing.dll /r:System.Web.Extensions.dll `
    /r:System.IO.Compression.dll /r:System.IO.Compression.FileSystem.dll `
    (Join-Path $root 'Loader\LoaderForm.cs') (Join-Path $root 'Loader\Launcher.cs')
if ($LASTEXITCODE -ne 0) {
    throw "csc failed with exit code $LASTEXITCODE"
}

if ($Deploy) {
    $targets = @(
        (Join-Path $env:APPDATA '.tlauncher\legacy\Minecraft\game\.minecraft\LetoWare\game\mods'),
        (Join-Path $env:APPDATA '.minecraft\LetoWare\game\mods'),
        (Join-Path $env:APPDATA '.letoware\minecraft\mods')
    )
    foreach ($dir in $targets) {
        if (Test-Path $dir) {
            Get-ChildItem $dir -Filter 'letoware-*.jar' -ErrorAction SilentlyContinue |
                Where-Object { $_.Name -ne "letoware-$modVersion.jar" } |
                Remove-Item -Force -ErrorAction SilentlyContinue
            Copy-Item $payload (Join-Path $dir "letoware-$modVersion.jar") -Force
            Write-Host "deployed: $dir"
        }
    }
}

Write-Host ''
Write-Host ("jar {0:N0} bytes" -f $jar.Length)
Write-Host ("exe {0:N0} bytes" -f (Get-Item $exe).Length)
Write-Host 'done: LetoWareLoader.exe'
