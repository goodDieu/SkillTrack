param(
  [switch]$SkipTests
)

$ErrorActionPreference = "Stop"

function Remove-DirectorySafe {
  param([Parameter(Mandatory = $true)][string]$Path)
  if (-not (Test-Path $Path)) { return }
  Get-ChildItem -LiteralPath $Path -Recurse -Force -ErrorAction SilentlyContinue | ForEach-Object {
    try { $_.Attributes = "Normal" } catch {}
  }
  Remove-Item -LiteralPath $Path -Recurse -Force
}

$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
[xml]$pom = Get-Content (Join-Path $repoRoot "pom.xml")
$appVersion = $pom.project.version
$staging = Join-Path $repoRoot "target\jpackage-input"
$runtimeDir = Join-Path $repoRoot "target\skilltrack-runtime"
$portableStage = Join-Path $repoRoot "target\jpackage-portable"
$dist = Join-Path $repoRoot "dist"
$mainJar = Join-Path $repoRoot "target\skilltrack-$appVersion.jar"
$icon = Join-Path $repoRoot "src\main\resources\logo.ico"
$upgradeUuid = "c7d4a5e2-8f61-4b9c-9a1e-4e7b2c6d9104"
$runtimeModules = "java.base,java.desktop,java.logging,java.management,java.naming,java.net.http,java.prefs,java.security.sasl,java.sql,java.xml,jdk.charsets,jdk.crypto.ec"

$msiPath = Join-Path $dist "SkillTrack-$appVersion.msi"
$exePath = Join-Path $dist "SkillTrack-$appVersion.exe"
$portableDir = Join-Path $dist "SkillTrack"
$portableFallbackDir = Join-Path $dist "SkillTrack-$appVersion-portable"
$portableZip = Join-Path $dist "SkillTrack-$appVersion-windows-portable.zip"

Push-Location $repoRoot
try {
  if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    throw "Maven was not found. Install Maven 3.9+ and add it to PATH."
  }
  if (-not (Get-Command jpackage -ErrorAction SilentlyContinue) -or
      -not (Get-Command jlink -ErrorAction SilentlyContinue)) {
    throw "JDK 25 (jpackage and jlink) was not found. Install JDK 25 and add its bin directory to PATH."
  }
  if (-not (Get-Command candle.exe -ErrorAction SilentlyContinue) -or
      -not (Get-Command light.exe -ErrorAction SilentlyContinue)) {
    throw "WiX Toolset v3 (candle.exe and light.exe) is required to build the MSI and EXE installers."
  }

  $mvnArgs = @("-B", "clean", "package")
  if ($SkipTests) {
    $mvnArgs += "-DskipTests"
  }
  & mvn @mvnArgs
  if ($LASTEXITCODE -ne 0) {
    throw "Maven build failed with exit code $LASTEXITCODE."
  }

  Remove-DirectorySafe $staging
  Remove-DirectorySafe $runtimeDir
  Remove-DirectorySafe $portableStage
  New-Item -ItemType Directory -Force $staging | Out-Null
  New-Item -ItemType Directory -Force $portableStage | Out-Null
  Copy-Item $mainJar $staging

  & jlink `
    --add-modules $runtimeModules `
    --strip-debug `
    --no-header-files `
    --no-man-pages `
    --compress=zip-6 `
    --output $runtimeDir
  if ($LASTEXITCODE -ne 0) {
    throw "jlink failed to create the minimal runtime image with exit code $LASTEXITCODE."
  }

  New-Item -ItemType Directory -Force $dist | Out-Null
  foreach ($artifact in @($msiPath, $exePath, $portableZip)) {
    if (Test-Path $artifact) { Remove-Item -Force $artifact }
  }

  $baseArgs = @(
    "--name", "SkillTrack",
    "--input", $staging,
    "--main-jar", "skilltrack-$appVersion.jar",
    "--main-class", "com.skilltrack.Main",
    "--app-version", $appVersion,
    "--runtime-image", $runtimeDir,
    "--vendor", "NIKIEMA ARSEN",
    "--description", "Offline encrypted desktop learning journal",
    "--copyright", "Copyright (c) NIKIEMA ARSEN",
    "--icon", $icon,
    "--java-options", "--enable-native-access=ALL-UNNAMED"
  )

  # 1. Zero-install portable Windows app-image + ZIP
  $stagedAppDir = Join-Path $portableStage "SkillTrack"
  & jpackage @baseArgs --dest $portableStage --type app-image
  if ($LASTEXITCODE -ne 0) {
    throw "jpackage failed to create the portable app-image with exit code $LASTEXITCODE."
  }
  Compress-Archive -Path $stagedAppDir -DestinationPath $portableZip -Force

  $finalPortableDir = $portableDir
  $runningApp = Get-Process -Name "SkillTrack" -ErrorAction SilentlyContinue |
      Where-Object { $_.Path -and $_.Path.StartsWith($portableDir, [System.StringComparison]::OrdinalIgnoreCase) }
  if ($runningApp) {
    Write-Warning "dist\SkillTrack\SkillTrack.exe is currently running. Writing fresh portable folder to $portableFallbackDir instead."
    Remove-DirectorySafe $portableFallbackDir
    Copy-Item -Path $stagedAppDir -Destination $portableFallbackDir -Recurse -Force
    $finalPortableDir = $portableFallbackDir
  } else {
    Remove-DirectorySafe $portableDir
    Copy-Item -Path $stagedAppDir -Destination $portableDir -Recurse -Force
  }

  # 2. Fast, UAC-free per-user MSI and EXE installers
  $installerArgs = $baseArgs + @(
    "--dest", $dist,
    "--win-per-user-install",
    "--win-upgrade-uuid", $upgradeUuid,
    "--win-menu",
    "--win-menu-group", "SkillTrack",
    "--win-shortcut",
    "--win-dir-chooser"
  )

  foreach ($type in @("msi", "exe")) {
    & jpackage @installerArgs --type $type
    if ($LASTEXITCODE -ne 0) {
      throw "jpackage failed to create the $type installer with exit code $LASTEXITCODE."
    }
  }

  Write-Host "Packaging completed:" -ForegroundColor Green
  Write-Host "  Portable EXE : $(Join-Path $finalPortableDir 'SkillTrack.exe')"
  Write-Host "  Portable ZIP : $portableZip"
  Write-Host "  Per-user MSI : $msiPath"
  Write-Host "  Per-user EXE : $exePath"
}
finally {
  Remove-DirectorySafe $staging
  Remove-DirectorySafe $portableStage
  Remove-DirectorySafe $runtimeDir
  Pop-Location
}
