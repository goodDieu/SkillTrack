$ErrorActionPreference = "Stop"

$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$staging = Join-Path $repoRoot "target\jpackage-input"
$dist = Join-Path $repoRoot "dist"
$mainJar = Join-Path $repoRoot "target\skilltrack-1.0.0.jar"
$icon = Join-Path $repoRoot "src\main\resources\logo.ico"
$installers = @(
  (Join-Path $dist "SkillTrack-1.0.0.msi"),
  (Join-Path $dist "SkillTrack-1.0.0.exe")
)

Push-Location $repoRoot
try {
  if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    throw "Maven was not found. Install Maven 3.9+ and add it to PATH."
  }
  if (-not (Get-Command jpackage -ErrorAction SilentlyContinue)) {
    throw "jpackage was not found. Install JDK 25 and add its bin directory to PATH."
  }
  if (-not (Get-Command candle.exe -ErrorAction SilentlyContinue) -or
      -not (Get-Command light.exe -ErrorAction SilentlyContinue)) {
    throw "WiX Toolset v3 (candle.exe and light.exe) is required to build the MSI and EXE installers."
  }

  & mvn -B clean package
  if ($LASTEXITCODE -ne 0) {
    throw "Maven build failed with exit code $LASTEXITCODE."
  }

  if (Test-Path $staging) {
    Remove-Item -Recurse -Force $staging
  }
  New-Item -ItemType Directory -Force $staging | Out-Null
  Copy-Item $mainJar $staging
  New-Item -ItemType Directory -Force $dist | Out-Null
  foreach ($installer in $installers) {
    if (Test-Path $installer) {
      Remove-Item -Force $installer
    }
  }

  $jpackageArgs = @(
    "--name", "SkillTrack",
    "--input", $staging,
    "--main-jar", "skilltrack-1.0.0.jar",
    "--main-class", "com.skilltrack.Main",
    "--app-version", "1.0.0",
    "--dest", $dist,
    "--vendor", "NIKIEMA ARSEN",
    "--icon", $icon,
    "--win-menu",
    "--win-shortcut",
    "--win-dir-chooser",
    "--java-options", "--enable-native-access=ALL-UNNAMED"
  )

  foreach ($type in @("msi", "exe")) {
    & jpackage @jpackageArgs --type $type
    if ($LASTEXITCODE -ne 0) {
      throw "jpackage failed to create the $type installer with exit code $LASTEXITCODE."
    }
  }

  Write-Host "Packaging completed. Installers:" -ForegroundColor Green
  $installers | ForEach-Object { Write-Host "  $_" }
}
finally {
  if (Test-Path $staging) {
    Remove-Item -Recurse -Force $staging
  }
  Pop-Location
}
