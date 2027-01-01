param(
    [int]$Sure = 20,
    [switch]$GitGonder
)

$ErrorActionPreference = "Stop"

$docsDir = Join-Path $PSScriptRoot "docs"
$hedefVideo = Join-Path $docsDir "foreground_service_demo.mp4"
New-Item -ItemType Directory -Force -Path $docsDir | Out-Null

# adb yolunu bul
$adb = (Get-Command adb -ErrorAction SilentlyContinue).Source
if (-not $adb) {
    $sdkAdb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
    if (Test-Path $sdkAdb) { $adb = $sdkAdb }
}

if (-not $adb) {
    Write-Host "adb bulunamadi. Telefonunuzda ekran kaydi alip su konuma kopyalayabilirsiniz:" -ForegroundColor Yellow
    Write-Host "  $hedefVideo" -ForegroundColor Cyan
    exit 1
}

$devices = & $adb devices | Select-String -Pattern "\tdevice$"
if (-not $devices) {
    Write-Host "Bagli Android cihaz veya acik emulatör bulunamadi." -ForegroundColor Yellow
    Write-Host "1) Telefonunuzu USB Hata Ayiklama acik sekilde baglayin VEYA emulatörü baslatin." -ForegroundColor Gray
    Write-Host "2) Ardindan bu scripti tekrar calistirin: .\demo-video-cek.ps1 -GitGonder" -ForegroundColor Cyan
    exit 1
}

Write-Host ""
Write-Host "=== Hastalar Risalesi - Foreground Service Demo Kaydi ($Sure sn) ===" -ForegroundColor Green
Write-Host "Kayit baslayinca sirayla su 3 adimi yapin:" -ForegroundColor White
Write-Host "  1. 1. Deva'ya girin ve sesli oynatmayi baslatin." -ForegroundColor Cyan
Write-Host "  2. Ana ekrana donun (ses arka planda calmaya devam etsin)." -ForegroundColor Cyan
Write-Host "  3. Bildirim cubugunu asagi cekip Hastalar Risalesi oynaticisini gosterin." -ForegroundColor Cyan
Write-Host ""

# Uygulamayi ac (yukluyse)
& $adb shell monkey -p com.nihatyazgan.hastalarrisalesi -c android.intent.category.LAUNCHER 1 2>$null | Out-Null
Start-Sleep -Seconds 2

Write-Host "Kayit basliyor ($Sure saniye)..." -ForegroundColor Yellow
& $adb shell screenrecord --bit-rate 4000000 --time-limit $Sure /sdcard/foreground_service_demo.mp4

Write-Host "Video bilgisayara aliniyor..." -ForegroundColor Yellow
& $adb pull /sdcard/foreground_service_demo.mp4 $hedefVideo
& $adb shell rm /sdcard/foreground_service_demo.mp4

Write-Host "Video kaydedildi: $hedefVideo" -ForegroundColor Green

if ($GitGonder) {
    git add docs/foreground_service_demo.mp4
    git commit -m "Google Play foreground service demo videosu eklendi"
    git push origin main
}

Write-Host ""
Write-Host "=== Google Play Console Icin Hazir Bilgiler ===" -ForegroundColor Green
Write-Host "Secilecek kutucuk : Medya oynatma" -ForegroundColor White
Write-Host "Video linki       : https://github.com/nihatyazgan1962/HastalarRisalesi/raw/main/docs/foreground_service_demo.mp4" -ForegroundColor Cyan
Write-Host "Aciklama          : Uygulama, kullanicilarin kitap bolumlerini (25 Deva ses kayitlarini) telefon ekrani kapaliyken veya baska bir uygulamadayken kesintisiz dinleyebilmesi ve bildirim cubugundan oynat/duraklat kontrolu yapabilmesi icin FOREGROUND_SERVICE_MEDIA_PLAYBACK iznini kullanmaktadir." -ForegroundColor Gray
Write-Host ""
if (-not $GitGonder) {
    Write-Host "Videoyu GitHub'a gondermek icin:" -ForegroundColor Yellow
    Write-Host "  git add docs/foreground_service_demo.mp4; git commit -m `"Demo video eklendi`"; git push origin main" -ForegroundColor Cyan
}
