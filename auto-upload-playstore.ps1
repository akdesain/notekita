param(
    [ValidateSet("internal", "alpha", "beta", "production")]
    [string]$Track = "internal",
    [switch]$IncludeListing
)

$ErrorActionPreference = "Stop"
$projectDir = "c:\Users\Asus\Videos\motiongraph\NoteKita"
$credsFile = Join-Path $projectDir "play-service-account.json"

if (-not (Test-Path $credsFile)) {
    Write-Host "ERROR: File 'play-service-account.json' belum ditemukan di $projectDir" -ForegroundColor Red
    Write-Host ""
    Write-Host "Catatan: Untuk aplikasi BARU yang belum pernah dibuat di Play Console:" -ForegroundColor Yellow
    Write-Host "1. Buat aplikasi dulu di https://play.google.com/console lalu upload 1x manual file:"
    Write-Host "   $projectDir\playstore_assets\NoteKita-v1.0.0-playstore.aab"
    Write-Host "2. Setelah itu, untuk rilis berikutnya secara otomatis via API:"
    Write-Host "   - Aktifkan 'Google Play Android Developer API' di Google Cloud Console"
    Write-Host "   - Buat Service Account -> Create JSON Key -> simpan sebagai: $credsFile"
    Write-Host "   - Undang email Service Account di Play Console -> Users and permissions (Release Manager)"
    exit 1
}

$jdk = (Get-ChildItem "C:\Program Files\Eclipse Adoptium" -Directory | Select-Object -First 1).FullName
if ($jdk) { $env:JAVA_HOME = $jdk }
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME

Set-Location $projectDir
$tasks = @("publishReleaseBundle")
if ($IncludeListing) { $tasks += "publishReleaseListing" }

Write-Host "Mengupload NoteKita (.aab) ke Google Play track '$Track'..." -ForegroundColor Cyan
& .\gradlew.bat $tasks "-PplayTrack=$Track" --no-daemon
