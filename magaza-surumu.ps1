# Play Store'a yuklenecek imzali dosyayi (.aab) hazirlar.
param(
    [string]$Imza = (Join-Path ([Environment]::GetFolderPath('MyDocuments')) 'Refire-imza\refire.jks'),
    [securestring]$Sifre
)
$ErrorActionPreference = 'Stop'
if (-not (Test-Path $Imza)) { Write-Host 'Once imza-olustur.ps1 calistirilmali.'; exit 1 }
if (-not $Sifre) { $Sifre = Read-Host 'Imza sifresi' -AsSecureString }

# Windows uzun dosya yollarinda takilir; ara dosyalar kisa bir klasorde durur.
$ara = Join-Path $env:TEMP 'refire-derleme'
New-Item -ItemType Directory -Force $ara | Out-Null
$ayar = Join-Path $ara 'kisa.init.gradle'
$araYol = $ara.Replace('\', '/')
[IO.File]::WriteAllText($ayar, "gradle.beforeProject { p -> p.layout.buildDirectory.set(new File('$araYol/' + p.name)) }")

$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$env:REFIRE_IMZA = $Imza
$env:REFIRE_SIFRE = [Net.NetworkCredential]::new('', $Sifre).Password
try {
    # --no-daemon: sifre arkada calisan bir programin belleginde kalmasin.
    & "$PSScriptRoot\gradlew.bat" -p $PSScriptRoot --no-daemon --init-script $ayar --project-cache-dir "$ara\onbellek" :app:testDebugUnitTest :app:bundleRelease
    if ($LASTEXITCODE -ne 0) { Write-Host 'Hazirlanamadi.'; exit 1 }
} finally {
    Remove-Item Env:REFIRE_SIFRE, Env:REFIRE_IMZA -ErrorAction SilentlyContinue
}
Copy-Item "$ara\app\outputs\bundle\release\app-release.aab" "$PSScriptRoot\magaza\Refire.aab" -Force
Write-Host 'Hazir: magaza\Refire.aab'
