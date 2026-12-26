# Refire'in kalici imzasini olusturur. Bir kez calistirilir. Sifreyi sen yazarsin; hicbir yere kaydedilmez.
$ErrorActionPreference = 'Stop'
$klasor = Join-Path ([Environment]::GetFolderPath('MyDocuments')) 'Refire-imza'
$dosya = Join-Path $klasor 'refire.jks'
if (Test-Path $dosya) { Write-Host "Imza zaten var: $dosya"; exit 1 }
New-Item -ItemType Directory -Force $klasor | Out-Null
Write-Host 'Bir sifre belirle (en az 6 karakter). Yazarken ekranda gorunmez.'
& 'C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe' -genkeypair -keystore $dosya -storetype PKCS12 -alias refire -keyalg RSA -keysize 4096 -validity 10000 -dname 'CN=Refire'
if ($LASTEXITCODE -ne 0) { Write-Host 'Imza olusturulamadi.'; exit 1 }
Write-Host "Tamam: $dosya"
Write-Host 'Bu dosyayi ve sifreyi bilgisayardan baska bir yerde de sakla.'
