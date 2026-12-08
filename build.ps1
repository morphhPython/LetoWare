# Build the mod jar.
#
# Needs Java 21 and Gradle 8.10+. If both are on PATH this is just `gradle build`.
# Set JAVA_HOME or drop a JDK next to this script (jdk/) and the script uses it.

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path

if (-not $env:JAVA_HOME) {
    $localJdk = Join-Path $root "jdk"
    if (Test-Path $localJdk) {
        $env:JAVA_HOME = $localJdk
    }
}

if ($env:JAVA_HOME) {
    $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
}

$java = Get-Command java -ErrorAction SilentlyContinue
if (-not $java) {
    Write-Error "java not found. Install a JDK 21 (https://adoptium.net) or set JAVA_HOME."
}

$gradle = Get-Command gradle -ErrorAction SilentlyContinue
if (-not $gradle -and (Test-Path (Join-Path $root "gradlew.bat"))) {
    $gradle = Join-Path $root "gradlew.bat"
}
if (-not $gradle) {
    Write-Error "gradle not found. Install Gradle 8.10+ or run the wrapper (gradlew.bat)."
}

Push-Location $root
try {
    & $gradle build
    if ($LASTEXITCODE -ne 0) {
        Write-Error "build failed with exit code $LASTEXITCODE"
    }
    Write-Host ""
    Write-Host "jar:" -ForegroundColor Green
    Get-ChildItem (Join-Path $root "build\libs") -Filter *.jar |
        Select-Object @{n = "file"; e = { $_.FullName } }, @{n = "MB"; e = { [math]::Round($_.Length / 1MB, 2) } } |
        Format-Table -AutoSize

    $payload = Join-Path $root "Loader\payload"
    New-Item -ItemType Directory -Force -Path $payload | Out-Null
    $jar = Get-ChildItem (Join-Path $root "build\libs") -Filter "letoware-*.jar" |
        Where-Object { $_.Name -notlike "*sources*" } |
        Select-Object -First 1
    if ($jar) {
        Copy-Item $jar.FullName (Join-Path $payload "letoware.jar") -Force
        Write-Host "copied to loader payload: $($jar.Name)" -ForegroundColor Green
    }
}
finally {
    Pop-Location
}
