# LetoWare Windows installer (PowerShell).
#
# The mod jar is universal - Fabric loads the same file on Windows and Linux.
# On Windows the old LetoWareLoader.exe embedded a copy of the jar at build time;
# this script installs the current jar straight from the release folder, so the
# client can be updated without rebuilding the exe.
#
# Usage:
#   .\install-windows.ps1
#   .\install-windows.ps1 -Dir "$env:APPDATA\.minecraft"
#   .\install-windows.ps1 -Dir "C:\PrismLauncher\instances\larp\.minecraft" -Loader 0.16.10
#
# It never deletes anything except older letoware-*.jar copies in mods: two
# copies of the same mod make Fabric refuse the load with a duplicate-id crash.

[CmdletBinding()]
param(
    [string]$Dir = "",
    [string]$Loader = "",
    [string]$Jar = ""
)

$ErrorActionPreference = "Stop"
$McVersion = "1.21.11"
$ModTarget = "letoware-2.0.0.jar"

function Say([string]$text) { Write-Host $text }
function Die([string]$text) { Write-Host "error: $text" -ForegroundColor Red; exit 1 }

function Get-JavaMajor([string]$exe) {
    try {
        $out = & $exe -version 2>&1 | Out-String
        if ($out -match 'version "(\d+)(?:\.(\d+))?') {
            $major = [int]$Matches[1]
            if ($major -eq 1 -and $Matches[2]) { return [int]$Matches[2] }
            return $major
        }
    } catch { }
    return 0
}

function Get-Json([string]$url) {
    return Invoke-RestMethod -Uri $url -UseBasicParsing -Headers @{
        "User-Agent" = "LetoWare-Installer/2.0.0"
    }
}

function Save-File([string]$url, [string]$path, [string]$label) {
    try {
        Invoke-WebRequest -Uri $url -OutFile $path -UseBasicParsing `
            -Headers @{ "User-Agent" = "LetoWare-Installer/2.0.0" }
    } catch {
        Die "could not download $label ($url)"
    }
}

# ------------------------------------------------------------------ java

$java = ""
$javaCandidates = @()
if (-not [string]::IsNullOrWhiteSpace($env:JAVA_HOME)) {
    $javaCandidates += (Join-Path $env:JAVA_HOME "bin\java.exe")
}
$javaCandidates += "java.exe"
foreach ($candidate in $javaCandidates) {
    if ([string]::IsNullOrWhiteSpace($candidate)) { continue }
    $cmd = Get-Command $candidate -ErrorAction SilentlyContinue
    if (-not $cmd) { continue }
    $major = Get-JavaMajor $cmd.Source
    if ($major -ge 21) {
        $java = $cmd.Source
        $javaMajor = $major
        break
    }
}
if (-not $java) {
    Die "java 21+ not found. install a JDK (https://adoptium.net) or set JAVA_HOME"
}
Say "java:   $java ($javaMajor)"

# ------------------------------------------------------------------ paths

if ([string]::IsNullOrWhiteSpace($Dir)) { $Dir = Join-Path $env:APPDATA ".minecraft" }
if (-not (Test-Path $Dir)) { Die "minecraft folder not found: $Dir" }
$Dir = (Resolve-Path $Dir).Path
$mods = Join-Path $Dir "mods"
New-Item -ItemType Directory -Force -Path $mods | Out-Null
Say "target: $Dir"

$work = Join-Path $env:TEMP ("leto-install-" + [guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Force -Path $work | Out-Null

try {
    # -------------------------------------------------------------- fabric

    if ([string]::IsNullOrWhiteSpace($Loader)) {
        $versions = Get-Json "https://meta.fabricmc.net/v2/versions/loader/$McVersion"
        if (-not $versions -or $versions.Count -eq 0) {
            Die "could not resolve a Fabric loader version for $McVersion"
        }
        $Loader = $versions[0].loader.version
    }
    Say "fabric: loader $Loader"

    $installerVersions = Get-Json "https://meta.fabricmc.net/v2/versions/installer"
    $installerVersion = $installerVersions[0].version
    $installer = Join-Path $work "fabric-installer.jar"
    Save-File "https://maven.fabricmc.net/net/fabricmc/fabric-installer/$installerVersion/fabric-installer-$installerVersion.jar" $installer "Fabric installer"

    & $java -jar $installer client `
        -dir $Dir -mcversion $McVersion -loader $Loader -noprofile
    if ($LASTEXITCODE -ne 0) { Die "Fabric installer failed with exit code $LASTEXITCODE" }

    # ---------------------------------------------------------- mod + api

    if ([string]::IsNullOrWhiteSpace($Jar)) {
        $local = Get-ChildItem -Path $PSScriptRoot -Filter "letoware-*.jar" -File |
            Where-Object { $_.Name -notlike "*sources*" } |
            Sort-Object LastWriteTime -Descending |
            Select-Object -First 1
        if ($local) { $Jar = $local.FullName }
    }
    if (-not $Jar -or -not (Test-Path $Jar)) {
        Die "no letoware jar found; put it next to this script or pass -Jar <path>"
    }

    # A jar already in mods from an older build is replaced, never duplicated.
    Get-ChildItem -Path $mods -Filter "letoware-*.jar" -File | Remove-Item -Force
    Copy-Item $Jar (Join-Path $mods $ModTarget) -Force
    Say "mod:    $(Split-Path $Jar -Leaf) -> mods\$ModTarget"

    $apiPresent = Get-ChildItem -Path $mods -Filter "fabric-api-*.jar" -File -ErrorAction SilentlyContinue
    if (-not $apiPresent) {
        $query = "https://api.modrinth.com/v2/project/fabric-api/version?game_versions=%5B%22$McVersion%22%5D&loaders=%5B%22fabric%22%5D"
        $apiVersions = Get-Json $query
        if (-not $apiVersions -or $apiVersions.Count -eq 0) {
            Die "could not resolve Fabric API for $McVersion"
        }
        $api = $apiVersions[0]
        $apiFile = Join-Path $mods ("fabric-api-" + $api.version_number + ".jar")
        Save-File $api.files[0].url $apiFile "Fabric API"
        Say "api:    fabric-api-$($api.version_number).jar"
    } else {
        Say "api:    already present"
    }
} finally {
    Remove-Item -Recurse -Force $work -ErrorAction SilentlyContinue
}

Say ""
Say "Done. Start the 'fabric-loader-$Loader-$McVersion' profile in your launcher."
Say "Config and skins land in $Dir\config\letoware on first run."
